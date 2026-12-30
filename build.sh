#!/bin/bash
# Builds without the Android SDK: ./build.sh check | test [Filter] | apk | devicetest
# EDITION=bazaar builds the one for the Cafe Bazaar store: no updater, no games with chips, its own package name
# LIB holds the downloaded jars; every checkout builds into its own ./build
set -euo pipefail
cd "$(dirname "$0")"; LIB=${FLAPJAW_LIB:?set FLAPJAW_LIB to the folder with kotlin/ robo/ app/ and the android-all jars}
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
IFS=. read -r a b c < VERSION; VER="--version-name $a.$b.$c --version-code $((a*10000+b*100+c))"
SRC=app/src/main; ED=${EDITION:-own}; B=build; [ $ED = own ] || B=build/$ED; mkdir -p $B; MANIFEST=$SRC/AndroidManifest.xml; PKG=com.flapjaw.game
if [ $ED = bazaar ]; then PKG=com.chobakk.ververoo; MANIFEST=$B/AndroidManifest.xml; grep -v 'REQUEST_INSTALL_PACKAGES\|UPDATE_PACKAGES\|BOOT_COMPLETED\|"\.update\.' $SRC/AndroidManifest.xml | sed "s/com\.flapjaw\.game\.flap/$PKG.flap/; s#^    <application#    <uses-permission android:name=\"com.farsitel.bazaar.permission.PAY_THROUGH_BAZAAR\" />\n    <queries><package android:name=\"com.farsitel.bazaar\" /></queries>\n&#" > $MANIFEST; fi
SDK=/usr/lib/android-sdk/platforms/android-23/android.jar
APPJARS=$(ls "$LIB"/app/*.jar 2>/dev/null | tr '\n' ':' || true)$LIB/ort/ort.jar
# At most three heavy steps at once on this machine
slot() { local i; while :; do for i in 1 2 3; do exec 9>"/tmp/flapjaw-slot-$i"; if flock -n 9; then "$@"; local r=$?; exec 9>&-; return $r; fi; done; sleep 1; done; }
kc() { slot java -Xmx1400m -XX:+UseSerialGC -cp "$LIB/kotlin/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 1.8 -Xlambdas=class -Xsam-conversions=class -Xstring-concat=inline -Xsuppress-deprecated-jvm-target-warning -nowarn "$@"; }
# Notification channels came after android-23
compile() { rm -rf $B/main; unzip -qo "$LIB/aa35.jar" 'android/app/Notification*' -d $B/newer; kc -cp "$B/newer:$SDK:$LIB/kotlin/kotlin-stdlib-2.1.21.jar:$APPJARS" -d $B/main $SRC/kotlin app/src/$ED/kotlin; }
addDex() { rm -rf $B/dex; mkdir $B/dex; unzip -qo $B/dex.zip 'classes*.dex' -d $B/dex; (cd $B/dex && zip -q ../raw.apk classes*.dex); }
finish() {
  zipalign -f 4 $B/raw.apk $B/aligned.apk
  apksigner sign --v1-signing-enabled true --ks "${FLAPJAW_KEYSTORE:?}" --ks-pass pass:"${FLAPJAW_KEYPASS:?}" --out $B/$1.apk $B/aligned.apk
  apksigner verify $B/$1.apk && ls -la $B/$1.apk
}
case "${1:-check}" in
check) compile; echo compiled ;;
test) compile
  CP="$B/main:$LIB/kotlin/kotlin-stdlib-2.1.21.jar:$APPJARS"
  aapt package -f $VER -0 onnx -0 bin -M $SRC/AndroidManifest.xml -S $SRC/res -A $SRC/assets -I $SDK -F $B/res.apk
  if [ ! -d "$LIB/stubs" ]; then mkdir -p "$LIB/stubs"; javac -nowarn -cp "$LIB/aa35.jar" -d "$LIB/stubs" $(find tools/stubs -name '*.java'); fi
  rm -rf $B/test $B/test-?.log; kc -Xfriend-paths="$PWD/$B/main" -cp "$B/main:$LIB/aa35.jar:$(ls "$LIB"/robo/*.jar | tr '\n' ':')$LIB/stubs:$LIB/kotlin/kotlin-stdlib-2.1.21.jar:$APPJARS" -d $B/test $([ $ED = own ] && echo app/src/test/kotlin app/src/device/kotlin/com/flapjaw/game/device/NetNumbers.kt || echo app/src/test-$ED/kotlin app/src/test/kotlin/com/flapjaw/game/Shot.kt)
  mkdir -p $B/test/com/android/tools
  printf 'android_merged_manifest=%s\nandroid_resource_apk=%s\nandroid_merged_assets=%s\n' "$PWD/$SRC/AndroidManifest.xml" "$PWD/$B/res.apk" "$PWD/$SRC/assets" > $B/test/com/android/tools/test_config.properties
  printf 'sdk=35\ngraphicsMode=NATIVE\n' > $B/test/robolectric.properties
  T=$(cd $B/test && find . -name '*Test.class' | sed 's#^\./##;s#\.class##;s#/#.#g' | grep "${2:-.}")
  export CP LIB B; unset CLASSPATH
  # Three groups side by side; the test classes don't share anything on disk but build/shots
  run() { java -Xmx1800m -XX:+UseSerialGC -Drobolectric.offline=true -Drobolectric.dependency.dir="$LIB/offline" --add-opens=java.base/java.lang=ALL-UNNAMED --add-opens=java.base/java.util=ALL-UNNAMED --add-opens=java.base/java.io=ALL-UNNAMED -cp "$B/test:$LIB/ort/desktop.jar:$CP:$LIB/stubs:$(ls "$LIB"/robo/*.jar | tr '\n' ':')$LIB/aa35.jar" org.junit.runner.JUnitCore "$@"; }
  pids=(); for g in 0 1 2; do set -- $(echo "$T" | awk "NR%3==$g"); [ $# = 0 ] && continue; run "$@" > $B/test-$g.log 2>&1 & pids+=($!); done
  bad=0; for p in "${pids[@]}"; do wait $p || bad=1; done
  grep -hE '^OK|^Tests run|^[0-9]+\) |^(java|kotlin|org\.junit).*(Error|Exception)|com\.flapjaw.*\.kt:' $B/test-?.log | awk 'NR <= 60 || /^OK|^Tests run|^[0-9]+\) /'; exit $bad ;;
apk) compile
  rm -rf $B/deps; mkdir $B/deps; for j in "$LIB/kotlin/kotlin-stdlib-2.1.21.jar" "$LIB/ort/ort.jar" $(ls "$LIB"/app/*.jar 2>/dev/null || true); do unzip -qo "$j" '*.class' -x 'META-INF/*' -d $B/deps; done
  java -cp "$(ls "$LIB"/robo/asm-*.jar | tr '\n' ':')" tools/Unlambda.java $B/main $B/deps
  dalvik-exchange --dex --min-sdk-version=26 --multi-dex --output=$B/dex.zip $B/main $B/deps
  # The networks are read straight from the APK, so they are not squeezed
  aapt package -f $VER --rename-manifest-package $PKG -0 onnx -0 bin -M $MANIFEST -S $SRC/res -A $SRC/assets -I $SDK -F $B/raw.apk
  # android:foregroundServiceType is attribute 0x01010599, initOrder in its place 0x0101001a
  (cd $B && unzip -qo raw.apk AndroidManifest.xml -d patch && perl -0777 -pi -e 's/\x1a\x00\x01\x01/\x99\x05\x01\x01/ == 1 or die "no foregroundServiceType"' patch/AndroidManifest.xml && cd patch && zip -q ../raw.apk AndroidManifest.xml && rm AndroidManifest.xml)
  addDex
  # What runs them, for every phone and the emulator. Squeezed and unpacked when installed, so that pages of 16 KB don't matter here
  rm -rf $B/native; mkdir -p $B/native/lib; for a in arm64-v8a armeabi-v7a x86_64; do cp -r "$LIB/ort/jni/$a" $B/native/lib/; done; (cd $B/native && zip -qr ../raw.apk lib)
  if [ $ED = bazaar ]; then ! aapt dump permissions $B/raw.apk | grep 'INSTALL\|UPDATE\|BOOT' && ! grep -rlq 'PackageInstaller\|JobService\|releases/' $B/main || { echo "the store's APK can install or fetch updates"; exit 1; }; fi
  if [ $ED = bazaar ] && grep -q 'const val KEY = ""' app/src/bazaar/kotlin/Shop.kt; then echo "FOR TRYING OUT ONLY: Shop.KEY is empty, so this APK can't sell the subscription"; fi
  finish flapjaw ;;
devicetest) # The checks in app/src/device, which run inside the installed app; needs ./build.sh apk first
  [ -d $B/videos ] || tools/test-videos.sh $B/videos
  rm -rf $B/device; kc -cp "$B/main:$LIB/aa35.jar:$LIB/kotlin/kotlin-stdlib-2.1.21.jar:$APPJARS" -d $B/device app/src/device/kotlin
  dalvik-exchange --dex --min-sdk-version=26 --output=$B/dex.zip $B/device
  aapt package -f -M app/src/device/AndroidManifest.xml -A $B/videos -I $SDK -F $B/raw.apk
  addDex; finish devicetest ;;
esac
