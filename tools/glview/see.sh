#!/bin/bash
# Shoots the 3D theatre without a phone: tools/glview/see.sh [take ...] puts pictures in build/glview (takes are in Takes.kt).
# Compiles only package stage; needs FLAPJAW_LIB as build.sh does, one ./build.sh check before, and node with Playwright.
set -euo pipefail
cd "$(dirname "$0")/../.."; L=${FLAPJAW_LIB:?}; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; O=build/glview; mkdir -p $O
S=app/src/main/kotlin/com/flapjaw/game/stage; T=app/src/test/kotlin/com/flapjaw/game/stage; CP=/usr/lib/android-sdk/platforms/android-23/android.jar:$L/kotlin/kotlin-stdlib-2.1.21.jar
if [ ! -d $O/classes ] || [ -n "$(find $S $T -newer $O/classes -name '*.kt')" ]; then
  rm -rf $O/classes; java -Xmx1200m -XX:+UseSerialGC -cp "$L/kotlin/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 1.8 -nowarn -cp "build/main:$CP" -d $O/classes $(ls $S/*.kt | grep -v World.kt) $S/World.kt $T/Recorder.kt $T/Takes.kt
fi
java -cp "$O/classes:build/main:$CP" com.flapjaw.game.stage.Takes $O/calls.txt "$@"
NODE_PATH=${NODE_PATH:-$(npm root -g)} node tools/glview/view.js $O/calls.txt $O
