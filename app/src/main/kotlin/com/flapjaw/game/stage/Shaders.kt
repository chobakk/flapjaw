package com.flapjaw.game.stage

/** Parts and paints one solid can have. 3 vec4 a bone, 1 a bend, 3 a paint: well under the 256 every GLES 3.0 phone allows. */
const val BONES = 28
const val PAINTS = 14

/** Patterns a paint can carry, see albedo() below. */
object Pattern { const val PLAIN = 0f; const val STRIPES = 1f; const val DOTS = 2f; const val EYE = 3f; const val MOUTH = 4f; const val WOOD = 5f; const val VELVET = 6f; const val KNIT = 7f; const val SWIRL = 8f; const val CHECK = 9f; const val GLOW = 10f; const val INNER = 11f }

object Shaders {
    private const val HEAD = "#version 300 es\nprecision highp float;\nprecision highp int;\n"

    private const val BONE = """
layout(location=0) in vec3 aPos;
layout(location=1) in vec4 aNrm;
layout(location=2) in uvec4 aTag;
uniform mat4 uSee;
uniform vec4 uBone[${BONES * 3}];
uniform vec4 uBend[$BONES];
vec3 bent(out vec3 slope) {
  vec4 h = uBend[int(aTag.x)]; float y = aPos.y;
  slope = vec3(2.0*h.xy*y + h.zw*4.0*(1.0 - 2.0*y), 0.0);
  return vec3(aPos.x, y, aPos.z) + vec3(h.x*y*y + h.z*4.0*y*(1.0 - y), 0.0, h.y*y*y + h.w*4.0*y*(1.0 - y));
}
vec3 placed(vec3 p) { int b = int(aTag.x)*3; vec4 v = vec4(p, 1.0); return vec3(dot(uBone[b], v), dot(uBone[b+1], v), dot(uBone[b+2], v)); }
"""

    /** Everything solid. */
    const val SOLID_V = HEAD + BONE + """
uniform vec4 uPaint[${PAINTS * 3}];
out vec3 vPos; out vec3 vN; out vec4 vAt; out vec2 vSkin;
flat out vec4 vA; flat out vec4 vB; flat out vec4 vC;
void main() {
  vec3 slope; vec3 p = bent(slope); vec3 n = aNrm.xyz; n.y -= dot(slope.xy, n.xz);
  int b = int(aTag.x)*3; vec3 r0 = uBone[b].xyz, r1 = uBone[b+1].xyz, r2 = uBone[b+2].xyz;
  vN = vec3(dot(cross(r1, r2), n), dot(cross(r2, r0), n), dot(cross(r0, r1), n));
  vN *= inversesqrt(max(dot(vN, vN), 1e-12));
  vPos = placed(p); vAt = vec4(aPos, float(aTag.x));
  vSkin = vec2(float(aTag.z)/255.0, aNrm.w);
  int q = int(aTag.y)*3; vA = uPaint[q]; vB = uPaint[q+1]; vC = uPaint[q+2];
  gl_Position = uSee*vec4(vPos, 1.0);
}"""

    /**
     * uL, set by Lamps: 0 eye + time, 1 key lamp place + shadow strength, 2 key colour + inner cone, 3 key aim + outer cone,
     * 4/5 rim from the left aim + width, colour, 6/7 rim from the right, 8 light from above, 9 light from the boards, 10/11 fill aim, colour.
     * uSpots: x, z, radius, strength of what stands on the floor.
     */
    const val SOLID_F = HEAD + """
precision highp sampler2DShadow;
in vec3 vPos; in vec3 vN; in vec4 vAt; in vec2 vSkin;
flat in vec4 vA; flat in vec4 vB; flat in vec4 vC;
uniform vec4 uL[12];
uniform vec4 uSpots[8];
uniform mat4 uLit;
uniform highp sampler2D uNoise;
uniform sampler2DShadow uShade;
out vec4 outColor;

vec4 grain(vec3 p, vec3 w) { return texture(uNoise, p.yz)*w.x + texture(uNoise, p.zx + .37)*w.y + texture(uNoise, p.xy + .71)*w.z; }

float shadow(vec3 p, vec3 n) {
  vec4 q = uLit*vec4(p + n*.035, 1.0); vec3 c = q.xyz/q.w*.5 + .5;
  if (q.w <= 0.0 || c.x <= 0.0 || c.y <= 0.0 || c.x >= 1.0 || c.y >= 1.0) return 1.0;
  c.z -= .0006; const float t = 1.6/1024.0; float s = 0.0;
  s += texture(uShade, c)*2.0;
  s += texture(uShade, c + vec3( t, t*.4, 0.)); s += texture(uShade, c + vec3(-t, -t*.4, 0.));
  s += texture(uShade, c + vec3(-t*.4, t, 0.)); s += texture(uShade, c + vec3(t*.4, -t, 0.));
  s += texture(uShade, c + vec3( t*1.9, -t*1.1, 0.))*.5; s += texture(uShade, c + vec3(-t*1.9, t*1.1, 0.))*.5;
  s += texture(uShade, c + vec3( t*1.1, t*1.9, 0.))*.5; s += texture(uShade, c + vec3(-t*1.1, -t*1.9, 0.))*.5;
  return s/8.0;
}

float box(vec3 r, vec3 l, vec2 half_, float soft) {
  vec3 x = normalize(cross(vec3(0.,1.,0.), l)), y = cross(l, x); float d = dot(r, l);
  vec2 q = abs(vec2(dot(r, x), dot(r, y))/max(d, .05)); vec2 e = smoothstep(half_ + soft, half_ - soft, q);
  return d > 0.0 ? e.x*e.y : 0.0;
}
/* What a shiny thing mirrors: a dark hall, a warm window of light in front, a strip at each side, a row of bulbs below. */
vec3 hall(vec3 r, vec3 l, float rough) {
  float s = .05 + rough*.75;
  vec3 c = mix(uL[9].rgb, uL[8].rgb, smoothstep(-.35, .75, r.y))*(.8 + .5*r.y);
  float k = 1.0/(1.0 + rough*rough*14.0);
  c += uL[2].rgb*box(r, normalize(l + vec3(-.12, .1, .25)), vec2(.36, .42), s)*1.5*k;
  c += uL[5].rgb*box(r, normalize(vec3(-.93, .25, .18)), vec2(.16, 1.0), s)*.9*k;
  c += uL[7].rgb*box(r, normalize(vec3(.93, .3, .1)), vec2(.2, 1.0), s)*.9*k;
  return c;
}

void main() {
  vec3 N = normalize(vN); vec3 V = normalize(uL[0].xyz - vPos);
  if (dot(N, V) < 0.0) N = normalize(N - V*dot(N, V)*1.02);
  int pat = int(vB.w + .5); float rough = vA.a, felt = vC.x, metal = vC.y, glow = vC.w; vec3 base = vA.rgb; float ao = vSkin.x;
  vec3 w = abs(N); w = w*w; w /= w.x + w.y + w.z;
  float unit = vAt.w*.173; vec3 at = vAt.xyz;
  vec4 fine = vec4(.5), wide = fine; if (pat != 5) { fine = grain(at*mix(.75, 2.6, felt) + unit, w); if (pat != 6) wide = grain(at*.19 + unit, w); }

  if (pat == 1) base = mix(base, vB.rgb, smoothstep(-.12, .12, sin(at.y*24.0)));
  else if (pat == 2) { vec2 g = vec2(atan(at.x, at.z)*2.55 + floor(at.y*4.6)*.5, at.y*4.6); g = fract(g) - .5; base = mix(base, vB.rgb, smoothstep(.27, .22, length(g))); }
  else if (pat == 3) {
    vec3 e = normalize(at); float a = acos(clamp(e.z, -1.0, 1.0));
    float ray = texture(uNoise, vec2(atan(e.y, e.x + 1e-5)*.32, a*.12)).a;
    vec3 iris = vB.rgb*mix(.35, 1.75, smoothstep(.30, .60, a))*(.75 + .5*ray)*(1.0 + .7*smoothstep(.25, -.55, e.y));
    base = mix(vec3(.93, .90, .87), vec3(.86, .60, .54), smoothstep(.9, 1.7, a)*.6);
    base = mix(iris, base, smoothstep(.645, .685, a)); base = mix(base, base*.25, smoothstep(.055, .0, abs(a - .655)));
    base = mix(vec3(.004, .003, .008), base, smoothstep(.43, .465, a));
    ao *= mix(1.0, .5, smoothstep(.25, .95, N.y));
  }
  else if (pat == 4) ao *= mix(.10, 1.0, smoothstep(-.55, .85, at.z));
  else if (pat == 5) {
    float row = floor(vPos.x/.62), along = vPos.z*.42 + row*3.7; float seam = abs(fract(vPos.x/.62) - .5)*2.0, cut = abs(fract(along*.35) - .5)*2.0;
    vec4 g = texture(uNoise, vec2(vPos.x*.9 + row*.31, vPos.z*.045 + row*.17)), h = texture(uNoise, vec2(vPos.x*3.1, vPos.z*.13 + row*.4));
    float tone = fract(sin(row*12.99 + floor(along*.35)*4.1)*43758.5);
    base *= .62 + .5*tone; base = mix(base, base*.45, smoothstep(.45, .75, g.r)*.7); base *= .8 + .4*h.a;
    float gap = max(smoothstep(.955, .99, seam), smoothstep(.988, .997, cut)); base *= 1.0 - .8*gap; rough = mix(rough, .7, gap); rough += (h.g - .5)*.18;
    N = normalize(N + vec3((g.g - .5)*.10, 0.0, (h.b - .5)*.04));
    for (int i = 0; i < 8; i++) { vec2 d = (vPos.xz - uSpots[i].xy)/max(uSpots[i].z, .01); ao *= 1.0 - uSpots[i].w*exp(-dot(d, d)*1.6); }
  }
  else if (pat == 7) { vec2 g = vec2(atan(at.x, at.z)*9.0, at.y*17.0); float rib = abs(sin(g.x + (abs(fract(g.y) - .5) - .25)*2.2)); base *= mix(.52, 1.12, rib); base = mix(base, vB.rgb*mix(.5, 1.1, rib), step(.5, fract(at.y*2.1 + .1))*.999); ao *= mix(.7, 1.0, rib); }
  else if (pat == 8) base = mix(base, vB.rgb, smoothstep(-.12, .12, sin(atan(at.x, at.z)*2.0 + at.y*15.0)));
  else if (pat == 9) { vec2 g = floor(vec2(atan(at.x, at.z)*2.55, at.y*4.6)); base = mix(base, vB.rgb, mod(g.x + g.y, 2.0)); }

  base = mix(base, base*vec3(1.15, .52, .5) + vec3(.10, 0.0, .01), clamp(vSkin.y, 0.0, 1.0)*.62);
  base *= 1.0 + (fine.a - .5)*.42*felt + (wide.a - .5)*.16;
  N = normalize(N + (fine.rgb - .5)*vC.z*2.0 + (wide.rgb - .5)*vC.z*.45*(1.0 - felt));
  float NV = clamp(dot(N, V), 0.0, 1.0), edge = 1.0 - NV;

  vec3 L = uL[1].xyz - vPos; L = normalize(L);
  float cone = smoothstep(uL[3].w, uL[2].w, dot(-L, uL[3].xyz));
  float dark = uL[1].w > 0.0 ? mix(1.0, shadow(vPos, normalize(vN)), pat == 11 || pat == 4 ? uL[1].w*.4 : uL[1].w) : 1.0;
  float NL = dot(N, L), wrap = mix(.16, .34, felt), d = max(0.0, (NL + wrap)/(1.0 + wrap)); d *= mix(d, 1.0, .55);
  float lit = d*dark*cone;
  vec3 c = base*uL[2].rgb*lit;
  /* Light that has been inside the clay comes out warmer at the edge of the shade */
  c += base*base*vec3(1.0, .42, .30)*uL[2].rgb*cone*smoothstep(0.0, .3, d)*(1.0 - smoothstep(.25, .75, d*dark))*.34*(1.0 - metal);
  c += base*uL[11].rgb*pow(clamp(dot(N, uL[10].xyz)*.5 + .5, 0.0, 1.0), 2.0)*mix(.45, 1.0, ao);
  c += base*mix(uL[9].rgb, uL[8].rgb, N.y*.5 + .5)*ao*ao*1.15;
  float r1 = pow(clamp(dot(N, uL[4].xyz)*.72 + .28, 0.0, 1.0), 2.0)*pow(edge, uL[4].w), r2 = pow(clamp(dot(N, uL[6].xyz)*.72 + .28, 0.0, 1.0), 2.0)*pow(edge, uL[6].w);
  if (pat < 4 || pat > 6) c += (uL[5].rgb*r1 + uL[7].rgb*r2)*(base*.7 + .3)*mix(1.25, 1.5, felt)*mix(.5, 1.0, ao);
  if (pat == 6) { float e = edge*edge; c = c*(.35 + .35*NV) + vB.rgb*(uL[2].rgb*lit*1.2 + uL[8].rgb*.6)*(e*e*1.5 + e*.25)*(.7 + .6*fine.a); }
  else c += base*felt*(uL[2].rgb*lit*.55 + uL[8].rgb*.5)*pow(edge, 2.2)*(.6 + .8*fine.a);

  float f0 = mix(.045, 1.0, metal), F = f0 + (1.0 - f0)*pow(edge, 5.0)*(1.0 - rough*.75);
  vec3 R = reflect(-V, N); vec3 mirror = pat == 6 ? vec3(0.0) : hall(R, L, rough)*(pat == 3 ? .45 : 1.0);
  float open = mix(ao*ao, 1.0, .12)*mix(1.0, .35 + .65*dark*smoothstep(-.4, .3, NL), .75)*mix(.35, 1.0, cone);
  c = mix(c, c*.12, metal);
  c += mirror*F*open*mix(vec3(1.0), base*1.5, metal)*(1.0 - felt*.85)*(pat == 5 ? 1.0 : 2.6);
  if (pat == 3) { float s = smoothstep(.958, .970, dot(R, normalize(L + vec3(-.06, .08, .30)))); c = mix(c, vec3(5.0, 4.8, 4.4), s*open); c += vec3(.32, .36, .5)*smoothstep(.95, .985, dot(R, normalize(vec3(.42, -.42, .8))))*.8; }
  c += vA.rgb*glow*(pat == 10 ? .35 + .65*NV*NV : 1.0);
  /* Squeezed so that 10 bits hold bright lamps and dark corners; the last pass undoes it */
  c = min(max(c, 0.0), 60.0); c /= 1.0 + max(c.r, max(c.g, c.b));
  /* The boards are varnished: Engine draws the cast upside down below them first */
  outColor = vec4(sqrt(c), pat == 5 ? 1.0 - mix(.10, .62, pow(edge, 2.2))*(1.0 - rough*.8)*(1.15 - .5*fine.a) : 1.0);
}"""

    const val SHADE_V = HEAD + BONE + "void main() { vec3 s; gl_Position = uSee*vec4(placed(bent(s)), 1.0); }"
    const val SHADE_F = HEAD + "void main() {}"

    /** One triangle over the whole picture. */
    const val FULL_V = HEAD + "out vec2 vUv; void main() { vec2 p = vec2(gl_VertexID == 1 ? 3.0 : -1.0, gl_VertexID == 2 ? 3.0 : -1.0); vUv = p*.5 + .5; gl_Position = vec4(p, 0.0, 1.0); }"

    /** Squeezing and back, for whoever draws into the big picture. */
    const val OPEN = """
vec3 open_(vec3 e) { e *= e; return e/max(1.0 - max(e.r, max(e.g, e.b)), .012); }
vec3 squeeze(vec3 c) { return sqrt(c/(1.0 + max(c.r, max(c.g, c.b)))); }
"""

    /** Halves the picture; uPx.z above 0 keeps only what is brighter than that. */
    const val DOWN_F = HEAD + OPEN + """
in vec2 vUv; uniform highp sampler2D uPic; uniform vec4 uPx; out vec4 o;
vec3 g(vec2 d) { vec3 c = open_(texture(uPic, vUv + d*uPx.xy).rgb); if (uPx.z > 0.0) { float m = max(c.r, max(c.g, c.b)); c *= smoothstep(uPx.z*.6, uPx.z*1.8, m); c = min(c, 9.0); } return c; }
void main() { o = vec4(squeeze((g(vec2(-1., -1.)) + g(vec2(1., -1.)) + g(vec2(-1., 1.)) + g(vec2(1., 1.)) + g(vec2(0.))*2.0)/6.0), 1.0); }"""

    /** Blurs the small picture upwards and lays it over the finer one. */
    const val UP_F = HEAD + OPEN + """
in vec2 vUv; uniform highp sampler2D uPic; uniform highp sampler2D uFine; uniform vec4 uPx; out vec4 o;
vec3 g(float x, float y) { return open_(texture(uPic, vUv + vec2(x, y)*uPx.xy).rgb); }
void main() {
  vec3 c = g(0., 0.)*4.0 + (g(1., 0.) + g(-1., 0.) + g(0., 1.) + g(0., -1.))*2.0 + g(1., 1.) + g(-1., 1.) + g(1., -1.) + g(-1., -1.);
  o = vec4(squeeze(c/16.0*uPx.w + open_(texture(uFine, vUv).rgb)), 1.0);
}"""

    /** Smooths jagged edges, adds the glow, and develops the film. uPx: 1/size, glow, 1 = cut-out with a clear background. uTint: shade towards the edges, exposure, time, 0. */
    const val LAST_F = HEAD + OPEN + """
in vec2 vUv; uniform highp sampler2D uPic; uniform highp sampler2D uGlow; uniform highp sampler2D uNoise; uniform vec4 uPx; uniform vec4 uTint; out vec4 o;
float lum(vec3 c) { return dot(c, vec3(.3, .59, .11)); }
vec3 smoothed() {
  vec2 p = uPx.xy; vec3 m = texture(uPic, vUv).rgb;
  float a = lum(texture(uPic, vUv + vec2(-.5, -.5)*p).rgb), b = lum(texture(uPic, vUv + vec2(.5, -.5)*p).rgb), c = lum(texture(uPic, vUv + vec2(-.5, .5)*p).rgb), d = lum(texture(uPic, vUv + vec2(.5, .5)*p).rgb), k = lum(m);
  float lo = min(k, min(min(a, b), min(c, d))), hi = max(k, max(max(a, b), max(c, d)));
  if (hi - lo < max(.03, hi*.09)) return m;
  vec2 dir = vec2((c + d) - (a + b), (a + c) - (b + d)); float s = 1.0/(min(abs(dir.x), abs(dir.y)) + max((a + b + c + d)*.03, .008));
  dir = clamp(dir*s, -6.0, 6.0)*p;
  vec3 x = .5*(texture(uPic, vUv + dir*(-1.0/6.0)).rgb + texture(uPic, vUv + dir/6.0).rgb), y = x*.5 + .25*(texture(uPic, vUv - dir*.5).rgb + texture(uPic, vUv + dir*.5).rgb);
  float l = lum(y); return l < lo || l > hi ? x : y;
}
/* Film curve per channel, eased towards brightness only so that strong colours stay strong */
vec3 curve(vec3 x) { return clamp((x*(2.51*x + .03))/(x*(2.43*x + .59) + .14), 0.0, 1.0); }
void main() {
  bool cut = uPx.w > .5; vec4 raw = texture(uPic, vUv); vec3 c = open_(cut ? raw.rgb : smoothed());
  if (uPx.z > 0.0) c += open_(texture(uGlow, vUv).rgb)*uPx.z;
  vec2 v = vUv - .5; float edge = dot(v, v); if (!cut) c *= mix(1.0, .28, smoothstep(.12, .62, edge)*uTint.x);
  c *= uTint.y;
  float l = max(c.r, max(c.g, c.b)) + 1e-5; vec3 kept = c/l*curve(vec3(l)); c = mix(curve(c), kept, .45);
  float g = lum(c); c = mix(vec3(g), c, 1.12); c = clamp(c, 0.0, 1.0);
  c = pow(c, vec3(1.0/2.2)); c = mix(c, c*c*(3.0 - 2.0*c), .22);
  c += (texture(uNoise, gl_FragCoord.xy/128.0 + fract(uTint.z*vec2(7.3, 3.1))).b - .5)*(cut ? 0.0 : .012);
  o = cut ? vec4(c*raw.a, raw.a) : vec4(c, 1.0);
}"""
}
