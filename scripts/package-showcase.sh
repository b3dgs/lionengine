#!/usr/bin/env bash
# Packages one showcase game for the desktop of the machine that runs it (ADR-0310): a folder that plays the game
# without an installed Java and without an IDE. The workflow showcase-desktop.yml runs it on Linux, Windows (Git Bash)
# and macOS runners; it also runs on a developer machine with JDK 21 or later and Maven 3.9 (ADR-0393). The package is
# made for the system of the machine and carries the runtime of the JDK that runs the script (JAVA_HOME, or the java
# of the PATH), with its architecture: a 32-bit JDK 21 on 64-bit Windows makes the Windows x86 package.
#
#   scripts/package-showcase.sh GAME [--source-url URL] [--output DIR] [--skip-build]
#   scripts/package-showcase.sh --check-image DIR
#
#   GAME          neon-rally, pearl-puff, fox-hop, star-moth, grim-hollow, bog-and-bone, moonlit-colonnade,
#                 copper-coast, crimson-fell, windfall-ridge, or showcase: the launcher and every game (ADR-0634)
#   --source-url URL  where the source of the bundled OpenJDK build is, written in RUNTIME.txt (default: the
#                 java.vendor.url of the JDK, or https://openjdk.org/ when it gives none)
#   --output DIR  where the application image and its archive are written (default target/showcase-package)
#   --skip-build  reuse the JARs of an earlier run (the folder target/showcase-package/lib)
#   --check-image DIR  only the checks below, on the image in DIR (exit code 1 when one fails)
#
# Steps: Maven builds lionengine-showcase and the modules it needs (no tests: build.yml runs them) and copies its
# runtime dependencies; the LWJGL natives of other systems and architectures are removed; jdeps lists the JDK modules
# the JARs use; jpackage links a runtime of those modules only (jlink) and writes an application image with two
# launchers: the game drawn with OpenGL, on AWT where OpenGL is not available, and "<Name>-AWT" (argument --awt, ADR-0523);
# the second one only where LWJGL has natives (it has none for Linux x86, ADR-0393).
# A packaged game links no class of the session of the desktop editor (editor-attachment.md, "Release builds",
# ADR-0408): the JAR of lionengine-edit-session is left out of the JARs, and the script fails when a JAR of the image
# holds an entry under com/b3dgs/lionengine/edit/session/. The games create that session in a development build only,
# which a packaged game never is.
# The runtime notice (ADR-0336 decision 3, ADR-0419): RUNTIME.txt, next to the application at the root of the image,
# states the OpenJDK build the package carries (the JDK that made it), its license and where its source is; the legal
# folder of the runtime is kept as jlink makes it. The check of the image fails without both.
# The archive is a .zip on Windows and a .tar.gz elsewhere, which keeps the executable bits and the links of macOS.
# Written for bash 3.2 too (macOS): an empty array is expanded with ${A[@]+"${A[@]}"} under set -u.
set -euo pipefail

# The package of the session of the desktop editor, which no packaged game holds (ADR-0408).
SESSION="com/b3dgs/lionengine/edit/session/"

# Prints each JAR under the folder $1 holding an entry of $SESSION, and fails if there is one, if a JAR cannot be listed
# or if the folder holds no JAR. The jar tool of the JDK lists the entries, the same on the three systems.
check_session() {
    local jar_tool="jar" found=0 checked=0 jar entries
    [ -z "${JAVA_HOME:-}" ] || jar_tool="$JAVA_HOME/bin/jar"
    while IFS= read -r jar; do
        checked=$((checked + 1))
        # Listed first: in a pipeline, a failure of the jar tool would read as "no entry of the session".
        if ! entries="$("$jar_tool" --list --file "$jar")"; then
            echo "Cannot list the entries of the JAR $jar" >&2
            found=1
        elif printf '%s\n' "$entries" | tr -d '\r' | grep "^$SESSION" > /dev/null; then
            echo "A packaged game must hold no class of the session of the desktop editor ($SESSION): $jar" >&2
            found=1
        fi
    done < <(find "$1" -name '*.jar')
    if [ "$checked" -eq 0 ]; then
        echo "No JAR under $1 to check" >&2
        return 1
    fi
    [ "$found" -eq 0 ] || return 1
    echo "No class of the session in the $checked JARs of $1"
}

# Fails when the image under $1 holds a class of the session, or lacks RUNTIME.txt or the legal notices of its runtime.
check_image() {
    local failed=0
    check_session "$1" || failed=1
    if [ ! -s "$1/RUNTIME.txt" ]; then
        echo "A package must hold RUNTIME.txt (the OpenJDK build it carries and its source): $1" >&2
        failed=1
    fi
    if [ -z "$(find "$1" -type d -path '*legal/java.base' | head -1)" ]; then
        echo "A package must keep the legal notices of its runtime (legal/java.base): $1" >&2
        failed=1
    fi
    return "$failed"
}

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SOURCE=""
GAME=""
OUT=""
BUILD=1
while [ $# -gt 0 ]; do
    case "$1" in
        --output) shift; OUT="$1" ;;
        --source-url) shift; SOURCE="$1" ;;
        --skip-build) BUILD=0 ;;
        --check-image) shift; check_image "$1"; exit $? ;;
        -h|--help) sed -n '2,32p' "$0"; exit 0 ;;
        -*) echo "Unknown option: $1 (see --help)" >&2; exit 2 ;;
        *) GAME="$1" ;;
    esac
    shift
done

case "$GAME" in
    neon-rally) NAME="NeonRally"; MAIN="rally.app.NeonRally" ;;
    pearl-puff) NAME="PearlPuff"; MAIN="reef.app.PearlPuff" ;;
    fox-hop) NAME="FoxHop"; MAIN="meadow.app.FoxHop" ;;
    star-moth) NAME="StarMoth"; MAIN="nebula.app.StarMoth" ;;
    grim-hollow) NAME="GrimHollow"; MAIN="hollow.app.GrimHollow" ;;
    bog-and-bone) NAME="BogAndBone"; MAIN="bog.app.BogAndBone" ;;
    moonlit-colonnade) NAME="MoonlitColonnade"; MAIN="colonnade.MoonlitColonnade" ;;
    copper-coast) NAME="CopperCoast"; MAIN="coast.app.CopperCoast" ;;
    crimson-fell) NAME="CrimsonFell"; MAIN="fell.app.CrimsonFell" ;;
    windfall-ridge) NAME="WindfallRidge"; MAIN="ridge.app.WindfallRidge" ;;
    showcase) NAME="LionEngineShowcase"; MAIN="launcher.app.ShowcaseLauncher" ;;
    *) echo "Unknown game '$GAME' (see --help)" >&2; exit 2 ;;
esac
MAIN="com.b3dgs.lionengine.showcase.$MAIN"
# The files of a game are in the folder of its package; its launcher is in the application sub-package `app` of that
# package (ADR-0456), but for the demo Moonlit Colonnade, one flat package.
FOLDER="${MAIN%.*}"
FOLDER="${FOLDER%.app}"
FOLDER="${FOLDER//.//}"

# The system of this machine and the architecture of the JDK that packages (its runtime is the one linked into the
# package), as the classifiers of the LWJGL natives name them.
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
JDK_ARCH="$("$JAVA" -XshowSettings:properties -version 2>&1 | sed -n 's/^ *os\.arch = //p' | tr -d '\r')"
case "$JDK_ARCH" in
    amd64|x86_64) NATIVES="natives-$SYSTEM"; ARCH="x86_64" ;;
    aarch64) NATIVES="natives-$SYSTEM-arm64"; ARCH="arm64" ;;
    x86|i386) NATIVES="natives-$SYSTEM-x86"; ARCH="x86" ;;
    arm) NATIVES="natives-$SYSTEM-arm32"; ARCH="arm32" ;;
    *) echo "Unsupported JDK architecture '$JDK_ARCH'" >&2; exit 2 ;;
esac

[ -n "$OUT" ] || OUT="$ROOT/target/showcase-package"
mkdir -p "$OUT"
OUT="$(cd "$OUT" && pwd)"
if [ "$SYSTEM" = "windows" ]; then
    # Paths the Windows tools (jdeps, jpackage) read as they are, also inside an argument such as NAME=PATH.
    OUT="$(cygpath -m "$OUT")"
fi
LIB="$OUT/lib"
cd "$ROOT"

VERSION="$(sed -n 's:.*<version>\([0-9][0-9.]*\)\(-SNAPSHOT\)\{0,1\}</version>.*:\1:p' lionengine-showcase/pom.xml | head -1)"
JAR="lionengine-showcase-$(sed -n 's:.*<version>\(.*\)</version>.*:\1:p' lionengine-showcase/pom.xml | head -1).jar"

if [ "$BUILD" -eq 1 ]; then
    rm -rf "$LIB"
    # The engine modules are installed in the local Maven repository, so that the copy of the runtime dependencies of
    # lionengine-showcase alone finds their JARs (and leaves out the test JARs of the other modules of the reactor).
    mvn -B -ntp -pl lionengine-showcase -am install \
        -DskipTests -Dcheckstyle.skip=true -Dmaven.javadoc.skip=true
    mvn -B -ntp -pl lionengine-showcase dependency:copy-dependencies \
        -DincludeScope=runtime -DoutputDirectory="$LIB"
    cp "lionengine-showcase/target/$JAR" "$LIB/"
fi
[ -f "$LIB/$JAR" ] || { echo "No $LIB/$JAR: run without --skip-build" >&2; exit 2; }
# The session of the desktop editor, for development builds only (ADR-0408).
rm -f "$LIB"/lionengine-edit-session-*.jar

# Only the natives of this system and architecture.
for natives in "$LIB"/*-natives-*.jar; do
    [ -e "$natives" ] || continue
    case "$natives" in
        *"-$NATIVES.jar") ;;
        *) rm -f "$natives" ;;
    esac
done

# The JDK modules the JARs use, plus the locale data of the six languages of the games (ADR-0204). The classes of the
# multi-release JARs (LWJGL) are read as a Java 21 runtime loads them, which a later runtime does too with the option
# below.
# jdeps prints its warnings (split packages of the LWJGL JARs) before the list, on the same output: keep the last line.
MODULES="$("$JDEPS" --multi-release 21 --ignore-missing-deps --print-module-deps --class-path "$LIB/*" "$LIB"/*.jar \
    | tail -n 1 | tr -d '\r')"
MODULES="$MODULES,jdk.localedata"
echo "JDK modules: $MODULES"

ICON=()
if [ "$SYSTEM" = "linux" ]; then
    ICON=(--icon "lionengine-showcase/src/main/resources/$FOLDER/images/icon.png")
fi

# ADR-0393: LWJGL needs no JVM option on a runtime before Java 24. From Java 24 the first option keeps its JNI
# bindings, which allocate nothing (the multi-release JARs read as Java 21 reads them), and the two others silence the
# warnings of the JDK about JNI and sun.misc.Unsafe; a Java 21 runtime refuses the last one and would not start.
JAVA_FEATURE="$("$JAVA" -XshowSettings:properties -version 2>&1 \
    | sed -n 's/^ *java\.specification\.version = //p' | tr -d '\r')"
LATER=""
JAVA_OPTIONS=()
if [ "${JAVA_FEATURE:-21}" -ge 24 ]; then
    LATER="-Djdk.util.jar.version=21 --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow "
    JAVA_OPTIONS=(--java-options "-Djdk.util.jar.version=21" --java-options "--enable-native-access=ALL-UNNAMED"
        --java-options "--sun-misc-unsafe-memory-access=allow")
fi

# The first launcher runs the game on the LWJGL platform, which needs the first thread on macOS (ADR-0164), or on AWT
# where OpenGL is not available. The second one runs it on AWT, which must not have the first thread on macOS: its
# options replace those of the first launcher, so they are repeated without it. It is left out where LWJGL publishes no
# natives for the system and architecture: the first launcher runs on AWT there.
AWT=()
if ls "$LIB"/lwjgl-*-"$NATIVES".jar > /dev/null 2>&1; then
    PROPERTIES="$OUT/awt.properties"
    {
        echo "arguments=--awt"
        if [ "$SYSTEM" = "macos" ]; then
            # Never empty: an empty value would keep the options of the first launcher.
            echo "java-options=${LATER}-Dapple.awt.application.name=$NAME"
        fi
    } > "$PROPERTIES"
    AWT=(--add-launcher "$NAME-AWT=$PROPERTIES")
    if [ "$SYSTEM" = "macos" ]; then
        JAVA_OPTIONS+=(--java-options "-XstartOnFirstThread")
    fi
else
    echo "No LWJGL natives for $NATIVES: the package has the AWT launcher only"
fi

IMAGE="$OUT/image"
rm -rf "$IMAGE"
mkdir -p "$IMAGE"
"$JPACKAGE" --type app-image \
    --name "$NAME" \
    --app-version "$VERSION" \
    --vendor "Byron 3D Games Studio" \
    --input "$LIB" \
    --main-jar "$JAR" \
    --main-class "$MAIN" \
    --add-modules "$MODULES" \
    --jlink-options "--strip-debug --no-man-pages --no-header-files --include-locales=en,fr,es,de,pt,it" \
    ${AWT[@]+"${AWT[@]}"} \
    ${JAVA_OPTIONS[@]+"${JAVA_OPTIONS[@]}"} \
    ${ICON[@]+"${ICON[@]}"} \
    --dest "$IMAGE"

# The runtime notice (ADR-0336 decision 3): the build of the JDK that made the package, linked unmodified by jlink.
java_property() {
    "$JAVA" -XshowSettings:properties -version 2>&1 | tr -d '\r' | sed -n "s/^ *$1 = //p" | head -1
}
[ -n "$SOURCE" ] || SOURCE="$(java_property java.vendor.url)"
[ -n "$SOURCE" ] || SOURCE="https://openjdk.org/"
cat > "$IMAGE/RUNTIME.txt" <<NOTICE
The Java runtime of this game is an unmodified OpenJDK build, linked by jlink with the JDK modules the game uses.

Build: $(java_property java.vendor) $(java_property java.runtime.name) $(java_property java.runtime.version)
License: GPL-2.0-only WITH Classpath-exception-2.0 (its notices are in the legal folder of the runtime)
Source: $SOURCE

The game is part of LionEngine, GPL-3.0: https://github.com/b3dgs/lionengine
NOTICE

check_image "$IMAGE"

ARCHIVE="$NAME-$SYSTEM-$ARCH"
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
