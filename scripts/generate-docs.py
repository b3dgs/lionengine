#!/usr/bin/env python3
"""Generator of the generated regions of the shared documents (ADR-0214).

Usage (from the repository root):
    python3 -I scripts/generate-docs.py [--check] [repository-root]

Standard library only. Without --check, rewrites every region that differs from its sources and lists the documents
it changed. With --check, changes nothing. Exit code 0 when every region is up to date (or was rewritten), 1 when a
source is invalid or, with --check, when a region is stale. scripts/check-docs.py runs the same check.

A generated region of a document sits between the lines
    <!-- generated:begin <name> ... -->
    <!-- generated:end <name> -->
and is never edited by hand: edit its sources, then run this script. Regions and their sources:
  docs/features/README.md   feature-pages, batch-status, next-batch: the batch-status block at the end of each
                            feature page of docs/features/;
  docs/engine-features.md   area-states, area-summary: the area-state line under each area heading of the same file;
"""
import os
import re
import sys

BEGIN = re.compile(r"^<!-- generated:begin ([a-z-]+)(?: .*)? -->$")
END = re.compile(r"^<!-- generated:end ([a-z-]+) -->$")
COMMAND = "python3 -I scripts/generate-docs.py"


class SourceError(Exception):
    """A source of a generated region is invalid."""


def read(path):
    with open(path, encoding="utf-8") as handle:
        return handle.read()


def write(path, text):
    with open(path, "w", encoding="utf-8", newline="\n") as handle:
        handle.write(text)


def rel(root, path):
    return os.path.relpath(path, root).replace(os.sep, "/")


def cells(row):
    """Return the cells of a Markdown table row, split on the pipes that are not escaped."""
    inner = row.strip()
    if not inner.startswith("|") or not inner.endswith("|"):
        return None
    return [cell.strip() for cell in re.split(r"(?<!\\)\|", inner[1:-1])]


def check_cells(row, count, where):
    found = cells(row)
    if found is None or len(found) != count:
        raise SourceError(f"{where}: a table row of {count} cells expected, got: {row[:80]}")


def keyed_lines(text, keys, where):
    """Parse lines "key: value"; return {key: [values]} for the allowed keys, blank lines ignored."""
    result = {key: [] for key in keys}
    for number, line in enumerate(text.splitlines(), start=1):
        if not line.strip():
            continue
        key, separator, value = line.partition(": ")
        if not separator or key not in keys:
            raise SourceError(f"{where}:{number}: expected one of {', '.join(keys)} then ': ', got: {line[:80]}")
        if "-->" in value:
            raise SourceError(f"{where}:{number}: '-->' is not allowed in a value")
        result[key].append(value)
    return result


def region_markers(name, sources):
    return (f"<!-- generated:begin {name} (do not edit: the sources are {sources}; run {COMMAND}) -->",
            f"<!-- generated:end {name} -->")


# --- docs/features/README.md: the batch-status block of each feature page ---------------------------------------

BLOCK_START = "<!-- batch-status"
BLOCK_KEYS = ("order", "phase", "modules", "requirements", "batches", "done", "remaining", "next-rank")
BLOCK_REQUIRED = ("order", "phase", "modules", "requirements", "batches", "done", "remaining")
FEATURES_SOURCES = "the batch-status blocks at the end of the feature pages"


def batch_status_block(path, where):
    """Return the fields of the batch-status block of a feature page."""
    lines = read(path).splitlines()
    starts = [i for i, line in enumerate(lines) if line.startswith(BLOCK_START)]
    if len(starts) != 1:
        raise SourceError(f"{where}: one batch-status block expected, found {len(starts)}")
    start = starts[0]
    try:
        end = lines.index("-->", start)
    except ValueError:
        raise SourceError(f"{where}: the batch-status block has no closing line '-->'") from None
    fields = keyed_lines("\n".join(lines[start + 1:end]), BLOCK_KEYS, where)
    block = {}
    for key, values in fields.items():
        if len(values) > 1:
            raise SourceError(f"{where}: batch-status key {key} given {len(values)} times")
        if values:
            if "|" in values[0].replace("\\|", ""):
                raise SourceError(f"{where}: batch-status {key} holds a '|', which would split its table cell")
            block[key] = values[0]
        elif key in BLOCK_REQUIRED:
            raise SourceError(f"{where}: batch-status key {key} missing")
    for key in ("order", "next-rank"):
        if key in block and not block[key].isdigit():
            raise SourceError(f"{where}: batch-status {key} must be a whole number, got {block[key]}")
    return block


def features_readme(root):
    folder = os.path.join(root, "docs", "features")
    pages = []
    for name in sorted(os.listdir(folder)):
        if name.endswith(".md") and name != "README.md":
            path = os.path.join(folder, name)
            pages.append((name, batch_status_block(path, rel(root, path))))
    pages.sort(key=lambda page: (int(page[1]["order"]), page[0]))
    link = lambda name: f"[`{name}`]({name})"
    index = ["| Phase | Page | Modules | Requirements |", "|---|---|---|---|"]
    status = ["| Phase | Page | Batches | Done | Remaining |", "|---|---|---|---|---|"]
    for name, block in pages:
        index.append(f"| {block['phase']} | {link(name)} | {block['modules']} | {block['requirements']} |")
        status.append(f"| {block['phase']} | {link(name)} | {block['batches']} | {block['done']} "
                      f"| {block['remaining']} |")
    ranked = sorted((int(block["next-rank"]), int(block["order"]), name, block)
                    for name, block in pages if "next-rank" in block)
    following = ["Next batch, by rank (the pages whose `batch-status` block has a `next-rank`, with their "
                 "\"Remaining\" cell):"]
    for _, _, name, block in ranked:
        following += ["", f"- {link(name)}: {block['remaining']}"]
    if not ranked:
        following += ["", "- none: no page has a `next-rank`; the owner chooses the next batch."]
    return {"feature-pages": (index, FEATURES_SOURCES),
            "batch-status": (status, FEATURES_SOURCES),
            "next-batch": (following, FEATURES_SOURCES)}


# --- docs/engine-features.md: the area-state line under each area heading ---------------------------------------

AREA_STATE = re.compile(r"^<!-- area-state: (Specified|In progress|Available|Planned) \| phase: ([^|]+?) -->$")
AREA_STATES = ("Available", "In progress", "Specified", "Planned")
AREAS_SOURCES = "the area-state line under each area heading of this page"


def slug(title):
    """Return the anchor GitHub gives a heading."""
    return re.sub(r"[^a-z0-9 _-]", "", title.lower()).replace(" ", "-")


def engine_features(root):
    path = os.path.join(root, "docs", "engine-features.md")
    where = rel(root, path)
    lines = read(path).splitlines()
    areas = []
    for number, line in enumerate(lines):
        if line.startswith("<!-- area-state"):
            match = AREA_STATE.match(line)
            if not match:
                raise SourceError(f"{where}:{number + 1}: expected '<!-- area-state: <{' | '.join(AREA_STATES)}>"
                                  f" | phase: <phase> -->', got: {line[:80]}")
            if number == 0 or not lines[number - 1].startswith("## "):
                raise SourceError(f"{where}:{number + 1}: an area-state line comes right under its area heading")
            areas.append((lines[number - 1][3:].strip(), match.group(1), match.group(2)))
    table = ["| Area | State | Phase |", "|---|---|---|"]
    table += [f"| [{title}](#{slug(title)}) | {state} | {phase} |" for title, state, phase in areas]
    counts = [f"{sum(1 for area in areas if area[1] == state)} *{state}*" for state in AREA_STATES]
    summary = [f"Where the {len(areas)} areas stand (the table below): {', '.join(counts)}."]
    return {"area-summary": (summary, AREAS_SOURCES), "area-states": (table, AREAS_SOURCES)}


# --- Registry ------------------------------------------------------------------------------------------------------

GENERATORS = (
    (("docs", "features", "README.md"), features_readme),
    (("docs", "engine-features.md"), engine_features),
)


def regenerate(text, regions, where):
    """Return the text with the body of each region replaced; every region must appear once."""
    output = []
    seen = []
    lines = text.split("\n")
    index = 0
    while index < len(lines):
        match = BEGIN.match(lines[index])
        if not match:
            if END.match(lines[index]):
                raise SourceError(f"{where}:{index + 1}: generated:end without a generated:begin")
            output.append(lines[index])
            index += 1
            continue
        name = match.group(1)
        if name not in regions:
            raise SourceError(f"{where}:{index + 1}: unknown generated region {name}")
        if name in seen:
            raise SourceError(f"{where}:{index + 1}: generated region {name} appears twice")
        seen.append(name)
        end = index + 1
        while end < len(lines) and not END.match(lines[end]):
            if BEGIN.match(lines[end]):
                raise SourceError(f"{where}:{end + 1}: generated region {name} is not closed")
            end += 1
        if end == len(lines) or END.match(lines[end]).group(1) != name:
            raise SourceError(f"{where}:{index + 1}: generated region {name} is not closed by its own end line")
        content, sources = regions[name]
        begin_line, end_line = region_markers(name, sources)
        output += [begin_line, ""] + content + ["", end_line]
        index = end + 1
    missing = [name for name in regions if name not in seen]
    if missing:
        raise SourceError(f"{where}: generated region(s) missing: {', '.join(missing)}")
    return "\n".join(output)


def run(root, check_only):
    """Return (errors, stale or rewritten documents)."""
    root = os.path.abspath(root)
    errors = []
    changed = []
    for parts, generator in GENERATORS:
        path = os.path.join(root, *parts)
        where = rel(root, path)
        try:
            text = read(path)
            updated = regenerate(text, generator(root), where)
        except (SourceError, OSError) as error:
            errors.append(str(error))
            continue
        if updated != text:
            changed.append(where)
            if not check_only:
                write(path, updated)
    return errors, changed


def check(root):
    """Return the problems check-docs.py reports: invalid sources and stale regions."""
    errors, stale = run(root, True)
    return errors + [f"generated regions of {where} differ from their sources (hand-edited or stale): "
                     f"run {COMMAND}" for where in stale]


def main(arguments):
    check_only = "--check" in arguments
    paths = [argument for argument in arguments if argument != "--check"]
    root = paths[0] if paths else "."
    if check_only:
        problems = check(root)
        for problem in problems:
            print(f"  - {problem}")
        print(f"{len(problems)} problem(s) found." if problems else "OK: every generated region is up to date.")
        return 1 if problems else 0
    errors, changed = run(root, False)
    for error in errors:
        print(f"  - {error}")
    for where in changed:
        print(f"regenerated: {where}")
    if errors:
        print(f"{len(errors)} problem(s) found; the documents with an invalid source were left unchanged.")
        return 1
    if not changed:
        print("OK: every generated region was already up to date.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
