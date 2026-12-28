#!/usr/bin/env bash
# Runs the iOS applications of ios/ in a simulator, on macOS with Xcode (ADR-0543, docs/features/ios-frontend.md): the
# verification application, whose status is the one of this script, then each example, whose screen is saved.
# They are built first by `./gradlew :verification:iosSimulatorApp :examples:iosSimulatorApp` in ios/.
#
# Usage: scripts/run-ios-simulator.sh [output folder, default ios/build/simulator]
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
output="${1:-$root/ios/build/simulator}"
mkdir -p "$output"
limit=300
bundle=com.b3dgs.lionengine

# The first iPhone of the newest runtime installed.
device="$(xcrun simctl list devices available --json | python3 -I -c '
import json, re, sys
devices = json.load(sys.stdin)["devices"]
runtimes = [name for name in devices if ".iOS-" in name and any("iPhone" in one["name"] for one in devices[name])]
newest = max(runtimes, key=lambda name: [int(part) for part in re.findall(r"\d+", name)])
print(next(one["udid"] for one in devices[newest] if "iPhone" in one["name"]))')"
xcrun simctl list devices | grep "$device"
xcrun simctl boot "$device" 2>/dev/null || true
xcrun simctl bootstatus "$device" -b > "$output/boot.log"

# The application built for the simulator, which must exist: simctl crashes without a path.
app() {
  local found
  found="$(ls -d "$root/ios/$1/build/ios/"*-simulator/*.app | head -1)"
  [ -f "$found/Info.plist" ] || { echo "No application in ios/$1/build/ios: build it first" >&2; return 1; }
  echo "$found"
}
verification="$(app verification)"
examples="$(app examples)"

xcrun simctl install "$device" "$verification"
echo "Booted after $SECONDS s"
xcrun simctl launch --console --terminate-running-process "$device" "$bundle.verification" \
  > "$output/verification.log" 2>&1 &
launch=$!
waited=0
while [ "$waited" -lt "$limit" ] && kill -0 "$launch" 2>/dev/null && ! grep -q 'VERIFICATION [A-Z]*$' "$output/verification.log"
do
  sleep 2
  waited=$((waited + 2))
done
xcrun simctl io "$device" screenshot "$output/verification.png" > /dev/null 2>&1 || true
echo "Verification seen for $waited s"
if ! grep -q 'VERIFICATION [A-Z]*$' "$output/verification.log"; then
  # A process of the simulator is one of the Mac: what its threads are doing.
  sample LionVerification 5 -file "$output/verification-sample.txt" > /dev/null 2>&1 || true
  head -150 "$output/verification-sample.txt" || true
fi
xcrun simctl terminate "$device" "$bundle.verification" > /dev/null 2>&1 || true
kill "$launch" 2>/dev/null || true
cat "$output/verification.log"

xcrun simctl install "$device" "$examples"
for example in rectangle targets desert sound
do
  xcrun simctl launch --terminate-running-process "$device" "$bundle.examples" "$example"
  sleep 20
  xcrun simctl io "$device" screenshot "$output/$example.png"
done

xcrun simctl spawn "$device" log show --last 10m --style compact \
  --predicate 'process BEGINSWITH "Lion"' > "$output/system.log" 2>&1 || true
cp ~/Library/Logs/DiagnosticReports/Lion* "$output/" 2>/dev/null || true
if ! grep -q 'VERIFICATION PASSED$' "$output/verification.log"; then
  grep -E 'lionengine|TRACE|xception|rror' "$output/system.log" | grep Verification | cut -c1-300 | head -60 || true
fi
xcrun simctl shutdown "$device" || true

grep -q 'VERIFICATION PASSED$' "$output/verification.log"
