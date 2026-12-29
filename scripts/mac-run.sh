#!/usr/bin/env bash
# Mac run checklist as a script: docs/roadmap.md, section "Mac run checklist" (ADR-0164, ADR-0166, ADR-0167).
#
# It runs every automated step of the checklist and records everything into one folder, which is attached to the ADR
# of a change that needs it.
#
#   scripts/mac-run.sh                  automated steps only (what the macOS job of mac-run.yml runs)
#   scripts/mac-run.sh --interactive    also the steps that need a person: it launches each game, then asks yes/no
#   scripts/mac-run.sh --gamepad        also the physical gamepad tests; plug a gamepad in first
#   scripts/mac-run.sh --opengl         only the steps of OpenGL: builds without the tests of step 1, no step 2
#   scripts/mac-run.sh --simulate       also step 6, on a hosted Mac only: a virtual Retina display and a French keyboard
#   scripts/mac-run.sh --output DIR     results folder (default target/mac-run/<date>)
#
# Written for the bash 3.2 of macOS. On Linux it runs too, under xvfb-run, without -XstartOnFirstThread and without
# the macOS-only commands: a dry run of the script itself, which answers nothing about macOS.
set -u

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
INTERACTIVE=0
GAMEPAD=0
OPENGL=0
SIMULATE=0
OUT=""
while [ $# -gt 0 ]; do
    case "$1" in
        --interactive) INTERACTIVE=1 ;;
        --gamepad) GAMEPAD=1 ;;
        --opengl) OPENGL=1 ;;
        --simulate) SIMULATE=1 ;;
        --output) shift; OUT="$1" ;;
        -h|--help) sed -n '2,17p' "$0"; exit 0 ;;
        *) echo "Unknown option: $1 (see --help)" >&2; exit 2 ;;
    esac
    shift
done
[ -n "$OUT" ] || OUT="$ROOT/target/mac-run/$(date -u +%Y%m%d-%H%M%S)"
mkdir -p "$OUT/logs" "$OUT/probes" "$OUT/screens" "$OUT/reports" "$OUT/crashes"
OUT="$(cd "$OUT" && pwd)"
cd "$ROOT" || exit 2

if [ "$(uname -s)" = "Darwin" ]; then
    MAC=1
    FIRST_THREAD="-XstartOnFirstThread"
else
    MAC=0
    FIRST_THREAD=""
fi
# ADR-0393: LWJGL needs no JVM option on a JDK before 24. From JDK 24 the first option keeps its JNI bindings (the
# multi-release JAR read as JDK 21 reads it) and the two others silence the JDK warnings; a JDK 21 refuses the last.
JOPTS=""
JAVA_FEATURE="$(java -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java\.specification\.version = //p')"
if [ "${JAVA_FEATURE:-21}" -ge 24 ]; then
    JOPTS="-Djdk.util.jar.version=21 --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow"
fi
STEPS="$OUT/steps.md"
ANSWERS="$OUT/answers.md"
FAILED=0
printf '| Step | Result | Detail |\n|---|---|---|\n' > "$STEPS"
printf '| Step | Question | Answer |\n|---|---|---|\n' > "$ANSWERS"

say() {
    printf '\n=== %s\n' "$*"
}

# record STEP RESULT DETAIL: one row of the table of steps; FAIL, TIMEOUT and a game that ended by itself with an error
# (EXITED with a non-zero code) make the script exit with 1.
record() {
    printf '| %s | %s | %s |\n' "$1" "$2" "$3" >> "$STEPS"
    printf '%s: %s %s\n' "$1" "$2" "$3"
    case "$2" in
        "EXITED (exit 0)") ;;
        FAIL*|TIMEOUT*|EXITED*) FAILED=1 ;;
    esac
}

# kill_tree PID SIGNAL: the process and every descendant (Maven forks the test JVMs).
kill_tree() {
    local child
    for child in $(pgrep -P "$1" 2>/dev/null); do
        kill_tree "$child" "$2"
    done
    kill "-$2" "$1" 2>/dev/null
}

# dump_java PID FILE: thread dumps of the Java processes among the process and its descendants, to see where a hang is.
dump_java() {
    local child
    if ps -o command= -p "$1" 2>/dev/null | grep -q java; then
        {
            echo "===== thread dump of process $1: $(ps -o command= -p "$1" | cut -c1-200)"
            jcmd "$1" Thread.print 2>&1
        } >> "$2"
    fi
    for child in $(pgrep -P "$1" 2>/dev/null); do
        dump_java "$child" "$2"
    done
}

# run_logged SECONDS LOG COMMAND...: runs a command with its output in LOG; returns its exit code, or 124 when it was
# stopped after SECONDS (a hang is a result too: AWT in a JVM started with -XstartOnFirstThread may hang). Before it
# stops a hung command, it writes the thread dumps of its Java processes to LOG.threads.txt.
run_logged() {
    local seconds="$1" log="$2" pid dog rc
    shift 2
    "$@" > "$log" 2>&1 &
    pid=$!
    rm -f "$log.timeout"
    (
        sleep "$seconds"
        if kill -0 "$pid" 2>/dev/null; then
            touch "$log.timeout"
            dump_java "$pid" "$log.threads.txt"
            kill_tree "$pid" TERM
            sleep 5
            kill_tree "$pid" KILL
        fi
    ) > /dev/null 2>&1 &
    dog=$!
    wait "$pid"
    rc=$?
    kill_tree "$dog" TERM
    wait "$dog" 2>/dev/null
    if [ -f "$log.timeout" ]; then
        rm -f "$log.timeout"
        return 124
    fi
    return "$rc"
}

# maven STEP SECONDS ARGS...: one Maven run, recorded with its test counts.
maven() {
    local step="$1" seconds="$2" log rc tests
    shift 2
    log="$OUT/logs/$step.log"
    say "$step: mvn -B $*"
    run_logged "$seconds" "$log" mvn -B "$@"
    rc=$?
    # The module totals (the lines without "-- in"), summed over the modules of the run.
    tests="$(grep -E '^\[(INFO|WARNING|ERROR)\] Tests run: [0-9]+, Failures: [0-9]+, Errors: [0-9]+, Skipped: [0-9]+$' "$log" \
             | sed -E 's/[^0-9]+/ /g' \
             | awk '{ r += $1; f += $2; e += $3; s += $4; n++ }
                    END { if (n) printf "tests %d, failures %d, errors %d, skipped %d", r, f, e, s }')"
    if [ "$rc" -eq 124 ]; then
        record "$step" "TIMEOUT after ${seconds} s" "mvn -B $*; logs/$step.log"
    elif [ "$rc" -ne 0 ]; then
        record "$step" "FAIL (exit $rc)" "mvn -B $*; ${tests:-no test summary}; logs/$step.log"
    else
        record "$step" "PASS" "mvn -B $*; ${tests:-no test summary}"
    fi
    return "$rc"
}

# screenshot NAME: the whole screen, macOS only (needs the Screen Recording permission of the terminal).
screenshot() {
    if [ "$MAC" -eq 1 ]; then
        screencapture -x "$OUT/screens/$1.png" 2>/dev/null || echo "no screenshot for $1" >> "$OUT/screens/missing.txt"
    fi
}

# launch STEP SECONDS JAVA_ARGS...: starts a game, takes a screenshot after 5 s, and tells whether it still runs after
# SECONDS (then stops it); in interactive mode the person plays and closes it instead.
launch() {
    local step="$1" seconds="$2" log pid alive
    shift 2
    log="$OUT/logs/$step.log"
    say "$step: java $*"
    if [ "$INTERACTIVE" -eq 1 ]; then
        echo "Play, check the questions that follow, then close the window."
        java "$@" > "$log" 2>&1
        record "$step" "RAN (exit $?)" "java $*; logs/$step.log"
        return
    fi
    java "$@" > "$log" 2>&1 &
    pid=$!
    sleep 5
    screenshot "$step"
    sleep "$((seconds - 5))"
    if kill -0 "$pid" 2>/dev/null; then
        alive="still running after ${seconds} s (stopped by the script)"
        kill_tree "$pid" TERM
        sleep 2
        kill_tree "$pid" KILL
        wait "$pid" 2>/dev/null
        if [ "$MAC" -eq 1 ]; then
            alive="$alive; screens/$step.png"
        fi
        record "$step" "RUNNING" "$alive; logs/$step.log"
    else
        wait "$pid"
        record "$step" "EXITED (exit $?)" "java $*; first lines: $(head -c 300 "$log" | tr '\n|' ' /')"
    fi
}

# ask STEP QUESTION: a yes/no/text answer from the person, interactive mode only.
ask() {
    local answer
    if [ "$INTERACTIVE" -eq 1 ]; then
        printf '%s: %s ' "$1" "$2"
        read -r answer
    else
        answer="not run (needs a person: --interactive)"
    fi
    printf '| %s | %s | %s |\n' "$1" "$2" "${answer:-no answer}" >> "$ANSWERS"
}

write_probes() {
    cat > "$OUT/probes/AwtProbe.java" <<'JAVA'
import java.awt.DisplayMode;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;

/** Step 2 of the Mac run checklist: the AWT display modes of the default monitor against its bounds and scale. */
public class AwtProbe
{
    public static void main(String[] args)
    {
        final GraphicsDevice device = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        final GraphicsConfiguration config = device.getDefaultConfiguration();
        final DisplayMode mode = device.getDisplayMode();
        final Rectangle bounds = config.getBounds();
        final double scale = config.getDefaultTransform().getScaleX();
        System.out.println("current mode: " + mode.getWidth() + "x" + mode.getHeight() + " @" + mode.getRefreshRate()
                           + " Hz, depth " + mode.getBitDepth());
        System.out.println("bounds: " + bounds.width + "x" + bounds.height + " at " + bounds.x + "," + bounds.y);
        System.out.println("scale: " + scale + " x " + config.getDefaultTransform().getScaleY());
        System.out.println("full screen supported: " + device.isFullScreenSupported() + ", display change supported: "
                           + device.isDisplayChangeSupported());
        for (final DisplayMode listed : device.getDisplayModes())
        {
            System.out.println("mode: " + listed.getWidth() + "x" + listed.getHeight() + " @" + listed.getRefreshRate()
                               + " Hz, depth " + listed.getBitDepth());
        }
        final String reading;
        if (scale <= 1.0)
        {
            reading = "scale 1: a Retina display is needed to tell points from pixels";
        }
        else if (mode.getWidth() == bounds.width)
        {
            reading = "current mode = bounds at a scale above 1: AWT gives the desktop mode in points, as expected (ADR-0572)";
        }
        else if (mode.getWidth() == (int) Math.round(bounds.width * scale))
        {
            reading = "current mode = bounds times the scale: AWT gives device pixels (no change for AWT)";
        }
        else
        {
            reading = "current mode matches neither: TO BE DEFINED (keep the whole output for the ADR)";
        }
        System.out.println("reading of the display modes (AWT): " + reading);
    }
}
JAVA
    cat > "$OUT/probes/GlfwProbe.java" <<'JAVA'
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.system.MemoryUtil;

/** Step 3b of the Mac run checklist: the GLFW video modes, the window scale and the OpenGL 2.1 context of LwjglGlfw. */
public class GlfwProbe
{
    /** Creates a hidden window with a context request; major 0 keeps the default hints. */
    private static long create(String label, int major, int minor, boolean core)
    {
        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        if (major > 0)
        {
            GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_OPENGL_API);
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, major);
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, minor);
        }
        if (core)
        {
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);
        }
        final long window = GLFW.glfwCreateWindow(320, 240, "", MemoryUtil.NULL, MemoryUtil.NULL);
        System.out.println(label + ": " + (window == MemoryUtil.NULL ? "no window" : "window created"));
        return window;
    }

    /** Prints the context of a window, made current then released. */
    private static void describe(long window)
    {
        GLFW.glfwMakeContextCurrent(window);
        final GLCapabilities caps = GL.createCapabilities();
        System.out.println("  GL_VERSION: " + GL11.glGetString(GL11.GL_VERSION));
        System.out.println("  GL_RENDERER: " + GL11.glGetString(GL11.GL_RENDERER));
        System.out.println("  GL_SHADING_LANGUAGE_VERSION: " + GL11.glGetString(GL20.GL_SHADING_LANGUAGE_VERSION));
        System.out.println("  OpenGL21: " + caps.OpenGL21 + ", OpenGL30: " + caps.OpenGL30
                           + ", GL_ARB_framebuffer_object: " + caps.GL_ARB_framebuffer_object
                           + ", glGenFramebuffers: " + (caps.glGenFramebuffers != MemoryUtil.NULL));
        GL.setCapabilities(null);
        GLFW.glfwMakeContextCurrent(MemoryUtil.NULL);
    }

    public static void main(String[] args)
    {
        GLFWErrorCallback.createPrint(System.out).set();
        if (!GLFW.glfwInit())
        {
            System.out.println("glfwInit failed");
            System.exit(2);
        }
        System.out.println("GLFW " + GLFW.glfwGetVersionString());
        final long monitor = GLFW.glfwGetPrimaryMonitor();
        final GLFWVidMode current = GLFW.glfwGetVideoMode(monitor);
        System.out.println("current video mode: " + current.width() + "x" + current.height() + " @"
                           + current.refreshRate() + " Hz");
        final GLFWVidMode.Buffer modes = GLFW.glfwGetVideoModes(monitor);
        for (int i = modes.position(); i < modes.limit(); i++)
        {
            final GLFWVidMode mode = modes.get(i);
            System.out.println("video mode: " + mode.width() + "x" + mode.height() + " @" + mode.refreshRate() + " Hz");
        }
        final float[] scaleX = new float[1];
        final float[] scaleY = new float[1];
        GLFW.glfwGetMonitorContentScale(monitor, scaleX, scaleY);
        System.out.println("monitor content scale: " + scaleX[0] + " x " + scaleY[0]);
        final int[] x = new int[1];
        final int[] y = new int[1];
        final int[] w = new int[1];
        final int[] h = new int[1];
        GLFW.glfwGetMonitorWorkarea(monitor, x, y, w, h);
        System.out.println("work area: " + w[0] + "x" + h[0] + " at " + x[0] + "," + y[0]);

        // The hints of LwjglGlfw.createWindow: OpenGL 2.1, a legacy context on macOS.
        final long window = create("context of LwjglGlfw (OpenGL 2.1, legacy on macOS)", 2, 1, false);
        if (window != MemoryUtil.NULL)
        {
            GLFW.glfwGetWindowSize(window, w, h);
            final int[] fw = new int[1];
            final int[] fh = new int[1];
            GLFW.glfwGetFramebufferSize(window, fw, fh);
            final double ratio = fw[0] / (double) w[0];
            System.out.println("window: " + w[0] + "x" + h[0] + ", framebuffer: " + fw[0] + "x" + fh[0] + ", ratio "
                               + ratio);
            describe(window);
            System.out.println("reading of the display modes (GLFW): "
                               + (ratio <= 1.0 ? "ratio 1: a Retina display is needed to tell points from pixels"
                                               : "video mode width x ratio = " + Math.round(current.width() * ratio)
                                                 + ": equal to the panel width of system_profiler means the modes are"
                                                 + " in screen coordinates, as expected (ADR-0572)"));
            GLFW.glfwDestroyWindow(window);
        }
        // Two other requests, to tell a refused OpenGL 2.1 context from a machine without OpenGL renderer.
        final long other = create("default context hints", 0, 0, false);
        if (other != MemoryUtil.NULL)
        {
            describe(other);
            GLFW.glfwDestroyWindow(other);
        }
        final long core = create("OpenGL 3.2 core, forward compatible", 3, 2, true);
        if (core != MemoryUtil.NULL)
        {
            describe(core);
            GLFW.glfwDestroyWindow(core);
        }
        System.out.println("reading of OpenGL (GLFW): "
                           + (window != MemoryUtil.NULL ? "the OpenGL 2.1 context of the platform opens"
                                                       : other == MemoryUtil.NULL && core == MemoryUtil.NULL
                                                         ? "no OpenGL context at all: this machine has no OpenGL"
                                                           + " renderer for GLFW"
                                                         : "only the OpenGL 2.1 request fails: a defect"));
        GLFW.glfwTerminate();
    }
}
JAVA
}

# probe STEP CLASSPATH SOURCE [JVM options]: a single-file program of the probes folder.
probe() {
    local step="$1" cp="$2" source="$3" rc
    shift 3
    say "$step: java $* $source"
    if [ -n "$cp" ]; then
        run_logged 120 "$OUT/logs/$step.log" java "$@" -cp "$cp" "$OUT/probes/$source"
    else
        run_logged 120 "$OUT/logs/$step.log" java "$@" "$OUT/probes/$source"
    fi
    rc=$?
    cp "$OUT/logs/$step.log" "$OUT/probes/$step.txt"
    if [ "$rc" -eq 0 ]; then
        record "$step" "PASS" "$(grep '^reading' "$OUT/logs/$step.log" | tr '\n|' ' /')"
    elif [ "$rc" -eq 124 ]; then
        record "$step" "TIMEOUT after 120 s" "logs/$step.log"
    else
        record "$step" "FAIL (exit $rc)" "logs/$step.log"
    fi
}

# classpath MODULE FILE: the runtime class path of an installed module, its classes first.
classpath() {
    mvn -B -q -pl "$1" dependency:build-classpath -Dmdep.includeScope=runtime -Dmdep.outputFile="$2" \
        > "$OUT/logs/classpath-$1.log" 2>&1
    printf '%s:%s' "$ROOT/$1/target/classes" "$(cat "$2" 2>/dev/null)"
}

# ---------------------------------------------------------------------------------------------------------------------
say "Step 0: machine (results in $OUT)"
{
    echo "date (UTC): $(date -u)"
    echo "commit: $(git rev-parse HEAD 2>/dev/null)"
    echo "uname: $(uname -a)"
    if [ "$MAC" -eq 1 ]; then
        sw_vers
        echo "cpu: $(sysctl -n machdep.cpu.brand_string 2>/dev/null)"
        echo "model: $(sysctl -n hw.model 2>/dev/null)"
    fi
    echo "--- java -version"
    java -version 2>&1
    echo "--- java properties"
    java -XshowSettings:properties -version 2>&1 | grep -E 'os\.arch|os\.version|java\.version |java\.vendor ='
    echo "--- mvn -v"
    mvn -v 2>&1
    if [ "$MAC" -eq 1 ]; then
        echo "--- system_profiler SPDisplaysDataType"
        system_profiler SPDisplaysDataType 2>&1
        echo "--- system_profiler SPUSBDataType SPBluetoothDataType (gamepads)"
        system_profiler SPUSBDataType SPBluetoothDataType 2>&1 | grep -i -E -B2 -A2 'game|controller|xbox|dualsense|dualshock|joy' || echo "no gamepad named in USB or Bluetooth"
    fi
} > "$OUT/machine.txt" 2>&1
record "0 machine" "RECORDED" "machine.txt"
ask "0 permissions" "Did macOS ask for a permission (Accessibility, Input Monitoring, Screen Recording)? Which, and was it granted?"

if [ "$OPENGL" -eq 1 ]; then
    say "Step 1: install the reactor without its tests"
    maven "1 install" 3600 install -DskipTests
else
    say "Step 1: install the reactor with its tests (the baseline of the macOS CI job)"
    maven "1 install" 3600 install
fi
# Without the tests, a failure is a build that does not compile: no other step would tell anything.
if [ "$?" -ne 0 ] && [ "$OPENGL" -eq 1 ]; then
    { cat "$STEPS"; grep -E '^\[ERROR\]' "$OUT/logs/1 install.log" | head -n 40; } | tee "$OUT/summary.md" > "$OUT/report.md"
    exit 1
fi

write_probes
if [ "$OPENGL" -eq 0 ]; then
    say "Step 2: the display modes of AWT"
    probe "2 awt-probe" "" AwtProbe.java -Djava.awt.headless=false
    if [ "$INTERACTIVE" -eq 1 ]; then
        printf 'Change System Settings, Displays, to another scaled setting (Larger Text or More Space), then press Enter. '
        read -r _
        probe "2 awt-probe-scaled" "" AwtProbe.java -Djava.awt.headless=false
    fi
    maven "2 platform-awt" 1200 -pl lionengine-platform-awt verify -Pplatform-tests
fi

say "Step 3: LwjglPlatform and input-glfw"
TEST_AGENT="-Dlwjgl.firstThread=$FIRST_THREAD"
LWJGL_CP="$(classpath lionengine-platform-lwjgl "$OUT/logs/cp-lwjgl.txt")"
probe "3b glfw-probe" "$LWJGL_CP" GlfwProbe.java $JOPTS $FIRST_THREAD
if [ "$MAC" -eq 1 ] && grep -q "no OpenGL context at all" "$OUT/logs/3b glfw-probe.log"; then
    # A virtual Mac has the software renderer of macOS only, which GLFW never asks for: the agent makes it accept it,
    # in every JVM started from here (scripts/mac-software-gl/software-gl.m).
    AGENT="$OUT/software-gl.dylib"
    if clang -dynamiclib -arch arm64 -arch x86_64 -framework AppKit -framework OpenGL -o "$AGENT" \
            "$ROOT/scripts/mac-software-gl/software-gl.m" > "$OUT/logs/3b software-gl.log" 2>&1; then
        export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -agentpath:$AGENT"
        # Surefire does not give that variable to the JVMs of the tests: the agent goes with their first thread option.
        TEST_AGENT="-Dlwjgl.firstThread=$FIRST_THREAD -agentpath:$AGENT"
        record "3b software-gl" "RECORDED" "no OpenGL graphics card: the steps from here use the software renderer of macOS"
        probe "3b glfw-probe-software" "$LWJGL_CP" GlfwProbe.java $JOPTS $FIRST_THREAD
    else
        record "3b software-gl" "FAIL" "logs/3b software-gl.log"
    fi
fi
maven "3a platform-lwjgl" 1200 -pl lionengine-platform-lwjgl verify -Pplatform-tests "$TEST_AGENT"
maven "3c input-glfw" 1200 -pl lionengine-input-glfw verify -Pplatform-tests "$TEST_AGENT"

EXAMPLES_CP="$(classpath lionengine-examples "$OUT/logs/cp-examples.txt")"
SHOWCASE_CP="$(classpath lionengine-showcase "$OUT/logs/cp-showcase.txt")"
EX=com.b3dgs.lionengine.examples
launch "3d MovingRectangleLwjgl" 12 $JOPTS $FIRST_THREAD -cp "$EXAMPLES_CP" $EX.render.MovingRectangleLwjgl
ask "3d frame" "MovingRectangleLwjgl: frame sharp and scaled FIT, resize rescales, Cmd+M pauses, close button stops it; what does Cmd+Q do?"
launch "3d CrtLwjgl" 12 $JOPTS $FIRST_THREAD -cp "$EXAMPLES_CP" $EX.render.CrtLwjgl
ask "3d crt" "CrtLwjgl: the CRT look as on Linux (curvature, scanlines)?"
launch "3d InputLwjgl" 12 $JOPTS $FIRST_THREAD -cp "$EXAMPLES_CP" $EX.input.InputLwjgl
ask "3d keys" "InputLwjgl: which engine key does each physical key give, on a US layout and on a non-US one (AZERTY)? Keys released after Cmd+Tab?"
launch "3d NeonRally-lwjgl" 15 $JOPTS $FIRST_THREAD -cp "$SHOWCASE_CP" com.b3dgs.lionengine.showcase.rally.app.NeonRally --lwjgl
ask "3d full-screen" "NeonRally --lwjgl: FULL_SCREEN and back, the desktop mode back at the close, the display modes offered by the settings?"
launch "3d MovingRectangleDesktop" 12 $JOPTS -cp "$EXAMPLES_CP" $EX.render.MovingRectangleDesktop
ask "3d icon" "Window and Dock icon of MovingRectangleDesktop and MovingRectangleLwjgl: the game's icon, or the default one?"
if [ "$MAC" -eq 1 ]; then
    say "3e: MovingRectangleLwjgl without -XstartOnFirstThread (an error is expected)"
    run_logged 60 "$OUT/logs/3e no-first-thread.log" java $JOPTS -cp "$EXAMPLES_CP" $EX.render.MovingRectangleLwjgl
    record "3e no-first-thread" "EXIT $?" "$(grep -m1 -E 'Exception|Error' "$OUT/logs/3e no-first-thread.log" | tr '|' '/')"
else
    record "3e no-first-thread" "NOT RUN" "macOS only"
fi
ask "3f monitors" "Optional: window dragged to a monitor of another scale: frame and cursor right?"

say "Step 4: physical gamepads"
if [ "$GAMEPAD" -eq 1 ]; then
    maven "4a input-sdl gamepad" 1200 -pl lionengine-input-sdl verify -Pgamepad-device-tests
    launch "4b GamepadDesktop" 20 $JOPTS -cp "$EXAMPLES_CP" $EX.input.GamepadDesktop
    ask "4b awt" "GamepadDesktop (AWT): slot mark lit, square moved by the left stick, unplug and plug again followed, focus away and back?"
    launch "4c GamepadLwjgl" 20 $JOPTS $FIRST_THREAD -cp "$EXAMPLES_CP" $EX.input.GamepadLwjgl
    ask "4c glfw" "GamepadLwjgl (GLFW): the same checks?"
    launch "4d NeonRally-awt" 20 $JOPTS -cp "$SHOWCASE_CP" com.b3dgs.lionengine.showcase.rally.app.NeonRally --awt
    ask "4d games" "NeonRally with --awt and with --lwjgl, played with the gamepad: works? Connection (USB or Bluetooth) and model?"
else
    record "4 gamepads" "NOT RUN" "needs a physical gamepad: --gamepad"
fi

say "Step 5: the LWJGL test settings on macOS (ADR-0164)"
# Reports of an earlier run would be counted as this one's: the execution lwjgl-first-thread runs on macOS only.
rm -rf lionengine-examples/target/surefire-reports-lwjgl lionengine-showcase/target/surefire-reports-lwjgl
rm -rf lionengine-launcher-desktop/target/surefire-reports-lwjgl
# The tests of the first-thread JVM alone when only OpenGL is asked.
GROUPS_OPTION="-Dgroups="
[ "$OPENGL" -eq 0 ] || GROUPS_OPTION="-Dgroups=lwjgl"
maven "5 launchers" 900 -pl lionengine-launcher-lwjgl,lionengine-launcher-desktop verify -Pplatform-tests "$TEST_AGENT"
maven "5 examples showcase" 2700 -pl lionengine-examples,lionengine-showcase verify -Pplatform-tests "$TEST_AGENT" \
    "$GROUPS_OPTION"
for module in lionengine-examples lionengine-showcase; do
    count="$(ls "$module/target/surefire-reports-lwjgl"/TEST-*.xml 2>/dev/null | wc -l | tr -d ' ')"
    record "5 $module lwjgl JVM" "${count} class(es)" "reports in $module/target/surefire-reports-lwjgl (copied to reports/)"
done
# An AWT game is never launched with -XstartOnFirstThread: AWT deadlocks there (ADR-0167).

if [ "$SIMULATE" -eq 1 ] && [ "$MAC" -eq 1 ]; then
    say "Step 6: a virtual Retina display and a French keyboard (ADR-0572)"
    for tool in retina-display keyboard-layout; do
        clang -fobjc-arc -framework AppKit -framework Carbon -o "$OUT/$tool" "scripts/mac-simulate/$tool.m" \
            > "$OUT/logs/6 $tool build.log" 2>&1 || record "6 $tool build" "FAIL" "logs/6 $tool build.log"
    done
    "$OUT/retina-display" > "$OUT/logs/6 retina-display.log" 2>&1 &
    DISPLAY_TOOL=$!
    sleep 10
    if grep -q READY "$OUT/logs/6 retina-display.log"; then
        record "6 retina-display" "RECORDED" "1440x900 points, 2880x1800 pixels, the main display"
        probe "6 awt-probe-retina" "" AwtProbe.java -Djava.awt.headless=false
        probe "6 glfw-probe-retina" "$LWJGL_CP" GlfwProbe.java $JOPTS $FIRST_THREAD
        maven "6 retina platform-awt" 900 -pl lionengine-platform-awt verify -Pplatform-tests
        maven "6 retina platform-lwjgl" 900 -pl lionengine-platform-lwjgl verify -Pplatform-tests "$TEST_AGENT" \
            -Dlionengine.platform.displayModes=true
        maven "6 retina input-glfw" 600 -pl lionengine-input-glfw verify -Pplatform-tests "$TEST_AGENT"
        launch "6 retina MovingRectangleLwjgl" 12 $JOPTS $FIRST_THREAD -cp "$EXAMPLES_CP" $EX.render.MovingRectangleLwjgl
        launch "6 retina MovingRectangleDesktop" 12 $JOPTS -cp "$EXAMPLES_CP" $EX.render.MovingRectangleDesktop
    else
        record "6 retina-display" "FAIL" "logs/6 retina-display.log"
    fi
    kill "$DISPLAY_TOOL" 2>/dev/null
    wait "$DISPLAY_TOOL" 2>/dev/null
    if "$OUT/keyboard-layout" com.apple.keylayout.French > "$OUT/logs/6 keyboard-layout.log" 2>&1; then
        maven "6 french input-glfw" 600 -pl lionengine-input-glfw verify -Pplatform-tests "$TEST_AGENT" \
            -Dtest=GlfwInputWindowTest -Dlionengine.platform.keyW=Z
        "$OUT/keyboard-layout" com.apple.keylayout.US >> "$OUT/logs/6 keyboard-layout.log" 2>&1
    else
        record "6 keyboard-layout" "FAIL" "logs/6 keyboard-layout.log"
    fi
else
    record "6 simulated display and keyboard" "NOT RUN" "a hosted Mac only: --simulate"
fi

say "Collecting the results"
for module in lionengine-platform-awt lionengine-platform-lwjgl lionengine-input-glfw lionengine-input-sdl \
              lionengine-launcher-lwjgl lionengine-launcher-desktop lionengine-examples lionengine-showcase; do
    for dir in surefire-reports surefire-reports-lwjgl; do
        if [ -d "$module/target/$dir" ]; then
            mkdir -p "$OUT/reports/$module/$dir"
            cp "$module/target/$dir"/TEST-*.xml "$OUT/reports/$module/$dir/" 2>/dev/null
        fi
    done
    # The JVM crashes: what the JVM and macOS wrote of them.
    for crash in "$module"/hs_err_pid*.log "$module"/target/surefire-reports*/*.dumpstream; do
        [ -f "$crash" ] && cp "$crash" "$OUT/crashes/$module-$(basename "$crash")"
    done
done
if [ "$MAC" -eq 1 ]; then
    find "$HOME/Library/Logs/DiagnosticReports" -name 'java*.ips' -newer "$OUT/machine.txt" \
        -exec cp {} "$OUT/crashes/" \; 2>/dev/null
fi
{
    echo "# Mac run of $(date -u +%Y-%m-%d)"
    echo
    echo "Results of \`scripts/mac-run.sh\` (docs/roadmap.md, \"Mac run checklist\"). Machine: \`machine.txt\`."
    echo
    echo "## Steps"
    echo
    cat "$STEPS"
    echo
    echo "## Answers of the person"
    echo
    cat "$ANSWERS"
    echo
    echo "## Probes"
    for file in "$OUT"/probes/*.txt; do
        [ -f "$file" ] || continue
        echo
        echo "### $(basename "$file" .txt)"
        echo
        echo '```text'
        cat "$file"
        echo '```'
    done
} > "$OUT/summary.md"
# What the job log of mac-run.yml prints: the summary, each failed test with its message, the end of the log of each
# failed or stopped step, and the thread dumps of the hangs.
{
    cat "$OUT/summary.md"
    echo
    echo "## Failed tests"
    for report in $(grep -l -r -E '<(failure|error)[ >]' "$OUT/reports" 2>/dev/null); do
        echo
        echo "### ${report#$OUT/reports/}"
        grep -E -A12 '<(failure|error)[ >]' "$report" | cut -c1-300
    done
    for log in "$OUT"/logs/*.log; do
        step="$(basename "$log" .log)"
        if grep -q -E "^\| $step \| (FAIL|TIMEOUT|EXITED)" "$STEPS"; then
            echo
            echo "## End of logs/$step.log"
            echo '```text'
            grep -v -E '^(Picked up|WARNING:)' "$log" | tail -n 60 | cut -c1-300
            echo '```'
        fi
    done
    for crash in "$OUT"/crashes/*; do
        [ -f "$crash" ] || continue
        echo
        echo "## Crash: $(basename "$crash")"
        echo '```text'
        case "$crash" in
            # The report of macOS is JSON: the reason of the abort and the frames of the thread that crashed.
            *.ips) python3 - "$crash" <<'PYTHON'
import json
import sys

report = json.loads(open(sys.argv[1], encoding="utf-8").read().split("\n", 1)[1])
print("exception:", report.get("exception"), "termination:", report.get("termination"))
print("application information:", report.get("asi"))
images = report.get("usedImages", [])
for frame in report.get("lastExceptionBacktrace", []) + report["threads"][report.get("faultingThread", 0)]["frames"]:
    print(" ", images[frame["imageIndex"]].get("name"), frame.get("symbol"), frame.get("symbolLocation"))
PYTHON
                ;;
            *) head -n 120 "$crash" | cut -c1-300 ;;
        esac
        echo '```'
    done
    for dump in "$OUT"/logs/*.threads.txt; do
        [ -f "$dump" ] || continue
        echo
        echo "## Thread dumps: logs/$(basename "$dump")"
        echo '```text'
        head -n 600 "$dump" | cut -c1-300
        echo '```'
    done
} > "$OUT/report.md"
tar -czf "$OUT.tar.gz" -C "$(dirname "$OUT")" "$(basename "$OUT")"
say "Done: $OUT/summary.md and $OUT.tar.gz"
exit "$FAILED"
