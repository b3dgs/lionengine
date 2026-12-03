#!/usr/bin/env python3
"""Module dependency check of the build skeleton (REQ-CORE-005, ADR-0037, ADR-0042, ADR-0045).

Usage (from the repository root):
    python3 -I scripts/check-modules.py [repository-root]

Standard library only. Exit code 0 when every rule holds, 1 otherwise.

Rules:
  1. every folder lionengine-<module> with a pom.xml is listed in the aggregator pom.xml, and the reverse;
  2. every module has a row in docs/architecture/modules.md (exact name, or a wildcard row such as
     `resources-*`);
  3. main dependencies (any scope but test) on engine modules are within the module's row; a clause
     "`a` also `b`" in a row allows `b` for module `a` only; `examples` may use every module;
  4. a test-scope dependency on an engine module targets a module the dependent already depends on in
     main scope (directly or transitively), typically its test JAR, or `test-support` when the main
     closure of `test-support` does not contain the dependent (ADR-0045);
  5. no module depends on itself;
  6. the Android library modules (the `<name>-android` projects included by android/settings.gradle.kts) are read
     as text from the `api`, `implementation`, `compileOnly` and `test*` lines of android/<name>/build.gradle.kts and
     follow rules 2 to 5 like the POM modules (Gradle cannot run without the Android SDK); as Gradle does not
     resolve the test-jar dependencies of a POM, a test line may restate a module of the test-support closure
     when the module also declares test-support;
  7. a shared module (no `jdk.version` property in its POM, an Android module included) never depends on a
     desktop-only one (a POM with a `jdk.version` property, ADR-0044), in any scope.
Cycles are rejected by Maven itself.
"""
import os
import re
import sys
import xml.etree.ElementTree as ET

POM_NS = {"m": "http://maven.apache.org/POM/4.0.0"}
PREFIX = "lionengine-"
GROUP_IDS = ("${project.groupId}", "com.b3dgs.lionengine")
ROW = re.compile(r"^\| `([^`]+)` \| .* \| (.*) \|$")
TOKEN = re.compile(r"`([^`]+)`")
ALSO = re.compile(r"`([\w-]+)` also `([\w-]+)`")
TEST_SUPPORT = "test-support"
EXAMPLES = "examples"
ANDROID_SUFFIX = "-android"
GRADLE_INCLUDE = re.compile(r"^include\((.*?)\)", re.DOTALL | re.MULTILINE)
GRADLE_PROJECT = re.compile(r'":([\w-]+)"')
GRADLE_ENGINE = re.compile(
    r'^\s*(\w+)\(\s*"com\.b3dgs\.lionengine:lionengine-([\w-]+):[^":]+(?::(\w+))?"\s*\)', re.MULTILINE)
GRADLE_SIBLING = re.compile(r'^\s*(\w+)\(\s*project\(":([\w-]+)"\)\s*\)', re.MULTILINE)


def text(element, path):
    found = element.find(path, POM_NS)
    return found.text.strip() if found is not None and found.text else None


def read_modules(root):
    """Return {module: [(dependency module, type, scope)]} for every module folder, and the aggregator list."""
    aggregator = ET.parse(os.path.join(root, "pom.xml")).getroot()
    listed = [m.text.strip() for m in aggregator.findall("m:modules/m:module", POM_NS)]
    modules = {}
    for name in sorted(os.listdir(root)):
        pom = os.path.join(root, name, "pom.xml")
        if not name.startswith(PREFIX) or not os.path.isfile(pom):
            continue
        project = ET.parse(pom).getroot()
        deps = []
        for dep in project.findall("m:dependencies/m:dependency", POM_NS):
            artifact = text(dep, "m:artifactId") or ""
            if text(dep, "m:groupId") in GROUP_IDS and artifact.startswith(PREFIX):
                deps.append((artifact[len(PREFIX):], text(dep, "m:type") or "jar", text(dep, "m:scope") or "compile"))
        modules[name[len(PREFIX):]] = deps
    return modules, [m[len(PREFIX):] if m.startswith(PREFIX) else m for m in listed]


def read_desktop_only(root):
    """Return the modules whose POM sets the property jdk.version: the desktop-only modules (ADR-0044)."""
    desktop = set()
    for name in sorted(os.listdir(root)):
        pom = os.path.join(root, name, "pom.xml")
        if name.startswith(PREFIX) and os.path.isfile(pom):
            if ET.parse(pom).getroot().find("m:properties/m:jdk.version", POM_NS) is not None:
                desktop.add(name[len(PREFIX):])
    return desktop


def read_android(root):
    """Return {module: [(dependency module, type, scope)]} of the Android library modules, read as text.

    The modules are the projects named <name>-android of android/settings.gradle.kts; the scope of a Gradle
    configuration is "test" when its name starts with "test", "compile" otherwise."""
    with open(os.path.join(root, "android", "settings.gradle.kts"), encoding="utf-8") as handle:
        settings = handle.read()
    names = [name for block in GRADLE_INCLUDE.findall(settings) for name in GRADLE_PROJECT.findall(block)]
    android = {}
    for name in names:
        if not name.endswith(ANDROID_SUFFIX):
            continue
        with open(os.path.join(root, "android", name, "build.gradle.kts"), encoding="utf-8") as handle:
            script = handle.read()
        deps = []
        for configuration, artifact, classifier in GRADLE_ENGINE.findall(script):
            deps.append((artifact, classifier or "jar", "test" if configuration.startswith("test") else "compile"))
        for configuration, sibling in GRADLE_SIBLING.findall(script):
            deps.append((sibling, "jar", "test" if configuration.startswith("test") else "compile"))
        android[name] = deps
    return android


def read_rows(root):
    """Return {row name: (allowed modules, {module: extra allowed})} from modules.md."""
    rows = {}
    path = os.path.join(root, "docs", "architecture", "modules.md")
    with open(path, encoding="utf-8") as handle:
        for line in handle:
            match = ROW.match(line.rstrip("\n"))
            if not match:
                continue
            cell = match.group(2)
            extra = {}
            for owner, allowed in ALSO.findall(cell):
                extra.setdefault(owner, set()).add(allowed)
            general = set(TOKEN.findall(ALSO.sub("", cell)))
            rows[match.group(1)] = (general, extra)
    return rows


def row_for(module, rows):
    if module in rows:
        return rows[module]
    for name, row in rows.items():
        if name.endswith("-*") and module.startswith(name[:-1]):
            return row
    return None


def closure(module, modules):
    """Modules reached from module through main (non-test) dependencies, module excluded."""
    seen, todo = set(), [module]
    while todo:
        for dep, _, scope in modules.get(todo.pop(), []):
            if scope != "test" and dep not in seen:
                seen.add(dep)
                todo.append(dep)
    seen.discard(module)
    return seen


def restated(module, dep, deps, support, android):
    """Tell whether an Android test line restates a test JAR that its test-support line already brings.

    Gradle does not resolve the test-jar dependencies of a POM, so an Android module declares, beside
    test-support, the test JARs of the modules of the test-support closure (ADR-0045)."""
    return module in android and (TEST_SUPPORT, "jar", "test") in deps and dep in support


def main(root):
    root = os.path.abspath(root)
    errors = []
    modules, listed = read_modules(root)
    rows = read_rows(root)
    desktop = read_desktop_only(root)
    android = read_android(root)
    for name in sorted(set(android) & set(modules)):
        errors.append(f"{name}: both a Maven module and an Android module of android/settings.gradle.kts")
    modules.update(android)
    for name in sorted(set(modules) - set(listed) - set(android)):
        errors.append(f"{PREFIX}{name} is not listed in the aggregator pom.xml")
    for name in sorted(set(listed) - set(modules)):
        errors.append(f"aggregator pom.xml lists {name}, which has no pom.xml")
    support = closure(TEST_SUPPORT, modules)
    for module, deps in sorted(modules.items()):
        row = row_for(module, rows)
        if row is None:
            errors.append(f"{module}: no row in docs/architecture/modules.md")
            continue
        allowed = set(modules) if module == EXAMPLES else (row[0] | row[1].get(module, set())) & set(modules)
        main_closure = closure(module, modules)
        for dep, kind, scope in deps:
            label = f"{module} -> {dep} ({kind}, {scope})"
            if module not in desktop and module != EXAMPLES and dep in desktop:
                errors.append(f"{label}: {module} is shared code and {dep} is desktop only (jdk.version in its POM)")
            if dep == module:
                errors.append(f"{label}: a module cannot depend on itself")
            elif scope != "test":
                if dep not in allowed:
                    errors.append(f"{label}: not in the row of {module} in modules.md")
            elif dep == TEST_SUPPORT:
                if module in support:
                    errors.append(f"{label}: test-support depends on {module} (ADR-0045)")
            elif dep not in main_closure and not restated(module, dep, deps, support, android):
                errors.append(f"{label}: test scope may only use modules {module} already depends on (ADR-0045)")
    if errors:
        print(f"{len(errors)} problem(s) found:")
        for message in errors:
            print(f"  - {message}")
        return 1
    print(f"OK: {len(modules)} modules ({len(android)} Android), "
          f"{sum(len(d) for d in modules.values())} engine dependencies.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "."))
