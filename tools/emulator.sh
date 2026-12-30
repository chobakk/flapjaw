#!/bin/bash
# For .github/workflows/device-test.yml: starts an Android emulator and waits until it can be used. tools/emulator.sh api phone heap-in-MB [gpu]
set -e
API=$1; HEAP=$3; S=$ANDROID_HOME/cmdline-tools/latest/bin; I="system-images;android-$API;google_apis;x86_64"
export ANDROID_AVD_HOME=$HOME/.android/avd PATH=$ANDROID_HOME/platform-tools:$PATH
pkill -9 -f qemu-system || true; adb kill-server || true
if [ ! -d "$ANDROID_AVD_HOME" ]; then
  echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules
  sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm
  (yes || true) | "$S/sdkmanager" --install platform-tools emulator "$I" > /dev/null
  mkdir -p "$ANDROID_AVD_HOME" # avdmanager and the emulator look in different places by themselves
fi
echo no | "$S/avdmanager" create avd --force -n t -k "$I" -d "$2"
# shortcut: no sound card, so the microphone hears silence; the emulator wouldn't take a pretend one from pulseaudio. Use a real phone for that
ulimit -c unlimited
nohup "$ANDROID_HOME/emulator/emulator" -avd t -no-window -gpu "${4:-swiftshader_indirect}" -no-snapshot -no-boot-anim -wipe-data -memory 3072 -cores 3 >> emulator.log 2>&1 &
sleep 10; pgrep -f qemu-system > /dev/null || { cat emulator.log; exit 1; }
up() { timeout 300 adb wait-for-device && timeout 300 bash -c 'until [ "$(adb shell getprop sys.boot_completed | tr -d "\r")" = 1 ]; do sleep 2; done' || { tail -50 emulator.log; exit 1; }; }
up
# The emulator picks this by itself; Android has to start over to take another
for i in 1 2 3 4 5 6; do adb root && break; sleep 10; adb wait-for-device; done; sleep 3; adb wait-for-device; adb shell setprop dalvik.vm.heapsize "${HEAP}m"; adb shell setprop sys.boot_completed 0; adb shell stop; sleep 3; adb shell start; up
adb unroot || true; sleep 3; adb wait-for-device
adb shell settings put global hide_error_dialogs 1; adb shell settings put system screen_off_timeout 1800000; adb shell settings put secure immersive_mode_confirmations confirmed
adb shell getprop | grep -E 'dalvik.vm.heap|ro.build.fingerprint'; adb shell dumpsys SurfaceFlinger | grep GLES || true
# A phone just started is busy with Google's own apps for minutes. With every picture drawn on the same three cores, ours then gets no turn for seconds and counts as hanging
for a in com.google.android.googlequicksearchbox com.google.android.apps.messaging com.google.android.youtube com.android.vending; do adb shell pm disable-user --user 0 $a > /dev/null 2>&1 || true; done
for i in $(seq 1 30); do sleep 10; l=$(adb shell cat /proc/loadavg | cut -d' ' -f1); [ "$i" -gt 1 ] && [ "${l%.*}" -lt 2 ] && break; done; echo "load $l after $((i * 10)) s"
