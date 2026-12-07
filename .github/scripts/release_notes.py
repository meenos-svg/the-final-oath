#!/usr/bin/env python3
"""Update highlights for a build (part 195).

Lists the pull requests merged into main since the last successful build and turns each into one or more
player-facing lines: the bullets under a "Player notes:" heading in the PR description when there is one,
otherwise the PR title. Writes notes.json ({"highlights": [...], "prs": [...]}) and notes.md (release text).
Needs GH_TOKEN and GITHUB_REPOSITORY (both set in GitHub Actions).
"""
import json
import os
import re
import subprocess
import sys

REPO = os.environ.get("GITHUB_REPOSITORY", "")
RUN_ID = os.environ.get("GITHUB_RUN_ID", "")
MAX_LINES = 12


def gh(*args):
    out = subprocess.run(["gh", "api", *args], capture_output=True, text=True)
    if out.returncode != 0:
        print(out.stderr, file=sys.stderr)
        return None
    return json.loads(out.stdout or "null")


def last_good_build():
    runs = gh(f"repos/{REPO}/actions/workflows/build-apk.yml/runs?status=success&branch=main&per_page=5") or {}
    for r in runs.get("workflow_runs", []):
        if str(r.get("id")) != RUN_ID:
            return r.get("created_at")
    return None


def player_notes(body):
    """Bullets under "Player notes:" (or a "## Player notes" heading); [] when there are none."""
    if not body:
        return []
    m = re.search(r"(?im)^\s*(?:#+\s*|\*\*)?player notes:?(?:\*\*)?:?\s*$", body)
    if not m:
        return []
    lines = []
    for raw in body[m.end():].splitlines():
        s = raw.strip()
        if not s:
            if lines:
                break
            continue
        if s.startswith("#") or (s.startswith("**") and s.endswith("**")):
            break
        s = re.sub(r"^[-*•]\s+", "", s)
        if s:
            lines.append(s)
    return lines


def clean_title(t):
    t = re.sub(r"\s*\((?:includes|stacked on|fixes)[^)]*\)", "", t, flags=re.I)
    t = re.sub(r"\s*\(SQL \d+\)", "", t)
    return t.strip()


def main():
    since = last_good_build()
    q = f"repo:{REPO} is:pr is:merged base:main" + (f" merged:>={since}" if since else "")
    found = gh("-X", "GET", "search/issues", "-f", f"q={q}", "-f", "per_page=50", "-f", "sort=updated") or {}
    prs = sorted(found.get("items", []), key=lambda p: p.get("number", 0))
    highlights, listed = [], []
    for p in prs:
        notes = player_notes(p.get("body") or "")
        lines = notes or [clean_title(p.get("title", ""))]
        for line in lines:
            if line and line not in highlights:
                highlights.append(line)
        listed.append({"number": p.get("number"), "title": p.get("title")})
    highlights = highlights[:MAX_LINES]
    with open("notes.json", "w") as f:
        json.dump({"since": since, "highlights": highlights, "prs": listed}, f)
    with open("notes.md", "w") as f:
        f.write("## What's new\n\n" + ("\n".join(f"- {h}" for h in highlights) if highlights else "- Fixes and improvements") + "\n")
    print(json.dumps(highlights, indent=1))


if __name__ == "__main__":
    main()
