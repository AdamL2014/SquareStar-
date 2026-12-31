# Vlastní ozdoby na brnění (trimy): 4 vzory a 5 materiálů. Kreslí textury, palety, atlas, ikony šablon a zapisuje i datapack.
# python3 trimy.py <složka packu> <client.jar> [nahled.png]
import sys, os, io, json, zipfile
from PIL import Image
R = sys.argv[1]; Z = zipfile.ZipFile(sys.argv[2]); HERE = os.path.dirname(os.path.abspath(__file__)); DP = HERE + '/../../src/main/resources/datapack/data/'
img = lambda p: Image.open(io.BytesIO(Z.read('assets/minecraft/textures/' + p))).convert('RGBA')
def out(p, o): p = R + '/assets/' + p; os.makedirs(os.path.dirname(p), exist_ok=True); o.save(p) if isinstance(o, Image.Image) else json.dump(o, open(p, 'w'))
def dj(p, o): os.makedirs(os.path.dirname(DP + p), exist_ok=True); json.dump(o, open(DP + p, 'w'), ensure_ascii=False)
G = [224, 192, 160, 128, 96, 64, 32, 0]
# části: (x, y) levého horního rohu v textuře 64×32; čísla = odstín palety (0 nejsvětlejší), tečka = nic
AT = {'hf': (8, 8), 'hr': (0, 8), 'hl': (16, 8), 'hb': (24, 8), 'ht': (8, 0), 'cf': (20, 20), 'cb': (32, 20), 'ao': (40, 20), 'af': (44, 20), 'ai': (48, 20), 'ab': (52, 20), 'at': (44, 16), 'lo': (0, 20), 'lf': (4, 20), 'li': (8, 20), 'lb': (12, 20)}
fl = lambda s: '/'.join(r[::-1] for r in s.split('/'))
P = {}
P['meteorit'] = dict(name='Meteoritový vzor', color='#C77DFF',   # rozžhavené praskliny od kráteru na hrudi
  hf='..2..3../.1.22.4./3..13..5/2......4/......../......../5......5/.4....5.', hr='.3..2.../2.34.1../...2..23/.....4../......../5......./.4....../..5.....', hb='...31.../.2.24.3./3.413..4/..25..3./.4....5./...4..../..5.4.../........', ht='...2..../.3.1.4../..21.3../.4.012../..310.4./...12.../..4..3../.....4..',
  cf='3..23..4/.2.12.3./..1..2../.2.33.3./1.3004.4/.23015.3/2.4005.2/.3.44.3./..2..4../.3.22.4./2..13..3/...4....', cb='..3..4../.2.22.3./3..11..4/..2..3../.1.44.3./2.4..5.4/.2.44.3./..3..4../3..12..4/.2.23.3./...4..../........',
  ao='.3../2.4./.12./..13/.2.4/3.../..../..../..../..../..../....', af='2..3/.12./..4./.3../4.../..../..../..../..../..../..../....', at='.2../..13/21../.3.4', lo='..../..../..../..../..../..../..../.3../2.4./.12./..3./.4..', lf='..../..../..../..../..../..../..../..../.3../..2./.1.4/2.3.')
P['dino'] = dict(name='Dinosauří vzor', color='#7BD66B',         # drápance a páteřní ostny
  hf='3.1..1.3/3.1..1.3/..2..2../......../......../4......4/.3.22.3./..4..4..', hr='1.2.3.../2.3.4.../.3.4..../......../...5..../..4...../.3....../4.......', hb='...12.../..2003../...13.../..3114../...24.../..4225../...35.../...4....', ht='...12.../..1002../...13.../..2003../...12.../..3114../...23.../...4....',
  cf='4......4/34....43/....1.../.1..2.1./.2.1.2.1/.2.2.3.2/..2.2.3./..3.3.3./..3..4.4/4.....43/34....43/.4....4.', cb='...12.../..1002../.2.13.3./..2003../...13.../.3.24.4./..3114../...24.../.4.35.5./..4225../...35.../...5....',
  ao='1.2./2.3./.2.3/.3.4/..../..../..../..../..../..../..../....', af='4..4/34../.4../..../..../..../..../..../..../..../..../....', at='.1../2.2./.3.3/..4.', lo='..../..../..../..../..../..../..../..../1.2./2.3./.3.4/4..4', lf='..../..../..../..../..../..../..../..../..../4..4/1.12/2.23')
P['mars'] = dict(name='Marsovský vzor', color='#FF7A3C',         # planeta s prstencem a oběžné dráhy
  hf='......../..1221../.2....3./2..00..3/3......4/4......4/......../.5....5.', hr='.....23./...23.../.23...../2......./3......./4......./.5....../........', hb='..1221../.2....3./2..12..3/3.1003.4/4.2114.4/.4....5./..4455../........', ht='..2332../.3....4./2..11..3/3.1002.4/3.1002.4/2..22..3/.3....4./..3443..',
  cf='2......3/.2....3./..1111../.100012./.100123./210012.1/.311232./1.2333.3/..1441../.2....3./3......4/........', cb='......../..1221../.2....3./2..01..3/2.1002.3/3.1012.4/3..12..4/.3....4./..3443../...1..../...2..../........',
  ao='.11./1..2/1.02/2..3/.23./..../..../..../..../..../..../....', af='2..3/..../..2./..../..../..../..../..../..../..../..../....', at='.12./1..3/2..3/.34.', lo='..../..../..../..../..../..../..../.12./1..3/2.03/2..4/.34.', lf='..../..../..../..../..../..../..../..../..../2..3/.12./3344')
P['koruna'] = dict(name='Královský vzor', color='#FFD24A',       # koruna na helmě, řetěz s medailonem na hrudi
  hf='1..00..2/11.00.22/01100112/22122322/3.4..4.3/......../......../4......4', hr='1..0..1./11.0.112/01001102/22122322/4..4..4./......../......../........', hb='1..00..2/11.00.22/01100112/22122322/3.4..4.3/......../......../........', ht='21122112/1......2/1......2/2......3/2......3/1......2/1......2/21122112',
  cf='1......2/11....22/.11..22./..1122../...00.../..1001../..2112../...22.../3......4/33344433/22122322/4.4..4.4', cb='1......2/11....22/.1....2./.2....3./..2..3../...22.../...33.../......../3......4/33344433/22122322/4.4..4.4',
  ao='0110/1221/2332/.44./..../..../..../..../..../..../..../....', af='0110/1221/2332/4..4/..../..../..../..../..../..../..../....', at='1111/1..2/1..2/2222', lo='..../..../..../..../..../..../..../..../0110/1221/4.4./....', lf='..../..../..../..../..../..../..../..../0110/1221/.44./....')
LEG = {'meteorit': ('3..23..4/.2.14.3./', '.3../2.4./.12./..3./.2.4/3.2./..1./.3.4/2.../.4../..../....'), 'dino': ('4......4/34....43/', '1.2./2.3./.3.4/..../..../1.2./2.3./.3.4/..../..../..../....'), 'mars': ('1221122 /3344433./', '.12./1..3/2.03/2..4/.34./.2../.3../.2../.3../.4../..../....'), 'koruna': ('01100112/22122322/', '1..2/2..3/1..2/2..3/3..4/..../0110/1221/..../..../..../....')}
MAT = {'meteorit': ('Meteoritový', '#B26BFF', 'f3d9ff d79bff a95cf0 7a37c9 56269a 3b1870 260c4e 150430'), 'titan': ('Titanový', '#DDE6EE', 'ffffff e6edf3 c3ced8 9eacb9 7b8a98 5c6a78 404b57 28303a'), 'uran': ('Uranový', '#8CFF5A', 'eaffb8 bfff6a 86ee3a 55c924 33991c 1f7018 124c14 0a300f'),
       'jantar': ('Jantarový', '#FFB02E', 'fff0b0 ffd05c ffab2a ec8414 c2600e 94420b 642a08 3e1805'), 'mosaz': ('Mosazný', '#E8C15A', 'fff3c0 f3d983 dcb653 b98f35 936b26 6e4c1c 4a3114 2c1b0b')}
def put(im, key, s, mask):
    x0, y0 = AT[key]
    for y, r in enumerate(s.split('/')):
        for x, c in enumerate(r):
            if c in '. ': continue
            q = (x0 + x, y0 + y)
            if mask.getpixel(q)[3]: v = G[int(c)]; im.putpixel(q, (v, v, v, 255))
HM, LM = img('entity/equipment/humanoid/diamond.png'), img('entity/equipment/humanoid_leggings/diamond.png')
for k, v in P.items():
    im = Image.new('RGBA', (64, 32)); v['hl'] = fl(v['hr']); v['ab'] = v['af']; v['lb'] = v['lf']
    for a in AT:
        if a in v: put(im, a, v[a], HM)
    out(f'squarestar/textures/trims/entity/humanoid/{k}.png', im); lg = Image.new('RGBA', (64, 32)); w, l = LEG[k]
    pad = '......../' * 9; [put(lg, a, pad + w.strip('/'), LM) for a in ('cf', 'cb')]; [put(lg, a, l, LM) for a in ('lo', 'lf', 'lb')]; out(f'squarestar/textures/trims/entity/humanoid_leggings/{k}.png', lg)
    dj(f'squarestar/trim_pattern/{k}.json', {'asset_id': f'squarestar:{k}', 'decal': False, 'description': {'text': v['name'], 'color': v['color']}})
for k, (n, c, p) in MAT.items():
    im = Image.new('RGBA', (8, 1)); [im.putpixel((i, 0), tuple(bytes.fromhex(h)) + (255,)) for i, h in enumerate(p.split())]; out(f'squarestar/textures/trims/color_palettes/{k}.png', im)
    dj(f'squarestar/trim_material/{k}.json', {'asset_name': f'ss_{k}', 'description': {'text': n + ' materiál', 'color': c}})
dj('minecraft/tags/item/trim_materials.json', {'values': ['minecraft:' + x for x in ('echo_shard', 'nether_brick', 'prismarine_crystals', 'resin_clump', 'rabbit_hide')]})
# atlas: naše vzory × všechny barvy + vanilla vzory × naše barvy
van = json.loads(Z.read('assets/minecraft/atlases/armor_trims.json'))['sources'][0]; key = van['palette_key']; mine = {f'ss_{k}': f'squarestar:trims/color_palettes/{k}' for k in MAT}
tex = [f'squarestar:trims/entity/{l}/{k}' for k in P for l in ('humanoid', 'humanoid_leggings')]
out('minecraft/atlases/armor_trims.json', {'sources': [{'type': 'minecraft:paletted_permutations', 'palette_key': key, 'permutations': {**van['permutations'], **mine}, 'textures': tex}, {'type': 'minecraft:paletted_permutations', 'palette_key': key, 'permutations': mine, 'textures': van['textures']}]})
# ikony šablon: kamenná destička s motivem
IC = {'meteorit': '....1..2/..1.32../.2.13.../1.3004.2/.23015../..4005.3/.3.44.../2..3..4.', 'dino': '1.1..1../1.2.1.1./2.2.2.2./.2.3.2.2/.3.3.3.3/..3.4.3./..4..4.4/....5...', 'mars': '..1112../.100123./.100123./21001211/.3122332/..23333./...344../........', 'koruna': '1..00..1/11.00.11/21100112/22111122/32222223/33433433/44444444/........'}
for k, ic in IC.items():
    pal = [tuple(bytes.fromhex(h)) + (255,) for h in MAT[{'meteorit': 'meteorit', 'dino': 'uran', 'mars': 'jantar', 'koruna': 'mosaz'}[k]][2].split()]; im = Image.new('RGBA', (16, 16)); B = {'meteorit': ('6b5a86', '4a3c62', '2c2140'), 'dino': ('8c8a70', '66644e', '3b3a2b'), 'mars': ('b0664a', '844532', '4f2519'), 'koruna': ('8a8f9c', '646977', '383c48')}[k]; c = [tuple(bytes.fromhex(h)) + (255,) for h in B]
    for y in range(1, 15):
        for x in range(2, 14):
            if (x in (2, 13)) and (y in (1, 14)): continue
            e = x in (2, 13) or y in (1, 14); im.putpixel((x, y), c[2] if e else c[0] if (x == 3 or y == 2) else c[1])
    for y, r in enumerate(ic.split('/')):
        for x, q in enumerate(r):
            if q != '.': im.putpixel((4 + x, 4 + y), pal[int(q)])
    [im.putpixel(q, c[0]) for q in ((7, 0), (8, 0), (7, 15), (8, 15))]; out(f'squarestar/textures/item/trim_{k}.png', im); out(f'squarestar/models/item/trim_{k}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'squarestar:item/trim_{k}'}}); out(f'squarestar/items/trim_{k}.json', {'model': {'type': 'minecraft:model', 'model': f'squarestar:item/trim_{k}'}})
if len(sys.argv) > 3:
    S = 8; o = Image.new('RGB', (4 * 330, 700), (70, 74, 90)); base = {n: (img(f'entity/equipment/humanoid/{n}.png'), img(f'entity/equipment/humanoid_leggings/{n}.png')) for n in ('netherite', 'diamond', 'iron')}
    def tint(t, m): p = [tuple(bytes.fromhex(h)) for h in MAT[m][2].split()]; t = t.copy(); [t.putpixel((x, y), p[G.index(t.getpixel((x, y))[0])] + (255,)) for x in range(64) for y in range(32) if t.getpixel((x, y))[3]]; return t
    for i, (k, m, b) in enumerate((('meteorit', 'meteorit', 'netherite'), ('dino', 'uran', 'iron'), ('mars', 'jantar', 'netherite'), ('koruna', 'mosaz', 'diamond'))):
        H = Image.alpha_composite(base[b][0], tint(Image.open(R + f'/assets/squarestar/textures/trims/entity/humanoid/{k}.png'), m)); Lg = Image.alpha_composite(base[b][1], tint(Image.open(R + f'/assets/squarestar/textures/trims/entity/humanoid_leggings/{k}.png'), m))
        for row, bk in enumerate((0, 1)):
            v = Image.new('RGBA', (16, 32)); q = lambda T, x, y, w, h: T.crop((x, y, x + w, y + h)); v.alpha_composite(q(H, 24 if bk else 8, 8, 8, 8), (4, 0)); v.alpha_composite(q(Lg, 32 if bk else 20, 20, 8, 12), (4, 8))
            leg = q(Lg, 12 if bk else 4, 20, 4, 12); leg.alpha_composite(q(H, 12 if bk else 4, 20, 4, 12)); v.alpha_composite(leg, (4, 20)); v.alpha_composite(leg.transpose(0), (8, 20)); v.alpha_composite(q(H, 32 if bk else 20, 20, 8, 12), (4, 8)); arm = q(H, 52 if bk else 44, 20, 4, 12); v.alpha_composite(arm, (0, 8)); v.alpha_composite(arm.transpose(0), (12, 8)); v = v.resize((160, 320), 0); o.paste(v, (i * 330 + row * 165, 20), v)
        ic = Image.open(R + f'/assets/squarestar/textures/item/trim_{k}.png').resize((192, 192), 0); o.paste(ic, (i * 330 + 60, 400), ic)
    o.save(sys.argv[3])
print('trimy:', len(P), 'vzory,', len(MAT), 'materiálů')
