#!/bin/sh
cd "$(dirname "$0")" || exit 1
runtime/bin/java -cp runner.jar Runner confirm . "$@"
