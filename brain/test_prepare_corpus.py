import tempfile
import unittest
from pathlib import Path

from prepare_corpus import prepare_corpus


class CorpusPreparationTests(unittest.TestCase):
    def test_normalizes_and_removes_duplicate_paragraphs(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            source = root / "raw"
            source.mkdir()
            paragraph = "Ceci est un paragraphe de test suffisamment long pour être conservé."
            (source / "a.txt").write_text(paragraph + "\n\n" + paragraph + "\n", encoding="utf-8")
            output = root / "clean" / "corpus.txt"

            stats = prepare_corpus([source], output)

            self.assertEqual(stats["files"], 1)
            self.assertEqual(stats["paragraphs_kept"], 1)
            self.assertEqual(stats["duplicates"], 1)
            self.assertEqual(output.read_text(encoding="utf-8"), paragraph + "\n")

    def test_ignores_unsupported_files(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "notes.pdf").write_bytes(b"not parsed")
            with self.assertRaises(ValueError):
                prepare_corpus([root], root / "out.txt")


if __name__ == "__main__":
    unittest.main()
