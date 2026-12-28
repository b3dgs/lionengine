#!/usr/bin/env bash
# Packages the desktop editor for the machine that runs it (ADR-0336, ADR-0417): an application image that opens the
# editor window and runs its command line without an installed Java. The workflow editor-desktop.yml runs it on Linux,
# Windows (Git Bash) and macOS runners; it also runs on a developer machine with JDK 21 or later and Maven 3.9
# (ADR-0393). The image is made for the system of the machine and carries the runtime of the JDK that runs the script
# (JAVA_HOME, or the java of the PATH), with its architecture.
#
#   scripts/package-editor.sh [--launcher CLASS --module MODULE] [--name NAME] [--source-url URL] [--output DIR]
#                             [--skip-build]
#   scripts/package-editor.sh --check-image DIR
#
#   --launcher CLASS  the main class of the launchers (default com.b3dgs.lionengine.editor.swing.SwingLauncher, the
#                     generic editor); a game's editor launcher (a SwingLauncher main) to package the editor of a game
#   --module MODULE   the Maven module of the launcher (default lionengine-editor-swing; lionengine-showcase-editor for
#                     the launchers of the showcase games)
#   --name NAME       the name of the window launcher (default "LionEngine Editor"); the command line launcher is
#                     "NAME-cli"
#   --source-url URL  where the source of the bundled OpenJDK build is, written in RUNTIME.txt (default: the
#                     java.vendor.url of the JDK, or https://openjdk.org/ when it gives none)
#   --output DIR      where the image and its archive are written (default target/editor-package)
#   --skip-build      reuse the JARs of an earlier run (the folder lib of the output)
#   --check-image DIR only the check of an image made in DIR (exit code 1 when it fails)
#
# Steps: Maven installs the module of the launcher and the modules it needs (no tests: build.yml runs them) and copies
# its runtime dependencies (FlatLaf included); the LWJGL JARs are removed, the editor draws with the AWT renderer;
# jdeps lists the JDK modules the JARs use; jpackage links a runtime of those modules only (jlink) and writes an
# application image with two launchers: the window, NAME, and the command line, NAME-cli, a console launcher on Windows
# (validate, render, serve and the other commands run from a terminal; the same main class runs a command when given
# one). RUNTIME.txt, next to the application, states the OpenJDK build the image carries, its license and where its
# source is (ADR-0336 decision 3); the legal folder of the runtime is kept as jlink makes it.
# The check (--check-image): the image holds the JARs of lionengine-editor-swing, lionengine-editor and FlatLaf, no
# LWJGL JAR and no native library, RUNTIME.txt, and a legal folder with the notices of java.base. The editor links the
# session of the desktop editor attached to a game, so the check of ADR-0408 does not apply to it.
# The archive is a .zip on Windows and a .tar.gz elsewhere, named lionengine-editor-VERSION-SYSTEM-ARCH.
# Written for bash 3.2 too (macOS).
set -euo pipefail

# Fails when the image under $1 is not a complete editor image. The names of the JARs are read with find, the same on
# the three systems.
check_image() {
    local image="$1" failed=0 jar
    if [ ! -d "$image" ]; then
        echo "No image folder $image" >&2
        return 1
    fi
    for jar in lionengine-editor-swing lionengine-editor flatlaf; do
        if [ -z "$(find "$image" -name "$jar-[0-9]*.jar" | head -1)" ]; then
            echo "The editor image must hold the JAR of $jar" >&2
            failed=1
        fi
    done
    for jar in $(find "$image" \( -name 'lwjgl*.jar' -o -name '*-natives-*.jar' \)); do
        echo "The editor image must hold no LWJGL JAR or native JAR: $jar" >&2
        failed=1
    done
    if [ ! -s "$image/RUNTIME.txt" ]; then
        echo "The editor image must hold RUNTIME.txt (the OpenJDK build it carries and its source)" >&2
        failed=1
    fi
    if [ -z "$(find "$image" -type d -path '*legal/java.base' | head -1)" ]; then
        echo "The editor image must keep the legal notices of its runtime (legal/java.base)" >&2
        failed=1
    fi
    [ "$failed" -eq 0 ] || return 1
    echo "Editor image complete: $image"
}

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
LAUNCHER="com.b3dgs.lionengine.editor.swing.SwingLauncher"
MODULE="lionengine-editor-swing"
NAME="LionEngine Editor"
SOURCE=""
OUT=""
BUILD=1
while [ $# -gt 0 ]; do
    case "$1" in
        --launcher) shift; LAUNCHER="$1" ;;
        --module) shift; MODULE="$1" ;;
        --name) shift; NAME="$1" ;;
        --source-url) shift; SOURCE="$1" ;;
        --output) shift; OUT="$1" ;;
        --skip-build) BUILD=0 ;;
        --check-image) shift; check_image "$1"; exit $? ;;
        -h|--help) sed -n '2,36p' "$0"; exit 0 ;;
        *) echo "Unknown argument: $1 (see --help)" >&2; exit 2 ;;
    esac
    shift
done
[ -f "$ROOT/$MODULE/pom.xml" ] || { echo "Unknown module $MODULE" >&2; exit 2; }

case "$(uname -s)" in
    Linux*) SYSTEM="linux" ;;
    Darwin*) SYSTEM="macos" ;;
    MINGW*|MSYS*|CYGWIN*) SYSTEM="windows" ;;
    *) echo "Unsupported system $(uname -s)" >&2; exit 2 ;;
esac
JAVA="java"
JDEPS="jdeps"
JPACKAGE="jpackage"
if [ -n "${JAVA_HOME:-}" ]; then
    # jpackage links the runtime of the JDK it belongs to: the one RUNTIME.txt names, not another one of the PATH.
    JAVA="$JAVA_HOME/bin/java"
    JDEPS="$JAVA_HOME/bin/jdeps"
    JPACKAGE="$JAVA_HOME/bin/jpackage"
fi
PROPERTIES_OF_JAVA="$("$JAVA" -XshowSettings:properties -version 2>&1 | tr -d '\r')"
property() {
    echo "$PROPERTIES_OF_JAVA" | sed -n "s/^ *$1 = //p" | head -1
}
case "$(property os.arch)" in
    amd64|x86_64) ARCH="x86_64" ;;
    aarch64) ARCH="arm64" ;;
    x86|i386) ARCH="x86" ;;
    arm) ARCH="arm32" ;;
    *) echo "Unsupported JDK architecture '$(property os.arch)'" >&2; exit 2 ;;
esac

[ -n "$OUT" ] || OUT="$ROOT/target/editor-package"
mkdir -p "$OUT"
OUT="$(cd "$OUT" && pwd)"
if [ "$SYSTEM" = "windows" ]; then
    OUT="$(cygpath -m "$OUT")"
fi
LIB="$OUT/lib"
cd "$ROOT"

FULL_VERSION="$(sed -n 's:.*<version>\(.*\)</version>.*:\1:p' "$MODULE/pom.xml" | head -1)"
VERSION="$(echo "$FULL_VERSION" | sed -n 's:^\([0-9][0-9.]*\).*:\1:p')"
JAR="$MODULE-$FULL_VERSION.jar"

if [ "$BUILD" -eq 1 ]; then
    rm -rf "$LIB"
    mvn -B -ntp -pl "$MODULE" -am install \
        -DskipTests -Dcheckstyle.skip=true -Dmaven.javadoc.skip=true -Djacoco.skip=true
    mvn -B -ntp -pl "$MODULE" dependency:copy-dependencies \
        -DincludeScope=runtime -DoutputDirectory="$LIB"
    cp "$MODULE/target/$JAR" "$LIB/"
fi
[ -f "$LIB/$JAR" ] || { echo "No $LIB/$JAR: run without --skip-build" >&2; exit 2; }
# The editor draws with the AWT renderer: no LWJGL (ADR-0336 decision 1), whatever a game module brings.
rm -f "$LIB"/lwjgl*.jar "$LIB"/*-natives-*.jar

# The JDK modules the JARs use; jdeps prints its warnings before the list, on the same output: keep the last line.
MODULES="$("$JDEPS" --multi-release 21 --ignore-missing-deps --print-module-deps --class-path "$LIB/*" "$LIB"/*.jar \
    | tail -n 1 | tr -d '\r')"
echo "JDK modules: $MODULES"

# The command line launcher: the same main class, a console on Windows.
CLI="$OUT/cli.properties"
{
    echo "main-class=$LAUNCHER"
    if [ "$SYSTEM" = "windows" ]; then
        echo "win-console=true"
    fi
} > "$CLI"

IMAGE="$OUT/image"
rm -rf "$IMAGE"
mkdir -p "$IMAGE"
"$JPACKAGE" --type app-image \
    --name "$NAME" \
    --app-version "$VERSION" \
    --vendor "Byron 3D Games Studio" \
    --input "$LIB" \
    --main-jar "$JAR" \
    --main-class "$LAUNCHER" \
    --add-modules "$MODULES" \
    --jlink-options "--strip-debug --no-man-pages --no-header-files" \
    --add-launcher "$NAME-cli=$CLI" \
    --dest "$IMAGE"

# The runtime notice (ADR-0336 decision 3): the build of the JDK that made the image, linked unmodified by jlink.
[ -n "$SOURCE" ] || SOURCE="$(property java.vendor.url)"
[ -n "$SOURCE" ] || SOURCE="https://openjdk.org/"
cat > "$IMAGE/RUNTIME.txt" <<NOTICE
The Java runtime of this application is an unmodified OpenJDK build, linked by jlink with the JDK modules the editor
uses.

Build: $(property java.vendor) $(property java.runtime.name) $(property java.runtime.version)
License: GPL-2.0-only WITH Classpath-exception-2.0 (its notices are in the legal folder of the runtime)
Source: $SOURCE

The editor is LionEngine, GPL-3.0: https://github.com/b3dgs/lionengine
NOTICE

check_image "$IMAGE"

ARCHIVE="lionengine-editor-$VERSION-$SYSTEM-$ARCH"
cd "$IMAGE"
if [ "$SYSTEM" = "windows" ]; then
    rm -f "$OUT/$ARCHIVE.zip"
    powershell -NoProfile -Command "Compress-Archive -Path '*' -DestinationPath '$(cygpath -w "$OUT/$ARCHIVE.zip")'"
    echo "Archive: $OUT/$ARCHIVE.zip"
else
    tar -czf "$OUT/$ARCHIVE.tar.gz" ./*
    echo "Archive: $OUT/$ARCHIVE.tar.gz"
fi
echo "archive-name=$ARCHIVE" >> "${GITHUB_OUTPUT:-/dev/null}"
