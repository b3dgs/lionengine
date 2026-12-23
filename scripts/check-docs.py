#!/usr/bin/env python3
"""Consistency checks for the documentation of the repository.

Usage (from the repository root):
    python3 -I scripts/check-docs.py [repository-root]

Standard library only. Exit code 0 when everything is consistent, 1 otherwise.

Checks:
  1. relative Markdown links point to existing files, and their anchor to a heading of the Markdown file they name;
  2. every Markdown file is reachable from README.md or CLAUDE.md (no orphan);
  3. every REQ-*, OQ-* and ADR-* reference is defined; an OQ-* number is defined by its file in docs/open-questions/ or,
     once closed, by the "resolution:" line of a decision or the last table of open-questions.md; a document of docs/
     cites the open ones only, but that table; the decision records and batch-history.md are frozen, so their OQ-*
     numbers are not checked;
  4. no duplicate REQ-* definition (OQ-*: check 12);
  5. requirements.md and traceability.md list exactly the same requirements,
     with the same priority and status;
  6. every document under docs/ declares a Status line near its top (a feature page: its State line, check 11);
  7. every feature page of docs/features/ is linked from docs/engine-features.md;
  8. no French accented character in the checked Markdown files (AGENTS.md section 0:
     repository content is English whatever the language of the request);
  9. every generated region of the shared documents is valid and equal to what its sources give
     (scripts/generate-docs.py, ADR-0218): a stale or hand-edited region fails; so does a stale file of the agent
     pack docs/agent-pack/ (scripts/generate-agent-pack.py, ADR-0405);
 10. every skill has an entry named after its folder for both tools (.agents/skills, .claude/skills);
 11. a feature page states the present (ADR-0497, docs/documentation.md): no section of a batch log or of a batch plan, a
     section "Editor impact" that is not empty, no date and no closed question; its head and its batch-status block are
     checked with the generated regions (check 9);
 12. open-questions.md holds the open questions only (ADR-0497): one section "## OQ-NNN: <subject>" per file of
     docs/open-questions/, none without its file, no question marked resolved and no row of a question but in the last
     table, the numbers closed without a record.
"""
import glob
import importlib.util
import os
import re
import sys

ROOTS = ("README.md", "CLAUDE.md")
# Keep the check scoped to the documentation and the engine and showcase agent entry points.
ENTRY_FILES = ("README.md", "AGENTS.md", "CLAUDE.md", "lionengine-showcase/AGENTS.md")
LINK = re.compile(r"\]\(([^)#\s]*)(?:#([^)\s]*))?\)")
HEADING = re.compile(r"^#{1,6} +(.*?)\s*$", re.M)
REQ_ROW = re.compile(
    r"^\| (REQ-[A-Z]+-\d+) \| .*? \| (Must|Should|Could) \| ([^|]+?) \| .* \|$"
)
REQ_ANY_ROW = re.compile(r"^\| (REQ-[A-Z]+-\d+) \|", re.M)
TRACE_ROW = re.compile(
    r"^\| (REQ-[A-Z]+-\d+) \| (Must|Should|Could) \| ([^|]+?) \|"
)
REQ_REF = re.compile(r"REQ-[A-Z]+-\d+")
OQ_REF = re.compile(r"OQ-\d+")
ADR_REF = re.compile(r"ADR-(\d{4})")
STATUS = re.compile(r"^(\*\*)?(- )?Status:", re.M)
# Accented letters that French uses and English documentation does not (AGENTS.md section 0).
FRENCH_ACCENT = re.compile("[àâäçéèêëîïôöùûüÀÂÄÇÉÈÊËÎÏÔÖÙÛÜ]")

# The questions of open-questions.md: a section of an open one, a mark of a closed one, the table of the numbers closed
# without a record.
OQ_SECTION = re.compile(r"^## (OQ-\d+): \S", re.M)
OQ_ROW = re.compile(r"^\| `?(OQ-\d+)`? \|", re.M)
OQ_RESOLVED = re.compile(r"\b(?:RESOLVED|ANSWERED|CLOSED)\b")
OQ_CLOSED_HEADING = "## Numbers used and closed without a record\n"
GENERATED_REGION = re.compile(r"^<!-- generated:begin .*?^<!-- generated:end .*?$", re.M | re.S)

# Sections a feature page no longer has (ADR-0497), with or without a parenthesis after their name.
GONE_SECTION = re.compile(r"^## (State|Batches|Acceptance criteria|Out of scope|Envisaged APIs|"
                          r"Envisaged APIs / contracts)(?: \(.*)?$", re.M)
EDITOR_IMPACT = re.compile(r"^## Editor impact\n+(?!#|<!--)\S", re.M)
DATE = re.compile(r"\b20\d\d-\d\d-\d\d\b")
# What is not prose: a fenced block, a code span, the target of a link.
NOT_PROSE = re.compile(r"^```.*?^```$|`[^`\n]*`|\]\([^)\n]*\)", re.M | re.S)


CLOSED_CITED = "question that is not open (cite the decision that closed it)"


def check_feature_page(text, open_ids):
    """Return what a feature page holds against the model of docs/documentation.md; open_ids are the open questions."""
    errors = [f"section '## {name}' of a batch log or plan (ADR-0497)" for name in GONE_SECTION.findall(text)]
    if not EDITOR_IMPACT.search(text):
        errors.append("no section '## Editor impact', or an empty one (write 'None' with the reason)")
    dates = sorted(set(DATE.findall(NOT_PROSE.sub("", text))))
    if dates:
        errors.append(f"date in a document of the present state (ADR-0497): {', '.join(dates)}")
    closed = sorted(set(OQ_REF.findall(text)) - open_ids)
    if closed:
        errors.append(f"{CLOSED_CITED}: {', '.join(closed)}")
    return errors


def check_questions(text, open_ids):
    """Return what open-questions.md holds against the open questions, whose files open_ids names."""
    head, _, table = GENERATED_REGION.sub("", text).partition(OQ_CLOSED_HEADING)
    sections = OQ_SECTION.findall(head)
    rows = OQ_ROW.findall(table)
    errors = [f"duplicate definition of {ident}" for ident in sorted(set(sections + rows))
              if (sections + rows).count(ident) > 1]
    errors += [f"no section '## {ident}: <subject>' for docs/open-questions/{ident}.txt"
               for ident in sorted(open_ids - set(sections))]
    errors += [f"section of {ident} without its file docs/open-questions/{ident}.txt"
               for ident in sorted(set(sections) - open_ids)]
    errors += [f"row of {ident}: an open question has a section, a closed one leaves the document (ADR-0497)"
               for ident in sorted(set(OQ_ROW.findall(head)))]
    errors += [f"{ident} is open and in the table of the numbers closed without a record"
               for ident in sorted(set(rows) & open_ids)]
    errors += [f"line {number}: a question marked resolved leaves the document (ADR-0497)"
               for number, line in enumerate(text.splitlines(), start=1) if OQ_RESOLVED.search(line)]
    return errors


def load_generator():
    """Load scripts/generate-docs.py from the folder of this script (python3 -I keeps it off sys.path)."""
    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "generate-docs.py")
    sys.dont_write_bytecode = True
    spec = importlib.util.spec_from_file_location("generate_docs", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def read(path):
    with open(path, encoding="utf-8") as handle:
        return handle.read()


def heading_anchors(text):
    """Return the anchors of the headings of a Markdown text, as GitHub makes them."""
    anchors, seen = set(), {}
    for title in HEADING.findall(text):
        title = re.sub(r"\[([^\]]*)\]\([^)]*\)", r"\1", title).replace("`", "").replace("*", "")
        slug = re.sub(r"[^\w\- ]", "", title.strip().lower()).replace(" ", "-")
        count = seen.get(slug, 0)
        seen[slug] = count + 1
        anchors.add(slug if count == 0 else f"{slug}-{count}")
    return anchors


def main(root):
    root = os.path.abspath(root)
    errors = []
    generator = load_generator()
    try:
        open_ids, closed_ids = generator.question_numbers(root)
        sources = True
    except (generator.SourceError, OSError):  # Reported by check 9.
        sources, open_ids, closed_ids = False, set(), set()
    md_files = [os.path.join(root, name) for name in ENTRY_FILES if os.path.isfile(os.path.join(root, name))]
    skills = {}
    for provider in (".agents", ".claude"):
        md_files.extend(glob.glob(os.path.join(glob.escape(root), provider, "skills", "*", "*.md")))
        entries = glob.glob(os.path.join(glob.escape(root), provider, "skills", "*", "SKILL.md"))
        skills[provider] = {os.path.basename(os.path.dirname(entry)) for entry in entries}
        for entry in entries:
            name = os.path.basename(os.path.dirname(entry))
            if not re.search(r"\A---\n(?:.*\n)*?name: " + re.escape(name) + r"\n(?:.*\n)*?---\n", read(entry)):
                errors.append(f"skill header without 'name: {name}': {os.path.relpath(entry, root)}")
    # Codex reads .agents/skills, Claude Code .claude/skills: every skill has an entry in both.
    for name in sorted(skills[".agents"] ^ skills[".claude"]):
        errors.append(f"skill present for one tool only (.agents/skills and .claude/skills): {name}")
    for dirpath, dirnames, filenames in os.walk(os.path.join(root, "docs")):
        dirnames[:] = [d for d in dirnames if not d.startswith(".")]
        for name in filenames:
            if name.endswith(".md"):
                md_files.append(os.path.join(dirpath, name))
    rel = lambda p: os.path.relpath(p, root)
    texts = {p: read(p) for p in md_files}

    # 1 and 2: links and orphans
    linked = set()
    anchors = {}
    for path, text in texts.items():
        for target, anchor in LINK.findall(text):
            if re.match(r"^[a-z]+:", target) or not target and not anchor:
                continue
            if not target:  # An anchor of the document itself.
                resolved = path
            elif target.startswith("/"):  # GitHub style: relative to the repository root
                resolved = os.path.normpath(os.path.join(root, target.lstrip("/")))
            else:
                resolved = os.path.normpath(os.path.join(os.path.dirname(path), target))
            if not os.path.exists(resolved):
                errors.append(f"broken link in {rel(path)}: {target}")
                continue
            if target:
                linked.add(resolved)
            if anchor and resolved.endswith(".md") and os.path.isfile(resolved):
                if resolved not in anchors:
                    anchors[resolved] = heading_anchors(texts[resolved] if resolved in texts else read(resolved))
                if anchor not in anchors[resolved]:
                    errors.append(f"broken anchor in {rel(path)}: {target}#{anchor}")
    roots = {os.path.join(root, r) for r in ROOTS}
    for path in sorted(set(md_files) - linked - roots):
        errors.append(f"orphan file (not linked from anywhere): {rel(path)}")

    docs_dir = os.path.join(root, "docs")
    features_dir = os.path.join(docs_dir, "features")
    pages = set()
    if sources and os.path.isdir(features_dir):
        pages = {os.path.join(features_dir, name) for name in generator.feature_page_names(root)}

    # 3 and 4: identifiers
    requirements = os.path.join(root, "docs", "requirements.md")
    open_questions = os.path.join(root, "docs", "open-questions.md")
    traceability = os.path.join(root, "docs", "traceability.md")
    decisions = os.path.join(root, "docs", "decisions")
    req_ids = REQ_ANY_ROW.findall(texts.get(requirements, ""))
    for ident in sorted({i for i in req_ids if req_ids.count(i) > 1}):
        errors.append(f"duplicate REQ definition: {ident}")
    adr_ids = set()
    if os.path.isdir(decisions):
        for name in os.listdir(decisions):
            match = re.match(r"^(\d{4})-.*\.md$", name)
            if match:
                adr_ids.add(match.group(1))
    known_oq = open_ids | closed_ids
    for path, text in texts.items():
        for ident in sorted(set(REQ_REF.findall(text)) - set(req_ids)):
            errors.append(f"undefined requirement {ident} in {rel(path)}")
        frozen = path.startswith(decisions + os.sep) or path == os.path.join(root, "docs", "batch-history.md")
        for ident in [] if frozen else sorted(set(OQ_REF.findall(text)) - known_oq):
            errors.append(f"undefined open question {ident} in {rel(path)}")
        for number in sorted(set(ADR_REF.findall(text)) - adr_ids):
            errors.append(f"undefined decision ADR-{number} in {rel(path)}")

        if path.startswith(docs_dir + os.sep) and not frozen and path not in pages:
            cited = text.partition(OQ_CLOSED_HEADING)[0] if path == open_questions else text
            closed = sorted(set(OQ_REF.findall(cited)) & closed_ids)
            if closed:
                errors.append(f"{rel(path)}: {CLOSED_CITED}: {', '.join(closed)}")

    # 5: requirements <-> traceability
    if requirements in texts and traceability in texts:
        defined = {}
        for line in texts[requirements].splitlines():
            match = REQ_ROW.match(line)
            if match:
                defined[match.group(1)] = (match.group(2), match.group(3).strip())
        traced = {}
        for line in texts[traceability].splitlines():
            match = TRACE_ROW.match(line)
            if match:
                traced[match.group(1)] = (match.group(2), match.group(3).strip())
        for ident in sorted(set(defined) - set(traced)):
            errors.append(f"{ident} missing from traceability.md")
        for ident in sorted(set(traced) - set(defined)):
            errors.append(f"{ident} in traceability.md but not an active requirement")
        for ident in sorted(set(defined) & set(traced)):
            if defined[ident] != traced[ident]:
                errors.append(
                    f"{ident}: requirements.md says {defined[ident]}, "
                    f"traceability.md says {traced[ident]}"
                )

    # 6: status headers
    for path, text in texts.items():
        if path.startswith(docs_dir + os.sep) and path not in pages:
            head = "\n".join(text.splitlines()[:8])
            if not STATUS.search(head):
                errors.append(f"no Status line near the top of {rel(path)}")

    # 7: every feature page is summarized in engine-features.md
    summary = os.path.join(root, "docs", "engine-features.md")
    if summary in texts and os.path.isdir(features_dir):
        summary_links = {
            os.path.normpath(os.path.join(os.path.dirname(summary), target))
            for target, _ in LINK.findall(texts[summary]) if target
        }
        for name in sorted(os.listdir(features_dir)):
            page = os.path.join(features_dir, name)
            if name.endswith(".md") and name != "README.md" and page not in summary_links:
                errors.append(f"feature page not linked from docs/engine-features.md: {rel(page)}")

    # 8: repository content is English (AGENTS.md section 0)
    for path, text in texts.items():
        for number, line in enumerate(text.splitlines(), start=1):
            found = sorted(set(FRENCH_ACCENT.findall(line)))
            if found:
                errors.append(
                    f"French accented character(s) {''.join(found)} in {rel(path)}:{number} "
                    "(repository content is English, AGENTS.md section 0)"
                )

    # 9: generated regions (ADR-0218)
    errors.extend(generator.check(root))

    # 11: the feature pages state the present (ADR-0497)
    for path in sorted(pages):
        errors.extend(f"{rel(path)}: {message}" for message in check_feature_page(texts[path], open_ids))

    # 12: open-questions.md holds the open questions only (ADR-0497)
    if sources and open_questions in texts:
        errors.extend(f"{rel(open_questions)}: {message}" for message in check_questions(texts[open_questions], open_ids))

    if errors:
        print(f"{len(errors)} problem(s) found:")
        for message in errors:
            print(f"  - {message}")
        return 1
    print(f"OK: {len(md_files)} Markdown files, {len(req_ids)} requirement rows, "
          f"{len(open_ids)} open question(s), {len(adr_ids)} ADR(s).")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "."))
