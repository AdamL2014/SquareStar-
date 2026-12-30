"""Kapky žízně do survivalové lišty. python3 tools/web/zizen.py <resource pack>"""
import json, sys
from PIL import Image
R = sys.argv[1].rstrip('/') + '/assets/squarestar/'
S = ["....#....", "...#o#...", "...#o#...", "..#wbo#..", ".#wbbbo#.", ".#wbbbo#.", ".#bbbbd#.", "..#odd#..", "...###..."]
C = {'#': (10, 28, 66), 'o': (44, 128, 226), 'b': (74, 174, 255), 'w': (214, 243, 255), 'd': (28, 92, 190)}
E = {'#': (75, 58, 74), 'o': (44, 34, 46), 'b': (44, 34, 46), 'w': (56, 44, 58), 'd': (38, 29, 40)}
im = Image.new('RGBA', (27, 9))
for k, pal in enumerate((C, C, E)):
    for y, r in enumerate(S):
        for x, c in enumerate(r):
            if c == '.': continue
            p = pal if k != 1 or x >= 4 else E      # půlka: vlevo prázdná, vpravo plná (jako jídlo)
            im.putpixel((k * 9 + x, y), p[c] + (255,))
im.save(R + 'textures/font/hud/voda.png')
f = R + 'font/hud.json'; j = json.load(open(f)); j['providers'] = [p for p in j['providers'] if 'voda' not in p.get('file', '')]
for base, asc in ((0xE120, -16), (0xE123, -17)): j['providers'].append({'type': 'bitmap', 'file': 'squarestar:font/hud/voda.png', 'height': 9, 'ascent': asc, 'chars': [''.join(chr(base + i) for i in range(3))]})
json.dump(j, open(f, 'w'))
