"""Valide et déduplique un corpus JSONL sans perdre sa provenance."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
from typing import Any

METADATA_FIELDS = ("source_id", "license", "verified", "subject", "level", "topic", "source_url")


def prepare(input_path: Path, output_path: Path,
            max_instruction: int = 4000, max_response: int = 8000) -> dict[str, int]:
    if max_instruction < 1 or max_response < 1:
        raise ValueError("Les limites doivent être positives.")

    seen: set[str] = set()
    kept: list[dict[str, Any]] = []
    invalid = duplicate = 0

    with input_path.open("r", encoding="utf-8-sig") as stream:
        for line in stream:
            if not line.strip():
                continue
            try:
                item = json.loads(line)
            except json.JSONDecodeError:
                invalid += 1
                continue

            if not isinstance(item, dict):
                invalid += 1
                continue
            instruction = item.get("instruction")
            response = item.get("response")
            if not isinstance(instruction, str) or not isinstance(response, str):
                invalid += 1
                continue
            instruction = " ".join(instruction.split())
            response = " ".join(response.split())
            if (not instruction or not response
                    or len(instruction) > max_instruction
                    or len(response) > max_response):
                invalid += 1
                continue

            digest = hashlib.sha256(
                (instruction.casefold() + "\0" + response.casefold()).encode("utf-8")
            ).hexdigest()
            if digest in seen:
                duplicate += 1
                continue
            seen.add(digest)

            cleaned: dict[str, Any] = {
                "instruction": instruction,
                "response": response,
            }
            # Preserve the audit metadata; do not invent missing values.
            for field in METADATA_FIELDS:
                if field in item:
                    cleaned[field] = item[field]
            kept.append(cleaned)

    if not kept:
        raise ValueError("Aucune paire question-réponse valide trouvée.")

    output_path.parent.mkdir(parents=True, exist_ok=True)
    with output_path.open("w", encoding="utf-8") as stream:
        for item in kept:
            stream.write(json.dumps(item, ensure_ascii=False) + "\n")

    return {
        "examples_kept": len(kept),
        "invalid": invalid,
        "duplicates": duplicate,
    }


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", required=True, type=Path)
    parser.add_argument("--output", default="data/instructions.jsonl", type=Path)
    parser.add_argument("--max-instruction", type=int, default=4000)
    parser.add_argument("--max-response", type=int, default=8000)
    args = parser.parse_args()
    print(json.dumps(
        prepare(args.input, args.output, args.max_instruction, args.max_response),
        ensure_ascii=False, indent=2,
    ))


if __name__ == "__main__":
    main()
