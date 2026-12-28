#!/usr/bin/env python3
"""API index check (REQ-DOC-002, REQ-DOC-005, ADR-0023, ADR-0032).

Usage (from the repository root, after the Maven build has compiled the sources):
    python3 -I scripts/check-api-index.py [--android] [--ios] [--web] [repository-root]

Standard library only. Exit code 0 when every name holds, 1 otherwise.

Reads the "Index by task" table of docs/api-index.md. Placeholder cells written in italics, such as
"*(to be filled)*", are skipped, so the check passes on an index that names no type yet. Otherwise:
  1. every type in backticks of the "Entry-point types" column is a public type of the compiled main
     classes of an engine module (lionengine-*/target/classes) or of an Android module of the Gradle build
     (android/<module>/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes, ADR-0114)
     or an iOS or web module (ios/ or web/<module>/build/classes/java/main, ADR-0543, ADR-0545);
     generic parameters are ignored and `Outer.Inner` names a nested type;
  2. every class in backticks of the "Example to copy" column is a compiled class of lionengine-examples,
     main or test (a headless test of a game is an example too, since test-support is test scope only), or
     of the examples applications (android/examples, ADR-0114, ios/examples, ADR-0543, and web/examples,
     ADR-0545).
A row whose "Module" column names an Android, iOS or web module is checked only when its Gradle build compiled the
modules (the android job); otherwise it is skipped and counted. With --android, --ios or --web, missing classes of
that build are an error instead.
"""
import os
import re
import struct
import sys

TOKEN = re.compile(r"`([^`]+)`")
# The three Gradle builds, whose modules are their projects `<name>-<build>` (ADR-0037, ADR-0543, ADR-0545) and which have an
# examples application, and where Gradle compiles the classes of each (ADR-0114).
GRADLE_CLASSES = {
    "android": ("build", "intermediates", "javac", "debug", "compileDebugJavaWithJavac", "classes"),
    "ios": ("build", "classes", "java", "main"),
    "web": ("build", "classes", "java", "main"),
}
GRADLE_INCLUDE = re.compile(r"^include\((.*?)\)", re.DOTALL | re.MULTILINE)
GRADLE_PROJECT = re.compile(r'":([\w-]+)"')
GRADLE_EXAMPLES = "examples"
TYPE_NAME = re.compile(r"^[A-Z][A-Za-z0-9]*(\.[A-Z][A-Za-z0-9]*)*$")
ACC_PUBLIC = 0x0001
CONSTANT_SIZES = {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4, 15: 3, 16: 2, 17: 4, 18: 4,
                  19: 2, 20: 2}


def access_flags(path):
    """Return the access flags of a class file."""
    with open(path, "rb") as handle:
        data = handle.read()
    count = struct.unpack_from(">H", data, 8)[0]
    offset, index = 10, 1
    while index < count:
        tag = data[offset]
        if tag == 1:
            offset += 3 + struct.unpack_from(">H", data, offset + 1)[0]
        else:
            offset += 1 + CONSTANT_SIZES[tag]
        index += 2 if tag in (5, 6) else 1
    return struct.unpack_from(">H", data, offset)[0]


def compiled_classes(root, only_module=None, outputs=("classes",)):
    """Return {simple binary name (Outer$Inner): [class file paths]} of the compiled classes of the outputs."""
    found = {}
    for name in sorted(os.listdir(root)):
        if not name.startswith("lionengine-") or (only_module and name != only_module):
            continue
        for output in outputs:
            classes = os.path.join(root, name, "target", output)
            for directory, _, files in os.walk(classes):
                for file in files:
                    if file.endswith(".class"):
                        found.setdefault(file[:-len(".class")], []).append(os.path.join(directory, file))
    return found


def gradle_classes(root, build, modules):
    """Return {simple binary name: [class file paths]} of the classes a Gradle build compiled for the modules."""
    found = {}
    for module in modules:
        classes = os.path.join(root, build, module, *GRADLE_CLASSES[build])
        for directory, _, files in os.walk(classes):
            for file in files:
                if file.endswith(".class"):
                    found.setdefault(file[:-len(".class")], []).append(os.path.join(directory, file))
    return found


def gradle_modules(root, build):
    """Return the library modules included by <build>/settings.gradle.kts."""
    with open(os.path.join(root, build, "settings.gradle.kts"), encoding="utf-8") as handle:
        settings = handle.read()
    names = [name for block in GRADLE_INCLUDE.findall(settings) for name in GRADLE_PROJECT.findall(block)]
    return tuple(name for name in names if name.endswith("-" + build))


def names_module(module_cell, modules):
    """Tell whether a "Module" cell names a module of a Gradle build."""
    return any(f"`{module}`" in module_cell for module in modules)


def rows(path):
    """Yield (module cell, types cell, example cell) of the index table."""
    header = None
    with open(path, encoding="utf-8") as handle:
        for line in handle:
            # A pipe escaped as \| (inside a code span too, GitHub table rule) does not split a cell.
            cells = [c.strip() for c in re.split(r"(?<!\\)\|", line.strip().strip("|"))]
            if line.startswith("| Task |"):
                header = cells
            elif header and line.startswith("| ") and not line.startswith("|---") and len(cells) == len(header):
                yield (cells[header.index("Module")],
                       cells[header.index("Entry-point types")],
                       cells[header.index("Example to copy")])
            elif header and not line.startswith("|"):
                header = None


def names(cell):
    if cell.startswith("*("):
        return []
    result = []
    for token in TOKEN.findall(cell):
        token = re.sub(r"<.*>", "", token).strip()
        if TYPE_NAME.match(token):
            result.append(token)
    return result


def main(root, required=()):
    root = os.path.abspath(root)
    errors = []
    engine = compiled_classes(root)
    examples = compiled_classes(root, "lionengine-examples", ("classes", "test-classes"))
    absent = []
    for build in GRADLE_CLASSES:
        build_names = gradle_modules(root, build)
        build_engine = gradle_classes(root, build, build_names)
        build_examples = gradle_classes(root, build, (GRADLE_EXAMPLES,))
        if not build_engine or not build_examples:
            absent.extend(build_names)
            if build in required:
                errors.append(f"the modules and examples of {build}/ are not compiled: run its Gradle build first")
        for name, paths in build_engine.items():
            engine.setdefault(name, []).extend(paths)
        for name, paths in build_examples.items():
            examples.setdefault(name, []).extend(paths)
    checked = 0
    skipped = 0
    for module, types, example in rows(os.path.join(root, "docs", "api-index.md")):
        if names_module(module, absent):
            skipped += 1
            continue
        for name in names(types):
            checked += 1
            paths = engine.get(name.replace(".", "$"), [])
            if not any(access_flags(p) & ACC_PUBLIC for p in paths):
                errors.append(f"api-index.md names `{name}`, which is not a public compiled type")
        for name in names(example):
            checked += 1
            if name.replace(".", "$") not in examples:
                errors.append(f"api-index.md names example `{name}`, which is not a compiled class of examples")
    if errors:
        print(f"{len(errors)} problem(s) found:")
        for message in errors:
            print(f"  - {message}")
        return 1
    suffix = f"; {skipped} Android, iOS or web row(s) skipped, their build did not run" if skipped else ""
    print(f"OK: {checked} name(s) checked against {len(engine)} compiled class(es){suffix}.")
    return 0


if __name__ == "__main__":
    options = [argument[2:] for argument in sys.argv[1:] if argument in ("--android", "--ios", "--web")]
    arguments = [argument for argument in sys.argv[1:] if not argument.startswith("--")]
    sys.exit(main(arguments[0] if arguments else ".", options))
