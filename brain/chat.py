"""Teste un checkpoint Bassouda Brain en ligne de commande."""
from __future__ import annotations

import argparse
import json
from pathlib import Path

import sentencepiece as spm
import torch

from model import BassoudaBrain, BrainConfig


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--checkpoint", required=True)
    parser.add_argument("--tokenizer", required=True)
    parser.add_argument("--config", default="brain/config.json")
    parser.add_argument("--prompt", required=True)
    parser.add_argument("--max-new-tokens", type=int, default=100)
    parser.add_argument("--temperature", type=float, default=0.8)
    parser.add_argument("--top-k", type=int, default=40)
    args = parser.parse_args()

    config_data = json.loads(Path(args.config).read_text(encoding="utf-8"))
    config = BrainConfig.from_dict(config_data)
    config.validate()
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    if device.type == "cpu" and config.d_model >= 1024:
        raise SystemExit("La configuration cible est trop grande pour cette machine CPU. Utilisez un petit modèle de test ou un GPU adapté.")

    checkpoint = torch.load(args.checkpoint, map_location=device, weights_only=False)
    if checkpoint.get("config") != config_data:
        raise SystemExit("Le checkpoint et la configuration ne correspondent pas.")

    model = BassoudaBrain(config).to(device)
    model.load_state_dict(checkpoint["model"])
    model.eval()

    tokenizer = spm.SentencePieceProcessor(model_file=args.tokenizer)
    prompt_ids = tokenizer.encode(args.prompt, out_type=int)
    if not prompt_ids:
        raise SystemExit("Le prompt n'a produit aucun token.")
    input_ids = torch.tensor([prompt_ids], dtype=torch.long, device=device)

    output_ids = model.generate(
        input_ids,
        max_new_tokens=args.max_new_tokens,
        temperature=args.temperature,
        top_k=args.top_k,
        eos_token_id=tokenizer.eos_id(),
    )[0].tolist()
    print(tokenizer.decode(output_ids))


if __name__ == "__main__":
    main()
