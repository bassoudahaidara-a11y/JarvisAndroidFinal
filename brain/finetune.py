"""Ajustement supervisé question-réponse sur un checkpoint Bassouda préentraîné."""
from __future__ import annotations

import argparse
import json
import random
from pathlib import Path

import sentencepiece as spm
import torch
from torch.nn import functional as F

from model import BassoudaBrain, BrainConfig


def load_examples(path: Path, tokenizer_path: Path, max_seq_len: int):
    tokenizer = spm.SentencePieceProcessor(model_file=str(tokenizer_path))
    examples = []
    with path.open("r", encoding="utf-8") as stream:
        for line_number, line in enumerate(stream, 1):
            if not line.strip():
                continue
            item = json.loads(line)
            instruction = item["instruction"].strip()
            response = item["response"].strip()
            if not instruction or not response:
                continue
            prompt_ids = tokenizer.encode(
                f"Question : {instruction}\nRéponse :", out_type=int
            )
            answer_ids = tokenizer.encode(response, out_type=int) + [tokenizer.eos_id()]
            if len(answer_ids) >= max_seq_len:
                answer_ids = answer_ids[:max_seq_len - 1]
            prompt_limit = max_seq_len - len(answer_ids)
            prompt_ids = prompt_ids[-prompt_limit:]
            sequence = prompt_ids + answer_ids
            if len(sequence) < 2:
                continue
            inputs = sequence[:-1]
            labels = sequence[1:]
            prompt_targets = max(0, len(prompt_ids) - 1)
            labels[:prompt_targets] = [-100] * prompt_targets
            examples.append((inputs, labels))
    if len(examples) < 2:
        raise ValueError("Il faut au moins deux exemples question-réponse valides.")
    return examples


def make_batch(examples, batch_size: int, device: torch.device):
    selected = random.choices(examples, k=batch_size)
    width = max(len(inputs) for inputs, _ in selected)
    inputs = torch.zeros((batch_size, width), dtype=torch.long)
    labels = torch.full((batch_size, width), -100, dtype=torch.long)
    for index, (tokens, targets) in enumerate(selected):
        inputs[index, :len(tokens)] = torch.tensor(tokens, dtype=torch.long)
        labels[index, :len(targets)] = torch.tensor(targets, dtype=torch.long)
    return inputs.to(device), labels.to(device)


def evaluate(model, examples, batch_size, device, precision):
    model.eval()
    amp_dtype = torch.bfloat16 if precision == "bf16" else torch.float16
    losses = []
    with torch.no_grad():
        for _ in range(5):
            x, y = make_batch(examples, batch_size, device)
            use_amp = device.type == "cuda" and precision in {"bf16", "fp16"}
            with torch.autocast(device_type=device.type, dtype=amp_dtype, enabled=use_amp):
                logits = model(x)
                loss = F.cross_entropy(
                    logits.float().reshape(-1, model.config.vocab_size),
                    y.reshape(-1),
                    ignore_index=-100,
                )
            losses.append(float(loss.item()))
    model.train()
    return sum(losses) / len(losses)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--dataset", required=True)
    parser.add_argument("--tokenizer", required=True)
    parser.add_argument("--checkpoint", required=True, help="Checkpoint de pré-entraînement maison")
    parser.add_argument("--config", default="brain/config.json")
    parser.add_argument("--output", default="brain/instruction-checkpoints")
    parser.add_argument("--steps", type=int, default=2000)
    parser.add_argument("--batch-size", type=int, default=2)
    parser.add_argument("--learning-rate", type=float, default=2e-5)
    parser.add_argument("--save-every", type=int, default=200)
    parser.add_argument("--precision", choices=("auto", "fp32", "fp16", "bf16"), default="auto")
    args = parser.parse_args()

    if min(args.steps, args.batch_size, args.save_every) <= 0:
        raise SystemExit("steps, batch-size et save-every doivent être positifs.")

    random.seed(1234)
    torch.manual_seed(1234)
    if torch.cuda.is_available():
        torch.cuda.manual_seed_all(1234)

    config_data = json.loads(Path(args.config).read_text(encoding="utf-8"))
    config = BrainConfig.from_dict(config_data)
    config.validate()
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    if device.type == "cpu" and config.d_model >= 1024:
        raise SystemExit("La configuration cible est trop grande pour cette machine CPU. Utilisez un GPU adapté.")
    precision = args.precision
    if precision == "auto":
        precision = (
            "bf16" if device.type == "cuda" and torch.cuda.is_bf16_supported()
            else "fp16" if device.type == "cuda" else "fp32"
        )
    if device.type == "cpu" and precision != "fp32":
        raise SystemExit("fp16/bf16 sont réservés au GPU CUDA dans ce script.")
    if precision == "bf16" and device.type == "cuda" and not torch.cuda.is_bf16_supported():
        raise SystemExit("GPU incompatible bf16 ; choisissez fp16.")

    examples = load_examples(Path(args.dataset), Path(args.tokenizer), config.max_seq_len)
    random.shuffle(examples)
    split = max(1, int(len(examples) * 0.9))
    train_examples, val_examples = examples[:split], examples[split:]
    if not val_examples:
        raise SystemExit("Ajoutez davantage d'exemples pour réserver un ensemble de validation.")

    model = BassoudaBrain(config).to(device)
    checkpoint = torch.load(args.checkpoint, map_location=device, weights_only=False)
    if checkpoint.get("config") != config_data:
        raise SystemExit("Le checkpoint et la configuration ne correspondent pas.")
    model.load_state_dict(checkpoint["model"])
    model.gradient_checkpointing = bool(config_data.get("gradient_checkpointing", False))

    optimizer = torch.optim.AdamW(
        model.parameters(), lr=args.learning_rate, weight_decay=0.01, betas=(0.9, 0.95)
    )
    scaler = torch.cuda.amp.GradScaler(
        enabled=(device.type == "cuda" and precision == "fp16")
    )
    output_dir = Path(args.output)
    output_dir.mkdir(parents=True, exist_ok=True)
    amp_dtype = torch.bfloat16 if precision == "bf16" else torch.float16
    print(f"Exemples : {len(train_examples)} entraînement / {len(val_examples)} validation")
    print(f"Paramètres entraînables : {model.parameter_count():,} ; appareil : {device} ; précision : {precision}")
    print("Ce réglage supervisé suppose un checkpoint déjà préentraîné par Bassouda.")

    model.train()
    for step in range(1, args.steps + 1):
        optimizer.zero_grad(set_to_none=True)
        x, y = make_batch(train_examples, args.batch_size, device)
        use_amp = device.type == "cuda" and precision in {"bf16", "fp16"}
        with torch.autocast(device_type=device.type, dtype=amp_dtype, enabled=use_amp):
            logits = model(x)
            loss = F.cross_entropy(
                logits.float().reshape(-1, config.vocab_size),
                y.reshape(-1),
                ignore_index=-100,
            )
        scaler.scale(loss).backward()
        scaler.unscale_(optimizer)
        torch.nn.utils.clip_grad_norm_(model.parameters(), 1.0)
        scaler.step(optimizer)
        scaler.update()

        if step % 20 == 0:
            print(f"étape {step}/{args.steps} — perte réponse {loss.item():.4f}")

        if step % args.save_every == 0 or step == args.steps:
            val_loss = evaluate(
                model, val_examples, args.batch_size, device, precision
            )
            path = output_dir / f"bassouda-instruction-{step}.pt"
            torch.save({
                "step": step,
                "config": config_data,
                "model": model.state_dict(),
                "optimizer": optimizer.state_dict(),
                "scaler": scaler.state_dict(),
                "validation_loss": val_loss,
            }, path)
            print(f"checkpoint supervisé : {path} — perte validation {val_loss:.4f}")


if __name__ == "__main__":
    main()
