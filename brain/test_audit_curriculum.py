import json, tempfile, unittest
from pathlib import Path
from audit_curriculum import audit_curriculum

class CurriculumAuditTests(unittest.TestCase):
    def write_rows(self, path, rows):
        path.write_text("".join(json.dumps(row, ensure_ascii=False) + "\\n" for row in rows), encoding="utf-8")

    def test_valid_curriculum_is_grouped(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "data.jsonl"
            self.write_rows(path, [{"subject":"physics","level":"11eme","topic":"gravitation"},{"subject":"mathematics","level":"11eme","topic":"functions"}])
            report = audit_curriculum(path)
            self.assertTrue(report["ready_for_curriculum_review"])
            self.assertEqual(report["subjects"]["physics"], 1)
            self.assertEqual(report["levels"]["11eme"], 2)

    def test_missing_fields_and_unknown_subject_are_reported(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "data.jsonl"
            self.write_rows(path, [{"subject":"science","level":"","topic":None}])
            report = audit_curriculum(path)
            self.assertFalse(report["ready_for_curriculum_review"])
            kinds = {issue["type"] for issue in report["issues"]}
            self.assertIn("unknown_subject", kinds)
            self.assertIn("missing_curriculum_field", kinds)

    def test_empty_dataset_is_not_approved(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "empty.jsonl"
            path.write_text("", encoding="utf-8")
            self.assertFalse(audit_curriculum(path)["ready_for_curriculum_review"])

if __name__ == "__main__":
    unittest.main()
