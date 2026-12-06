#!/usr/bin/env python3
"""Git merge driver of the documents with generated regions (ADR-0214).

Configured by scripts/update-branch.py in the clone (merge.lionengine-docs.driver) and selected by .gitattributes:
    python3 -I scripts/merge-docs.py %O %A %B %L %P

Standard library only. Merges the text outside the generated regions with "git merge-file" and keeps the generated
regions of the current branch (%A), whatever the other branch wrote in them: the regions are regenerated from the
merged sources afterwards (scripts/update-branch.py does it, and scripts/check-docs.py fails until it is done). This is
not a union merge: a conflict outside the regions stays a conflict. Exit code 0 when the merge is clean, 1 when it
leaves conflict markers (written to %A, as git expects from a driver).
"""
import os
import re
import subprocess
import sys
import tempfile

BEGIN = re.compile(r"^<!-- generated:begin ([a-z-]+)(?: .*)? -->$")
END = re.compile(r"^<!-- generated:end ([a-z-]+) -->$")


def read(path):
    with open(path, encoding="utf-8", newline="") as handle:
        return handle.read()


def blocks(text):
    """Return {region name: (first line index, last line index)} of the well-formed regions of a text."""
    found = {}
    lines = text.split("\n")
    start = None
    for index, line in enumerate(lines):
        begin = BEGIN.match(line)
        if begin:
            start = (begin.group(1), index)
            continue
        end = END.match(line)
        if end and start and start[0] == end.group(1):
            found.setdefault(start[0], (start[1], index))
            start = None
    return found


def with_regions_of(text, ours):
    """Return the text with each of its regions replaced by the region of the same name in ours."""
    own = blocks(ours)
    ours_lines = ours.split("\n")
    lines = text.split("\n")
    for name, (first, last) in sorted(blocks(text).items(), key=lambda item: -item[1][0]):
        if name in own:
            lines[first:last + 1] = ours_lines[own[name][0]:own[name][1] + 1]
    return "\n".join(lines)


def main(base, ours, theirs, marker_size, path):
    ours_text = read(ours)
    with tempfile.TemporaryDirectory() as folder:
        copies = []
        for label, source in (("base", base), ("theirs", theirs)):
            copy = os.path.join(folder, label)
            with open(copy, "w", encoding="utf-8", newline="") as handle:
                handle.write(with_regions_of(read(source), ours_text))
            copies.append(copy)
        result = subprocess.run(
            ["git", "merge-file", "-p", f"--marker-size={marker_size}", "-L", f"{path} (current branch)",
             "-L", f"{path} (common ancestor)", "-L", f"{path} (merged branch)", ours, copies[0], copies[1]],
            capture_output=True, text=True, encoding="utf-8", check=False)
    if result.returncode < 0 or result.returncode > 127:
        sys.stderr.write(result.stderr)
        return 2
    with open(ours, "w", encoding="utf-8", newline="") as handle:
        handle.write(result.stdout)
    return 0 if result.returncode == 0 else 1


if __name__ == "__main__":
    if len(sys.argv) != 6:
        sys.stderr.write("usage: merge-docs.py %O %A %B %L %P (a git merge driver)\n")
        sys.exit(2)
    sys.exit(main(*sys.argv[1:]))
