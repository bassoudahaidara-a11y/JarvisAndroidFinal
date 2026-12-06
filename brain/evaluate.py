"""Évalue un checkpoint sur un jeu de questions tenu à part des données d’entraînement."""
from __future__ import annotations
import argparse, json, random, re, sys, unicodedata
from collections import defaultdict
from pathlib import Path
from typing import Any

import torch

from model import BassoudaBrain, BrainConfig

REQUIRED = ("instruction", "reference", "subject", "level", "topic", "source_id", "license", "verified")

def normalize_answer(value: str) -> str:
    value = unicodedata.normalize("NFC", value).casefold()
    value = re.sub(r"[^\w\s]", " ", value, flags=re.UNICODE)
    return " ".join(value.split())

def score_answer(prediction: str, reference: str) -> dict[str, float]:
    pred, ref = normalize_answer(prediction).split(), normalize_answer(reference).split()
    if not pred and not ref:
        precision = recall = f1 = 1.0
    elif not pred or not ref:
        precision = recall = f1 = 0.0
    else:
        from collections import Counter
        overlap = sum((Counter(pred) & Counter(ref)).values())
        precision, recall = overlap / len(pred), overlap / len(ref)
        f1 = 2 * precision * recall / (precision + recall) if precision + recall else 0.0
    exact = float(normalize_answer(prediction) == normalize_answer(reference))
    return {"exact_match": exact, "token_precision": precision, "token_recall": recall, "token_f1": f1}

def load_evaluation_data(path: Path) -> list[dict[str, Any]]:
    rows = []
    with path.open("r", encoding="utf-8-sig") as stream:
        for line_number, line in enumerate(stream, 1):
            if not line.strip():
                continue
            try:
                row = json.loads(line)
            except json.JSONDecodeError as exc:
                raise ValueError(f"JSON invalide à la ligne {line_number}") from exc
            if not isinstance(row, dict):
                raise ValueError(f"Enregistrement invalide à la ligne {line_number}")
            for field in REQUIRED:
                value = row.get(field)
                if field == "verified":
                    valid = value is True
                else:
                    valid = isinstance(value, str) and bool(value.strip())
                if not valid:
                    raise ValueError(f"Champ {field} absent/invalide à la ligne {line_number}")
            rows.append(row)
    if not rows:
        raise ValueError("Le jeu d’évaluation est vide.")
    return rows

def assert_sources_disjoint(rows: list[dict[str, Any]], training_path: Path) -> None:
    training_sources = set()
    with training_path.open("r", encoding="utf-8-sig") as stream:
        for line_number, line in enumerate(stream, 1):
            if not line.strip():
                continue
            try:
                item = json.loads(line)
            except json.JSONDecodeError as exc:
                raise ValueError(f"JSON invalide dans les données d’entraînement à la ligne {line_number}") from exc
            if not isinstance(item, dict) or not isinstance(item.get("source_id"), str) or not item["source_id"].strip():
                raise ValueError(f"source_id absent/invalide dans les données d’entraînement à la ligne {line_number}")
            training_sources.add(item["source_id"].strip())
    overlap = sorted({row["source_id"].strip() for row in rows} & training_sources)
    if overlap:
        raise ValueError("Sources communes entre entraînement et évaluation : " + ", ".join(overlap))

def summarize(results: list[dict[str, Any]]) -> dict[str, Any]:
    groups: dict[str, list[dict[str, Any]]] = defaultdict(list)
    for row in results:
        for key in ("subject", "level", "topic"):
            groups[f"{key}:{row[key]}"].append(row)
    def metrics(rows):
        return {"examples": len(rows), **{
            name: round(sum(row[name] for row in rows) / len(rows), 4)
            for name in ("exact_match", "token_precision", "token_recall", "token_f1")}}
    return {"overall": metrics(results), "by_group": {key: metrics(rows) for key, rows in sorted(groups.items())},
            "errors": [{"instruction": row["instruction"], "reference": row["reference"],
                       "prediction": row["prediction"], "subject": row["subject"],
                       "level": row["level"], "topic": row["topic"]}
                      for row in results if row["exact_match"] == 0.0]}

def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dataset", required=True, type=Path)
    parser.add_argument("--training-data", required=True, type=Path, help="JSONL des exemples utilisés pour l’entraînement supervisé")
    parser.add_argument("--checkpoint", required=True, type=Path)
    parser.add_argument("--tokenizer", required=True, type=Path)
    parser.add_argument("--config", type=Path, default=Path("brain/config.json"))
    parser.add_argument("--report", type=Path, default=Path("evaluation-report.json"))
    parser.add_argument("--max-new-tokens", type=int, default=128)
    parser.add_argument("--temperature", type=float, default=0.2)
    parser.add_argument("--top-k", type=int, default=40)
    parser.add_argument("--seed", type=int, default=42)
    import sentencepiece as spm

    args = parser.parse_args()
    if args.max_new_tokens < 1 or args.temperature <= 0 or args.top_k < 0:
        raise SystemExit("Paramètres de génération invalides.")
    rows = load_evaluation_data(args.dataset)
    assert_sources_disjoint(rows, args.training_data)
    random.seed(args.seed)
    torch.manual_seed(args.seed)
    config_data = json.loads(args.config.read_text(encoding="utf-8"))
    config = BrainConfig.from_dict(config_data)
    config.validate()
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    if device.type == "cpu" and config.d_model >= 1024:
        raise SystemExit("Configuration trop grande pour une évaluation CPU. Utilisez un GPU adapté ou une petite configuration de test.")
    checkpoint = torch.load(args.checkpoint, map_location=device, weights_only=False)
    if checkpoint.get("config") != config_data:
        raise SystemExit("Le checkpoint et la configuration ne correspondent pas.")
    model = BassoudaBrain(config).to(device)
    model.load_state_dict(checkpoint["model"])
    model.eval()
    tokenizer = spm.SentencePieceProcessor(model_file=str(args.tokenizer))
    results = []
    for row in rows:
        prompt_ids = tokenizer.encode(row["instruction"], out_type=int)
        if not prompt_ids:
            raise ValueError("Une instruction ne produit aucun token.")
        prompt_ids = prompt_ids[-config.max_seq_len:]
        input_ids = torch.tensor([prompt_ids], dtype=torch.long, device=device)
        with torch.no_grad():
            output = model.generate(input_ids, max_new_tokens=args.max_new_tokens,
                                    temperature=args.temperature, top_k=args.top_k,
                                    eos_token_id=tokenizer.eos_id())[0].tolist()
        prediction = tokenizer.decode(output[len(prompt_ids):]).strip()
        results.append({**{key: row[key] for key in ("instruction", "reference", "subject", "level", "topic")},
                        "prediction": prediction, **score_answer(prediction, row["reference"])})
    report = summarize(results)
    report["note"] = "Mesures lexicales automatiques, pas une validation de vérité scientifique ou de qualité pédagogique."
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report["overall"], ensure_ascii=False, indent=2))

if __name__ == "__main__":
    main()
