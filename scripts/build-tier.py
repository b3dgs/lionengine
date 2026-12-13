#!/usr/bin/env python3
"""Tier of the build of a change (ADR-0395): "full" when a changed file is platform sensitive, else "standard".

The platform-sensitive paths are the patterns of .github/full-build-paths.txt, the one place that lists them.

Usage:
  python3 -I scripts/build-tier.py < changed-files   one path per line; prints "full" or "standard" on the standard
                                                     output, and the reason on the standard error. No path at all is
                                                     "full": the caller could not tell what changed.
  python3 -I scripts/build-tier.py --check           fails when a pattern matches no file of the repository.

Standard library only.
"""

import fnmatch
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PATHS = os.path.join(ROOT, ".github", "full-build-paths.txt")
IGNORED = {".git", "target", "build", "node_modules", ".gradle"}


def patterns():
    """Returns the patterns of the list, in order."""
    with open(PATHS, encoding="utf-8") as lines:
        return [line.strip() for line in lines if line.strip() and not line.startswith("#")]


def first_match(path, listed):
    """Returns the first pattern that matches a path, or None."""
    for pattern in listed:
        if fnmatch.fnmatchcase(path, pattern):
            return pattern
    return None


def tier(paths, listed):
    """Returns the tier of changed paths and its reason."""
    if not paths:
        return "full", "no changed file listed"
    for path in paths:
        pattern = first_match(path, listed)
        if pattern is not None:
            return "full", f"{path} matches {pattern}"
    return "standard", f"none of the {len(paths)} changed file(s) is platform sensitive"


def repository_files():
    """Returns the files of the repository, relative to its root, with "/" separators."""
    found = []
    for folder, folders, files in os.walk(ROOT):
        folders[:] = [name for name in folders if name not in IGNORED]
        for name in files:
            found.append(os.path.relpath(os.path.join(folder, name), ROOT).replace(os.sep, "/"))
    return found


def check(listed):
    """Checks that every pattern matches a file and that no pattern is listed twice."""
    files = repository_files()
    errors = []
    for pattern in listed:
        if listed.count(pattern) > 1:
            errors.append(f"pattern listed twice: {pattern}")
        if not any(fnmatch.fnmatchcase(path, pattern) for path in files):
            errors.append(f"pattern matching no file: {pattern}")
    return sorted(set(errors))


def main(arguments):
    """Runs the command line."""
    listed = patterns()
    if arguments == ["--check"]:
        errors = check(listed)
        for error in errors:
            print(f"ERROR: {error}", file=sys.stderr)
        if errors:
            return 1
        print(f"OK: {len(listed)} pattern(s) of the full build, each matching a file.")
        return 0
    if arguments:
        print(__doc__, file=sys.stderr)
        return 2
    paths = [line.strip() for line in sys.stdin if line.strip()]
    result, reason = tier(paths, listed)
    print(reason, file=sys.stderr)
    print(result)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
