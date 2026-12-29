#!/bin/bash
# Sets up everything build.sh needs on Ubuntu 24.04. Usage: tools/fetch-libs.sh <folder>
set -euo pipefail
L=$1; mkdir -p "$L/offline" "$L/app"; cd "$(dirname "$0")"
sudo -n true 2>/dev/null && S=sudo || S=
$S apt-get update -qq; $S apt-get install -y -qq aapt apksigner zipalign dalvik-exchange libandroid-23-java android-sdk-platform-23 maven zip unzip
for p in kotlin robo; do mvn -q -B -f pom-$p.xml dependency:copy-dependencies -DoutputDirectory="$L/$p"; done
get() { [ -s "$2" ] || { curl -fsSL --retry 8 --retry-all-errors --retry-delay 5 -o "$2.part" "https://repo1.maven.org/maven2/org/robolectric/$1" && mv "$2.part" "$2"; }; }
get android-all/15-robolectric-13954326/android-all-15-robolectric-13954326.jar "$L/aa35.jar"
V=15-robolectric-14663667-2-i7; get android-all-instrumented/$V/android-all-instrumented-$V.jar "$L/offline/android-all-instrumented-$V.jar"
