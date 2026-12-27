// Vlastní 3D mapa lobby SquareStaru (WebGL2) – bez BlueMapu.
// Data: /api/lobby3d.json (bloky + modely z pluginu), /api/blocks.png + .json (textury bloků z Minecraftu).
// „Lehké shadery“: slunce se stíny (shadow map + PCF), stínování rohů (AO), mlha, záře svítících bloků, tónování barev.
import { MODELS } from "./models3d.js";
import { pixelHead } from "./util.js";
import { SKIN } from "./skin.js";

const SUN = norm([0.45, 0.8, 0.3]);
function norm(v) { const l = Math.hypot(v[0], v[1], v[2]); return [v[0] / l, v[1] / l, v[2] / l]; }

// ---------- matice ----------
const M4 = {
  persp(f, a, n, fa) { const t = 1 / Math.tan(f / 2); return [t / a, 0, 0, 0, 0, t, 0, 0, 0, 0, (fa + n) / (n - fa), -1, 0, 0, 2 * fa * n / (n - fa), 0]; },
  ortho(l, r, b, t, n, f) { return [2 / (r - l), 0, 0, 0, 0, 2 / (t - b), 0, 0, 0, 0, -2 / (f - n), 0, -(r + l) / (r - l), -(t + b) / (t - b), -(f + n) / (f - n), 1]; },
  look(e, c, u) {
    const z = norm([e[0] - c[0], e[1] - c[1], e[2] - c[2]]), x = norm(cross(u, z)), y = cross(z, x);
    return [x[0], y[0], z[0], 0, x[1], y[1], z[1], 0, x[2], y[2], z[2], 0, -dot(x, e), -dot(y, e), -dot(z, e), 1];
  },
  mul(a, b) { const o = new Array(16); for (let i = 0; i < 4; i++) for (let j = 0; j < 4; j++) { let s = 0; for (let k = 0; k < 4; k++) s += a[k * 4 + j] * b[i * 4 + k]; o[i * 4 + j] = s; } return o; },
};
function cross(a, b) { return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]; }
function dot(a, b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
function qrot(q, p) {   // otočení bodu kvaternionem [x,y,z,w]
  const [x, y, z, w] = q, ix = w * p[0] + y * p[2] - z * p[1], iy = w * p[1] + z * p[0] - x * p[2], iz = w * p[2] + x * p[1] - y * p[0], iw = -x * p[0] - y * p[1] - z * p[2];
  return [ix * w + iw * -x + iy * -z - iz * -y, iy * w + iw * -y + iz * -x - ix * -z, iz * w + iw * -z + ix * -y - iy * -x];
}
function eulerDeg(p, r) {   // Minecraft display rotation (X, Y, Z ve stupních)
  const [a, b, c] = r.map((v) => v * Math.PI / 180);
  let [x, y, z] = p;
  [y, z] = [y * Math.cos(a) - z * Math.sin(a), y * Math.sin(a) + z * Math.cos(a)];
  [x, z] = [x * Math.cos(b) + z * Math.sin(b), -x * Math.sin(b) + z * Math.cos(b)];
  [x, y] = [x * Math.cos(c) - y * Math.sin(c), x * Math.sin(c) + y * Math.cos(c)];
  return [x, y, z];
}

// ---------- shadery ----------
const VS = `#version 300 es
in vec3 p; in vec3 n; in vec2 uv; in vec4 c; in float e;
uniform mat4 vp, lvp, model; out vec3 vN; out vec2 vUv; out vec4 vC; out float vE; out vec4 vL; out vec3 vP;
void main(){ vec4 w=model*vec4(p,1.); vN=mat3(model)*n; vUv=uv; vC=c; vE=e; vP=w.xyz; vL=lvp*w; gl_Position=vp*w; }`;
const FS = `#version 300 es
precision highp float; precision highp sampler2DShadow;
in vec3 vN; in vec2 vUv; in vec4 vC; in float vE; in vec4 vL; in vec3 vP;
uniform sampler2D tex; uniform sampler2DShadow sh; uniform vec3 sun, cam, fogC; uniform float alphaPass, texOn, time, noFog, lit;
out vec4 o;
float shadow(){ vec3 s=vL.xyz/vL.w*.5+.5; if(s.x<0.||s.x>1.||s.y<0.||s.y>1.) return 1.; float r=0.; vec2 t=vec2(1./2048.);
  for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++) r+=texture(sh,vec3(s.xy+vec2(i,j)*t*1.2,s.z-.0012)); return r/9.; }
void main(){
  vec4 t = texOn>.5 ? texture(tex,vUv) : vec4(1.);
  if(alphaPass<.5 && t.a<.5) discard;
  vec3 base = t.rgb*vC.rgb;
  float nd = max(dot(normalize(vN),sun),0.);
  float sd = shadow();
  vec3 N = normalize(vN);
  float hemi = N.y*.5+.5;                                // obloha shora, odraz Marsu zdola
  vec3 amb = mix(vec3(.30,.20,.22), vec3(.52,.50,.66), hemi);
  vec3 light = amb + vec3(1.15,.98,.80)*nd*mix(.5,1.,sd);
  light = max(light, vec3(lit));                         // parkour a další stavby jsou vždy osvětlené
  vec3 V = normalize(cam-vP);
  float rim = pow(1.-max(dot(N,V),0.),3.)*.18;           // jemný obrys proti obloze
  float spec = pow(max(dot(reflect(-sun,N),V),0.),24.)*.25*sd;
  vec3 col = base*light*vC.a + rim*vec3(1.,.6,.45) + spec;
  col += base*vE*2.2;                                   // svítící bloky
  float d = length(vP-cam);
  float f = noFog>.5 ? 0. : clamp((d-80.)/220.,0.,1.);
  col = mix(col, fogC, f*f*.9);
  col = col*1.08; col = (col*(2.51*col+.03))/(col*(2.43*col+.59)+.14);   // ACES tónování
  col = mix(vec3(dot(col,vec3(.299,.587,.114))), col, 1.18);
  col = pow(col, vec3(.95,.97,1.02));                   // teplejší barvy
  o = vec4(col, alphaPass>.5 ? .52*t.a : 1.);
}`;
const SVS = `#version 300 es
in vec3 p; uniform mat4 lvp; void main(){ gl_Position=lvp*vec4(p,1.); }`;
const SFS = `#version 300 es
precision mediump float; out vec4 o; void main(){ o=vec4(1.); }`;

function prog(gl, vs, fs) {
  const mk = (t, s) => { const x = gl.createShader(t); gl.shaderSource(x, s); gl.compileShader(x); if (!gl.getShaderParameter(x, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(x)); return x; };
  const p = gl.createProgram(); gl.attachShader(p, mk(gl.VERTEX_SHADER, vs)); gl.attachShader(p, mk(gl.FRAGMENT_SHADER, fs)); gl.linkProgram(p);
  if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(p));
  return p;
}

// ---------- stavba sítě ----------
// vrchol: p(3) n(3) uv(2) c(4) e(1) = 13 floatů
const FACES = [
  { n: [0, 1, 0], v: [[0, 1, 0], [0, 1, 1], [1, 1, 1], [1, 1, 0]], t: 0, s: 1 },
  { n: [0, -1, 0], v: [[0, 0, 1], [0, 0, 0], [1, 0, 0], [1, 0, 1]], t: 2, s: .55 },
  { n: [0, 0, -1], v: [[1, 1, 0], [1, 0, 0], [0, 0, 0], [0, 1, 0]], t: 1, s: .8 },
  { n: [0, 0, 1], v: [[0, 1, 1], [0, 0, 1], [1, 0, 1], [1, 1, 1]], t: 1, s: .8 },
  { n: [-1, 0, 0], v: [[0, 1, 0], [0, 0, 0], [0, 0, 1], [0, 1, 1]], t: 1, s: .7 },
  { n: [1, 0, 0], v: [[1, 1, 1], [1, 0, 1], [1, 0, 0], [1, 1, 0]], t: 1, s: .7 },
];
const UVS = [[0, 0], [0, 1], [1, 1], [1, 0]];

async function gunzip(b64) {
  const bin = Uint8Array.from(atob(b64), (c) => c.charCodeAt(0));
  const ds = new Response(new Blob([bin]).stream().pipeThrough(new DecompressionStream("gzip")));
  return new Uint8Array(await ds.arrayBuffer());
}
function hex(c) { const n = parseInt((c || "#888888").slice(1), 16); return [(n >> 16 & 255) / 255, (n >> 8 & 255) / 255, (n & 255) / 255]; }

async function buildWorld(data, blocks) {
  const raw = await gunzip(data.blocks), R = data.r, y0 = data.y0;
  const pal = data.palette, N = raw.length / 7, grid = new Map();
  const key = (x, y, z) => (x * 512 + y) * 512 + z;
  const list = [];
  for (let i = 0; i < N; i++) {
    const o = i * 7, x = raw[o] | raw[o + 1] << 8, y = raw[o + 2], z = raw[o + 3] | raw[o + 4] << 8, pi = raw[o + 5] | raw[o + 6] << 8;
    grid.set(key(x, y, z), pi); list.push(x, y, z, pi);
  }
  const solid = (x, y, z) => { const pi = grid.get(key(x, y, z)); if (pi === undefined) return false; const p = pal[pi]; return p.s === "c" && !p.t; };
  const W = blocks.w, H = blocks.h, B = blocks.b;
  const opaque = [], trans = [], shadowP = [];
  for (let i = 0; i < list.length; i += 4) {
    const bx = list[i], by = list[i + 1], bz = list[i + 2], p = pal[list[i + 3]];
    const wx = bx - R, wy = by + y0, wz = bz - R;
    const tl = B[p.n], tint = tl ? [1, 1, 1] : hex(p.c), em = p.e ? p.e / 15 : 0;
    const out = p.a ? trans : opaque;
    const tileUV = (t, u, v) => { if (!tl) return [0, 0]; const id = tl[t]; return [((id % W) + u) / W, (Math.floor(id / W) + v) / H]; };
    if (p.s === "x") {   // rostliny, pochodně: dva zkřížené čtverce
      for (const [a, b] of [[[0, 0], [1, 1]], [[1, 0], [0, 1]]]) for (const flip of [0, 1]) {
        const vs = [[a[0], 1, a[1]], [a[0], 0, a[1]], [b[0], 0, b[1]], [b[0], 1, b[1]]]; if (flip) vs.reverse();
        const uvs = flip ? [...UVS].reverse() : UVS;
        const idx = [0, 1, 2, 0, 2, 3];
        for (const k of idx) { const v = vs[k], uv = tileUV(1, uvs[k][0], uvs[k][1]); out.push(wx + v[0], wy + v[1], wz + v[2], 0, 1, 0, uv[0], uv[1], tint[0], tint[1], tint[2], 1, em); }
      }
      continue;
    }
    // tvar bloku -> seznam krabic [x0,y0,z0,x1,y1,z1]
    const sh = p.s, T = 1 / 16;
    let boxes = [[0, 0, 0, 1, 1, 1]];
    if (sh === "sb") boxes = [[0, 0, 0, 1, .5, 1]]; else if (sh === "st") boxes = [[0, .5, 0, 1, 1, 1]];
    else if (sh === "f") boxes = [[0, 0, 0, 1, T, 1]]; else if (sh === "l") boxes = [[0, 0, 0, 1, 2 * T, 1]];
    else if (sh === "t") boxes = [[.4, 0, .4, .6, 1, .6]];
    else if (sh === "tb") boxes = [[0, 0, 0, 1, 3 * T, 1]]; else if (sh === "tt") boxes = [[0, 13 * T, 0, 1, 1, 1]];
    else if (sh && sh[0] === "w") {   // žebřík, liána, cedule na zdi, otevřený poklop: tenká deska na opačné straně, než kam míří
      const f = sh[1]; boxes = [f === "n" ? [0, 0, 1 - 2 * T, 1, 1, 1] : f === "s" ? [0, 0, 0, 1, 1, 2 * T] : f === "e" ? [0, 0, 0, 2 * T, 1, 1] : [1 - 2 * T, 0, 0, 1, 1, 1]];
    } else if (sh && sh[0] === "s" && sh.length === 3) {   // schody: deska + vyšší polovina na straně, kam míří
      const f = sh[1], top = sh[2] === "t", base = top ? [0, .5, 0, 1, 1, 1] : [0, 0, 0, 1, .5, 1];
      const y0b = top ? 0 : .5, y1b = top ? .5 : 1;
      const half = f === "n" ? [0, y0b, 0, 1, y1b, .5] : f === "s" ? [0, y0b, .5, 1, y1b, 1] : f === "e" ? [.5, y0b, 0, 1, y1b, 1] : [0, y0b, 0, .5, y1b, 1];
      boxes = [base, half];
    }
    for (const [x0, h0, z0, x1, h1, z1] of boxes) for (let f = 0; f < 6; f++) {
      const F = FACES[f], nx = bx + F.n[0], ny = by + F.n[1], nz = bz + F.n[2];
      const touches = (f === 0 && h1 === 1) || (f === 1 && h0 === 0) || (f === 2 && z0 === 0) || (f === 3 && z1 === 1) || (f === 4 && x0 === 0) || (f === 5 && x1 === 1);
      if (touches && solid(nx, ny, nz)) continue;
      if (p.a) { const q = grid.get(key(nx, ny, nz)); if (q !== undefined && pal[q].n === p.n) continue; }   // sklo vedle skla
      const verts = F.v.map((v) => [x0 + (x1 - x0) * v[0], h0 + (h1 - h0) * v[1], z0 + (z1 - z0) * v[2]]);
      const full = sh === "c" || !sh;
      const ao = F.v.map((v) => {
        if (!full) return 1;
        const d = [v[0] * 2 - 1, v[1] * 2 - 1, v[2] * 2 - 1];
        const ax = F.n.map((q, k) => (q === 0 ? d[k] : 0));
        const ox = bx + F.n[0], oy = by + F.n[1], oz = bz + F.n[2];
        const s1 = ax[0] ? solid(ox + ax[0], oy, oz) : ax[1] ? solid(ox, oy + ax[1], oz) : solid(ox, oy, oz + ax[2]);
        const s2 = ax[2] && ax[0] ? solid(ox, oy, oz + ax[2]) : ax[1] && ax[0] ? solid(ox, oy + ax[1], oz) : ax[1] ? solid(ox, oy, oz + ax[2]) : false;
        const c3 = solid(ox + ax[0], oy + ax[1], oz + ax[2]);
        return 1 - (s1 + s2 + (s1 && s2 ? 1 : c3)) * .17;
      });
      // UV podle polohy na bloku (deska, schod) – textura se nedeformuje
      const uvOf = (v) => f < 2 ? [v[0], v[2]] : f < 4 ? [f === 2 ? 1 - v[0] : v[0], 1 - v[1]] : [f === 4 ? v[2] : 1 - v[2], 1 - v[1]];
      for (const k of (ao[0] + ao[2] > ao[1] + ao[3] ? [0, 1, 2, 0, 2, 3] : [1, 2, 3, 1, 3, 0])) {
        const v = verts[k], [uu, vv] = uvOf(v), uv = tileUV(F.t, uu, vv);
        out.push(wx + v[0], wy + v[1], wz + v[2], F.n[0], F.n[1], F.n[2], uv[0], uv[1], tint[0] * F.s, tint[1] * F.s, tint[2] * F.s, ao[k], em);
        if (!p.a) shadowP.push(wx + v[0], wy + v[1], wz + v[2]);
      }
    }
  }
  return { opaque: new Float32Array(opaque), trans: new Float32Array(trans), shadow: new Float32Array(shadowP), R, y0, floor: data.floor,
    solidAt: (x, y, z) => solid(Math.floor(x) + R, Math.floor(y) - y0, Math.floor(z) + R),
    anyAt: (x, y, z) => grid.has(key(Math.floor(x) + R, Math.floor(y) - y0, Math.floor(z) + R)) };
}

/** jeden model (ItemDisplay / BlockDisplay) -> trojúhelníky; local = bez pozice entity (pro raketu, která letí) */
function modelTris(m, blocks, out, sp, local) {
  const t = m.t, T = t.slice(0, 3), L = t.slice(3, 7), S = t.slice(7, 10), Rr = t.slice(10, 14);
  const yaw = (m.bb || local ? 0 : -m.yaw) * Math.PI / 180, lift = m.sky ? 95 : 0;
  const place = (q) => {
    let v = qrot(Rr, q); v = [v[0] * S[0], v[1] * S[1], v[2] * S[2]]; v = qrot(L, v); v = [v[0] + T[0], v[1] + T[1], v[2] + T[2]];
    if (local) return v;
    const c = Math.cos(yaw), s = Math.sin(yaw); return [m.x + v[0] * c + v[2] * s, m.y + lift + v[1], m.z - v[0] * s + v[2] * c];
  };
  if (m.k === "i") {
    const key = m.m.replace("squarestar:", ""), md = MODELS[key];
    if (!md) { for (const F of FACES) for (const k of [0, 1, 2, 0, 2, 3]) { const v = F.v[k], p = place([(v[0] - .5) * .3, (v[1] - .5) * .3, (v[2] - .5) * .3]); out.push(...p, ...F.n, 0, 0, 1, .85, .35, 1, .6); } return; }
    const fx = md.f || [0, 0, 0, 0, 0, 0, 1, 1, 1], q = md.q, none = !!m.rocket;   // raketa má transform NONE (bez display.fixed a bez otočení)
    for (let i = 0; i < q.length; i += 13) {
      const pts = [];
      for (let j = 0; j < 4; j++) {
        let v = [(q[i + j * 3] - 8) / 16, (q[i + j * 3 + 1] - 8) / 16, (q[i + j * 3 + 2] - 8) / 16];
        if (!none) { v = [v[0] * fx[6], v[1] * fx[7], v[2] * fx[8]]; v = eulerDeg(v, fx.slice(3, 6)); v = [v[0] + fx[0] / 16, v[1] + fx[1] / 16, v[2] + fx[2] / 16]; v = [-v[0], v[1], -v[2]]; }
        pts.push(place(v));
      }
      const col = q[i + 12], r = (col >> 16 & 255) / 255, g = (col >> 8 & 255) / 255, b = (col & 255) / 255;
      const n = norm(cross([pts[1][0] - pts[0][0], pts[1][1] - pts[0][1], pts[1][2] - pts[0][2]], [pts[2][0] - pts[0][0], pts[2][1] - pts[0][1], pts[2][2] - pts[0][2]]));
      for (const k of [0, 1, 2, 0, 2, 3]) { out.push(...pts[k], n[0], n[1], n[2], 0, 0, r, g, b, 1, key.includes("star") || m.sky ? .35 : 0); if (sp && !m.sky) sp.push(...pts[k]); }
    }
  } else {
    const tl = blocks.b[m.m], W = blocks.w, H = blocks.h, em = /fire|lantern|glow|lamp|sea_lantern|shroom/.test(m.m) ? 1 : 0;
    if (/fire$/.test(m.m)) {   // oheň = dva zkřížené plameny (jako ve hře)
      const id = tl ? tl[1] : 0, uv = (u, v) => [tl ? ((id % W) + u) / W : 0, tl ? (Math.floor(id / W) + v) / H : 0];
      for (const [a, b] of [[[0, 0], [1, 1]], [[1, 0], [0, 1]], [[.5, 0], [.5, 1]], [[0, .5], [1, .5]]]) {
        const vs = [[a[0], 1, a[1]], [a[0], 0, a[1]], [b[0], 0, b[1]], [b[0], 1, b[1]]].map(place), us = [[0, 0], [0, 1], [1, 1], [1, 0]];
        for (const k of [0, 1, 2, 0, 2, 3]) out.push(...vs[k], 0, 1, 0, ...uv(...us[k]), 1, 1, 1, 1, 1);
      }
      return;
    }
    for (const F of FACES) for (const k of [0, 1, 2, 0, 2, 3]) {
      const v = F.v[k], p = place(v), id = tl ? tl[F.t] : 0;
      out.push(...p, ...F.n, tl ? ((id % W) + UVS[k][0]) / W : 0, tl ? (Math.floor(id / W) + UVS[k][1]) / H : 0, F.s, F.s, F.s, 1, em);
      if (sp) sp.push(...p);
    }
  }
}

/** UFO z Ufo.java: vrstvený talíř, kabina, světla (krabice s texturou bloku, otočené kolem Y) */
function ufoBox(out, blocks, mat, sx, sy, sz, rotY, oy, ox = 0, oz = 0, em = 0) {
  const tl = blocks.b[mat], W = blocks.w, H = blocks.h, c = Math.cos(rotY), s = Math.sin(rotY);
  for (const F of FACES) for (const k of [0, 1, 2, 0, 2, 3]) {
    const v = F.v[k], lx = (v[0] - .5) * sx, lz = (v[2] - .5) * sz, id = tl ? tl[F.t] : 0;
    const n = [F.n[0] * c + F.n[2] * s, F.n[1], -F.n[0] * s + F.n[2] * c];
    out.push(ox + lx * c + lz * s, oy + (v[1] - .5) * sy, oz - lx * s + lz * c, ...n, tl ? ((id % W) + UVS[k][0]) / W : 0, tl ? (Math.floor(id / W) + UVS[k][1]) / H : 0, F.s, F.s, F.s, 1, em);
  }
}
function ufoMesh(blocks) {
  const body = [], lights = [], q = Math.PI / 4;
  for (const [m, w, h, y] of [["light_gray_concrete", 7.2, .3, 0], ["white_concrete", 5.8, .5, .38], ["gray_concrete", 5.2, .45, -.38], ["black_concrete", 3.4, .4, -.75], ["light_gray_concrete", 3, .35, .85]])
    for (let k = 0; k < 2; k++) ufoBox(body, blocks, m, w, h, w, k * q, y);
  ufoBox(body, blocks, "lime_concrete", 1, .8, 1, 0, 1.3, 0, 0, 1);
  ufoBox(body, blocks, "white_concrete", 1.2, .3, 1.2, q, 1.95);
  ufoBox(body, blocks, "end_rod", .15, 1, .15, 0, 2.5, 0, 0, 1);
  ufoBox(body, blocks, "sea_lantern", 2, .3, 2, q, -1.05, 0, 0, 1);
  const glass = []; ufoBox(glass, blocks, "lime_stained_glass", 2.6, 1.2, 2.6, q / 2, 1.3);
  const lm = ["redstone_block", "sea_lantern", "glowstone", "emerald_block"];
  for (let i = 0; i < 12; i++) { const a = i * Math.PI / 6; ufoBox(lights, blocks, lm[i % 4], .5, .5, .5, 0, .05, Math.cos(a) * 3.55, Math.sin(a) * 3.55, 1); }
  return { body: new Float32Array(body), glass: new Float32Array(glass), lights: new Float32Array(lights) };
}

// ---------- postava se skinem (64×64): hlava, tělo, ruce, nohy + vrchní vrstva ----------
const PARTS = [   // [velikost x,y,z v px, uv x,y, kloub (pivot) x,y,z v px od chodidel, odsazení boxu od kloubu, vrstva uv]
  { s: [8, 8, 8], uv: [0, 0], o: [32, 0], j: [0, 24, 0], b: [-4, 0, -4], n: "head" },
  { s: [8, 12, 4], uv: [16, 16], o: [16, 32], j: [0, 12, 0], b: [-4, 0, -2], n: "body" },
  { s: [4, 12, 4], uv: [40, 16], o: [40, 32], j: [-6, 24, 0], b: [-2, -12, -2], n: "rarm" },
  { s: [4, 12, 4], uv: [32, 48], o: [48, 48], j: [6, 24, 0], b: [-2, -12, -2], n: "larm" },
  { s: [4, 12, 4], uv: [0, 16], o: [0, 32], j: [-2, 12, 0], b: [-2, -12, -2], n: "rleg" },
  { s: [4, 12, 4], uv: [16, 48], o: [0, 48], j: [2, 12, 0], b: [-2, -12, -2], n: "lleg" },
];
/** krabice se skinem: [x0,y0,z0] velikost (px), uv rozložení jako v Minecraftu */
function skinBox(out, part, inflate, uvo, tint) {
  const [w, h, d] = part.s, [u, v] = uvo, k = 1 / 16, f = inflate;
  const x0 = (part.b[0] - f) * k, y0 = (part.b[1] - f) * k, z0 = (part.b[2] - f) * k, x1 = x0 + (w + 2 * f) * k, y1 = y0 + (h + 2 * f) * k, z1 = z0 + (d + 2 * f) * k;
  const U = (px, py) => [px / 64, py / 64];
  // stěny: [normála, 4 rohy, uv obdélník]  (předek = -z jako u hráče v Minecraftu otočeného k nám)
  const faces = [
    [[0, 0, 1], [[x1, y1, z1], [x1, y0, z1], [x0, y0, z1], [x0, y1, z1]], [u + d, v + d, w, h]],          // předek (obličej)
    [[0, 0, -1], [[x0, y1, z0], [x0, y0, z0], [x1, y0, z0], [x1, y1, z0]], [u + 2 * d + w, v + d, w, h]],   // záda
    [[1, 0, 0], [[x1, y1, z0], [x1, y0, z0], [x1, y0, z1], [x1, y1, z1]], [u, v + d, d, h]],                 // pravý bok (z pohledu postavy levý)
    [[-1, 0, 0], [[x0, y1, z1], [x0, y0, z1], [x0, y0, z0], [x0, y1, z0]], [u + d + w, v + d, d, h]],
    [[0, 1, 0], [[x1, y1, z0], [x1, y1, z1], [x0, y1, z1], [x0, y1, z0]], [u + d, v, w, d]],                 // vršek
    [[0, -1, 0], [[x1, y0, z1], [x1, y0, z0], [x0, y0, z0], [x0, y0, z1]], [u + d + w, v, w, d]],
  ];
  for (const [n, c, r] of faces) {
    const uv = [U(r[0], r[1]), U(r[0], r[1] + r[3]), U(r[0] + r[2], r[1] + r[3]), U(r[0] + r[2], r[1])];
    for (const i of [0, 1, 2, 0, 2, 3]) out.push(...c[i], ...n, ...uv[i], ...(tint || [1, 1, 1]), 1, 0);
  }
}
function steveCanvas() {
  const c = document.createElement("canvas"); c.width = c.height = 64; const x = c.getContext("2d"), im = x.createImageData(64, 64);
  SKIN.forEach((v, i) => { if (v == null) return; im.data[i * 4] = v >> 16 & 255; im.data[i * 4 + 1] = v >> 8 & 255; im.data[i * 4 + 2] = v & 255; im.data[i * 4 + 3] = 255; });
  x.putImageData(im, 0, 0); return c;
}

// ---------- nápisy (TextDisplay) do textury ----------
function textCanvas(segs, shadow, bg) {
  const lines = [[]]; for (const s of segs) { const parts = s.t.split("\n"); parts.forEach((p, i) => { if (i) lines.push([]); if (p) lines[lines.length - 1].push({ ...s, t: p }); }); }
  const PX = 4, LH = 11 * PX, c = document.createElement("canvas"), x = c.getContext("2d");
  const font = (b) => `${b ? "bold " : ""}${8 * PX}px MC, "MC Ten", monospace`;
  let W = 0; for (const l of lines) { let w = 0; for (const s of l) { x.font = font(s.b); w += x.measureText(s.t).width; } W = Math.max(W, w); }
  c.width = Math.max(4, Math.ceil(W) + 2 * PX); c.height = lines.length * LH + PX;
  if (bg) { x.fillStyle = `rgba(${bg >> 16 & 255},${bg >> 8 & 255},${bg & 255},${((bg >>> 24) & 255) / 255})`; x.fillRect(0, 0, c.width, c.height); }
  x.textBaseline = "alphabetic";
  x.font = font(true); const mm = x.measureText("ŠÁjgy|"), asc = Math.max(mm.actualBoundingBoxAscent || 7 * PX, 7 * PX);
  lines.forEach((l, i) => {
    let w = 0; for (const s of l) { x.font = font(s.b); w += x.measureText(s.t).width; }
    let cx = (c.width - w) / 2; const by = i * LH + PX * .5 + asc * .92;
    for (const s of l) { x.font = font(s.b); if (shadow) { x.fillStyle = "rgba(0,0,0,.6)"; x.fillText(s.t, cx + PX, by + PX); } x.fillStyle = s.c || "#fff"; x.fillText(s.t, cx, by); cx += x.measureText(s.t).width; }
  });
  return { c, w: c.width / (PX * 40), h: c.height / (PX * 40) };   // 1 pixel písma = 1/40 bloku
}

// ---------- prohlížeč ----------
export async function startMap3D(host, cfg, demo) {
  const lang = () => { try { return localStorage.getItem("ss_lang") === "en" ? "en" : "cs"; } catch { return "cs"; } };
  const cv = document.createElement("canvas"); cv.className = "m3d-cv"; host.appendChild(cv);
  const gl = cv.getContext("webgl2", { antialias: true, alpha: true });
  if (!gl) { host.innerHTML = '<p class="m3d-err">Tvůj prohlížeč neumí WebGL 2 – 3D mapa nejde zobrazit.</p>'; return null; }
  const base = cfg.apiBase || "";
  let data, blocks, atlasImg;
  try {
    if (demo) ({ data, blocks, atlas: atlasImg } = await demo());
    else {
      [data, blocks] = await Promise.all([fetch(base + "/api/lobby3d.json").then((r) => r.json()), fetch(base + "/api/blocks.json").then((r) => r.json())]);
      atlasImg = base + "/api/blocks.png";
    }
  } catch (e) {
    // server (tunel) zrovna neodpovídá -> ukaž uloženou kopii lobby, ať mapa vždycky jde
    try { ({ data, blocks, atlas: atlasImg } = await (cfg.demo3d || demo)()); } catch { data = null; }
    if (!data) { host.innerHTML = '<p class="m3d-err">3D mapu se nepodařilo načíst. Zkus to za chvíli znovu.</p>'; return null; }
  }
  try { await document.fonts.load("32px MC"); } catch { /* font nemusí být */ }
  const loadImg = (src) => new Promise((res, rej) => { const i = new Image(); i.crossOrigin = "anonymous"; i.onload = () => res(i); i.onerror = rej; i.src = src; });
  const img = await loadImg(atlasImg);
  const world = await buildWorld(data, blocks);
  // modely: statické / raketa (letí) / obloha (Země výš)
  const stat = [], statSh = [], rocketT = [], rocketF = [], sky = [];
  for (const m of data.models || []) {
    const big = Math.max(m.t[7], m.t[8], m.t[9]) > 20;
    if (m.rocket) modelTris(m, blocks, m.k === "b" ? rocketF : rocketT, null, true);
    else if (big) modelTris({ ...m, sky: 1 }, blocks, sky, null, false);
    else modelTris(m, blocks, stat, statSh, false);
  }

  const P = prog(gl, VS, FS), SP = prog(gl, SVS, SFS);
  const U = {}; for (const n of ["vp", "lvp", "model", "sun", "cam", "fogC", "time", "tex", "sh", "alphaPass", "texOn", "noFog", "lit"]) U[n] = gl.getUniformLocation(P, n);
  const mkVao = (arr, dyn) => {
    const vao = gl.createVertexArray(); gl.bindVertexArray(vao);
    const buf = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, buf); gl.bufferData(gl.ARRAY_BUFFER, arr, dyn ? gl.DYNAMIC_DRAW : gl.STATIC_DRAW);
    const at = (name, size, off) => { const l = gl.getAttribLocation(P, name); if (l < 0) return; gl.enableVertexAttribArray(l); gl.vertexAttribPointer(l, size, gl.FLOAT, false, 52, off * 4); };
    at("p", 3, 0); at("n", 3, 3); at("uv", 2, 6); at("c", 4, 8); at("e", 1, 12);
    return { vao, buf, n: arr.length / 13 };
  };
  const mkShadow = (arr) => { const vao = gl.createVertexArray(); gl.bindVertexArray(vao); const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, arr, gl.STATIC_DRAW); const l = gl.getAttribLocation(SP, "p"); gl.enableVertexAttribArray(l); gl.vertexAttribPointer(l, 3, gl.FLOAT, false, 12, 0); return { vao, n: arr.length / 3 }; };
  const opaque = mkVao(world.opaque), trans = mkVao(world.trans), mdl = mkVao(new Float32Array(stat)), rocket = mkVao(new Float32Array(rocketT)), rocketFire = mkVao(new Float32Array(rocketF)), skyM = mkVao(new Float32Array(sky));
  const shW = mkShadow(world.shadow), shM = mkShadow(new Float32Array(statSh));
  const um = ufoMesh(blocks), ufoBody = mkVao(um.body), ufoGlass = mkVao(um.glass), ufoLights = mkVao(um.lights);
  // UFO jako ve hře: občas proletí nad kopulí (R = 95, výška lobby + 30 až 38, 0,4 bloku za tick)
  const ufo = { next: performance.now() + 8000, t0: 0, dur: 0, a: [0, 0, 0], b: [0, 0, 0] };
  const planUfo = (now) => {
    const ang = Math.random() * Math.PI * 2, end = ang + Math.PI + (Math.random() - .5) * .6, y = data.floor + 30 + Math.random() * 8;
    ufo.a = [Math.cos(ang) * 95, y, Math.sin(ang) * 95]; ufo.b = [Math.cos(end) * 95, y + Math.random() * 8 - 4, Math.sin(end) * 95];
    ufo.t0 = now; ufo.dur = Math.hypot(ufo.b[0] - ufo.a[0], ufo.b[2] - ufo.a[2]) / 8 * 1000; ufo.next = now + ufo.dur + 60000 + Math.random() * 90000;
  };
  const mkTex = (src, near = true) => { const t = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, t); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, src);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, near ? gl.NEAREST : gl.LINEAR); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, near ? gl.NEAREST : gl.LINEAR);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE); return t; };
  const tex = mkTex(img);
  // stínová mapa
  const SH = 2048, shTex = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, shTex);
  gl.texStorage2D(gl.TEXTURE_2D, 1, gl.DEPTH_COMPONENT24, SH, SH);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_COMPARE_MODE, gl.COMPARE_REF_TO_TEXTURE); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_COMPARE_FUNC, gl.LEQUAL);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
  const fbo = gl.createFramebuffer(); gl.bindFramebuffer(gl.FRAMEBUFFER, fbo); gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.TEXTURE_2D, shTex, 0);
  gl.bindFramebuffer(gl.FRAMEBUFFER, null);
  const fl = world.floor, Rr = world.R;
  const lvp = M4.mul(M4.ortho(-Rr - 6, Rr + 6, -Rr - 6, Rr + 6, 1, 400), M4.look([SUN[0] * 200, fl + SUN[1] * 200, SUN[2] * 200], [0, fl, 0], [0, 1, 0]));
  let shadowDirty = true;
  const I4 = [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1];

  // ---------- nápisy: pevné (logo, cedule) jako textury ve 3D, otočné k hráči (jmenovky NPC) jako HTML ----------
  const quads = [], logoQ = [];   // {tex, vao, n}
  const labels = document.createElement("div"); labels.className = "m3d-tags"; host.appendChild(labels);
  const billboards = [];
  for (const t of data.texts || []) {
    const segs = (lang() === "en" && t.en) ? t.en : t.cs;
    if (!segs || !segs.length) continue;
    if (t.bb) {
      const el = document.createElement("div"); el.className = "m3d-label";
      el.innerHTML = segs.map((s) => `<span style="color:${s.c};${s.b ? "font-weight:700" : ""}">${s.t.replace(/[&<>]/g, (ch) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[ch])).replace(/\n/g, "<br>")}</span>`).join("");
      labels.appendChild(el); billboards.push({ el, x: t.x, y: t.y + (t.t[1] || 0) + .2, z: t.z }); continue;
    }
    const tc = textCanvas(segs, t.sh, t.bg);
    if (t.logo) {
      const sc = t.t[7], arr = [], uv = [[0, 0], [0, 1], [1, 1], [1, 0]], c4 = [[-tc.w / 2, tc.h, 0], [-tc.w / 2, 0, 0], [tc.w / 2, 0, 0], [tc.w / 2, tc.h, 0]];
      for (const k of [0, 1, 2, 0, 2, 3]) arr.push(...c4[k], 0, 1, 0, ...uv[k], 1, 1, 1, 1, 1);
      logoQ.push({ tex: mkTex(tc.c, false), ...mkVao(new Float32Array(arr)), s: sc, x0: t.t[0], z0: t.t[2], X: t.x, Y: t.y, Z: t.z, yaw: -t.yaw * Math.PI / 180 });
      continue;
    }
    const tr = t.t, T = tr.slice(0, 3), L = tr.slice(3, 7), S = tr.slice(7, 10), Rq = tr.slice(10, 14), yaw = -t.yaw * Math.PI / 180;
    const corners = [[-tc.w / 2, tc.h, 0], [-tc.w / 2, 0, 0], [tc.w / 2, 0, 0], [tc.w / 2, tc.h, 0]].map((q) => {
      let v = qrot(Rq, q); v = [v[0] * S[0], v[1] * S[1], v[2] * S[2]]; v = qrot(L, v); v = [v[0] + T[0], v[1] + T[1], v[2] + T[2]];
      const c = Math.cos(yaw), s = Math.sin(yaw); return [t.x + v[0] * c + v[2] * s, t.y + v[1], t.z - v[0] * s + v[2] * c];
    });
    const arr = [], uv = [[0, 0], [0, 1], [1, 1], [1, 0]];
    for (const k of [0, 1, 2, 0, 2, 3]) arr.push(...corners[k], 0, 1, 0, ...uv[k], 1, 1, 1, 1, 1);
    quads.push({ tex: mkTex(tc.c, false), ...mkVao(new Float32Array(arr)) });
  }

  // ---------- postavy (NPC + hráči) ----------
  const steve = mkTex(steveCanvas());
  const charMesh = (armor) => {   // jedna síť na typ (s brněním / bez), části se kreslí s vlastní maticí
    const parts = PARTS.map((pt) => {
      const a = []; skinBox(a, pt, 0, pt.uv); skinBox(a, pt, pt.n === "head" ? .5 : .25, pt.o);
      return mkVao(new Float32Array(a));
    });
    return parts;
  };
  const charParts = charMesh();
  const armorMesh = (col, idx) => {   // kožené brnění = obarvené krabice přes části těla
    const c = hex(col), a = [];
    const use = idx === 0 ? ["head"] : idx === 1 ? ["body", "rarm", "larm"] : idx === 2 ? ["rleg", "lleg"] : ["rleg", "lleg"];
    return PARTS.map((pt) => { const b = []; if (use.includes(pt.n)) { const p2 = idx === 3 ? { ...pt, s: [4, 4, 4], b: [-2, -12, -2] } : pt; skinBox(b, p2, idx === 0 ? .6 : idx === 1 ? .45 : idx === 2 ? .3 : .55, [0, 0], c); } return b.length ? mkVao(new Float32Array(b)) : null; });
  };
  const npcs = (data.npcs || []).map((n) => ({ ...n, armor: (n.armor || []).map((c, i) => (c && c.startsWith("#") ? armorMesh(c, i) : null)) }));
  const skins = new Map();
  const skinOf = (name) => {
    if (skins.has(name)) return skins.get(name);
    skins.set(name, steve);
    // skutečný skin: přes plugin, jinak veřejná služba mc-heads.net (povoluje použití na webu)
    const pub = () => loadImg("https://mc-heads.net/skin/" + encodeURIComponent(name)).then((i) => skins.set(name, mkTex(i))).catch(() => {});
    if (!demo) loadImg(base + "/api/skin?name=" + encodeURIComponent(name)).then((i) => skins.set(name, mkTex(i))).catch(pub);
    return steve;
  };
  const players = new Map();   // name -> {x,z,tx,tz,yaw,phase}
  const tags = document.createElement("div"); tags.className = "m3d-tags"; host.appendChild(tags);
  const tagEls = new Map();

  // ---------- kamera: orbit (shora) a procházka (street view) ----------
  const cam = { yaw: -0.7, pitch: 0.62, dist: 125, tx: 0, ty: fl + 4, tz: 0, auto: true };
  const walk = { on: false, x: 0.5, y: fl + 1, z: -6, yaw: Math.PI, pitch: -0.05, vy: 0, keys: new Set() };
  let last = 0;
  const ptrs = new Map(); let pinch = 0;
  cv.addEventListener("pointerdown", (e) => { cv.setPointerCapture(e.pointerId); ptrs.set(e.pointerId, { x: e.clientX, y: e.clientY, b: e.button }); cam.auto = false; if (ptrs.size === 2) { const [a, b] = [...ptrs.values()]; pinch = Math.hypot(a.x - b.x, a.y - b.y); } });
  cv.addEventListener("pointermove", (e) => {
    const p = ptrs.get(e.pointerId); if (!p) return;
    const dx = e.clientX - p.x, dy = e.clientY - p.y; p.x = e.clientX; p.y = e.clientY;
    if (ptrs.size === 2) {   // dva prsty: přiblížení + posun
      const [a, b] = [...ptrs.values()], d = Math.hypot(a.x - b.x, a.y - b.y);
      if (pinch) cam.dist = Math.max(15, Math.min(240, cam.dist * pinch / d)); pinch = d; pan(dx / 2, dy / 2); return;
    }
    if (walk.on) { walk.yaw -= dx * 0.005; walk.pitch = Math.max(-1.4, Math.min(1.4, walk.pitch - dy * 0.005)); return; }
    if (p.b === 2 || e.shiftKey) pan(dx, dy);
    else { cam.yaw -= dx * 0.007; cam.pitch = Math.max(0.08, Math.min(1.5, cam.pitch + dy * 0.006)); }
  });
  function pan(dx, dy) {   // posun mapy podle toho, kam se kamera dívá
    const s = cam.dist / 700, fx = -Math.sin(cam.yaw), fz = -Math.cos(cam.yaw), rx = Math.cos(cam.yaw), rz = -Math.sin(cam.yaw);
    cam.tx -= (rx * dx - fx * dy) * s; cam.tz -= (rz * dx - fz * dy) * s;
    const lim = Rr; cam.tx = Math.max(-lim, Math.min(lim, cam.tx)); cam.tz = Math.max(-lim, Math.min(lim, cam.tz));
  }
  const up = (e) => { ptrs.delete(e.pointerId); pinch = 0; };
  cv.addEventListener("pointerup", up); cv.addEventListener("pointercancel", up);
  cv.addEventListener("contextmenu", (e) => e.preventDefault());
  cv.addEventListener("wheel", (e) => { e.preventDefault(); cam.auto = false; if (walk.on) return; cam.dist = Math.max(15, Math.min(240, cam.dist * (1 + Math.sign(e.deltaY) * 0.12))); }, { passive: false });
  cv.addEventListener("dblclick", () => { if (!walk.on) { cam.dist = Math.max(15, cam.dist * 0.6); } });
  cv.tabIndex = 0;
  const keyOn = (e) => { if (!walk.on || e.target.tagName === "INPUT") return; walk.keys.add(e.code); if (["KeyW", "KeyA", "KeyS", "KeyD", "Space", "ArrowUp", "ArrowDown", "ArrowLeft", "ArrowRight"].includes(e.code)) e.preventDefault(); };
  window.addEventListener("keydown", keyOn); window.addEventListener("keyup", (e) => walk.keys.delete(e.code));
  // dotykový joystick pro procházku na mobilu
  const joy = document.createElement("div"); joy.className = "m3d-joy"; joy.innerHTML = "<i></i>"; host.appendChild(joy);
  let joyV = [0, 0];
  joy.addEventListener("pointerdown", (e) => { joy.setPointerCapture(e.pointerId); joy._on = true; });
  joy.addEventListener("pointermove", (e) => { if (!joy._on) return; const r = joy.getBoundingClientRect(); let x = (e.clientX - r.left) / r.width * 2 - 1, y = (e.clientY - r.top) / r.height * 2 - 1; const l = Math.hypot(x, y); if (l > 1) { x /= l; y /= l; } joyV = [x, y]; joy.firstChild.style.transform = `translate(${x * 28}px, ${y * 28}px)`; });
  const joyEnd = () => { joy._on = false; joyV = [0, 0]; joy.firstChild.style.transform = ""; };
  joy.addEventListener("pointerup", joyEnd); joy.addEventListener("pointercancel", joyEnd);

  const ground = (x, z, fromY) => { for (let y = Math.floor(fromY) + 1; y > fl - 14; y--) if (world.anyAt(x, y, z)) return y + 1; return fl - 14; };
  function stepWalk(dt) {
    const k = walk.keys, sp = (k.has("ShiftLeft") ? 7 : 4.3) * dt;
    let fx = (k.has("KeyW") || k.has("ArrowUp") ? 1 : 0) - (k.has("KeyS") || k.has("ArrowDown") ? 1 : 0) - joyV[1];
    let sx = (k.has("KeyA") || k.has("ArrowLeft") ? 1 : 0) - (k.has("KeyD") || k.has("ArrowRight") ? 1 : 0) - joyV[0];
    const dx = (-Math.sin(walk.yaw) * fx + -Math.cos(walk.yaw) * sx) * sp, dz = (-Math.cos(walk.yaw) * fx + Math.sin(walk.yaw) * sx) * sp;
    const tryMove = (nx, nz) => {   // zeď: blok ve výšce nohou i hlavy -> neprojdeš (schod 1 blok vyjdeš)
      const g = ground(nx, nz, walk.y + 0.6);
      if (g - walk.y > 1.05 || world.solidAt(nx, walk.y + 1.2, nz)) return false;
      walk.x = nx; walk.z = nz; return true;
    };
    if (dx || dz) { if (!tryMove(walk.x + dx, walk.z + dz)) { tryMove(walk.x + dx, walk.z); tryMove(walk.x, walk.z + dz); } }
    const g = ground(walk.x, walk.z, walk.y + 0.6);
    if (k.has("Space") && walk.y <= g + 0.01) walk.vy = 6.5;   // nízká gravitace jako na serveru
    walk.vy -= 14 * dt; walk.y += walk.vy * dt;
    if (walk.y < g) { walk.y = g; walk.vy = 0; }
    walk.x = Math.max(-Rr, Math.min(Rr, walk.x)); walk.z = Math.max(-Rr, Math.min(Rr, walk.z));
  }

  function drawChar(skin, x, y, z, yaw, phase, armor, vp) {
    const sw = Math.sin(phase) * 0.6;
    const rot = { rarm: sw, larm: -sw, rleg: -sw, lleg: sw };
    PARTS.forEach((pt, i) => {
      const a = rot[pt.n] || 0, c = Math.cos(yaw), s = Math.sin(yaw), ca = Math.cos(a), sa = Math.sin(a);
      const jx = pt.j[0] / 16, jy = pt.j[1] / 16, jz = pt.j[2] / 16;
      // model = posun(x,y,z) · otočení(yaw) · posun(kloub) · otočení kloubu (kolem X)
      const R = [c, 0, -s, 0, 0, 1, 0, 0, s, 0, c, 0, 0, 0, 0, 1];
      const J = [1, 0, 0, 0, 0, ca, sa, 0, 0, -sa, ca, 0, jx, jy, jz, 1];
      let m = M4.mul(R, J); m[12] = c * jx + s * jz + x; m[13] = jy + y; m[14] = -s * jx + c * jz + z;
      gl.uniformMatrix4fv(U.model, false, m);
      gl.uniform1f(U.texOn, 1); gl.bindTexture(gl.TEXTURE_2D, skin);
      gl.bindVertexArray(charParts[i].vao); gl.drawArrays(gl.TRIANGLES, 0, charParts[i].n);
      if (armor) { gl.uniform1f(U.texOn, 0); for (const am of armor) if (am && am[i]) { gl.bindVertexArray(am[i].vao); gl.drawArrays(gl.TRIANGLES, 0, am[i].n); } }
    });
  }
  const project = (vp, x, y, z, W, H) => { const c = [0, 0, 0, 0]; for (let i = 0; i < 4; i++) c[i] = vp[i] * x + vp[4 + i] * y + vp[8 + i] * z + vp[12 + i]; if (c[3] <= 0.1) return null; return [(c[0] / c[3] * .5 + .5) * W, (1 - (c[1] / c[3] * .5 + .5)) * H, c[3]]; };
  const rk = data.rocket || { cx: 0, cy: fl + 30, cz: 44, rx: 52, rz: 18, amp: 5, speed: 0.03, t: 0 };
  const t0 = performance.now();

  function frame(now) {
    const W = cv.clientWidth, H = cv.clientHeight, dpr = Math.min(2, devicePixelRatio || 1);
    if (!W || !H) return requestAnimationFrame(frame);
    if (cv.width !== (W * dpr | 0)) { cv.width = W * dpr | 0; cv.height = H * dpr | 0; }
    const dt = Math.min(0.05, (now - last) / 1000 || 0); last = now;
    let eye, target;
    if (walk.on) {
      stepWalk(dt);
      eye = [walk.x, walk.y + 1.62, walk.z];
      target = [eye[0] - Math.sin(walk.yaw) * Math.cos(walk.pitch), eye[1] + Math.sin(walk.pitch), eye[2] - Math.cos(walk.yaw) * Math.cos(walk.pitch)];
    } else {
      if (cam.auto) cam.yaw += dt * 0.08;
      eye = [cam.tx + Math.cos(cam.pitch) * Math.sin(cam.yaw) * cam.dist, cam.ty + Math.sin(cam.pitch) * cam.dist, cam.tz + Math.cos(cam.pitch) * Math.cos(cam.yaw) * cam.dist];
      target = [cam.tx, cam.ty, cam.tz];
    }
    const vp = M4.mul(M4.persp(walk.on ? 1.2 : 0.9, W / H, walk.on ? 0.08 : 0.5, 900), M4.look(eye, target, [0, 1, 0]));
    if (shadowDirty) {
      gl.bindFramebuffer(gl.FRAMEBUFFER, fbo); gl.viewport(0, 0, SH, SH); gl.clear(gl.DEPTH_BUFFER_BIT); gl.enable(gl.DEPTH_TEST);
      gl.useProgram(SP); gl.uniformMatrix4fv(gl.getUniformLocation(SP, "lvp"), false, lvp);
      for (const s of [shW, shM]) { gl.bindVertexArray(s.vao); gl.drawArrays(gl.TRIANGLES, 0, s.n); }
      gl.bindFramebuffer(gl.FRAMEBUFFER, null); shadowDirty = false;
    }
    gl.viewport(0, 0, cv.width, cv.height); gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    gl.enable(gl.DEPTH_TEST); gl.disable(gl.CULL_FACE);
    gl.useProgram(P);
    gl.uniformMatrix4fv(U.vp, false, vp); gl.uniformMatrix4fv(U.lvp, false, lvp); gl.uniformMatrix4fv(U.model, false, I4);
    gl.uniform3fv(U.sun, SUN); gl.uniform3fv(U.cam, eye); gl.uniform3fv(U.fogC, [0.10, 0.055, 0.12]); gl.uniform1f(U.time, now / 1000);
    gl.uniform1f(U.noFog, 0); gl.uniform1f(U.lit, 0.34);
    gl.activeTexture(gl.TEXTURE1); gl.bindTexture(gl.TEXTURE_2D, shTex); gl.uniform1i(U.sh, 1);
    gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, tex); gl.uniform1i(U.tex, 0);
    gl.uniform1f(U.alphaPass, 0); gl.uniform1f(U.texOn, 1);
    gl.bindVertexArray(opaque.vao); gl.drawArrays(gl.TRIANGLES, 0, opaque.n);
    gl.uniform1f(U.texOn, 0); gl.bindVertexArray(mdl.vao); gl.drawArrays(gl.TRIANGLES, 0, mdl.n);
    // Země na obloze (bez mlhy)
    gl.uniform1f(U.noFog, 1); gl.bindVertexArray(skyM.vao); gl.drawArrays(gl.TRIANGLES, 0, skyM.n); gl.uniform1f(U.noFog, 0);
    // raketa letí po stejné dráze jako ve hře (t roste o speed každé 2 ticky = 0,1 s)
    if (rocket.n) {
      const t = rk.t + (now - t0) / 100 * rk.speed, pos = (tt) => [rk.cx + Math.cos(tt) * rk.rx, rk.cy + Math.sin(tt * 2) * rk.amp, rk.cz + Math.sin(tt) * rk.rz];
      const a = pos(t), b = pos(t + 0.01), d = norm([b[0] - a[0], b[1] - a[1], b[2] - a[2]]);
      const yaw = Math.atan2(d[0], d[2]), pitch = -Math.asin(d[1]);
      const cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), spp = Math.sin(pitch);
      // Ry(yaw)·Rx(pitch): model míří po směru letu (+Z)
      const m = [cy, 0, -sy, 0, sy * spp, cp, cy * spp, 0, sy * cp, -spp, cy * cp, 0, a[0], a[1], a[2], 1];
      gl.uniformMatrix4fv(U.model, false, m);
      gl.uniform1f(U.texOn, 0); gl.bindVertexArray(rocket.vao); gl.drawArrays(gl.TRIANGLES, 0, rocket.n);
      gl.uniform1f(U.texOn, 1); gl.uniform1f(U.lit, 1); gl.bindTexture(gl.TEXTURE_2D, tex); gl.bindVertexArray(rocketFire.vao); gl.drawArrays(gl.TRIANGLES, 0, rocketFire.n); gl.uniform1f(U.lit, .34);
      gl.uniformMatrix4fv(U.model, false, I4);
    }
    // UFO
    if (now >= ufo.next) planUfo(now);
    if (now - ufo.t0 < ufo.dur) {
      const k = (now - ufo.t0) / ufo.dur, ticks = (now - ufo.t0) / 50;
      const c = [ufo.a[0] + (ufo.b[0] - ufo.a[0]) * k, ufo.a[1] + (ufo.b[1] - ufo.a[1]) * k + Math.sin(ticks / 9) * 1.2, ufo.a[2] + (ufo.b[2] - ufo.a[2]) * k];
      gl.uniform1f(U.texOn, 1); gl.uniform1f(U.noFog, 1); gl.bindTexture(gl.TEXTURE_2D, tex);
      gl.uniformMatrix4fv(U.model, false, [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, c[0], c[1], c[2], 1]);
      gl.bindVertexArray(ufoBody.vao); gl.drawArrays(gl.TRIANGLES, 0, ufoBody.n);
      const sp = ticks * 0.16, cs = Math.cos(sp), sn = Math.sin(sp);
      gl.uniformMatrix4fv(U.model, false, [cs, 0, -sn, 0, 0, 1, 0, 0, sn, 0, cs, 0, c[0], c[1], c[2], 1]);
      gl.bindVertexArray(ufoLights.vao); gl.drawArrays(gl.TRIANGLES, 0, ufoLights.n);
      gl.uniformMatrix4fv(U.model, false, [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, c[0], c[1], c[2], 1]);
      gl.uniform1f(U.alphaPass, 1); gl.enable(gl.BLEND); gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
      gl.bindVertexArray(ufoGlass.vao); gl.drawArrays(gl.TRIANGLES, 0, ufoGlass.n);
      gl.disable(gl.BLEND); gl.uniform1f(U.alphaPass, 0); gl.uniform1f(U.noFog, 0);
      gl.uniformMatrix4fv(U.model, false, I4);
    }
    // nápisy ve 3D (logo SQUARESTAR, cedule)
    gl.uniform1f(U.texOn, 1); gl.uniform1f(U.alphaPass, 0); gl.uniform1f(U.lit, 1);
    for (const q of quads) { gl.bindTexture(gl.TEXTURE_2D, q.tex); gl.bindVertexArray(q.vao); gl.drawArrays(gl.TRIANGLES, 0, q.n); }
    if (logoQ.length) {
      const nL = logoQ.length / 6, tt = now / 1000 * 1.2;
      for (const q of logoQ) {
        const s0 = q.s, w = 7 * s0 / 40, i = Math.round(q.x0 / w + (nL - 1) / 2), layer = Math.max(0, Math.round(-q.z0 / (s0 * 0.012)));
        const ph = tt + i * 0.55, y = Math.sin(ph) * s0 * 0.06 - layer * s0 * 0.004, a = Math.sin(ph + 1.2) * 0.12;
        const ca = Math.cos(a), sa = Math.sin(a), cy = Math.cos(q.yaw), sy = Math.sin(q.yaw);
        // svět = posun(X,Y,Z) · otočení(yaw) · posun(x,y,z) · Rz(a) · měřítko(s)
        const L = [ca * s0, sa * s0, 0, 0, -sa * s0, ca * s0, 0, 0, 0, 0, s0, 0, q.x0, y, q.z0, 1];
        const Ry = [cy, 0, -sy, 0, 0, 1, 0, 0, sy, 0, cy, 0, q.X, q.Y, q.Z, 1];
        gl.uniformMatrix4fv(U.model, false, M4.mul(Ry, L));
        gl.bindTexture(gl.TEXTURE_2D, q.tex); gl.bindVertexArray(q.vao); gl.drawArrays(gl.TRIANGLES, 0, q.n);
      }
      gl.uniformMatrix4fv(U.model, false, I4);
    }
    gl.uniform1f(U.lit, 0.34);
    // NPC a hráči jako postavy se skinem
    for (const n of npcs) drawChar(steve, n.x, n.y, n.z, -n.yaw * Math.PI / 180, 0, n.armor, vp);
    const seen = new Set();
    for (const [name, p] of players) {
      const k = Math.min(1, dt * 4); const ox = p.x, oz = p.z;
      p.x += (p.tx - p.x) * k; p.z += (p.tz - p.z) * k;
      const moved = Math.hypot(p.x - ox, p.z - oz); p.phase += moved * 3.2;
      const gy = ground(p.x, p.z, fl + 6);
      drawChar(skinOf(name), p.x, gy, p.z, -p.yaw * Math.PI / 180, p.phase, null, vp);
      seen.add(name);
      let el = tagEls.get(name);
      if (!el) { el = document.createElement("div"); el.className = "m3d-tag"; el.innerHTML = `<span></span>`; tags.appendChild(el); tagEls.set(name, el); }
      el.firstChild.textContent = name;
      const sp = project(vp, p.x, gy + 2.15, p.z, W, H);
      el.style.display = sp ? "" : "none"; if (sp) el.style.transform = `translate(${sp[0]}px, ${sp[1]}px) translate(-50%, -100%)`;
    }
    gl.uniform1f(U.texOn, 1); gl.bindTexture(gl.TEXTURE_2D, tex); gl.uniformMatrix4fv(U.model, false, I4);
    // průhledné (sklo kopule, voda)
    gl.uniform1f(U.alphaPass, 1); gl.enable(gl.BLEND); gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA); gl.depthMask(false);
    gl.bindVertexArray(trans.vao); gl.drawArrays(gl.TRIANGLES, 0, trans.n);
    gl.depthMask(true); gl.disable(gl.BLEND);
    // jmenovky NPC a hologramy (HTML, vždy čitelné)
    for (const b of billboards) {
      const sp = project(vp, b.x, b.y, b.z, W, H);
      const far = !walk.on || (sp && sp[2] > 16);   // nápisy jen při procházce (shora by se překrývaly)
      b.el.style.display = sp && !far ? "" : "none";
      if (sp && !far) { b.el.style.transform = `translate(${sp[0]}px, ${sp[1]}px) translate(-50%, -100%) scale(${Math.max(.45, Math.min(1, 30 / sp[2]))})`; }
    }
    for (const [n, el] of tagEls) if (!seen.has(n)) { el.remove(); tagEls.delete(n); }
    requestAnimationFrame(frame);
  }
  requestAnimationFrame(frame);
  return {
    setPlayers(list) {
      const live = new Set();
      for (const p of list || []) {
        if (!p.lobby) continue; live.add(p.name);
        const o = players.get(p.name);
        if (o) { o.tx = p.lobby.x; o.tz = p.lobby.z; o.yaw = p.lobby.yaw; }
        else players.set(p.name, { x: p.lobby.x, z: p.lobby.z, tx: p.lobby.x, tz: p.lobby.z, yaw: p.lobby.yaw, phase: 0 });
      }
      for (const n of [...players.keys()]) if (!live.has(n)) players.delete(n);
    },
    reset() { walk.on = false; host.classList.remove("walking"); Object.assign(cam, { yaw: -0.7, pitch: 0.62, dist: 125, tx: 0, ty: fl + 4, tz: 0, auto: true }); },
    setWalk(on) {
      walk.on = on; host.classList.toggle("walking", on);
      if (on) { walk.x = 0.5; walk.z = -6; walk.y = ground(0.5, -6, fl + 4); walk.yaw = Math.PI; walk.pitch = -0.05; cv.focus(); }
    },
    walking: () => walk.on,
    _ufo: () => { ufo.next = 0; },
    _cam: cam, _walk: walk,
  };
}
