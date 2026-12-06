"""Vérifie le classement pédagogique des exemples question-réponse."""
from __future__ import annotations
import argparse, json, sys
from collections import Counter
from pathlib import Path
from typing import Any

ALLOWED_SUBJECTS = {"general_french", "mathematics", "physics", "chemistry", "biology", "bamanankan"}

def audit_curriculum(path: Path) -> dict[str, Any]:
    subject_counts: Counter[str] = Counter()
    level_counts: Counter[str] = Counter()
    topic_counts: Counter[str] = Counter()
    issues: list[dict[str, Any]] = []
    total = 0
    with path.open("r", encoding="utf-8-sig") as stream:
        for line_number, line in enumerate(stream, start=1):
            if not line.strip():
                continue
            total += 1
            try:
                item = json.loads(line)
            except json.JSONDecodeError:
                issues.append({"type": "invalid_json", "line": line_number})
                continue
            if not isinstance(item, dict):
                issues.append({"type": "invalid_record", "line": line_number})
                continue
            subject, level, topic = item.get("subject"), item.get("level"), item.get("topic")
            for field, value in (("subject", subject), ("level", level), ("topic", topic)):
                if not isinstance(value, str) or not value.strip():
                    issues.append({"type": "missing_curriculum_field", "field": field, "line": line_number})
            if isinstance(subject, str) and subject.strip():
                normalized = subject.strip().casefold()
                if normalized not in ALLOWED_SUBJECTS:
                    issues.append({"type": "unknown_subject", "value": subject, "line": line_number})
                else:
                    subject_counts[normalized] += 1
            if isinstance(level, str) and level.strip():
                level_counts[level.strip()] += 1
            if isinstance(topic, str) and topic.strip():
                topic_counts[topic.strip()] += 1
    if total == 0:
        issues.append({"type": "empty_dataset"})
    return {"examples": total, "subjects": dict(sorted(subject_counts.items())),
            "levels": dict(sorted(level_counts.items())), "topics": dict(sorted(topic_counts.items())),
            "issues": issues, "ready_for_curriculum_review": not issues}

def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dataset", required=True, type=Path)
    parser.add_argument("--strict", action="store_true")
    args = parser.parse_args()
    report = audit_curriculum(args.dataset)
    print(json.dumps(report, ensure_ascii=False, indent=2))
    if args.strict and not report["ready_for_curriculum_review"]:
        sys.exit(1)

if __name__ == "__main__":
    main()
