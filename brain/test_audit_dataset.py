"""Tests de l'audit de provenance et de fuite entre jeux de données."""
import json
import tempfile
import unittest
from pathlib import Path

from audit_dataset import audit_dataset


class AuditDatasetTests(unittest.TestCase):
    def write_jsonl(self, path: Path, rows: list[dict]) -> None:
        path.write_text(
            "".join(json.dumps(row, ensure_ascii=False) + "\n" for row in rows),
            encoding="utf-8",
        )

    def row(self, instruction: str, source: str = "cours-a") -> dict:
        return {
            "instruction": instruction,
            "response": "Réponse vérifiée.",
            "source_id": source,
            "license": "user-created",
            "verified": True,
        }

    def test_empty_training_dataset_is_not_approved(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "train.jsonl"
            path.write_text("", encoding="utf-8")
            report = audit_dataset(path)
            self.assertFalse(report["ready_for_review"])
            self.assertIn("empty_training_set", [item["type"] for item in report["issues"]])

    def test_clean_dataset_passes_review(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "train.jsonl"
            self.write_jsonl(path, [self.row("Définis la masse.")])
            report = audit_dataset(path)
            self.assertTrue(report["ready_for_review"])
            self.assertEqual(report["train_examples"], 1)

    def test_source_cannot_be_in_both_splits(self):
        with tempfile.TemporaryDirectory() as directory:
            train = Path(directory) / "train.jsonl"
            validation = Path(directory) / "validation.jsonl"
            self.write_jsonl(train, [self.row("Question A", "meme-cours")])
            self.write_jsonl(validation, [self.row("Question B", "meme-cours")])
            report = audit_dataset(train, validation)
            self.assertEqual(report["source_overlap"], ["meme-cours"])
            self.assertFalse(report["ready_for_review"])

    def test_duplicate_pair_is_detected_even_with_spacing_case(self):
        with tempfile.TemporaryDirectory() as directory:
            train = Path(directory) / "train.jsonl"
            validation = Path(directory) / "validation.jsonl"
            self.write_jsonl(train, [self.row("Définis   la masse.")])
            self.write_jsonl(validation, [self.row("définis la masse.", "autre-cours")])
            report = audit_dataset(train, validation)
            self.assertEqual(report["duplicate_pairs"], 1)

    def test_missing_provenance_and_verification_are_reported(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "train.jsonl"
            self.write_jsonl(path, [{
                "instruction": "Question",
                "response": "Réponse",
                "verified": False,
            }])
            report = audit_dataset(path)
            self.assertEqual(report["missing_provenance"], 1)
            self.assertEqual(report["not_verified"], 1)
            self.assertFalse(report["ready_for_review"])


if __name__ == "__main__":
    unittest.main()
