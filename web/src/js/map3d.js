// Vlastní 3D mapa lobby SquareStaru (WebGL2) – bez BlueMapu.
// Data: /api/lobby3d.json (bloky + modely z pluginu), /api/blocks.png + .json (textury bloků z Minecraftu).
// „Lehké shadery“: slunce se stíny (shadow map + PCF), stínování rohů (AO), mlha, záře svítících bloků, tónování barev.
import { MODELS } from "./models3d.js";
import { pixelHead } from "./util.js";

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
uniform mat4 vp, lvp; out vec3 vN; out vec2 vUv; out vec4 vC; out float vE; out vec4 vL; out vec3 vP;
void main(){ vN=n; vUv=uv; vC=c; vE=e; vP=p; vL=lvp*vec4(p,1.); gl_Position=vp*vec4(p,1.); }`;
const FS = `#version 300 es
precision highp float; precision highp sampler2DShadow;
in vec3 vN; in vec2 vUv; in vec4 vC; in float vE; in vec4 vL; in vec3 vP;
uniform sampler2D tex; uniform sampler2DShadow sh; uniform vec3 sun, cam, fogC; uniform float alphaPass, texOn, time;
out vec4 o;
float shadow(){ vec3 s=vL.xyz/vL.w*.5+.5; if(s.x<0.||s.x>1.||s.y<0.||s.y>1.) return 1.; float r=0.; vec2 t=vec2(1./2048.);
  for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++) r+=texture(sh,vec3(s.xy+vec2(i,j)*t*1.2,s.z-.0012)); return r/9.; }
void main(){
  vec4 t = texOn>.5 ? texture(tex,vUv) : vec4(1.);
  if(alphaPass<.5 && t.a<.5) discard;
  vec3 base = t.rgb*vC.rgb;
  float nd = max(dot(normalize(vN),sun),0.);
  float sd = shadow();
  vec3 light = vec3(.42,.40,.52) + vec3(1.05,.92,.78)*nd*mix(.35,1.,sd);
  vec3 col = base*light*vC.a;
  col += base*vE*1.6;                                   // svítící bloky
  float d = length(vP-cam);
  float f = clamp((d-70.)/190.,0.,1.);
  col = mix(col, fogC, f*f);
  col = col/(col+vec3(.85))*1.55;                       // jemné tónování (tone mapping)
  col = mix(vec3(dot(col,vec3(.299,.587,.114))), col, 1.12);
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
    let x0 = 0, x1 = 1, h0 = 0, h1 = 1, z0 = 0, z1 = 1;
    if (p.s === "sb") h1 = .5; else if (p.s === "st") h0 = .5; else if (p.s === "f") h1 = .07; else if (p.s === "l") h1 = .13;
    else if (p.s === "t") { x0 = z0 = .4; x1 = z1 = .6; }
    if (p.s === "x") {   // rostliny, pochodně: dva zkřížené čtverce
      for (const [a, b] of [[[0, 0], [1, 1]], [[1, 0], [0, 1]]]) for (const flip of [0, 1]) {
        const vs = [[a[0], 1, a[1]], [a[0], 0, a[1]], [b[0], 0, b[1]], [b[0], 1, b[1]]]; if (flip) vs.reverse();
        const uvs = flip ? [...UVS].reverse() : UVS;
        const idx = [0, 1, 2, 0, 2, 3];
        for (const k of idx) { const v = vs[k], uv = tileUV(1, uvs[k][0], uvs[k][1]); out.push(wx + v[0], wy + v[1], wz + v[2], 0, 1, 0, uv[0], uv[1], tint[0], tint[1], tint[2], 1, em); }
      }
      continue;
    }
    for (let f = 0; f < 6; f++) {
      const F = FACES[f], nx = bx + F.n[0], ny = by + F.n[1], nz = bz + F.n[2];
      const full = p.s === "c" || (f === 1 && h0 === 0) || (f === 0 && h1 === 1);
      if (full && solid(nx, ny, nz)) continue;
      if (p.a) { const q = grid.get(key(nx, ny, nz)); if (q !== undefined && pal[q].n === p.n) continue; }   // sklo vedle skla
      const verts = F.v.map((v) => [x0 + (x1 - x0) * v[0], h0 + (h1 - h0) * v[1], z0 + (z1 - z0) * v[2]]);
      // AO: tři sousedé u každého rohu stěny
      const ao = F.v.map((v) => {
        if (p.s !== "c") return 1;
        const d = [v[0] * 2 - 1, v[1] * 2 - 1, v[2] * 2 - 1];
        const ax = F.n.map((q, k) => (q === 0 ? d[k] : 0));
        const ox = bx + F.n[0], oy = by + F.n[1], oz = bz + F.n[2];
        const s1 = ax[0] ? solid(ox + ax[0], oy, oz) : ax[1] ? solid(ox, oy + ax[1], oz) : solid(ox, oy, oz + ax[2]);
        const s2 = ax[2] && ax[0] ? solid(ox, oy, oz + ax[2]) : ax[1] && ax[0] ? solid(ox, oy + ax[1], oz) : ax[1] ? solid(ox, oy, oz + ax[2]) : false;
        const c3 = solid(ox + ax[0], oy + ax[1], oz + ax[2]);
        return 1 - (s1 + s2 + (s1 && s2 ? 1 : c3)) * .17;
      });
      const shade = F.s;
      for (const k of (ao[0] + ao[2] > ao[1] + ao[3] ? [0, 1, 2, 0, 2, 3] : [1, 2, 3, 1, 3, 0])) {
        const v = verts[k], uv = tileUV(F.t, UVS[k][0], f < 2 ? UVS[k][1] : 1 - v[1]);
        out.push(wx + v[0], wy + v[1], wz + v[2], F.n[0], F.n[1], F.n[2], uv[0], uv[1], tint[0] * shade, tint[1] * shade, tint[2] * shade, ao[k], em);
        if (!p.a) shadowP.push(wx + v[0], wy + v[1], wz + v[2]);
      }
    }
  }
  return { opaque: new Float32Array(opaque), trans: new Float32Array(trans), shadow: new Float32Array(shadowP), R, y0, floor: data.floor };
}

/** modely z resource packu (předpočítané stěny s barvou) + bloky v BlockDisplay */
function buildModels(data, blocks) {
  const out = [], sp = [];
  for (const m of data.models || []) {
    const t = m.t, T = t.slice(0, 3), L = t.slice(3, 7), S = t.slice(7, 10), Rr = t.slice(10, 14);
    if (Math.max(S[0], S[1], S[2]) > 20) continue;   // obří dekorace na obloze (Země) by zakryla celou mapu
    const yaw = (m.bb ? 0 : -m.yaw) * Math.PI / 180;
    const place = (q) => {
      let v = qrot(Rr, q); v = [v[0] * S[0], v[1] * S[1], v[2] * S[2]]; v = qrot(L, v); v = [v[0] + T[0], v[1] + T[1], v[2] + T[2]];
      const c = Math.cos(yaw), s = Math.sin(yaw); return [m.x + v[0] * c + v[2] * s, m.y + v[1], m.z - v[0] * s + v[2] * c];
    };
    if (m.k === "i") {
      const key = m.m.replace("squarestar:", ""), md = MODELS[key];
      if (!md) { // neznámý předmět: malá svítící kostička
        for (const F of FACES) for (const k of [0, 1, 2, 0, 2, 3]) { const v = F.v[k], p = place([(v[0] - .5) * .3, (v[1] - .5) * .3, (v[2] - .5) * .3]); out.push(...p, ...F.n, 0, 0, 1, .85, .35, 1, .6); }
        continue;
      }
      const fx = md.f || [0, 0, 0, 0, 0, 0, 1, 1, 1], q = md.q;
      for (let i = 0; i < q.length; i += 13) {
        const pts = [];
        for (let j = 0; j < 4; j++) {
          let v = [(q[i + j * 3] - 8) / 16, (q[i + j * 3 + 1] - 8) / 16, (q[i + j * 3 + 2] - 8) / 16];
          v = [v[0] * fx[6], v[1] * fx[7], v[2] * fx[8]]; v = eulerDeg(v, fx.slice(3, 6)); v = [v[0] + fx[0] / 16, v[1] + fx[1] / 16, v[2] + fx[2] / 16];
          v = [-v[0], v[1], -v[2]];          // ItemDisplay FIXED je otočený o 180° (jako rámeček)
          pts.push(place(v));
        }
        const col = q[i + 12], r = (col >> 16 & 255) / 255, g = (col >> 8 & 255) / 255, b = (col & 255) / 255;
        const n = norm(cross([pts[1][0] - pts[0][0], pts[1][1] - pts[0][1], pts[1][2] - pts[0][2]], [pts[2][0] - pts[0][0], pts[2][1] - pts[0][1], pts[2][2] - pts[0][2]]));
        for (const k of [0, 1, 2, 0, 2, 3]) { out.push(...pts[k], n[0], n[1], n[2], 0, 0, r, g, b, 1, key.includes("star") ? .4 : 0); sp.push(...pts[k]); }
      }
    } else {
      const tl = blocks.b[m.m], W = blocks.w, H = blocks.h, em = /fire|lantern|glow|lamp/.test(m.m) ? .9 : 0;
      for (const F of FACES) for (const k of [0, 1, 2, 0, 2, 3]) {
        const v = F.v[k], p = place(v), id = tl ? tl[F.t] : 0;
        out.push(...p, ...F.n, tl ? ((id % W) + UVS[k][0]) / W : 0, tl ? (Math.floor(id / W) + UVS[k][1]) / H : 0, F.s, F.s, F.s, 1, em);
        sp.push(...p);
      }
    }
  }
  return { tri: new Float32Array(out), shadow: new Float32Array(sp) };
}

// ---------- prohlížeč ----------
export async function startMap3D(host, cfg, demo) {
  const cv = document.createElement("canvas"); cv.className = "m3d-cv"; host.appendChild(cv);
  const gl = cv.getContext("webgl2", { antialias: true, alpha: true });
  if (!gl) { host.innerHTML = '<p class="m3d-err">Tvůj prohlížeč neumí WebGL 2 – 3D mapa nejde zobrazit.</p>'; return null; }
  let data, blocks, atlasImg;
  try {
    if (demo) ({ data, blocks, atlas: atlasImg } = await demo());
    else {
      const b = cfg.apiBase || "";
      [data, blocks] = await Promise.all([fetch(b + "/api/lobby3d.json").then((r) => r.json()), fetch(b + "/api/blocks.json").then((r) => r.json())]);
      atlasImg = b + "/api/blocks.png";
    }
  } catch (e) { host.innerHTML = '<p class="m3d-err">3D mapu se nepodařilo načíst ze serveru.</p>'; return null; }
  const img = await new Promise((res, rej) => { const i = new Image(); i.crossOrigin = "anonymous"; i.onload = () => res(i); i.onerror = rej; i.src = atlasImg; });
  const world = await buildWorld(data, blocks), models = buildModels(data, blocks);

  const P = prog(gl, VS, FS), SP = prog(gl, SVS, SFS);
  const mkVao = (arr) => {
    const vao = gl.createVertexArray(); gl.bindVertexArray(vao);
    const buf = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, buf); gl.bufferData(gl.ARRAY_BUFFER, arr, gl.STATIC_DRAW);
    const at = (name, size, off) => { const l = gl.getAttribLocation(P, name); if (l < 0) return; gl.enableVertexAttribArray(l); gl.vertexAttribPointer(l, size, gl.FLOAT, false, 52, off * 4); };
    at("p", 3, 0); at("n", 3, 3); at("uv", 2, 6); at("c", 4, 8); at("e", 1, 12);
    return { vao, n: arr.length / 13 };
  };
  const mkShadow = (arr) => { const vao = gl.createVertexArray(); gl.bindVertexArray(vao); const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, arr, gl.STATIC_DRAW); const l = gl.getAttribLocation(SP, "p"); gl.enableVertexAttribArray(l); gl.vertexAttribPointer(l, 3, gl.FLOAT, false, 12, 0); return { vao, n: arr.length / 3 }; };
  const opaque = mkVao(world.opaque), trans = mkVao(world.trans), mdl = mkVao(models.tri);
  const shW = mkShadow(world.shadow), shM = mkShadow(models.shadow);
  const tex = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, tex); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, img);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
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

  // kamera
  const cam = { yaw: -0.7, pitch: 0.62, dist: 125, tx: 0, ty: fl + 4, tz: 0, auto: true };
  let drag = null, last = 0, players = [];
  const ptrs = new Map();
  cv.addEventListener("pointerdown", (e) => { cv.setPointerCapture(e.pointerId); ptrs.set(e.pointerId, [e.clientX, e.clientY]); drag = { b: e.button, x: e.clientX, y: e.clientY }; cam.auto = false; });
  cv.addEventListener("pointermove", (e) => {
    if (!ptrs.has(e.pointerId)) return;
    const prev = ptrs.get(e.pointerId); ptrs.set(e.pointerId, [e.clientX, e.clientY]);
    if (ptrs.size === 2) { const [a, b] = [...ptrs.values()], d0 = Math.hypot(prev[0] - (a === prev ? b : a)[0], prev[1] - (a === prev ? b : a)[1]); const d1 = Math.hypot(a[0] - b[0], a[1] - b[1]); if (d0 > 0) cam.dist = Math.max(20, Math.min(220, cam.dist * d0 / d1)); return; }
    const dx = e.clientX - prev[0], dy = e.clientY - prev[1];
    if (drag && (drag.b === 2 || e.shiftKey)) { const s = cam.dist / 600; cam.tx -= (Math.cos(cam.yaw) * dx + Math.sin(cam.yaw) * dy) * s; cam.tz -= (Math.sin(cam.yaw) * -dx + Math.cos(cam.yaw) * dy) * -s; }
    else { cam.yaw -= dx * 0.006; cam.pitch = Math.max(0.12, Math.min(1.45, cam.pitch + dy * 0.005)); }
  });
  const up = (e) => { ptrs.delete(e.pointerId); if (!ptrs.size) drag = null; };
  cv.addEventListener("pointerup", up); cv.addEventListener("pointercancel", up);
  cv.addEventListener("contextmenu", (e) => e.preventDefault());
  cv.addEventListener("wheel", (e) => { e.preventDefault(); cam.auto = false; cam.dist = Math.max(20, Math.min(220, cam.dist * (1 + Math.sign(e.deltaY) * 0.1))); }, { passive: false });

  // hlavy hráčů nad mapou (HTML vrstva)
  const tags = document.createElement("div"); tags.className = "m3d-tags"; host.appendChild(tags);
  const tagEls = new Map();

  function frame(now) {
    const W = cv.clientWidth, H = cv.clientHeight, dpr = Math.min(2, devicePixelRatio || 1);
    if (!W || !H) return requestAnimationFrame(frame);
    if (cv.width !== (W * dpr | 0)) { cv.width = W * dpr | 0; cv.height = H * dpr | 0; }
    const dt = Math.min(0.05, (now - last) / 1000); last = now;
    if (cam.auto) cam.yaw += dt * 0.08;
    const eye = [cam.tx + Math.cos(cam.pitch) * Math.sin(cam.yaw) * cam.dist, cam.ty + Math.sin(cam.pitch) * cam.dist, cam.tz + Math.cos(cam.pitch) * Math.cos(cam.yaw) * cam.dist];
    const vp = M4.mul(M4.persp(0.9, W / H, 0.5, 600), M4.look(eye, [cam.tx, cam.ty, cam.tz], [0, 1, 0]));
    // 1) stíny (jen jednou – mapa se nehýbe)
    if (shadowDirty) {
      gl.bindFramebuffer(gl.FRAMEBUFFER, fbo); gl.viewport(0, 0, SH, SH); gl.clear(gl.DEPTH_BUFFER_BIT); gl.enable(gl.DEPTH_TEST);
      gl.useProgram(SP); gl.uniformMatrix4fv(gl.getUniformLocation(SP, "lvp"), false, lvp);
      for (const s of [shW, shM]) { gl.bindVertexArray(s.vao); gl.drawArrays(gl.TRIANGLES, 0, s.n); }
      gl.bindFramebuffer(gl.FRAMEBUFFER, null); shadowDirty = false;
    }
    // 2) scéna
    gl.viewport(0, 0, cv.width, cv.height); gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    gl.enable(gl.DEPTH_TEST); gl.disable(gl.CULL_FACE);
    gl.useProgram(P);
    const u = (n) => gl.getUniformLocation(P, n);
    gl.uniformMatrix4fv(u("vp"), false, vp); gl.uniformMatrix4fv(u("lvp"), false, lvp);
    gl.uniform3fv(u("sun"), SUN); gl.uniform3fv(u("cam"), eye); gl.uniform3fv(u("fogC"), [0.09, 0.05, 0.12]); gl.uniform1f(u("time"), now / 1000);
    gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, tex); gl.uniform1i(u("tex"), 0);
    gl.activeTexture(gl.TEXTURE1); gl.bindTexture(gl.TEXTURE_2D, shTex); gl.uniform1i(u("sh"), 1);
    gl.uniform1f(u("alphaPass"), 0); gl.uniform1f(u("texOn"), 1);
    gl.bindVertexArray(opaque.vao); gl.drawArrays(gl.TRIANGLES, 0, opaque.n);
    gl.uniform1f(u("texOn"), 0); gl.bindVertexArray(mdl.vao); gl.drawArrays(gl.TRIANGLES, 0, mdl.n);
    // průhledné (sklo kopule, voda)
    gl.uniform1f(u("texOn"), 1); gl.uniform1f(u("alphaPass"), 1); gl.enable(gl.BLEND); gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA); gl.depthMask(false);
    gl.bindVertexArray(trans.vao); gl.drawArrays(gl.TRIANGLES, 0, trans.n);
    gl.depthMask(true); gl.disable(gl.BLEND);
    // hráči
    const seen = new Set();
    for (const p of players) {
      if (!p.lobby) continue; seen.add(p.name);
      let el = tagEls.get(p.name);
      if (!el) { el = document.createElement("div"); el.className = "m3d-tag"; el.innerHTML = `<img src="${pixelHead(p.name)}" alt=""><span></span>`; tags.appendChild(el); tagEls.set(p.name, el); el._x = p.lobby.x; el._z = p.lobby.z; }
      el.querySelector("span").textContent = p.name;
      el._x += (p.lobby.x - el._x) * 0.08; el._z += (p.lobby.z - el._z) * 0.08;
      const v = [el._x, fl + 2.6, el._z, 1], c = [0, 0, 0, 0];
      for (let i = 0; i < 4; i++) c[i] = vp[i] * v[0] + vp[4 + i] * v[1] + vp[8 + i] * v[2] + vp[12 + i];
      if (c[3] <= 0) { el.style.display = "none"; continue; }
      el.style.display = ""; el.style.transform = `translate(${(c[0] / c[3] * .5 + .5) * W}px, ${(1 - (c[1] / c[3] * .5 + .5)) * H}px) translate(-50%, -100%)`;
    }
    for (const [n, el] of tagEls) if (!seen.has(n)) { el.remove(); tagEls.delete(n); }
    requestAnimationFrame(frame);
  }
  requestAnimationFrame(frame);
  return {
    setPlayers(list) { players = list || []; },
    reset() { Object.assign(cam, { yaw: -0.7, pitch: 0.62, dist: 125, tx: 0, ty: fl + 4, tz: 0, auto: true }); },
  };
}
