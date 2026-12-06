"""Prépare un corpus texte propre sans télécharger ni inventer de données."""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import unicodedata
from pathlib import Path


SUPPORTED = {".txt", ".md"}


def normalize_paragraph(value: str) -> str:
    value = unicodedata.normalize("NFC", value)
    value = "".join(ch for ch in value if ch in "\\n\\t" or unicodedata.category(ch)[0] != "C")
    return re.sub(r"\\s+", " ", value).strip()


def prepare_corpus(inputs: list[Path], output: Path, min_chars: int = 40,
                   max_chars: int = 8000) -> dict[str, int]:
    if min_chars < 1 or max_chars < min_chars:
        raise ValueError("Bornes de longueur invalides")

    files = sorted(
        path for root in inputs
        for path in ([root] if root.is_file() else root.rglob("*") if root.exists() else [])
        if path.is_file() and path.suffix.lower() in SUPPORTED
    )
    if not files:
        raise ValueError("Aucun fichier .txt ou .md trouvé dans les entrées.")

    seen: set[str] = set()
    kept: list[str] = []
    short = long = duplicate = 0

    for file_path in files:
        text = file_path.read_text(encoding="utf-8-sig")
        for raw in re.split(r"\\n\\s*\\n", text):
            paragraph = normalize_paragraph(raw)
            if len(paragraph) < min_chars:
                short += 1
                continue
            if len(paragraph) > max_chars:
                long += 1
                continue
            digest = hashlib.sha256(paragraph.encode("utf-8")).hexdigest()
            if digest in seen:
                duplicate += 1
                continue
            seen.add(digest)
            kept.append(paragraph)

    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text("\\n".join(kept) + ("\\n" if kept else ""), encoding="utf-8")
    stats = {
        "files": len(files),
        "paragraphs_kept": len(kept),
        "too_short": short,
        "too_long": long,
        "duplicates": duplicate,
        "output_characters": sum(map(len, kept)),
    }
    return stats


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", nargs="+", type=Path, required=True)
    parser.add_argument("--output", type=Path, default=Path("data/corpus.txt"))
    parser.add_argument("--min-chars", type=int, default=40)
    parser.add_argument("--max-chars", type=int, default=8000)
    args = parser.parse_args()
    stats = prepare_corpus(args.input, args.output, args.min_chars, args.max_chars)
    print(json.dumps(stats, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
