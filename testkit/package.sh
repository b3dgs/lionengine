#!/usr/bin/env bash
# Makes the hardware test kit of one system (testkit/README.txt) from the engine installed in the local Maven repository
# by `mvn -B install -DskipTests` at the root. The Java runtime of the system is downloaded from Adoptium, so any system
# makes the kit of any other.
#
#   testkit/package.sh windows|macos-arm64|macos-x64|linux OUTPUT [APK_FOLDER]
#
# APK_FOLDER, optional: the Android applications, which the kit then installs on a phone by USB.
set -euo pipefail

system="$1"
mkdir -p "$2"
out="$(cd "$2" && pwd)"
apks="${3:-}"
root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root"

case "$system" in
  windows) os=windows; arch=x64; natives=natives-windows ;;
  macos-arm64) os=mac; arch=aarch64; natives=natives-macos-arm64 ;;
  macos-x64) os=mac; arch=x64; natives=natives-macos ;;
  linux) os=linux; arch=x64; natives=natives-linux ;;
  *) echo "Unknown system $system" >&2; exit 2 ;;
esac

kit="$out/LionEngine-test-$system"
rm -rf "$kit"
mkdir -p "$kit/lib" "$kit/tests" "$kit/junit" "$kit/runtime"

# The libraries: what the tests of these modules run with, the natives of this system only.
modules="platform-lwjgl launcher-lwjgl examples input-glfw input-sdl audio-javasound showcase"
list="$(for module in $modules; do printf 'lionengine-%s,' "$module"; done)"
repository="$(mvn -q help:evaluate -Dexpression=settings.localRepository -DforceStdout 2>/dev/null | tail -1)"
mvn -B -q -pl "${list%,}" dependency:build-classpath -Dmdep.outputFile=target/testkit-classpath.txt -Dmdep.pathSeparator=';'
for module in $modules; do
  tr ';' '\n' < "lionengine-$module/target/testkit-classpath.txt"
  echo
done | sed '/^$/d' | sort -u | while read -r jar; do
  case "$jar" in
    *-natives-*) case "$jar" in *-"$natives".jar) cp "$jar" "$kit/lib/" ;; esac ;;
    *) cp "$jar" "$kit/lib/" ;;
  esac
done
version="$(sed -n 's:.*<version>\(.*SNAPSHOT\)</version>.*:\1:p' lionengine-examples/pom.xml | head -1)"
for module in $modules; do
  cp "$repository/com/b3dgs/lionengine/lionengine-$module/$version/lionengine-$module-$version.jar" "$kit/lib/"
done
for module in platform-lwjgl examples launcher-lwjgl input-glfw audio-javasound; do
  jar --create --file "$kit/tests/$module-tests.jar" -C "lionengine-$module/target/test-classes" .
done
junit="$(sed -n 's:.*<junit.version>\(.*\)</junit.version>.*:\1:p' pom.xml)"
for artifact in console launcher reporting; do
  mvn -B -q dependency:copy -Dartifact="org.junit.platform:junit-platform-$artifact:$junit" -DoutputDirectory="$kit/junit"
done

# The programs.
classes="$out/classes-$system"
rm -rf "$classes"
mkdir -p "$classes/kit" "$classes/runner"
javac --release 21 -d "$classes/kit" -cp "$kit/lib/*" testkit/src/com/b3dgs/lionengine/testkit/*.java \
  testkit/desktop/com/b3dgs/lionengine/testkit/*.java
jar --create --file "$kit/testkit.jar" -C "$classes/kit" .
javac --release 21 -d "$classes/runner" testkit/runner/Runner.java
jar --create --file "$kit/runner.jar" -C "$classes/runner" .

# The runtime.
archive="$out/runtime-$system"
[ -s "$archive" ] || curl -fsSL -o "$archive" \
  "https://api.adoptium.net/v3/binary/latest/25/ga/$os/$arch/jre/hotspot/normal/eclipse"
unpacked="$out/unpacked-$system"
rm -rf "$unpacked"
mkdir -p "$unpacked"
case "$system" in
  windows) python3 -I -m zipfile -e "$archive" "$unpacked" ;;
  *) tar -xzf "$archive" -C "$unpacked" ;;
esac
case "$system" in
  macos-*) mv "$unpacked"/*/Contents/Home/* "$kit/runtime/" ;;
  *) mv "$unpacked"/*/* "$kit/runtime/" ;;
esac
rm -rf "$unpacked" "$classes"

if [ -n "$apks" ]; then
  mkdir -p "$kit/phone"
  cp "$apks"/*.apk "$kit/phone/"
fi

# What the person starts.
if [ "$system" = windows ]; then
  for file in testkit/windows/*.bat; do
    sed 's/$/\r/' "$file" > "$kit/$(basename "$file")"
  done
else
  cp testkit/unix/*.command "$kit/"
  chmod +x "$kit"/*.command
fi
[ -n "$apks" ] || rm -f "$kit"/2-*
sed 's/\r*$/\r/' testkit/README.txt > "$kit/README.txt"

archive="$out/LionEngine-test-$system.zip"
rm -f "$archive"
(cd "$out" && zip -q -r -y "$archive" "$(basename "$kit")")
ls -l "$archive"
