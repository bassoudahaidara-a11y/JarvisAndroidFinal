import json
import tempfile
import unittest
from pathlib import Path

from prepare_instructions import prepare


class InstructionPreparationTests(unittest.TestCase):
    def test_keeps_valid_pairs_and_removes_duplicates(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            source = root / "raw.jsonl"
            item = {"instruction": "  Explique   la gravité. ", "response": " La gravité attire les masses. "}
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

    def test_rejects_dataset_without_valid_pairs(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            source = root / "empty.jsonl"
            source.write_text('{"instruction":"","response":""}\n', encoding="utf-8")
            with self.assertRaises(ValueError):
                prepare(source, root / "clean.jsonl")


if __name__ == "__main__":
    unittest.main()
