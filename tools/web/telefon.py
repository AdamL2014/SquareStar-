# Mobil vpravo na obrazovce: 16 řádků po 9 px, kreslený 4× jemněji. Tři telefony: ultra (90 px), fold (180 px, dva displeje), klasik (tlačítkový, 90 px).
# python3 telefon.py <složka packu> [nahled.png]   → font squarestar:telefon a src/main/resources/telefon.txt (jméno|znak,odsazení,šířka;…)
# 3D ikonky: vlastní hranaté modely (tools/npc3d/ikony.py a mobil.py)
import sys, os, json, math, random
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter
R = sys.argv[1]; HERE = os.path.dirname(os.path.abspath(__file__)); T = R + '/assets/squarestar/textures/font/telefon/'; os.makedirs(T, exist_ok=True); [os.remove(T + f) for f in os.listdir(T)]; A_ = R + '/assets/squarestar/'
W, H, ROW, S = 90, 144, 9, 4; hx = lambda s: tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)); prov = []; meta = []; cp = [0xE000]
def one(f, im, asc, sc):
    q = im
    q.save(T + f, optimize=True); im = q.convert('RGBA'); c = chr(cp[0]); cp[0] += 1; prov.append({'type': 'bitmap', 'file': f'squarestar:font/telefon/{f}', 'height': im.height // sc, 'ascent': asc, 'chars': [c]}); a = np.array(im)[..., 3]; return c, int(.5 + (np.where(a.max(0) > 0)[0].max() + 1) / sc)
def glyph(name, im, asc, sc=S, full=False):
    """obrázek → znaky; hra unese nejvýš 256×256, širší se rozdělí po 45 px a prázdný okraj vlevo se uřízne"""
    im = im.convert('RGBA'); step = 45 * sc if im.width > 250 else im.width; out = []
    for i in range(0, im.width, step):
        p = im.crop((i, 0, min(im.width, i + step), im.height)); a = np.array(p)[..., 3]; c = np.where(a.max(0) > 0)[0]
        if not len(c): continue
        l = 0 if full else c.min() // sc * sc; p = p.crop((l, 0, p.width, p.height)); g, w = one(f'{name}_{i // step}.png' if im.width > step else f'{name}.png', p, asc, sc); out.append(f'{ord(g):x},{(i + l) // sc},{w}')
    meta.append(name + '|' + ';'.join(out))
def rows(name, im): [glyph(f'{name}_{i}', im.crop((0, i * ROW * S, im.width, (i + 1) * ROW * S)), 8) for i in range(im.height // (ROW * S))]
def cut(name, im): rows(name, im)
def mix(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))
# ---------- kreslení v poli (souřadnice v pixelech hry, 4 body na pixel) ----------
def grid(w, h): y, x = np.mgrid[0:int(h * S), 0:int(w * S)]; return (x + .5) / S, (y + .5) / S
def rr(x, y, x0, y0, x1, y1, r): qx = np.abs(x - (x0 + x1) / 2) - (x1 - x0) / 2 + r; qy = np.abs(y - (y0 + y1) / 2) - (y1 - y0) / 2 + r; return np.hypot(np.maximum(qx, 0), np.maximum(qy, 0)) + np.minimum(np.maximum(qx, qy), 0) - r
def aa(d): return np.clip(.5 - d * S, 0, 1)
C = lambda s: np.array(hx(s) if isinstance(s, str) else s, float)
def lerp(a, b, t): t = np.clip(t, 0, 1)[..., None]; return C(a) * (1 - t) + C(b) * t if not isinstance(a, np.ndarray) or a.ndim < 3 else a * (1 - t) + (b if isinstance(b, np.ndarray) and b.ndim == 3 else C(b)) * t
class Pl:
    def __init__(s, w, h): s.x, s.y = grid(w, h); s.c = np.zeros(s.x.shape + (3,)); s.a = np.zeros(s.x.shape)
    def put(s, m, col, k=1.):
        m = np.clip(m * k, 0, 1); col = col if isinstance(col, np.ndarray) and col.ndim == 3 else np.broadcast_to(C(col), s.c.shape); na = m + s.a * (1 - m); s.c = np.where(na[..., None] > 0, (col * m[..., None] + s.c * (s.a * (1 - m))[..., None]) / np.maximum(na, 1e-6)[..., None], 0); s.a = na; return s
    def img(s): return Image.fromarray(np.dstack([np.clip(s.c, 0, 255), np.clip(s.a * 255, 0, 255)]).astype(np.uint8), 'RGBA')
def blur(a, r): return np.array(Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(r * S)), float) / 255
# ---------- tapety (w = šířka) ----------
rnd = random.Random(5); ST = [(rnd.random(), rnd.random() * .6, rnd.choice((.35, .5, .7)), rnd.choice((.5, .8, 1))) for _ in range(90)]
def stars(c, x, y, w, k=1.):
    for sx, sy, r, b in ST: c = lerp(c, (255, 255, 255), np.clip(1.2 - np.hypot(x - sx * w, y - sy * H) / r, 0, 1) * b * k)
    return c
def ball(c, x, y, cx, cy, r, f):
    d = np.hypot(x - cx, y - cy); nx, ny = (x - cx) / r, (y - cy) / r; nz = np.sqrt(np.clip(1 - nx * nx - ny * ny, 0, 1)); l = np.clip(-nx * .5 - ny * .55 + nz * .65, 0, 1); col = f(nx / (nz * .6 + .7), ny / (nz * .6 + .7)) * (.18 + .95 * l)[..., None]; c = lerp(c, np.clip(col, 0, 255), aa(d - r)); return c
def mars(x, y, w):
    q = y / H; c = lerp('1a0c2e', 'e8703c', q * 1.3); c = stars(c, x, y, w, .8); c = lerp(c, 'ffb070', np.exp(-np.hypot(x - w * .7, (y - 78) * 1.5) / 26) * .7)
    c = ball(c, x, y, w * .7, 42, 12, lambda u, v: lerp('ffe0b0', 'd07a4a', .5 + .5 * np.sin(v * 5 + np.sin(u * 3))))
    for a, b, k, p, c1, c2 in ((90, 6, .055, 0, 'c2552f', '8a3524'), (104, 7, .045, 2, '96402a', '5c231d'), (120, 5, .07, 4, '5f2420', '2c0f12')): e = a + b * np.sin(x * k + p) + b * .4 * np.sin(x * k * 2.4 + p * 2); c = lerp(c, lerp(c1, c2, (y - e) / 22), aa(e - y)); c = lerp(c, 'ffb27a', aa(np.abs(y - e - .4) - .35) * .45)
    return c
def vesmir(x, y, w):
    c = lerp('05060f', '1d1040', y / H); n = np.sin(x * .05 + y * .03) + np.sin(y * .055 - x * .035 + 1.3) + .6 * np.sin(x * .11 - y * .07); c = lerp(c, '8a3cff', np.clip(n - .5, 0, 1) * .45); c = lerp(c, 'ff4fa0', np.clip(n - 1.2, 0, 1) * .5); c = stars(c, x, y, w); cx, cy, r = w * .3, 112, 31
    c = lerp(c, '5aa8ff', np.exp(-np.clip(np.hypot(x - cx, y - cy) - r, 0, 99) / 3.2) * .75)
    return ball(c, x, y, cx, cy, r, lambda u, v: lerp(lerp('1f6fe0', '2f9a4a', np.clip((np.sin(u * 4.2 + 1) + np.cos(v * 5 + u * 2)) * 4 - 1.2, 0, 1)), 'ffffff', np.clip(np.sin(v * 7 + np.sin(u * 4) * 1.5) * 3 - 2.1, 0, .85)))
def les(x, y, w):                                                 # Minecraft zůstává z kostek
    X, Y = np.floor(x / 3) * 3, np.floor(y / 3) * 3; c = lerp('5aa6f5', 'dff1ff', y / 90); cl = ((X > w * .16) & (X < w * .46) & (Y >= 27) & (Y < 33)) | ((X > w * .24) & (X < w * .38) & (Y >= 24) & (Y < 27)); c[cl] = 255; e = 74 + 9 * np.sin(X * .06) + 4 * np.sin(X * .14 + 1); c[Y > e] = (96, 158, 88); e = 92 + 6 * np.sin(X * .09 + 3.6) + 3 * np.sin(X * .2); nz = ((X * 7 + Y * 13) % 5) / 5
    c = np.where((Y > e)[..., None], np.where((Y < e + 4)[..., None], C('6cc04a')[None, None] * (1 - nz[..., None] * .12), C('8a6244')[None, None] * (1 - nz[..., None] * .22)), c); return np.where((Y > 120)[..., None], C('7d7d7d')[None, None] * (1 - nz[..., None] * .2), c)
def waves(x, y, w, cs, bg):
    c = lerp(bg[0], bg[1], y / H)
    for i, (a, b) in enumerate(cs): e = 42 + i * 17 + 15 * np.sin(x * 2.6 / w + i * .9) + 8 * np.sin(x * 5 / w - i * 1.3); d = y - e; c = lerp(c, '000000', np.exp(-np.clip(-d, 0, 99) / 4) * (d < 0) * .35); c = lerp(c, lerp(a, b, d / 30 + .25 * np.sin(x * 3 / w + i)), aa(-d)); c = lerp(c, 'ffffff', np.exp(-((d - .5) / .8) ** 2) * .55)
    return c
def vlna(x, y, w): return waves(x, y, w, (('7fe8ff', '2b7bff'), ('5aa2ff', '4a35e8'), ('8a6bff', '7a1fd0'), ('ff7ad0', 'b01f9a'), ('ffb08a', 'e0407a')), ('0a1a4a', '123a8a'))
def neon(x, y, w): return waves(x, y, w, (('2affd0', '0a8a9a'), ('3ad0ff', '1a3ad0'), ('b05aff', '5a10c0'), ('ff4ad8', '8a0a8a')), ('08041a', '1a0838'))
def had(x, y, w):
    c = lerp('0d3a24', '061a12', y / H); g = np.minimum(np.abs(x % 8 - 4), np.abs(y % 8 - 4)); c = lerp(c, '1c6a40', np.clip(g - 3.6, 0, 1) * .6); t = np.linspace(0, 1, 260); px = w * (.14 + .7 * t); py = 112 + 13 * np.sin(t * 9); best = np.full(x.shape, 99.); at = np.zeros(x.shape)
    for k, (a, b) in enumerate(zip(px, py)): d = np.hypot(x - a, y - b); m = d < best; best[m] = d[m]; at[m] = k
    r = 5.2 * np.clip(at / 60 + .25, 0, 1); c = lerp(c, '000000', np.clip(1.4 - best / (r + 2), 0, 1) * .5); body = lerp('8affa0', '128a3c', best / np.maximum(r, .1) * .8 + .1 * np.sin(at * .5)); c = lerp(c, body, aa(best - r)); c = lerp(c, 'eaffea', np.clip(1 - np.abs(best - r * .35) / 1.1, 0, 1) * (best < r) * .25)
    hx_, hy = px[-1], py[-1]; c = ball(c, x, y, hx_, hy, 7, lambda u, v: lerp('7cf08c', '35c05a', v + .5))
    for s in (-1, 1): c = ball(c, x, y, hx_ + 1.5, hy + s * 3 - 1, 2.2, lambda u, v: lerp('ffffff', 'e8f0ff', v)); c = lerp(c, '101418', aa(np.hypot(x - hx_ - 2.5, y - hy - s * 3 + 1) - 1))
    return ball(c, x, y, w * .9, 92, 4.6, lambda u, v: lerp('ff8a7a', 'd81e2e', v + .5))
def lava(x, y, w): n = np.abs(np.sin(x * .1 + np.sin(y * .07) * 2) + np.sin(y * .085 + np.cos(x * .05) * 2)); c = lerp('3a1a14', '0e0608', y / H); c = lerp(c, 'ff5a14', np.exp(-n * 4.5)); c = lerp(c, 'ffd25a', np.exp(-n * 13)); return lerp(c, 'fffbe0', np.exp(-n * 40))
def app(x, y, w):
    c = lerp('232838', '0d0f16', y / 70); c = lerp(c, '4a6cff', np.exp(-np.hypot(x - w * .2, y + 20) / 34) * .28)
    if w > 100: m = aa(rr(x, y, 95, 14, w - 6, 132, 2.5)); c = lerp(c, lerp('323a52', '1a1e2c', (y - 14) / 110), m); c = lerp(c, '5a668a', aa(np.abs(rr(x, y, 95, 14, w - 6, 132, 2.5)) - .2) * .7)
    return c
# ---------- těla telefonů ----------
WID = {'ultra': 90, 'fold': 180, 'klasik': 90}
def font(px): return ImageFont.load_default(px)
def shape(t, x, y, w): return rr(x, y, 0, 0, w, H, 6 if t != 'klasik' else 11) if t != 'klasik' else rr(x, y, 0 + 1.2 * np.clip((y - 84) / 60, 0, 1), 0, w - 1.2 * np.clip((y - 84) / 60, 0, 1), H, 11)
def screen(t, x, y, w): return rr(x, y, 1.9, 1.9, w - 1.9, H - 1.9, 4.4) if t != 'klasik' else rr(x, y, 6, 8.6, 84, 82, 1.6)
def metal(x, y, w, a='f2f5fb', b='7c8496'): return lerp(b, a, .5 + .5 * np.sin((x * .9 + y) * .055 + 1.2))
def text(p, s, cx, cy, px, col='ffffff', k=1.):
    im = Image.new('L', (p.x.shape[1], p.x.shape[0])); d = ImageDraw.Draw(im); d.text((cx * S, cy * S), s, font=font(int(px * S)), fill=255, anchor='mm'); p.put(np.array(im, float) / 255, col, k)
def phone(t, wall):
    w = WID[t]; p = Pl(w, H); x, y = p.x, p.y; d = shape(t, x, y, w); sc = screen(t, x, y, w)
    if t == 'klasik':
        p.put(aa(d), lerp('4a78d8', '16327e', (x + y * .7) / 170)); p.put(aa(np.abs(d + 1.2) - .9), 'a8c8ff', .5 * np.clip(1.1 - (x + y) / 190, 0, 1)); p.put(aa(np.abs(d + .6) - .7), '0a1a4a', .6 * np.clip((x + y) / 190 - .3, 0, 1)); q = rr(x, y, 3.6, 2.6, 86.4, 84.6, 5); p.put(aa(q), lerp('20242e', '0b0d12', y / 84)); p.put(aa(np.abs(q) - .25), '8fa8e0', .5); [p.put(aa(np.hypot(x - 45 - i * 2.2, y - 5.4) - .6), '4a5060') for i in range(-4, 5)]
        p.put(aa(sc), wall(x, y, w)); p.put(aa(np.abs(sc) - .3), '000000', .7)
        def key(x0, y0, x1, y1, r, lab, sub='', px=6, col=('f4f7ff', 'a9b6d4')):
            k = rr(x, y, x0, y0, x1, y1, r); p.put(np.clip(.9 - (rr(x, y - 1, x0, y0, x1, y1, r)) * .8, 0, 1), '050c24', .55); p.put(aa(k), lerp(col[0], col[1], (y - y0) / (y1 - y0))); p.put(aa(np.abs(k + .7) - .4), 'ffffff', .7 * np.clip(1 - (y - y0) / (y1 - y0) * 1.6, 0, 1)); lab and text(p, lab, (x0 + x1) / 2 - (4.4 if sub else 0), (y0 + y1) / 2, px, '1a2a5a'); sub and text(p, sub, (x0 + x1) / 2 + 4.6, (y0 + y1) / 2 + .6, 3.6, '4a5a8a')
        key(31, 87, 59, 97.4, 2, '', col=('ffffff', '8fa6d8')); p.put(aa(rr(x, y, 38, 89.6, 52, 94.8, 1)), lerp('5a86f0', '2a4fb8', (y - 89) / 6)); key(8, 88.4, 27, 96, 1.6, '', col=('bfe8c8', '4aa862')); key(63, 88.4, 82, 96, 1.6, '', col=('ffc2b8', 'd0503f')); [p.put(aa(rr(x, y, a, 91.4, a + 7, 93, .7)), 'ffffff') for a in (14, 69)]
        for i, (a, b) in enumerate((('1', ''), ('2', 'abc'), ('3', 'def'), ('4', 'ghi'), ('5', 'jkl'), ('6', 'mno'), ('7', 'pqrs'), ('8', 'tuv'), ('9', 'wxyz'), ('*', ''), ('0', ''), ('#', ''))): cx = 8 + i % 3 * 25.5; cy = 100.4 + i // 3 * 9.7; key(cx, cy, cx + 23, cy + 7.8, 1.5, a, b, 6.4)
        return p.img()
    p.put(aa(d), metal(x, y, w)); p.put(aa(np.abs(d + .25) - .25), '3a4050', .55); p.put(aa(np.abs(d + .9) - .22), 'ffffff', .55); p.put(aa(rr(x, y, 1.3, 1.3, w - 1.3, H - 1.3, 5)), '06070b'); c = wall(x, y, w); c = lerp(c, '000000', np.clip(1 - y / 13, 0, 1) * .28); p.put(aa(sc), c)
    if t == 'fold': e = np.abs(x - w / 2); p.put(aa(sc), '000000', np.exp(-(e / 2.6) ** 2) * .34); p.put(aa(sc), 'ffffff', np.exp(-((x - w / 2 - 3) / 1.1) ** 2) * .16); p.put(aa(sc), 'ffffff', np.exp(-((x - w / 2 + 3) / 1.1) ** 2) * .08); [p.put(aa(rr(x, y, w / 2 - 5, a, w / 2 + 5, a + 1.5, .7)), '5a6272') for a in (-.2, H - 1.3)]; cx = 135
    else: cx = 45
    p.put(aa(np.hypot(x - cx, y - 5.6) - 1.9), '020306'); p.put(aa(np.hypot(x - cx, y - 5.6) - 1.05), '16224a'); p.put(aa(np.hypot(x - cx + .5, y - 5.1) - .35), 'b8d4ff'); p.put(aa(rr(x, y, w / 2 - 14, 138.2, w / 2 + 14, 139.5, .65)), 'ffffff', .9); p.put(aa(sc), 'ffffff', np.clip(.13 - np.abs((x - y * .55) / w - .18) * .9, 0, 1) * .45); return p.img()
kost = lambda f: lambda x, y, w: f(np.floor(x / 1.5) * 1.5 + .75, np.floor(y / 1.5) * 1.5 + .75, w)   # tapeta z kostiček, ladí s hranatými ikonami
TAP = (('mars', kost(mars)), ('vesmir', kost(vesmir)), ('les', les), ('neon', neon), ('had', kost(had)), ('lava', kost(lava)), ('vlna', vlna), ('app', app)); PRE = {'ultra': '', 'fold': 'f_', 'klasik': 'n_'}; BODY = {}
for t in WID:
    for n, f in TAP: BODY[t, n] = phone(t, f); rows(PRE[t] + n, BODY[t, n])
# ---------- 3D ikonky 18×18 ----------
I = {'zakladna': ('a8e07a', '4a8f2c'), 'recepty': ('ffd9a0', 'b8742e'), 'telefon': ('5ac8ff', '2a5ad0'), 'minihry': ('ffc46a', 'e0701c'), 'zpravy': ('3fd46a', '1a8f3e'), 'fotak': ('8d96a8', '4a5162'), 'galerie': ('ffe6f2', 'ff8fc0'), 'pratele': ('ffb52e', 'd97a10'), 'emoty': ('ffd84a', 'e59a12'), 'kosmetika': ('ff9ad8', 'b0389a'), 'obchod': ('5fe8d0', '0f8a7c'), 'hudba': ('ff8ab0', 'c03a6a'), 'hry': ('a8d0ff', '3a6ae0'), 'ukoly': ('f2fff0', '9adf8a'), 'novinky': ('5ac8d8', '1f7a94'), 'svitilna': ('ffe27a', 'c79a1c'), 'pocasi': ('5cc4ff', '1f78d6'), 'nastaveni': ('9aa3b2', '4d5564'), 'spawn': ('4fa8ff', '1c5ec9'), 'rezidence': ('7cc95a', '3d7d26'), 'kralovstvi': ('b070ff', '5a28b0'), 'pravek': ('58c06a', '1f6b38'), 'uloziste': ('6f8cff', '3448b0'), 'studio': ('ffc2a0', 'e0613a'), 'dilna': ('ff8ad1', 'a83284'), 'advent': ('f24a4a', 'a31515'), 'hlas': ('49d0c0', '147a74'), 'parta': ('ff7f50', 'b9401c'), 'gram': ('ffb35c', 'c2308f'), 'vylepseni': ('4fc88a', '147a4a'), 'radar': ('3fe08a', '12734a'), 'rekordy': ('5a9aff', '2a4fb8')}
for i, c in enumerate((('a6ffb8', '1d9a45'), ('a0dcff', '2a72e0'), ('e6c8ff', '7a35d0'), ('ffe0b0', 'e07a1c'))): I[f'g{i}'] = c
def icon(k, sel, up=0):                                                 # hranatá dlaždice s hranou jako tlačítko v Minecraftu a na ní 3D model
    a, b = (C(v) * q for v, q in zip(I[k], (.80, .62))); p = Pl(18, 18); x, y = p.x, p.y; R0 = 1.3; d = rr(x, y, 1.25, 1, 16.75, 15.75, R0); dk = tuple(b * .5)
    if sel: p.put(aa(rr(x, y, .25, 0, 17.75, 18, 1.8)), 'ffffff')
    else: p.put(blur(aa(rr(x, y, 1.6, 2.6, 16.6, 17.4, R0)), .4), '000000', .5)
    p.put(aa(rr(x, y, 1.25, 2, 16.75, 17, R0)), dk); p.put(aa(d), lerp(tuple(a), tuple(b), (y - 1) / 15)); p.put(aa(d) * ((y < 1.75) | (x < 2)), 'ffffff', .38); p.put(aa(d) * ((y > 15) | (x > 16)), '000000', .28)
    e = Image.open(f'{HERE}/ikony3d/{k}.png').convert('RGBA'); n = 58; e = e.resize((max(1, round(e.width * n / max(e.size))), max(1, round(e.height * n / max(e.size)))), Image.LANCZOS); m = np.zeros(x.shape + (4,)); ox, oy = 36 - e.width // 2, max(0, 34 - e.height // 2 - up); m[oy:oy + e.height, ox:ox + e.width] = np.array(e, float)
    sh = np.roll(np.roll(m[..., 3] / 255, 3 + up, 0), 3, 1); p.put(blur(sh, .3) * aa(d), '000000', .45); p.put(m[..., 3] / 255, np.clip(m[..., :3] * 1.1 + 6, 0, 255)); return p.img()
IC = {(k, z): icon(k, z == 's') for k in I for z in 'is'}
for (k, z), im in IC.items(): cut(f'{z}_{k}', im)
for k in I: cut(f'u_{k}', icon(k, 1, 4))                          # vybraná ikonka poskočí
# ---------- kryty: rám kolem telefonu, zaoblený a nasvícený ----------
def k_had(x, y, e):
    if y < 3 and (20 <= x < 24 or 66 <= x < 70): return (255, 214, 64) if not (x in (21, 22, 67, 68) and y == 1) else (20, 20, 20)
    return ((40, 120, 58) if e else (84, 206, 104) if (x // 2 + y // 2) % 3 else (48, 150, 72))
def k_zlaty(x, y, e): d = (x + y) % 34; return (255, 248, 200) if d < 3 else (196, 134, 28) if e else (255, 207, 74) if d < 20 else (236, 172, 44)
def k_meteorit(x, y, e): n = math.sin(x * .9 + y * .35) + math.sin(y * .6 - x * .4); return (214, 130, 255) if n > 1.25 else (150, 70, 230) if n > .95 else (30, 20, 44) if e else (58, 42, 80)
def k_dino(x, y, e): k = (y if x < 4 or x > W - 5 else x) % 8; return (246, 236, 200) if k in (3, 4) and e or k == 3 else (36, 86, 44) if e else (78, 150, 72)
def k_neon(x, y, e): t = (math.sin((x - y) * .05) + 1) / 2; c = mix((255, 50, 180), (40, 230, 255), t); return c if e else mix(c, (255, 255, 255), .35)
def k_lava(x, y, e): n = math.sin(x * .7) + math.sin(y * .5 + x * .2); return (255, 214, 80) if n > 1.3 else (255, 120, 24) if n > .7 else (34, 22, 24) if e else (66, 40, 38)
def k_led(x, y, e): d = (x * 2 + y) % 23; return (255, 255, 255) if d < 3 else (110, 178, 232) if e else (176, 224, 255) if d < 14 else (142, 204, 248)
KR = {'had': k_had, 'zlaty': k_zlaty, 'meteorit': k_meteorit, 'dino': k_dino, 'neon': k_neon, 'lava': k_lava, 'led': k_led}; TH = {'ultra': 2.5, 'fold': 2.5, 'klasik': 3.4}; KIM = {}
def kryt(t, f):
    w = WID[t]; p = Pl(w, H); x, y = p.x, p.y; d = shape(t, x, y, w); th = TH[t]; ring = aa(d) * aa(-(d + th)); c = np.zeros(p.c.shape)
    for j, i in zip(*np.where(ring > 0)): c[j, i] = f(x[j, i] * 90 / w if t == 'zzz' else x[j, i], y[j, i], d[j, i] > -.7)
    c = np.array(Image.fromarray(c.astype(np.uint8)).filter(ImageFilter.GaussianBlur(.6)), float); u = np.clip(-d / th, 0, 1); gy, gx = np.gradient(d); l = -(gx + gy) * S * .7 * np.cos(u * np.pi); c = np.clip(c * (1 + .42 * l)[..., None] + np.clip(1 - np.abs(u - .42) * 5, 0, 1)[..., None] * 52, 0, 255); p.put(ring, c); p.put(aa(np.abs(d + th) - .25), '000000', .5)
    if f is k_had:
        for s in (-1, 1): ex = w / 2 + s * 13; p.c = ball(p.c, x, y, ex, 2.6, 2.6, lambda a, b: lerp('fff27a', 'ffb020', b + .5)); p.a = np.maximum(p.a, aa(np.hypot(x - ex, y - 2.6) - 2.6)); p.put(aa(rr(x, y, ex - .45, .9, ex + .45, 4.3, .45)), '101008')
    return p.img()
for n, f in KR.items():
    for t in WID: KIM[t, n] = kryt(t, f); rows(PRE[t] + 'k_' + n, KIM[t, n])
    c = Image.new('RGBA', (16, 16)); [c.putpixel((x, y), f(x * 5 + 2, y * 7 + 3, x in (3, 12) or y in (0, 15)) + (255,)) for x in range(3, 13) for y in range(16) if not (x in (3, 12) and y in (0, 15))]; [c.putpixel((x, y), (0, 0, 0, 0)) for x in range(5, 11) for y in range(6, 13)]; [c.putpixel(q, (28, 30, 38, 255)) for q in ((5, 2), (6, 2), (5, 3), (6, 3))]; c.save(A_ + f'textures/item/kryt_{n}.png')
MOD = {'antena': ('3fe08a', '......#.../.....###../......#.../......#.../..#...#.../.###..#.../..#...#.../..########/..#......#/..########'), 'cocka': ('6fc8ff', '...####.../.##....##./.#.oo...#./#..oo....#/#........#/#........#/#........#/.#......#./.##....##./...####...'), 'pamet': ('ffc23d', '.#######../.#.#.#.##./.#.#.#.##./.########./.########./.#oooooo#./.#o####o#./.#oooooo#./.########./..........'), 'zarovka': ('ffe98a', '...####.../..#oooo#../.#oooooo#./.#oooooo#./.#oooooo#./..#oooo#../...####.../...####.../...####.../....##....')}
MOD['powerbanka'] = ('5dff8a', '.....##.../....##..../...##...../..##....../.#######../....##..../...##...../..##....../.##......./..........')
for n, (c1, art) in MOD.items():
    c = Image.new('RGBA', (16, 16)); [c.putpixel((x, y), (26, 92, 62, 255) if 1 < x < 14 and 1 < y < 14 else (214, 176, 70, 255) if (x + y) % 2 == 0 else (18, 58, 40, 255)) for x in range(1, 15) for y in range(1, 15)]; [c.putpixel((3 + x, 3 + y), hx(c1) + (255,) if q == '#' else (255, 255, 255, 255)) for y, r in enumerate(art.split('/')) for x, q in enumerate(r[:10]) if q != '.']; c.save(A_ + f'textures/item/modul_{n}.png')
for n in ['kryt_' + k for k in KR] + ['modul_' + k for k in MOD]: json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'squarestar:item/' + n}}, open(A_ + f'models/item/{n}.json', 'w')); json.dump({'model': {'type': 'minecraft:model', 'model': 'squarestar:item/' + n}}, open(A_ + f'items/{n}.json', 'w'))
json.dump({'model': {'type': 'minecraft:model', 'model': 'squarestar:item/modul_powerbanka'}}, open(A_ + 'items/powerbanka.json', 'w'))
# rukojeť selfie tyče do ruky
json.dump({'textures': {'0': 'minecraft:block/black_concrete', '1': 'minecraft:block/light_gray_concrete', '2': 'minecraft:block/red_concrete', 'particle': 'minecraft:block/black_concrete'}, 'elements': [{'from': a, 'to': b, 'faces': {f: {'uv': [0, 0, 4, 8], 'texture': '#' + str(t)} for f in ('north', 'south', 'east', 'west', 'up', 'down')}} for a, b, t in (([6.8, 0, 6.8], [9.2, 9, 9.2], 0), ([6.6, 1, 6.6], [9.4, 1.6, 9.4], 1), ([6.6, 7.6, 6.6], [9.4, 8.2, 9.4], 1), ([7.3, 9, 7.3], [8.7, 13, 8.7], 1), ([7.4, 5.4, 6.4], [8.6, 6.8, 6.9], 2))], 'display': {'thirdperson_righthand': {'rotation': [20, 0, 0], 'translation': [0, 2, 0], 'scale': [.6, .6, .6]}, 'firstperson_righthand': {'rotation': [-50, 0, 0], 'translation': [1, 2.5, -2], 'scale': [.6, .6, .6]}}}, open(A_ + 'models/item/i3d/selfie_rukojet.json', 'w')); json.dump({'model': {'type': 'minecraft:model', 'model': 'squarestar:item/i3d/selfie_rukojet'}}, open(A_ + 'items/selfie_rukojet.json', 'w'))
# ---------- ovládací prvky ----------
def bar(w, h, a, b, r, rim=.5):
    p = Pl(w, h); d = rr(p.x, p.y, 0, .3, w, h - .3, r); p.put(aa(d), lerp(a, b, p.y / h)); p.put(aa(np.abs(d + .45) - .25), 'ffffff', rim * np.clip(1 - p.y / h * 1.7, 0, 1)); return p.img()
for s, w in (('', 82), ('k', 76)): cut('vyber' + s, bar(w, 18, '6aa4ff', '2456e8', 1.8)); cut('radek' + s, bar(w, 18, '3a415a', '262b3c', 1.8, .25)); glyph('vyber1' + s, bar(w, 9, '6aa4ff', '2456e8', 1.6), 8); glyph('radek1' + s, bar(w, 9, '3a415a', '262b3c', 1.6, .25), 8)
for n, a, b, k in (('zap', '5ae87a', '22a845', 9.6), ('vyp', '7a8296', '4a5064', 4.4)): p = Pl(14, 9); p.put(aa(rr(p.x, p.y, 0, .5, 14, 8.5, 4)), lerp(a, b, p.y / 9)); p.put(blur(aa(np.hypot(p.x - k, p.y - 5) - 3.1), .3), '000000', .4); p.put(aa(np.hypot(p.x - k, p.y - 4.5) - 3.1), lerp('ffffff', 'd4dae6', p.y / 9)); glyph(n, p.img(), 8)
for w in range(24, 89, 8): p = Pl(w, 9); d = rr(p.x, p.y, 0, 0, w, 9, 1.6); p.put(aa(d), '0a0e1a', .72); p.put(aa(np.abs(d + .4) - .25), 'ffffff', .25); glyph(f'st_{w}', p.img(), 8)
for n, c in (('ja', '2f6bff'), ('on', '3a415a')): [glyph(f'b_{n}_{w}', Image.new('RGBA', (w, 9), hx(c) + (255,)), 8, 1) for w in (1, 2, 4, 8, 16, 32, 64)]
p = Pl(16, 8); [p.put(aa(rr(p.x, p.y, i * 1.9, 5.2 - i * 1.2, i * 1.9 + 1.3, 7, .4)), 'ffffff') for i in range(4)]; g = np.hypot(p.x - 12.3, p.y - 6.3); v = np.abs(p.x - 12.3) < (6.5 - p.y) * .95; [p.put(aa(np.abs(g - r) - .42) * v, 'ffffff') for r in (2.4, 4.1)]; p.put(aa(g - .8), 'ffffff'); glyph('stav', p.img(), 7)
for ch in (0, 1):                                                 # baterka: 0 = skoro vybitá, 5 = plná; s bleskem = nabíjí se
    for v in range(6):
        p = Pl(10, 8); d = rr(p.x, p.y, 0, 1.8, 8.6, 6.8, 1.6); p.put(aa(d), '000000', .35); p.put(aa(np.abs(d + .3) - .3), 'ff6a5a' if v < 1 and not ch else 'ffffff'); p.put(aa(rr(p.x, p.y, 8.9, 3.4, 9.7, 5.2, .3)), 'ffffff'); e = .9 + 6.8 * (max(v, .6) / 5); p.put(aa(rr(p.x, p.y, .9, 2.7, e, 5.9, .8)), ('5ae87a' if v > 1 or ch else 'ffbe3c' if v else 'ff463c'))
        if ch: im = Image.new('L', (160, 128)); ImageDraw.Draw(im).polygon([(q[0] * 16, q[1] * 16) for q in ((5.4, .4), (2.6, 4.7), (4.2, 4.7), (3.4, 7.8), (6.4, 3.6), (4.7, 3.6))], fill=255); m = np.array(im.resize((40, 32), Image.LANCZOS), float) / 255; p.put(np.clip(blur(m, .25) * 2, 0, 1), '202020', .8); p.put(m, 'ffec5a')
        glyph(('batn' if ch else 'bat') + str(v), p.img(), 7)
p = Pl(6, 9); p.put(aa(np.hypot(p.x - 3, p.y - 3) - 2.9), 'ffffff'); p.put(aa(np.hypot(p.x - 3, p.y - 3) - 2.3), lerp('ff7a6a', 'e0201a', p.y / 6)); glyph('tecka', p.img(), 8)
for n, k in (('p1', 1), ('p0', .4)): p = Pl(4, 4); p.put(aa(np.hypot(p.x - 2, p.y - 2) - (1.7 if k == 1 else 1.3)), 'ffffff', k); glyph(n, p.img(), 4)
for k in '0123456789:': p = Pl(12, 18); text(p, k, 6, 8.6, 19); cut('c' + ('x' if k == ':' else k), p.img()) if 0 else None; im = p.img(); g = im.getbbox(); im = im.crop((g[0] // S * S, 0, -(-g[2] // S) * S, 72)); cut('c' + ('x' if k == ':' else k), im)
# ---------- zamčená obrazovka, heslo, horní lišta a rozevírání ----------
def quad(im, box, q):                                             # výřez obrázku → lichoběžník (levý horní, levý dolní, pravý dolní, pravý horní) na plátno stejné velikosti
    A = []; src = [(box[0], box[1]), (box[0], box[3]), (box[2], box[3]), (box[2], box[1])]
    for (X, Y), (u, v) in zip(q, src): A += [[X, Y, 1, 0, 0, 0, -u * X, -u * Y], [0, 0, 0, X, Y, 1, -v * X, -v * Y]]
    c = np.linalg.solve(np.array(A, float), np.array([w for uv in src for w in uv], float)); return lambda W_, H_: im.transform((W_, H_), Image.Transform.PERSPECTIVE, c, Image.Resampling.BICUBIC)
def dim(im, k): a = np.array(im, float); a[..., :3] *= k; return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')
def spici(x, y, w): return lerp('000000', '2b6bff', np.exp(-np.hypot(x - w / 2, y - 72) / 24) * .55)
fo = phone('fold', spici)
for n, w, inset in (('m1', 120, 30), ('m2', 150, 14)): L_ = w - 90; o = Image.new('RGBA', (w * 4, 576)); g = quad(dim(fo, .62 if n == 'm1' else .82), (0, 0, 360, 576), [(0, inset), (0, 576 - inset), (L_ * 4, 576), (L_ * 4, 0)])(w * 4, 576); m = Image.new('L', o.size); ImageDraw.Draw(m).rectangle((0, 0, L_ * 4, 576), fill=255); o.paste(g, (0, 0), m); o.alpha_composite(fo.crop((360, 0, 720, 576)), (L_ * 4, 0)); rows(n, o)
up = phone('ultra', spici); p = Pl(W, H); x, y = p.x, p.y; d = rr(x, y, 0, 68, 90, 144, 6); q = rr(x, y, 4, 74, 86, 128, 3)   # véčko zavřené: kryt s malým displejem
p.put(aa(d), lerp('8a7ae8', '3a2a9a', (x + y - 68) / 160)); p.put(aa(np.abs(d + .8) - .5), 'e8e0ff', .8 * np.clip(1.1 - (y - 68) / 50, 0, 1)); p.put(aa(q), '05060b'); p.put(aa(q + 1), vlna(x, (y - 74) * 2.4, 90) * .8); p.put(aa(np.abs(q) - .25), 'c8c0ff', .6); [(p.put(aa(np.hypot(x - 64 - i * 12, y - 120) - 4.6), '10121c'), p.put(aa(np.hypot(x - 64 - i * 12, y - 120) - 2.7), '24346a'), p.put(aa(np.hypot(x - 63 - i * 12, y - 119) - .7), 'c8dcff')) for i in (0, 1)]; p.put(aa(rr(x, y, 20, 67.6, 70, 70.4, 1.2)), lerp('f0ecff', '6a5cc0', (y - 67.6) / 3)); rows('z1', p.img())
for n, h, k in (('z2', 30, .6), ('z3', 54, .85)): o = Image.new('RGBA', (360, 576)); g = quad(dim(up, k), (0, 0, 360, 288), [(6 * (72 - h) // 8, (72 - h) * 4), (0, 288), (360, 288), (360 - 6 * (72 - h) // 8, (72 - h) * 4)])(360, 576); m = Image.new('L', o.size); ImageDraw.Draw(m).rectangle((0, 0, 360, 288), fill=255); o.paste(g, (0, 0), m); o.alpha_composite(up.crop((0, 288, 360, 576)), (0, 288)); rows(n, o)
p = Pl(W, H); i_ = aa(rr(p.x, p.y, 1.9, 1.9, 88.1, 142.1, 4.4)); p.put(i_ * np.exp(-((p.y - 72) / 2) ** 2), '000000', .4); p.put(i_ * np.exp(-((p.y - 75) / .9) ** 2), 'ffffff', .22); p.a[(p.y < 63) | (p.y > 81)] = 0; PREH = p.img(); rows('prehyb', PREH)
for k in ('svitilna', 'zvuk', 'fotak', 'selfie', 'tapeta', 'telefon', 'heslo', 'spawn'):
    for on in (0, 1, 2, 3):                                       # +2 = vybraná
        p = Pl(18, 18); x, y = p.x, p.y; d = rr(x, y, 1, .8, 17, 16.6, 1.6); on & 2 and p.put(aa(rr(x, y, 0, -.2, 18, 17.6, 2.2)), 'ffffff'); p.put(aa(d), lerp('7ab2ff', '1f54e0', y / 18) if on & 1 else lerp('5a637e', '333b50', y / 18)); p.put(aa(np.abs(d + .5) - .3), 'ffffff', .5 * np.clip(1 - y / 10, 0, 1)); e = Image.open(f"{HERE}/ikony3d/{'galerie' if k == 'tapeta' else k}.png").convert('RGBA'); e = e.crop(e.getbbox()); e.thumbnail((52, 52), Image.LANCZOS); o = p.img(); o.alpha_composite(e, (36 - e.width // 2, 35 - e.height // 2)); cut(f'q_{k}_{on}', o)
for k in list('0123456789') + ['x', 'z']:
    for z in (0, 1): p = Pl(22, 18); x, y = p.x, p.y; d = rr(x, y, 1, .8, 21, 16.4, 2); p.put(blur(aa(rr(x, y, 1.4, 2.4, 20.6, 17.4, 2)), .4), '000000', .4); p.put(aa(d), lerp('7ab2ff', '2456e8', y / 17) if z else lerp('4a546e', '2c3448', y / 17)); p.put(aa(np.abs(d + .5) - .3), 'ffffff', .55 * np.clip(1 - y / 10, 0, 1)); text(p, {'x': '<', 'z': 'x'}.get(k, k), 11, 8.5, 11); cut(f'kl{k}_{z}', p.img())
for i in range(12): p = Pl(W, H); cx = 8 + i % 3 * 25.5; cy = 100.4 + i // 3 * 9.7; d = rr(p.x, p.y, cx - .6, cy - .6, cx + 23.6, cy + 8.4, 2); p.put(np.clip(1 - np.abs(d) / 2, 0, 1) ** 2, '7affb0', .7); p.put(aa(d), '5affa0', .38); p.put(aa(np.abs(d) - .5), 'eafff2'); rows(f'nk{i}', p.img())
for n, k in (('o1', 1), ('o0', 0)): p = Pl(7, 9); d = np.hypot(p.x - 3.5, p.y - 4.5); p.put(aa(d - 2.9) if k else aa(np.abs(d - 2.5) - .4), 'ffffff'); glyph(n, p.img(), 8)
p = Pl(6, 9); [p.put(aa(np.abs((p.x - 3.6) + np.abs(p.y - 4.5)) - .7) * (np.abs(p.y - 4.5) < 3), 'ffffff', .75)]; glyph('sip', p.img(), 8)
for k in '0123456789:': p = Pl(12, 8); text(p, k, 6, 4.4, 7.4); im = p.img(); g = im.getbbox(); im = im.crop((g[0] // S * S, 0, -(-g[2] // S) * S, 32)); glyph('t' + ('x' if k == ':' else k), im, 7)
for k, c in (('a', '5ae87a'), ('d', 'ff7ae0'), ('e', 'ffd84a'), ('c', 'ff5a4a')): p = Pl(6, 8); p.put(aa(np.hypot(p.x - 3, p.y - 4.4) - 2.3), c); p.put(aa(np.hypot(p.x - 2.3, p.y - 3.6) - .6), 'ffffff', .7); glyph('n_' + k, p.img(), 7)
KU = '#......|##.....|#o#....|#oo#...|#ooo#..|#oooo#.|#oo###.|#o#....|##.....'
for o in range(9):                                                # kurzor myši posunutý o 0–8 px dolů
    im = Image.new('RGBA', (28, 72)); [im.paste((255, 255, 255, 255) if q == 'o' else (16, 18, 26, 255), (x * 4, (y + o) * 4, x * 4 + 4, (y + o) * 4 + 4)) for y, r in enumerate(KU.split('|')) for x, q in enumerate(r) if q != '.']; cut(f'ku{o}', im)
# hledáček foťáku (podtitulek uprostřed obrazovky, 2× zvětšený)
wh = (255, 255, 255, 255); o = Image.new('RGBA', (240, 134)); d = ImageDraw.Draw(o)
for x, y, a, b in ((0, 0, 1, 1), (239, 0, -1, 1), (0, 133, 1, -1), (239, 133, -1, -1)): [(d.line((x, y + b * i, x + a * 18, y + b * i), fill=wh), d.line((x + a * i, y, x + a * i, y + b * 18), fill=wh)) for i in (0, 1)]
g = (255, 255, 255, 60); [d.line((x, 6, x, 127), fill=g) for x in (80, 160)]; [d.line((6, y, 233, y), fill=g) for y in (45, 89)]; d.line((116, 67, 124, 67), fill=(255, 220, 80, 255)); d.line((120, 63, 120, 71), fill=(255, 220, 80, 255)); d.ellipse((222, 8, 227, 13), fill=(255, 59, 48, 255)); glyph('hledacek', o, 79, 1)
json.dump({'providers': prov}, open(R + '/assets/squarestar/font/telefon.json', 'w')); open(HERE + '/../../src/main/resources/telefon.txt', 'w').write('\n'.join(meta))
# ---------- telefon do ruky: displej je opravdový obrázek plochy ----------
def front(t, k):
    fl = t == 'flip'; t = 'ultra' if fl else t; b = BODY[t, 'vlna'].copy(); fl and b.alpha_composite(PREH); k and b.alpha_composite(KIM[t, k]); l = list(I); n = 8 if t == 'klasik' else 32 if t == 'fold' else 16
    for i, q in enumerate(l[:n]): c = i % (8 if t == 'fold' else 4); X, Y = (8 + c * 19, 18 + i // 4 * 27) if t == 'klasik' else (4 + c * 21 + (6 if c > 3 else 0), 9 + i // (8 if t == 'fold' else 4) * 27); b.alpha_composite(IC[q, 'i'], (round(X * S), round(Y * S)))
    return b
GLS = {}
def save(n, ims):
    ims[0].save(A_ + f'textures/item/i3d/{n}.png') if len(ims) == 1 else None
    if len(ims) > 1: w, h = ims[0].size; o = Image.new('RGBA', (w, h * len(ims))); [o.paste(q, (0, i * h)) for i, q in enumerate(ims)]; o.save(A_ + f'textures/item/i3d/{n}.png'); json.dump({'animation': {'width': w, 'height': h, 'frametime': 3, 'frames': [{'index': 0, 'time': 60}] + list(range(1, len(ims)))}}, open(A_ + f'textures/item/i3d/{n}.png.mcmeta', 'w'))
def sweep(im):                                                    # po skle občas přejede odlesk
    a = np.array(im, float); h, w = a.shape[:2]; yy, xx = np.mgrid[0:h, 0:w]; o = [im]
    for k in range(6): b = a.copy(); g = np.clip(1 - np.abs(xx - yy * .35 - (k * .28 - .35) * w) / (w * .13), 0, 1) * .5; b[..., :3] += (255 - b[..., :3]) * g[..., None]; o.append(Image.fromarray(b.astype(np.uint8), 'RGBA'))
    return o
DISP = json.load(open(A_ + 'models/item/i3d/mobil.json'))['display']
def back(t, k):                                                   # záda: barva krytu nebo kov, foťáky a světlo
    o = Image.new('RGBA', (64, 64)); f = KR.get(k)
    for y in range(64):
        for x in range(64): c = f(x * 1.4, y * 2.2, False) if f else mix((52, 86, 178), (22, 44, 110), y / 63) if t == 'klasik' else mix((150, 134, 240), (62, 44, 160), (x + y) / 126) if t == 'flip' else mix((120, 130, 152), (62, 68, 86), (x + y) / 126); o.putpixel((x, y), c + (255,))
    return o
def hand(t, k):
    nm = {'ultra': 'mobil', 'fold': 'mobil_fold', 'klasik': 'mobil_klasik', 'flip': 'mobil_flip'}[t] + (f'_{k}' if k else ''); save(nm + '_p', sweep(front(t, k).resize((256, 256) if t == 'fold' else (128, 256), Image.LANCZOS))); back(t, k).save(A_ + f'textures/item/i3d/{nm}_z.png'); E = []
    def box(x0, y0, z0, x1, y1, z1, tx='#z', rot=None, uv=None, only=None): e = {'from': [x0, y0, z0], 'to': [x1, y1, z1], 'faces': {s: {'uv': uv or [0, 0, 16, 16], 'texture': tx} for s in (only or ('north', 'south', 'east', 'west', 'up', 'down'))}}; rot and e.update(rotation=rot); E.append(e)
    def slab(x0, x1, y0, y1, z0, z1, r, rot=None, l=1, rr_=1):        # zaoblené rohy ze schodů
        n = 5
        for i in range(n):
            a = r - math.sqrt(max(0, r * r - (r - r * i / n) ** 2)); b = r * i / n; e = r * (i + 1) / n if i < n - 1 else (y1 - y0) / 2
            for ya, yb in ((y0 + b, y0 + e), (y1 - e, y1 - b)) if i < n - 1 else ((y0 + b, y1 - b),): box(x0 + a * l, ya, z0, x1 - a * rr_, yb, z1, '#z', rot)
    def lens(cx, cy, r, z, rot=None): box(cx - r, cy - r * .5, z, cx + r, cy + r * .5, z + .28, '#s', rot); box(cx - r * .5, cy - r, z, cx + r * .5, cy + r, z + .28, '#s', rot); box(cx - r * .8, cy - r * .8, z, cx + r * .8, cy + r * .8, z + .27, '#s', rot); box(cx - r * .55, cy - r * .55, z + .1, cx + r * .55, cy + r * .55, z + .34, '#c', rot)
    dsp = json.loads(json.dumps(DISP))
    if t == 'fold': [v.update(scale=[round(q * .7, 3) for q in v['scale']]) for v in dsp.values() if 'scale' in v]
    if t == 'fold':
        for s, a in ((0, 1), (1, -1)): rot = {'origin': [8, 8, 8], 'axis': 'y', 'angle': 9 * a}; x0, x1 = (8, 16.6) if s == 0 else (-.6, 8); slab(x0, x1, 1.1, 14.9, 7.7, 8.3, .6, rot, l=s, rr_=1 - s); box(x0, 1.1, 7.66, x1, 14.9, 7.67, '#p', rot, [0, 0, 8, 16] if s == 0 else [8, 0, 16, 16], ('north',))
        rot = {'origin': [8, 8, 8], 'axis': 'y', 'angle': -9}; [lens(1.6, y, .85, 8.3, rot) for y in (13, 10.9, 8.8)]; box(7.6, 1.2, 7.9, 8.4, 14.8, 8.5, '#s')
    elif t == 'ultra': slab(3.63, 12.37, 1, 15, 7.65, 8.35, .6, None); box(3.63, 1, 7.61, 12.37, 15, 7.62, '#p', None, None, ('north',)); [lens(5.4, y, .9, 8.35) for y in (13.4, 11.2, 9)]; lens(7.5, 12.3, .6, 8.35); box(7.2, 10.1, 8.35, 7.8, 10.7, 8.5, '#l'); box(3.5, 9.6, 7.8, 3.64, 11.6, 8.2, '#s')
    elif t == 'flip': slab(3.63, 12.37, 1, 15, 7.6, 8.4, .6, None); box(3.63, 1, 7.56, 12.37, 15, 7.57, '#p', None, None, ('north',)); box(4.2, 8.6, 8.4, 11.8, 14.4, 8.46, '#c'); [lens(x, 9.8, .85, 8.46) for x in (5.6, 7.7)]; box(3.55, 7.8, 7.7, 12.45, 8.2, 8.6, '#s')
    else: slab(3.63, 12.37, 1, 15, 7.2, 8.9, 1.05, None); box(3.63, 1, 7.16, 12.37, 15, 7.17, '#p', None, None, ('north',)); lens(8, 12.6, .7, 8.9); box(4.6, 3, 8.9, 11.4, 9.6, 9, '#s')
    tx = {'p': f'squarestar:item/i3d/{nm}_p', 'z': f'squarestar:item/i3d/{nm}_z', 's': 'squarestar:item/i3d/mobil_s_z', 'c': 'squarestar:item/i3d/mobil_c_z', 'l': 'squarestar:item/i3d/mobil_l_z', 'r': 'squarestar:item/i3d/mobil_r_z', 'o': 'squarestar:item/i3d/mobil_o_z', 'particle': f'squarestar:item/i3d/{nm}_z'}
    def put(n, d): json.dump(d, open(A_ + f'models/item/i3d/{n}.json', 'w'))
    put(nm, {'textures': tx, 'elements': E, 'display': dsp}); base = list(E)
    # ruka v rukavici: dlaň a předloktí za mobilem, prsty přes levou hranu, palec zprava nad displejem
    L, R, zb = {'fold': (16.5, -.5, 8.9), 'klasik': (12.4, 3.6, 9)}.get(t, (12.4, 3.6, 8.5)); w = L - R; fr = 6.55 if t == 'fold' else 7
    E[:] = [dict(e, light_emission=12) if any(q['texture'] == '#p' for q in e['faces'].values()) else e for e in base]
    for i in range(4):                                              # prsty objímají jen hranu, na displej nesahají
        y = 1.1 + i * 1.9; k = (.35, 0, .1, .45)[i]; box(L - 3, y, zb + .1, L + .7, y + 1.7, zb + 1.7, '#r'); box(L - .1, y + .04, fr + .1, L + 1.3 - k * .6, y + 1.66, zb + 1.5, '#r'); box(L - .05, y + .1, fr - .5, L + .95 - k * .6, y + 1.6, fr + .2, '#r')
    box(R + .6, .2, zb, L - 2.2, 8.2, zb + 2.3, '#r'); box(R - .9, .4, zb - .2, R + 1, 5.2, zb + 2, '#r')
    th = lambda an: {'origin': [R, 4, 8], 'axis': 'z', 'angle': an}; box(R - 1.75, 2.2, fr + .1, R + .05, 5.6, zb + 1.5, '#r', th(5)); box(R - 1.6, 5.4, fr - .1, R + .02, 8.9, fr + 1.7, '#r', th(3))
    arm = {'origin': [R + w / 2, 1, zb + 1], 'axis': 'z', 'angle': -12}; m = R + w / 2 - .4
    box(m - 2.5, -2, zb - .9, m + 2.5, 1.6, zb + 3.1, '#r', arm); box(m - 2.9, -3.4, zb - 1.3, m + 2.9, -1.8, zb + 3.5, '#o', arm); box(m - 2.7, -15.8, zb - 1.1, m + 2.7, -3.4, zb + 3.3, '#r', arm); box(m - 2.8, -8, zb - 1.2, m + 2.8, -7.2, zb + 3.4, '#s', arm)
    q0 = 1 if t != 'fold' else .7; idle = {'rotation': [8, 187, 3], 'translation': [-2.6, 5.6, .4], 'scale': [round(.86 * q0, 3)] * 3}
    put(nm + '_h', {'textures': tx, 'elements': E, 'display': {**dsp, 'firstperson_righthand': idle, 'firstperson_lefthand': dict(idle, rotation=[8, -187, -3])}})
    # otevřený mobil: ruka sedí přesně kolem displeje vpravo na obrazovce. Hg = výška obrazovky v bodech GUI (Full HD: měřítko 4 = 270)
    M = lambda n: {'type': 'minecraft:model', 'model': f'squarestar:item/i3d/{n}'}; fps = ['firstperson_righthand', 'firstperson_lefthand']; FR = 8; ease = lambda x: 1 + 2.2 * (x - 1) ** 3 + 1.2 * (x - 1) ** 2
    def item(n, m, swap): json.dump({'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context', 'cases': [{'when': fps, 'model': m}], 'fallback': M(nm)}, **({} if swap else {'hand_animation_on_swap': False})}, open(A_ + f'items/{n}.json', 'w'))
    cool = lambda e, fb: {'type': 'minecraft:range_dispatch', 'property': 'minecraft:cooldown', 'entries': [{'threshold': round(q, 4), 'model': M(x)} for q, x in e], 'fallback': M(fb)}
    item(nm, M(nm + '_h'), True)
    for g, Hg in ((4, 270), (3, 360), (2, 540), (6, 240)):
        u = 2 * math.tan(math.radians(35)) * .72 / Hg; sc = (.95 if t == 'fold' else .96) * 144 * u / ((13.8 if t == 'fold' else 14) / 16); cx = Hg * 16 / 9 / 2 - 3 - 22 - (90 if t == 'fold' else 45)
        up = {'rotation': [0, 180, 0], 'translation': [(cx * u - .56) * 16, (28 * u + .52) * 16, -(8 - {'klasik': 7.16, 'flip': 7.56, 'fold': 6.3}.get(t, 7.61)) * sc], 'scale': [sc] * 3}; v = '' if g == 4 else str(g); H = lambda i: f'{nm}_h{v}_{i}' if i else nm + '_h'
        def pose(n, f, dy=0, k=1): d = {q: [round((x + (y - x) * f) * (k if q == 'scale' else 1) + (dy if q == 'translation' and i == 1 else 0), 3) for i, (x, y) in enumerate(zip(idle[q], up[q]))] for q in idle}; put(n, {'parent': f'squarestar:item/i3d/{nm}_h', 'display': {**dsp, 'firstperson_righthand': d, 'firstperson_lefthand': dict(d, rotation=[d['rotation'][0], -d['rotation'][1], -d['rotation'][2]])}})
        for i in range(1, FR + 1): pose(H(i), ease(i / FR))
        pose(H(FR) + 'p', 1, -.25, .985)
        item(f'{nm}_o{v}', cool([(.0001 + (FR - i) / FR, H(i)) for i in range(FR, -1, -1)], H(FR)), False); item(f'{nm}_x{v}', cool([(.0001 + i / FR, H(i)) for i in range(FR + 1)], H(0)), False); item(f'{nm}_t{v}', cool([(.35, H(FR) + 'p')], H(FR)), False)
for d_ in ('models/item/i3d/', 'items/'): [os.remove(A_ + d_ + f) for f in os.listdir(A_ + d_) if f.startswith('mobil') and f != 'mobil.json']
for n, c in (('s', (54, 57, 61)), ('c', (10, 12, 18)), ('l', (240, 244, 250)), ('o', (232, 112, 40))): Image.new('RGBA', (16, 16), c + (255,)).save(A_ + f'textures/item/i3d/mobil_{n}_z.png')   # jen vlastní textury: míchat block/ a item/ v jednom modelu hra neumí
G_ = Image.new('RGBA', (16, 16)); [G_.putpixel((x, y), tuple(int(c * (1 - .018 * ((x // 2 * 7 + y // 2 * 13) % 3) - .008 * y - (.14 if y in (0, 15) or x in (0, 15) else 0))) for c in (232, 236, 242)) + (255,)) for x in range(16) for y in range(16)]; G_.save(A_ + 'textures/item/i3d/mobil_r_z.png')
for t in ('flip', 'ultra', 'fold'): json.dump({'model': {'type': 'minecraft:model', 'model': 'squarestar:item/i3d/' + ('mobil' if t == 'ultra' else 'mobil_' + t)}}, open(A_ + f'items/tel_{t}.json', 'w'))
for t in list(WID) + ['flip']: [hand(t, k) for k in [''] + list(KR)]
[os.remove(A_ + f'textures/item/i3d/{f}') for f in os.listdir(A_ + 'textures/item/i3d') if f.startswith('mobil') and not f.split('.')[0].endswith(('_p', '_z'))]
print('telefon:', len(prov), 'znaků')
if len(sys.argv) > 2:
    P = Image.new('RGB', (360 * 4 + 120, 660), (44, 52, 70)); X = 20
    for t, k in (('ultra', ''), ('fold', 'led'), ('klasik', 'had')): im = front(t, k); P.paste(im, (X, 40), im); X += im.width + 20
    P.save(sys.argv[2])
