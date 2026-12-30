#!/bin/sh
cd "$(dirname "$0")" || exit 1
first=""
[ "$(uname)" = Darwin ] && first="-XstartOnFirstThread"
# shellcheck disable=SC2086
runtime/bin/java $first -Djdk.util.jar.version=21 --enable-native-access=ALL-UNNAMED \
  --sun-misc-unsafe-memory-access=allow -cp "lib/*" com.b3dgs.lionengine.showcase.ridge.app.WindfallRidge
