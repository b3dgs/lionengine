#!/usr/bin/env python3
"""Generator of the agent pack: the compact description of the engine a game repository copies (ADR-0405).

Usage (from the repository root):
    python3 -I scripts/generate-agent-pack.py [--check] [repository-root]

Standard library only. Without --check, rewrites the generated files of docs/agent-pack/ that differ from their sources,
removes those that have no source any more and lists what it changed. With --check, changes nothing. Exit code 0 when
the pack is up to date (or was rewritten), 1 when a source is invalid or, with --check, when a file is stale.
scripts/generate-docs.py runs this generator and scripts/check-docs.py this check, so the one command of the shared
documents covers the pack too.

The pack is the folder docs/agent-pack/. One file is written by hand, docs/agent-pack/SKILL.md (the entry an agent reads first:
rules, reading order). The folder sits under docs/ so that a change of it stays a documentation change for the build
tiers (scripts/build-tier.py). Every other file is generated and never edited by hand:
  docs/agent-pack/tasks.md            one line per task of the API index: module, entry-point types, example
                                 (docs/api-index/NNN-<part>.txt, the editor part included, ADR-0423);
  docs/agent-pack/areas/<part>.md     the same rows of one part with their notes: units, lifecycle, signatures in prose;
  docs/agent-pack/guide.md            docs/how-the-engine-works.md then docs/game-development-guide.md, their relative
                                 links turned into plain text (the pack is read outside this repository);
  docs/agent-pack/modules.md          the Maven and Gradle modules a game depends on, with their engine dependencies
                                 (the pom.xml files and android/*/build.gradle.kts, ios/*/build.gradle.kts,
                                 web/*/build.gradle.kts);
  docs/agent-pack/api/<module>.txt    the public types of a module with their public constructors, methods and constants,
                                 and the protected ones of a class that a game may extend, read from its sources
                                 (src/main/java), one member per line;
  docs/agent-pack/examples.txt        the path of every class of the examples, to read one without a checkout.
"""
import os
import re
import sys

PACK = "docs/agent-pack"
HAND_WRITTEN = ("SKILL.md",)
COMMAND = "python3 -I scripts/generate-docs.py"
NOTICE = "Generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate."
STATUS = f"**Status: VALIDATED \u2014 {NOTICE[0].lower()}{NOTICE[1:-1]} with `python3 -I scripts/generate-docs.py`.**"
# Modules that are demonstrations, not what a game or its editor launcher is written with.
NOT_FOR_GAMES = ("lionengine-examples", "lionengine-showcase", "lionengine-showcase-editor")
# Desktop tools: only the editor launcher of a game depends on them (ADR-0423).
EDITOR_MODULES = ("lionengine-editor", "lionengine-editor-swing")
ANDROID_MODULES = ("audio-android", "graphics-android", "input-android", "launcher-android", "platform-android",
                   "resources-android")
IOS_MODULES = ("audio-ios", "graphics-ios", "input-ios", "launcher-ios", "platform-ios")
WEB_MODULES = ("audio-web", "graphics-web", "input-web", "launcher-web", "network-web", "platform-web", "resources-web")
PART_FILE = re.compile(r"^(\d{3}[a-z]?)-([a-z0-9-]+)\.txt$")
RELATIVE_LINK = re.compile(r"\[([^\]]+)\]\((?![a-z]+:)[^)\s]+\)")


class SourceError(Exception):
    """A source of the pack is invalid."""


def read(path):
    with open(path, encoding="utf-8") as handle:
        return handle.read()


def unlink(text):
    """Turn the relative Markdown links into their text: their targets do not exist outside the repository."""
    return RELATIVE_LINK.sub(r"\1", text)


def cells(row):
    """Return the cells of a Markdown table row, split on the pipes that are not escaped."""
    inner = row.strip()
    if not inner.startswith("|") or not inner.endswith("|"):
        raise SourceError(f"not a table row: {row[:60]}")
    return [cell.strip().replace("\\|", "|") for cell in re.split(r"(?<!\\)\|", inner[1:-1])]


# --- Tasks and areas: the API index --------------------------------------------------------------------------------

def api_parts(root):
    """Return [(part name, title, rows)] of the API index parts a game uses, in file name order."""
    folder = os.path.join(root, "docs", "api-index")
    parts = []
    for name in sorted(os.listdir(folder)):
        match = PART_FILE.match(name)
        if not match:
            continue
        rows = []
        for number, line in enumerate(read(os.path.join(folder, name)).splitlines(), start=1):
            if line.strip():
                row = [unlink(cell) for cell in cells(line)]
                if len(row) != 6:
                    raise SourceError(f"docs/api-index/{name}:{number}: expected 6 cells, got {len(row)}")
                rows.append(row)
        title = match.group(2).replace("-", " ")
        parts.append((name[:-4], title[0].upper() + title[1:], rows))
    return parts


def tasks(parts):
    lines = ["# Tasks", "", STATUS, "",
             "One line per task: what to do, the module that holds it, the entry-point types, the example to copy. "
             "Search this file for the task, then read the notes of its row in the area file linked in the heading "
             "(units, lifecycle, the calls in order) and the signatures in `api/<module>.txt`. A type that is not "
             "in the pack does not exist.", ""]
    for name, title, rows in parts:
        lines += [f"## {title} ([`areas/{name}.md`](areas/{name}.md))", ""]
        lines += [f"- {task} | {module} | {types} | {example}" for task, module, types, example, _, _ in rows]
        lines.append("")
    return "\n".join(lines)


def area(title, rows):
    lines = [f"# {title}", "", STATUS, ""]
    for task, module, types, example, since, notes in rows:
        lines += [f"## {task}", "", f"- Module: {module}", f"- Types: {types}", f"- Example: {example}",
                  f"- Since: {since}", "", notes, ""]
    return "\n".join(lines)


# --- Guide ----------------------------------------------------------------------------------------------------------

def guide(root):
    texts = ["# Guide: how the engine works, then building a game\n\n" + STATUS]
    for name in ("how-the-engine-works.md", "game-development-guide.md"):
        texts.append(unlink(read(os.path.join(root, "docs", name))).strip())
    return "\n\n".join(texts) + "\n"


# --- Modules --------------------------------------------------------------------------------------------------------

def tag(text, name):
    match = re.search(rf"<{name}>([^<]*)</{name}>", text)
    return match.group(1).strip() if match else ""


def game_modules(root):
    """Return the folders of the Maven modules a game may depend on, in name order."""
    return sorted(name for name in os.listdir(root)
                  if name.startswith("lionengine-") and name not in NOT_FOR_GAMES
                  and os.path.isfile(os.path.join(root, name, "pom.xml")))


def modules(root):
    parent = read(os.path.join(root, "pom.xml"))
    own = parent.split("</parent>")[-1]
    group = tag(own, "groupId")
    version = tag(own, "version")
    lines = ["# Modules", "", STATUS, "",
             f"Maven coordinates: `{group}:<module>:{version}`. Import `lionengine-bom` once in the dependency "
             "management of the build (type `pom`, scope `import`; `platform(...)` in a Gradle build) and declare "
             "each module without a version. Depend on the smallest set: a module brings the "
             "engine modules it depends on, but not an optional one, which a game that uses the feature declares "
             "itself. Shared game code depends on no platform, renderer, input or audio "
             "backend (`*-awt`, `*-lwjgl`, `*-opengl`, `*-glfw`, `*-sdl`, `*-javasound`, the Android modules): "
             "only a launcher does. The editor modules are desktop tools: only the editor launcher of a game, a "
             "desktop module of its own, depends on them, never the game code or an Android build.", "",
             "| Module | Content | Engine modules it depends on | Scope |", "|---|---|---|---|"]
    for name in game_modules(root):
        pom = read(os.path.join(root, name, "pom.xml"))
        head = pom.split("<dependencies>")[0]
        depends = []
        optional = set()
        # A module of packaging pom (the list of versions) manages the modules, it depends on none of them.
        managed = tag(head, "packaging") == "pom"
        for block in () if managed else re.findall(r"<dependency>(.*?)</dependency>", pom, re.S):
            artifact = tag(block, "artifactId")
            if artifact.startswith("lionengine-") and tag(block, "scope") != "test" \
                    and "<type>test-jar</type>" not in block and artifact not in depends:
                depends.append(artifact)
                if tag(block, "optional") == "true":
                    optional.add(artifact)
        scope = "test" if name == "lionengine-test-support" else \
            "editor launcher" if name in EDITOR_MODULES else "import" if managed else "compile"
        lines.append(f"| `{name}` | {tag(head, 'description') or tag(head, 'name')} | "
                     f"{', '.join(f'`{d}`' + ' (optional)' * (d in optional) for d in depends) or 'none'} | {scope} |")
    lines += ["", "## Android modules", "",
              "Source modules of the engine's Gradle build (`android/<module>` of the engine repository), not Maven "
              "artifacts: an Android game compiles them from an engine checkout of the pinned revision.", "",
              "| Module | Engine modules it depends on |", "|---|---|"]
    lines += gradle_modules(root, "android", ANDROID_MODULES)
    lines += ["", "## iOS modules", "",
              "Source modules of the Gradle build `ios/<module>` of the engine repository, not Maven artifacts "
              "(ADR-0543).", "",
              "| Module | Engine modules it depends on |", "|---|---|"]
    lines += gradle_modules(root, "ios", IOS_MODULES)
    lines += ["", "## Web modules", "",
              "Source modules of the Gradle build `web/<module>` of the engine repository, not Maven artifacts "
              "(ADR-0545).", "",
              "| Module | Engine modules it depends on |", "|---|---|"]
    lines += gradle_modules(root, "web", WEB_MODULES)
    return "\n".join(lines) + "\n"


def gradle_modules(root, folder, names):
    """Return the table rows of the modules of a Gradle build: each module and the engine modules it depends on."""
    rows = []
    for name in names:
        build = os.path.join(root, folder, name, "build.gradle.kts")
        if os.path.isfile(build):
            main = r'^\s*"?(?:api|implementation)"?\([^\n]*?(lionengine-[a-z0-9-]+)'
            depends = sorted(set(re.findall(main, read(build), re.M)))
            rows.append(f"| `{name}` | {', '.join(f'`{d}`' for d in depends) or 'none'} |")
    return rows


# --- Public signatures ----------------------------------------------------------------------------------------------

TYPE_KEYWORD = re.compile(r"(?<![\w.])(class|interface|enum|record|@interface)\s+\w")
ANNOTATION = re.compile(r"@(?!interface\b)[\w.]+(?:\s*\((?:[^()]|\([^()]*\))*\))?")
PACKAGE = re.compile(r"^\s*package\s+([\w.]+)\s*;", re.M)


def strip_java(text):
    """Return the source without comments, with empty string and character literals."""
    output = []
    index = 0
    length = len(text)
    while index < length:
        two = text[index:index + 2]
        char = text[index]
        if two == "//":
            index = text.find("\n", index)
            index = length if index < 0 else index
        elif two == "/*":
            end = text.find("*/", index + 2)
            index = length if end < 0 else end + 2
            output.append(" ")
        elif text.startswith('"""', index):
            end = text.find('"""', index + 3)
            index = length if end < 0 else end + 3
            output.append('""')
        elif char in "\"'":
            end = index + 1
            while end < length and text[end] != char:
                end += 2 if text[end] == "\\" else 1
            index = end + 1
            output.append(char * 2)
        else:
            output.append(char)
            index += 1
    return "".join(output)


def skip_block(text, index):
    """Return the index after the brace that closes the block opened just before index."""
    depth = 1
    while depth:
        char = text[index]
        depth += (char == "{") - (char == "}")
        index += 1
    return index


def next_header(text, index):
    """Return (header, terminator, index after it): the text up to the next ';', '{' or '}' outside parentheses."""
    start = index
    depth = 0
    while True:
        char = text[index]
        if char in "(":
            depth += 1
        elif char == ")":
            depth -= 1
        elif depth == 0 and char in ";{}":
            return text[start:index], char, index + 1
        index += 1


def clean(header):
    header = ANNOTATION.sub(" ", header)
    header = re.sub(r"\s+", " ", header).strip()
    header = re.sub(r"\s*([<>,()])\s*", r"\1", header).replace(",", ", ").replace(">", "> ")
    header = re.sub(r"> ([>,)(\[.]|$)", r">\1", header)
    header = re.sub(r"> ([>,)(\[.]|$)", r">\1", header).strip()
    return re.sub(r"\b(public|protected|private|static|final|abstract|default|synchronized)<", r"\1 <", header)


def visible(header, in_interface, extensible=False):
    """Tell whether a game may use the member: public, or protected in a class that it may extend."""
    words = header.split("(")[0].split()
    if in_interface:
        return "private" not in words
    return "public" in words or extensible and "protected" in words


def enum_constants(text, index):
    """Return (constant names, index after the constants) of an enum body that starts at index."""
    names = []
    depth = 0
    start = index
    while True:
        char = text[index]
        if char in "({":
            depth += 1
        elif char in ")}" and depth:
            depth -= 1
        elif depth == 0 and char in ",;}":
            name = re.match(r"\w+", ANNOTATION.sub(" ", text[start:index]).strip())
            if name:
                names.append(name.group(0))
            start = index + 1
            if char != ",":
                return names, index + (char == ";")
        index += 1


def is_extensible(header, kind):
    """Tell whether a game may extend the type declared by the header: a class neither final nor sealed."""
    return kind == "class" and not {"final", "sealed"} & set(header.split())


def type_members(text, index, kind, indent, lines, extensible=False):
    """Append the visible members of the type body that starts at index; return the index after its closing brace."""
    pad = "  " * indent
    if kind == "enum":
        names, index = enum_constants(text, index)
        if names:
            lines.append(f"{pad}{', '.join(names)}")
    in_interface = kind in ("interface", "@interface")
    while True:
        header, terminator, index = next_header(text, index)
        if terminator == "}":
            return index
        stripped = clean(header)
        keyword = TYPE_KEYWORD.search(stripped.split("(")[0]) if terminator == "{" else None
        if keyword:
            if visible(stripped, in_interface, extensible):
                lines.append(pad + declaration(stripped))
                nested = keyword.group(1)
                index = type_members(text, index, nested, indent + 1, lines, is_extensible(stripped, nested))
            else:
                index = skip_block(text, index)
            continue
        assigned = re.search(r"(?<![=!<>])=(?!=)", header.split("(")[0])
        if terminator == "{":
            index = skip_block(text, index)
            if assigned:  # a field whose initializer holds a block: skip to the end of the declaration
                while True:
                    _, terminator, index = next_header(text, index)
                    if terminator == ";":
                        break
                    if terminator == "{":
                        index = skip_block(text, index)
        compact = terminator == "{" and "(" not in stripped and not assigned  # initializer, compact constructor
        if stripped and not compact and visible(stripped, in_interface, extensible):
            if assigned:
                stripped = clean(header[:header.index("=")])
            lines.append(pad + declaration(stripped))


def declaration(header):
    """Return a declaration without the modifiers every listed member has."""
    return re.sub(r"\b(public|abstract interface|strictfp) ", "", header).replace("abstract interface", "interface")


def signatures(path, where):
    """Return (package, lines) of the public top-level type of a source file, or None."""
    text = strip_java(read(path))
    package = PACKAGE.search(text)
    if not package:
        return None
    body = text[package.end():]
    body = re.sub(r"^\s*import\s[^;]+;", "", body, flags=re.M)
    lines = []
    index = 0
    try:
        while body[index:].strip():
            header, terminator, index = next_header(body, index)
            stripped = clean(header)
            keyword = TYPE_KEYWORD.search(stripped)
            if terminator != "{" or not keyword:
                continue
            if "public" in stripped.split():
                lines.append(declaration(stripped))
                kind = keyword.group(1)
                index = type_members(body, index, kind, 1, lines, is_extensible(stripped, kind))
            else:
                index = skip_block(body, index)
    except IndexError as error:
        raise SourceError(f"{where}: unbalanced braces or parentheses") from error
    return (package.group(1), lines) if lines else None


def module_api(root, folder, name):
    """Return the text of the public signatures of a module, or None when it has no public type."""
    sources = os.path.join(root, folder, "src", "main", "java")
    packages = {}
    for dirpath, dirnames, filenames in os.walk(sources):
        dirnames.sort()
        for filename in sorted(filenames):
            if filename.endswith(".java") and filename not in ("package-info.java", "module-info.java"):
                path = os.path.join(dirpath, filename)
                found = signatures(path, os.path.relpath(path, root).replace(os.sep, "/"))
                if found:
                    packages.setdefault(found[0], []).extend(found[1])
    if not packages:
        return None
    lines = [f"# {name}: public types and members. {NOTICE}",
             "# A nested line is a member of the type above it; 'public' is left out; interface members are listed "
             "as declared."]
    for package in sorted(packages):
        lines += ["", f"package {package}", ""] + packages[package]
    return "\n".join(lines) + "\n"


def examples(root):
    lines = [f"# {NOTICE}",
             "# Path, in the engine repository, of each class of the examples: '<folder>: <classes>'. Read one "
             "without a checkout at",
             "# https://raw.githubusercontent.com/b3dgs/lionengine/<pinned revision>/<folder>/<Class>.java"]
    for base in ("lionengine-examples/src/main/java", "lionengine-examples/src/test/java",
                 "android/examples/src/main/java", "ios/examples/src/main/java",
                 "web/examples/src/main/java"):
        for dirpath, dirnames, filenames in os.walk(os.path.join(root, *base.split("/"))):
            dirnames.sort()
            names = sorted(name[:-5] for name in filenames
                           if name.endswith(".java") and name != "package-info.java")
            if names:
                folder = os.path.relpath(dirpath, root).replace(os.sep, "/")
                lines.append(f"{folder}: {', '.join(names)}")
    return "\n".join(lines) + "\n"


# --- Pack -----------------------------------------------------------------------------------------------------------

def build(root):
    """Return {path relative to the pack: text} of every generated file."""
    files = {}
    parts = api_parts(root)
    files["tasks.md"] = tasks(parts)
    for name, title, rows in parts:
        files[f"areas/{name}.md"] = area(title, rows)
    files["guide.md"] = guide(root)
    files["modules.md"] = modules(root)
    for name in game_modules(root):
        text = module_api(root, name, name)
        if text:
            files[f"api/{name}.txt"] = text
    for folder, names in (("android", ANDROID_MODULES), ("ios", IOS_MODULES),
                          ("web", WEB_MODULES)):
        for name in names:
            text = module_api(root, os.path.join(folder, name), name)
            if text:
                files[f"api/{name}.txt"] = text
    files["examples.txt"] = examples(root)
    return files


def existing(pack):
    found = set()
    for dirpath, _, filenames in os.walk(pack):
        for filename in filenames:
            found.add(os.path.relpath(os.path.join(dirpath, filename), pack).replace(os.sep, "/"))
    return found - set(HAND_WRITTEN)


def run(root, check_only):
    """Return (errors, stale or rewritten files)."""
    root = os.path.abspath(root)
    pack = os.path.join(root, *PACK.split("/"))
    try:
        files = build(root)
    except (SourceError, OSError) as error:
        return [str(error)], []
    changed = []
    for name in sorted(files):
        path = os.path.join(pack, *name.split("/"))
        if not os.path.isfile(path) or read(path) != files[name]:
            changed.append(f"{PACK}/{name}")
            if not check_only:
                os.makedirs(os.path.dirname(path), exist_ok=True)
                with open(path, "w", encoding="utf-8", newline="\n") as handle:
                    handle.write(files[name])
    for name in sorted(existing(pack) - set(files)):
        changed.append(f"{PACK}/{name}")
        if not check_only:
            os.remove(os.path.join(pack, *name.split("/")))
    return [], changed


def check(root):
    """Return the problems check-docs.py reports: invalid sources, stale files and a missing entry."""
    errors, stale = run(root, True)
    problems = errors + [f"{where} differs from its sources (hand-edited or stale): run {COMMAND}" for where in stale]
    for name in HAND_WRITTEN:
        if not os.path.isfile(os.path.join(os.path.abspath(root), *PACK.split("/"), name)):
            problems.append(f"{PACK}/{name} is missing")
    return problems


def main(arguments):
    check_only = "--check" in arguments
    paths = [argument for argument in arguments if argument != "--check"]
    root = paths[0] if paths else "."
    if check_only:
        problems = check(root)
        for problem in problems:
            print(f"  - {problem}")
        print(f"{len(problems)} problem(s) found." if problems else "OK: the agent pack is up to date.")
        return 1 if problems else 0
    errors, changed = run(root, False)
    for error in errors:
        print(f"  - {error}")
    for where in changed:
        print(f"regenerated: {where}")
    if not errors and not changed:
        print("OK: the agent pack was already up to date.")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
