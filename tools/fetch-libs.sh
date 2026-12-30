#!/bin/bash
# Sets up everything build.sh needs on Ubuntu 24.04. Usage: tools/fetch-libs.sh <folder>
set -euo pipefail
L=$1; mkdir -p "$L/offline" "$L/app"; cd "$(dirname "$0")"
sudo -n true 2>/dev/null && S=sudo || S=
$S apt-get update -qq; $S apt-get install -y -qq aapt apksigner zipalign dalvik-exchange libandroid-23-java android-sdk-platform-23 maven zip unzip
# Maven Central turns build servers away now and then (429), and sometimes just hangs, so ask Google's copy of it first.
# What is here already isn't asked for again
COPY=https://maven-central.storage-download.googleapis.com/maven2
printf '<settings><mirrors><mirror><id>copy</id><mirrorOf>central</mirrorOf><url>%s</url></mirror></mirrors></settings>' $COPY > "$L/copy.xml"
fetch() {
  local i; cmp -s pom-$1.xml "$L/$1.pom" && return
  for i in 1 2 3 4 5; do timeout 240 mvn -q -B $([ $((i % 2)) = 1 ] && echo "-s $L/copy.xml") -f pom-$1.xml dependency:copy-dependencies -DoutputDirectory="$L/$1" && cp pom-$1.xml "$L/$1.pom" && return; sleep $((i * 20)); done; return 1
}
fetch kotlin; fetch robo
get() { [ -s "$2" ] || { { curl -fsSL --retry 2 -o "$2.part" "$COPY/org/robolectric/$1" || curl -fsSL --retry 8 --retry-all-errors --retry-delay 5 -o "$2.part" "https://repo1.maven.org/maven2/org/robolectric/$1"; } && mv "$2.part" "$2"; }; }
get android-all/15-robolectric-13954326/android-all-15-robolectric-13954326.jar "$L/aa35.jar"
V=15-robolectric-14663667-2-i7; get android-all-instrumented/$V/android-all-instrumented-$V.jar "$L/offline/android-all-instrumented-$V.jar"
# What runs the networks: https://onnxruntime.ai, MIT. ort.jar and the libraries in jni/ go into the app, desktop.jar is the same version for the tests.
# Don't go past 1.28.0 without looking: from 1.29.0 on the Android one reports its use to Microsoft
ORT=1.28.0; mkdir -p "$L/ort"
ort() { [ -s "$3" ] || { { curl -fsSL --retry 2 -o "$3.part" "$COPY/com/microsoft/onnxruntime/$1" || curl -fsSL --retry 8 --retry-all-errors --retry-delay 5 -o "$3.part" "https://repo1.maven.org/maven2/com/microsoft/onnxruntime/$1"; } && echo "$2  $3.part" | sha256sum -c --quiet && mv "$3.part" "$3"; }; }
ort onnxruntime-android/$ORT/onnxruntime-android-$ORT.aar f351a0638696f54b35184290dbc001d66daae17281ad0b548d2c70347d53b8a9 "$L/ort/android-$ORT.aar"
ort onnxruntime/$ORT/onnxruntime-$ORT.jar 3a9dc00bed7ee467ded8a257f99fc216570d385f8b06053570d33e9b5d7c7a37 "$L/ort/desktop-$ORT.jar"
unzip -qo "$L/ort/android-$ORT.aar" classes.jar 'jni/*' -d "$L/ort"; mv "$L/ort/classes.jar" "$L/ort/ort.jar"; ln -sf desktop-$ORT.jar "$L/ort/desktop.jar"
