#!/usr/bin/env python3
"""Module dependency check of the build skeleton (REQ-CORE-005, ADR-0037, ADR-0042, ADR-0045), and one rule on the
sources of the engine modules (REQ-PERF-001, ADR-0292, ADR-0294).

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
  6. the Android library modules (the `<name>-android` projects included by android/settings.gradle.kts), the iOS
     ones (`<name>-ios` of ios/settings.gradle.kts, ADR-0543) and the web ones (`<name>-web` of
     web/settings.gradle.kts, ADR-0545) are read as text from the `api`, `implementation`,
     `compileOnly` and `test*` lines of <build>/<name>/build.gradle.kts and follow rules 2 to 5 like the POM modules
     (Gradle cannot run without the Android SDK); as Gradle does not resolve the test-jar dependencies of a POM, a
     test line may restate a module of the test-support closure when the module also declares test-support;
  7. a shared module (no `desktop.only` property in its POM, an Android, iOS or web module included) never depends on a
     desktop-only one (a POM whose property `desktop.only` is `true`, ADR-0044, ADR-0393), in any scope;
  8. no main source of an engine module (lionengine-<module>/src/main/java of every module but `examples` and
     `showcase`) calls `StrictMath.sin`, `StrictMath.cos`, `StrictMath.tan` or `StrictMath.pow`, names one of them
     as a method reference or imports one statically (by its name or by `StrictMath.*`). On the JDK, `sin`, `cos`
     and `tan` may allocate 32 bytes per call, depending on what the process computed before, and no allocation
     test catches it in every order of the build: `EighthTurn` of `core` gives the same bits without allocation
     (ADR-0292). `pow` allocates 96 bytes per call, but for a few exponents (ADR-0294). Comments, Javadoc and
     string literals are not read; the tests and the two modules of game code may call these methods. A source
     that cannot be read fails the rule, as does a tree where it reads none; the rule first reads the sources
     of STRICT_SAMPLES, and fails if one is no longer read as it must.
  9. only the modules of SESSION_USERS (the desktop editor and the game code) depend on `edit-session`, in any
     scope (editor-attachment.md, "Release builds", ADR-0408): an engine module, `edit-live` among them, never links
     the session of the desktop editor, so a game links it only where it creates it, in a development build. The rule
     restates for this module what the rows of modules.md allow, so that a row widened by mistake still fails.
  10. the list of versions a game imports (lionengine-bom, packaging `pom`) holds the JAR of every library module of
     the aggregator once, and no other: not the game code (`examples`, `showcase`, `showcase-editor`) nor itself. It
     also holds the test JARs a game uses, of modules it lists. Each entry has the group and the version of the project.
  11. what a game in the AWT window needs beside the gamepads (`launcher-awt` and the modules it reaches without
     `input-sdl`, in main scope) declares no dependency of the group `org.lwjgl`, but in test scope: such a game leaves
     LWJGL and its natives out of its package (ADR-0542), which holds only while `input-sdl` alone brings them there.
  12. no main source of an engine module, game code left out as in rule 8, gives an array of an engine interface to
     `Arrays.copyOf` or `Arrays.copyOfRange`: in the WebAssembly of TeaVM the copy throws a `ClassCastException` in a
     game that implements the interface nowhere, and no test on the JDK sees it. The rule reads the array declared
     under its name in the same file; a new array filled by `System.arraycopy` does the same work.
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
GAME_CODE = (EXAMPLES, "showcase")
BOM = "bom"
NOT_IN_BOM = (BOM, EXAMPLES, "showcase", "showcase-editor")
AWT_LAUNCHER = "launcher-awt"
GAMEPADS = "input-sdl"
LWJGL_GROUP = "org.lwjgl"
STRICT_CALL = re.compile(r"\bStrictMath\s*(?:\.|::)\s*(?:<[^<>;]*>\s*)?(sin|cos|tan|pow)\b")
STRICT_WILDCARD = re.compile(r"\bStrictMath\s*\.\s*(\*)")
STRICT_ANGLE = ("may allocate at each call on the JDK: reduce the angle to an eighth of a turn and call "
                "EighthTurn of core (ADR-0292, ADR-0294)")
STRICT_WHY = {
    "sin": STRICT_ANGLE,
    "cos": STRICT_ANGLE,
    "tan": STRICT_ANGLE,
    "pow": "allocates at each call on the JDK: compute the power another way (ADR-0294)",
    "*": "hides a call of sin, cos, tan or pow, which allocate on the JDK: name the methods by their class (ADR-0294)",
}
# Sources rule 8 reads before the tree, each with the line it must report, 0 for none: a change of the rule that
# no longer reads them fails the check itself.
STRICT_SAMPLES = (
    ("return StrictMath.sin(x);", 1),
    ("return java.lang.StrictMath // why\n    . cos (x);", 1),
    ("f = StrictMath::<Void>tan;", 1),
    ("import static java.lang.StrictMath.*;", 1),
    ('s = """\n \\""" StrictMath.sin(x)\n """; y = StrictMath.pow(x, 1.5);', 3),
    ("char q = '\"'; String t = \"'\\\"\"; y = StrictMath.sin(x);", 1),
    ("// StrictMath.sin(x)\n/* StrictMath.cos(x) */ s = \"StrictMath.tan(x)\";", 0),
    ("y = StrictMath.sinh(x) + StrictMath.expm1(x) + Math.sin(x) + MyStrictMath.sin(x);", 0),
)
INTERFACE = re.compile(r"\binterface\s+(\w+)")
ARRAY_COPY = re.compile(r"\bArrays\s*\.\s*copyOf(?:Range)?\s*\(\s*(?:this\s*\.\s*)?(\w+)\s*,")
EDIT_SESSION = "edit-session"
SESSION_USERS = ("editor", "editor-swing", EXAMPLES, "showcase", "showcase-editor")
GRADLE_BUILDS = ("android", "ios", "web")
GRADLE_INCLUDE = re.compile(r"^include\((.*?)\)", re.DOTALL | re.MULTILINE)
GRADLE_PROJECT = re.compile(r'":([\w-]+)"')
GRADLE_ENGINE = re.compile(
    r'^\s*"?(\w+)"?\(\s*"com\.b3dgs\.lionengine:lionengine-([\w-]+):[^":]+(?::(\w+))?"\s*\)', re.MULTILINE)
GRADLE_SIBLING = re.compile(r'^\s*"?(\w+)"?\(\s*project\(":([\w-]+)"\)\s*\)', re.MULTILINE)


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
    """Return the modules whose POM sets the property desktop.only to true: the desktop-only modules (ADR-0044,
    ADR-0393)."""
    desktop = set()
    for name in sorted(os.listdir(root)):
        pom = os.path.join(root, name, "pom.xml")
        if name.startswith(PREFIX) and os.path.isfile(pom):
            marker = ET.parse(pom).getroot().find("m:properties/m:desktop.only", POM_NS)
            if marker is not None and (marker.text or "").strip() == "true":
                desktop.add(name[len(PREFIX):])
    return desktop


def read_gradle(root, build):
    """Return {module: [(dependency module, type, scope)]} of the library modules of a Gradle build, read as text.

    The modules are the projects named <name>-<build> of <build>/settings.gradle.kts, the build being android or
    ios and web; the scope of a Gradle configuration is "test" when its name starts with "test", "compile" otherwise."""
    with open(os.path.join(root, build, "settings.gradle.kts"), encoding="utf-8") as handle:
        settings = handle.read()
    names = [name for block in GRADLE_INCLUDE.findall(settings) for name in GRADLE_PROJECT.findall(block)]
    found = {}
    for name in names:
        if not name.endswith("-" + build):
            continue
        with open(os.path.join(root, build, name, "build.gradle.kts"), encoding="utf-8") as handle:
            script = handle.read()
        deps = []
        for configuration, artifact, classifier in GRADLE_ENGINE.findall(script):
            deps.append((artifact, classifier or "jar", "test" if configuration.startswith("test") else "compile"))
        for configuration, sibling in GRADLE_SIBLING.findall(script):
            deps.append((sibling, "jar", "test" if configuration.startswith("test") else "compile"))
        found[name] = deps
    return found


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


def restated(module, dep, deps, support, gradle):
    """Tell whether a Gradle test line restates a test JAR that its test-support line already brings.

    Gradle does not resolve the test-jar dependencies of a POM, so a Gradle module declares, beside
    test-support, the test JARs of the modules of the test-support closure (ADR-0045)."""
    return module in gradle and (TEST_SUPPORT, "jar", "test") in deps and dep in support


def code_only(source):
    """Return a Java source with its comments and its string and character literals blanked, line breaks kept."""
    out = []
    i = 0
    length = len(source)
    while i < length:
        two = source[i:i + 2]
        if two == "//":
            end = source.find("\n", i)
            end = length if end < 0 else end
        elif two == "/*":
            end = source.find("*/", i + 2)
            end = length if end < 0 else end + 2
        elif source.startswith('"""', i):
            end = i + 3
            while end < length and not source.startswith('"""', end):
                end += 2 if source[end] == "\\" else 1
            end = min(end + 3, length)
        elif source[i] in "\"'":
            end = i + 1
            while end < length and source[end] != source[i] and source[end] != "\n":
                end += 2 if source[end] == "\\" else 1
            end = min(end + 1, length)
        else:
            out.append(source[i])
            i += 1
            continue
        out.append("".join(c if c == "\n" else " " for c in source[i:end]))
        i = end
    return "".join(out)


def strict_lines(source):
    """Return [(line, method)] for the StrictMath methods of rule 8 named in the code of a Java source."""
    code = code_only(source)
    found = []
    for pattern in (STRICT_CALL, STRICT_WILDCARD):
        for match in pattern.finditer(code):
            found.append((code.count("\n", 0, match.start()) + 1, match.group(1)))
    return sorted(found)


def interface_copies(sources):
    """Return the messages of rule 12 for {path: source}: the arrays of an interface of these sources that
    Arrays.copyOf copies."""
    codes = {where: code_only(source) for where, source in sources.items()}
    interfaces = {name for code in codes.values() for name in INTERFACE.findall(code)}
    messages = []
    for where, code in sorted(codes.items()):
        for match in ARRAY_COPY.finditer(code):
            declared = re.findall(r"\b(\w+)\s*(?:<[^;=()]*>\s*)?\[\s*\]\s*" + match.group(1) + r"\b", code)
            for kind in sorted(interfaces.intersection(declared)):
                messages.append(f"{where}:{code.count(chr(10), 0, match.start()) + 1}: Arrays.copyOf of an array of the "
                                f"interface {kind}, which fails in WebAssembly in a game without an implementation: "
                                "create the array and fill it with System.arraycopy")
    return messages


def strict_calls(root, modules):
    """Return (messages, number of sources read) for rules 8 and 12: the calls of StrictMath.sin, cos, tan and pow,
    and the copies of arrays of interfaces, in the main sources of the engine modules."""
    messages = []
    for number, (sample, wanted) in enumerate(STRICT_SAMPLES, 1):
        if [line for line, _ in strict_lines(sample)] != ([wanted] if wanted else []):
            messages.append(f"rule 8 no longer reads its sample {number} as it must: fix scripts/check-modules.py")
    read = 0
    sources = {}
    for module in sorted(modules):
        folder = os.path.join(root, PREFIX + module, "src", "main", "java")
        if module in GAME_CODE or not os.path.isdir(folder):
            continue
        for directory, folders, files in os.walk(folder):
            folders.sort()
            for name in sorted(files):
                if not name.endswith(".java"):
                    continue
                path = os.path.join(directory, name)
                where = os.path.relpath(path, root)
                try:
                    with open(path, encoding="utf-8") as stream:
                        source = stream.read()
                except (OSError, UnicodeDecodeError) as failure:
                    messages.append(f"{where}: not read for rule 8 ({failure})")
                    continue
                read += 1
                sources[where] = source
                for line, found in strict_lines(source):
                    messages.append(f"{where}:{line}: StrictMath.{found} in engine code {STRICT_WHY[found]}")
    if read == 0:
        messages.append("rule 8 read no source under lionengine-<module>/src/main/java")
    return messages + interface_copies(sources), read


def bom_errors(root, listed):
    """Return the messages of rule 10: what the list of versions lacks or holds beside the library modules."""
    pom = os.path.join(root, PREFIX + BOM, "pom.xml")
    if not os.path.isfile(pom):
        return [f"no {PREFIX}{BOM}/pom.xml, the list of versions a game imports"]
    messages = []
    wanted = {PREFIX + name for name in listed if name not in NOT_IN_BOM}
    found = set()
    for dep in ET.parse(pom).getroot().findall("m:dependencyManagement/m:dependencies/m:dependency", POM_NS):
        artifact = text(dep, "m:artifactId") or ""
        kind = text(dep, "m:type") or "jar"
        label = f"{PREFIX}{BOM} -> {artifact} ({kind})"
        if artifact not in wanted:
            messages.append(f"{label}: not a library module of the aggregator pom.xml")
        elif text(dep, "m:groupId") != "${project.groupId}" or text(dep, "m:version") != "${project.version}":
            messages.append(f"{label}: must have ${{project.groupId}} and ${{project.version}}")
        if (artifact, kind) in found:
            messages.append(f"{label}: listed twice")
        found.add((artifact, kind))
    messages += [f"{PREFIX}{BOM} does not list {artifact}" for artifact in sorted(wanted)
                 if (artifact, "jar") not in found]
    return messages


def lwjgl_errors(root, modules):
    """Return the messages of rule 11: the dependencies on LWJGL of what the AWT launcher needs beside the gamepads."""
    if AWT_LAUNCHER not in modules:
        return [f"no module {AWT_LAUNCHER}, whose games may leave LWJGL out of their package (ADR-0542)"]
    others = {name: [dep for dep in deps if dep[0] != GAMEPADS] for name, deps in modules.items()}
    messages = []
    for module in sorted({AWT_LAUNCHER} | closure(AWT_LAUNCHER, others)):
        pom = os.path.join(root, PREFIX + module, "pom.xml")
        if not os.path.isfile(pom):
            continue
        for dep in ET.parse(pom).getroot().findall("m:dependencies/m:dependency", POM_NS):
            group = text(dep, "m:groupId") or ""
            if (group == LWJGL_GROUP or group.startswith(LWJGL_GROUP + ".")) and text(dep, "m:scope") != "test":
                scope = text(dep, "m:scope") or "compile"
                messages.append(f"{module} -> {group}:{text(dep, 'm:artifactId')} ({scope}): a game in the AWT window "
                                f"without gamepads leaves LWJGL out of its package, so only {GAMEPADS} may bring it "
                                f"to {AWT_LAUNCHER} (ADR-0542)")
    return messages


def main(root):
    root = os.path.abspath(root)
    errors = []
    modules, listed = read_modules(root)
    rows = read_rows(root)
    desktop = read_desktop_only(root)
    builds = {build: read_gradle(root, build) for build in GRADLE_BUILDS}
    gradle = {name: deps for found in builds.values() for name, deps in found.items()}
    for name in sorted(set(gradle) & set(modules)):
        errors.append(f"{name}: both a Maven module and a module of a Gradle build")
    modules.update(gradle)
    for name in sorted(set(modules) - set(listed) - set(gradle)):
        errors.append(f"{PREFIX}{name} is not listed in the aggregator pom.xml")
    for name in sorted(set(listed) - set(modules)):
        errors.append(f"aggregator pom.xml lists {name}, which has no pom.xml")
    errors.extend(bom_errors(root, listed))
    errors.extend(lwjgl_errors(root, modules))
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
                errors.append(f"{label}: {module} is shared code and {dep} is desktop only (desktop.only in its POM)")
            if dep == EDIT_SESSION and module not in SESSION_USERS:
                errors.append(f"{label}: only {', '.join(SESSION_USERS)} may link the session of the desktop editor "
                              "(ADR-0408)")
            if dep == module:
                errors.append(f"{label}: a module cannot depend on itself")
            elif scope != "test":
                if dep not in allowed:
                    errors.append(f"{label}: not in the row of {module} in modules.md")
            elif dep == TEST_SUPPORT:
                if module in support:
                    errors.append(f"{label}: test-support depends on {module} (ADR-0045)")
            elif dep not in main_closure and not restated(module, dep, deps, support, gradle):
                errors.append(f"{label}: test scope may only use modules {module} already depends on (ADR-0045)")
    strict, sources = strict_calls(root, modules)
    errors.extend(strict)
    if errors:
        print(f"{len(errors)} problem(s) found:")
        for message in errors:
            print(f"  - {message}")
        return 1
    print(f"OK: {len(modules)} modules ({len(builds['android'])} Android, {len(builds['ios'])} iOS, "
          f"{len(builds['web'])} web), "
          f"{sum(len(d) for d in modules.values())} engine dependencies, "
          f"{sources} engine sources without StrictMath.sin, cos, tan or pow.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "."))
