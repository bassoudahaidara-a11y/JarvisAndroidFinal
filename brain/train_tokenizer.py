"""Entraîne un tokenizer BPE neuf sur le corpus Bassouda."""
from __future__ import annotations

import argparse
from pathlib import Path

import sentencepiece as spm


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--input", required=True)
    parser.add_argument("--output", default="brain/tokenizer")
    parser.add_argument("--vocab-size", type=int, default=32000)
    args = parser.parse_args()

    source = Path(args.input)
    if not source.is_file() or source.stat().st_size == 0:
        raise SystemExit("Corpus absent ou vide : fournissez un fichier texte UTF-8.")
    prefix = Path(args.output)
    prefix.parent.mkdir(parents=True, exist_ok=True)

    spm.SentencePieceTrainer.train(
        input=str(source),
        model_prefix=str(prefix),
        model_type="bpe",
        vocab_size=args.vocab_size,
        character_coverage=0.9995,
        pad_id=0,
        unk_id=1,
        bos_id=2,
        eos_id=3,
        hard_vocab_limit=False,
        shuffle_input_sentence=True,
    )
    print(f"Tokenizer créé : {prefix}.model et {prefix}.vocab")


if __name__ == "__main__":
    main()
