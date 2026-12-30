#!/bin/bash
# What the emulator's own program was doing when it crashed
sudo coredumpctl --no-pager info 2>&1 | grep -v '^ *Module' | head -25
sudo coredumpctl dump -o core > /dev/null 2>&1 || exit 0
sudo gdb -batch -ex 'bt 30' -ex 'info registers rip' -ex 'x/6i $rip' "$ANDROID_HOME/emulator/qemu/linux-x86_64/qemu-system-x86_64-headless" core 2>&1 | grep -v '^warning\|^\[New' | tr '\r' '\n' | grep '[a-z0-9]' | cut -c1-200 | tail -45; sudo rm -f core; tail -5 emulator.log | cut -c1-300
