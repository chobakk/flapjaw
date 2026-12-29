package com.flapjaw.game.stage

/** Everything see-through or flying: light beams, dust, confetti, petals, fireworks, the house curtain, and what the lens does. No shapes are stored: each corner works out its own place from its number. */
object Air {
    private const val HEAD = "#version 300 es\nprecision highp float;\nprecision highp int;\n"
    private const val HASH = """
vec4 hash(float n) { vec4 p = fract(vec4(n)*vec4(.1031, .1030, .0973, .1099) + .137); p += dot(p, p.wzxy + 33.33); return fract((p.xxyz + p.yzzw)*p.zywx); }
const vec3 PAPER[7] = vec3[7](vec3(.88, .06, .03), vec3(.94, .45, .03), vec3(.01, .38, .30), vec3(1., .30, .45), vec3(.36, .68, .90), vec3(.46, .34, .86), vec3(.48, .70, .05));
vec2 corner(int i) { return vec2(i == 1 || i == 2 || i == 4 ? 1.0 : -1.0, i == 2 || i == 4 || i == 5 ? 1.0 : -1.0); }
"""

    /** uBeam: 0 lamp and its radius, 1 where the light lands and its radius, 2 colour and how much of its length it lasts. uEye: eye, time. */
    const val BEAM_V = HEAD + """
uniform mat4 uSee; uniform vec4 uEye; uniform vec4 uBeam[3]; out vec3 vAt;
void main() {
  float x = float(gl_VertexID & 1)*2.0 - 1.0, v = float(gl_VertexID >> 1); vec3 a = uBeam[0].xyz, b = uBeam[1].xyz;
  vec3 side = normalize(cross(b - a, uEye.xyz - (a + b)*.5)); float r = mix(uBeam[0].w, uBeam[1].w, v);
  vAt = vec3(x*r, r, v); gl_Position = uSee*vec4(mix(a, b, v) + side*x*r, 1.0);
}"""
    const val BEAM_F = HEAD + Shaders.OPEN + """
in vec3 vAt; uniform vec4 uEye; uniform vec4 uBeam[3]; uniform highp sampler2D uNoise; out vec4 o;
void main() {
  float u = vAt.x/vAt.y, v = vAt.z, core = max(0.0, 1.0 - u*u); float seed = uBeam[0].x*.13;
  float smoke = texture(uNoise, vec2(u*.10 + seed + uEye.w*.006, v*.45 - uEye.w*.011)).r*.7 + texture(uNoise, vec2(u*.23 - uEye.w*.009, v*1.1 + seed)).g*.6;
  float thick = uBeam[0].w/vAt.y*1.6 + .28;
  o = vec4(squeeze(uBeam[2].rgb*core*core*(.35 + smoke)*thick*smoothstep(0.0, .03, v)*pow(max(0.0, 1.0 - v), uBeam[2].w)), 1.0);
}"""

    /** Dust that lights up inside the key lamp's cone. uBox: half width, top, how much dust, 0; uL as in Shaders. */
    const val DUST_V = HEAD + HASH + """
uniform mat4 uSee; uniform vec4 uL[4]; uniform vec4 uBox; out vec2 vUv; flat out float vK;
void main() {
  vec4 h = hash(float(gl_VertexID/6) + 3.0), g = hash(float(gl_VertexID/6) + 71.0); vec2 q = corner(gl_VertexID%6); float t = uL[0].w;
  vec3 p = vec3((h.x*2.0 - 1.0)*uBox.x, fract(h.y + t*(.006 + .012*g.x))*uBox.y, mix(-4.5, 6.0, pow(h.z, 1.6)));
  p += vec3(sin(t*.31*(.5 + g.y) + g.z*6.3), sin(t*.23 + g.w*6.3)*.6, cos(t*.27 + h.w*6.3))*.45;
  float in_ = smoothstep(uL[3].w - .01, uL[2].w, dot(normalize(p - uL[1].xyz), uL[3].xyz)); vec4 c = uSee*vec4(p, 1.0);
  float near = smoothstep(2.0, 6.5, p.z), r = mix(.014, .034, g.w*g.w) + near*.04; vUv = q;
  vK = (.05 + in_)*uBox.z*(.35 + .65*pow(.5 + .5*sin(t*(.7 + g.x) + g.y*6.3), 2.0))*mix(1.0, .10, near);
  c.xy += q*r*vec2(uSee[0][0], uSee[0][0]/uL[1].w); gl_Position = c;
}"""
    const val DUST_F = HEAD + Shaders.OPEN + """
in vec2 vUv; flat in float vK; uniform vec4 uTone; out vec4 o;
void main() { float d = dot(vUv, vUv); if (d > 1.0) discard; o = vec4(squeeze(uTone.rgb*vK*(1.0 - d)), 1.0); }"""

    /** Paper and petals. uBurst: 0 age, seed, kind (0 paper from two cannons, 1 petals thrown from the seats), 0; 1 half width, height of the picture, depth of the stage, 0. */
    const val BITS_V = HEAD + HASH + """
uniform mat4 uSee; uniform vec4 uBurst[2]; out vec3 vN; out vec2 vUv; flat out vec3 vC;
mat3 spin(vec3 a, float r) { a = normalize(a); float c = cos(r), s = sin(r), k = 1.0 - c; return mat3(c + a.x*a.x*k, a.x*a.y*k + a.z*s, a.x*a.z*k - a.y*s, a.x*a.y*k - a.z*s, c + a.y*a.y*k, a.y*a.z*k + a.x*s, a.x*a.z*k + a.y*s, a.y*a.z*k - a.x*s, c + a.z*a.z*k); }
void main() {
  float n = float(gl_VertexID/6) + uBurst[0].y*311.0; vec4 h = hash(n), g = hash(n + 500.0); bool petal = uBurst[0].z > .5; float side = h.w > .5 ? 1.0 : -1.0;
  float k = petal ? .55 : 1.7, fall = petal ? 5.2 : 1.15 + .9*g.x; float t = max(0.0, uBurst[0].x - (petal ? h.x*1.6 : h.x*.35)); vec3 a, v;
  if (petal) { a = vec3((h.y*2.0 - 1.0)*uBurst[1].x*.8, -.6, 7.5); v = vec3(-a.x*.35 + (g.y - .5)*2.0, 5.6 + g.z*2.6, -4.2 - g.w*2.4); }
  else { a = vec3(side*uBurst[1].x*1.05, .4, .8); v = vec3(-side*(.25 + .95*h.y)*uBurst[1].x*k*1.45, (.62 + .55*h.z)*uBurst[1].y*k, (g.y - .45)*7.0); }
  /* Drag eats the shot, then it sinks; it lies still once it has landed */
  float land = 1.0/k + max(.1, (a.y + v.y/k)/fall), e = min(t, land), w = (1.0 - exp(-k*e))/k;
  vec3 p = a + v*w; p.y -= fall*(e - w); p.y = max(p.y, .02 + .02*h.w); float loose = smoothstep(.2, 1.2, e)*(1.0 - smoothstep(land - .35, land, t));
  p.xz += vec2(sin(e*(2.1 + g.z*1.7) + g.w*6.3), cos(e*1.7 + h.x*6.3))*.22*smoothstep(.2, 1.4, e);
  mat3 r = spin(g.xyz - .5 + vec3(0., 0., .01), e*(petal ? 3.0 : 7.0)*(.6 + h.y) + h.z*6.3); float flat_ = smoothstep(land - .25, land, t);
  vec2 q = corner(gl_VertexID%6); vec2 s = petal ? vec2(.13, .17) : mix(vec2(.075, .13), vec2(.105, .105), step(.6, g.w)); s *= (t > 0.0 ? 1.0 : 0.0)*(1.0 - smoothstep(5.2, 6.6, uBurst[0].x + h.z*.5));
  vec3 u = mix(r*vec3(1., 0., 0.), vec3(cos(h.z*6.3), 0., sin(h.z*6.3)), flat_), f = mix(r*vec3(0., 1., 0.), vec3(-sin(h.z*6.3), .03, cos(h.z*6.3)), flat_);
  p += u*q.x*s.x + f*q.y*s.y; vN = normalize(cross(u, f)); vUv = q*vec2(1.0, petal ? 1.0 : 0.0); vC = petal ? mix(vec3(.75, .01, .03), vec3(1., .16, .26), g.x) : PAPER[int(g.x*6.99)];
  gl_Position = uSee*vec4(p, 1.0);
}"""
    const val BITS_F = HEAD + Shaders.OPEN + """
in vec3 vN; in vec2 vUv; flat in vec3 vC; uniform vec4 uTone; out vec4 o;
void main() {
  if (abs(vUv.y) > 0.0 && dot(vUv, vUv)*(1.0 + .5*vUv.y) > 1.0) discard;
  vec3 N = normalize(vN), L = normalize(vec3(-.35, .62, .7)); float d = abs(dot(N, L)), s = pow(abs(dot(N, normalize(L + vec3(0., .1, 1.)))), 30.0);
  o = vec4(squeeze(vC*(uTone.rgb*(.12 + d*.85) + .10) + uTone.rgb*s*1.3), 1.0);
}"""

    /** Fireworks and glints. uBurst: 0 age, seed, kind (0 rockets, 1 cameras flashing here and there, 2 all at once), 0; 1 half width, height, 0, 0. Each of the 8 rockets owns 56 sparks. */
    const val SPARK_V = HEAD + HASH + """
uniform mat4 uSee; uniform vec4 uBurst[2]; out vec2 vUv; flat out vec3 vC; flat out float vStar;
const float PER = 56.0;
vec3 where(vec4 h, vec4 g, vec3 c, float t) { float z = h.x*2.0 - 1.0, a = h.y*6.283; vec3 d = vec3(sqrt(1.0 - z*z)*vec2(cos(a), sin(a)), z); float v = (g.x > .5 ? 1.0 : .72 + .28*h.z)*(5.2 + 2.6*g.y); return c + d*v*(1.0 - exp(-2.1*t))/2.1 - vec3(0., .75*t*t, 0.); }
void main() {
  float n = float(gl_VertexID/6); vec2 q = corner(gl_VertexID%6); vUv = q; vStar = uBurst[0].z;
  if (uBurst[0].z > .5) { /* cameras in the dark of the stalls */
    vec4 h = hash(n + uBurst[0].y*97.0); float t = uBurst[0].x - h.x*(uBurst[0].z > 1.5 ? .15 : 2.4), k = t > 0.0 ? exp(-t*15.0) : 0.0; vec4 c = uSee*vec4((h.y*2.0 - 1.0)*uBurst[1].x*.72, .10 + h.z*.7, 5.0 + h.w*2.0, 1.0);
    c.xy += q*k*(.5 + h.w*.6)*vec2(uSee[0][0], uSee[1][1]); vC = vec3(5.0, 5.4, 6.5)*k; gl_Position = c; return; }
  float shell = floor(n/PER), i = n - shell*PER; vec4 s = hash(shell + uBurst[0].y*53.0), h = hash(n + uBurst[0].y*911.0); float at = shell*.42 + s.x*.18, t = uBurst[0].x - at;
  vec3 c = vec3((s.y*2.0 - 1.0)*uBurst[1].x*.72, uBurst[1].y*mix(.62, .96, s.z), -5.0 + s.w); vec3 p, b; float k, r = .042;
  if (t < 0.0 || t > 2.4) { p = b = c; k = 0.0; r = 0.0; }
  else if (t < .5) { float e = t/.5; float lag = i/PER*.32; vec3 from = vec3(c.x*.7, 0.0, c.z); p = mix(from, c, 1.0 - pow(1.0 - max(0.0, e - lag), 2.0)); b = p - vec3(0., .16, 0.); k = (1.0 - i/PER)*.7*(1.0 - smoothstep(.85, 1.0, e)); r = .022; }
  else { float e = t - .5; p = where(h, s, c, e); b = where(h, s, c, max(0.0, e - .055 - .05*exp(-e*2.0))); k = exp(-e*1.5)*1.9*(1.0 - smoothstep(1.2, 1.9, e))*(e > .7 ? .35 + 1.3*step(.45, fract(h.w*7.0 + e*9.0)) : 1.0) + 4.0*exp(-e*22.0); }
  vec4 A = uSee*vec4(p, 1.0), B = uSee*vec4(b, 1.0); vec2 asp = vec2(uSee[1][1]/uSee[0][0], 1.0), d = (A.xy/A.w - B.xy/B.w)*asp; d = dot(d, d) > 1e-10 ? normalize(d) : vec2(0., 1.); vec2 o = vec2(-d.y, d.x);
  vec4 c4 = q.y > 0.0 ? A : B; c4.xy += (o*q.x + d*q.y)*r*uSee[1][1]/asp; gl_Position = c4;
  vC = (mix(PAPER[int(s.w*6.99)], vec3(1., .62, .22), t < .5 || h.w > .82 ? .8 : 0.0)*2.6 + .06)*k;
}"""
    const val SPARK_F = HEAD + Shaders.OPEN + """
in vec2 vUv; flat in vec3 vC; flat in float vStar; out vec4 o;
void main() {
  float d = dot(vUv, vUv), k = max(0.0, 1.0 - d);
  if (vStar > .5) { vec2 a = abs(vUv); k = k*k*(exp(-d*26.0)*2.0 + .5*exp(-a.x*22.0 - a.y*2.0) + .5*exp(-a.y*22.0 - a.x*2.0)); } else k = max(0.0, 1.0 - abs(vUv.x))*1.2;
  o = vec4(squeeze(vC*k), 1.0);
}"""

    /**
     * The house curtain, two halves of 104 x 14 squares straight in front of the lens. uCloth: 0 how far open the rail is, how far the hem is, how fast it runs, time;
     * 1 picture's width by height, 0..; 2 colour of the light.
     */
    const val CLOTH_V = HEAD + """
uniform vec4 uCloth[3]; out vec3 vN; out vec4 vAt; out float vDeep;
const vec2 GRID = vec2(104.0, 14.0);
vec3 cloth(vec2 g, float side) {
  float v = g.y, asp = uCloth[1].x, folds = floor(2.0 + asp*7.0), t = uCloth[0].w; float open = mix(uCloth[0].x, uCloth[0].y, v*v), w = asp*1.12*(1.0 - open) + .10*asp;
  float a = g.x*folds*6.2832, live = sin(t*.9 + g.x*5.0 + v*2.0)*.12;
  float x = -asp*1.14 + g.x*w; x += sin(a*2.0 + 1.0)*.012*(1.0 + open);
  float deep = .055 + .10*open + .012*v; float z = (sin(a + live + v*.5) + .35*sin(a*2.0 + 1.3 + g.x*9.0))*deep + .02*sin(g.x*3.0 + v*4.0 + t*.7)*v;
  return vec3((x + uCloth[0].z*.05*v*v*v)*-side, 1.10 - v*(2.24 - .10*abs(uCloth[0].z)*sin(g.x*3.1)), z);
}
void main() {
  int half_ = int(GRID.x*GRID.y)*6; float side = gl_VertexID >= half_ ? 1.0 : -1.0; int n = gl_VertexID%half_, c = n%6, s = n/6; vec2 q = vec2(c == 1 || c == 2 || c == 4 ? 1.0 : 0.0, c == 2 || c == 4 || c == 5 ? 1.0 : 0.0);
  vec2 g = (vec2(float(s%int(GRID.x)), float(s/int(GRID.x))) + q)/GRID; vec3 p = cloth(g, side), dx = cloth(g + vec2(.003, 0.), side) - p, dy = cloth(g + vec2(0., .02), side) - p;
  vN = normalize(cross(dx, dy)*side); if (vN.z < 0.0) vN = -vN; vAt = vec4(g, p.x, p.y); vDeep = smoothstep(-1.0, .9, p.z/(.07 + .10*mix(uCloth[0].x, uCloth[0].y, g.y*g.y))); float w = 1.0 - p.z*.55; gl_Position = vec4(p.x/uCloth[1].x, p.y, -p.z*.5 + g.x*.02*side, w);
}"""
    const val CLOTH_F = HEAD + Shaders.OPEN + """
in vec3 vN; in vec4 vAt; in float vDeep; uniform vec4 uCloth[3]; uniform highp sampler2D uNoise; out vec4 o;
void main() {
  vec3 N = normalize(vN); vec4 n = texture(uNoise, vec2(vAt.x*3.0, vAt.y*1.4)), m = texture(uNoise, vec2(vAt.x*17.0, vAt.y*9.0)); N = normalize(N + (m.rgb - .5)*.22);
  vec3 red = mix(vec3(.15, .002, .010), vec3(.24, .005, .012), n.r); vec2 d = (vAt.zw - vec2(0., .12))*vec2(1.0/max(.75, uCloth[1].x*.9), .78); float spot = smoothstep(1.05, .05, length(d));
  vec3 L = normalize(vec3(-vAt.z*.45 - .25, .75 - vAt.w*.35, .85)); float nl = max(0.0, dot(N, L)), edge = 1.0 - N.z;
  vec3 light = uCloth[2].rgb*(.07 + spot*1.2)*(.16 + .84*vDeep); vec3 c = red*light*(nl*1.7 + .10) + vec3(1., .13, .10)*light*edge*edge*(.18 + .30*m.a)*(.3 + nl);
  /* Two bands of gold braid and a fringe */
  float hem = vAt.y; float gold = smoothstep(.862, .868, hem)*smoothstep(.893, .887, hem) + smoothstep(.925, .931, hem), rope = .55 + .45*sin(vAt.x*900.0 + (hem < .92 ? hem*700.0 : 0.0));
  vec3 brass = vec3(1.0, .52, .12)*light*(.10 + nl*1.25*rope) + vec3(1.0, .75, .35)*light*pow(max(0.0, dot(N, normalize(L + vec3(0., 0., 1.)))), 18.0)*rope*.7; c = mix(c, brass, clamp(gold, 0.0, 1.0));
  o = vec4(squeeze(c*smoothstep(1.35, .9, abs(vAt.w))), 1.0);
}"""

    private const val FOCUS = "float away(float d) { return uFocus.x/(uFocus.y - (d*2.0 - 1.0)); } float soft(float d) { return clamp((away(d) - uFocus.z)*abs(uFocus.w), 0.0, 1.0); }\n"
    /** Focus, for the last pass and this one. uFocus: x and y turn depth into distance, z from where on things are soft, w how quickly. */
    const val SOFT = "uniform highp sampler2D uDeep; uniform vec4 uFocus;\n" + FOCUS
    /** Only what is out of focus, blurred: sharp neighbours don't bleed into it. uPx: 1/size of the source, radius, 1 = second round, over the first one's picture. */
    const val FAR_F = HEAD + Shaders.OPEN + SOFT + """
in vec2 vUv; uniform highp sampler2D uPic; uniform vec4 uPx; out vec4 o;
void main() {
  vec3 s = vec3(0.0); float k = 0.0;
  for (int i = 0; i < 12; i++) { float r = sqrt((float(i) + .5)/12.0), a = float(i)*2.39996; vec2 q = vUv + vec2(cos(a), sin(a))*r*uPx.z*uPx.xy; float w = soft(texture(uDeep, q).r) + .004; vec3 c = open_(texture(uPic, q).rgb); w *= 1.0 + min(3.0, max(c.r, max(c.g, c.b))); s += c*w; k += w; }
  o = vec4(squeeze(s/k), 1.0);
}"""
}
