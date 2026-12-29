#!/bin/bash
# Videos for the device test, needs ffmpeg 6. Usage: tools/test-videos.sh <folder>
# Held upright they are red above and blue below. In between, 8 squares count tenths of a second in binary (white is 1,
# lowest bit left), and a 1 kHz beep of 0.1 s starts every full second, so a test can read time off picture and sound.
set -euo pipefail
O=$1; mkdir -p "$O"
bits() { # width of the frame; squares are an eighth of it
  local s=$(($1 / 8)) i f; f="drawbox=y=ih/2-$s/2:h=$s:w=iw:color=black:t=fill"
  for i in 0 1 2 3 4 5 6 7; do f+=",drawbox=x=$((i * s)):y=ih/2-$s/2:w=$s:h=$s:color=white:t=fill:enable='mod(floor((n/30*10+0.01)/$((1 << i))),2)'"; done; echo "$f"
}
make() { # name width height seconds; then encoder options
  local n=$1 w=$2 h=$3 t=$4; shift 4
  ffmpeg -y -loglevel error -f lavfi -i "color=red:s=${w}x$h:r=30:d=$t" -f lavfi -i "aevalsrc='0.4*sin(2*PI*1000*t)*lt(mod(t,1),0.1)+0.02*sin(2*PI*200*t)':s=44100:d=$t" \
    -vf "drawbox=y=ih/2:h=ih/2:color=blue:t=fill,$(bits "$w"),noise=alls=12:allf=t${ROTATE:+,transpose=cclock}" -pix_fmt yuv420p "$@" -c:a aac -b:a 128k -ac 2 "$O/$n.mp4"
}
# As a phone films: stored lying down, with a note to turn it a quarter
ROTATE=1 make turned 1080 1920 12 -c:v libx264 -preset veryfast -b:v 12M -g 60 -bf 2
ffmpeg -y -loglevel error -display_rotation -90 -i "$O/turned.mp4" -c copy "$O/t.mp4"; mv "$O/t.mp4" "$O/turned.mp4"
make hevc 1080 1920 8 -c:v libx265 -preset ultrafast -b:v 6M -tag:v hvc1 -x265-params log-level=error
make small 360 640 8 -c:v libx264 -preset veryfast -b:v 1M -g 60
# The longest clip there is, for memory
make long 320 240 211 -c:v libx264 -preset ultrafast -crf 32 -g 60
# Four pictures with cuts at 3, 5 and 9 seconds, a whole frame only every 4 seconds
ffmpeg -y -loglevel error -f lavfi -i testsrc2=s=1280x720:r=30:d=3 -f lavfi -i smptebars=s=1280x720:r=30:d=2 -f lavfi -i mandelbrot=s=1280x720:r=30 -f lavfi -i testsrc=s=1280x720:r=30:d=5 -f lavfi -i "sine=f=300:r=44100:d=14" \
  -filter_complex "[2:v]trim=duration=4,setpts=PTS-STARTPTS,format=yuv420p[m];[0:v]format=yuv420p[a];[1:v]format=yuv420p[b];[3:v]format=yuv420p[c];[a][b][m][c]concat=n=4:v=1:a=0[v]" -map "[v]" -map 4:a -c:v libx264 -preset veryfast -b:v 3M -g 120 -sc_threshold 0 -bf 2 -c:a aac "$O/cuts.mp4"
# Two made-up people, one low and one high, taking turns from 10.3 to 29.6 s of 40; a cut every 10 seconds
python3 - "$O/talk.wav" <<'E'
import math, struct, sys, wave
R = 16000; x = [0.0] * (R * 40)
for k in range(7):
    f0, fm = ((115, (600, 1100, 2500)), (210, (450, 2100, 2900)))[k % 2]
    for i in range(R * 5 // 2):
        t = i / R; ph = 2 * math.pi * (f0 * t - 0.12 * f0 * math.cos(2 * math.pi * 0.9 * t) / (2 * math.pi * 0.9)); mv = 1 + 0.25 * math.sin(2 * math.pi * 1.3 * t)
        s = sum(math.sin(h * ph) * sum(math.exp(-((h * f0 - f * mv) / (90 + 40 * n)) ** 2) / (n + 1) for n, f in enumerate(fm)) for h in range(1, 26))
        x[int(R * (10.3 + k * 2.8)) + i] = s * math.sqrt(max(0, math.sin(2 * math.pi * 2.1 * t))) * 6000
with wave.open(sys.argv[1], "wb") as w: w.setparams((1, 2, R, 0, "NONE", "")); w.writeframes(b"".join(struct.pack("<h", int(max(-32000, min(32000, v)))) for v in x))
E
ffmpeg -y -loglevel error -f lavfi -i testsrc2=s=640x360:r=30:d=10 -f lavfi -i smptebars=s=640x360:r=30:d=10 -f lavfi -i testsrc=s=640x360:r=30:d=10 -f lavfi -i smptehdbars=s=640x360:r=30:d=10 -i "$O/talk.wav" \
  -filter_complex "[0:v]format=yuv420p,setsar=1[a];[1:v]format=yuv420p,setsar=1[b];[2:v]format=yuv420p,setsar=1[c];[3:v]format=yuv420p,setsar=1[d];[a][b][c][d]concat=n=4:v=1:a=0[v]" -map "[v]" -map 4:a -c:v libx264 -preset veryfast -g 90 -c:a aac "$O/talk.mp4"
rm "$O/talk.wav"
ls -la "$O"
