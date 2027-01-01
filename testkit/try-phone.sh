#!/usr/bin/env bash
# Runs the phone half of the kit on an emulator (.github/workflows/testkit.yml) and answers its pages. The screens go to
# the log as text, since a session of an agent reads the logs only.
set -u
cd "$1"
# The change of language restarts Android a while after its first boot.
sleep 90
until [ "$(adb shell getprop sys.boot_completed)" = 1 ] && adb shell pm path android > /dev/null 2>&1; do sleep 5; done
sleep 20
adb shell getprop persist.sys.locale
adb shell cmd overlay enable com.android.internal.display.cutout.emulation.tall
adb shell settings put secure immersive_mode_confirmations confirmed
export ADB="$(command -v adb)"
export LC_ALL=C
adb logcat -G 16M
./5-confirm-sound-and-game.command < /dev/null 2>&1 | tail -40
./2-test-android-phone.command < /dev/null > run.txt 2>&1 &
run=$!
(adb logcat -v time "*:W" > system.txt 2>&1 &)
until grep -q "STEP 2" run.txt || ! kill -0 "$run" 2> /dev/null; do sleep 2; done

shot() {
  adb exec-out screencap -p > screen.png
  python3 -c "import PIL" 2> /dev/null || pip install -q pillow
  python3 - "$1" <<'END'
import base64, io, sys
from PIL import Image
image = Image.open("screen.png").convert("RGB")
image.thumbnail((900, 900))
out = io.BytesIO()
image.save(out, "JPEG", quality=55)
print("SCREENSHOT", sys.argv[1], base64.b64encode(out.getvalue()).decode())
END
}
waitline() {
  for _ in $(seq 90); do
    adb logcat -d -v raw -s testkit:I | grep -q "$1" && return
    sleep 2
  done
}
# The frame of 400 x 225 is centered on a screen of 2400 x 1080, at 4.8 pixels each.
tap() { adb shell input tap $((240 + $1 * 48 / 10)) $(($2 * 48 / 10)); sleep 2; }
waitline "^Both"
sleep 3; shot picture; tap 200 210
sleep 1; shot sound; tap 200 210
tap 100 50; shot keyboard; adb shell input text hello; adb shell input keyevent KEYCODE_ENTER; sleep 2; shot typed; tap 200 210
sleep 1; shot touch; tap 200 210
sleep 1; shot results
wait "$run"
cat run.txt
cat results-phone/summary.txt
grep -hE "^INSTRUMENTATION_STATUS: (test|stack)=|STATUS_CODE: -[12]" results-phone/tests-*.txt | grep -B2 "CODE: -[12]" | cut -c1-300 | head -60
head -c 300 results-phone/display.txt

echo "THE LOG OF THE SYSTEM"
grep -hE "Watchdog|FATAL|Fatal|ANR in|died|DEBUG +:|SurfaceFlinger.*(E|F)/" system.txt | cut -c1-220 | head -80
echo "THE END OF THE TESTS"
grep -hE "^INSTRUMENTATION_STATUS: (class|test)=" results-phone/tests-engine.txt | tail -8
