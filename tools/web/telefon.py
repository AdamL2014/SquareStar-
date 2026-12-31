# Mobil vpravo na obrazovce (kreslí se jako tabule vpravo): 16 řádků po 9 px, šířka 90 px. Pozadí, tapety, ikony aplikací, bubliny.
# python3 telefon.py <složka packu> [nahled.png]   → font squarestar:telefon a src/main/resources/telefon.txt (jméno|znak|šířka)
import sys, os, json, math, random
from PIL import Image, ImageDraw
R = sys.argv[1]; HERE = os.path.dirname(os.path.abspath(__file__)); T = R + '/assets/squarestar/textures/font/telefon/'; os.makedirs(T, exist_ok=True); [os.remove(T + f) for f in os.listdir(T)]
W, H, ROW = 90, 144, 9; hx = lambda s: tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)); prov = []; meta = []; cp = [0xE000]
def glyph(name, im, asc):
    f = f'{name}.png'; im.save(T + f); c = chr(cp[0]); cp[0] += 1; prov.append({'type': 'bitmap', 'file': f'squarestar:font/telefon/{f}', 'height': im.height, 'ascent': asc, 'chars': [c]})
    a = im.getchannel('A'); w = max([x + 1 for x in range(im.width) if max(a.crop((x, 0, x + 1, im.height)).tobytes()) > 0] or [0]); meta.append(f'{name}|{ord(c):x}|{w}')
def rows(name, im): [glyph(f'{name}_{i}', im.crop((0, i * ROW, im.width, (i + 1) * ROW)), 8) for i in range(im.height // ROW)]
def mix(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))
def body(paint):
    S = 4; m = Image.new('L', (W * S, H * S)); d = ImageDraw.Draw(m); d.rounded_rectangle((0, 0, W * S - 1, H * S - 1), 11 * S, fill=255); m = m.resize((W, H), Image.LANCZOS).point(lambda v: 255 if v > 127 else 0)
    s = Image.new('L', (W * S, H * S)); d = ImageDraw.Draw(s); d.rounded_rectangle((3 * S, 3 * S, (W - 3) * S - 1, (H - 3) * S - 1), 8 * S, fill=255); s = s.resize((W, H), Image.LANCZOS).point(lambda v: 255 if v > 127 else 0)
    o = Image.new('RGBA', (W, H)); px = o.load(); mm, ss = m.load(), s.load()
    for y in range(H):
        for x in range(W):
            if not mm[x, y]: continue
            edge = x in (0, W - 1) or y in (0, H - 1) or not all(mm[a, b] for a, b in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)))
            px[x, y] = ((168, 176, 190, 255) if x < W - 8 else (120, 128, 142, 255)) if edge else paint(x, y) + (255,) if ss[x, y] else (12, 13, 16, 255)
    for x, y in ((44, 5), (45, 5), (44, 6), (45, 6)): px[x, y] = (5, 6, 9, 255)       # foťák v displeji
    return o
def nav(o):                                                       # spodní lišta: ||| ○ ‹
    d = ImageDraw.Draw(o); c = (235, 238, 245, 255); [d.line((x, 134, x, 138), fill=c) for x in (20, 22, 24)]; d.rectangle((42, 134, 46, 138), outline=c); [o.putpixel(p, o.getpixel((44, 131))) for p in ((42, 134), (46, 134), (42, 138), (46, 138))]; [o.putpixel(p, c) for p in ((68, 136), (67, 135), (67, 137), (66, 136)) if 0]; [o.putpixel((66 + abs(i), 136 + i), c) for i in range(-2, 3)]; return o
rnd = random.Random(5); st = {(rnd.randrange(4, 86), rnd.randrange(4, 80)): rnd.choice((120, 180, 255)) for _ in range(60)}
def hills(x, a, b, k): return a + b * math.sin(x * k) + b * .5 * math.sin(x * k * 2.3 + 1)
def mars(x, y):
    q = y / H; c = mix((38, 18, 48), (226, 110, 58), min(1, q * 1.35)); e = math.hypot(x - 64, y - 34)
    if (x, y) in st and y < 60: c = mix(c, (255, 255, 255), st[(x, y)] / 300)
    if e < 11: c = mix((255, 214, 150), (214, 120, 70), min(1, max(0, (x - 56 + y - 26) / 22)))
    if y > hills(x, 92, 6, .07): c = (150, 62, 38)
    if y > hills(x + 30, 106, 5, .1): c = (112, 42, 32)
    if y > hills(x + 60, 120, 4, .12): c = (74, 27, 27)
    return c
def vesmir(x, y):
    c = mix((8, 10, 28), (40, 20, 80), y / H); n = math.sin(x * .06 + y * .05) + math.sin(x * .03 - y * .08); c = mix(c, (150, 60, 190), max(0, n - .7) * .45); e = math.hypot(x - 26, y - 108)
    if (x, y) in st: c = (st[(x, y)],) * 3
    if e < 30: c = mix((90, 190, 255), (14, 34, 90), min(1, max(0, (x - 6 + y - 84) / 52))) if (math.sin(x * .3) + math.cos(y * .35 + x * .1)) < .75 else mix((120, 220, 130), (16, 60, 50), min(1, max(0, (x - 6 + y - 84) / 52)))
    return c
def les(x, y):
    X, Y = x // 3 * 3, y // 3 * 3; c = mix((120, 196, 255), (214, 238, 255), y / 90)
    if 14 < X < 40 and 27 <= Y < 33 or 20 < X < 34 and 24 <= Y < 27: c = (255, 255, 255)
    if Y > hills(X, 74, 9, .06): c = (96, 158, 88)
    if Y > hills(X + 40, 92, 6, .09): c = (88, 172, 62) if Y < hills(X + 40, 92, 6, .09) + 4 else (134, 96, 67) if (X * 7 + Y * 13) % 5 else (112, 78, 54)
    if Y > 118: c = (127, 127, 127) if (X * 5 + Y * 3) % 7 else (104, 104, 104)
    return c
def neon(x, y):
    a = math.sin(x * .045 + y * .03) * .5 + .5; b = math.sin(y * .05 - x * .02 + 1) * .5 + .5; return mix(mix((22, 10, 60), (255, 60, 160), a), mix((20, 60, 200), (60, 240, 230), b), .5 + .4 * math.sin((x + y) * .035))
def app(x, y): return (22, 24, 30) if y < 27 else (13, 14, 18)
for n, f in (('mars', mars), ('vesmir', vesmir), ('les', les), ('neon', neon), ('app', app)): rows(n, nav(body(f)))
# ikony aplikací 16×16 na plátně 18×18
I = {
 'minihry': ('ff7a3c', 'c23a1c', '..######../.########./##.####..#/#...##.##./##.###..##/##########/###....###/##......##/#........#/..........'),
 'zpravy': ('3fd46a', '1a8f3e', '.########./##########/##########/##.##.##.#/##########/##########/.########./...###..../..##....../.#........'),
 'fotak': ('8d96a8', '4a5162', '...####.../.########./##########/###....###/##..##..##/##.####.##/##..##..##/###....###/.########./..........'),
 'galerie': ('ff5fa8', 'c42a78', '##########/#........#/#.##.....#/#.##...#.#/#.....####/#..#.#####/#.########/##########/##########/..........'),
 'pratele': ('ffb52e', 'd97a10', '..##...##./.####.####/.####.####/..##...##./.........././####.####/##########/##########/##########/..........'.replace('././', './')),
 'emoty': ('ffd84a', 'e59a12', '..######../.########./##.####.##/##.####.##/##########/#.######.#/##......##/.##....##./..######../..........'),
 'kosmetika': ('c86bff', '7a2fc4', '#...##...#/##..##..##/###.##.###/##########/##########/##########/.########./.########./.........././########.'.replace('././', './')),
 'obchod': ('2fc7b0', '0f7d74', '#........./###......./..########/..#######./..#######./...#####../...######./.........././.##...##./...##...##'.replace('././', './')),
 'hudba': ('ff4f6a', 'b51d3c', '...#######/...#######/...#.....#/...#.....#/...#.....#/...#.....#/.###...###/####..####/####..####/.##....##.'),
 'hry': ('5b7bff', '2a3fb8', '.........././.########./##########/#.#####o##/...###o#o#/#.#####o##/##########/####..####/###....###/.#......#.'.replace('././', './')),
 'ukoly': ('6bd64a', '358a1e', '.........#/........##/.#.....##./##....##../.##..##.../..####..../...##...../.........././##########/..........'.replace('././', './')),
 'novinky': ('ff9a3c', 'd35a12', '.......##./.....####./#######.#./#######.##/#######.##/#######.#./.....####./.##....##./.##......./..........'),
 'svitilna': ('ffe27a', 'c79a1c', '##########/##########/.########./..######../...####.../...#..#.../...####.../...####.../...####.../...####...'),
 'pocasi': ('5cc4ff', '1f78d6', '...#..#.../....##..../.#.####.#./..######../..#######./...#######/.#########/##########/.########./..........'),
 'nastaveni': ('9aa3b2', '4d5564', '....##..../.#.####.#./.########./..##..##../####..####/####..####/..##..##../.########./.#.####.#./....##....'),
 'spawn': ('4fa8ff', '1c5ec9', '....##..../...####.../..######../.########./##########/.########./.###..###./.###..###./.###..###./..........'),
 'rezidence': ('7cc95a', '3d7d26', '....##...#/...####..#/..######.#/.#########/##########/.##.##.##./.########./.##.##.##./.##.##.##./.########.'),
 'kralovstvi': ('ffcf3c', 'b9780c', '#...##...#/##..##..##/###.##.###/##########/##########/##########/##.####.##/##########/.........././##########'.replace('././', './')),
 'pravek': ('58c06a', '1f6b38', '.....####./....##.###/....######/#...####../##..######/##.####.../#########./.#######../..##.##.../..##.##...'),
 'uloziste': ('6f8cff', '3448b0', '.########./##########/#......#.#/##########/.........././##########/#......#.#/##########/.########./..........'.replace('././', './')),
 'studio': ('ff6b4a', 'b8291a', '#.#.#.#.##/##########/#........#/#..##....#/#..####..#/#..######/#..####..#/#..##....#/#........#/##########'),
 'dilna': ('ff8ad1', 'a83284', '.......##./.....##.##/.###..#.##/#####..##./#####.##../#####..##./.###..#.##/.....##.##/.......##./..........'),
 'advent': ('f24a4a', 'a31515', '..##..##../.#..##..#./..######../##########/####..####/.........././####..####/####..####/####..####/####..####'.replace('././', './')),
 'hlas': ('49d0c0', '147a74', '...####.../...####.../...####.../.#.####.#./.#.####.#./.##.##.##./..######../....##..../....##..../..######..'),
 'parta': ('ff7f50', 'b9401c', '....##..../...####.../...####.../....##..../.##....##./####..####/.##.##.##./...####.../..######../..######..'),
 'rekordy': ('ffd23c', 'b87d0a', '.########./##.####.##/#..####..#/#..####..#/##.####.##/.########./...####.../....##..../...####.../..######..')}
def icon(c1, c2, art, sel):
    o = Image.new('RGBA', (18, 18)); a, b = hx(c1), hx(c2)
    inside = lambda x, y: 1 <= x <= 16 and 1 <= y <= 16 and not (min(x - 1, 16 - x) + min(y - 1, 16 - y) < 3 and min(x - 1, 16 - x) < 3 and min(y - 1, 16 - y) < 3)
    for y in range(18):
        for x in range(18):
            if inside(x, y): c = mix(a, b, (y - 1) / 15); c = mix(c, (255, 255, 255), .28) if not inside(x, y - 1) else c; o.putpixel((x, y), c + (255,))
            elif sel and any(inside(x + i, y + j) for i in (-1, 0, 1) for j in (-1, 0, 1)): o.putpixel((x, y), (255, 255, 255, 255))
    for y, r in enumerate(art.split('/')):
        for x, q in enumerate(r[:10]):
            if q == '#': o.putpixel((4 + x, 4 + y), (255, 255, 255, 255))
            elif q == 'o': o.putpixel((4 + x, 4 + y), (255, 214, 80, 255))
    return o
def cut(name, im):                                                # neprůhledný okraj vpravo drží stálou šířku
    for i in range(2): s = im.crop((0, i * 9, im.width, i * 9 + 9)); glyph(f'{name}_{i}', s, 8)
for k, (a, b, art) in I.items(): cut('i_' + k, icon(a, b, art, 0)); cut('s_' + k, icon(a, b, art, 1))
def bar(w, h, c, r=3, al=255):
    o = Image.new('RGBA', (w, h)); [o.putpixel((x, y), hx(c) + (al,)) for x in range(w) for y in range(h) if min(x, w - 1 - x) + min(y, h - 1 - y) >= r - 1]; return o
sel2 = bar(82, 18, '2f6bff', 4); cut('vyber', sel2); cut('radek', bar(82, 18, '23262f', 4)); glyph('vyber1', bar(82, 9, '2f6bff', 2), 8); glyph('radek1', bar(82, 9, '23262f', 2), 8)
glyph('zap', (lambda o: ([o.putpixel((x, y), (255, 255, 255, 255)) for x in range(8, 13) for y in range(2, 7)], o)[1])(bar(14, 9, '35c759', 3)), 8); glyph('vyp', (lambda o: ([o.putpixel((x, y), (255, 255, 255, 255)) for x in range(1, 6) for y in range(2, 7)], o)[1])(bar(14, 9, '5a606c', 3)), 8)
for n, c in (('ja', '2f6bff'), ('on', '343945')): [glyph(f'b_{n}_{w}', Image.new('RGBA', (w, 9), hx(c) + (255,)), 8) for w in (1, 2, 4, 8, 16, 32, 64)]
s = Image.new('RGBA', (26, 8)); d = ImageDraw.Draw(s); wh = (255, 255, 255, 255); [d.line((i * 2, 6 - i, i * 2, 6), fill=wh) for i in range(5)]; [d.point(p, fill=wh) for p in ((11, 3), (12, 2), (13, 2), (14, 2), (15, 3), (12, 4), (13, 4), (14, 4), (13, 6))]; d.rectangle((18, 2, 24, 6), outline=wh); d.rectangle((19, 3, 23, 5), fill=(90, 230, 120, 255)); d.line((25, 3, 25, 5), fill=wh); glyph('stav', s, 7)
d = Image.new('RGBA', (5, 9)); [d.putpixel((x, y), (255, 59, 48, 255)) for x in range(5) for y in range(5) if (x, y) not in ((0, 0), (4, 0), (0, 4), (4, 4))]; glyph('tecka', d, 8)
for n, c in (('p1', 255), ('p0', 110)): o = Image.new('RGBA', (3, 3), (c, c, c, 255)); glyph(n, o, 3)
# velké hodiny na zamčené obrazovce
F = {'0': '.##./#..#/#..#/#..#/#..#/#..#/.##.', '1': '..#./.##./..#./..#./..#./..#./.###', '2': '.##./#..#/...#/..#./.#../#.../####', '3': '###./...#/...#/.##./...#/...#/###.', '4': '#..#/#..#/#..#/####/...#/...#/...#', '5': '####/#.../###./...#/...#/#..#/.##.', '6': '.##./#.../#.../###./#..#/#..#/.##.', '7': '####/...#/...#/..#./..#./.#../.#..', '8': '.##./#..#/#..#/.##./#..#/#..#/.##.', '9': '.##./#..#/#..#/.###/...#/...#/.##.', ':': '..../..../.#../..../..../.#../....'}
for k, a in F.items():
    o = Image.new('RGBA', (12, 18)); [o.putpixel((x * 3 + i, 1 + int(y * 16 / 7) + j), wh) for y, r in enumerate(a.split('/')) for x, q in enumerate(r) if q == '#' for i in range(3) for j in range(int((y + 1) * 16 / 7) - int(y * 16 / 7))]; cut('c' + ('x' if k == ':' else k), o)
# hledáček foťáku (podtitulek uprostřed obrazovky, 2× zvětšený)
o = Image.new('RGBA', (240, 134)); d = ImageDraw.Draw(o)
for x, y, a, b in ((0, 0, 1, 1), (239, 0, -1, 1), (0, 133, 1, -1), (239, 133, -1, -1)): [(d.line((x, y + b * i, x + a * 18, y + b * i), fill=wh), d.line((x + a * i, y, x + a * i, y + b * 18), fill=wh)) for i in (0, 1)]
g = (255, 255, 255, 60); [d.line((x, 6, x, 127), fill=g) for x in (80, 160)]; [d.line((6, y, 233, y), fill=g) for y in (45, 89)]; d.line((116, 67, 124, 67), fill=(255, 220, 80, 255)); d.line((120, 63, 120, 71), fill=(255, 220, 80, 255)); d.ellipse((222, 8, 227, 13), fill=(255, 59, 48, 255)); glyph('hledacek', o, 79)
json.dump({'providers': prov}, open(R + '/assets/squarestar/font/telefon.json', 'w')); open(HERE + '/../../src/main/resources/telefon.txt', 'w').write('\n'.join(meta))
print('telefon:', len(prov), 'znaků')
if len(sys.argv) > 2:
    P = Image.new('RGB', (5 * 100 * 3, 160 * 3), (60, 70, 90)); L = {m.split('|')[0]: m.split('|')[0] + '.png' for m in meta}
    for i, n in enumerate(('mars', 'vesmir', 'les', 'neon', 'app')):
        a = Image.new('RGBA', (W, H)); [a.alpha_composite(Image.open(T + f'{n}_{r}.png'), (0, r * 9)) for r in range(16)]
        if n != 'app':
            ks = list(I)[(i % 2) * 10:][:16]
            for j, k in enumerate(ks): v = 's_' if j == 2 else 'i_'; [a.alpha_composite(Image.open(T + f'{v}{k}_{q}.png'), (4 + j % 4 * 21, (2 + j // 4 * 3 + q) * 9)) for q in (0, 1)]
        else:
            [a.alpha_composite(Image.open(T + ('vyber' if j == 1 else 'radek') + f'_{q}.png'), (4, (3 + j * 2 + q) * 9)) for j in range(5) for q in (0, 1)]; a.alpha_composite(Image.open(T + 'zap.png'), (68, 32))
        a.alpha_composite(Image.open(T + 'stav.png'), (58, 1)); P.paste(a.resize((W * 3, H * 3), 0), (i * 300 + 15, 24), a.resize((W * 3, H * 3), 0))
    P.save(sys.argv[2])
