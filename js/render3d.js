// Jednoduchý 3D renderer na canvas: modely z resource packu serveru + postava s animacemi emotů z BetterModel.
import { RIG } from "./rig3d.js";
import { pixelHeadData } from "./util.js";


/* ---------- matice 4×4 (sloupcové pole 16 čísel) ---------- */
const I = () => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1];
function mul(a, b) { const o = new Array(16); for (let r = 0; r < 4; r++) for (let c = 0; c < 4; c++) { let s = 0; for (let k = 0; k < 4; k++) s += a[k * 4 + r] * b[c * 4 + k]; o[c * 4 + r] = s; } return o; }
const T = (x, y, z) => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, x, y, z, 1];
function RX(a) { const c = Math.cos(a), s = Math.sin(a); return [1, 0, 0, 0, 0, c, s, 0, 0, -s, c, 0, 0, 0, 0, 1]; }
function RY(a) { const c = Math.cos(a), s = Math.sin(a); return [c, 0, -s, 0, 0, 1, 0, 0, s, 0, c, 0, 0, 0, 0, 1]; }
function RZ(a) { const c = Math.cos(a), s = Math.sin(a); return [c, s, 0, 0, -s, c, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]; }
export const ap = (m, p) => [m[0] * p[0] + m[4] * p[1] + m[8] * p[2] + m[12], m[1] * p[0] + m[5] * p[1] + m[9] * p[2] + m[13], m[2] * p[0] + m[6] * p[1] + m[10] * p[2] + m[14]];
const D = Math.PI / 180;

const hex = (n) => [(n >> 16) & 255, (n >> 8) & 255, n & 255];

/* ---------- kde má který díl postavy kresbu ve skinu ---------- */
export const SKINMAP = {
  h_ph_head: [0, 0, 8, 8, 8, 0, 8], pc_chest: [16, 16, 8, 12, 4, 0, 4], pw_waist: [16, 16, 8, 12, 4, 4, 8], phip_hip: [16, 16, 8, 12, 4, 8, 12],
  pra_right_arm: [40, 16, 4, 12, 4, 0, 6], prfa_right_forearm: [40, 16, 4, 12, 4, 6, 12], pla_left_arm: [32, 48, 4, 12, 4, 0, 6], plfa_left_forearm: [32, 48, 4, 12, 4, 6, 12],
  prl_right_leg: [0, 16, 4, 12, 4, 0, 6], prfl_right_foreleg: [0, 16, 4, 12, 4, 6, 12], pll_left_leg: [16, 48, 4, 12, 4, 0, 6], plfl_left_foreleg: [16, 48, 4, 12, 4, 6, 12],
};

/* ---------- skin 64×64 vygenerovaný z nicku (čistý, bez cizích textur) ---------- */
const SKINS = new Map();
export function makeSkin(nick) {
  if (SKINS.has(nick)) return SKINS.get(nick);
  const hp = pixelHeadData(nick), px = new Array(4096), H2 = (c) => (typeof c === "number" ? c : c[0] === "#" ? parseInt(c.slice(1), 16) : (() => { const m = c.match(/\d+/g); return (+m[0] << 16) | (+m[1] << 8) | +m[2]; })());
  let h = 7; for (const ch of nick) h = (h * 31 + ch.charCodeAt(0)) >>> 0;
  const SH = [0x2f9fb6, 0xd84a3a, 0x3a7bd8, 0x3aa65a, 0x8a4ad8, 0xe0a020, 0x2a2a34], PA = [0x3b4aa8, 0x2a2a34, 0x5a4030, 0x30507a, 0x4a4a52];
  const shirt = SH[h % SH.length], pants = PA[(h >> 4) % PA.length], skin = H2(hp.skin), hair = H2(hp.hair), shoe = 0x3a3a40;
  const n = (c, k) => { const v = hex(c), f = (x) => Math.max(0, Math.min(255, Math.round(x * k))); return (f(v[0]) << 16) | (f(v[1]) << 8) | f(v[2]); };
  const rnd = () => ((h = (h * 1103515245 + 12345) >>> 0) / 4294967296);
  const fill = (x, y, w, hh, fn) => { for (let j = 0; j < hh; j++) for (let i = 0; i < w; i++) px[(y + j) * 64 + x + i] = fn(i, j); };
  // hlava: předek = obličej, vršek vlasy, boky a záda vlasy nahoře
  fill(8, 8, 8, 8, (i, j) => H2(hp.px[j * 8 + i]));
  fill(8, 0, 8, 8, () => n(hair, .9 + rnd() * .2)); fill(16, 0, 8, 8, () => n(skin, .85));
  fill(0, 8, 8, 8, (i, j) => j < 3 ? n(hair, .9 + rnd() * .2) : n(skin, .9 + rnd() * .1));
  fill(16, 8, 8, 8, (i, j) => j < 3 ? n(hair, .9 + rnd() * .2) : n(skin, .9 + rnd() * .1));
  fill(24, 8, 8, 8, (i, j) => j < 6 ? n(hair, .9 + rnd() * .2) : n(skin, .9));
  // tělo, ruce, nohy (box u,v,w,h,d)
  const part = (u, v, w, hh, d, col) => { fill(u + d, v, w, d, (i, j) => col(i, 0, true)); fill(u + d + w, v, w, d, (i, j) => col(i, hh - 1, true)); fill(u, v + d, d + w + d + w, hh, (i, j) => col(i, j, false)); };
  part(16, 16, 8, 12, 4, (i, j) => j > 10 ? n(pants, .9) : n(shirt, .88 + rnd() * .16));
  const arm = (i, j) => j < 4 ? n(shirt, .88 + rnd() * .16) : n(skin, .9 + rnd() * .1);
  part(40, 16, 4, 12, 4, arm); part(32, 48, 4, 12, 4, arm);
  const leg = (i, j) => j > 9 ? n(shoe, .9 + rnd() * .2) : n(pants, .85 + rnd() * .2);
  part(0, 16, 4, 12, 4, leg); part(16, 48, 4, 12, 4, leg);
  SKINS.set(nick, px); return px;
}

/* ---------- aury: přesný port Cosmetics.tickAuras (částice, 10× za sekundu, 1 blok = 16 jednotek) ---------- */
const B16 = 16;
export function emitAura(id, tk, P, out) {
  const t = tk * .18, M = Math.random;
  const add = (type, x, y, z, o = {}) => out.push({ type, p: [P[0] + x * B16, y * B16, P[2] + z * B16], v: o.v || [0, 0, 0], l: 1, d: 1 / (o.life || 20), col: o.col, sz: o.sz || 1 });
  const dust = (x, y, z, col, sc, life = 22, sp = 0) => add("dust", x + (M() - .5) * sp, y, z + (M() - .5) * sp, { col, sz: sc, life: life * (.6 + M() * .8) });
  if (id === "ORBIT") for (let k = 0; k < 3; k++) { const an = t + k * Math.PI * 2 / 3; add("rod", Math.cos(an) * 1.1, 1 + Math.sin(t * .7 + k) * .5, Math.sin(an) * 1.1, { life: 34, v: [0, -.002, 0] }); }
  else if (id === "HALO") for (let k = 0; k < 10; k++) { const an = t + k * Math.PI / 5; dust(Math.cos(an) * .45, 2.25, Math.sin(an) * .45, "#ffe15a", .8, 12); }
  else if (id === "FLAMES") for (let k = 0; k < 2; k++) { const an = t * 1.4 + k * Math.PI, y = (tk * .04 + k) % 2; add("flame", Math.cos(an) * .8, y, Math.sin(an) * .8, { life: 14, v: [0, .004, 0] }); }
  else if (id === "STORM") {
    for (let n = 0; n < 2; n++) dust(Math.cos(t) * .9, 2.6, Math.sin(t) * .9, "#5a5a6e", 1.8, 30, .5);
    if (tk % 4 === 0) for (let n = 0; n < 2; n++) {
      let x = Math.cos(M() * 6.283) * .5, y = .2 + M() * 1.6, z = Math.sin(M() * 6.283) * .5; const ang = M() * 6.283, dx = Math.cos(ang) * .18, dz = Math.sin(ang) * .18; x = Math.cos(ang) * .5; z = Math.sin(ang) * .5;
      for (let seg = 0; seg < 4; seg++) {
        const qx = x + dx + (M() - .5) * .25, qy = y - .22 - M() * .12, qz = z + dz + (M() - .5) * .25;
        for (let i = 0; i <= 4; i++) add("spark", x + (qx - x) * i / 4, y + (qy - y) * i / 4, z + (qz - z) * i / 4, { life: 6 });
        x = qx; y = qy; z = qz;
      }
    }
  }
  else if (id === "GALAXY") for (let k = 0; k < 3; k++) { const an = t * 1.2 + k * 2.1, y = (tk * .03 + k * .7) % 2.2, rr = .5 + y * .35; dust(Math.cos(an) * rr, y, Math.sin(an) * rr, k % 2 ? "#50a0ff" : "#9650ff", 1.1, 26); }
  else if (id === "LOVE") {
    for (let k = 0; k < 2; k++) { const an = t * 1.3 + k * Math.PI; add("heart", Math.cos(an) * .8, .6 + (tk * .04 + k) % 1.6, Math.sin(an) * .8, { life: 22, v: [0, .006, 0] }); }
    if (tk % 8 === 0) for (let n = 0; n < 4; n++) dust(0, 2.3, 0, "#ff5a96", 1.2, 22, .6);
  }
  else if (id === "SAKURA") add("leaf", (M() - .5) * 1.4, 2.3, (M() - .5) * 1.4, { life: 60, v: [(M() - .5) * .004, -.016, (M() - .5) * .004] });
  else if (id === "FROST") for (let k = 0; k < 2; k++) { const an = -t + k * Math.PI, y = .2 + (tk * .03 + k) % 2; add("snow", Math.cos(an) * .9, y, Math.sin(an) * .9, { life: 30, v: [0, -.004, 0] }); }
}
/* originální textury částic z Minecraftu 1.21 (assets/minecraft/textures/particle) */
const PTX_SRC = {
  glitter: ["data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAE0lEQVR4XmNgGITg/////+nsLADFUQP9uE9MVgAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAH0lEQVR4XmNgoD/4////f2RbmZA5MEl0RSgAryRZAAATYQ/zy/2AgQAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAIklEQVR4XmNgoDlgRLbh/////2F8RkZGsBwTIScQVEA5AABdaQQG3QX1mAAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAL0lEQVR4XmNgoDr4////f2RDmZA5MElkRXAF6DphfLgCRkZGRmTT0PlwgG4SQQAAp50X9/Bb8AMAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAALklEQVR4XmNgoBQwIhvw/////zA+IyMjWI4JJoAsCQIwPlwBLkC8Apid6G4gCAB0iwwKAYBAPAAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAOElEQVR4XmNgIBX8////P7IeJmQOTBJZEVwBuk4YnxFkArokhhWMjIxghegAJA63Al0RLk0Y1gEArNsb/nNDDL8AAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAALklEQVR4XmNgoBQwIhvw/////zA+IyMjWI4JJoAsCQIwPlwBLkC8Apid6G4gCAB0iwwKAYBAPAAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAOElEQVR4XmNgIBX8////P7IeJmQOTBJZEVwBuk4YnxFkArokhhWMjIxghegAJA63Al0RLk0Y1gEArNsb/nNDDL8AAAAASUVORK5CYII="],
  generic: ["data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAE0lEQVR4XmNgGITg/////+nsLADFUQP9uE9MVgAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAF0lEQVR4XmNgoC/4////f4I2EqWIugAAHSQH+QJ/ttEAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAG0lEQVR4XmNgoC/4////f4I2ghQRpRAnIFk3AI7OD/GjaMWnAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAJElEQVR4XmNgoAn4////f6wG45RABiBFyAqZ0CUJupkoa5ABAJvAF+v68gERAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAKElEQVR4XmNgoCr4////f5CBMBoDgCRwSsIAuiImZGOQdeO1hiSPAQDf0CPfOQEjJwAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAALElEQVR4XmNgoCr4////f5CBMBoDgCRwKkKWQDaBEdkYdKMZGRkR8gTtxwUAqO8r2v+33F0AAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAANElEQVR4XmNgIBX8////P1Y9IAmYJLIiRmTVMAlGRkZGFJPQdRM0AQZAJsE56PZjdSw2QQB5YzvP21LuugAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAPElEQVR4Xm2OMQ4AMAgCpf//M40DDWKZFOW0ykSS3j/5oGtpLLs5SL90Jwcl0x46ugMASVs/CL1OpOGkC1+SZ58Z6iKqAAAAAElFTkSuQmCC"],
  cherry: ["data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAMAAAADCAYAAABWKLW/AAAAIklEQVR4XmNkYGBg+L7zzv8f7z4yMIIYIAEQYIIxON1VGAEaYgpn7kaiqQAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAMAAAADCAYAAABWKLW/AAAAIElEQVR4XmNkYGBgeDHz8H+GTz8ZGMEMKGCCMSTSbRkB73EJMxQS3oAAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAMAAAADCAYAAABWKLW/AAAAIklEQVR4XmNkYGBgeFC27v+vrz8YGEEMkAAIMMEYCl1BjAD/hQnvv0n+EAAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAMAAAADCAYAAABWKLW/AAAAIElEQVR4XmNkYGBg+L7zzn8QzQRjgDk/3n0EMzjdVRgB508KaBHFtXcAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAMAAAADCAYAAABWKLW/AAAAIElEQVR4XmNkYGBgeDHz8H8QzQRjgDkMn36CGRLptowAzQUJNJt11JQAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAMAAAADCAYAAABWKLW/AAAAIElEQVR4XmNkYGBgeFC27j+IZoIxwJxfX3+AGQpdQYwAy2EJ8LiXjUgAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAMAAAADCAYAAABWKLW/AAAAJElEQVR4XmP4vvPOfxBmYGBgYAIRIAASYOJ0V2EEcX68+8gAADkDDfKMH3DoAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAMAAAADCAYAAABWKLW/AAAAI0lEQVR4XmN4MfPwfxBmYGBgYAIRIAASYJJIt2UE8z79ZAAAIDsMdvP3s+AAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAMAAAADCAYAAABWKLW/AAAAJElEQVR4XmN4ULbuPwgzMDAwMIEIEAAJMCl0BTGCOL++/mAAABGEDPJfa3qLAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAMAAAADCAYAAABWKLW/AAAAJElEQVR4XmN4v/zs/+877/xnYGBgYIQxQICJ012FEcxiYGAAAEbPCvHPGzYIAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAMAAAADCAYAAABWKLW/AAAAJElEQVR4XmN40b3n/4uZh/8zMDAwMMIYIMAkkW7LCGYxMDAAADJvCnWzQuvYAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAMAAAADCAYAAABWKLW/AAAAI0lEQVR4XmO4lb3s/4Oydf8ZGBgYGGEMEGBS6ApiBLMYGBgAHTAJ8QJe7/kAAAAASUVORK5CYII="],
  note: ["data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAATUlEQVR4XmNgQAObN2/+P2nSpP8wYSZ0BSBw7do1BmRFKABkAkggMDAQbgoKQNeJ1QpkQLyCz58//wfZD3IgMmCBcUpLSxlevnyJ4SkAA0kgXDhRebAAAAAASUVORK5CYII="], soul: ["data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAARElEQVR4XmNgQAKMfZP/I/NBgAlFQFISqyI4SPj66z/j8jUopqCagA+AdIJMAGGs6kASIIDNGjCAKYApwjAF2QpkhwIAxdk5ykZxXE0AAAAASUVORK5CYII="], glint: ["data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAATklEQVR4XmNgQAbTBP+j8BkYGJhQBGQl0eWRFIB0iykzoJvCAhYA6QRJynpCTNh89z/D4+cMDFnvGRFGghSe9P2PzR0IsFmLgCNBxpIKAGI4FqGbFJg3AAAAAElFTkSuQmCC"],
  spell: ["data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAHElEQVR4XmNgoC/4////f5CNMBorIEoSryKSAQDWohPt8MUMYgAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAI0lEQVR4XmNgoC/4/////3PnzoGo/1hthkmCaKwKCJpAFgAA4gwhkadeC+kAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAALUlEQVR4XmNgoBr4////f2TD0PlgABI8d+4ciEJRDAcwSRCN1Wl4TSDKDdgAAPNdMYFSs0fZAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAALElEQVR4XmNgoBr4/////3Pnzv0HGQiiQQDFcJggMo1hO9GSyNbBAUE34AIACkBMyZVICzEAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAMElEQVR4XmNgIAb8////PzZ1KOIgzrlz58AKQTSGJpggMo1hKtGSyNbBAV434PMFABuRXLlnjZrhAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAMElEQVR4XmNgIAb8////PzZ1KOIgzrlz58AKQTSGJpggMo1hKtGSyNbBAV434PMFABuRXLlnjZrhAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAMElEQVR4XmNgIAb8////PzZ1KOIgzrlz58AKQTSGJpggMo1hKtGSyNbBAV434PMFABuRXLlnjZrhAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAMElEQVR4XmNgIAb8////PzZ1KOIgzrlz58AKQTSGJpggMo1hKtGSyNbBAV434PMFABuRXLlnjZrhAAAAAElFTkSuQmCC"],
  sculk: ["data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAh0lEQVR4XmNgGAXDADDi8gOvkPh/Fk4usPSf798YPr97iVUtEzYDYJq/8AuCMcggkBg2tVgNAGn4+vk9XD2IDXMNOsBqAAj8l1GCq0VmE2UAyM8gwPjkHhjjA1hdgB5gPB/fM7x/ep/4QAQBkCYYgLkIG2DBKgqNOm5eQXg0kgVAUYcr+mAAAPEhLzxkOaBNAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAApUlEQVR4XmNgGPKAEZcPBKUV/4Pk/nz/xvD53Uuc6piwGQDS/PXze4Yv/IIMLJxcDLxC4mDDsAEMk0GaQRphgOfjezATl0swXADSzPjkHtwAkEvwAaxeAAGYIf9llMB8kFewAQwDYE7G5gWiDAD5lZsXEQaEYgJr9IBCHdnJ75/eJy0aYbYi0yQDNj6B//jiHwZwxgII/Pzzk2SLUQDIFZSZQAQAAIWGQBwU/NhAAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAl0lEQVR4XmNgGPKAEZcPWLWM/oPkeD6+Z/jz/RvD53cvsaplwmYATDPjk3sMX/gFGVg4uRh4hcTBBqIDDAOQFf6XUSIYxFhdALIZHYBcQZQL0AEoDPABrC6AOR1ZMyggsQEWbILoGn/++cnw69MHrLGA1QAYwBd9eAEoJgSlFbFGG0bgYjMJ5GSG7/gtIQjY+ASIcsHAAwAvbDLCN+JfWwAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAlUlEQVR4XmNgGAWMuIKAV0j8P0iOhZMLrOT90/tY1TJhMwCk+eefnwwg/IVfkOHr5/cMgtKKYAPRAYapIIUgDf9llDAU83x8j+ESrC7g5hUkOnIxDPjz/RtYM8g2EIYBEBsmhwxYcFkFUvz53UtG3u/f/oMCEsQHhQk6wHABSBOyTcj8X58+4Iw1DMDGJ4A11EcBJgAAM5hEGeIJWzQAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAp0lEQVR4XmNgGAWM2IKAjU/gPzsLO4rU53cvsaplQjcAWTMLJxcYgwCvkPh/bJZhGACzGdnGHxLSDD///MRqCIYBIIUgzYLSimAbv/ALgi3+L6OENcIxDICBP9+/YWgAuQQdYBjw69MHrIHF+OQeVhewYBVlYAB7heE7A8Ofnm6wEpbmNgaej+8Z3qNpwGkA2CV8Av+5HtxjYJsyHazt/dP7WF030gEAyro0aOxFgwkAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAkElEQVR4XmNgGAWM2IKAjU/gP0ycnYUdzPz87iVWtUzYDPj16QNYMUwzCPAKicMNRQZYDQABmCEsnFxgjMsQFlyxCLIRphEEkNnIAKcBMA1f+AXh6jlePMVlHyoA2S4orfifcfma/6AAhdHYwgGnC0Ag3s+PYSHDHOJsRQcg20A2s2oZgW0GuYhkk8jWOLQAAOlQJ52/atxEAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAqklEQVR4XmNgGAWM+IKAjU/gP7L8r08f8KrHCUAG8QqJoxgGA0zYdCV8/fWfcfkasAZBacX/7CzsYGXoLsIKQJphAGQIyAAQBrkAlytQAEgTDMBcgmwIuq1YvcDOL8iQ+O03wzJJMbD6L/yC2J3LwIBpgEBJKcN/GSWGhZs2gWlkwMLJhWEQ1mgB+fXnn59gxSBDeD6+B7PfP72PoR5nvCIHGMhmbJqHCQAAvb5MyQ5jh14AAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAlElEQVR4XmNgGLQg4euv/yAAokl2JBufAFgzDOAzhAnddJDinx/fg4XZ+QXh0oLSilhdwoLNeTCNUc9fMTCtWAtWwgIy7Ol9bMpRAePyNf9BXgBhEJtVywhM43IBVgBSjGwASZpBAGQryAAQDdPMKySONQwYcXkK2dY/37+BlX1+9xJDPUYswMD7p/fBivFpHgVUAgDokVFXUPCx0gAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAaklEQVR4XmNgoBVI+PrrPwiAaJLtAGli4xMAGwCiSTaEcfkasGYYwGcAEy7nsfMLgjEILNy0CacvsBrwPzKE8ffMOWBNid9+kxwEYCAorfgf5BUQJs8EBgZwWIAMItsAijTDAFUMGQU0BgBhMT27T4HQsgAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAS0lEQVR4XmNkwAESvv76D5NawM3GiEsdVgDSzMYn8B8EQDSyYUQBxuVrwJpgAMQnSiMyAGkiy3ZkADKALNthgBjNTCT7bRSMAloAAM6/LVuGBPc4AAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAANUlEQVR4XmNgwAESvv76D8K45GGACZ+CZZJiYIPwqcEL/v//T1AzXhckfvtNtuWjYBSMNAAAehMREm5FJnMAAAAASUVORK5CYII="],
  sga: ["data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAJ0lEQVR4XmNggIL/UADjowCQHLJCDEXICtABE1YjkQAVFOCznygAAJ8GF/EBaiSRAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAJElEQVR4XmNggIL/////h7GRARM2QeoqQAG43IFXEQtRuvABAAsgD/sgn7U7AAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAIUlEQVR4XmP4////fwaKACETmAiZDlZAyBS8CghaQRAAAIXoD/eV+M9vAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAJElEQVR4XmP8////fwY0wMjIyIguhhuATMBmCgYgWhFRCqkLAB6eF+5hLDc5AAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAKUlEQVR4XmP4////fwYkgM7HFEADTOgCA6CAEcPVDAwMjIyMjITcBgcAdtQP/vwqocsAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAHklEQVR4XmP8////fwY0wMjIyIguhhvATECnhxQAANmqD/YB02bGAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAIklEQVR4XmNggIL/////h7GRARM2QZIUsOAyGgPQzg0EAQBmUgwBU6DQcQAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAJklEQVR4XmP8////fwY0wMjIyIguhhMwEm0CNoUgwETILsoVEAQAkKUMBZmnjEIAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAHElEQVR4XmP4////fwY8gAmfJAgQVEAYDAI3AAAb6ggBpEAITQAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAHklEQVR4XmP4////fwY8gAmfJHGAkBWEASETKHckAB2wC/kEAnrDAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAIklEQVR4XmNggIL/////h7GRARM2QdIUoBuNyyoauoEgAACs3A/7ZP26ewAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAIklEQVR4XmP4////fwY8gAkmh1Mh0SbgAnArCCog2w0EAQDvrBP1IlF4yQAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAIklEQVR4XmP4////fwYkgM7HAOgKmDCVoAI6KGAh6GpCAAA3LA/9E9gKzwAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAJUlEQVR4XmP4////fwYoQGbDABOcRQzAZgIc4JIkzgqyjCYaAACpCxftl8/XMwAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAALElEQVR4XmP8////fwYkwMjIyIjMRwHoikGACadqdIBNN/Em4NINBngliQEATtwT9qGdXbAAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAKklEQVR4XmP4////fwYGBgYYjRPgUsBESCcTbjMhgKACgo6Dm0DILTgBAOFuF/H7GWZDAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAKklEQVR4XmNggIL/////h7FJAozYdDIyMjLiNAVdAxMh+wgqYCHb9TAAAEmsD/7I2L8wAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAFklEQVR4XmP4////fwYoQGYPLUCxLwC/xw/xZy6CGgAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAIElEQVR4XmP4////fwY8gAmfJAgQp4CQNXgVEGcFRQAAhOgL/3T+3g0AAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAJ0lEQVR4XmP8////fwY0wMjIyIguBgfoGphwqoQCyhWQDrD5Ci8AACgGDACSG3ajAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAIUlEQVR4XmNgoAr4////f5BBMJokwIhNFyMjIyNJplAGAN3JC/qZDqmNAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAJklEQVR4XmNggIL/////h7GRARM2QeoqYMRmNyMjIyMhq+GAchMA/DYMBeyTK4IAAAAASUVORK5CYII=","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAGUlEQVR4XmNgoBr4////f6oZhgrQjaa+VQCtoQv1CMw/MAAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAJUlEQVR4XmP4////fwYkgM5HAdgkmVCV4AEkGw0DhK3AazQxAACfnhftZayEGgAAAABJRU5ErkJggg==","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAHklEQVR4XmP4////fwYGBgYYjQ6YMETQwJBQQBAAAAxqCAWwK89vAAAAAElFTkSuQmCC","data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAJElEQVR4XmNggIL/////h7ExAEwSqyJ0QXQ+E05joYAOCggCAKreE/Ul/MDOAAAAAElFTkSuQmCC"],
  flame: ["data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAARUlEQVR4XmNgQAL/GUAIFTChcLPAKjAUwcH/Gwz//2ehKkA1AR8A6QSbcAOHFWDJr8cgipCswbRC9hgDQx4Wu5CtQDYBACNIKVn+pWopAAAAAElFTkSuQmCC"], heart: ["data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAX0lEQVR4XmNgIAZc1tL6D8Iwtch8RhBHJyqK4eOLFwyP9+0Dqzn94QOYfv3rFwMLiAGThEkgA7AJyLpgAKQbBJh0r11jRHcnTLL8zRtGuGSniAjckSAAksTwIEgRukIAWZw0No3q2mIAAAAASUVORK5CYII="], glow: ["data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAx0lEQVR4XjVPuQ2FUAzz4z4aGgZgA6gYAomKaViBhhFYgAkYgYolOAsaQIBA+cpD31ISRbGdRKRpinmecV0XmqahJEmEqqoQQuB9X2iczvMEw/M8SWSCYRiyV/q+h67rqKqKeFgUBbHovm9M0wSM40jrutIfwzDQsizUdR2FYQgRxzGe50FZlhQEAdq2RZ7nwrIsaJoGEUURbNvGcRyo65qyLBNEBEVRvvB9H/u+y6u5Mljpui4cx/lWsMO2bZLEatM05Yvs8AONDWrqiDtPSAAAAABJRU5ErkJggg=="],
};
const PTX = typeof Image === "undefined" ? {} : Object.fromEntries(Object.entries(PTX_SRC).map(([k, a]) => [k, a.map((s) => { const i = new Image(); i.src = s; return i; })]));
const TINT = new Map();
function tinted(img, col) {
  const k = img.src.length + img.src.slice(-24) + col; let c = TINT.get(k); if (c) return c;
  c = document.createElement("canvas"); c.width = img.width; c.height = img.height; const x = c.getContext("2d");
  x.drawImage(img, 0, 0); x.globalCompositeOperation = "multiply"; x.fillStyle = col; x.fillRect(0, 0, c.width, c.height);
  x.globalCompositeOperation = "destination-in"; x.drawImage(img, 0, 0); TINT.set(k, c); return c;
}
/* typ částice → [sada textur, velikost v 1/16 bloku, barva (tint), snímky podle stáří] */
export const TRAILP = { FLAME: "flame", HEARTS: "heart", NOTES: "note", STARS: "rod", SOUL: "soul", CHERRY: "leaf", COSMIC: "witch", RAINBOW: "rainbow", SNOW: "snow", ELECTRIC: "spark", CLOUD: "cloud", SCULK: "sculk", ENCHANT: "sga", GLOW: "glowp", PORTAL: "portal", TOTEM: "totem", HAPPY: "happy" };
const PK = { note: ["note", 2.4, "tint"], soul: ["soul", 2.4], witch: ["spell", 2.2, "#a35ad8", 1], rainbow: ["generic", 2, "tint", 1], cloud: ["generic", 3.4, "#ffffff", 1], sculk: ["sculk", 3, null, 1], sga: ["sga", 1.8, "#e8e0ff"], glowp: ["glow", 2.2, "#5ef0c8"], portal: ["generic", 1.8, "#9a4cff", 1], totem: ["glitter", 2.4, "tint", 1], happy: ["glint", 2, "#68e85a"], rod: ["glitter", 2.8, null, 1], flame: ["flame", 2.4], heart: ["heart", 3.2], snow: ["generic", 2.2, "#f2f8ff", 1], leaf: ["cherry", 1.7], spark: ["glow", 2, "#fff6c8"], dust: ["generic", 1.9, null, 1] };
export function drawParticle(cx, x, y, sc, a) {
  const [set, U, tint, aged] = PK[a.type], arr = PTX[set]; if (!arr) return;
  const img = aged ? arr[Math.min(arr.length - 1, Math.floor((1 - a.l) * arr.length))] : arr[a.f ?? (a.f = Math.random() * arr.length | 0)];
  if (!img.complete || !img.width) return;
  const s = Math.max(2, Math.round(U * a.sz * sc)), col = a.type === "dust" || tint === "tint" ? a.col : tint;
  cx.imageSmoothingEnabled = false; cx.globalAlpha = a.type === "leaf" ? Math.min(1, a.l * 3) : 1;
  cx.drawImage(col ? tinted(img, col) : img, Math.round(x - s / 2), Math.round(y - s / 2), s, s);
  cx.globalAlpha = 1;
}

/* ---------- postava ---------- */
const BONE = RIG.bones;
/* čtyři emoty, které hra dělá vestavěnou pózou (plavání, let, sezení, smrt): stejný pohyb pro postavu na webu */
const wave = (len, n, f) => Array.from({ length: n + 1 }, (_, i) => { const t = i / n * len, k = Math.min(1, t / .35, (len - t) / .35); return [t, ...f(t).map((v) => v * k)]; });
const hold = (len, v, a = .4) => [[0, 0, 0, 0], [a, ...v], [len - a, ...v], [len, 0, 0, 0]];
Object.assign(RIG.anims, {
  swim: { len: 3.6, t: { player_root: { rotation: wave(3.6, 24, (t) => [-88, 0, Math.sin(t * 5.2) * 9]), position: wave(3.6, 24, (t) => [0, -5 + Math.sin(t * 2.6) * 1.2, 0]) }, h_ph_head: { rotation: hold(3.6, [62, 0, 0]) },
    pra_right_arm: { rotation: wave(3.6, 36, (t) => [100 + Math.cos(t * 5.2) * 75, 0, 14 + Math.sin(t * 5.2) * 18]) }, pla_left_arm: { rotation: wave(3.6, 36, (t) => [100 - Math.cos(t * 5.2) * 75, 0, -14 + Math.sin(t * 5.2) * 18]) },
    prfa_right_forearm: { rotation: wave(3.6, 36, (t) => [18 + Math.sin(t * 5.2) * 18, 0, 0]) }, plfa_left_forearm: { rotation: wave(3.6, 36, (t) => [18 - Math.sin(t * 5.2) * 18, 0, 0]) },
    prl_right_leg: { rotation: wave(3.6, 48, (t) => [Math.sin(t * 13) * 20, 0, 0]) }, pll_left_leg: { rotation: wave(3.6, 48, (t) => [-Math.sin(t * 13) * 20, 0, 0]) }, prfl_right_foreleg: { rotation: wave(3.6, 48, (t) => [-10 + Math.sin(t * 13 - 1) * 12, 0, 0]) }, plfl_left_foreleg: { rotation: wave(3.6, 48, (t) => [-10 - Math.sin(t * 13 - 1) * 12, 0, 0]) } } },
  fly: { len: 3.6, t: { player_root: { rotation: wave(3.6, 24, (t) => [-76 + Math.sin(t * 1.75) * 8, 0, Math.sin(t * 3.5) * 22]), position: wave(3.6, 24, (t) => [Math.sin(t * 3.5) * -3, -1 + Math.sin(t * 3.5 + 1) * 2.4, 0]) }, h_ph_head: { rotation: hold(3.6, [52, 0, 0]) },
    pra_right_arm: { rotation: hold(3.6, [0, 0, 88]) }, pla_left_arm: { rotation: hold(3.6, [0, 0, -88]) }, prl_right_leg: { rotation: hold(3.6, [0, 0, 6]) }, pll_left_leg: { rotation: hold(3.6, [0, 0, -6]) } } },
  sit: { len: 4, t: { player_root: { position: [[0, 0, 0, 0], [.35, 0, -8.6, 0], [.48, 0, -9.7, 0], [.6, 0, -9.3, 0], [3.5, 0, -9.3, 0], [4, 0, 0, 0]] }, prl_right_leg: { rotation: hold(4, [86, 0, 13]) }, pll_left_leg: { rotation: hold(4, [86, 0, -13]) }, prfl_right_foreleg: { rotation: wave(4, 32, (t) => [-4 + Math.max(0, Math.sin(t * 5)) * 12, 0, 0]) }, plfl_left_foreleg: { rotation: wave(4, 32, (t) => [-4 + Math.max(0, -Math.sin(t * 5)) * 12, 0, 0]) },
    pra_right_arm: { rotation: hold(4, [-28, 0, 16]) }, pla_left_arm: { rotation: hold(4, [-28, 0, -16]) }, pw_waist: { rotation: hold(4, [9, 0, 0]) }, h_ph_head: { rotation: wave(4, 16, (t) => [-6, Math.sin(t * 1.9) * 26, 0]) } } },
  dead: { len: 3.4, t: { player_root: { rotation: [[0, 0, 0, 0], [.25, 0, 0, -9], [.72, 0, 0, 92], [.86, 0, 0, 84], [1, 0, 0, 90], [2.8, 0, 0, 90], [3.4, 0, 0, 0]], position: [[0, 0, 0, 0], [.25, 0, 0, 0], [.72, 0, -13.2, 0], [2.8, 0, -13.2, 0], [3.4, 0, 0, 0]] }, h_ph_head: { rotation: [[0, 0, 0, 0], [.3, 16, 0, 8], [.9, -6, 0, 14], [2.8, -6, 0, 14], [3.4, 0, 0, 0]] },
    pra_right_arm: { rotation: [[0, 0, 0, 0], [.3, 70, 0, 20], [.95, 24, 0, 8], [2.8, 24, 0, 8], [3.4, 0, 0, 0]] }, pla_left_arm: { rotation: [[0, 0, 0, 0], [.3, 40, 0, -40], [.95, 34, 0, -30], [2.8, 34, 0, -30], [3.4, 0, 0, 0]] }, prl_right_leg: { rotation: hold(3.4, [16, 0, 0], .8) }, pll_left_leg: { rotation: hold(3.4, [-10, 0, 0], .8) }, plfl_left_foreleg: { rotation: hold(3.4, [-24, 0, 0], .8) } } },
});
export const BONES = RIG.bones;
function sample(keys, t) {
  if (!keys || !keys.length) return null;
  if (t <= keys[0][0]) return keys[0].slice(1);
  for (let i = 1; i < keys.length; i++) if (t <= keys[i][0]) {
    const a = keys[i - 1], b = keys[i], k = (t - a[0]) / (b[0] - a[0] || 1), e = k * k * k * (k * (k * 6 - 15) + 10);
    return [a[1] + (b[1] - a[1]) * e, a[2] + (b[2] - a[2]) * e, a[3] + (b[3] - a[3]) * e];
  }
  return keys[keys.length - 1].slice(1);
}
export function boneMats(anim, t, extra = {}, wgt = 1) {
  const tr = anim ? RIG.anims[anim]?.t || {} : {}, mats = {};
  const get = (n) => {
    if (mats[n]) return mats[n];
    const b = BONE[n], parent = b.p ? get(b.p) : I(), o = b.o, ch = tr[n] || {};
    const r = (sample(ch.rotation, t) || [0, 0, 0]).map((v) => v * wgt), p = (sample(ch.position, t) || [0, 0, 0]).map((v) => v * wgt);
    if (extra[n]) { r[0] += extra[n][0]; r[1] += extra[n][1]; r[2] += extra[n][2]; }
    let m = mul(parent, T(o[0] - p[0], o[1] + p[1], o[2] + p[2]));
    m = mul(m, mul(RZ(r[2] * D), mul(RY(-r[1] * D), RX(r[0] * D))));
    return (mats[n] = mul(m, T(-o[0], -o[1], -o[2])));
  };
  for (const n in BONE) get(n);
  return mats;
}
export const EMOTE_LEN = Object.fromEntries(Object.entries(RIG.anims).map(([k, v]) => [k, v.len]));
