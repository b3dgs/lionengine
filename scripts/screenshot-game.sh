#!/usr/bin/env bash
# Runs a showcase game on a virtual display, plays a list of steps and saves screenshots (docs/testing.md,
# "Looking at a game"). A check for the author of a visual change, not a test: nothing is compared.
#
# Usage (from the repository root, after a build of the modules, for example mvn -B -pl lionengine-showcase -am verify):
#     scripts/screenshot-game.sh GAME OUTPUT.png [STEP...]
#
# GAME: meadow (Fox Hop), hollow (Grim Hollow), bog (Bog and Bone), nebula (Star Moth), rally (Neon Rally),
#       reef (Pearl Puff), colonnade (Moonlit Colonnade), coast (Copper Coast), fell (Crimson Fell),
#       ridge (Windfall Ridge), launcher (the launcher of the games), or a fully qualified main class.
# STEP, played in order once the window is up and focused:
#     wait:SECONDS      wait (decimals allowed)
#     key:KEY           press and release a key (xdotool key names: Return, Escape, Right, space, a...)
#     down:KEY, up:KEY  hold or release a key
#     click:X,Y         click the left button at a point of the screen (1280 x 800)
#     shot:FILE.png     save a screenshot now
# OUTPUT.png is saved after the last step. The game prints its log to OUTPUT.png.log. The script fails when the game
# ends before its window or before the first screenshot, and when a screenshot cannot be written.
#
# Needs Xvfb (xvfb-run), xdotool and ImageMagick (import); the environment setup script installs xdotool. The
# classpath is the target/classes folders of the modules (never the engine JARs of ~/.m2, which may be older) and the
# third-party JARs listed by Maven into lionengine-showcase/target/classpath.txt, again once a pom.xml is newer. No window manager runs on the
# virtual display: the script focuses the game window and clicks its bottom-right pixel, without which the keys do not reach it.
set -euo pipefail

if [ $# -lt 2 ]; then
    sed -n '2,23p' "$0"
    exit 2
fi
GAME=$1
OUTPUT=$2
shift 2

case "$GAME" in
    meadow) MAIN=com.b3dgs.lionengine.showcase.meadow.app.FoxHop ;;
    hollow) MAIN=com.b3dgs.lionengine.showcase.hollow.app.GrimHollow ;;
    bog) MAIN=com.b3dgs.lionengine.showcase.bog.app.BogAndBone ;;
    nebula) MAIN=com.b3dgs.lionengine.showcase.nebula.app.StarMoth ;;
    rally) MAIN=com.b3dgs.lionengine.showcase.rally.app.NeonRally ;;
    reef) MAIN=com.b3dgs.lionengine.showcase.reef.app.PearlPuff ;;
    colonnade) MAIN=com.b3dgs.lionengine.showcase.colonnade.MoonlitColonnade ;;
    coast) MAIN=com.b3dgs.lionengine.showcase.coast.app.CopperCoast ;;
    fell) MAIN=com.b3dgs.lionengine.showcase.fell.app.CrimsonFell ;;
    ridge) MAIN=com.b3dgs.lionengine.showcase.ridge.app.WindfallRidge ;;
    launcher) MAIN=com.b3dgs.lionengine.showcase.launcher.app.ShowcaseLauncher ;;
    *.*) MAIN=$GAME ;;
    *) echo "Unknown game: $GAME" >&2; exit 2 ;;
esac

for tool in xvfb-run xdotool import; do
    command -v "$tool" > /dev/null || { echo "Missing tool: $tool" >&2; exit 2; }
done
[ -d lionengine-showcase/target/classes ] || { echo "Build the showcase first (mvn -B -pl lionengine-showcase -am verify)" >&2; exit 2; }

JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}
# The classes are compiled for Java 21 (ADR-0393), which a later JDK runs too: a shell that points JAVA_HOME at an
# older JDK falls back to the JDK 21 folder.
if ! "$JAVA_HOME/bin/java" -version 2>&1 | grep -Eq 'version "(2[1-9]|[3-9][0-9])'; then
    JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
fi
LIST=lionengine-showcase/target/classpath.txt
if [ ! -s "$LIST" ] || [ -n "$(find . -name target -prune -o -name pom.xml -newer "$LIST" -print)" ]; then
    (cd lionengine-showcase && "${MVN:-mvn}" -B -q dependency:build-classpath -Dmdep.outputFile=target/classpath.txt)
    # Maven leaves an unchanged list as it is, which would stay older than the pom.xml.
    touch "$LIST"
fi
THIRD=$(tr ':' '\n' < "$LIST" | grep -v '/com/b3dgs/lionengine/' | paste -sd: -)
OWN=$(ls -d lionengine-*/target/classes | paste -sd: -)
CLASSPATH_ALL="$OWN:$THIRD"

STEPS=$(mktemp)
trap 'rm -f "$STEPS"' EXIT
printf '%s\n' "$@" > "$STEPS"

export JAVA_HOME CLASSPATH_ALL MAIN OUTPUT STEPS
xvfb-run -a -s "-screen 0 1280x800x24" bash -c '
    set -u
    "$JAVA_HOME/bin/java" -cp "$CLASSPATH_ALL" "$MAIN" > "$OUTPUT.log" 2>&1 &
    GAME_PID=$!
    trap "kill $GAME_PID 2>/dev/null" EXIT
    ended() {
        wait "$GAME_PID"
        echo "The game ended by itself (exit $?) before $1; see $OUTPUT.log" >&2
        exit 1
    }
    SHOTS=0
    shoot() {
        if [ "$SHOTS" -eq 0 ] && ! kill -0 "$GAME_PID" 2>/dev/null; then
            ended "the first screenshot"
        fi
        SHOTS=$((SHOTS + 1))
        if ! import -window root "$1" || [ ! -s "$1" ]; then
            echo "Could not write the screenshot $1" >&2
            exit 1
        fi
    }
    WINDOW=""
    for _ in $(seq 1 60); do
        WINDOW=$(xdotool search --onlyvisible --name "." 2>/dev/null | tail -1 || true)
        [ -n "$WINDOW" ] && break
        kill -0 "$GAME_PID" 2>/dev/null || ended "its window"
        sleep 0.5
    done
    if [ -z "$WINDOW" ]; then
        echo "No game window after 30 s; see $OUTPUT.log" >&2
        exit 1
    fi
    sleep 3
    xdotool windowfocus --sync "$WINDOW"
    eval "$(xdotool getwindowgeometry --shell "$WINDOW")"
    xdotool mousemove --sync $((X + WIDTH - 2)) $((Y + HEIGHT - 2)) click 1
    sleep 0.5
    while IFS= read -r step; do
        [ -z "$step" ] && continue
        value=${step#*:}
        case "$step" in
            wait:*) sleep "$value" ;;
            key:*) xdotool key "$value" ;;
            down:*) xdotool keydown "$value" ;;
            up:*) xdotool keyup "$value" ;;
            click:*) xdotool mousemove "${value%,*}" "${value#*,}" click 1 ;;
            shot:*) shoot "$value" ;;
            *) echo "Unknown step: $step" >&2 ;;
        esac
    done < "$STEPS"
    shoot "$OUTPUT"
    kill "$GAME_PID" 2>/dev/null
    wait "$GAME_PID" 2>/dev/null
    exit 0
'
echo "Saved $OUTPUT"
