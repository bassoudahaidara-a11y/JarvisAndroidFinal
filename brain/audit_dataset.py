"""Audite la provenance et les risques de fuite d'un jeu de données JSONL."""
from __future__ import annotations

import argparse
import hashlib
import json
import sys
import unicodedata
from collections import Counter
from pathlib import Path
from typing import Any


def _read_jsonl(path: Path) -> tuple[list[dict[str, Any]], int]:
    rows: list[dict[str, Any]] = []
    invalid = 0
    with path.open("r", encoding="utf-8-sig") as stream:
        for line in stream:
            if not line.strip():
                continue
            try:
                value = json.loads(line)
            except json.JSONDecodeError:
                invalid += 1
                continue
            if not isinstance(value, dict):
                invalid += 1
                continue
            rows.append(value)
    return rows, invalid


def _normalized_pair(row: dict[str, Any]) -> str | None:
    instruction, response = row.get("instruction"), row.get("response")
    if not isinstance(instruction, str) or not isinstance(response, str):
        return None
    normalized = lambda value: " ".join(
        unicodedata.normalize("NFC", value).casefold().split()
    )
    return hashlib.sha256(
        (normalized(instruction) + "\0" + normalized(response)).encode("utf-8")
    ).hexdigest()


def audit_dataset(train_path: Path, validation_path: Path | None = None) -> dict[str, Any]:
    train, train_invalid = _read_jsonl(train_path)
    validation: list[dict[str, Any]] = []
    validation_invalid = 0
    if validation_path is not None:
        validation, validation_invalid = _read_jsonl(validation_path)

    issues: list[dict[str, str]] = []
    source_counts: Counter[str] = Counter()
    seen: dict[str, str] = {}
    duplicate_pairs = 0
    missing_fields = 0
    unverified = 0
    invalid_text = 0

    def inspect(rows: list[dict[str, Any]], split: str) -> set[str]:
        nonlocal duplicate_pairs, missing_fields, unverified, invalid_text
        sources: set[str] = set()
        for index, row in enumerate(rows, start=1):
            location = f"{split}:{index}"
            instruction, response = row.get("instruction"), row.get("response")
            if not isinstance(instruction, str) or not instruction.strip() or not isinstance(response, str) or not response.strip():
                invalid_text += 1
                issues.append({"type": "invalid_text", "location": location})
                continue

            source_id = row.get("source_id")
            license_name = row.get("license")
            if not isinstance(source_id, str) or not source_id.strip() or not isinstance(license_name, str) or not license_name.strip():
                missing_fields += 1
                issues.append({"type": "missing_provenance", "location": location})
            else:
                source_id = source_id.strip()
                sources.add(source_id)
                source_counts[source_id] += 1

            if row.get("verified") is not True:
                unverified += 1
                issues.append({"type": "not_verified", "location": location})

            digest = _normalized_pair(row)
            if digest is not None:
                if digest in seen:
                    duplicate_pairs += 1
                    issues.append({
                        "type": "duplicate_pair",
                        "location": location,
                        "matches": seen[digest],
                    })
                else:
                    seen[digest] = location
        return sources

    if not train:
        issues.append({"type": "empty_training_set"})

    train_sources = inspect(train, "train")
    validation_sources = inspect(validation, "validation")
    overlap = sorted(train_sources & validation_sources)
    for source_id in overlap:
        issues.append({"type": "source_leakage", "source_id": source_id})

    if train_invalid:
        issues.append({"type": "malformed_json", "split": "train", "count": str(train_invalid)})
    if validation_invalid:
        issues.append({"type": "malformed_json", "split": "validation", "count": str(validation_invalid)})

    return {
        "train_examples": len(train),
        "validation_examples": len(validation),
        "train_invalid_json": train_invalid,
        "validation_invalid_json": validation_invalid,
        "sources": len(source_counts),
        "source_counts": dict(sorted(source_counts.items())),
        "duplicate_pairs": duplicate_pairs,
        "missing_provenance": missing_fields,
        "not_verified": unverified,
        "invalid_text": invalid_text,
        "source_overlap": overlap,
        "issues": issues,
        "ready_for_review": not issues,
    }


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--train", required=True, type=Path)
    parser.add_argument("--validation", type=Path)
    parser.add_argument("--strict", action="store_true",
                        help="renvoie un code d'erreur si un problème est détecté")
    args = parser.parse_args()
    report = audit_dataset(args.train, args.validation)
    print(json.dumps(report, ensure_ascii=False, indent=2))
    if args.strict and not report["ready_for_review"]:
        sys.exit(1)


if __name__ == "__main__":
    main()
