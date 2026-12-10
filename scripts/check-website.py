#!/usr/bin/env python3
"""Consistency check of the tutorial website (ADR-0338).

Usage (from the repository root):
    python3 -I scripts/check-website.py [repository-root]
    python3 -I scripts/check-website.py --source-hash website/src/<page>.md

Standard library only, no Node.js: it runs in the engine build too, so that an engine change that breaks the website
fails there. Exit code 0 when the website is consistent, 1 otherwise. With --source-hash, prints the value of the
"source" front-matter key that a translation of that English page carries (decision 9 of ADR-0338).

Checks (website/src, every Markdown page):
  1. every snippet include (<<< @/path#region) names an existing file of lionengine-examples/src/main/java and a
     region of it, opened by "// #region <name>" and closed by "// #endregion <name>" once; never a whole file;
  2. every page has a front-matter with "title" and "description"; every class of its "examples" list is a class of
     lionengine-examples/src/main/java;
  3. every type named alone in a code span (`TypeName`) is a type of the sources or of docs/api-index.md;
  4. every image exists under website/src/public; a screenshot (/shots/) has an alternative text;
  5. every English page has a translation in each language of the configuration (TRANSLATIONS of
     website/.vitepress/config.mts), every translation has its English page, carries the hash of the current English
     page in "source", and includes the same regions and images;
  6. no English page holds a French accented character.
"""
import hashlib
import os
import re
import sys

PAGES = os.path.join("website", "src")
PUBLIC = os.path.join(PAGES, "public")
CONFIG = os.path.join("website", ".vitepress", "config.mts")
EXAMPLES = os.path.join("lionengine-examples", "src", "main", "java")
API_INDEX = os.path.join("docs", "api-index.md")

FRONT_MATTER = re.compile(r"\A---\r?\n(.*?)\r?\n---\r?\n", re.S)
KEY = re.compile(r"^([A-Za-z][\w-]*):\s*(.*)$")
LIST_ITEM = re.compile(r"^\s+-\s+(.+)$")
INCLUDE = re.compile(r"^<<<\s+(\S+?)(?:\s*\[[^\]]*\])?\s*$", re.M)
INCLUDE_PARTS = re.compile(r"^@/([^#{\s]+)(?:#([A-Za-z0-9_-]+))?(?:\{[^}]*\})?$")
REGION = re.compile(r"^\s*//\s*#(region|endregion)\s+([A-Za-z0-9_-]+)\s*$")
IMAGE = re.compile(r"!\[([^\]]*)\]\(([^)\s]+)(?:\s+\"[^\"]*\")?\)")
FRONT_IMAGE = re.compile(r"^\s+src:\s*(\S+)\s*$", re.M)
CODE_SPAN = re.compile(r"(?<!`)`([^`\n]+)`(?!`)")
TYPE_NAME = re.compile(r"^([A-Z][A-Za-z0-9]*[a-z][A-Za-z0-9]*)(?:\.[A-Z][A-Za-z0-9]*)*$")
FENCE = re.compile(r"^(```|:::).*?$.*?^\1\s*$", re.M | re.S)
TRANSLATIONS = re.compile(r"^const TRANSLATIONS\s*=\s*\[([^\]]*)\]", re.M)
SLUG = re.compile(r"^(index|\d{2}-[a-z0-9-]+)\.md$")
FRENCH_ACCENT = re.compile("[àâäçéèêëîïôöùûüÀÂÄÇÉÈÊËÎÏÔÖÙÛÜ]")
HASH_LENGTH = 12


def read(path):
    with open(path, encoding="utf-8") as handle:
        return handle.read()


def source_hash(path):
    """Return the hash of an English page that its translations carry in "source"."""
    with open(path, "rb") as handle:
        return hashlib.sha256(handle.read()).hexdigest()[:HASH_LENGTH]


def front_matter(text):
    """Return the top-level keys of a front-matter: a string, or a list for a key followed by "- item" lines."""
    match = FRONT_MATTER.match(text)
    if not match:
        return None
    keys = {}
    current = None
    for line in match.group(1).splitlines():
        key = KEY.match(line)
        if key:
            current = key.group(1)
            keys[current] = key.group(2).strip().strip("'\"") or []
            continue
        item = LIST_ITEM.match(line)
        if item and current is not None and isinstance(keys[current], list):
            keys[current].append(item.group(1).strip().strip("'\""))
    return keys


def java_types(root):
    """Return the simple names of the Java types of the repository sources (file names)."""
    names = set()
    for directory, dirnames, files in os.walk(root):
        dirnames[:] = [d for d in dirnames if not d.startswith(".") and d not in ("target", "node_modules", "website")]
        names.update(f[:-5] for f in files if f.endswith(".java"))
    return names


def regions(path, errors, where):
    """Return the regions of a source file, checking that each is opened and closed once."""
    opened, closed = {}, {}
    for number, line in enumerate(read(path).splitlines(), 1):
        marker = REGION.match(line)
        if marker:
            target = opened if marker.group(1) == "region" else closed
            if marker.group(2) in target:
                errors.append(f"{where}: region '{marker.group(2)}' marked twice in {path}")
            target[marker.group(2)] = number
    for name, start in opened.items():
        if name not in closed or closed[name] < start:
            errors.append(f"{where}: region '{name}' of {path} is not closed after line {start}")
    return set(opened)


def check_page(root, path, text, ctx, errors):
    """Check one page; return its included regions and images, for the comparison of the translations."""
    where = os.path.relpath(path, root)
    keys = front_matter(text)
    if keys is None:
        errors.append(f"{where}: no front-matter")
        keys = {}
    for key in ("title", "description"):
        if not keys.get(key):
            errors.append(f"{where}: no \"{key}\" in the front-matter")
    examples = keys.get("examples", [])
    for example in examples if isinstance(examples, list) else [examples]:
        if example not in ctx["examples"]:
            errors.append(f"{where}: example class '{example}' is not in {EXAMPLES}")

    includes = []
    for target in INCLUDE.findall(text):
        parts = INCLUDE_PARTS.match(target)
        if not parts:
            errors.append(f"{where}: include '{target}' is not of the form <<< @/path#region")
            continue
        file = os.path.normpath(os.path.join(root, PAGES, parts.group(1)))
        rel = os.path.relpath(file, root)
        includes.append(f"{rel.replace(os.sep, '/')}#{parts.group(2)}")
        if not rel.replace(os.sep, "/").startswith(EXAMPLES.replace(os.sep, "/") + "/"):
            errors.append(f"{where}: include '{target}' is not a file of {EXAMPLES}")
        elif not os.path.isfile(file):
            errors.append(f"{where}: included file {rel} does not exist")
        elif not parts.group(2):
            errors.append(f"{where}: include '{target}' names no region (a whole file is never included)")
        elif parts.group(2) not in regions(file, errors, where):
            errors.append(f"{where}: region '{parts.group(2)}' does not exist in {rel}")

    prose = FENCE.sub("", text[FRONT_MATTER.match(text).end():] if FRONT_MATTER.match(text) else text)
    for span in CODE_SPAN.findall(prose):
        name = TYPE_NAME.match(span.strip())
        if name and name.group(1) not in ctx["types"] and name.group(1) not in ctx["api_index"]:
            errors.append(f"{where}: `{span}` is not a type of the sources nor of {API_INDEX}")

    images = []
    for alt, src in IMAGE.findall(text):
        images.append(src)
        if src.startswith("/shots/") and not alt.strip():
            errors.append(f"{where}: screenshot {src} has no alternative text")
    images += FRONT_IMAGE.findall(text)
    for src in images:
        if re.match(r"^[a-z]+:", src):
            continue
        if not src.startswith("/") or not os.path.isfile(os.path.join(root, PUBLIC, src.lstrip("/"))):
            errors.append(f"{where}: image {src} does not exist under {PUBLIC}")
    return keys, sorted(includes), sorted(set(images))


def main(root):
    root = os.path.abspath(root)
    errors = []
    pages_root = os.path.join(root, PAGES)
    if not os.path.isdir(pages_root):
        print(f"OK: no {PAGES} folder.")
        return 0
    config = read(os.path.join(root, CONFIG))
    languages = re.findall(r"'([a-z]{2}(?:-[A-Z]{2})?)'", (TRANSLATIONS.search(config) or [None, ""])[1])
    if not TRANSLATIONS.search(config):
        errors.append(f"{CONFIG}: no TRANSLATIONS list")
    examples_root = os.path.join(root, EXAMPLES)
    ctx = {
        "examples": {f[:-5] for _, _, files in os.walk(examples_root) for f in files if f.endswith(".java")},
        "types": java_types(root),
        "api_index": set(re.findall(r"`([A-Z][A-Za-z0-9]*)", read(os.path.join(root, API_INDEX)))),
    }

    pages = {}
    for directory, dirnames, files in os.walk(pages_root):
        dirnames[:] = [d for d in dirnames if d != "public" and not d.startswith(".")]
        for name in files:
            if name.endswith(".md"):
                path = os.path.join(directory, name)
                rel = os.path.relpath(path, pages_root).replace(os.sep, "/")
                if not SLUG.match(name):
                    errors.append(f"{PAGES}/{rel}: a page is named index.md or NN-slug.md")
                pages[rel] = path

    english = {rel: path for rel, path in pages.items() if rel.split("/")[0] not in languages}
    results = {}
    for rel, path in sorted(pages.items()):
        text = read(path)
        results[rel] = check_page(root, path, text, ctx, errors)
        if rel in english:
            for number, line in enumerate(text.splitlines(), 1):
                found = sorted(set(FRENCH_ACCENT.findall(line)))
                if found:
                    errors.append(f"{PAGES}/{rel}:{number}: French accented character(s) {''.join(found)} in an "
                                  "English page")

    for lang in languages:
        for rel, path in sorted(english.items()):
            translated = f"{lang}/{rel}"
            if translated not in pages:
                errors.append(f"{PAGES}/{rel}: no translation {PAGES}/{translated}")
                continue
            keys, includes, images = results[translated]
            expected = source_hash(path)
            if keys.get("source") != expected:
                errors.append(f"{PAGES}/{translated}: \"source\" is {keys.get('source') or 'missing'}, the English page "
                              f"is now {expected}: translate its changes, then set the new value")
            if includes != results[rel][1]:
                errors.append(f"{PAGES}/{translated}: includes other regions than its English page")
            if images != results[rel][2]:
                errors.append(f"{PAGES}/{translated}: shows other images than its English page")
        for rel in sorted(pages):
            if rel.startswith(lang + "/") and rel[len(lang) + 1:] not in english:
                errors.append(f"{PAGES}/{rel}: no English page {PAGES}/{rel[len(lang) + 1:]}")

    if errors:
        print(f"{len(errors)} problem(s) found:")
        for message in errors:
            print(f"  - {message}")
        return 1
    print(f"OK: {len(english)} English page(s), {len(pages) - len(english)} translated page(s) "
          f"({', '.join(languages) or 'no translation'}).")
    return 0


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "--source-hash":
        print(source_hash(sys.argv[2]))
        sys.exit(0)
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "."))
