#!/usr/bin/env python3
"""Generator of the generated regions of the shared documents (ADR-0218).

Usage (from the repository root):
    python3 -I scripts/generate-docs.py [--check] [repository-root]

Standard library only. Without --check, rewrites every region that differs from its sources and lists the documents
it changed. With --check, changes nothing. Exit code 0 when every region is up to date (or was rewritten), 1 when a
source is invalid or, with --check, when a region is stale. scripts/check-docs.py runs the same check.

A generated region of a document sits between the lines
    <!-- generated:begin <name> ... -->
    <!-- generated:end <name> -->
and is never edited by hand: edit its sources, then run this script. Every document with regions carries the merge
driver merge=lionengine-docs in .gitattributes (scripts/merge-docs.py); the check fails otherwise, and on any
merge=union. Regions and their sources:
  docs/features/README.md   feature-pages, remaining-work: the lines "- State:", "- Modules:" and "- Requirements:" at
                            the head of each feature page of docs/features/, and the batch-status block at its end,
                            which gives its order (ADR-0497). The pages listed in docs/features/.present-state-pending
                            are read by the former keys of that block until they are rewritten;
  docs/engine-features.md   area-states, area-summary: the area-state line under each area heading of the same file;
  docs/decisions/README.md  accepted-decisions, proposed-decisions, supersession-map: one file per decision,
                            docs/decisions/index/NNNN.txt (its "index:" and "supersession:" lines), and the Status line
                            of the ADR, which places it in the accepted or the proposed list;
  docs/open-questions.md    open-now: one file per open question, docs/open-questions/OQ-NNN.txt (its "open:" line).
                            The "resolution:" lines of docs/decisions/index/NNNN.txt are checked and rendered nowhere: a
                            closed question is found there by its number, and one closed without a record in the last
                            table of the document;
  docs/api-index.md         index-by-task: one file per module part, docs/api-index/NNN-<part>.txt, holding its rows,
                            concatenated in file name order;
  docs/traceability.md      matrix: one file per requirement area, docs/traceability/NNN-<AREA>.txt, holding the rows of
                            that area and the addenda "+ REQ-<ID> | <column> | <text>" that extend a cell of any row.

It also regenerates the agent pack, the folder docs/agent-pack/ a game repository copies (ADR-0405): whole generated files,
written by scripts/generate-agent-pack.py from the API index, the guide, the build files and the public signatures of
the sources, so a change of a public signature makes the pack stale as a change of a source of a region does.
"""
import importlib.util
import os
import re
import sys

BEGIN = re.compile(r"^<!-- generated:begin ([a-z-]+)(?: .*)? -->$")
END = re.compile(r"^<!-- generated:end ([a-z-]+) -->$")
COMMAND = "python3 -I scripts/generate-docs.py"
MERGE_DRIVER = "lionengine-docs"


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


# --- docs/features/README.md: the head and the batch-status block of each feature page (ADR-0497) ----------------

BLOCK_START = "<!-- batch-status"
BLOCK_KEYS = ("order", "next-rank")
# The keys of a page not rewritten yet, listed in PENDING_FILE: removed with that file.
OLD_BLOCK_KEYS = ("order", "phase", "modules", "requirements", "batches", "done", "remaining", "next-rank")
HEAD_LINE = re.compile(r"^- (State|Modules|Requirements): *(.*)$")
PAGE_STATE = re.compile(r"Available|Specified|In progress: \S.*")
PENDING_FILE = ("docs", "features", ".present-state-pending")
FEATURES_SOURCES = "the head and the batch-status block of each feature page"


def feature_page_names(root):
    """Return the file names of the feature pages, in name order."""
    return sorted(name for name in os.listdir(os.path.join(root, "docs", "features"))
                  if name.endswith(".md") and name != "README.md")


def pending_pages(root):
    """Return the names of the feature pages not rewritten to the present state yet, one per line of PENDING_FILE."""
    path = os.path.join(root, *PENDING_FILE)
    if not os.path.exists(path):
        return set()
    where = "/".join(PENDING_FILE)
    names = [line.strip() for line in read(path).splitlines() if line.strip()]
    if not names:
        raise SourceError(f"{where}: no page is left to rewrite: delete this file")
    known = set(feature_page_names(root))
    for name in names:
        if name not in known:
            raise SourceError(f"{where}: no feature page docs/features/{name}")
        if names.count(name) > 1:
            raise SourceError(f"{where}: {name} is listed twice")
    return set(names)


def check_table_cell(value, where):
    if "|" in value.replace("\\|", ""):
        raise SourceError(f"{where} holds a '|', which would split its table cell")


def batch_status_block(text, where, keys, optional=("next-rank",)):
    """Return the fields of the batch-status block of a feature page: every key but the optional ones is required."""
    lines = text.splitlines()
    starts = [i for i, line in enumerate(lines) if line.startswith(BLOCK_START)]
    if len(starts) != 1:
        raise SourceError(f"{where}: one batch-status block expected, found {len(starts)}")
    start = starts[0]
    try:
        end = lines.index("-->", start)
    except ValueError:
        raise SourceError(f"{where}: the batch-status block has no closing line '-->'") from None
    fields = keyed_lines("\n".join(lines[start + 1:end]), keys, f"{where}, batch-status block")
    block = {}
    for key, values in fields.items():
        if len(values) > 1:
            raise SourceError(f"{where}: batch-status key {key} given {len(values)} times")
        if values:
            check_table_cell(values[0], f"{where}: batch-status {key}")
            block[key] = values[0]
        elif key not in optional:
            raise SourceError(f"{where}: batch-status key {key} missing")
    for key in ("order", "next-rank"):
        if key in block and not block[key].isdigit():
            raise SourceError(f"{where}: batch-status {key} must be a whole number, got {block[key]}")
    return block


def feature_page(text, where):
    """Return the fields of a feature page: state, modules and requirements from its head, order from its block."""
    fields = {}
    for line in text.splitlines():
        if line.startswith("## "):
            break
        match = HEAD_LINE.match(line)
        if match:
            key = match.group(1).lower()
            if key in fields:
                raise SourceError(f"{where}: two lines '- {match.group(1)}:' in the head of the page")
            check_table_cell(match.group(2), f"{where}: the line '- {match.group(1)}:'")
            fields[key] = match.group(2).strip()
    for key in ("State", "Modules", "Requirements"):
        if not fields.get(key.lower()):
            raise SourceError(f"{where}: no line '- {key}: ...' in the head of the page")
    if not PAGE_STATE.fullmatch(fields["state"]):
        raise SourceError(f"{where}: the state is 'Available', 'Specified' or 'In progress: <what is missing>', got: "
                          f"{fields['state'][:80]}")
    fields.update(batch_status_block(text, where, BLOCK_KEYS))
    if "next-rank" in fields and fields["state"] == "Available":
        raise SourceError(f"{where}: a next-rank on an Available page, which has nothing left to do")
    return fields


def old_feature_page(text, where):
    """Return the fields of a page not rewritten yet, its state read from the "remaining" key of its former block."""
    if not re.search(r"^done: ", text, re.M):
        raise SourceError(f"{where}: rewritten to the present state, so take it off {'/'.join(PENDING_FILE)}")
    block = batch_status_block(text, where, OLD_BLOCK_KEYS)
    left = block["remaining"]
    block["state"] = "Available" if left.startswith("none") else f"In progress: {left}"
    return block


def features_readme(root):
    pending = pending_pages(root)
    pages = []
    for name in feature_page_names(root):
        text = read(os.path.join(root, "docs", "features", name))
        fields = (old_feature_page if name in pending else feature_page)(text, f"docs/features/{name}")
        pages.append((name, fields))
    pages.sort(key=lambda page: (int(page[1]["order"]), page[0]))
    index = ["| Page | State | Modules | Requirements |", "|---|---|---|---|"]
    index += [f"| [`{name}`]({name}) | {fields['state'].split(':')[0]} | {fields['modules']} "
              f"| {fields['requirements']} |" for name, fields in pages]
    # The pages with a rank come first, by rank, then the others in the order of the table.
    unfinished = sorted((page for page in pages if page[1]["state"] != "Available"),
                        key=lambda page: ("next-rank" not in page[1], int(page[1].get("next-rank", 0))))
    left = [f"- [`{name}`]({name}): {fields['state']}" for name, fields in unfinished]
    return {"feature-pages": (index, FEATURES_SOURCES),
            "remaining-work": (left or ["None: every page is *Available*."], FEATURES_SOURCES)}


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


# --- docs/decisions/README.md: one index file per decision ----------------------------------------------------------

ADR_FILE = re.compile(r"^(\d{4})-.+\.md$")
ADR_STATUS = re.compile(r"^- Status: ([A-Z]+)", re.M)
INDEX_KEYS = ("index", "supersession", "resolution")
DECISIONS_SOURCES = "docs/decisions/index/NNNN.txt and the Status line of each ADR"


def decision_entries(root):
    """Return [(number, file name, status, {key: [lines]})] in number order, checking one index file per ADR."""
    folder = os.path.join(root, "docs", "decisions")
    index_folder = os.path.join(folder, "index")
    adrs = {}
    for name in os.listdir(folder):
        match = ADR_FILE.match(name)
        if match:
            if match.group(1) in adrs:
                raise SourceError(f"docs/decisions: two ADR files numbered {match.group(1)}")
            adrs[match.group(1)] = name
    indexes = {name[:-len(".txt")] for name in os.listdir(index_folder) if name.endswith(".txt")}
    for number in sorted(set(indexes) - set(adrs)):
        raise SourceError(f"docs/decisions/index/{number}.txt has no ADR file docs/decisions/{number}-*.md")
    entries = []
    for number in sorted(adrs):
        name = adrs[number]
        where = f"docs/decisions/index/{number}.txt"
        if number not in indexes:
            raise SourceError(f"{where} missing: every ADR has its index file (ADR-0218)")
        fields = keyed_lines(read(os.path.join(index_folder, number + ".txt")), INDEX_KEYS, where)
        if len(fields["index"]) != 1:
            raise SourceError(f"{where}: one index line expected, found {len(fields['index'])}")
        prefixes = {"index": f"- [`ADR-{number}`]({name}) — ",
                    "supersession": f"| [`ADR-{number}`]({name}) | ",
                    "resolution": f"| [ADR-{number}](decisions/{name})"}
        for key, prefix in prefixes.items():
            for line in fields[key]:
                if not line.startswith(prefix):
                    raise SourceError(f"{where}: a {key} line starts with '{prefix}', got: {line[:80]}")
        for line in fields["supersession"]:
            check_cells(line, 3, where)
        for line in fields["resolution"]:
            check_cells(line, 4, where)
        status = ADR_STATUS.search("\n".join(read(os.path.join(folder, name)).splitlines()[:10]))
        if not status:
            raise SourceError(f"docs/decisions/{name}: no '- Status:' line in its first lines")
        entries.append((number, name, status.group(1), fields))
    return entries


ADR_LINK = re.compile(r"\[`ADR-(\d{4})`\]\([^)]*\)")
ADR_NUMBER = re.compile(r"ADR-(\d{4})")
ADR_RANGE = re.compile(r"ADR-(\d{4}) to ADR-(\d{4})")


def replaced_decisions(cell, scope):
    """Return ({numbers the "Replaces" cell names}, whole) for a supersession row.

    A record is replaced whole when the cell is its link alone and the scope cell starts with "whole decision";
    any other row (a decision or a section of the record, "in part", several records) replaces a part of each.
    """
    plain = ADR_LINK.sub(lambda match: "ADR-" + match.group(1), cell)
    numbers = set(ADR_NUMBER.findall(plain))
    for first, last in ADR_RANGE.findall(plain):
        numbers.update(f"{number:04d}" for number in range(int(first), int(last) + 1))
    whole = ADR_LINK.fullmatch(cell.strip()) is not None and scope.strip().lower().startswith("whole decision")
    return numbers, whole


def superseded_notes(entries):
    """Return {number: " Superseded ... ."}: what the map says of each older decision, for its item of the lists."""
    whole, part = {}, {}
    for number, _name, _status, fields in entries:
        for line in fields["supersession"]:
            cells = line.strip().strip("|").split("|")
            numbers, entire = replaced_decisions(cells[1], cells[2])
            for older in numbers - {number}:
                later = (whole if entire else part).setdefault(older, [])
                if number not in later:
                    later.append(number)
    notes = {}
    for older in sorted(set(whole) | set(part)):
        note = ""
        if older in whole:
            note += " Superseded by " + ", ".join("ADR-" + later for later in whole[older]) + "."
        in_part = [later for later in part.get(older, []) if later not in whole.get(older, [])]
        if in_part:
            note += " Superseded in part by " + ", ".join("ADR-" + later for later in in_part) + "."
        notes[older] = note
    return notes


def decisions_readme(root):
    accepted, proposed = [], []
    supersessions = ["| Later ADR | Replaces | Scope of the replacement |", "|---|---|---|"]
    entries = decision_entries(root)
    notes = superseded_notes(entries)
    for number, name, status, fields in entries:
        items = [line + notes.get(number, "") for line in fields["index"]]
        if status == "ACCEPTED":
            accepted += items
        elif status == "PROPOSED":
            proposed += items
        else:
            raise SourceError(f"docs/decisions/{name}: status {status} has no list in docs/decisions/README.md "
                              "(an ADR stays ACCEPTED when superseded, with a row in the supersession map)")
        supersessions += fields["supersession"]
    return {"accepted-decisions": (accepted, DECISIONS_SOURCES),
            "proposed-decisions": (proposed or ["None at the moment."], DECISIONS_SOURCES),
            "supersession-map": (supersessions, DECISIONS_SOURCES)}


# --- docs/open-questions.md: one file per open question ------------------------------------------------------------

OQ_FILE = re.compile(r"^OQ-(\d{3,})\.txt$")
OQ_NUMBER = re.compile(r"OQ-(\d{3,})")
OQ_RANGE = re.compile(r"OQ-(\d{3,}) to OQ-(\d{3,})")
# A row of the last table of open-questions.md: a number used, and closed by no decision record.
OQ_CLOSED_ROW = re.compile(r"^\| (OQ-\d{3,}) \|", re.M)


def question_identifiers(text):
    """Return the identifiers a text names, the ranges "OQ-001 to OQ-008" spelled out."""
    found = {"OQ-" + number for number in OQ_NUMBER.findall(text)}
    for first, last in OQ_RANGE.findall(text):
        found.update(f"OQ-{number:03d}" for number in range(int(first), int(last) + 1))
    return found


def question_numbers(root):
    """Return (open, closed): the identifiers of the open questions, and those the "resolution:" lines of the decisions
    name or the last table of open-questions.md holds. A number of either set is never given again."""
    folder = os.path.join(root, "docs", "open-questions")
    opened = {"OQ-" + match.group(1) for match in map(OQ_FILE.match, os.listdir(folder)) if match}
    closed = set(OQ_CLOSED_ROW.findall(read(os.path.join(root, "docs", "open-questions.md"))))
    for _, _, _, fields in decision_entries(root):
        for line in fields["resolution"]:
            closed |= question_identifiers(line)
    return opened, closed - opened


def open_questions(root):
    folder = os.path.join(root, "docs", "open-questions")
    questions = []
    for name in os.listdir(folder):
        match = OQ_FILE.match(name)
        if name == "README.md":
            continue
        if not match:
            raise SourceError(f"docs/open-questions/{name}: only files OQ-NNN.txt belong here")
        questions.append((int(match.group(1)), match.group(1), name))
    rows = ["| ID | Subject | State | Needed by |", "|---|---|---|---|"]
    for _, number, name in sorted(questions):
        where = f"docs/open-questions/{name}"
        fields = keyed_lines(read(os.path.join(folder, name)), ("open",), where)
        if len(fields["open"]) != 1:
            raise SourceError(f"{where}: one open line expected (delete the file once the question is closed)")
        line = fields["open"][0]
        if not line.startswith(f"| `OQ-{number}` | "):
            raise SourceError(f"{where}: the open line starts with '| `OQ-{number}` | ', got: {line[:80]}")
        check_cells(line, 4, where)
        rows.append(line)
    return {"open-now": (rows, "the files docs/open-questions/OQ-NNN.txt")}


# --- docs/api-index.md: one file per module part ------------------------------------------------------------------

API_HEADER = ("| Task | Module | Entry-point types | Example to copy | Since | Notes (units, lifecycle, capability) |",
              "|---|---|---|---|---|---|")
PART_FILE = re.compile(r"^\d{3}[a-z]?-[A-Za-z0-9-]+\.txt$")


def part_files(root, *parts):
    """Return the (path, name) of the part files of a folder, in name order."""
    folder = os.path.join(root, *parts)
    names = sorted(name for name in os.listdir(folder) if name != "README.md")
    for name in names:
        if not PART_FILE.match(name):
            raise SourceError(f"{'/'.join(parts)}/{name}: a part file is named NNN-<part>.txt (NNN gives the order)")
    return [(os.path.join(folder, name), name) for name in names]


def api_index(root):
    rows = list(API_HEADER)
    for path, name in part_files(root, "docs", "api-index"):
        where = f"docs/api-index/{name}"
        for line in read(path).splitlines():
            if line.strip():
                check_cells(line, 6, where)
                rows.append(line)
    return {"index-by-task": (rows, "the files docs/api-index/NNN-<part>.txt")}


# --- docs/traceability.md: one file per requirement area, with addenda ----------------------------------------------

TRACE_HEADER = ("| Requirement | Priority | Status | ADR | Still open | Tests | Verification state |",
                "|---|---|---|---|---|---|---|")
TRACE_AREA = re.compile(r"^\d{3}[a-z]?-([A-Z0-9]+)\.txt$")
ADDENDUM = re.compile(r"^\+ (REQ-[A-Z0-9]+-\d+) \| (ADR|Still open|Tests) \| (.+)$")
ADDENDUM_SEPARATORS = {"ADR": ", ", "Still open": ", ", "Tests": "; "}


def traceability(root):
    rows = []
    addenda = []
    for path, name in part_files(root, "docs", "traceability"):
        where = f"docs/traceability/{name}"
        area = TRACE_AREA.match(name)
        if not area:
            raise SourceError(f"{where}: a part file is named NNN-<AREA>.txt after the area of its requirements")
        for number, line in enumerate(read(path).splitlines(), start=1):
            if not line.strip():
                continue
            if line.startswith("+"):
                match = ADDENDUM.match(line)
                if not match or "|" in match.group(3).replace("\\|", ""):
                    raise SourceError(f"{where}:{number}: an addendum is '+ REQ-<ID> | <ADR, Still open or Tests> | "
                                      f"<text>', got: {line[:80]}")
                addenda.append((match.groups(), f"{where}:{number}"))
                continue
            check_cells(line, 7, f"{where}:{number}")
            if not line.startswith(f"| REQ-{area.group(1)}-"):
                raise SourceError(f"{where}:{number}: only rows of REQ-{area.group(1)}-* belong to this file")
            rows.append(cells(line))
    by_id = {}
    for row in rows:
        if row[0] in by_id:
            raise SourceError(f"docs/traceability: {row[0]} has two rows")
        by_id[row[0]] = row
    column = {"ADR": 3, "Still open": 4, "Tests": 5}
    for (ident, name, text), where in addenda:
        if ident not in by_id:
            raise SourceError(f"{where}: no row of {ident} to extend")
        row = by_id[ident]
        index = column[name]
        row[index] = text if row[index] == "—" else row[index] + ADDENDUM_SEPARATORS[name] + text
    lines = list(TRACE_HEADER) + ["| " + " | ".join(row) + " |" for row in rows]
    return {"matrix": (lines, "the files docs/traceability/NNN-<AREA>.txt")}


# --- Registry ------------------------------------------------------------------------------------------------------

GENERATORS = (
    (("docs", "features", "README.md"), features_readme),
    (("docs", "engine-features.md"), engine_features),
    (("docs", "decisions", "README.md"), decisions_readme),
    (("docs", "open-questions.md"), open_questions),
    (("docs", "api-index.md"), api_index),
    (("docs", "traceability.md"), traceability),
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


def load_pack_generator():
    """Load scripts/generate-agent-pack.py from the folder of this script (python3 -I keeps it off sys.path)."""
    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "generate-agent-pack.py")
    sys.dont_write_bytecode = True
    spec = importlib.util.spec_from_file_location("generate_agent_pack", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def run(root, check_only):
    """Return (errors, stale or rewritten documents), the files of the agent pack included."""
    root = os.path.abspath(root)
    errors, changed = run_regions(root, check_only)
    pack_errors, pack_changed = load_pack_generator().run(root, check_only)
    return errors + pack_errors, changed + pack_changed


def run_regions(root, check_only):
    """Return (errors, stale or rewritten documents) of the documents with generated regions."""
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


def check_attributes(root):
    """Return the problems of .gitattributes: every generated document uses the merge driver, and only those."""
    path = os.path.join(os.path.abspath(root), ".gitattributes")
    declared = set()
    if os.path.exists(path):
        for line in read(path).splitlines():
            fields = line.split("#", 1)[0].split()
            if len(fields) == 2 and fields[1] == f"merge={MERGE_DRIVER}":
                declared.add(fields[0])
            elif any(field.startswith("merge=union") for field in fields):
                return [f".gitattributes: merge=union is not allowed ({line.strip()}, ADR-0218)"]
    expected = {"/".join(parts) for parts, _ in GENERATORS}
    return ([f".gitattributes: {path} has generated regions but no 'merge={MERGE_DRIVER}'"
             for path in sorted(expected - declared)]
            + [f".gitattributes: {path} has 'merge={MERGE_DRIVER}' but no generated regions"
               for path in sorted(declared - expected)])


def check(root):
    """Return the problems check-docs.py reports: invalid sources, stale regions and the merge attributes."""
    errors, stale = run_regions(os.path.abspath(root), True)
    return errors + [f"generated regions of {where} differ from their sources (hand-edited or stale): "
                     f"run {COMMAND}" for where in stale] + check_attributes(root) + load_pack_generator().check(root)


def main(arguments):
    check_only = "--check" in arguments
    paths = [argument for argument in arguments if argument != "--check"]
    root = paths[0] if paths else "."
    if check_only:
        problems = check(root)
        for problem in problems:
            print(f"  - {problem}")
        print(f"{len(problems)} problem(s) found." if problems
              else "OK: every generated region and the agent pack are up to date.")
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
        print("OK: every generated region and the agent pack were already up to date.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
