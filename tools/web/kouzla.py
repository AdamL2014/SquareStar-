"""Karty kouzel (32×32 pixelové obrázky) a krystaly many. Obrázky volá karty.py; krystaly: python3 tools/web/kouzla.py <resource pack>"""
import json, math, random, sys
from PIL import Image, ImageDraw
def h(c): return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
def blob(f, cols, lim):
    """plocha z funkce hustoty; barvy od kraje do středu, tmavý obrys"""
    m = Image.new('RGBA', (32, 32)); p = m.load(); V = [[f(x + .5, y + .5) for x in range(32)] for y in range(32)]
    for y in range(32):
        for x in range(32):
            v = V[y][x]
            if v >= lim[0]: p[x, y] = h(cols[sum(v >= l for l in lim)])
            elif any(0 <= x + a < 32 and 0 <= y + b < 32 and V[y + b][x + a] >= lim[0] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): p[x, y] = h(cols[0])
    return m
def poly(m, pts, fill, out='140a1c'):
    d = ImageDraw.Draw(m); d.polygon(pts, fill=h(fill), outline=h(out)); return m
def new(): return Image.new('RGBA', (32, 32))
def dots(m, seed, col, n, box=(1, 1, 30, 30)):
    r = random.Random(seed); p = m.load()
    for _ in range(n):
        x, y = r.randint(box[0], box[2]), r.randint(box[1], box[3])
        if not p[x, y][3]: p[x, y] = h(col)
    return m
def ohen():
    def f(x, y):
        ball = 1.15 - math.hypot(x - 12, y - 20) / 9.5; t = (x - 12) * .62 - (y - 20) * .62; s = abs((x - 12) * .7 + (y - 20) * .7 + math.sin(t * .8) * 1.5)
        return max(ball, 1 - t / 19 - s / 6.5 if t > 0 else -1)
    return dots(blob(f, ['4a0d08', 'c92a12', 'ff6a1f', 'ffb02e', 'fff0a0'], [.12, .35, .6, .88]), 3, 'ff8c2a', 12)
def led():
    m = new()
    for a, b, c, col in (((16, 1), (10, 14), (22, 14), 'bff0ff'), ((16, 30), (10, 14), (22, 14), '5bb8f0')): poly(m, [a, b, c], col, '10304f')
    poly(m, [(16, 2), (16, 28), (11, 14)], 'e9fbff', '10304f'); poly(m, [(6, 9), (2, 17), (6, 24), (9, 17)], '8fdcff', '10304f'); poly(m, [(26, 7), (22, 16), (26, 24), (30, 16)], '6cc6ff', '10304f'); return dots(m, 5, 'ffffff', 14)
def leceni():
    def f(x, y):
        X = (x - 16) / 11.5; Y = (17.5 - y) / 11.5; return -((X * X + Y * Y - .62) ** 3 - X * X * Y ** 3 * 1.3)
    m = blob(f, ['0d3a1a', '2fae4e', '5fe07a', 'a9ffb4'], [0, .06, .17]); d = ImageDraw.Draw(m); d.rectangle((14, 11, 17, 22), fill=h('ffffff')); d.rectangle((10, 15, 21, 18), fill=h('ffffff')); return dots(m, 8, 'd8ffd0', 12)
def skok():
    m = new(); d = ImageDraw.Draw(m)
    for i, (c, e) in enumerate((('4a1f7a', 3), ('8a3fd6', 5), ('c77dff', 8), ('f2dcff', 11))): d.ellipse((2 + e * .62, 1 + e, 29 - e * .62, 30 - e), fill=h(c), outline=h('1c0a33') if i == 0 else None)
    for a in range(0, 360, 45): x, y = 16 + 13 * math.cos(math.radians(a + 12)), 16 + 13.5 * math.sin(math.radians(a + 12)); d.rectangle((x - 1, y - 1, x, y), fill=h('f6e3ff'))
    return m
def vitr():
    m = new(); d = ImageDraw.Draw(m)
    for i, y in enumerate(range(3, 29, 5)):
        w = 14 - i * 2.2; x = 16 + math.sin(i * 1.3) * 2.5; d.ellipse((x - w, y - 1, x + w, y + 5), fill=h(('ffffff', 'd9fff0')[i % 2]), outline=h('1c4a44')); d.ellipse((x - w + 3, y + 1, x + w - 3, y + 3), fill=h('7fd8c4'))
    return dots(m, 4, 'e8fff4', 12)
def blesk():
    m = new(); poly(m, [(19, 1), (6, 18), (14, 18), (10, 31), (26, 12), (17, 12), (23, 1)], 'ffe84a', '4a3200'); d = ImageDraw.Draw(m); d.line([(19, 3), (9, 16)], fill=h('ffffff')); d.line([(16, 17), (13, 26)], fill=h('ffb52e')); return dots(m, 6, 'fff6b0', 14)
def stit():
    m = new(); poly(m, [(16, 2), (28, 6), (27, 18), (16, 30), (5, 18), (4, 6)], '2f78d8', '0a1c40'); poly(m, [(16, 5), (25, 8), (24, 17), (16, 26), (8, 17), (7, 8)], '7cc4ff', '1a4890'); poly(m, [(16, 6), (16, 25), (9, 17), (8, 9)], 'c9e8ff', 'c9e8ff'); d = ImageDraw.Draw(m); d.polygon([(16, 9), (18, 14), (22, 15), (18, 17), (16, 22), (14, 17), (10, 15), (14, 14)], fill=h('ffffff')); return m
def vlci():
    m = new(); poly(m, [(5, 1), (12, 8), (20, 8), (27, 1), (28, 14), (23, 24), (16, 31), (9, 24), (4, 14)], '5fd4e6', '0c3440'); poly(m, [(16, 12), (22, 18), (19, 26), (16, 29), (13, 26), (10, 18)], 'd9fbff', '5fd4e6')
    d = ImageDraw.Draw(m); d.rectangle((8, 13, 11, 15), fill=h('ffffff')); d.rectangle((20, 13, 23, 15), fill=h('ffffff')); d.rectangle((14, 23, 17, 25), fill=h('0c3440')); d.polygon([(7, 5), (10, 8), (7, 10)], fill=h('b5f4ff')); d.polygon([(25, 5), (22, 8), (25, 10)], fill=h('b5f4ff')); return dots(m, 2, '9ffcff', 9)
def dira():
    def f(x, y):
        X, Y = x - 16, (y - 16) * 1.0; r = math.hypot(X, Y); a = math.atan2(Y, X); return 1 - abs(r - 9.5 - 2.6 * math.sin(a * 2 + r * .45)) / 5
    m = blob(f, ['1a0838', '5a24c8', '9a4dff', 'ffb347', 'fff0c8'], [.1, .4, .68, .9]); ImageDraw.Draw(m).ellipse((9, 9, 22, 22), fill=h('050208'), outline=h('c79bff')); return dots(m, 9, 'c79bff', 12)
ALL = {'ohen': (ohen, '2a0a08', 'a83a18', '5a1c10', 'a8321a'), 'led': (led, '0c2a4f', '6fb4e0', 'cfeeff', '2a6aa8'), 'leceni': (leceni, '0f3a24', '6fc48a', '2f7a44', '2a7a42'), 'skok': (skok, '160a30', '6a3aa8', '3a1c60', '6a2fa8'),
       'vitr': (vitr, '1f5a5a', 'bfeee0', '6fb8a4', '2a7a70'), 'blesk': (blesk, '14142e', '4a4a7a', '2a2a44', '9a6a10'), 'stit': (stit, '0a1c44', '4a86d0', '24488a', '2450a0'), 'vlci': (vlci, '0a2430', '3f8a9a', '1f4a54', '1f6a7a'), 'dira': (dira, '05030c', '2f1460', '1a0c34', '4a1f9a')}
if __name__ == '__main__':
    R = sys.argv[1].rstrip('/') + '/assets/squarestar/'; G = ["....#....", "...#w#...", "..#wv#...", "..#wvm#..", ".#wvvmd#.", ".#vvmmd#.", "..#mmd#..", "...#d#...", "....#...."]
    F = {'#': '1a0b30', 'w': 'f4e2ff', 'v': 'c77dff', 'm': '9340e8', 'd': '5f1fae'}; E = {'#': '4b3a4a', 'w': '3a2e3e', 'v': '2c222e', 'm': '2c222e', 'd': '261d28'}; im = Image.new('RGBA', (27, 9))
    for k in range(3):
        for y, r in enumerate(G):
            for x, ch in enumerate(r):
                if ch != '.': im.putpixel((k * 9 + x, y), h((F if k == 0 or k == 1 and x <= 4 else E)[ch]))
    im.save(R + 'textures/font/hud/mana.png'); f = R + 'font/hud.json'; j = json.load(open(f)); j['providers'] = [p for p in j['providers'] if 'mana' not in p.get('file', '')]
    j['providers'].append({'type': 'bitmap', 'file': 'squarestar:font/hud/mana.png', 'height': 9, 'ascent': -6, 'chars': [''.join(chr(0xE130 + i) for i in range(3))]}); json.dump(j, open(f, 'w'))
