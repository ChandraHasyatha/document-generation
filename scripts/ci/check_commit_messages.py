import json
import os
import re
import sys
from pathlib import Path


PATTERN = re.compile(
    r"^(feat|fix|build|chore|ci|docs|perf|refactor|revert|style|test)"
    r"(\([a-zA-Z0-9._/-]+\))?(!)?: .+\S$"
)


def main() -> int:
    event_name = os.environ["EVENT_NAME"]
    if event_name == "merge_group":
        print("Merge-group commits are synthetic; pull request commits are validated by their pull_request event.")
        return 0

    messages: list[tuple[str, str]] = []
    if event_name == "push":
        payload = json.loads(Path(os.environ["EVENT_PATH"]).read_text(encoding="utf-8"))
        messages = [(commit.get("id", "push commit"), commit.get("message", "")) for commit in payload.get("commits", [])]
    elif event_name == "pull_request":
        path = Path(os.environ["PR_COMMITS_PATH"])
        if path.exists():
            for line in path.read_text(encoding="utf-8").splitlines():
                commit = json.loads(line)
                if commit.get("parentCount", 1) > 1:
                    continue
                messages.append(("pull request commit", commit.get("message", "")))

    failures: list[tuple[str, str]] = []
    for commit_id, message in messages:
        first_line = message.splitlines()[0].strip() if message else ""
        if first_line.startswith("Merge "):
            continue
        if not PATTERN.fullmatch(first_line):
            failures.append((commit_id, first_line or "<empty message>"))

    if failures:
        print("::error::Commit messages must use Conventional Commits: type(scope): description. Merge commits are allowed.")
        for commit_id, message in failures:
            print(f"Invalid commit {commit_id}: {message}")
        print("Allowed types: feat, fix, build, chore, ci, docs, perf, refactor, revert, style, test.")
        return 1

    print(f"Validated {len(messages)} non-merge commit message(s); merge commits are accepted.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
