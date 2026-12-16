"""Gestion append-only des exemples validés et des erreurs récurrentes.

Ce module ne modifie jamais les exemples déjà présents et ne lance aucun entraînement.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import unicodedata
from collections import Counter
from pathlib import Path
from typing import Any

REQUIRED = ("instruction", "response", "source_id", "license", "verified",
            "subject", "level", "topic")
PLACEHOLDER_LICENSES = {"", "pending-human-review", "unknown", "none", "null"}


def normalize(value: str) -> str:
    value = unicodedata.normalize("NFC", value).casefold()
    return " ".join(re.sub(r"[^\w\s]", " ", value, flags=re.UNICODE).split())


def fingerprint(row: dict[str, Any]) -> str:
    payload = "\0".join(normalize(str(row.get(key, ""))) for key in
                        ("instruction", "response", "source_id"))
    return hashlib.sha256(payload.encode("utf-8")).hexdigest()


def read_jsonl(path: Path) -> list[dict[str, Any]]:
    if not path.exists():
        return []
    rows: list[dict[str, Any]] = []
    with path.open("r", encoding="utf-8-sig") as stream:
        for number, line in enumerate(stream, 1):
            if not line.strip():
                continue
            try:
                row = json.loads(line)
            except json.JSONDecodeError as exc:
                raise ValueError(f"JSON invalide à la ligne {number} de {path}") from exc
            if not isinstance(row, dict):
                raise ValueError(f"Enregistrement non objet à la ligne {number} de {path}")
            rows.append(row)
    return rows


def promote_reviewed(reviewed_path: Path, dataset_path: Path) -> dict[str, Any]:
    """Ajoute uniquement des exemples complets, vérifiés et avec provenance explicite."""
    candidates = read_jsonl(reviewed_path)
    existing = read_jsonl(dataset_path)
    known = {fingerprint(row) for row in existing}
    accepted: list[dict[str, Any]] = []
    skipped: Counter[str] = Counter()

    for row in candidates:
        missing = [field for field in REQUIRED
                   if field not in row or
                   (field == "verified" and row[field] is not True) or
                   (field != "verified" and
                    (not isinstance(row[field], str) or not row[field].strip()))]
        if missing:
            skipped["missing_or_invalid_" + ",".join(missing)] += 1
            continue
        if row["license"].strip().casefold() in PLACEHOLDER_LICENSES:
            skipped["license_not_explicit"] += 1
            continue
        digest = fingerprint(row)
        if digest in known:
            skipped["duplicate"] += 1
            continue
        clean = {field: row[field].strip() if isinstance(row[field], str) else row[field]
                 for field in REQUIRED}
        accepted.append(clean)
        known.add(digest)

    if accepted:
        dataset_path.parent.mkdir(parents=True, exist_ok=True)
        with dataset_path.open("a", encoding="utf-8", newline="\n") as stream:
            for row in accepted:
                stream.write(json.dumps(row, ensure_ascii=False, sort_keys=True) + "\n")

    return {
        "source_examples": len(candidates),
        "existing_examples": len(existing),
        "appended_examples": len(accepted),
        "skipped": dict(sorted(skipped.items())),
        "dataset_total": len(existing) + len(accepted),
        "append_only": True,
        "training_started": False,
    }


def recurring_errors(report_path: Path, minimum: int = 2) -> dict[str, Any]:
    """Regroupe les erreurs d'évaluation répétées par matière, thème et consigne."""
    if minimum < 2:
        raise ValueError("Le seuil minimum doit être au moins égal à 2.")
    report = json.loads(report_path.read_text(encoding="utf-8"))
    errors = report.get("errors", [])
    groups: dict[tuple[str, str, str], list[dict[str, Any]]] = {}
    for error in errors:
        if not isinstance(error, dict):
            continue
        instruction = str(error.get("instruction", "")).strip()
        if not instruction:
            continue
        key = (
            str(error.get("subject", "général")).strip(),
            str(error.get("topic", "non classé")).strip(),
            normalize(instruction),
        )
        groups.setdefault(key, []).append({
            "instruction": instruction,
            "reference": str(error.get("reference", "")),
            "prediction": str(error.get("prediction", "")),
            "level": str(error.get("level", "non classé")),
        })

    repeated = []
    for (subject, topic, normalized_instruction), examples in groups.items():
        if len(examples) < minimum:
            continue
        repeated.append({
            "subject": subject,
            "topic": topic,
            "normalized_instruction": normalized_instruction,
            "occurrences": len(examples),
            "examples": examples,
            "recommended_action": "review_examples_and_add_regression_test",
        })
    repeated.sort(key=lambda item: (-item["occurrences"], item["subject"], item["topic"]))
    return {
        "evaluation_errors": len(errors),
        "recurring_error_groups": len(repeated),
        "minimum_occurrences": minimum,
        "groups": repeated,
    }


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    promote = sub.add_parser("promote", help="ajouter des exemples validés sans écraser le dataset")
    promote.add_argument("--reviewed", required=True, type=Path)
    promote.add_argument("--dataset", required=True, type=Path)
    errors = sub.add_parser("errors", help="détecter les erreurs récurrentes d'évaluation")
    errors.add_argument("--report", required=True, type=Path)
    errors.add_argument("--output", required=True, type=Path)
    errors.add_argument("--minimum", type=int, default=2)
    args = parser.parse_args()

    if args.command == "promote":
        result = promote_reviewed(args.reviewed, args.dataset)
        print(json.dumps(result, ensure_ascii=False, indent=2))
    else:
        result = recurring_errors(args.report, args.minimum)
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n",
                               encoding="utf-8")
        print(json.dumps(result, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
