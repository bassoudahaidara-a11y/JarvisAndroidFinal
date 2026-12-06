"""Pré-entraînement causal depuis une initialisation aléatoire.

Le mode mono-GPU sert aux petites configurations et à valider le pipeline.
La cible 1,3B exige un entraînement distribué et des GPU à grande mémoire.
"""
from __future__ import annotations

import argparse
import json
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
    if max_start < 0:
        raise ValueError("Corpus trop court pour la longueur de séquence demandée.")
    starts = torch.randint(0, max_start + 1, (batch_size,))
    x = torch.stack([data[i:i + seq_len] for i in starts.tolist()])
    y = torch.stack([data[i + 1:i + seq_len + 1] for i in starts.tolist()])
    return x.to(device), y.to(device)


def evaluate(model: BassoudaBrain, data: torch.Tensor, batch_size: int,
             seq_len: int, device: torch.device, precision: str) -> float:
    model.eval()
    losses: list[float] = []
    amp_dtype = torch.bfloat16 if precision == "bf16" else torch.float16
    with torch.no_grad():
        for _ in range(5):
            x, y = get_batch(data, batch_size, seq_len, device)
            use_amp = device.type == "cuda" and precision in {"bf16", "fp16"}
            with torch.autocast(
                device_type=device.type, dtype=amp_dtype, enabled=use_amp
            ):
                logits = model(x)
                loss = F.cross_entropy(
                    logits.float().reshape(-1, model.config.vocab_size),
                    y.reshape(-1),
                )
            losses.append(float(loss.item()))
    model.train()
    return sum(losses) / len(losses)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--corpus", required=True)
    parser.add_argument("--tokenizer", required=True)
    parser.add_argument("--config", default="brain/config.json")
    parser.add_argument("--output", default="brain/checkpoints")
    parser.add_argument("--max-steps", type=int, default=None)
    parser.add_argument("--resume", default=None, help="Checkpoint .pt à reprendre")
    parser.add_argument(
        "--precision", choices=("auto", "fp32", "fp16", "bf16"), default="auto"
    )
    args = parser.parse_args()

    random.seed(42)
    torch.manual_seed(42)
    if torch.cuda.is_available():
        torch.cuda.manual_seed_all(42)

    config_data = json.loads(Path(args.config).read_text(encoding="utf-8"))
    config = BrainConfig.from_dict(config_data)
    config.validate()
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")

    if device.type == "cpu" and config.d_model >= 1024:
        raise SystemExit(
            "La configuration cible est trop grande pour un entraînement CPU réaliste. "
            "Utilisez une petite configuration de test ou un environnement GPU adapté."
        )

    precision = args.precision
    if precision == "auto":
        precision = (
            "bf16" if device.type == "cuda" and torch.cuda.is_bf16_supported()
            else "fp16" if device.type == "cuda" else "fp32"
        )
    if device.type == "cpu" and precision != "fp32":
        raise SystemExit("fp16/bf16 sont activés ici uniquement sur GPU CUDA.")
    if precision == "bf16" and device.type == "cuda" and not torch.cuda.is_bf16_supported():
        raise SystemExit("Ce GPU ne prend pas en charge bf16 ; choisissez --precision fp16.")

    all_tokens = load_tokens(Path(args.corpus), Path(args.tokenizer))
    if len(all_tokens) < config.max_seq_len * 2 + 4:
        raise SystemExit(
            "Corpus trop court pour créer des ensembles d'entraînement et de validation "
            "distincts. Ajoutez des textes autorisés et variés."
        )
    split = int(len(all_tokens) * 0.98)
    train_data, val_data = all_tokens[:split], all_tokens[split:]
    if len(train_data) < config.max_seq_len + 2 or len(val_data) < config.max_seq_len + 2:
        raise SystemExit("Chaque partition doit contenir au moins max_seq_len + 2 tokens.")

    model = BassoudaBrain(config).to(device)
    model.gradient_checkpointing = bool(config_data.get("gradient_checkpointing", False))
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
    if min(max_steps, accumulation, batch_size, save_every) <= 0:
        raise SystemExit("max-steps, accumulation, batch-size et save-every doivent être positifs.")

    start_step = 0
    resume_checkpoint = None
    if args.resume:
        resume_checkpoint = torch.load(args.resume, map_location=device, weights_only=False)
        checkpoint = resume_checkpoint
        if checkpoint.get("config") != config_data:
            raise SystemExit("Le checkpoint et la configuration actuelle ne correspondent pas.")
        model.load_state_dict(checkpoint["model"])
        optimizer.load_state_dict(checkpoint["optimizer"])
        start_step = int(checkpoint["step"])
        if "torch_rng_state" in checkpoint:
            torch.set_rng_state(checkpoint["torch_rng_state"].cpu())
        if device.type == "cuda" and "cuda_rng_state" in checkpoint:
            torch.cuda.set_rng_state_all(checkpoint["cuda_rng_state"])
        if "python_rng_state" in checkpoint:
            random.setstate(checkpoint["python_rng_state"])
        print(f"Reprise du checkpoint à l'étape {start_step}")
        del checkpoint, resume_checkpoint

    print(f"Paramètres entraînables : {model.parameter_count():,}")
    print(f"Appareil : {device}; précision : {precision}; corpus : {len(all_tokens):,} tokens")
    print("Attention : ce script mono-GPU n'est pas suffisant pour entraîner la cible 1,3B.")

    amp_dtype = torch.bfloat16 if precision == "bf16" else torch.float16
    scaler = torch.cuda.amp.GradScaler(
        enabled=(device.type == "cuda" and precision == "fp16")
    )
    if resume_checkpoint and "scaler" in resume_checkpoint:
        scaler.load_state_dict(resume_checkpoint["scaler"])

    model.train()
    for step in range(start_step + 1, start_step + max_steps + 1):
        lr_scale = min(1.0, step / max(1, warmup))
        optimizer.param_groups[0]["lr"] = base_lr * lr_scale
        optimizer.zero_grad(set_to_none=True)
        total_loss = 0.0

        for _ in range(accumulation):
            x, y = get_batch(train_data, batch_size, config.max_seq_len, device)
            use_amp = device.type == "cuda" and precision in {"bf16", "fp16"}
            with torch.autocast(
                device_type=device.type, dtype=amp_dtype, enabled=use_amp
            ):
                logits = model(x)
                loss = F.cross_entropy(
                    logits.float().reshape(-1, config.vocab_size), y.reshape(-1)
                )
                scaled_loss = loss / accumulation
            scaler.scale(scaled_loss).backward()
            total_loss += loss.detach().item()

        scaler.unscale_(optimizer)
        torch.nn.utils.clip_grad_norm_(model.parameters(), 1.0)
        scaler.step(optimizer)
        scaler.update()

        if step % 20 == 0:
            print(f"étape {step} — perte entraînement {total_loss / accumulation:.4f}")

        if step % save_every == 0 or step == start_step + max_steps:
            val_loss = evaluate(
                model, val_data, batch_size, config.max_seq_len, device, precision
            )
            checkpoint = {
                "step": step,
                "config": config_data,
                "model": model.state_dict(),
                "optimizer": optimizer.state_dict(),
                "scaler": scaler.state_dict(),
                "validation_loss": val_loss,
                "torch_rng_state": torch.get_rng_state(),
                "python_rng_state": random.getstate(),
            }
            if device.type == "cuda":
                checkpoint["cuda_rng_state"] = torch.cuda.get_rng_state_all()
            path = output_dir / f"bassouda-step-{step}.pt"
            torch.save(checkpoint, path)
            print(f"checkpoint sauvegardé : {path} — perte validation {val_loss:.4f}")


if __name__ == "__main__":
    main()
