"""Svítící bloky (light_emission) a živější ametyst. Použití: python3 tools/web/zare.py <resource pack> <client.jar>"""
import json, zipfile, os, sys, io, math
from PIL import Image
R = sys.argv[1].rstrip('/') + '/assets/'; Z = zipfile.ZipFile(sys.argv[2])
EM = {'amethyst_block': 9, 'budding_amethyst': 11, 'amethyst_cluster': 15, 'large_amethyst_bud': 15, 'medium_amethyst_bud': 14, 'small_amethyst_bud': 13,
      'glow_lichen': 11, 'sculk': 5, 'sculk_catalyst': 6, 'sculk_shrieker': 6, 'sculk_sensor': 9, 'sculk_vein': 6, 'verdant_froglight': 15, 'ochre_froglight': 15,
      'pearlescent_froglight': 15, 'redstone_block': 8, 'nether_portal': 15, 'enchanting_table': 5, 'end_portal_frame': 6, 'spore_blossom': 7}
EXTRA = {'cave_vines_lit': 12, 'cave_vines_plant_lit': 12, 'redstone_torch': 13, 'redstone_wall_torch': 13, 'redstone_lamp_on': 15}

def load(kind, n):
    ns, p = n.split(':') if ':' in n else ('minecraft', n); f = f'{ns}/{kind}/{p}.json'
    if os.path.exists(R + f): return json.load(open(R + f))
    try: return json.loads(Z.read('assets/' + f))
    except KeyError: return None
def flat(n):
    """model i s rodiči slitý do jednoho (textury potomka mají přednost)"""
    tex, out = {}, {}
    while n:
        d = load('models', n)
        if d is None: return None
        tex = {**d.get('textures', {}), **tex}
        for k in ('elements', 'display', 'ambientocclusion', 'gui_light'):
            if k in d and k not in out: out[k] = d[k]
        n = d.get('parent')
    return {**out, 'textures': tex} if 'elements' in out else None
def models(x, s):
    if isinstance(x, dict):
        if isinstance(x.get('model'), str): s.add(x['model'])
        for v in x.values(): models(v, s)
    elif isinstance(x, list): [models(v, s) for v in x]
    return s
jobs = {m: l for b, l in EM.items() for m in models(load('blockstates', b) or {}, set())}
jobs.update({'minecraft:block/' + m: l for m, l in EXTRA.items()})
for m, l in jobs.items():
    d = flat(m)
    if not d: print('vynecháno', m); continue
    for e in d['elements']: e['light_emission'] = max(l, e.get('light_emission', 0)); e['shade'] = e.get('shade', True) and l < 12
    ns, p = m.split(':') if ':' in m else ('minecraft', m); f = f'{R}{ns}/models/{p}.json'
    os.makedirs(os.path.dirname(f), exist_ok=True); json.dump(d, open(f, 'w'), separators=(',', ':'))
# ametyst: sytější fialová, která pomalu dýchá (snímky se plynule prolínají)
def tint(im, k):
    im = im.convert('RGBA'); q = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = q[x, y]
            if not a: continue
            v = (r + g + b) / 765
            t = (150 + 105 * v, 50 + 175 * v * v, 235 + 20 * v); w = 0.45 + 0.2 * k
            q[x, y] = tuple(min(255, int((c * (1 - w) + n * w) * (0.88 + 0.17 * k))) for c, n in zip((r, g, b), t)) + (a,)
    return im
for t in ('amethyst_block', 'budding_amethyst', 'amethyst_cluster', 'large_amethyst_bud', 'medium_amethyst_bud', 'small_amethyst_bud'):
    src = Image.open(io.BytesIO(Z.read(f'assets/minecraft/textures/block/{t}.png'))).convert('RGBA'); w = src.width
    fr = Image.new('RGBA', (w, w * 2)); fr.paste(tint(src.crop((0, 0, w, w)).copy(), 0), (0, 0)); fr.paste(tint(src.crop((0, 0, w, w)).copy(), 1), (0, w))
    o = f'{R}minecraft/textures/block/{t}.png'; fr.save(o)
    meta = {'animation': {'interpolate': True, 'frametime': 36}}
    if 'block' not in t and 'budding' not in t: meta['texture'] = {'mipmap_strategy': 'strict_cutout'}
    json.dump(meta, open(o + '.mcmeta', 'w'))
print(len(jobs), 'svítících modelů')
