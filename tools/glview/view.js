// Replays what the Recorder in the tests wrote with WebGL 2, and saves its pictures: node view.js calls.txt outdir
// With a third folder: lays the page of the same name from there over each picture (see pages.sh).
// The numbers and shaders are the app's own; nothing here changes how a frame looks.
const fs = require('fs'), path = require('path'), { chromium } = require('playwright')
const [file, out, pages] = process.argv.slice(2)

function replay(text) {
  const c = document.createElement('canvas'), g = c.getContext('webgl2', { alpha: true, premultipliedAlpha: true, antialias: false, depth: false, preserveDrawingBuffer: true })
  for (const e of ['EXT_color_buffer_float', 'EXT_color_buffer_half_float']) g.getExtension(e)
  const o = { 0: null }, shots = [], bad = []
  const bytes = s => Uint8Array.from(atob(s), x => x.charCodeAt(0))
  const makes = { createShader: 'createShader', createProgram: 'createProgram', genBuffer: 'createBuffer', genVertexArray: 'createVertexArray', genTexture: 'createTexture', genFramebuffer: 'createFramebuffer' }
  const own = {
    canvas(w, h) { c.width = w; c.height = h },
    snap(name) { shots.push([name, c.toDataURL('image/png')]) },
    getUniformLocation(id, p, name) { o[id] = g.getUniformLocation(o[p], name); if (!o[id]) bad.push('no uniform ' + name) },
    shaderOk(s) { if (!g.getShaderParameter(o[s], g.COMPILE_STATUS)) bad.push(g.getShaderInfoLog(o[s])) },
    programOk(p) { if (!g.getProgramParameter(o[p], g.LINK_STATUS)) bad.push(g.getProgramInfoLog(o[p])) },
    checkFramebufferStatus(t) { if (g.checkFramebufferStatus(t) != g.FRAMEBUFFER_COMPLETE) bad.push('framebuffer') },
    drawBuffer(b) { g.drawBuffers(b) },
    attachShader(p, s) { g.attachShader(o[p], o[s]) },
    uniform1i(at, v) { g.uniform1i(o[at], v) }, uniform4fv(at, n, v) { g.uniform4fv(o[at], v.slice(0, n * 4)) }, uniformMatrix4fv(at, v) { g.uniformMatrix4fv(o[at], false, v) },
    bufferData(t, b, use) { g.bufferData(t, bytes(b), use) }, texSubImage2D(t, w, h, f, k, b) { g.texSubImage2D(t, 0, 0, 0, w, h, f, k, bytes(b)) },
    copyTexSubImage2D(t, w, h) { g.copyTexSubImage2D(t, 0, 0, 0, 0, 0, w, h) },
    framebufferTexture2D(t, slot, kind, x) { g.framebufferTexture2D(t, slot, kind, o[x], 0) }
  }
  const first = new Set(['shaderSource', 'compileShader', 'deleteShader', 'linkProgram', 'useProgram', 'bindVertexArray', 'deleteBuffer', 'deleteVertexArray', 'deleteTexture', 'deleteFramebuffer']), second = new Set(['bindBuffer', 'bindTexture', 'bindFramebuffer'])
  let n = 0
  for (const line of text.split('\n')) {
    if (!line) continue
    const [f, ...a] = JSON.parse(line)
    if (own[f]) own[f](...a)
    else if (makes[f]) o[a[0]] = g[makes[f]](...a.slice(1))
    else { if (first.has(f)) a[0] = o[a[0]]; if (second.has(f)) a[1] = o[a[1]]; g[f](...a) }
    const e = g.getError(); if (e && bad.length < 20) bad.push(`line ${n + 1} ${line.slice(0, 90)}: error ${e}`)
    n++
  }
  return { shots, bad }
}

(async () => {
  const b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] }), p = await b.newPage()
  p.setDefaultTimeout(0)
  const { shots, bad } = await p.evaluate(`(${replay})(${JSON.stringify(fs.readFileSync(file, 'utf8'))})`)
  fs.mkdirSync(out, { recursive: true })
  for (const [name, url] of shots) fs.writeFileSync(path.join(out, name + '.png'), Buffer.from(url.split(',')[1], 'base64'))
  if (pages) for (const [name] of shots) { const f = path.join(pages, name + '.png'), url = p => 'data:image/png;base64,' + fs.readFileSync(p, 'base64'); if (!fs.existsSync(f)) continue
    const both = await p.evaluate(async two => { const c = document.createElement('canvas'), g = c.getContext('2d'); for (const u of two) { const i = new Image(); i.src = u; await i.decode(); if (u === two[0]) { c.width = i.width; c.height = i.height } g.drawImage(i, 0, 0) } return c.toDataURL('image/png') }, [url(path.join(out, name + '.png')), url(f)])
    fs.writeFileSync(path.join(out, name + '.png'), Buffer.from(both.split(',')[1], 'base64')) }
  await b.close(); for (const e of bad) console.error(e)
  console.log(shots.length + ' pictures in ' + out); process.exit(bad.length ? 1 : 0)
})()
