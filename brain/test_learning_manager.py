"""Tests du gestionnaire append-only de la Phase 9."""
import json
import tempfile
import unittest
from pathlib import Path

from learning_manager import promote_reviewed, recurring_errors


def example(**overrides):
    row = {
        "instruction": "Définis la gravité.",
        "response": "La gravité est une interaction attractive entre les corps massifs.",
        "source_id": "cours-physique-11-01",
        "license": "user-created",
        "verified": True,
        "subject": "physics",
        "level": "11eme",
        "topic": "gravitation",
    }
    row.update(overrides)
    return row


def write_jsonl(path: Path, rows):
    path.write_text("".join(json.dumps(row, ensure_ascii=False) + "\n" for row in rows),
                    encoding="utf-8")


class LearningManagerTests(unittest.TestCase):
    def test_promotes_valid_examples_and_preserves_existing_rows(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            reviewed, dataset = root / "reviewed.jsonl", root / "train.jsonl"
            original = example(instruction="Explique la masse.")
            write_jsonl(dataset, [original])
            write_jsonl(reviewed, [example(), example(instruction="Explique la masse.")])

            result = promote_reviewed(reviewed, dataset)
            rows = [json.loads(line) for line in dataset.read_text(encoding="utf-8").splitlines()]

            self.assertEqual(result["appended_examples"], 1)
            self.assertTrue(result["append_only"])
            self.assertEqual(rows[0], original)
            self.assertEqual(len(rows), 2)

    def test_rejects_unverified_and_placeholder_license(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            reviewed, dataset = root / "reviewed.jsonl", root / "train.jsonl"
            write_jsonl(reviewed, [
                example(verified=False),
                example(license="pending-human-review"),
                example(level=""),
            ])
            result = promote_reviewed(reviewed, dataset)
            self.assertEqual(result["appended_examples"], 0)
            self.assertFalse(dataset.exists())

    def test_promotion_is_idempotent(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            reviewed, dataset = root / "reviewed.jsonl", root / "train.jsonl"
            write_jsonl(reviewed, [example()])
            first = promote_reviewed(reviewed, dataset)
            second = promote_reviewed(reviewed, dataset)
            self.assertEqual(first["appended_examples"], 1)
            self.assertEqual(second["appended_examples"], 0)
            self.assertEqual(second["skipped"].get("duplicate"), 1)

    def test_finds_repeated_errors(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            report = root / "evaluation.json"
            rows = [
                {"instruction": "Calcule la limite.", "reference": "2", "prediction": "0",
                 "subject": "mathematics", "topic": "limits", "level": "11eme"},
                {"instruction": "CALCULE la limite!", "reference": "2", "prediction": "1",
                 "subject": "mathematics", "topic": "limits", "level": "11eme"},
                {"instruction": "Définis la masse.", "reference": "x", "prediction": "y",
                 "subject": "physics", "topic": "mass", "level": "11eme"},
            ]
            report.write_text(json.dumps({"errors": rows}), encoding="utf-8")
            result = recurring_errors(report)
            self.assertEqual(result["recurring_error_groups"], 1)
            self.assertEqual(result["groups"][0]["occurrences"], 2)
            self.assertEqual(result["groups"][0]["recommended_action"],
                             "review_examples_and_add_regression_test")

    def test_minimum_must_be_at_least_two(self):
        with tempfile.TemporaryDirectory() as directory:
            report = Path(directory) / "evaluation.json"
            report.write_text('{"errors":[]}', encoding="utf-8")
            with self.assertRaises(ValueError):
                recurring_errors(report, minimum=1)


if __name__ == "__main__":
    unittest.main()
