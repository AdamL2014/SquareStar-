"""Karty PvP menu (32×32 pixelové obrázky). Volá karty.py"""
from PIL import ImageDraw
from kouzla import new, h, dots, poly
def R(m, x, y, w, k, c): ImageDraw.Draw(m).rectangle((x, y, x + w - 1, y + k - 1), fill=h(c))
def sword(m, x, y, flip, blade='6ff0ea', edge='c8fffb', out='0c2f38'):
    f = (lambda a: 31 - a) if flip else (lambda a: a); p = m.load()
    def s(a, b, c):
        a = f(a)
        if 0 <= a < 32 and 0 <= b < 32: p[a, b] = h(c)
    for i in range(17):
        s(x + i, y - i, blade); s(x + i + 1, y - i, '2fb5b8'); s(x + i, y - i - 1, edge); s(x + i + 2, y - i, out); s(x + i, y - i - 2, out)
    for i in range(-3, 4): s(x + i, y + i, '3b2a14'); s(x + i + 1, y + i, '8a6a2a')
    for i in range(1, 6): s(x - i, y + i, '5a3a1c'); s(x - i + 1, y + i, '8a5a2c'); s(x - i, y + i + 1, '2a1a0c')
def mars():
    m = new(); d = ImageDraw.Draw(m); d.ellipse((3, 3, 28, 28), fill=h('d9602c'), outline=h('3a120a')); d.pieslice((3, 3, 28, 28), 300, 120, fill=h('a8401c')); d.ellipse((8, 8, 13, 12), fill=h('b84c22')); d.ellipse((17, 17, 23, 21), fill=h('8a3014')); d.ellipse((10, 20, 13, 22), fill=h('b84c22')); d.arc((4, 4, 27, 27), 160, 260, fill=h('ffb070')); d.ellipse((19, 6, 21, 8), fill=h('8a3014'))
    d.line((1, 21, 30, 10), fill=h('ffd9a0'), width=1); return dots(m, 3, 'ffe0c0', 10)
def zeme():
    m = new(); d = ImageDraw.Draw(m); poly(m, [(16, 2), (30, 9), (16, 16), (2, 9)], '6fc046', '1c3312'); poly(m, [(2, 9), (16, 16), (16, 30), (2, 23)], '8a5f3c', '1c3312'); poly(m, [(30, 9), (16, 16), (16, 30), (30, 23)], '6b4629', '1c3312')
    for i in range(14): k = 2 + (i * 5) % 3; d.line((3 + i, 10 + i // 2, 3 + i, 10 + i // 2 + k), fill=h('5aa338')); d.line((29 - i, 10 + i // 2, 29 - i, 10 + i // 2 + k), fill=h('4a8a2e'))
    for a, b, c in ((6, 18, '6b4629'), (11, 23, '6b4629'), (21, 22, '4f331d'), (25, 17, '4f331d'), (13, 6, '8fdc62'), (18, 10, '8fdc62'), (9, 9, '5aa338')): d.rectangle((a, b, a + 1, b + 1), fill=h(c))
    return m
def hraci(): m = new(); sword(m, 8, 23, False); sword(m, 8, 23, True, 'ff8a7a', 'ffe0d8'); return dots(m, 7, 'fff2c0', 8, (10, 1, 21, 8))
def face(m, x, y, s, skin, hair, eye):
    R(m, x - 1, y - 1, s + 2, s + 2, '140c10'); R(m, x, y, s, s, skin); R(m, x, y, s, s // 3, hair); R(m, x, y, 2, s // 2, hair); R(m, x + s - 2, y, 2, s // 2, hair); q = s // 4; R(m, x + q - 1, y + s // 2, 3, 2, 'ffffff'); R(m, x + s - q - 2, y + s // 2, 3, 2, 'ffffff'); R(m, x + q + 1, y + s // 2, 1, 2, eye); R(m, x + s - q - 2, y + s // 2, 1, 2, eye); R(m, x + q + 1, y + s - 3, s - 2 * q - 2, 1, '7a3a2a')
def kamos():
    m = new(); face(m, 2, 9, 13, 'e8b48a', '5a3218', '2a6ae0'); face(m, 17, 9, 13, 'c98a5c', '1c1c24', '2f9a4a'); d = ImageDraw.Draw(m); d.polygon([(16, 7), (12, 3), (13, 1), (15, 1), (16, 2), (17, 1), (19, 1), (20, 3)], fill=h('ff5a7a')); R(m, 13, 2, 2, 1, 'ffc0cc'); R(m, 4, 24, 9, 7, 'd23b3b'); R(m, 19, 24, 9, 7, '3b62d2'); return m
def robot(c, eye, mood):
    def f():
        m = new(); R(m, 15, 1, 2, 5, '5a6470'); R(m, 14, 0, 4, 3, eye); R(m, 4, 6, 24, 19, '101820'); R(m, 5, 7, 22, 17, c); R(m, 5, 7, 22, 2, 'ffffff'); R(m, 5, 21, 22, 3, '39444f'); R(m, 2, 12, 3, 7, '39444f'); R(m, 27, 12, 3, 7, '39444f'); R(m, 8, 11, 16, 9, '0a1016')
        for x in (10, 18): R(m, x, 13, 4, 3, eye)
        if mood >= 2: R(m, 10, 13, 2, 1, '0a1016'); R(m, 20, 13, 2, 1, '0a1016')
        if mood == 3: ImageDraw.Draw(m).polygon([(5, 6), (3, 0), (10, 6)], fill=h('ff5a3a')); ImageDraw.Draw(m).polygon([(26, 6), (28, 0), (21, 6)], fill=h('ff5a3a'))
        for i in range(6): R(m, 11 + i * 2, 18 - (mood == 0 and i in (0, 5)), 1, 1, eye)
        R(m, 11, 25, 10, 4, '39444f'); R(m, 7, 28, 18, 4, c); return m
    return f
# ---- módy soubojů ----
def L(m, a, c, w=1): ImageDraw.Draw(m).line(a, fill=h(c), width=w)
def bowart(m, ox=0, s='8a5a2c'):
    d = ImageDraw.Draw(m); d.arc((2 + ox, 2, 26 + ox, 29), 270, 90, fill=h('2a180c'), width=5); d.arc((3 + ox, 3, 25 + ox, 28), 270, 90, fill=h(s), width=3); d.arc((4 + ox, 4, 24 + ox, 27), 285, 75, fill=h('c08a4a'), width=1); L(m, (14 + ox, 3, 14 + ox, 28), 'e8e8f0'); return d
def arrow(m, x0, y, x1, tip='c8d2dc'):
    L(m, (x0, y + 1, x1, y + 1), '2a180c'); L(m, (x0, y, x1, y), 'a8743c'); ImageDraw.Draw(m).polygon([(x1, y - 3), (x1 + 5, y), (x1, y + 3)], fill=h(tip), outline=h('1c242c')); R(m, x0 - 1, y - 2, 4, 2, 'ffffff'); R(m, x0 - 1, y + 1, 4, 2, 'd23b3b')
def klasik(): m = new(); sword(m, 8, 23, False, 'd8dde2', 'ffffff', '20262c'); d = ImageDraw.Draw(m); L(m, (3, 29, 22, 27), '4a2c14', 2); return dots(m, 4, 'fff2c0', 7, (2, 2, 14, 12))
def glove(m, x, y, c, dk, flip=False):
    d = ImageDraw.Draw(m); f = (lambda a, b: (2 * x + 15 - b, 2 * x + 15 - a)) if flip else (lambda a, b: (a, b))
    def e(a, b, w, k, col, o='1c0a0c'): p, q = f(x + a, x + a + w); d.rounded_rectangle((p, y + b, q, y + b + k), 3, fill=h(col), outline=h(o))
    e(0, 0, 15, 12, c); e(9, 5, 7, 7, dk); e(2, 13, 10, 5, 'f2ead8'); p, q = f(x + 3, x + 7); d.rectangle((p, y + 2, q, y + 3), fill=h('ffb8a8'))
def boxing(): m = new(); glove(m, 0, 2, 'd8342c', 'a8201c'); glove(m, 16, 11, '3b62d2', '27449c', True); return dots(m, 9, 'ffe84a', 8, (14, 1, 30, 10))
def sumoart():
    m = new(); d = ImageDraw.Draw(m); d.ellipse((1, 22, 30, 31), fill=h('b0843c'), outline=h('3a2410')); d.ellipse((3, 22, 28, 28), fill=h('ecd6a0'))
    for x, sk, be, k in ((3, 'e8b48a', 'd23b3b', 1), (17, 'c98a5c', '3b62d2', -1)):
        R(m, x - 1, 9, 14, 15, '1c0f0a'); R(m, x, 10, 12, 13, sk); R(m, x, 18, 12, 3, be); R(m, x + 2, 1, 8, 8, '1c0f0a'); R(m, x + 3, 2, 6, 6, sk); R(m, x + 3, 1, 6, 2, '1c1c24'); R(m, x + 5, 0, 2, 1, '1c1c24'); R(m, x + (6 if k > 0 else 4), 4, 2, 1, '201010'); R(m, x + (11 if k > 0 else -2), 12, 3, 3, sk)
    return m
def kombo():
    m = new(); r = [(16, 0), (19, 9), (28, 4), (23, 12), (31, 16), (23, 19), (28, 28), (19, 23), (16, 31), (13, 23), (4, 28), (9, 19), (0, 16), (9, 12), (4, 4), (13, 9)]; poly(m, r, 'ff8a1f', '4a1408'); poly(m, [(round(16 + (x - 16) * .62), round(16 + (y - 16) * .62)) for x, y in r], 'ffe25a', 'ffb02e'); d = ImageDraw.Draw(m)
    for a in (10, 17): L(m, (a, 12, a + 4, 16), '5a1408', 2); L(m, (a + 4, 16, a, 20), '5a1408', 2)
    return m
def potion(m, x, y, c, lt, s=1.0):
    d = ImageDraw.Draw(m); R(m, x + 6, y, 6, 3, '8a5a2c'); R(m, x + 6, y + 3, 6, 5, 'dfeaf2'); d.ellipse((x, y + 7, x + 17, y + 24), fill=h('dfeaf2'), outline=h('1c2430')); d.pieslice((x + 2, y + 9, x + 15, y + 22), 340, 200, fill=h(c)); R(m, x + 3, y + 13, 12, 3, c); L(m, (x + 3, y + 13, x + 14, y + 13), lt); R(m, x + 4, y + 10, 2, 5, 'ffffff')
def lektvary(): m = new(); potion(m, 12, 1, '3aa0e8', '9ad8ff'); potion(m, 1, 6, 'e8305a', 'ff9ab0'); return dots(m, 6, 'ffc0d0', 7, (1, 0, 12, 8))
def uhc():
    m = new(); d = ImageDraw.Draw(m); d.ellipse((4, 8, 27, 30), fill=h('f0b81f'), outline=h('4a2a08')); d.ellipse((6, 10, 20, 24), fill=h('ffd84a')); d.ellipse((8, 11, 14, 17), fill=h('fff6b0')); R(m, 15, 4, 2, 6, '5a3a1c'); d.ellipse((17, 2, 25, 8), fill=h('5aa338'), outline=h('1c3312')); d.polygon([(16, 25), (9, 18), (9, 15), (12, 13), (16, 16), (20, 13), (23, 15), (23, 18)], fill=h('d8203a'), outline=h('5a0a18')); R(m, 11, 15, 2, 2, 'ff9aa8'); return m
def op():
    m = new(); o = '120c14'; poly(m, [(3, 4), (11, 2), (16, 7), (21, 2), (29, 4), (30, 13), (25, 14), (25, 30), (7, 30), (7, 14), (2, 13)], '4a3f4a', o); poly(m, [(9, 5), (12, 4), (16, 9), (20, 4), (23, 5), (23, 15), (16, 19), (9, 15)], '6a5c68', o); R(m, 4, 6, 3, 5, '7a6a76'); R(m, 25, 6, 3, 5, '7a6a76'); R(m, 14, 11, 4, 4, '7cf0ff'); R(m, 15, 12, 2, 2, 'ffffff'); L(m, (9, 21, 23, 21), '2c2430'); L(m, (9, 25, 23, 25), '2c2430'); R(m, 8, 16, 1, 13, '6a5c68'); return dots(m, 12, 'd48bff', 9)
def luk(): m = new(); bowart(m, 0); arrow(m, 4, 15, 25); return m
def axe(m, x=0):
    L(m, (6 + x, 30, 20 + x, 6), '2a180c', 4); L(m, (6 + x, 30, 20 + x, 6), '8a5a2c', 2); poly(m, [(14 + x, 2), (24 + x, 1), (30 + x, 8), (28 + x, 18), (22 + x, 12), (17 + x, 10)], '4fd8dc', '0c2f38'); L(m, (25 + x, 3, 29 + x, 9), 'd8ffff'); L(m, (29 + x, 9, 28 + x, 15), 'd8ffff')
def sekera():
    m = new(); d = ImageDraw.Draw(m); axe(m, 0); poly(m, [(2, 10), (10, 8), (18, 10), (18, 22), (10, 31), (2, 22)], '8a5a2c', '1c1008'); poly(m, [(4, 12), (10, 10), (16, 12), (16, 21), (10, 28), (4, 21)], 'a8743c', '6a401c'); L(m, (10, 10, 10, 28), 'c8d2dc', 2); L(m, (4, 17, 16, 17), 'c8d2dc', 2); R(m, 8, 15, 5, 5, 'e8eef4'); return m
def palcat():
    m = new(); L(m, (4, 29, 17, 14), '141c2c', 5); L(m, (4, 29, 17, 14), '5a7ab0', 3); L(m, (4, 28, 16, 14), '9ac0f0'); d = ImageDraw.Draw(m); poly(m, [(13, 7), (20, 1), (30, 11), (24, 18), (18, 18), (12, 13)], '5a6068', '14181c'); poly(m, [(15, 8), (20, 4), (24, 8), (18, 13)], '8a929c', '5a6068'); L(m, (22, 15, 28, 11), '343a42', 2); R(m, 19, 8, 3, 3, 'e8b84a'); d.arc((1, 1, 12, 9), 180, 350, fill=h('bff0ff')); d.arc((0, 6, 10, 13), 200, 340, fill=h('e8fbff')); return m
def kit():
    m = new(); d = ImageDraw.Draw(m); d.rounded_rectangle((1, 7, 30, 28), 2, fill=h('c6c6c6'), outline=h('202020'))
    for y in (10, 19):
        for x in (3, 12, 21): R(m, x, y, 8, 8, '5a5a5a'); R(m, x + 1, y + 1, 7, 7, '8b8b8b')
    L(m, (5, 24, 9, 20), '6ff0ea', 2); R(m, 14, 21, 4, 4, 'f0b81f'); R(m, 23, 12, 4, 4, 'e8305a'); L(m, (14, 15, 17, 12), 'a8743c', 2)
    poly(m, [(17, 1), (25, 1), (25, -1), (30, 4), (25, 9), (25, 6), (17, 6)], '7cff8a', '0f3020'); return m
def poradi():
    m = new()
    for x, y, c, l in ((2, 18, 'b8c2cc', 'e8eef4'), (12, 12, 'f0b81f', 'ffe88a'), (22, 21, 'b8703c', 'e0a070')): R(m, x - 1, y - 1, 10, 33 - y, '141018'); R(m, x, y, 8, 32 - y, c); R(m, x, y, 8, 2, l)
    poly(m, [(10, 9), (9, 2), (13, 5), (16, 0), (19, 5), (23, 2), (22, 9)], 'ffd84a', '5a3408'); R(m, 15, 6, 2, 2, 'e8305a'); R(m, 15, 17, 2, 7, '8a5a10'); return m
def nahoda():
    m = new(); poly(m, [(16, 1), (30, 8), (16, 15), (2, 8)], 'f6f2ff', '1c1030'); poly(m, [(2, 8), (16, 15), (16, 31), (2, 23)], 'c9a8ff', '1c1030'); poly(m, [(30, 8), (16, 15), (16, 31), (30, 23)], '8a5ad8', '1c1030')
    for x, y, c in ((15, 7, '4a1a8a'), (5, 13, '4a1a8a'), (9, 19, '4a1a8a'), (12, 25, '4a1a8a'), (5, 20, '4a1a8a'), (21, 16, 'ffffff'), (26, 20, 'ffffff')): R(m, x, y, 3, 3, c)
    return m
ALL = {'mars': (mars, '14060e', '8a3a2a', '7a2f1c', 'b0451f'), 'zeme': (zeme, '3f8ad8', 'cfe8ff', '5a9444', '3f7a2c'), 'hraci': (hraci, '2a0c14', '9a3a3a', '4a1c22', '9a2f34'), 'bot': (robot('9fb0bf', '5cf0ff', 1), '0c1c30', '3a6a9a', '24405f', '2a5f94'), 'kamos': (kamos, '3a1440', 'c06a9a', '6a2f5a', 'a03a78'),
       'lehky': (robot('a8d8a0', '7cff8a', 0), '0f3020', '6fc48a', '2f6a44', '2f8a4a'), 'stredni': (robot('e8d088', 'ffe84a', 1), '33280c', 'c9a24a', '6a5320', 'a87c1c'), 'tezky': (robot('e89a6a', 'ff8a2a', 2), '33140a', 'c9663a', '6a2f1a', 'b04a1c'), 'expert': (robot('8a5ab8', 'ff3a4a', 3), '12061e', '5a2a7a', '32144a', '7a1f3a'),
       'klasik': (klasik, '14202e', '5a7a9a', '4a5a6a', '4a6076'), 'boxing': (boxing, '2a0c14', 'd86a3a', '8a2a2a', 'b0342c'), 'sumo': (sumoart, 'f2b8c4', 'fff0dc', 'b0768c', 'b0506a'), 'kombo': (kombo, '2a0a06', 'b0401c', '5a1c10', 'c85a14'), 'lektvary': (lektvary, '1c0a24', 'a03a6a', '4a1a3a', 'a82a5a'), 'uhc': (uhc, '6fb4f2', 'cfeaff', '5a9444', 'b0841c'),
       'op': (op, '0c0614', '5a2a7a', '2a1438', '5a2a80'), 'luk': (luk, '3f8a5a', 'd8f0b0', '4a7a34', '3a7a44'), 'sekera': (sekera, '0c2a30', '4a9a9a', '2a5a5a', '1f7a80'), 'palcat': (palcat, '182448', '8ab0e8', '44588a', '3a5aa0'), 'kit': (kit, '1c1c24', '5a5a72', '34343f', '5a5f70'), 'poradi': (poradi, '33240a', 'd8a03a', '6a4a14', 'a8781c'), 'nahoda': (nahoda, '14082a', '6a3aa8', '301858', '6a34b0')}
