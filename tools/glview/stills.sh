#!/bin/bash
# Makes the photos of a film acted in 3D that ship with the game: tools/glview/stills.sh nobody. Do it again whenever the film changes. Needs what see.sh needs.
set -euo pipefail
cd "$(dirname "$0")/../.."; F=${1:?name of a film in Takes.kt}; O=build/glview; A=app/src/main/assets/films/$F
rm -f $O/$F-*.png; SIZE=1280x960 tools/glview/see.sh "$F@photos"
mkdir -p "$A"; rm -f "$A"/[0-9]*.webp
# r0.webp and so on, the roles' heads for the cast page, were cut out of the photos by hand
cp $O/$F.txt "$A/marks.txt"
NODE_PATH=${NODE_PATH:-$(npm root -g)} node - "$O" "$F" "$A" <<'JS'
const fs = require('fs'), [, , from, name, to] = process.argv, { chromium } = require('playwright')
;(async () => {
  const b = await chromium.launch(), p = await b.newPage(); let sum = 0, n = 0
  for (; fs.existsSync(`${from}/${name}-${String(n).padStart(2, '0')}.png`); n++) {
    const url = await p.evaluate(async u => { const i = new Image(); i.src = u; await i.decode(); const c = document.createElement('canvas'); c.width = 640; c.height = 480; const g = c.getContext('2d'); g.imageSmoothingQuality = 'high'; g.drawImage(i, 0, 0, 640, 480); return c.toDataURL('image/webp', .74) },
      'data:image/png;base64,' + fs.readFileSync(`${from}/${name}-${String(n).padStart(2, '0')}.png`, 'base64'))
    const d = Buffer.from(url.split(',')[1], 'base64'); fs.writeFileSync(`${to}/${n}.webp`, d); sum += d.length }
  await b.close(); console.log(`${n} photos, ${(sum / 1024).toFixed(0)} KB`)
})()
JS
