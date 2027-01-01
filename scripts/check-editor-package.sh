#!/usr/bin/env bash
# Runs the image of the editor made by scripts/package-editor.sh on the system it is for (ADR-0630), without an
# installed Java: a file that is in the image proves nothing about its launchers.
#
#     scripts/check-editor-package.sh [DIR]
#
# DIR is the output folder of scripts/package-editor.sh, target/editor-package by default. It must hold image/.
#   1. The command line launcher checks the data files of an example, then draws a sprite sheet into DIR/sheet.png.
#   2. The window launcher opens the same folder: 30 seconds later it must still run with a window on the screen, saved
#      into DIR/window.png.
# On Linux, run it under xvfb-run where there is no display; it needs xwininfo and the command import (ImageMagick).
# Exit code 0 when both launchers work, 1 otherwise.
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="${1:-$ROOT/target/editor-package}"
OUT="$(cd "$OUT" && pwd)" || exit 1
DATA="$ROOT/lionengine-examples/src/main/resources/com/b3dgs/lionengine/examples/editor"
SECONDS_SHOWN=30
FAILED=0

fail() {
    echo "::error title=Editor package::$1"
    FAILED=1
}

# The launchers of the image: the command line one ends with -cli.
CLI="$(find "$OUT/image" -type f \( -path '*/MacOS/*-cli' -o -path '*/bin/*-cli' -o -name '*-cli.exe' \) | head -1)"
[ -n "$CLI" ] || { fail "no command line launcher in $OUT/image"; exit 1; }
case "$CLI" in
    *.exe) WINDOW="${CLI%-cli.exe}.exe"; DATA="$(cygpath -m "$DATA")"; PICTURES="$(cygpath -m "$OUT")" ;;
    *) WINDOW="${CLI%-cli}"; PICTURES="$OUT" ;;
esac

# windows PID: the number of windows of the editor on the screen.
windows() {
    case "$(uname -s)" in
        Darwin*) osascript -l JavaScript "$ROOT/scripts/mac-windows.js" "$1" ;;
        Linux*) xwininfo -root -tree | grep -c 'LionEngine Editor' ;;
        *) powershell -NoProfile -Command \
            "@(Get-Process | Where-Object { \$_.MainWindowTitle -like '*LionEngine Editor*' }).Count" | tr -d '\r' ;;
    esac
}

# screenshot FILE: the whole screen.
screenshot() {
    case "$(uname -s)" in
        Darwin*) screencapture -x "$1" ;;
        Linux*) import -window root "$1" ;;
        *) powershell -NoProfile -Command "Add-Type -AssemblyName System.Windows.Forms, System.Drawing;
            \$area = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds;
            \$image = New-Object System.Drawing.Bitmap \$area.Width, \$area.Height;
            [System.Drawing.Graphics]::FromImage(\$image).CopyFromScreen(0, 0, 0, 0, \$image.Size);
            \$image.Save('$1')" ;;
    esac
}

"$CLI" validate "$DATA" || fail "the command validate failed"
"$CLI" render "$DATA/hero.json" "$PICTURES/sheet.png" "$DATA" || fail "the command render failed"
[ -s "$OUT/sheet.png" ] || fail "the command render wrote no picture"

"$WINDOW" "$DATA" &
EDITOR=$!
sleep "$SECONDS_SHOWN"
screenshot "$PICTURES/window.png" || fail "no screenshot"
SHOWN="$(windows "$EDITOR")"
if kill "$EDITOR" 2>/dev/null; then
    echo "The editor runs after $SECONDS_SHOWN seconds with $SHOWN window(s)"
    [ "${SHOWN:-0}" -ge 1 ] || fail "the editor opened no window"
else
    fail "the editor ended by itself"
fi
wait "$EDITOR" 2>/dev/null
exit "$FAILED"
