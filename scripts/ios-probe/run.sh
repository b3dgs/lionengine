#!/bin/bash
# Temporary: runs the probe in one iPhone of each runtime.
cd "$(dirname "$0")"; A=Probe.app; mkdir -p $A
system_profiler SPDisplaysDataType | head -20
xcrun -sdk iphonesimulator clang -arch "$(uname -m)" -mios-simulator-version-min=13.0 -fobjc-arc -framework UIKit -framework Foundation -framework QuartzCore -framework OpenGLES -framework Metal probe.m -o $A/Probe
plutil -create xml1 $A/Info.plist
for k in "CFBundleIdentifier com.b3dgs.probe" "CFBundleExecutable Probe" "CFBundleName Probe" "CFBundlePackageType APPL" "CFBundleVersion 1" "CFBundleShortVersionString 1" "MinimumOSVersion 13.0"; do plutil -insert ${k% *} -string "${k#* }" $A/Info.plist; done
plutil -insert LSRequiresIPhoneOS -bool YES $A/Info.plist
plutil -insert UIApplicationSceneManifest -json '{"UIApplicationSupportsMultipleScenes":false}' $A/Info.plist
plutil -insert UILaunchScreen -json '{}' $A/Info.plist
xcrun simctl list runtimes
for r in $(xcrun simctl list runtimes | grep -o 'com.apple.CoreSimulator.SimRuntime.iOS[^ ]*'); do
  echo "RUNTIME $r"; SECONDS=0
  t=$(xcrun simctl list devicetypes | grep -o 'com.apple.*iPhone-1[1-6][^-A-Za-z)]*' | head -1)
  d=$(xcrun simctl create probe "$t" "$r") || continue
  xcrun simctl bootstatus "$d" -b > /dev/null; echo "booted $SECONDS"
  xcrun simctl install "$d" $A
  xcrun simctl launch --console "$d" com.b3dgs.probe > out.txt 2>&1 &
  sleep 75; xcrun simctl io "$d" screenshot s.png; cat out.txt
  sips -s format bmp -Z 32 s.png --out s.bmp > /dev/null; xxd -s 600 -l 64 s.bmp
  xcrun simctl shutdown "$d"; xcrun simctl delete "$d"
done
