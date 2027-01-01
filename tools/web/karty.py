"""Obrázkové karty do oken (dialogů): každá hra má vlastní pixelovou scénu. Výstup: textures/font/karty/*.png, font/karty.json, resources/karty.txt
Použití: python3 tools/web/karty.py <resource pack>"""
import sys, os, re, json, math, random, base64, io
from PIL import Image, ImageDraw, ImageFilter
RP = sys.argv[1]; R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'); T = RP + '/assets/squarestar/textures/'
W, H, S = 102, 59, 47          # velikost karty v pixelech GUI (7 řádků textu = 63, zbylé 4 jsou mezera); od řádku S je pruh na název
def c(h): return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))
def mix(a, b, k): return tuple(round(x + (y - x) * k) for x, y in zip(a, b))
def sky(a, b, stars=0, seed=1):
    m = Image.new('RGB', (W, H)); d = ImageDraw.Draw(m); a, b = c(a), c(b); r = random.Random(seed)
    for y in range(H): d.line((0, y, W, y), fill=mix(a, b, min(1, y // 6 * 6 / 46)))
    for _ in range(stars): x, y = r.randrange(W), r.randrange(34); d.point((x, y), fill=mix(a, (255, 255, 255), r.choice((.5, .8, 1))))
    return m, d, r
def block(d, x, y, w, h, col):
    k = c(col); d.rectangle((x, y, x + w - 1, y + h - 1), fill=k); d.line((x, y, x + w - 1, y), fill=mix(k, (255, 255, 255), .32)); d.line((x, y, x, y + h - 1), fill=mix(k, (255, 255, 255), .16)); d.line((x, y + h - 1, x + w - 1, y + h - 1), fill=mix(k, (0, 0, 0), .32)); d.line((x + w - 1, y, x + w - 1, y + h - 1), fill=mix(k, (0, 0, 0), .22))
def wall(d, x, y, nx, ny, cols, r, s=6):
    for j in range(ny):
        for i in range(nx): block(d, x + i * s, y + j * s, s, s, r.choice(cols))
def hills(d, r, base, amp, col, step=4, ph=0):
    for x in range(0, W, step): h = base - round((math.sin(x * .07 + ph) + math.sin(x * .17 + ph * 2) * .5) * amp); d.rectangle((x, h, x + step - 1, H), fill=c(col)); d.line((x, h, x + step - 1, h), fill=mix(c(col), (255, 255, 255), .2))
def island(d, x, y, w, top, side):
    block(d, x, y, w, 4, top); n = 4; k = 3
    while w - k * 2 > 2: block(d, x + k, y + n, w - k * 2, 3, side); n += 3; k += 4
def beam(m, x, w, col):
    o = Image.new('RGBA', m.size); q = ImageDraw.Draw(o); q.rectangle((x - 2, 0, x + w + 1, 44), fill=c(col) + (70,)); q.rectangle((x, 0, x + w - 1, 44), fill=c(col) + (190,)); m.paste(o, (0, 0), o)
def bedwars():
    m, d, r = sky('3a66b8', 'a9c9ea'); island(d, 2, 30, 30, 'd23b3b', '8d6a4a'); island(d, 71, 26, 30, '3b62d2', '8d6a4a'); wall(d, 7, 18, 3, 2, ['c9b48a', 'bfa87c'], r); wall(d, 78, 14, 3, 2, ['c9b48a', 'bfa87c'], r); return m
def eggwars():
    m, d, r = sky('120a26', '4b2a78', 50); island(d, 0, 28, 27, 'e2df9e', 'c5c17d'); island(d, 76, 31, 26, 'e2df9e', 'c5c17d'); island(d, 36, 42, 30, 'e2df9e', 'c5c17d')
    for x, h in ((10, 16), (88, 14)): block(d, x, 28 - h if x < 50 else 31 - h, 6, h, '2b1d42'); block(d, x + 1, 24 - h if x < 50 else 27 - h, 4, 4, 'd48bff')
    return m
def bridge():
    m, d, r = sky('ff9d5c', 'ffd9a0'); island(d, -4, 32, 26, 'd23b3b', '8f3030'); island(d, 80, 32, 26, '3b62d2', '2f438f')
    for i in range(10): block(d, 22 + i * 6, 38, 6, 5, 'cf4a4a' if i < 5 else '4a6ccf')
    return m
def annirun():
    m, d, r = sky('1c2a4a', '56749c', 20); beam(m, 14, 5, 'ff5a4a'); beam(m, 83, 5, '58a0ff'); d = ImageDraw.Draw(m); hills(d, r, 42, 3, '3f6b3a'); block(d, 10, 33, 13, 10, '8a2f2f'); block(d, 79, 33, 13, 10, '2f4f9a'); return m
def arena(a, b, floor, wal, flags):
    m, d, r = sky(a, b); wall(d, 0, 16, 17, 3, wal, r)
    for i in range(6): x = 4 + i * 18; block(d, x, 12, 7, 28, wal[0]); block(d, x - 1, 11, 9, 3, wal[1]); block(d, x + 1, 17, 5, 12, flags[i * len(flags) // 6])
    wall(d, 0, 38, 17, 3, floor, r); return m
def duels(): return arena('7a2f5a', 'ffb066', ['d9bd84', 'cfb278'], ['8a5a3a', 'a8744c'], ['e0a845'])
def pvp(): return arena('5a1410', 'e0672c', ['a8452a', 'b45232', '9c3d25'], ['5a2a22', '74382c'], ['3fd0d0'])
def pvp1v1(): return arena('1d1420', '8a2f2a', ['5a4a46', '66544f'], ['3a2c2c', '4d3b39'], ['e0a845'])
def pvp5v5(): return arena('2a3a6a', 'd9a27a', ['8f8a86', '9b9692'], ['6b625e', '7f7570'], ['d23b3b', '3b62d2'])
def pvp10v10(): return arena('2b1240', 'b0467a', ['4a3a56', '554461'], ['34263f', '463453'], ['d23b3b', '3b62d2'])
def sumo():
    m, d, r = sky('f2b8c4', 'fff0dc'); d.ellipse((66, 4, 88, 26), fill=c('e2574a')); hills(d, r, 34, 3, 'b0768c', ph=1); d.ellipse((8, 34, 93, 60), fill=c('8d6a44')); d.ellipse((8, 31, 93, 57), fill=c('e4cd9a')); d.ellipse((15, 34, 86, 54), outline=c('fff6df')); return m
def skywars():
    m, d, r = sky('0a0e24', '34285c', 70, 4); d.ellipse((70, -14, 116, 32), fill=c('c9603a')); d.ellipse((76, -14, 116, 26), fill=c('dd7a4c'))
    for x, y, w in ((-3, 30, 28), (76, 37, 24), (30, 45, 40)): island(d, x, y, w, '8f8aa2', '66617c')
    return m
def uhcrun():
    m, d, r = sky('6fb4f2', 'cfeaff'); hills(d, r, 32, 4, '6fa85a', ph=2); hills(d, r, 41, 2, '5a9444')
    for x, y in ((6, 20), (82, 18)): block(d, x + 5, y + 12, 5, 14, '6b4a2c'); wall(d, x - 1, y, 3, 2, ['3f7d34', '48883c'], r)
    return m
def zombies():
    m, d, r = sky('0c1a14', '2f5a3a', 24); d.ellipse((74, 4, 92, 22), fill=c('d8f0b8')); hills(d, r, 40, 2, '24402a')
    for x in (8, 24, 78, 92): block(d, x, 32, 8, 12, '6d7a72'); d.point((x + 3, 36), fill=(20, 30, 24)); d.line((x + 2, 38, x + 5, 38), fill=(50, 60, 54))
    return m
def hideseek():
    m, d, r = sky('3a2a20', '3a2a20'); wall(d, 0, 0, 13, 6, ['7a5636', '835d3b', '71502f'], r, 8)
    for x, y, k in ((2, 25, 'a8733f'), (18, 25, 'c9b03a'), (72, 25, '5a8a4a'), (86, 25, 'a8733f'), (86, 9, '9a4a3a'), (2, 9, '7a7a82')): block(d, x, y, 15, 16, k); d.rectangle((x + 4, y + 6, x + 10, y + 8), fill=mix(c(k), (0, 0, 0), .4))
    wall(d, 0, 41, 13, 2, ['5a4030', '644836'], r, 8); return m
def murder():
    m, d, r = sky('160a10', '4a1418')
    for k in range(5): e = k * 9; d.rectangle((e, e * .5, W - 1 - e, 46 - e * .3), fill=mix(c('6a5a62'), (22, 10, 16), k / 5), outline=mix(c('8a7a80'), (22, 10, 16), k / 5))
    for x in (12, 86): block(d, x, 6, 5, 3, 'ff5040')
    o = Image.new('RGBA', m.size); q = ImageDraw.Draw(o); [q.polygon(((x, 9), (x + 5, 9), (x + 16, 46), (x - 11, 46)), fill=(255, 60, 50, 46)) for x in (12, 86)]; m.paste(o, (0, 0), o); return m
def buildbattle():
    m, d, r = sky('8cc8f0', 'e0f3ff'); wall(d, 0, 42, 17, 2, ['7fae5e', '86b765'], r); wall(d, 4, 24, 3, 3, ['d8c49a', 'cdb88c'], r); d.polygon(((1, 24), (12, 12), (24, 24)), fill=c('b0443a')); block(d, 10, 33, 6, 9, '6b4a2c')
    for i in range(4): block(d, 78, 36 - i * 6, 6 * (4 - i) if i else 24, 6, ['e2574a', 'e0a845', '4aa86a', '4a7ad2'][i])
    return m
def parkour():
    m, d, r = sky('d9602c', 'ffb878'); d.ellipse((60, 5, 74, 19), fill=c('fff0c8')); hills(d, r, 38, 4, 'a8452a', ph=3)
    for x, y in ((3, 40), (17, 33), (76, 25), (90, 17)): block(d, x, y, 11, 5, 'e0a845'); d.rectangle((x + 3, y + 5, x + 7, 62), fill=c('7a2f1f'))
    return m
def onlyup():
    m, d, r = sky('3a86d8', 'bfe4ff')
    for x, y in ((4, 12), (74, 30), (10, 36)): d.rectangle((x, y, x + 22, y + 4), fill=(255, 255, 255)); d.rectangle((x + 5, y - 3, x + 16, y), fill=(255, 255, 255))
    for i, k in enumerate(('d9544a', 'e0a845', '4aa86a', '4a7ad2', '9a5ad2', 'd9544a', 'e0a845')): block(d, 80 - (i % 2) * 13, 43 - i * 7, 14, 6, k)
    return m
def dropper():
    m, d, r = sky('0a1a30', '0a1a30')
    for k in range(7): d.rectangle((k * 7, k * 3.4, W - 1 - k * 7, 48 - k * 3.2), fill=mix(c('3f8ad0'), (8, 16, 36), k / 6), outline=mix(c('8fd0ff'), (8, 16, 36), k / 6))
    for x, y in ((8, 8), (84, 14), (18, 36), (78, 36)): block(d, x, y, 10, 5, 'e0a845')
    return m
def rover():
    m, d, r = sky('b8482a', 'f2a066'); hills(d, r, 30, 4, '8f3a24', ph=1); d.polygon(((30, 32), (72, 32), (110, 52), (-8, 52)), fill=c('4a3a3a'))
    for i in range(18): d.rectangle((i * 6, 26, i * 6 + 5, 28), fill=(240, 240, 240) if i % 2 else (30, 24, 26)); d.rectangle((i * 6, 29, i * 6 + 5, 31), fill=(30, 24, 26) if i % 2 else (240, 240, 240))
    return m
def speedrun():
    m, d, r = sky('9ad0ff', 'e8f6ff'); wall(d, 0, 36, 13, 3, ['f2f2f2', 'e8e8ea', 'dedee2'], r, 8); wall(d, 0, 20, 3, 2, ['f2f2f2', 'e4e4e8'], r, 8); wall(d, 86, 12, 2, 3, ['f2f2f2', 'e4e4e8'], r, 8); return m
def ski():
    m, d, r = sky('5a8ec8', 'dcefff'); d.polygon(((0, 14), (102, 40), (102, 62), (0, 62)), fill=c('f4faff')); d.line((0, 14, 102, 40), fill=c('b8d4ee'), width=2)
    for x, y in ((6, 6), (82, 24), (92, 28)): [d.polygon(((x, y + k * 5), (x - 5 - k, y + 8 + k * 5), (x + 5 + k, y + 8 + k * 5)), fill=c('2f6a4a')) for k in range(3)]
    return m
def beat():
    m, d, r = sky('16062e', '7a1a6a', 26); d.ellipse((32, 6, 70, 44), fill=c('ff5a8a')); [d.line((30, y, 72, y), fill=c('5a1560')) for y in (28, 32, 35, 38)]; d.rectangle((0, 38, W, H), fill=c('1a0836'))
    for y in (38, 41, 46): d.line((0, y, W, y), fill=c('38e0ff'))
    for x in range(-60, 170, 14): d.line((51 + (x - 51) * .35, 38, x, 50), fill=c('38e0ff'))
    return m
def marscity():
    m, d, r = sky('241040', 'e0563a', 30); x = 0
    while x < W:
        w, h = r.choice((9, 11, 13)), r.randrange(14, 34); d.rectangle((x, 50 - h, x + w - 1, 50), fill=c(r.choice(('2a1a3a', '34204a', '221432'))))
        for yy in range(53 - h, 48, 4):
            for xx in range(x + 2, x + w - 2, 3):
                if r.random() < .6: d.rectangle((xx, yy, xx + 1, yy + 1), fill=c(r.choice(('ffd36a', '5ae0ff', 'ff6ac0'))))
        x += w + 1
    return m
def spleef():
    m, d, r = sky('6fa8dc', 'e4f2ff')
    for y in (18, 40): [block(d, x, y, 8, 7, r.choice(('ffffff', 'eef6ff', 'e2eefa'))) for x in range(0, W, 8) if r.random() < (.62 if y == 18 else .95)]
    return m
def tntrun():
    m, d, r = sky('3a1410', 'e0602a')
    for i in range(13):
        if i not in (6, 7, 10): block(d, i * 8, 41 if i < 6 else 43, 8, 8, 'd8b878' if i % 2 else 'cbaa6a')
    for x, y, s in ((12, 20, 9), (84, 14, 11), (80, 34, 6)): d.ellipse((x - s, y - s, x + s, y + s), fill=c('ff9a3a')); d.ellipse((x - s * .55, y - s * .55, x + s * .55, y + s * .55), fill=c('fff0a8'))
    return m
def luckytower():
    m, d, r = sky('5a3ab0', 'f2a8d0', 20)
    for x, h in ((4, 22), (22, 12), (72, 14), (88, 28)):
        for y in range(50 - h, 52, 6): block(d, x, y, 10, 6, 'f2c22c' if y % 12 else 'e0a81e')
    return m
def panel(a, b, fl):
    def f():
        m, d, r = sky(a, b, 26, 7); hills(d, r, 38, 3, fl, ph=2); return m
    return f
GAMES = ['bedwars', 'eggwars', 'bridge', 'annirun', 'duels', 'skywars', 'uhcrun', 'zombies', 'hideseek', 'murder', 'buildbattle', 'parkour', 'onlyup', 'dropper', 'rover', 'speedrun', 'ski', 'beat', 'marscity', 'spleef', 'tntrun', 'luckytower', 'pvp', 'pvp1v1', 'pvp5v5', 'pvp10v10', 'sumo']
STRIP = dict(zip(GAMES, ['8a2a2a', '5a3490', 'a04a26', '2f4f8a', 'a06a1e', '3a3470', '3f7434', '2c5c3a', '7a5030', '6a1c24', '3a74a0', 'a8452a', '2f6cb0', '1f5a96', '9a3c20', '5a7ea0', '3a6ea8', '8a1f7a', '5a2a80', '3f7cb0', 'b03c20', '7a4cc0', '9a2c1c', '8a2a24', '4a4a8a', '6a2a6a', 'a04a5a']))
CATS = {'c_quick': ('arcade', '0f3a4a', '3fc0b0', '1f6a5a', '1f8a6a'), 'c_pvp': ('pvp', '4a0f14', 'e0502c', '7a2418', 'b03020'), 'c_battle': ('battle', '3a2408', 'f0a838', '8a5418', 'b0741c'), 'c_hide': ('hide', '3a0f38', 'e0609a', '7a2450', 'a83a78'), 'c_race': ('race', '0c2a50', '58b8f0', '1f5480', '2a78b0'), 'c_fun': ('fun', '143a14', '8ad050', '2c6a24', '3f8a30'), 'c_redstone': ('redstone', '30080a', 'ff5a30', '6a1410', 'a82418'), 'c_quests': ('knight', '10204a', 'f0c050', '3a3a5a', '8a6a20'), 'c_survival': ('survival', '2a5ab0', 'a8e0f0', '4a8a3a', '3f8a34'), 'c_rocket': ('rocket', '1a0f3a', 'ff7a4a', '8a3020', '7a3aa0'),
        'q_boss': ('knight', '1a1a2a', '4a4a6a', '34303a', '4a4668'), 'q_elite': ('battle', '2a0f1a', 'a83a4a', '4a1c24', '8a2a34'), 'q_mobs': ('pvp', '14281a', '6aa05a', '24402a', '3c7038')}
js = open(R + '/web/src/js/icons.js').read(); WEB = dict(re.findall(r'"?(\w+)"?: ?"data:image/png;base64,([^"]+)"', js))
def icon(n):
    f = T + 'item/icon_%s.png' % n
    if os.path.exists(f): return Image.open(f).convert('RGBA').crop((0, 0, 32, 32))
    if n not in WEB: raise SystemExit('chybí ikona ' + n)
    m = Image.open(io.BytesIO(base64.b64decode(WEB[n]))).convert('RGBA'); return m.resize((32, 32), 0)
def finish(bg, strip, art, big):
    m = bg.resize((W * 2, H * 2), 0).convert('RGBA'); sh = Image.new('RGBA', m.size); a = art.getchannel('A')
    x = (W * 2 - art.width) // 2; y = S * 2 - art.height + (0 if big else -6)
    if not big: ImageDraw.Draw(m).ellipse((W - 30, S * 2 - 11, W + 30, S * 2 - 3), fill=mix(bg.getpixel((51, 46)), (0, 0, 0), .45))
    sh.paste((0, 0, 0, 120), (x + 4, y + 4), a); m.alpha_composite(sh); m.alpha_composite(art, (x, y))
    d = ImageDraw.Draw(m); k = c(strip); d.rectangle((0, S * 2, W * 2, H * 2), fill=k); d.rectangle((0, S * 2, W * 2, S * 2 + 1), fill=(14, 9, 10)); d.rectangle((0, S * 2 + 2, W * 2, S * 2 + 3), fill=mix(k, (255, 255, 255), .3)); d.rectangle((0, H * 2 - 6, W * 2, H * 2), fill=mix(k, (0, 0, 0), .3))
    o = Image.new('RGBA', m.size); q = ImageDraw.Draw(o); e = (W * 2 - 1, H * 2 - 1); q.rectangle((2, 2, e[0] - 2, 3), fill=(255, 255, 255, 90)); q.rectangle((2, 2, 3, S * 2), fill=(255, 255, 255, 60)); m.alpha_composite(o); d = ImageDraw.Draw(m); d.rectangle((0, 0) + e, outline=(14, 9, 10), width=2)
    for p in ((0, 0), (e[0] - 1, 0), (0, e[1] - 1), (e[0] - 1, e[1] - 1)): d.rectangle((p[0], p[1], p[0] + 1, p[1] + 1), fill=(0, 0, 0, 0))
    return m
def main():
    out = T + 'font/karty'; os.makedirs(out, exist_ok=True); names = []; prov = []
    def put(n, m): m.save(out + '/%s.png' % n); prov.append({'type': 'bitmap', 'file': 'squarestar:font/karty/%s.png' % n, 'height': H, 'ascent': 3, 'chars': [chr(0xE100 + len(names))]}); names.append(n)
    for g in GAMES: put(g, finish(globals()[g](), STRIP[g], icon(g).resize((64, 64), 0), False))
    for n, (npc, a, b, fl, st) in CATS.items():
        art = Image.open(R + '/web/src/img/npc-%s.webp' % npc).convert('RGBA'); art = art.crop(art.getbbox()); k = 118 / art.height; art = art.resize((round(art.width * k), 118), Image.LANCZOS).crop((0, 0, round(art.width * k), 92)); put(n, finish(panel(a, b, fl)(), st, art, True))
    # stavební plánky (plany.txt)
    import plany
    bg = {'raketoplan': ('0c1030', '4a4aa0', '6a3a50', '3a3a7a'), 'stihacka': ('3a70b0', 'd8ecff', '6a8a5a', '35506a'), 'dopravni': ('4a9ae8', 'e8f6ff', '7ab05a', '2f6cb0'), 'raketauto': ('e0882c', 'ffe0a0', 'b07a40', 'a8452a'), 'velkaraketa': ('1a0e24', '9a4a3a', '5a2a30', '8a3a2a'), 'motorka': ('5a6ad0', 'ffd0b0', '6a6a72', '4a4a8a'), 'raketa': ('0a0e24', '5a3a8a', '8a3020', '7a2a3a'), 'auto': ('d9602c', 'ffb878', 'a8452a', 'a8452a'), 'letadlo': ('2f7ad0', 'bfe4ff', '5a9444', '2f6cb0'), 'vrtulnik': ('3f8ad8', 'dff0ff', '6fa85a', '2f7a8a'), 'balon': ('f28a5a', 'ffe0a8', '8a6a4a', 'b0563a'), 'tank': ('5a5a3a', 'c9b88a', '6a5a34', '5a6a34'), 'vrtak': ('1c1a22', '4a4048', '34303a', '5a5060'), 'tovarna': ('24303f', '6a86a0', '3a4450', '3a5a7a')}
    for n, cells in plany.plans().items(): a, b, fl, st = bg[n]; put('p_' + n, finish(panel(a, b, fl)(), st, plany.art(cells), True))
    import kouzla
    for n, (f, a, b, fl, st) in kouzla.ALL.items(): put('m_' + n, finish(panel(a, b, fl)(), st, f().resize((80, 80), 0), False))
    import souboj
    for n, (f, a, b, fl, st) in souboj.ALL.items(): put('v_' + n, finish(panel(a, b, fl)(), st, f().resize((80, 80), 0), False))
    import mobil
    for n in mobil.NAMES: put('a_' + n, finish(mobil.bg(n), mobil.COL[n][2], mobil.load(n, 84, 150), False))
    # aplikace, které přibyly až s novým mobilem: jeho 3D ikonky a barvy, ale na kartách původního vzhledu
    col = dict((n, (a, b)) for n, a, b in re.findall(r"'(\w+)': \('(\w{6})', '(\w{6})'\)", open(R + '/tools/web/telefon.py').read().split('\nI = {')[1].split('\n')[0]))
    for n in sorted(f[:-4] for f in os.listdir(R + '/tools/web/ikony3d') if f.endswith('.png')):
        if n in mobil.NAMES: continue
        a, b = col.get(n, ('8a9ae8', '3a3a8a')); h = lambda q: '%02x%02x%02x' % q; mobil.COL[n] = (a, h(mix(c(b), (0, 0, 0), .6)), h(mix(c(b), (0, 0, 0), .2))); m = Image.open(f'{R}/tools/web/ikony3d/{n}.png').convert('RGBA'); k = min(78 / m.height, 120 / m.width); put('a_' + n, finish(mobil.bg(n), mobil.COL[n][2], m.resize((round(m.width * k), round(m.height * k)), Image.LANCZOS), False))
    json.dump({'providers': prov}, open(RP + '/assets/squarestar/font/karty.json', 'w')); open(R + '/src/main/resources/karty.txt', 'w').write('\n'.join(names))
if __name__ == '__main__': main()
