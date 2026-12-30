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
ALL = {'mars': (mars, '14060e', '8a3a2a', '7a2f1c', 'b0451f'), 'zeme': (zeme, '3f8ad8', 'cfe8ff', '5a9444', '3f7a2c'), 'hraci': (hraci, '2a0c14', '9a3a3a', '4a1c22', '9a2f34'), 'bot': (robot('9fb0bf', '5cf0ff', 1), '0c1c30', '3a6a9a', '24405f', '2a5f94'), 'kamos': (kamos, '3a1440', 'c06a9a', '6a2f5a', 'a03a78'),
       'lehky': (robot('a8d8a0', '7cff8a', 0), '0f3020', '6fc48a', '2f6a44', '2f8a4a'), 'stredni': (robot('e8d088', 'ffe84a', 1), '33280c', 'c9a24a', '6a5320', 'a87c1c'), 'tezky': (robot('e89a6a', 'ff8a2a', 2), '33140a', 'c9663a', '6a2f1a', 'b04a1c'), 'expert': (robot('8a5ab8', 'ff3a4a', 3), '12061e', '5a2a7a', '32144a', '7a1f3a')}
