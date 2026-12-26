#!/usr/bin/env python3
"""Coverage of new code before the push, counted like the quality gate of SonarQube Cloud.

SonarQube Cloud requires 80 % on the lines a pull request changes, while `gradlew check` and
`npm run check` only look at the whole code base. This script reads the reports of the last local
test run and the diff to the base branch, prints the uncovered new lines and ends with 1 below 80 %.

    coverage = (covered lines + covered conditions) / (lines + conditions)

Lines that only changed their indentation are not new. Rule violations are not checked.

Usage: .github/scripts/new-coverage.py [base, default origin/main]
Exit status: 0 enough, 1 below the limit, 2 no result because a report is missing.
"""

import fnmatch
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

LIMIT_PERCENT = 80
BACKEND = "backend/src/main/java/"
FRONTEND = "frontend/src/"
REPORTS = {
    BACKEND: ("backend/build/reports/jacoco/test/jacocoTestReport.xml", "./gradlew -p backend check"),
    FRONTEND: ("frontend/coverage/lcov.info", "npm run check (in frontend)"),
}


def git(*arguments):
    """Returns the output of a git command."""
    return subprocess.run(["git", *arguments], check=True, capture_output=True, text=True).stdout


def excluded_patterns():
    """Returns the files that sonar-project.properties leaves out of the coverage."""
    patterns = []
    for line in Path("sonar-project.properties").read_text(encoding="utf-8").splitlines():
        key, _, value = line.partition("=")
        if key in ("sonar.exclusions", "sonar.coverage.exclusions"):
            # In fnmatch, * also matches a slash, so /**/ needs only one of them.
            patterns += [pattern.replace("/**/", "/*") for pattern in value.split(",")]
    return patterns


def new_lines(base):
    """Returns the new line numbers per file, including changes that are not committed yet."""
    lines, path = {}, None
    start = git("merge-base", base, "HEAD").strip()
    diff = git("diff", "-w", "--unified=0", "--no-color", "--no-ext-diff", "--src-prefix=a/",
               "--dst-prefix=b/", start, "--", BACKEND, FRONTEND)
    for line in diff.splitlines():
        if line.startswith("+++ "):
            path = line[len("+++ b/"):] if line != "+++ /dev/null" else None
        elif path and (hunk := re.match(r"@@ -\S+ \+(\d+)(?:,(\d+))? @@", line)):
            first, count = int(hunk[1]), int(hunk[2] or 1)
            lines.setdefault(path, set()).update(range(first, first + count))
    for path in git("ls-files", "--others", "--exclude-standard", "--", BACKEND, FRONTEND).splitlines():
        count = len(Path(path).read_text(encoding="utf-8", errors="replace").splitlines())
        lines[path] = set(range(1, count + 1))
    patterns = excluded_patterns()
    return {
        path: numbers
        for path, numbers in lines.items()
        if path.endswith((".java", ".ts", ".tsx"))
        and not any(fnmatch.fnmatch(path, pattern) for pattern in patterns)
    }


def jacoco(report):
    """Returns (covered, conditions, covered conditions) per line and backend file."""
    files = {}
    # The report is written by the local build, never by others, so defusedxml is not needed.
    # nosemgrep: python.lang.security.use-defused-xml-parse.use-defused-xml-parse
    root = ET.parse(report).getroot()
    for package in root.iter("package"):
        for source in package.iter("sourcefile"):
            files[f"{BACKEND}{package.get('name')}/{source.get('name')}"] = {
                int(line.get("nr")): (
                    int(line.get("ci")) > 0,
                    int(line.get("mb")) + int(line.get("cb")),
                    int(line.get("cb")),
                )
                for line in source.iter("line")
            }
    return files


def lcov(report):
    """Returns (covered, conditions, covered conditions) per line and frontend file."""
    files, current = {}, {}
    for entry in Path(report).read_text(encoding="utf-8").splitlines():
        kind, _, value = entry.partition(":")
        if kind == "SF":
            current = files.setdefault(value, {})
        elif kind == "DA":
            number, hits = value.split(",")[:2]
            _, conditions, taken = current.get(int(number), (False, 0, 0))
            current[int(number)] = (int(hits) > 0, conditions, taken)
        elif kind == "BRDA":
            number, _, _, hits = value.split(",")
            covered, conditions, taken = current.get(int(number), (False, 0, 0))
            current[int(number)] = (covered, conditions + 1, taken + (hits not in ("-", "0")))
    return files


def read_reports(changed):
    """Returns the coverage of the changed parts; ends with 2 if a report is missing."""
    coverage = {}
    for part, (report, command) in REPORTS.items():
        paths = [path for path in changed if path.startswith(part)]
        if not paths:
            continue
        if not Path(report).exists():
            print(f"{report} is missing, run first: {command}", file=sys.stderr)
            sys.exit(2)
        written = Path(report).stat().st_mtime
        if any(Path(path).stat().st_mtime > written for path in paths):
            print(f"Warning: code is newer than {report}, run again: {command}", file=sys.stderr)
        coverage |= jacoco(report) if part == BACKEND else lcov(report)
    return coverage


def main():
    """Prints the coverage per changed file with its gaps and the total."""
    changed = new_lines(sys.argv[1] if len(sys.argv) > 1 else "origin/main")
    coverage = read_reports(changed)
    total = total_covered = 0
    for path in sorted(changed):
        if path not in coverage:
            print(f"  not in the report (no code to run, or tests not run since): {path}")
            continue
        measured = coverage[path]
        size = covered = 0
        gaps = []
        for number in sorted(changed[path] & measured.keys()):
            hit, conditions, taken = measured[number]
            size += 1 + conditions
            covered += hit + taken
            if not hit:
                gaps.append(str(number))
            elif taken < conditions:
                gaps.append(f"{number} ({taken} of {conditions} conditions)")
        if size:
            print(f"{100 * covered / size:5.1f} %  {covered}/{size}  {path}")
        if gaps:
            print(f"         uncovered: {', '.join(gaps)}")
        total += size
        total_covered += covered
    if not total:
        print("No new lines measured.")
        return 0
    percent = 100 * total_covered / total
    print(f"New code: {percent:.1f} % ({total_covered}/{total}), required {LIMIT_PERCENT} %")
    return int(percent < LIMIT_PERCENT)


if __name__ == "__main__":
    sys.exit(main())
