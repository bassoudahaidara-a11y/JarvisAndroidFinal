"""Pipeline de pré-entraînement causal depuis une initialisation aléatoire.

Ce script mono-GPU sert à valider le pipeline et à entraîner des configurations
réduites. La configuration cible ~1,3B nécessite un entraînement distribué.
"""
from __future__ import annotations

import argparse
import json
import math
import random
from pathlib import Path

import sentencepiece as spm
import torch
from torch.nn import functional as F

from model import BassoudaBrain, BrainConfig


def load_tokens(corpus: Path, tokenizer_path: Path) -> torch.Tensor:
    processor = spm.SentencePieceProcessor(model_file=str(tokenizer_path))
    pieces: list[int] = []
    with corpus.open("r", encoding="utf-8") as stream:
        for line in stream:
            line = line.strip()
            if line:
                pieces.extend(processor.encode(line, out_type=int))
                pieces.append(processor.eos_id())
    if len(pieces) < 3:
        raise ValueError("Le corpus ne contient pas assez de texte exploitable.")
    return torch.tensor(pieces, dtype=torch.long)


def get_batch(data: torch.Tensor, batch_size: int, seq_len: int,
              device: torch.device) -> tuple[torch.Tensor, torch.Tensor]:
    max_start = len(data) - seq_len - 1
    starts = torch.randint(0, max_start + 1, (batch_size,))
    x = torch.stack([data[i:i + seq_len] for i in starts.tolist()])
    y = torch.stack([data[i + 1:i + seq_len + 1] for i in starts.tolist()])
    return x.to(device), y.to(device)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--corpus", required=True)
    parser.add_argument("--tokenizer", required=True)
    parser.add_argument("--config", default="brain/config.json")
    parser.add_argument("--output", default="brain/checkpoints")
    parser.add_argument("--max-steps", type=int, default=None)
    args = parser.parse_args()

    random.seed(42)
    torch.manual_seed(42)
    config_data = json.loads(Path(args.config).read_text(encoding="utf-8"))
    config = BrainConfig.from_dict(config_data)
    config.validate()
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")

    if device.type == "cpu" and config.d_model >= 1024:
        raise SystemExit(
            "La configuration cible est trop grande pour un entraînement CPU réaliste. "
            "Utilisez une petite configuration de test ou un environnement GPU adapté."
        )

    all_tokens = load_tokens(Path(args.corpus), Path(args.tokenizer))
    split = max(1, int(len(all_tokens) * 0.98))
    train_data, val_data = all_tokens[:split], all_tokens[split:]
    if len(train_data) < config.max_seq_len + 2:
        raise SystemExit(
            f"Corpus trop court : il faut au moins {config.max_seq_len + 2} tokens "
            "après tokenisation pour cette longueur de séquence. Ajoutez des textes."
        )
    if len(val_data) < config.max_seq_len + 2:
        val_data = train_data
    model = BassoudaBrain(config).to(device)
    optimizer = torch.optim.AdamW(
        model.parameters(),
        lr=float(config_data.get("learning_rate", 1e-4)),
        weight_decay=float(config_data.get("weight_decay", 0.1)),
        betas=(0.9, 0.95),
    )

    output_dir = Path(args.output)
    output_dir.mkdir(parents=True, exist_ok=True)
    max_steps = args.max_steps or int(config_data.get("max_steps", 100000))
    accumulation = int(config_data.get("gradient_accumulation_steps", 1))
    batch_size = int(config_data.get("batch_size", 1))
    warmup = int(config_data.get("warmup_steps", 1000))
    save_every = int(config_data.get("save_every", 1000))
    base_lr = float(config_data.get("learning_rate", 1e-4))
    print(f"Paramètres entraînables : {model.parameter_count():,}")
    print(f"Appareil : {device}; corpus : {len(all_tokens):,} tokens")

    model.train()
    for step in range(1, max_steps + 1):
        lr_scale = min(1.0, step / max(1, warmup))
        optimizer.param_groups[0]["lr"] = base_lr * lr_scale
        optimizer.zero_grad(set_to_none=True)
        total_loss = 0.0

        for _ in range(accumulation):
            x, y = get_batch(train_data, batch_size, config.max_seq_len, device)
            logits = model(x)
            loss = F.cross_entropy(logits.reshape(-1, config.vocab_size), y.reshape(-1))
            (loss / accumulation).backward()
            total_loss += loss.detach().item()

        torch.nn.utils.clip_grad_norm_(model.parameters(), 1.0)
        optimizer.step()

        if step % 20 == 0:
            print(f"étape {step}/{max_steps} — perte {total_loss / accumulation:.4f}")

        if step % save_every == 0 or step == max_steps:
            model.eval()
            with torch.no_grad():
                vx, vy = get_batch(val_data, batch_size, config.max_seq_len, device)
                val_loss = F.cross_entropy(
                    model(vx).reshape(-1, config.vocab_size), vy.reshape(-1)
                ).item()
            checkpoint = {
                "step": step,
                "config": config_data,
                "model": model.state_dict(),
                "optimizer": optimizer.state_dict(),
                "validation_loss": val_loss,
            }
            torch.save(checkpoint, output_dir / f"bassouda-step-{step}.pt")
            print(f"checkpoint sauvegardé — perte validation {val_loss:.4f}")
            model.train()


if __name__ == "__main__":
    main()
