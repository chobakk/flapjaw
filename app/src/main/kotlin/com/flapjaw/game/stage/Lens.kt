package com.flapjaw.game.stage

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The shaders of films (Projector). What is solid goes through the puppets' own shader, with a few lines swapped. */
object Lens {
    /** Patterns for sets, besides those in Pattern. GLASS is for props with glass = true: clear in the middle, bright at the rim. BANDS runs in soft layers along y, like a big planet. */
    const val GLASS = 20f; const val BANDS = 21f
    /** MOON shines by itself, with grey seas, and no fog gets in front of it (build it as a ball of size 1). An eye with a glow shines in its own colours. COBBLES are wet stones on level ground that mirror both lamps of the set. PLASTER lets no light into itself: shadows on it are as dark as they get. COTTON is for clouds: far too big and too far away for anybody's shadow. */
    const val MOON = 22f; const val COBBLES = 23f; const val PLASTER = 24f; const val COTTON = 25f

    private fun String.swap(old: String, new: String): String { check(split(old).size == 2) { "the puppets' shader changed: no longer finds $old" }; return replace(old, new) }

    /**
     * uAir: 0 fog colour + thickness, 1 where fog starts, height it is thick up to, how fast it thins out above, share that stays (0 0 0 = the same everywhere), 2/3 a lamp's place + reach, colour, 4/5 another, 6 how fine the clay is, how far shadows start off the skin.
     * uBalls: round things that take light away from their neighbours: place, size.
     */
    val film: String by lazy { Shaders.SOLID_F
        .swap("out vec4 outColor;", """out vec4 outColor; uniform vec4 uAir[8]; uniform vec4 uBalls[${Frame.BALLS}];
void bulb(vec4 at, vec3 tint, vec3 N, float soft, inout vec3 d) { vec3 l = at.xyz - vPos; float q = dot(l, l); l *= inversesqrt(max(q, 1e-6)); float a = 1.0/(1.0 + q/(at.w*at.w + 1e-6)); d += tint*a*a*4.0*max(0.0, (dot(N, l) + soft)/(1.0 + soft)); }""")
        .swap("grain(at*mix(.75, 2.6, felt)", "grain(at*uAir[6].x*mix(.75, 2.6, felt)").swap("grain(at*.19", "grain(at*uAir[6].x*.19")
        .swap("*.34*(1.0 - metal)", "*.34*(1.0 - metal)*(pat == 24 ? 0.0 : mix(.12, 1.0, dark))") // a thrown shadow is no edge of the shade: without this, orange faces get red stains
        .swap("float dark = uL[1].w > 0.0 ?", "float dark = uL[1].w > 0.0 && pat != 25 ?")
        .swap("shadow(vPos, normalize(vN))", "shadow(vPos + normalize(vN)*uAir[6].y, normalize(vN))")
        .swap("  base = mix(base, base*vec3(1.15, .52, .5)", """  if (pat == 21) { float y = at.y + (texture(uNoise, vec2(atan(at.x, at.z)*.16, at.y*.5)).g - .5)*.10; float s = sin(y*13.0) + .6*sin(y*29.0 + 1.0); base = mix(base, vB.rgb, smoothstep(-.7, .9, s)); base *= .88 + .24*smoothstep(-.2, .2, sin(y*61.0)); }
  if (pat == 23) { vec2 g = at.xz*vec2(1.7, 2.1); g += (texture(uNoise, at.xz*.07).rg - .5)*.8; g.x += .5*mod(floor(g.y), 2.0); vec2 id = floor(g), f = fract(g) - .5; float r = fract(sin(dot(id, vec2(12.99, 78.23)))*43758.5), wet = smoothstep(.42, .66, texture(uNoise, at.xz*.045 + .2).g);
    float k = clamp(1.4 - max(fwidth(g.x), fwidth(g.y))*2.2, 0.0, 1.0); vec2 q = f*f*f*8.0; float m = max(abs(f.x), abs(f.y)), gap = smoothstep(.40, .49, m)*k;
    N = normalize(N + vec3(q.x, 0.0, q.y)*k*mix(.42, .16, wet) + vec3(r - .5, 0.0, fract(r*7.3) - .5)*.10*k); base *= mix(.72 + .56*r, .30, gap); base = mix(base, base*.55, wet); rough = mix(.55, .10, wet); ao *= 1.0 - .5*gap; }
  for (int i = 0; i < ${Frame.BALLS}; i++) { vec3 b = uBalls[i].xyz - vPos; float r = uBalls[i].w*uBalls[i].w, q = max(dot(b, b), 1e-4); if (q > r*1.02) ao *= 1.0 - .85*max(0.0, dot(N, b*inversesqrt(q)))*min(1.0, r/q); }
  base = mix(base, base*vec3(1.15, .52, .5)""")
        .swap("  c += vA.rgb*glow*", """  { vec3 d = vec3(0.0); bulb(uAir[2], uAir[3].rgb, N, .25, d); bulb(uAir[4], uAir[5].rgb, N, .25, d); c += base*d*mix(.5, 1.0, ao);
    if (pat == 23) { vec3 R = reflect(-V, normalize(mix(N, vec3(0.0, 1.0, 0.0), .35))); for (int i = 2; i < 5; i += 2) { vec3 l = uAir[i].xyz - vPos; float far = length(l); float s = max(0.0, dot(R, l/far)); c += uAir[i+1].rgb*(pow(s, 90.0)*.9 + pow(s, 12.0)*.07)*(1.2 - rough)/(1.0 + far*far/(uAir[i].w*uAir[i].w*6.0 + 1e-6)); } } }
  float seen = 1.0;
  if (pat == 20) { float e = pow(edge, 2.6), q = dot(N, V), k = dot(normalize(N - V*q), vec3(-.755, .656, 0.0)), s = smoothstep(.42, .47, q)*smoothstep(.66, .61, q)*(smoothstep(.80, .84, k) + smoothstep(.62, .66, k)*smoothstep(.76, .72, k)) + .5*smoothstep(.40, .44, q)*smoothstep(.54, .50, q)*smoothstep(-.93, -.96, k); s *= 1.0 - .8*smoothstep(.1, .3, vA.a); c = mirror*.55 + base*(e*1.3 + .05) + uL[2].rgb*s*1.4; seen = clamp(.05 + e*.75 + s*.8, 0.0, 1.0); }
  c += (pat == 3 ? base : vA.rgb)*glow*""")
        .swap("  /* Squeezed so that", """  if (pat == 22) { float m = smoothstep(.40, .62, texture(uNoise, at.xy*.13 + .23).r*.7 + texture(uNoise, at.xy*.31).g*.3); c = vA.rgb*glow*(mix(1.0, .62, m) - .10*smoothstep(.55, .75, texture(uNoise, at.xy*.8).b))*mix(.8, 1.0, NV); }
  else if (uAir[0].w > 0.0) { float far = max(0.0, length(uL[0].xyz - vPos) - uAir[1].x)*uAir[0].w; if (uAir[1].z > 0.0) far *= uAir[1].w + exp(-max(0.0, vPos.y - uAir[1].y)*uAir[1].z)*(.35 + 1.3*texture(uNoise, vPos.xz*.03 + uL[0].w*vec2(.010, .004)).r); c = mix(c, uAir[0].rgb, 1.0 - exp(-far)); }
  /* Squeezed so that""")
        .swap("outColor = vec4(sqrt(c), pat == 5 ?", "outColor = vec4(sqrt(c), pat == 20 ? seen : pat == 5 ?") }

    private const val HEAD = "#version 300 es\nprecision highp float;\nprecision highp int;\n"

    /** uSky: 0 above + stars, 1 near the horizon + how far it reaches up, 2 below + how hard the horizon is, 3 where the sun is + its size (cosine), 4 its colour + halo, 5 and 6 two colours of clouds + how much. uRay: the camera's axes, time. */
    const val SKY = HEAD + Shaders.OPEN + """
in vec2 vUv; uniform vec4 uSky[7]; uniform vec4 uRay[3]; uniform highp sampler2D uNoise; out vec4 o;
float one(vec3 p) { p = fract(p*.3183099 + .1); p *= 17.0; return fract(p.x*p.y*p.z*(p.x + p.y + p.z)); }
vec4 cloud(vec3 d, float k) { vec3 w = d*d; return texture(uNoise, d.yz*k)*w.x + texture(uNoise, d.zx*k + .37)*w.y + texture(uNoise, d.xy*k + .71)*w.z; }
vec3 stars(vec3 d, float k, float many) {
  vec3 p = d*k, c = floor(p), f = fract(p) - .5; float r = one(c); if (r > many) return vec3(0.0);
  vec3 q = (vec3(one(c + 3.1), one(c + 5.7), one(c + 9.2)) - .5)*.6; float s = length(f - q), big = one(c + 1.3); big = .035 + .13*big*big*big;
  float tw = .75 + .25*sin(uRay[0].w*(2.0 + 5.0*one(c + 7.0)) + r*90.0);
  return mix(vec3(1.0, .82, .6), vec3(.65, .82, 1.0), one(c + 2.2))*(smoothstep(big, big*.3, s)*3.4 + .10*smoothstep(big*4.5, 0.0, s))*tw;
}
void main() {
  gl_FragDepth = .999999; vec2 p = vUv*2.0 - 1.0; vec3 d = normalize(uRay[2].xyz + uRay[0].xyz*p.x + uRay[1].xyz*p.y);
  float y = d.y; vec3 c = mix(uSky[1].rgb, uSky[0].rgb, smoothstep(0.0, max(.02, uSky[1].w), y)); c = mix(c, uSky[2].rgb, smoothstep(0.0, -max(.003, uSky[2].w), y));
  if (uSky[5].w > 0.0) { vec4 a = cloud(d, .11), b = cloud(d + .1*(a.rgb - .5), .29), e = cloud(d, .9);
    float m = smoothstep(.36, .80, a.r*.65 + b.g*.4 + (e.b - .5)*.10), n = smoothstep(.40, .82, a.g*.65 + b.b*.4 + (e.a - .5)*.10); c = mix(c, uSky[5].rgb, m*m*uSky[5].w); c = mix(c, uSky[6].rgb, n*n*uSky[6].w); c *= .85 + .3*smoothstep(.3, .75, b.a); }
  if (uSky[0].w > 0.0) c += (stars(d, 34.0, .30) + stars(d.zxy, 71.0, .20)*.6)*uSky[0].w*smoothstep(-.6, .2, y + 1.0);
  float s = dot(d, uSky[3].xyz); c += uSky[4].rgb*(smoothstep(uSky[3].w - .0006, uSky[3].w + .0006, s) + uSky[4].w*(pow(max(s, 0.0), 260.0)*.5 + pow(max(s, 0.0), 24.0)*.10));
  o = vec4(squeeze(c), 1.0);
}"""

    /** uP, three a puff, see Puffs.add. uAxis: the camera's right and up, its place + time. uSun: the main lamp's place, colour, light from above, from below. */
    const val PUFF_V = HEAD + """
uniform mat4 uSee; uniform vec4 uP[120]; uniform vec4 uAxis[3]; out vec2 vAt; flat out vec4 vC; flat out vec4 vK;
void main() {
  int i = (gl_VertexID/6)*3, k = gl_VertexID%6; vec2 q = vec2(k == 1 || k == 2 || k == 4 ? 1.0 : -1.0, k == 2 || k == 4 || k == 5 ? 1.0 : -1.0); vec4 a = uP[i], b = uP[i+2]; float kind = floor(b.x);
  vec3 p = a.xyz;
  if (kind == 3.0) { vec3 v = normalize(uAxis[2].xyz - a.xyz), w = normalize(cross(b.yzw, v) + 1e-5); p += b.yzw*(q.y*.5 + .5) + w*a.w*q.x; }
  else { float t = b.w*6.283 + (kind == 0.0 ? uAxis[2].w*.25*(fract(b.w*7.3) - .5) : 0.0); vec2 r = mat2(cos(t), sin(t), -sin(t), cos(t))*q; if (kind == 2.0 && dot(b.yz, b.yz) > 0.0) p += (vec3(1., 0., 0.)*q.x + vec3(0., 0., 1.)*q.y)*a.w; else p += (uAxis[0].xyz*r.x + uAxis[1].xyz*r.y)*a.w; }
  vAt = q; vC = uP[i+1]; vK = vec4(kind, fract(b.x), b.w, 0.0); gl_Position = uSee*vec4(p, 1.0);
}"""
    const val PUFF_F = HEAD + Shaders.OPEN + """
in vec2 vAt; flat in vec4 vC; flat in vec4 vK; uniform vec4 uAxis[3]; uniform vec4 uSun[4]; uniform highp sampler2D uNoise; out vec4 o;
void main() {
  float r = length(vAt), a; vec3 c = vC.rgb;
  if (vK.x == 0.0) { /* cotton wool: lumpy, lit from the side of the main lamp */
    vec4 n = texture(uNoise, vAt*.24 + vK.z*3.7), m = texture(uNoise, vAt*.62 + vK.z*5.1); float e = r + (n.r - .5)*.42 + (m.g - .5)*.10; a = smoothstep(.86, mix(.76, .0, vK.y), e); if (a <= .003) discard;
    float t = vK.z*6.283 + uAxis[2].w*.25*(fract(vK.z*7.3) - .5); vec2 q = mat2(cos(t), sin(t), -sin(t), cos(t))*(vAt + (n.gb - .5)*.55 + (m.rb - .5)*.12); vec3 N = normalize(vec3(q, .75)); N = normalize(uAxis[0].xyz*N.x + uAxis[1].xyz*N.y + cross(uAxis[0].xyz, uAxis[1].xyz)*N.z);
    float l = max(0.0, dot(N, normalize(uSun[0].xyz - uAxis[2].xyz))*.65 + .35); c *= uSun[1].rgb*l*l*.8 + mix(uSun[3].rgb, uSun[2].rgb, N.y*.5 + .5)*1.6; a *= vC.a; }
  else if (vK.x == 1.0) { float g = max(0.0, 1.0 - r); a = (g*g*.55 + smoothstep(.30, .10, r)*(1.0 - vK.y))*vC.a; }
  else if (vK.x == 2.0) { float w = mix(.04, .5, vK.y), n = texture(uNoise, vec2(atan(vAt.y, vAt.x)*.48, r*.4)).r; a = smoothstep(1.0, 1.0 - w*.35, r)*smoothstep(1.0 - w*1.6, 1.0 - w*.35, r)*(.55 + .9*n)*vC.a; }
  else { float y = vAt.y*.5 + .5; a = smoothstep(1.0, .2, abs(vAt.x))*smoothstep(0.0, .35, y)*smoothstep(1.0, .8, y)*vC.a; }
  if (vK.x == 0.0) { vec3 s = squeeze(c); o = vec4(s*a, a); } else { vec3 s = squeeze(c*a); o = vec4(s, max(s.r, max(s.g, s.b))*.85); }
}"""

    private const val DEPTH = "float away(float d, vec4 l) { return 2.0*l.x*l.y/(l.y + l.x - (d*2.0 - 1.0)*(l.y - l.x)); } float fuzz(float d, vec4 l) { return min(l.w*abs(1.0 - l.z/away(d, l)), .022); }\n"
    /** Half the size, with how blurred each spot is, in shares of the height. */
    const val HALF = HEAD + DEPTH + """
in vec2 vUv; uniform highp sampler2D uPic; uniform highp sampler2D uDeep; uniform vec4 uPx; uniform vec4 uLens; out vec4 o;
void main() { vec2 p = uPx.xy*.5; o = vec4((texture(uPic, vUv + p*vec2(-1., -1.)).rgb + texture(uPic, vUv + p*vec2(1., -1.)).rgb + texture(uPic, vUv + p*vec2(-1., 1.)).rgb + texture(uPic, vUv + p).rgb)*.25, fuzz(texture(uDeep, vUv).r, uLens)*40.0); }"""
    /** A soft disc around every spot, as wide as it is blurred; sharp neighbours don't smear into it. */
    const val BOKEH = HEAD + Shaders.OPEN + """
in vec2 vUv; uniform highp sampler2D uPic; uniform vec4 uPx; out vec4 o;
void main() {
  vec4 m = texture(uPic, vUv); float R = max(m.a, .02)/40.0, w = 1.0, big = m.a; vec3 c = open_(m.rgb); c = min(c, 12.0); float a = 2.4*fract(sin(dot(gl_FragCoord.xy, vec2(12.99, 78.23)))*43758.5);
  for (int i = 1; i < 23; i++) { a += 2.399963; float r = sqrt(float(i)/22.0)*.022; vec4 q = texture(uPic, vUv + vec2(cos(a)*uPx.x, sin(a))*r); float k = smoothstep(r - .003, r + .001, q.a/40.0); c += min(open_(q.rgb), 12.0)*k; w += k; }
  o = vec4(squeeze(c/w), m.a);
}"""

    /** uTint: exposure, time, 1 = black, 1 = white. uGrade: colour of the light, how vivid. uJolt: smear outwards. */
    const val LAST = HEAD + Shaders.OPEN + DEPTH + """
in vec2 vUv; uniform highp sampler2D uPic; uniform highp sampler2D uGlow; uniform highp sampler2D uSoft; uniform highp sampler2D uDeep; uniform highp sampler2D uNoise; uniform vec4 uPx; uniform vec4 uTint; uniform vec4 uLens; uniform vec4 uGrade; uniform vec4 uJolt; out vec4 o;
float lum(vec3 c) { return dot(c, vec3(.3, .59, .11)); }
vec3 smoothed() {
  vec2 p = uPx.xy; vec3 m = texture(uPic, vUv).rgb;
  float a = lum(texture(uPic, vUv + vec2(-.5, -.5)*p).rgb), b = lum(texture(uPic, vUv + vec2(.5, -.5)*p).rgb), c = lum(texture(uPic, vUv + vec2(-.5, .5)*p).rgb), d = lum(texture(uPic, vUv + vec2(.5, .5)*p).rgb), k = lum(m);
  float lo = min(k, min(min(a, b), min(c, d))), hi = max(k, max(max(a, b), max(c, d))); if (hi - lo < max(.03, hi*.09)) return m;
  vec2 dir = vec2((c + d) - (a + b), (a + c) - (b + d)); float s = 1.0/(min(abs(dir.x), abs(dir.y)) + max((a + b + c + d)*.03, .008)); dir = clamp(dir*s, -6.0, 6.0)*p;
  vec3 x = .5*(texture(uPic, vUv + dir*(-1.0/6.0)).rgb + texture(uPic, vUv + dir/6.0).rgb), y = x*.5 + .25*(texture(uPic, vUv - dir*.5).rgb + texture(uPic, vUv + dir*.5).rgb);
  float l = lum(y); return l < lo || l > hi ? x : y;
}
vec3 curve(vec3 x) { return clamp((x*(2.51*x + .03))/(x*(2.43*x + .59) + .14), 0.0, 1.0); }
void main() {
  vec3 c = open_(smoothed());
  if (uLens.w > 0.0) { float f = fuzz(texture(uDeep, vUv).r, uLens); c = mix(c, open_(texture(uSoft, vUv).rgb), smoothstep(.0012, .0045, f)); }
  if (uJolt.x > 0.0) { vec3 s = c; vec2 d = (vUv - .5)*uJolt.x; for (int i = 1; i < 8; i++) s += open_(texture(uPic, vUv - d*float(i)/7.0).rgb); c = s/8.0; }
  if (uPx.z > 0.0) c += open_(texture(uGlow, vUv).rgb)*uPx.z;
  vec2 v = vUv - .5; c *= mix(1.0, .34, smoothstep(.14, .60, dot(v, v))*uPx.w); c *= uTint.x*uGrade.rgb;
  float l = max(c.r, max(c.g, c.b)) + 1e-5; vec3 kept = c/l*curve(vec3(l)); c = mix(curve(c), kept, .45); float g = lum(c); c = clamp(mix(vec3(g), c, uGrade.w), 0.0, 1.0);
  c = pow(c, vec3(1.0/2.2)); c = mix(c, c*c*(3.0 - 2.0*c), .22); c = mix(c*(1.0 - uTint.z), vec3(1.0, .985, .95), uTint.w);
  c += (texture(uNoise, gl_FragCoord.xy/128.0 + fract(uTint.y*vec2(7.3, 3.1))).b - .5)*.016; o = vec4(c, 1.0);
}"""

    /** The theatre around the film, with its house lights down, in the light of the picture. uBox: where the picture is. uTint: how light the house is, light from the picture, width by height. */
    const val HOUSE = HEAD + Shaders.OPEN + """
in vec2 vUv; uniform highp sampler2D uPic; uniform highp sampler2D uGlow; uniform vec4 uBox; uniform vec4 uTint; out vec4 o;
void main() {
  vec3 c = texture(uPic, vUv).rgb*uTint.x; vec2 p = (vUv - uBox.xy)/uBox.zw, q = clamp(p, .08, .92); vec2 d = (vUv - (uBox.xy + clamp(p, 0.0, 1.0)*uBox.zw))*vec2(uTint.z, 1.0); float far = length(d);
  c += (texture(uPic, vUv).rgb*.9 + .05)*pow(min(open_(texture(uGlow, q).rgb), 2.0), vec3(.6))*uTint.y*exp(-far*7.0); o = vec4(c, 1.0);
}"""

    /** Soft noise that repeats, three octaves in every channel, 128 x 128. */
    val grain: ByteBuffer get() {
        val n = 128; val b = ByteBuffer.allocateDirect(n * n * 4).order(ByteOrder.nativeOrder()); val r = java.util.Random(7); val fs = arrayOf(16, 32, 64); val f = Array(3) { i -> FloatArray(fs[i] * fs[i] * 4) { r.nextFloat() } }
        for (y in 0 until n) for (x in 0 until n) for (c in 0..3) { var s = 0f; var k = .5f
            for (i in 0..2) { val m = fs[i]; val g = f[i]; val u = x * m / n.toFloat(); val v = y * m / n.toFloat(); val p = u.toInt(); val q = v.toInt(); val a = ease(0f, 1f, u - p); val d = ease(0f, 1f, v - q); val p1 = (p + 1) % m; val q1 = (q + 1) % m
                s += k * mix(mix(g[(q * m + p) * 4 + c], g[(q * m + p1) * 4 + c], a), mix(g[(q1 * m + p) * 4 + c], g[(q1 * m + p1) * 4 + c], a), d); k *= .6f }
            b.put((((s / .98f - .5f) * 1.7f + .5f).coerceIn(0f, 1f) * 255).toInt().toByte()) }
        b.position(0); return b
    }
}
