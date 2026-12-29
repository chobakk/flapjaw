#!/bin/bash
# The app's real pages with the 3D theatre behind them, as on a phone: tools/glview/pages.sh [regex on names like fa-tall-home] puts pictures in build/pages.
# PagesTest.kt walks through the pages in Persian and English on a tall and a small phone; the rest is view.js.
set -euo pipefail
cd "$(dirname "$0")/../.."; rm -rf build/pages; mkdir -p build/pages
PAGES=${1:-.} ./build.sh test ui.PagesTest
export NODE_PATH=${NODE_PATH:-$(npm root -g)}; for f in build/pages/flat/*.txt; do node tools/glview/view.js "$f" build/pages build/pages/flat; rm "$f"; done
