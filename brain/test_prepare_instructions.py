import json
import tempfile
import unittest
from pathlib import Path

from prepare_instructions import prepare


class InstructionPreparationTests(unittest.TestCase):
    def test_keeps_valid_pairs_removes_duplicates_and_preserves_metadata(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            source = root / "raw.jsonl"
            item = {
                "instruction": "  Explique   la gravité. ",
                "response": " La gravité attire les masses. ",
                "source_id": "cours-physique-01",
                "license": "user-created",
                "verified": True,
                "subject": "physics",
                "level": "11eme",
                "topic": "gravitation",
                "source_url": "https://example.invalid/source",
            }
            source.write_text(
                json.dumps(item) + "\n" + json.dumps(item) + "\n"
                + '{"instruction": 12, "response": "incorrect"}\n',
                encoding="utf-8",
            )
            output = root / "clean.jsonl"

            stats = prepare(source, output)

            self.assertEqual(stats["examples_kept"], 1)
            self.assertEqual(stats["duplicates"], 1)
            self.assertEqual(stats["invalid"], 1)
            cleaned = json.loads(output.read_text(encoding="utf-8"))
            self.assertEqual(cleaned["instruction"], "Explique la gravité.")
            self.assertEqual(cleaned["response"], "La gravité attire les masses.")
            self.assertEqual(cleaned["source_id"], "cours-physique-01")
            self.assertEqual(cleaned["license"], "user-created")
            self.assertIs(cleaned["verified"], True)
            self.assertEqual(cleaned["subject"], "physics")
            self.assertEqual(cleaned["level"], "11eme")
            self.assertEqual(cleaned["topic"], "gravitation")
            self.assertEqual(cleaned["source_url"], "https://example.invalid/source")

    def test_rejects_dataset_without_valid_pairs(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            source = root / "empty.jsonl"
            source.write_text('{"instruction":"","response":""}\n', encoding="utf-8")
            with self.assertRaises(ValueError):
                prepare(source, root / "clean.jsonl")


if __name__ == "__main__":
    unittest.main()
