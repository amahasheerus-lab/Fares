"""Read the owner's Fares review on a specific PR head. Requires authenticated gh."""
import argparse
import json
import re
import subprocess
import sys
import time

REPO = "amahasheerus-lab/Fares"
OWNER = "amahasheerus-lab"
VERDICTS = {"NO_BLOCKERS": 0, "CHANGES_REQUIRED": 10, "NEEDS_EVIDENCE": 11}


def read_api(endpoint):
    result = subprocess.run(
        ["gh", "api", "--hostname", "github.com", f"repos/{REPO}/{endpoint}"],
        check=True, capture_output=True, encoding="utf-8", timeout=30,
    )
    return json.loads(result.stdout)


def find_review(comments, sha):
    for comment in reversed(comments):
        if (comment.get("user") or {}).get("login") != OWNER:
            continue
        first = (comment.get("body") or "").split("\n", 1)[0].strip()
        for verdict in VERDICTS:
            if first == f"FARES-REVIEW {sha} {verdict}":
                return verdict, comment
    return None


def current(pr, sha):
    data = read_api(f"pulls/{pr}")
    return (data["state"] == "open" and not data["draft"]
            and data["head"]["sha"] == sha
            and (data["head"]["repo"] or {}).get("full_name") == REPO)


def wait(pr, sha, seconds):
    deadline = time.monotonic() + seconds
    while True:
        if not current(pr, sha):
            print("PR closed, draft, foreign or head changed. Recheck the PR.")
            return 21
        page = 1
        found = None
        while True:
            batch = read_api(f"issues/{pr}/comments?per_page=100&page={page}")
            found = find_review(batch, sha) or found
            if len(batch) < 100:
                break
            page += 1
        if found:
            if not current(pr, sha):
                print("Review became stale. Recheck the PR.")
                return 21
            verdict, comment = found
            print(json.dumps({"verdict": verdict, "url": comment["html_url"],
                              "review": comment["body"]}, ensure_ascii=False))
            return VERDICTS[verdict]
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            print("Review pending. No verdict received for this commit.")
            return 20
        time.sleep(min(45, remaining))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pr", type=int)
    parser.add_argument("sha", help="Full SHA of your pushed commit")
    parser.add_argument("--timeout", type=int, default=900, help="Seconds, 0 for one check")
    args = parser.parse_args()
    if args.pr <= 0 or not re.fullmatch("[0-9a-f]{40}", args.sha) or args.timeout < 0:
        parser.error("Use a positive PR number, full commit SHA and non-negative timeout")
    try:
        sys.exit(wait(args.pr, args.sha, args.timeout))
    except (OSError, subprocess.SubprocessError, ValueError, KeyError, TypeError) as exc:
        print(f"Review unavailable ({type(exc).__name__}). Check gh auth and PR access.", file=sys.stderr)
        sys.exit(22)
