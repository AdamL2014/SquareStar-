"""Dekorační bloky (dřevo, quartz, mramor, základna): python3 tools/web/bloky.py <resource pack> <složka s vanilla texturami block/> [náhled.png]
Každý blok = nota-blok ve stavu powered=true. NOTA = materiál, NÁSTROJ (hlavy mobů) = vzor. Když hra při stavění na okamžik sama změní nástroj,
zůstane nota, takže se místo cizí textury ukáže jen jiný vzor ze stejného materiálu. Seznam čte server ze src/main/resources/bloky.txt"""
import json, math, os, sys, random
from PIL import Image, ImageDraw
import numpy as np
R = sys.argv[1].rstrip('/') + '/assets/'; V = sys.argv[2].rstrip('/') + '/'; HERE = os.path.dirname(os.path.abspath(__file__))
def van(n): return np.array(Image.open(V + n + '.png').convert('RGB').crop((0, 0, 16, 16)), float)
def hx(h): return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)
def cl(a): return np.clip(a, 0, 255)
WOOD = [('oak', 'Dubov'), ('spruce', 'Smrkov'), ('birch', 'Březov'), ('jungle', 'Tropick'), ('acacia', 'Akáciov'), ('dark_oak', 'Tmavě dubov'), ('mangrove', 'Mangrovníkov'), ('cherry', 'Třešňov'), ('pale_oak', 'Bledě dubov'), ('bamboo', 'Bambusov'), ('crimson', 'Karmínov'), ('warped', 'Pokřiven')]
HEADS = ['zombie', 'skeleton', 'creeper', 'dragon', 'wither_skeleton', 'piglin', 'custom_head']
# ---------- dřevo: prkénka vystřižená z původních prken ----------
def board(p, k, L, W=4):
    """prkénko W×L vodorovně; k = které"""
    r = random.Random(k * 7 + 3); y = r.randrange(4) * 4; x = r.randrange(16); s = np.roll(p[y:y + 4], x, 1)[:W, :L].copy()
    m = p.mean((0, 1)); s = m + (s - m) * .9; s *= 1 + (r.random() - .5) * .16
    s[:W - 1] = s[:W - 1] * .55 + np.clip(s[:W - 1], m * .86, None) * .45; s[0] *= 1.08; s[-1] = s[-1] * .3 + m * .62 * .7; s[:, -1] = s[:, -1] * .3 + m * .62 * .7; s[1, 1] *= .84; s[1, -2] *= .84; return s
def parkety(p):
    o = np.zeros((16, 16, 3)); 
    for j in range(4):
        for i in range(4):
            q = (i - j) % 4
            if q == 0:
                b = board(p, i * 4 + j, 8)
                for u in range(8): o[j * 4:j * 4 + 4, (i * 4 + u) % 16] = b[:, u]
            if q == 3:
                b = board(p, i * 5 + j + 20, 8).transpose(1, 0, 2) * .93
                for u in range(8): o[(j * 4 + u) % 16, i * 4:i * 4 + 4] = b[u]
    return o
def palubky(p):
    o = np.zeros((16, 16, 3)); m = p.mean((0, 1))
    for i in range(4):
        s = np.roll(p[i * 4:i * 4 + 4], i * 5, 1).transpose(1, 0, 2).copy(); s = m + (s - m) * .8; s[:, 0] = s[:, 0] * .4 + m * 1.16 * .6; s[:, 3] = m * .52; s[:, 2] = s[:, 2] * .5 + m * .86 * .5; o[:, i * 4:i * 4 + 4] = s * (1 + (i % 2) * .05)
    return o
def kazeta(p):
    m = p.mean((0, 1)); o = m + (p - m) * .55
    def ring(a, f): o[a, a:16 - a] *= f; o[15 - a, a:16 - a] *= 2 - f - .06; o[a + 1:15 - a, a] *= f; o[a + 1:15 - a, 15 - a] *= 2 - f - .06
    ring(0, 1.16); ring(2, .66); ring(3, .8); ring(5, 1.2); o[6:10, 6:10] *= 1.05
    for k in range(6, 10): o[k, k] *= .86; o[k, 15 - k] *= .86
    return o
def mozaika(p):
    o = np.zeros((16, 16, 3))
    for q in range(4):
        x, y = q % 2 * 8, q // 2 * 8; b = np.concatenate([board(p, q * 3 + 40, 8), board(p, q * 3 + 41, 8)])
        o[y:y + 8, x:x + 8] = b if (q % 2 + q // 2) % 2 == 0 else b.transpose(1, 0, 2) * .92
    return o
# ---------- kámen ----------
def grain(c, k=5, seed=1): r = np.random.RandomState(seed); return hx(c) + r.randint(-k, k + 1, (16, 16, 1))
def tiles(b, n, gap=.72, lo=.9, hi=1.05, var=.03, seed=2):
    o = b.copy(); r = random.Random(seed)
    for y in range(0, 16, n):
        for x in range(0, 16, n):
            t = o[y:y + n, x:x + n]; t *= 1 + (r.random() - .5) * 2 * var; t[0] *= hi; t[:, 0] *= hi; t[n - 2, :] *= lo ** .5; t[n - 1] *= gap; t[:, n - 1] *= gap
    return o
def check(a, b):
    o = a.copy(); o[:8, 8:] = b[:8, 8:]; o[8:, :8] = b[8:, :8]; return tiles(o, 8, .8, .95, 1.08, 0)
def louver(b):
    o = b.copy()
    for x in range(16): o[:, x] *= (1.04, 1.0, .9, .66)[x % 4]
    o[0] *= 1.03; o[15] *= .9; return o
def hexa(b):
    o = b.copy()
    for y in range(16):
        for x in range(16):
            best = sorted((math.hypot((x - cx) * 1.0, (y - cy) * 1.0), i) for i, (cx, cy) in enumerate([(a * 8 + (c % 2) * 4 - 4 + .0, c * 8 - 4) for a in range(0, 4) for c in range(0, 4)])); e = best[1][0] - best[0][0]
            o[y, x] *= .7 if e < .95 else (1.0 + ((best[0][1] * 5) % 3 - 1) * .025)
    return o
def frame(b, inner=None):
    o = b.copy(); o[0] *= 1.05; o[:, 0] *= 1.05; o[15] *= .78; o[:, 15] *= .78
    o[3, 3:13] *= .76; o[3:13, 3] *= .76; o[12, 3:13] *= 1.06; o[3:13, 12] *= 1.06; o[4:12, 4:12] *= .97; return o
def gold(b):
    o = frame(b); g, d = hx('f2c23a'), hx('b57a16')
    for k in range(4, 12): o[4, k] = g; o[11, k] = d; o[k, 4] = g; o[k, 11] = d
    for a, c in ((7, 5.5), (8, 5.5)): pass
    for y in range(16):
        for x in range(16):
            q = abs(x - 7.5) + abs(y - 7.5)
            if q == 2: o[y, x] = hx('ffdf6e') if y < 8 else g
            if q < 2: o[y, x] = hx('e07a2a')
    return o
def veins(c, v, seed, k=.55):
    """pár klikatých žil, které navazují přes okraj bloku"""
    r = random.Random(seed); b = grain(c, 2, seed); m = np.zeros((16, 16))
    for q in range(3):
        x, y = r.randrange(16), r.randrange(16); dx = r.choice((-1, 1))
        for _ in range((15, 10, 6)[q]):
            m[y % 16, x % 16] = 1 if q == 0 else .7; m[y % 16, (x + 1) % 16] = max(m[y % 16, (x + 1) % 16], .28); t = r.random(); x += dx if t < .75 else 0; y += 1 if t > .35 else 0
    return b * (1 - m[..., None] * k) + hx(v) * m[..., None] * k
def panel(c, seed=3):
    b = grain(c, 2, seed); b[0] *= 1.12; b[:, 0] *= 1.12; b[15] *= .62; b[:, 15] *= .62; b[7] *= .74; b[8] *= 1.1
    for x, y in ((2, 2), (13, 2), (2, 5), (13, 5), (2, 10), (13, 10), (2, 13), (13, 13)): b[y, x] *= .6; b[y - 1, x] *= 1.05
    return b
def vent(c):
    b = panel(c); 
    for y in range(3, 13): b[y, 3:13] = hx('2a2f3a') if y % 2 else hx(c) * .78
    return b
def strip(c, l):
    b = panel(c); b[5] *= .6; b[6:10] = hx(l); b[7:9] = hx(l) * .4 + 255 * .6; b[10] *= 1.05; return b
def hazard(c):
    b = panel(c)
    for y in range(4, 12):
        for x in range(16): b[y, x] = hx('f5b81e') if (x + y) % 8 < 4 else hx('23232b')
    b[4] *= .8; b[11] *= .7; return b
def screen(c):
    b = panel(c); b[3:13, 2:14] = hx('0b1d33'); r = random.Random(5)
    for y in range(4, 12, 2):
        n = r.randint(3, 9); b[y, 3:3 + n] = hx(r.choice(['4be08a', '4bb8ff', 'ffb84b']))
    return b
def amber():
    o = van('stone'); a = van('honeycomb_block')
    for x, y in ((3, 3), (4, 3), (3, 4), (4, 4), (5, 4), (10, 2), (11, 2), (11, 3), (12, 3), (7, 8), (8, 8), (7, 9), (8, 9), (9, 9), (8, 10), (2, 11), (3, 11), (3, 12), (12, 11), (13, 11), (12, 12), (13, 12), (11, 12)): o[y, x] = hx('f0a020') * (1.15 if (x + y) % 3 else .85)
    for x, y in ((3, 3), (11, 2), (7, 8), (12, 11)): o[y, x] = hx('ffe08a')
    return o
B = []   # id, název, popis, skupina, nota, vzor, obrázek, svítící pruh
for n, (w, cz) in enumerate(WOOD):
    p = van(w + '_planks')
    e = 'é' if not w == 'x' else ''
    adj = lambda s: ('Pokřivené' if w == 'warped' else cz + 'é') if s else ('Pokřivená' if w == 'warped' else cz + 'á')
    for k, (i, f, t, pl) in enumerate((('parkety', parkety, 'parkety', 1), ('palubky', palubky, 'palubky', 1), ('kazeta', kazeta, 'kazeta', 0), ('mozaika', mozaika, 'mozaika', 0))): B.append((f'{w}_{i}', f'{adj(pl)} {t}', 'drevo', n, k, f(p), None, w.upper() + '_PLANKS'))
Q = 'f0ebe4'; q = grain(Q, 3); dark = grain('38343e', 4, 7); mw = veins('ececf0', '8d92a0', 11); mb = veins('26242c', 'd8a84a', 23, .7)
S = [('quartz', 12, 'QUARTZ_BLOCK', [('dlazdice', 'Quartzové dlaždice', tiles(q, 8)), ('sachovnice', 'Quartzová šachovnice', check(q, dark)), ('lamely', 'Quartzové lamely', louver(q)), ('mozaika', 'Quartzová mozaika', tiles(q, 4, .8, .96, 1.03, .06)), ('plastev', 'Quartzové šestiúhelníky', hexa(q)), ('kazeta', 'Quartzová kazeta', frame(q)), ('zlato', 'Quartz se zlatem', gold(q))]),
     ('mramor', 13, 'CALCITE', [('hladky', 'Bílý mramor', mw), ('dlazdice', 'Mramorové dlaždice', tiles(mw, 8)), ('sachovnice', 'Mramorová šachovnice', check(mw, mb)), ('kazeta', 'Mramorová kazeta', frame(mw))]),
     ('cernymramor', 14, 'POLISHED_BLACKSTONE', [('hladky', 'Černý mramor', mb), ('dlazdice', 'Černé mramorové dlaždice', tiles(mb, 8, .6, .9, 1.15)), ('lamely', 'Černé mramorové lamely', louver(mb)), ('zlato', 'Černý mramor se zlatem', gold(mb))]),
     ('zakladna', 15, 'IRON_BLOCK', [('panel', 'Bílý panel základny', panel('dfe4ea')), ('mrizka', 'Větrací mřížka', vent('dfe4ea')), ('svetlo', 'Panel se světlem', strip('dfe4ea', '4fd2ff')), ('vystraha', 'Výstražný panel', hazard('dfe4ea')), ('obrazovka', 'Panel s obrazovkou', screen('c4cbd6'))]),
     ('jantar', 17, 'STONE', [('ruda', 'Jantarová ruda', amber())]), ('marsovska', 16, 'IRON_BLOCK', [('panel', 'Marsovský panel', panel('d96a35')), ('mrizka', 'Marsovská mřížka', vent('d96a35')), ('svetlo', 'Marsovský panel se světlem', strip('d96a35', 'ffd24f'))])]
for g, n, mat, l in S:
    for k, (i, nm, im) in enumerate(l): B.append((f'{g}_{i}', nm, 'ruda' if n == 17 else 'kamen' if n < 15 else 'zakladna', n, k, im, (6, 10) if i == 'svetlo' else (3, 13) if i == 'obrazovka' else None, mat))
# silnice a směrovač (kolej pro auta): nota 18-24 = tvar, nástroj = vypnuto / zapnuto / zastávka; čte je Kolej.java
def asfalt(seed=9): r = np.random.RandomState(seed); return hx('3f4147') + r.randint(-6, 7, (16, 16, 1)) + (r.rand(16, 16, 1) < .06) * 16
def cara(b, c, x0, x1, y0=0, y1=16): o = b.copy(); o[y0:y1, x0:x1] = hx(c) + np.random.RandomState(4).randint(-9, 6, (y1 - y0, x1 - x0, 1)); return o
for k, (i, nm, im) in enumerate([('hladka', 'Silnice', asfalt()), ('cara', 'Silnice s čárou', cara(asfalt(), 'e8e4da', 7, 9, 2, 14)), ('zluta', 'Silnice se žlutou čárou', cara(asfalt(), 'e8b02e', 7, 9))]): B.append((f'silnice_{i}', nm, 'park', 17, k + 1, im, None, 'BLACK_CONCRETE'))
B.append(('kolej', 'Směrovač', 'park', 18, 0, asfalt(), None, 'BLACK_CONCRETE'))
def kolej(sh, on, stop):
    o = asfalt(); g = np.zeros((16, 16), bool); S = [(-1, 0, 2), (-1, 1, 3)]; E = [(0, 2), (1, 3), (0, 1), (1, 2), (2, 3), (3, 0), None][sh]
    def d(y, x):
        a, b = abs(x - 7.5), abs(y - 7.5)
        if sh == 0: return a
        if sh == 1: return b
        if sh == 6: return min(a, b)
        cx, cy = {2: (15.5, -.5), 3: (15.5, 15.5), 4: (-.5, 15.5), 5: (-.5, -.5)}[sh]; return abs(math.hypot(x - cx, y - cy) - 8)
    for y in range(16):
        for x in range(16):
            q = d(y, x)
            if q < 1: o[y, x] = hx('8dffa0') if on else hx('2b5a3a'); g[y, x] = on
            elif q < 2: o[y, x] = hx('22242a')
            elif q < 3: o[y, x] = hx('c9ced6') * (.92 if (x + y) % 4 == 0 else 1)
            elif q < 4: o[y, x] = hx('6f747d')
    if stop:
        for y in range(16):
            for x in range(16):
                if (x if sh == 0 else y) in (0, 1, 14, 15): o[y, x] = hx('f5b81e') if ((y if sh == 0 else x) // 4) % 2 else hx('26262c')
    return o
T = R + 'squarestar/textures/block/dek/'; os.makedirs(T, exist_ok=True); MO = R + 'squarestar/models/block/dek/'; os.makedirs(MO, exist_ok=True); IT = R + 'squarestar/items/'
state = {}
for b in B:
    i, nm, grp, n, k, im, glow, mat = b; Image.fromarray(cl(im).astype(np.uint8)).save(T + i + '.png'); t = 'squarestar:block/dek/' + i
    if glow:   # svítící pruh je samostatný kvádr, který svítí i ve tmě
        a, z = glow; F = ('north', 'south', 'east', 'west'); el = []
        for y0, y1, g in ((0, 16 - z, 0), (16 - z, 16 - a, 1), (16 - a, 16, 0)):
            e = {'from': [0, y0, 0], 'to': [16, y1, 16], 'faces': {s: {'uv': [0, 16 - y1, 16, 16 - y0], 'texture': '#t', 'cullface': s} for s in F}}
            if y0 == 0: e['faces']['down'] = {'uv': [0, 0, 16, 16], 'texture': '#p', 'cullface': 'down'}
            if y1 == 16: e['faces']['up'] = {'uv': [0, 0, 16, 16], 'texture': '#p', 'cullface': 'up'}
            if g: e['light_emission'] = 15
            el.append(e)
        m = {'parent': 'minecraft:block/block', 'textures': {'t': t, 'p': 'squarestar:block/dek/' + i.split('_')[0] + '_panel', 'particle': t}, 'elements': el}
    else: m = {'parent': 'minecraft:block/cube_all', 'textures': {'all': t}}
    json.dump(m, open(MO + i + '.json', 'w')); json.dump({'model': {'type': 'minecraft:model', 'model': 'squarestar:block/dek/' + i}}, open(IT + 'dek_' + i + '.json', 'w')); state[(HEADS[k], n)] = i
KO = {}
for h, i in (('piglin', 'cara'), ('custom_head', 'zluta')):   # stejná čára otočená na druhou stranu
    json.dump({'parent': 'minecraft:block/cube_all', 'textures': {'all': 'squarestar:block/dek/silnice_' + i + '2'}}, open(MO + f'silnice_{i}2.json', 'w')); Image.open(T + f'silnice_{i}.png').rotate(90).save(T + f'silnice_{i}2.png'); KO[(h, 17)] = f'silnice_{i}2'
for sh in range(7):
    for h in range(4):
        on, stop = h & 1, h >> 1
        if stop and sh > 1: KO[(HEADS[h], 18 + sh)] = f'kolej_{sh}_{on}'; continue
        i = f'kolej_{sh}_{h}'; im = kolej(sh, on, stop); Image.fromarray(cl(im).astype(np.uint8)).save(T + i + '.png'); t = 'squarestar:block/dek/' + i; side = 'squarestar:block/dek/silnice_hladka'; F = ('north', 'south', 'east', 'west', 'down', 'up')
        el = [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': {f: {'texture': '#t' if f == 'up' else '#s', 'cullface': f} for f in F}}]
        if on:   # svítící jádro: řádky zelených pixelů těsně nad povrchem (nota-blok neumí průhlednou texturu)
            q = np.all(np.abs(im - hx('8dffa0')) < 1, axis=2)
            for y in range(16):
                x = 0
                while x < 16:
                    if not q[y, x]: x += 1; continue
                    x0 = x
                    while x < 16 and q[y, x]: x += 1
                    el.append({'from': [x0, 16.01, y], 'to': [x, 16.01, y + 1], 'light_emission': 15, 'shade': False, 'faces': {'up': {'uv': [x0, y, x, y + 1], 'texture': '#t', 'cullface': 'up'}}})
        json.dump({'parent': 'minecraft:block/block', 'textures': {'t': t, 's': side, 'particle': side}, 'elements': el}, open(MO + i + '.json', 'w')); KO[(HEADS[h], 18 + sh)] = i
json.dump({'model': {'type': 'minecraft:model', 'model': 'squarestar:block/dek/kolej_0_1'}}, open(IT + 'dek_kolej.json', 'w')); state.update(KO)
first = {b[3]: b[0] for b in reversed(B) if b[4] == 0}
INS = ['harp', 'basedrum', 'snare', 'hat', 'bass', 'flute', 'bell', 'guitar', 'chime', 'xylophone', 'iron_xylophone', 'cow_bell', 'didgeridoo', 'bit', 'banjo', 'pling'] + HEADS
f = R + 'minecraft/blockstates/note_block.json'; old = {k: v for k, v in json.load(open(f))['variants'].items() if 'squarestar:' in v['model'] and '/dek/' not in v['model'] and k.endswith('powered=false')}; vs = {}
for ins in INS:
    for n in range(25):
        k = f'instrument={ins},note={n},powered='; vs[k + 'false'] = old.get(k + 'false', {'model': 'minecraft:block/note_block'}); d = state.get((ins, n)) or (f'kolej_{n - 18}_0' if n >= 18 else first.get(n)); vs[k + 'true'] = {'model': 'squarestar:block/dek/' + d if d else 'minecraft:block/note_block'}
json.dump({'variants': vs}, open(f, 'w'))
open(os.path.join(HERE, '../../src/main/resources/bloky.txt'), 'w').write('\n'.join('|'.join((b[0], b[1], b[2], str(b[3]), HEADS[b[4]], b[7])) for b in B))
print(len(B), 'bloků,', len(vs), 'stavů')
if len(sys.argv) > 3:
    s = 3; o = Image.new('RGB', (14 * 52, 6 * 52), (30, 28, 38))
    for j, b in enumerate(B):
        im = Image.fromarray(cl(b[5]).astype(np.uint8)); w = Image.new('RGB', (32, 32)); [w.paste(im, (a * 16, c * 16)) for a in (0, 1) for c in (0, 1)]; o.paste(w.resize((48, 48), 0), (j // 6 % 14 * 52 + 2, j % 6 * 52 + 2))
    o.resize((14 * 78, 6 * 78), 0).save(sys.argv[3])
