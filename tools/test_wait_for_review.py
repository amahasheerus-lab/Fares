import unittest
from unittest.mock import patch
import wait_for_review as review

SHA = "a" * 40
PR = {"state": "open", "draft": False, "head": {"sha": SHA, "repo": {"full_name": review.REPO}}}


def comment(verdict, author=review.OWNER, sha=SHA):
    return {"user": {"login": author}, "body": f"FARES-REVIEW {sha} {verdict}\nDetails",
            "html_url": "https://example.invalid/test"}


class WaitTests(unittest.TestCase):
    def run_case(self, *responses):
        with patch.object(review, "read_api", side_effect=responses), patch("builtins.print"):
            return review.wait(1, SHA, 0)

    def test_verdicts(self):
        for v, code in [("NO_BLOCKERS", 0), ("CHANGES_REQUIRED", 10), ("NEEDS_EVIDENCE", 11)]:
            self.assertEqual(self.run_case(PR, [comment(v)], PR), code)

    def test_invalid_comments(self):
        items = [comment("NO_BLOCKERS", "other"), comment("NO_BLOCKERS", sha="b"*40),
                 comment("NO_BLOCKERS fake"), comment("PASS")]
        self.assertEqual(self.run_case(PR, items), 20)

    def test_empty(self):
        self.assertEqual(self.run_case(PR, []), 20)

    def test_stale(self):
        changed = dict(PR, head=dict(PR["head"], sha="b"*40))
        self.assertEqual(self.run_case(PR, [comment("NO_BLOCKERS")], changed), 21)

    def test_ineligible(self):
        for item in [dict(PR, draft=True), dict(PR, state="closed"),
                     dict(PR, head=dict(PR["head"], repo={"full_name": "fork/Fares"}))]:
            self.assertEqual(self.run_case(item), 21)

    def test_pages(self):
        self.assertEqual(self.run_case(PR, [comment("NO_BLOCKERS")]*100,
                                       [comment("CHANGES_REQUIRED")], PR), 10)


if __name__ == "__main__":
    unittest.main()
