"""Architecture neuronale originale Bassouda : Transformer causal initialisé aléatoirement.

Aucun poids externe n'est chargé. Les paramètres sont appris uniquement par entraînement.
"""
from __future__ import annotations

import math
from dataclasses import dataclass
from typing import Any

import torch
from torch import nn
from torch.nn import functional as F
from torch.utils.checkpoint import checkpoint


@dataclass
class BrainConfig:
    vocab_size: int = 32000
    max_seq_len: int = 1024
    d_model: int = 2048
    n_layers: int = 24
    n_heads: int = 16
    d_ff: int = 5632
    dropout: float = 0.0
    tie_embeddings: bool = True

    @classmethod
    def from_dict(cls, values: dict[str, Any]) -> "BrainConfig":
        allowed = cls.__dataclass_fields__.keys()
        return cls(**{key: value for key, value in values.items() if key in allowed})

    def estimated_parameter_count(self) -> int:
        """Compte les paramètres sans instancier ni allouer le réseau."""
        d = self.d_model
        block_parameters = 4 * d * d + 3 * d * self.d_ff + 2 * d
        embeddings = self.vocab_size * d + self.max_seq_len * d
        output = 0 if self.tie_embeddings else self.vocab_size * d
        return embeddings + self.n_layers * block_parameters + d + output

    def validate(self) -> None:
        if self.d_model % self.n_heads:
            raise ValueError("d_model doit être divisible par n_heads")
        if min(self.vocab_size, self.max_seq_len, self.d_model,
               self.n_layers, self.n_heads, self.d_ff) <= 0:
            raise ValueError("Les dimensions du modèle doivent être positives")
        if not 0.0 <= self.dropout < 1.0:
            raise ValueError("dropout doit être compris entre 0 inclus et 1 exclu")


class RMSNorm(nn.Module):
    def __init__(self, width: int, eps: float = 1e-6) -> None:
        super().__init__()
        self.weight = nn.Parameter(torch.ones(width))
        self.eps = eps

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        scale = torch.rsqrt(x.float().pow(2).mean(dim=-1, keepdim=True) + self.eps)
        return (x * scale.to(dtype=x.dtype)) * self.weight


class CausalSelfAttention(nn.Module):
    def __init__(self, config: BrainConfig) -> None:
        super().__init__()
        self.n_heads = config.n_heads
        self.head_dim = config.d_model // config.n_heads
        self.qkv = nn.Linear(config.d_model, 3 * config.d_model, bias=False)
        self.out = nn.Linear(config.d_model, config.d_model, bias=False)
        self.dropout = config.dropout

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        batch, length, width = x.shape
        qkv = self.qkv(x).view(batch, length, 3, self.n_heads, self.head_dim)
        q, k, v = qkv.unbind(dim=2)
        q, k, v = (part.transpose(1, 2) for part in (q, k, v))
        attended = F.scaled_dot_product_attention(
            q, k, v,
            dropout_p=self.dropout if self.training else 0.0,
            is_causal=True,
        )
        attended = attended.transpose(1, 2).contiguous().view(batch, length, width)
        return self.out(attended)


class SwiGLU(nn.Module):
    def __init__(self, config: BrainConfig) -> None:
        super().__init__()
        self.gate = nn.Linear(config.d_model, config.d_ff, bias=False)
        self.up = nn.Linear(config.d_model, config.d_ff, bias=False)
        self.down = nn.Linear(config.d_ff, config.d_model, bias=False)

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        return self.down(F.silu(self.gate(x)) * self.up(x))


class TransformerBlock(nn.Module):
    def __init__(self, config: BrainConfig) -> None:
        super().__init__()
        self.attn_norm = RMSNorm(config.d_model)
        self.attention = CausalSelfAttention(config)
        self.ffn_norm = RMSNorm(config.d_model)
        self.feed_forward = SwiGLU(config)
        self.dropout = nn.Dropout(config.dropout)

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        x = x + self.dropout(self.attention(self.attn_norm(x)))
        x = x + self.dropout(self.feed_forward(self.ffn_norm(x)))
        return x


class BassoudaBrain(nn.Module):
    """Modèle de langage causal entraînable à partir de zéro."""

    def __init__(self, config: BrainConfig) -> None:
        super().__init__()
        config.validate()
        self.config = config
        self.gradient_checkpointing = False
        self.token_embedding = nn.Embedding(config.vocab_size, config.d_model)
        self.position_embedding = nn.Embedding(config.max_seq_len, config.d_model)
        self.blocks = nn.ModuleList(
            TransformerBlock(config) for _ in range(config.n_layers)
        )
        self.final_norm = RMSNorm(config.d_model)
        self.output = nn.Linear(config.d_model, config.vocab_size, bias=False)
        self.apply(self._initialize)
        if config.tie_embeddings:
            self.output.weight = self.token_embedding.weight

    @staticmethod
    def _initialize(module: nn.Module) -> None:
        if isinstance(module, nn.Linear):
            nn.init.normal_(module.weight, mean=0.0, std=0.02)
        elif isinstance(module, nn.Embedding):
            nn.init.normal_(module.weight, mean=0.0, std=0.02)

    def forward(self, token_ids: torch.Tensor) -> torch.Tensor:
        _, length = token_ids.shape
        if length > self.config.max_seq_len:
            raise ValueError("Séquence supérieure à max_seq_len")
        positions = torch.arange(length, device=token_ids.device)
        x = self.token_embedding(token_ids) + self.position_embedding(positions)[None, :, :]
        for block in self.blocks:
            if self.gradient_checkpointing and self.training:
                x = checkpoint(block, x, use_reentrant=False)
            else:
                x = block(x)
        return self.output(self.final_norm(x))

    @torch.no_grad()
    def generate(
        self,
        token_ids: torch.Tensor,
        max_new_tokens: int = 80,
        temperature: float = 0.8,
        top_k: int = 40,
        eos_token_id: int | None = None,
    ) -> torch.Tensor:
        """Génère une suite de tokens ; méthode simple sans cache KV."""
        if token_ids.ndim != 2 or token_ids.shape[1] == 0:
            raise ValueError("token_ids doit avoir la forme [batch, séquence non vide]")
        if max_new_tokens < 0 or temperature <= 0 or top_k < 0:
            raise ValueError("Paramètres de génération invalides")

        was_training = self.training
        self.eval()
        generated = token_ids
        try:
            for _ in range(max_new_tokens):
                context = generated[:, -self.config.max_seq_len:]
                logits = self(context)[:, -1, :] / temperature
                if top_k > 0:
                    cutoff = torch.topk(logits, min(top_k, logits.size(-1))).values[:, -1, None]
                    logits = logits.masked_fill(logits < cutoff, float("-inf"))
                probabilities = F.softmax(logits.float(), dim=-1)
                next_token = torch.multinomial(probabilities, num_samples=1)
                generated = torch.cat((generated, next_token), dim=1)
                if eos_token_id is not None and torch.all(next_token == eos_token_id):
                    break
        finally:
            self.train(was_training)
        return generated

    def parameter_count(self, trainable_only: bool = True) -> int:
        return sum(
            parameter.numel()
            for parameter in self.parameters()
            if not trainable_only or parameter.requires_grad
        )
