// Packs the heads that `see.sh faces` shot into one atlas per puppet: node pack.js build/glview app/src/main/assets/puppets
// 9.webp is the prize shut and open and a rose. Layout, known to Puppet in ui/Look.kt: 3 x 2 heads of 384 with the jaw opening, below them 5 pairs of eyes: looking -1, -.5, .5, 1, and shut.
const fs = require('fs'), path = require('path'), { chromium } = require('playwright')
const [from, to] = process.argv.slice(2), S = 384, EYES = [108, 122, 212, 150]

async function pack(urls, S, [ex, ey, ew, eh]) {
  const pic = async u => { const i = new Image(); i.src = u; await i.decode(); const c = document.createElement('canvas'); c.width = c.height = S; const g = c.getContext('2d', { willReadFrequently: true }); g.imageSmoothingQuality = 'high'; g.drawImage(i, 0, 0, S, S); return c }
  const all = []; for (const u of urls) all.push(await pic(u))
  const out = document.createElement('canvas'); out.width = 3 * S; out.height = 2 * S + eh; const g = out.getContext('2d')
  const data = c => c.getContext('2d').getImageData(0, 0, S, S).data, base = data(all[0]), wide = data(all[5]), box = [S, S, 0, 0]; let rim = 0
  all.forEach((c, i) => {
    const d = data(c)
    for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) { const o = (y * S + x) * 4
      if (x == 0 || y == 0 || x == S - 1 || y == S - 1) rim = Math.max(rim, d[o + 3])
      if (i > 5 && [0, 1, 2, 3].some(k => Math.abs(d[o + k] - base[o + k]) > 12)) { box[0] = Math.min(box[0], x); box[1] = Math.min(box[1], y); box[2] = Math.max(box[2], x); box[3] = Math.max(box[3], y) } }
    if (i < 6) return g.drawImage(c, i % 3 * S, (i / 3 | 0) * S)
    // Only what changes, with a soft rim, and nothing where the jaw swings: it would cover an open mouth
    const h = c.getContext('2d'), p = h.getImageData(0, 0, S, S), near = new Float32Array(S * S), R = 4
    for (let y = R; y < S - R; y++) for (let x = R; x < S - R; x++) { const o = (y * S + x) * 4
      if ([0, 1, 2, 3].some(k => Math.abs(d[o + k] - base[o + k]) > 7)) for (let v = -R; v <= R; v++) for (let u = -R; u <= R; u++) { const n = (y + v) * S + x + u; near[n] = Math.max(near[n], Math.min(1, 1.5 - Math.hypot(u, v) / R)) } }
    for (let n = 0; n < S * S; n++) p.data[n * 4 + 3] *= [0, 1, 2, 3].some(k => Math.abs(wide[n * 4 + k] - base[n * 4 + k]) > 12) ? 0 : Math.max(0, near[n])
    h.putImageData(p, 0, 0); g.drawImage(c, ex, ey, ew, eh, (i - 6) * ew, 2 * S, ew, eh)
  })
  return { url: out.toDataURL('image/webp', .9), out: box[0] < ex || box[1] < ey || box[2] >= ex + ew || box[3] >= ey + eh, box, rim }
}

(async () => {
  const b = await chromium.launch(), p = await b.newPage(); fs.mkdirSync(to, { recursive: true }); let sum = 0, bad = 0
  for (let k = 0; k < 9; k++) {
    const urls = [...[0, 1, 2, 3, 4, 5].map(j => `face${k}-${j}`), ...[0, 1, 2, 3, 4].map(e => `face${k}-e${e}`)].map(n => 'data:image/png;base64,' + fs.readFileSync(path.join(from, n + '.png'), 'base64'))
    const { url, out, box, rim } = await p.evaluate(`(${pack})(${JSON.stringify(urls)}, ${S}, ${JSON.stringify(EYES)})`)
    const bytes = Buffer.from(url.split(',')[1], 'base64'); fs.writeFileSync(path.join(to, k + '.webp'), bytes); sum += bytes.length
    // Eyes that move outside their box, or a hat that leaves the picture, would show as a cut
    if (out || rim > 8) { bad++; console.error(`puppet ${k}: eyes move in ${box} (left, top, right, bottom), at the picture's edge ${rim}`) }
  }
  // The prize shut and open, and a rose, side by side
  const three = [0, 1, 2].map(j => 'data:image/png;base64,' + fs.readFileSync(path.join(from, `jewel${j}.png`), 'base64'))
  const row = await p.evaluate(async ([urls, S]) => { const c = document.createElement('canvas'); c.width = 3 * S; c.height = S; const g = c.getContext('2d'); g.imageSmoothingQuality = 'high'; for (const [j, u] of urls.entries()) { const i = new Image(); i.src = u; await i.decode(); g.drawImage(i, j * S, 0, S, S) } return c.toDataURL('image/webp', .9) }, [three, S])
  fs.writeFileSync(path.join(to, '9.webp'), Buffer.from(row.split(',')[1], 'base64'))
  await b.close(); console.log(`9 atlases, ${(sum / 1e6).toFixed(2)} MB`); process.exit(bad ? 1 : 0)
})()
