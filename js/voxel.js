// Malý 3D engine (WebGL) pro modely ze serveru: krabičkové modely s texturou, pózy NPC, světla, mlha. Bez závislostí.
import { VOX } from "./voxdata.js";

/* ---------- matematika ---------- */
export const qAxis = (x, y, z, a) => { const s = Math.sin(a / 2); return [x * s, y * s, z * s, Math.cos(a / 2)]; };
export const qMul = (a, b) => [a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1], a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0], a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3], a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]];
export const qRot = (q, v) => { const [x, y, z, w] = q, tx = 2 * (y * v[2] - z * v[1]), ty = 2 * (z * v[0] - x * v[2]), tz = 2 * (x * v[1] - y * v[0]); return [v[0] + w * tx + y * tz - z * ty, v[1] + w * ty + z * tx - x * tz, v[2] + w * tz + x * ty - y * tx]; };
export const Q0 = [0, 0, 0, 1];
const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]], cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]], dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const norm = (a) => { const l = Math.hypot(...a) || 1; return [a[0] / l, a[1] / l, a[2] / l]; };

/* ---------- data ---------- */
let DV = null;
function data() { if (!DV) { const s = atob(VOX.bin), u = new Uint8Array(s.length); for (let i = 0; i < s.length; i++) u[i] = s.charCodeAt(i); DV = new DataView(u.buffer); } return DV; }
const quadCache = new Map();
/** stěny modelu: [x,y,z,u,v,nx,ny,nz,svítí] × 4 na stěnu; 16 jednotek = 1 blok, střed bloku = 0 */
export function quads(name) {
  if (quadCache.has(name)) return quadCache.get(name);
  const m = VOX.models[name]; if (!m) throw new Error("model " + name);
  const d = data(), out = []; let o = m[0]; const g = () => { const v = d.getInt16(o, true); o += 2; return v / 64; };
  for (let i = 0; i < m[1]; i++) {
    const [x0, y0, z0, x1, y1, z1] = [g(), g(), g(), g(), g(), g()].map((v) => v - 8), an = g() * Math.PI / 180, org = [g() - 8, g() - 8, g() - 8];
    const ax = d.getUint8(o), em = d.getUint8(o + 1), mask = d.getUint8(o + 2); o += 4;
    const q = ax ? qAxis(+(ax === 1), +(ax === 2), +(ax === 3), an) : null;
    const F = [[[x1, y1, z0], [x0 - x1, 0, 0], [0, y0 - y1, 0], [0, 0, -1]], [[x0, y1, z1], [x1 - x0, 0, 0], [0, y0 - y1, 0], [0, 0, 1]], [[x0, y1, z0], [0, 0, z1 - z0], [0, y0 - y1, 0], [-1, 0, 0]],
      [[x1, y1, z1], [0, 0, z0 - z1], [0, y0 - y1, 0], [1, 0, 0]], [[x0, y1, z0], [x1 - x0, 0, 0], [0, 0, z1 - z0], [0, 1, 0]], [[x0, y0, z1], [x1 - x0, 0, 0], [0, 0, z0 - z1], [0, -1, 0]]];
    for (let f = 0; f < 6; f++) {
      const uv = [0, 2, 4, 6].map((k) => d.getUint16(o + k, true) / 16); o += 8; if (!(mask >> f & 1)) continue;
      const [p, u, v, n] = F[f], nn = q ? qRot(q, n) : n, e = .02, U = [uv[0] + (uv[2] > uv[0] ? e : -e), uv[2] + (uv[2] > uv[0] ? -e : e)], V = [uv[1] + (uv[3] > uv[1] ? e : -e), uv[3] + (uv[3] > uv[1] ? -e : e)];
      for (const [a, b] of [[0, 0], [1, 0], [1, 1], [0, 1]]) {
        let c = [p[0] + u[0] * a + v[0] * b, p[1] + u[1] * a + v[1] * b, p[2] + u[2] * a + v[2] * b]; if (q) { c = qRot(q, sub(c, org)); c = [c[0] + org[0], c[1] + org[1], c[2] + org[2]]; }
        out.push(c[0], c[1], c[2], U[a] / VOX.w, V[b] / VOX.h, nn[0], nn[1], nn[2], em);
      }
    }
  }
  const r = new Float32Array(out); quadCache.set(name, r); return r;
}
/** slije hodně nehybných dílů do jedné sítě: [{m, p:[x,y,z], q, s:číslo|[x,y,z], f: maska stěn}] */
export function merge(list) {
  const out = [];
  for (const { m, p = [0, 0, 0], q = null, s = 1, f = 63 } of list) {
    const a = quads(m), S = Array.isArray(s) ? s : [s, s, s];
    for (let i = 0; i < a.length; i += 9) {
      if (f !== 63) { const n = a[i + 5] | 0, y = a[i + 6] | 0, z = a[i + 7] | 0, k = z < 0 ? 0 : z > 0 ? 1 : n < 0 ? 2 : n > 0 ? 3 : y > 0 ? 4 : 5; if (!(f >> k & 1)) continue; }
      let v = [a[i] * S[0], a[i + 1] * S[1], a[i + 2] * S[2]], n = [a[i + 5], a[i + 6], a[i + 7]]; if (q) { v = qRot(q, v); n = qRot(q, n); }
      out.push(v[0] + p[0], v[1] + p[1], v[2] + p[2], a[i + 3], a[i + 4], n[0], n[1], n[2], a[i + 8]);
    }
  }
  return new Float32Array(out);
}
/** póza NPC v čase t (0..1 = celá smyčka 18 s): {díl: [px,py,pz, qx,qy,qz,qw]} */
export function npcPose(id, t) {
  const [off, names, n] = VOX.npc[id], d = data(), F = VOX.frames, x = ((t % 1) + 1) % 1 * F, a = x | 0, b = (a + 1) % F, k = x - a, out = {};
  for (let i = 0; i < n; i++) {
    const r = (f, j) => d.getInt16(off + (f * n + i) * 14 + j * 2, true), v = [];
    for (let j = 0; j < 7; j++) v.push((r(a, j) * (1 - k) + r(b, j) * k) / (j < 3 ? 400 : 32000));
    const l = Math.hypot(v[3], v[4], v[5], v[6]); for (let j = 3; j < 7; j++) v[j] /= l; out[names[i]] = v;
  }
  return out;
}
export const npcParts = (id) => VOX.npc[id][1];

/* ---------- vykreslování ---------- */
const VS = `attribute vec3 p;attribute vec2 t;attribute vec4 n;uniform mat4 vp;uniform vec3 pos,scl;uniform vec4 q;varying vec2 T;varying vec4 N;varying vec3 W;
vec3 r(vec4 q,vec3 v){return v+2.*cross(q.xyz,cross(q.xyz,v)+q.w*v);}
void main(){W=r(q,p*scl)+pos;N=vec4(r(q,n.xyz),n.w);T=t;gl_Position=vp*vec4(W,1.);}`;
const FS = `precision highp float;varying vec2 T;varying vec4 N;varying vec3 W;uniform sampler2D x;uniform vec3 sunDir,sun,sky,ground,eye,fogC,tint;uniform vec2 fog;uniform vec4 lp[5];uniform vec3 lc[5];uniform float glow;
void main(){vec4 c=texture2D(x,T);if(c.a<.04)discard;vec3 n=normalize(N.xyz),a=c.rgb*tint;
vec3 l=mix(ground,sky,n.y*.5+.5)+sun*max(0.,dot(n,sunDir));
for(int i=0;i<5;i++){vec3 d=lp[i].xyz-W;float k=length(d);l+=lc[i]*(.35+.65*max(0.,dot(n,d/k)))*pow(max(0.,1.-k/lp[i].w),2.);}
vec3 o=mix(a*l,a*(1.05*glow+.12),N.w);float f=clamp((length(W-eye)-fog.x)/(fog.y-fog.x),0.,1.);o=mix(o,fogC,f*f);gl_FragColor=vec4(o*c.a,c.a);}`;

/* verze se stíny od slunce, odleskem oblohy na hranách a jemným kontrastem (jen WebGL 2) */
const FS2 = FS.replace("void main(){", `uniform sampler2D sm;uniform mat4 lvp;uniform vec3 rim;uniform float shine;
float shade(vec3 n){vec4 s=lvp*vec4(W+n*.35,1.);vec3 c=s.xyz*.5+.5;if(c.x<0.||c.x>1.||c.y<0.||c.y>1.)return 1.;float k=0.;
for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)k+=step(c.z-.0012,texture2D(sm,c.xy+vec2(float(i),float(j))*.0006).r);return k/9.;}
void main(){`).replace("sun*max(0.,dot(n,sunDir))", "sun*max(0.,dot(n,sunDir))*shade(n)")
  .replace("vec3 o=mix(a*l,", "vec3 e=normalize(eye-W);float fr=pow(1.-max(0.,dot(n,e)),3.),sp=pow(max(0.,dot(n,normalize(e+sunDir))),18.);l+=rim*fr*(.35+shine);vec3 o=mix(a*l+sun*sp*shine*.45*(c.rgb+.3),").replace("float f=clamp", "o=mix(o,o*o*(3.-2.*min(o,1.)),.45);float f=clamp");
const FSD = "precision mediump float;varying vec2 T;uniform sampler2D x;void main(){if(texture2D(x,T).a<.4)discard;gl_FragColor=vec4(1.);}";

export function createView(canvas, opt = {}) {
  const gl = canvas.getContext("webgl2", { antialias: true, alpha: true, powerPreference: "low-power" }) || canvas.getContext("webgl", { antialias: true, alpha: true });
  if (!gl) return null;
  const sh = (t, s) => { const o = gl.createShader(t); gl.shaderSource(o, s); gl.compileShader(o); if (!gl.getShaderParameter(o, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(o)); return o; };
  const program = (fs) => { const pr = gl.createProgram(), U = {}; gl.attachShader(pr, sh(gl.VERTEX_SHADER, VS)); gl.attachShader(pr, sh(gl.FRAGMENT_SHADER, fs)); ["p", "t", "n"].forEach((a, i) => gl.bindAttribLocation(pr, i, a)); gl.linkProgram(pr); for (let i = 0; i < gl.getProgramParameter(pr, gl.ACTIVE_UNIFORMS); i++) { const u = gl.getActiveUniform(pr, i).name; U[u.replace("[0]", "")] = gl.getUniformLocation(pr, u); } return { pr, U }; };
  const SZ = 2048, SH = opt.shadow && gl.texStorage2D ? { ...opt.shadow, q: [] } : null, main = program(SH ? FS2 : FS), dp = SH && program(FSD); let U = main.U; gl.useProgram(main.pr);
  if (SH) { SH.tex = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, SH.tex); gl.texStorage2D(gl.TEXTURE_2D, 1, gl.DEPTH_COMPONENT24, SZ, SZ); for (const [k, v] of [[gl.TEXTURE_MIN_FILTER, gl.NEAREST], [gl.TEXTURE_MAG_FILTER, gl.NEAREST], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
    SH.fb = gl.createFramebuffer(); gl.bindFramebuffer(gl.FRAMEBUFFER, SH.fb); gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.TEXTURE_2D, SH.tex, 0); gl.bindFramebuffer(gl.FRAMEBUFFER, null); }
  const big = 65536, ix = new Uint16Array(big / 4 * 6); for (let i = 0, k = 0; k < big; k += 4) ix.set([k, k + 1, k + 2, k, k + 2, k + 3], (i++) * 6);
  const ib = gl.createBuffer(); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, ib); gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, ix, gl.STATIC_DRAW);
  gl.enable(gl.DEPTH_TEST); gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA); [0, 1, 2].forEach((i) => gl.enableVertexAttribArray(i));
  const meshes = new Map(), texs = new Map(); let bound = null, vp = null, eye = [0, 0, 0], ready = false;
  const upload = (a) => { const parts = []; for (let i = 0; i < a.length; i += big * 9) { const s = a.subarray(i, i + big * 9), b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, s, gl.STATIC_DRAW); parts.push([b, s.length / 9 / 4 * 6]); } return parts; };
  const params = () => { for (const [k, v] of [[gl.TEXTURE_MIN_FILTER, gl.NEAREST], [gl.TEXTURE_MAG_FILTER, gl.NEAREST], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v); };
  const V = {
    /** kreslení jen do rohu plátna (víc obrázků přes jedno WebGL) */ rect: null,
    gl, get ready() { return ready; }, get vp() { return vp; },
    env: { sunDir: norm([-.4, .8, -.6]), sun: [.5, .45, .4], sky: [.6, .55, .55], ground: [.4, .3, .28], fogC: [0, 0, 0], fog: [1e5, 2e5], lights: [], glow: 1, ...opt.env },
    add(name, arr) { meshes.set(name, upload(arr)); }, has(name) { return meshes.has(name); },
    /** vlastní textura (skin hráče): kreslí se s ní modely, kterým se předá její jméno */
    texture(name, src) { const t = texs.get(name) || gl.createTexture(); texs.set(name, t); gl.bindTexture(gl.TEXTURE_2D, t); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, src); params(); bound = t; },
    size(maxDpr = 2) { const d = Math.min(maxDpr, devicePixelRatio || 1), w = Math.round(canvas.clientWidth * d), h = Math.round(canvas.clientHeight * d); if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; } return w / Math.max(1, h); },
    camera(e, at, fovY, sx = 0) {
      eye = e; const asp = V.rect ? V.rect[0] / V.rect[1] : canvas.width / Math.max(1, canvas.height), f = 1 / Math.tan(fovY / 2), z = norm(sub(e, at)), x = norm(cross([0, 1, 0], z)), y = cross(z, x), n = 4, r = 4000;
      const A = f / asp, C = (r + n) / (n - r), D = 2 * r * n / (n - r), tx = -dot(x, e), ty = -dot(y, e), tz = -dot(z, e);
      vp = new Float32Array([x[0] * A, y[0] * f, z[0] * C, -z[0], x[1] * A, y[1] * f, z[1] * C, -z[1], x[2] * A, y[2] * f, z[2] * C, -z[2], tx * A, ty * f, tz * C + D, -tz]);
      if (sx) for (let i = 0; i < 16; i += 4) vp[i] += vp[i + 3] * sx;   // posun obrazu do strany
    },
    shine: 0,
    /** se stíny se kreslí až tady: nejdřív z pohledu slunce, potom doopravdy */
    begin() { if (SH) SH.q = []; else V.start(); },
    end() {
      if (!SH) return; const z = norm(V.env.sunDir), x = norm(cross([0, 1, 0], z)), y = cross(z, x), r = SH.r, c = SH.c, k = 1 / r, d = .5 / r;
      const M = new Float32Array([x[0] * k, y[0] * k, -z[0] * d, 0, x[1] * k, y[1] * k, -z[1] * d, 0, x[2] * k, y[2] * k, -z[2] * d, 0, -dot(x, c) * k, -dot(y, c) * k, dot(z, c) * d, 1]);
      gl.activeTexture(gl.TEXTURE1); gl.bindTexture(gl.TEXTURE_2D, null); gl.activeTexture(gl.TEXTURE0); gl.bindFramebuffer(gl.FRAMEBUFFER, SH.fb); gl.viewport(0, 0, SZ, SZ); gl.clear(gl.DEPTH_BUFFER_BIT); U = dp.U; gl.useProgram(dp.pr); gl.uniformMatrix4fv(U.vp, false, M); for (const a of SH.q) V.put(...a);
      gl.bindFramebuffer(gl.FRAMEBUFFER, null); U = main.U; gl.useProgram(main.pr); gl.activeTexture(gl.TEXTURE1); gl.bindTexture(gl.TEXTURE_2D, SH.tex); gl.activeTexture(gl.TEXTURE0); V.start(); gl.uniform1i(U.sm, 1); gl.uniformMatrix4fv(U.lvp, false, M); gl.uniform3fv(U.rim, V.env.rim || [0, 0, 0]);
      let s = -1; for (const a of SH.q) { if (a[6] !== s) gl.uniform1f(U.shine, s = a[6]); V.put(...a); }
    },
    start() {
      const E = V.env; const w = V.rect ? V.rect[0] : canvas.width, h = V.rect ? V.rect[1] : canvas.height; gl.viewport(0, 0, w, h); if (V.rect) { gl.enable(gl.SCISSOR_TEST); gl.scissor(0, 0, w, h); } gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
      gl.uniformMatrix4fv(U.vp, false, vp); gl.uniform3fv(U.eye, eye); for (const k of ["sunDir", "sun", "sky", "ground", "fogC"]) gl.uniform3fv(U[k], E[k]); gl.uniform2fv(U.fog, E.fog); gl.uniform1f(U.glow, E.glow); gl.uniform3f(U.tint, 1, 1, 1);
      const lp = new Float32Array(20).fill(1), lc = new Float32Array(15); E.lights.slice(0, 5).forEach((l, i) => { lp.set([...l.p, l.r], i * 4); lc.set(l.c, i * 3); }); gl.uniform4fv(U.lp, lp); gl.uniform3fv(U.lc, lc);
    },
    draw(name, p = [0, 0, 0], q = Q0, s = 1, tint = null, tex = null) { if (SH) SH.q.push([name, p, q, s, tint, tex, V.shine]); else V.put(name, p, q, s, tint, tex); },
    put(name, p, q, s, tint, tex) {
      const tx = tex ? texs.get(tex) : texs.get(""); if (tx !== bound) { gl.bindTexture(gl.TEXTURE_2D, tx); bound = tx; }
      let m = meshes.get(name); if (!m) meshes.set(name, m = upload(quads(name)));
      gl.uniform3fv(U.pos, p); gl.uniform4fv(U.q, q); if (Array.isArray(s)) gl.uniform3fv(U.scl, s); else gl.uniform3f(U.scl, s, s, s); if (tint && U.tint) gl.uniform3fv(U.tint, tint);
      for (const [b, c] of m) { gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 36, 0); gl.vertexAttribPointer(1, 2, gl.FLOAT, false, 36, 12); gl.vertexAttribPointer(2, 4, gl.FLOAT, false, 36, 20); gl.drawElements(gl.TRIANGLES, c, gl.UNSIGNED_SHORT, 0); }
      if (tint && U.tint) gl.uniform3f(U.tint, 1, 1, 1);
    },
    /** celé NPC; yaw = otočení, glass = kreslí jen průhledné díly */
    npc(id, t, pos, yaw = 0, k = 1, tint = null) {
      const P = npcPose(id, t), r = qAxis(0, 1, 0, yaw);
      for (const g of npcParts(id)) {
        const v = P[g], s = 2 * k; if (!v) { V.draw(`${id}.${g}`, pos, g === "ring" ? qMul(r, qAxis(0, 1, 0, t * 7.2)) : r, s, tint); continue; }
        const o = qRot(r, [v[0] * k, (v[1] + 1.6) * k, v[2] * k]); V.draw(`${id}.${g}`, [pos[0] + o[0], pos[1] + o[1], pos[2] + o[2]], qMul(r, [v[3], v[4], v[5], v[6]]), s, tint);
      }
    },
    /** svět -> pixely v plátně (CSS) */
    project(p) { const w = vp[3] * p[0] + vp[7] * p[1] + vp[11] * p[2] + vp[15]; return [(1 + (vp[0] * p[0] + vp[4] * p[1] + vp[8] * p[2] + vp[12]) / w) / 2 * (V.rect ? V.rect[0] : canvas.clientWidth), (1 - (vp[1] * p[0] + vp[5] * p[1] + vp[9] * p[2] + vp[13]) / w) / 2 * (V.rect ? V.rect[1] : canvas.clientHeight), w]; },
  };
  const im = new Image(); im.onload = () => { V.texture("", im); ready = true; opt.onReady?.(); }; im.src = VOX.atlas;
  return V;
}
export const calm = matchMedia("(prefers-reduced-motion:reduce)").matches;
/** smyčka, která běží jen když je plátno vidět; při omezeném pohybu nakreslí jeden snímek */
export function loop(canvas, view, frame) {
  let on = false, last = 0, raf = 0; const go = (n) => { raf = 0; if (!on) return; const dt = Math.min(.05, (n - last) / 1000 || 0); last = n; if (view.ready) frame(n / 1000, dt); if (!calm || !view.ready) raf = requestAnimationFrame(go); };
  new IntersectionObserver((e) => { on = e[0].isIntersecting && !document.hidden; if (on && !raf) raf = requestAnimationFrame(go); }, { rootMargin: "80px" }).observe(canvas);
  document.addEventListener("visibilitychange", () => { if (!document.hidden && on && !raf) raf = requestAnimationFrame(go); });
  if (calm) addEventListener("resize", () => requestAnimationFrame((n) => view.ready && frame(n / 1000, 0)));
}
