"""Ikony aplikací (karty a_*, volá karty.py) a čtverečky na kreslení fotek v okně: python3 tools/web/mobil.py <resource pack>"""
import json, sys
from PIL import Image, ImageDraw
from kouzla import new, h, dots, poly
def app(a, b):
    m = new(); d = ImageDraw.Draw(m); d.rounded_rectangle((1, 1, 30, 30), 6, fill=h(b), outline=h('0c0a14'))
    for y in range(2, 16): d.line((3 if y > 3 else 6, y, 28 if y > 3 else 25, y), fill=tuple(round(p + (q - p) * y / 16) for p, q in zip(h(a), h(b))))
    d.line((7, 2, 24, 2), fill=h('ffffff')); return m, d
W, K = h('ffffff'), h('141420')
def zpravy(): m, d = app('7cff9a', '1fae4a'); d.rounded_rectangle((5, 7, 22, 17), 3, fill=W, outline=K); d.polygon([(8, 17), (8, 22), (13, 17)], fill=W, outline=K); d.line((9, 16, 12, 16), fill=W); [d.rectangle((9 + i * 4, 11, 10 + i * 4, 12), fill=h('1fae4a')) for i in range(3)]; d.rounded_rectangle((13, 19, 27, 26), 3, fill=h('d6ffe0'), outline=K); return m
def camera(d, y=0): d.rounded_rectangle((4, 9 + y, 27, 25 + y), 3, fill=h('e8ecf4'), outline=K); d.rectangle((11, 6 + y, 20, 9 + y), fill=h('b8c0d0'), outline=K); d.ellipse((9, 10 + y, 22, 23 + y), fill=h('2a3348'), outline=K); d.ellipse((12, 13 + y, 19, 20 + y), fill=h('4bb8ff')); d.rectangle((13, 14 + y, 14, 15 + y), fill=W); d.rectangle((24, 11 + y, 25, 12 + y), fill=h('ff5a4a'))
def fotak(): m, d = app('8ad8ff', '2a6fe0'); camera(d); return m
def selfie(): m, d = app('ffb0e0', 'd63a9a'); d.rectangle((8, 9, 23, 24), fill=h('e8b48a'), outline=K); d.rectangle((9, 10, 22, 14), fill=h('5a3218')); d.rectangle((11, 17, 13, 18), fill=W); d.rectangle((18, 17, 20, 18), fill=W); d.rectangle((13, 17, 13, 18), fill=K); d.rectangle((18, 17, 18, 18), fill=K); d.line((13, 21, 18, 21), fill=h('a03a2a')); d.point([(12, 20), (19, 20)], fill=h('a03a2a')); [d.line(q, fill=W, width=1) for q in ((4, 5, 8, 5), (4, 5, 4, 9), (27, 5, 23, 5), (27, 5, 27, 9), (4, 27, 8, 27), (4, 27, 4, 23), (27, 27, 23, 27), (27, 27, 27, 23))]; return m
def galerie(): m, d = app('ffe08a', 'f08a2a'); d.rectangle((5, 6, 26, 25), fill=W, outline=K); d.rectangle((7, 8, 24, 21), fill=h('7cc8ff')); d.ellipse((18, 9, 22, 13), fill=h('ffe84a')); d.polygon([(7, 21), (12, 13), (17, 21)], fill=h('3f8f4a')); d.polygon([(14, 21), (19, 15), (24, 21)], fill=h('5fb85a')); return m
def emoty(): m, d = app('fff08a', 'f0b01f'); d.ellipse((5, 5, 26, 26), fill=h('ffd93a'), outline=K); d.rectangle((11, 11, 12, 14), fill=K); d.rectangle((19, 11, 20, 14), fill=K); d.chord((10, 12, 21, 23), 0, 180, fill=h('7a2a1a'), outline=K); d.rectangle((13, 21, 18, 22), fill=h('ff6a6a')); return m
def hry(): m, d = app('d0a0ff', '6a2fd6'); d.rounded_rectangle((3, 10, 28, 23), 6, fill=h('f0f0fa'), outline=K); d.rectangle((8, 13, 10, 20), fill=K); d.rectangle((6, 15, 12, 18), fill=K); d.rectangle((21, 13, 23, 15), fill=h('ff4a5a')); d.rectangle((18, 17, 20, 19), fill=h('4ad66a')); d.rectangle((24, 17, 26, 19), fill=h('4aa8ff')); d.rectangle((14, 14, 17, 15), fill=h('9a9ab0')); return m
def svitilna(): m, d = app('5a6a8a', '1f2a44'); d.polygon([(13, 13), (30, 3), (30, 24)], fill=h('fff2a0')); d.polygon([(14, 14), (29, 8), (29, 19)], fill=h('fffbe0')); d.rectangle((9, 9, 14, 18), fill=h('c0c8d8'), outline=K); d.rectangle((2, 11, 9, 16), fill=h('ff8a2a'), outline=K); d.rectangle((5, 10, 7, 11), fill=h('ff4a3a')); return m
def info(): m, d = app('a0fff0', '1f9a9a'); d.ellipse((5, 5, 26, 26), fill=W, outline=K); [d.rectangle(q, fill=K) for q in ((15, 7, 16, 9), (15, 22, 16, 24), (7, 15, 9, 16), (22, 15, 24, 16))]; d.line((16, 16, 16, 10), fill=K, width=2); d.line((16, 16, 21, 18), fill=h('ff4a3a'), width=2); return m
def clovek(): m, d = app('b0c8ff', '4a6ad0'); d.rectangle((10, 5, 21, 16), fill=h('e8b48a'), outline=K); d.rectangle((11, 6, 20, 8), fill=h('4a2c18')); d.rectangle((13, 11, 14, 12), fill=K); d.rectangle((17, 11, 18, 12), fill=K); d.rounded_rectangle((6, 18, 25, 29), 3, fill=h('ff8a2a'), outline=K); return m
BG = {'zpravy': ('0c2418', '3a8a5a', '1c4a30', '1f8a3f'), 'fotak': ('0c1a3a', '3a6ab0', '1c3458', '2a5fc0'), 'selfie': ('300c28', '9a3a7a', '4a1c3c', 'b0307f'), 'galerie': ('3a1c08', 'c0803a', '5a3418', 'c06a1a'), 'emoty': ('3a2c08', 'c0a03a', '5a4a18', 'b88a14'), 'hry': ('1a0c3a', '5a3aa8', '2c1c58', '5a28b8'), 'svitilna': ('05070e', '1c2844', '10182a', '2c3a5c'), 'info': ('08302e', '3a9a90', '18504a', '1a7f7f'), 'clovek': ('0c1434', '3a5aa0', '1c2c58', '3a56b0')}
ALL = {n: (globals()[n],) + v for n, v in BG.items()}
if __name__ == '__main__':
    R = sys.argv[1].rstrip('/') + '/assets/squarestar/'; f = R + 'font/hud.json'; j = json.load(open(f)); j['providers'] = [p for p in j['providers'] if 'pixel' not in p.get('file', '')]
    for b in range(6):
        Image.new('RGBA', (3 * 2 ** b, 3), (255, 255, 255, 255)).save(R + f'textures/font/hud/pixel{b}.png')
        for r in range(3): j['providers'].append({'type': 'bitmap', 'file': f'squarestar:font/hud/pixel{b}.png', 'height': 3, 'ascent': 8 - r * 3, 'chars': [chr(0xE140 + r * 8 + b)]})
    json.dump(j, open(f, 'w'))
