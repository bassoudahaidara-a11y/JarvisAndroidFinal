import unittest

import torch

from model import BassoudaBrain, BrainConfig


class BassoudaBrainTests(unittest.TestCase):
    def setUp(self):
        self.config = BrainConfig(
            vocab_size=64,
            max_seq_len=16,
            d_model=32,
            n_layers=2,
            n_heads=4,
            d_ff=64,
        )
        self.model = BassoudaBrain(self.config)

    def test_target_configuration_reaches_about_1_3_billion_parameters(self):
        target = BrainConfig(
            vocab_size=32000, max_seq_len=1024, d_model=2048,
            n_layers=24, n_heads=16, d_ff=5632,
        )
        self.assertEqual(target.estimated_parameter_count(), 1_300_858_880)

    def test_forward_returns_one_logit_vector_per_token(self):
        tokens = torch.randint(0, self.config.vocab_size, (2, 7))
        logits = self.model(tokens)
        self.assertEqual(tuple(logits.shape), (2, 7, self.config.vocab_size))

    def test_gradient_checkpointing_supports_backward(self):
        self.model.gradient_checkpointing = True
        self.model.train()
        tokens = torch.randint(0, self.config.vocab_size, (2, 6))
        loss = self.model(tokens).float().mean()
        loss.backward()
        self.assertIsNotNone(self.model.token_embedding.weight.grad)

    def test_parameter_estimate_matches_instantiated_model(self):
        self.assertEqual(
            self.config.estimated_parameter_count(), self.model.parameter_count()
        )

    def test_embedding_and_output_weights_are_shared(self):
        self.assertIs(self.model.token_embedding.weight, self.model.output.weight)

    def test_generation_appends_requested_number_of_tokens(self):
        self.model.train()
        prompt = torch.tensor([[2, 5, 9]])
        result = self.model.generate(prompt, max_new_tokens=4, top_k=8)
        self.assertEqual(tuple(result.shape), (1, 7))
        self.assertTrue(self.model.training)

    def test_generation_rejects_invalid_temperature(self):
        with self.assertRaises(ValueError):
            self.model.generate(torch.tensor([[1]]), temperature=0)

    def test_rejects_sequence_longer_than_context(self):
        tokens = torch.randint(0, self.config.vocab_size, (1, 17))
        with self.assertRaises(ValueError):
            self.model(tokens)

    def test_rejects_invalid_dropout(self):
        invalid = BrainConfig(
            vocab_size=32, max_seq_len=8, d_model=16,
            n_layers=1, n_heads=4, d_ff=32, dropout=1.0,
        )
        with self.assertRaises(ValueError):
            invalid.validate()

    def test_rejects_incompatible_attention_dimensions(self):
        invalid = BrainConfig(
            vocab_size=32, max_seq_len=8, d_model=30,
            n_layers=1, n_heads=4, d_ff=64,
        )
        with self.assertRaises(ValueError):
            invalid.validate()


if __name__ == "__main__":
    unittest.main()
