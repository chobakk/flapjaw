#!/bin/bash
# After ./build.sh apk: build/release/ with the APK and the latest.json the app reads. Usage: tools/release-file.sh "What's new"
set -euo pipefail
cd "$(dirname "$0")/.."; export V=$(cat VERSION) NOTES=${1:?say what is new}
rm -rf build/release; mkdir -p build/release; cp build/flapjaw.apk "build/release/ververoo-$V.apk"
python3 - <<'P'
import json, os, hashlib
v = os.environ['V']; a, b, c = map(int, v.split('.')); f = f'build/release/ververoo-{v}.apk'; d = open(f, 'rb').read()
json.dump({'versionCode': a*10000+b*100+c, 'version': v, 'notes': os.environ['NOTES'], 'apk': os.path.basename(f), 'size': len(d), 'sha256': hashlib.sha256(d).hexdigest()}, open('build/release/latest.json', 'w'), ensure_ascii=False, indent=2)
P
cat build/release/latest.json
