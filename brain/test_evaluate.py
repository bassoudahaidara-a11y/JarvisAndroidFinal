import unittest
from evaluate import assert_sources_disjoint, normalize_answer, score_answer, summarize

class EvaluationTests(unittest.TestCase):
    def test_normalization_is_case_and_punctuation_insensitive(self):
        self.assertEqual(normalize_answer(" La Gravité ! "), "la gravité")

    def test_exact_and_token_scores(self):
        scores = score_answer("La gravité attire les masses.", "La gravité attire les masses")
        self.assertEqual(scores["exact_match"], 1.0)
        self.assertEqual(scores["token_f1"], 1.0)

    def test_partial_answer_is_not_exact_and_reports_overlap(self):
        scores = score_answer("La gravité attire", "La gravité attire les masses")
        self.assertEqual(scores["exact_match"], 0.0)
        self.assertGreater(scores["token_f1"], 0.0)
        self.assertLess(scores["token_recall"], 1.0)

    def test_summary_groups_subject_level_topic_and_lists_errors(self):
        rows = [{"subject":"physics","level":"11eme","topic":"gravitation","exact_match":1.0,
                 "token_precision":1.0,"token_recall":1.0,"token_f1":1.0,
                 "instruction":"Define gravity","reference":"Gravity","prediction":"Gravity"},
                {"subject":"physics","level":"11eme","topic":"forces","exact_match":0.0,
                 "token_precision":0.5,"token_recall":0.5,"token_f1":0.5,
                 "instruction":"Define force","reference":"Force","prediction":"Mass"}]
        report = summarize(rows)
        self.assertEqual(report["overall"]["examples"], 2)
        self.assertEqual(report["by_group"]["subject:physics"]["examples"], 2)
        self.assertEqual(report["by_group"]["topic:forces"]["exact_match"], 0.0)
        self.assertEqual(len(report["errors"]), 1)

    def test_training_and_evaluation_sources_must_be_disjoint(self):
        import json, tempfile
        from pathlib import Path
        with tempfile.TemporaryDirectory() as directory:
            training = Path(directory) / "train.jsonl"
            training.write_text(json.dumps({"source_id":"shared-course"}) + "\\n", encoding="utf-8")
            rows = [{"source_id":"shared-course"}]
            with self.assertRaises(ValueError):
                assert_sources_disjoint(rows, training)

    def test_disjoint_sources_are_accepted(self):
        import json, tempfile
        from pathlib import Path
        with tempfile.TemporaryDirectory() as directory:
            training = Path(directory) / "train.jsonl"
            training.write_text(json.dumps({"source_id":"train-course"}) + "\\n", encoding="utf-8")
            assert_sources_disjoint([{"source_id":"heldout-course"}], training)

if __name__ == "__main__":
    unittest.main()
