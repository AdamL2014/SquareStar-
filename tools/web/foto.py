"""Barvy bloků pro foťák v mobilu: pro každý blok kvádr a textury 16×16 (vršek, bok; foto.bin). python3 tools/web/foto.py <resource pack> <client.jar> → resources/foto.txt"""
import json, zipfile, os, sys, io
from PIL import Image
R = sys.argv[1].rstrip('/') + '/assets/'; Z = zipfile.ZipFile(sys.argv[2]); OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/foto.txt')
def raw(f):
    if os.path.exists(R + f): return open(R + f, 'rb').read()
    try: return Z.read('assets/' + f)
    except KeyError: return None
def J(kind, n):
    ns, p = n.split(':') if ':' in n else ('minecraft', n); b = raw(f'{ns}/{kind}/{p}.json'); return json.loads(b) if b else None
def flat(n):
    tex, el = {}, None
    while n:
        d = J('models', n)
        if d is None: break
        tex = {**d.get('textures', {}), **tex}; el = el or d.get('elements'); n = d.get('parent')
    return tex, el
C = {}
def img(t):
    if t in C: return C[t]
    ns, p = t.split(':') if ':' in t else ('minecraft', t); b = raw(f'{ns}/textures/{p}.png')
    if b: m = Image.open(io.BytesIO(b)).convert('RGBA'); m = m.crop((0, 0, m.width, m.width)) if m.height > m.width else m
    C[t] = m if b else None; return C[t]
def cells(t, tint):
    m = img(t)
    if m is None: return None
    m = m.resize((16, 16), Image.BOX) if m.size != (16, 16) else m; o = bytearray()
    for r, g, b, a in m.getdata(): o += bytes((255 if a > 100 else 0, min(255, r * tint[0] // 255), min(255, g * tint[1] // 255), min(255, b * tint[2] // 255))) if a > 100 else b'\0\0\0\0'
    o = bytes(o); return None if not any(o[::4]) else str(TILE.setdefault(o, len(TILE)))
TILE = {}
def first(b):
    v = b.get('variants')
    if v: x = next(iter(v.values())); return (x[0] if isinstance(x, list) else x)['model']
    for a in b.get('multipart', []): x = a['apply']; return (x[0] if isinstance(x, list) else x)['model']
G = (124, 189, 107); L = (119, 171, 47); rows = []
for f in sorted(n for n in Z.namelist() if n.startswith('assets/minecraft/blockstates/')):
    n = f.split('/')[-1][:-5]; m = first(J('blockstates', n) or {})
    if not m: continue
    tex, el = flat(m)
    if not el: 
        t = tex.get('particle')
        if not t or n in ('air', 'cave_air', 'void_air', 'barrier', 'structure_void', 'light', 'moving_piston', 'trial_spawner', 'petrified_oak_slab'): continue
        el = [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': {'up': {'texture': '#particle'}, 'north': {'texture': '#particle'}}}]
    def res(t):
        for _ in range(9):
            if isinstance(t, dict): t = t.get('sprite', '')
            if not t.startswith('#'): return t
            t = tex.get(t[1:], '')
        return ''
    lo = [min(min(e['from'][k], e['to'][k]) for e in el) for k in range(3)]; hi = [max(max(e['from'][k], e['to'][k]) for e in el) for k in range(3)]
    big = max(el, key=lambda e: abs((e['to'][0] - e['from'][0]) * (e['to'][2] - e['from'][2])) + abs((e['to'][1] - e['from'][1]) * 4)); cross = any(e['from'][2] == e['to'][2] for e in el) and 'rotation' in el[0]
    def face(names):
        for q in names:
            for e in [big] + el:
                if q in e.get('faces', {}): return e['faces'][q]
        return None
    out = []
    for names in (('up', 'north', 'south', 'east'), ('north', 'south', 'east', 'west', 'up')):
        a = face(names); tint = (255, 255, 255)
        if a and 'tintindex' in a: tint = (80, 125, 50) if n == 'spruce_leaves' else (128, 167, 85) if n == 'birch_leaves' else L if 'leaves' in n or n == 'vine' else (200, 30, 20) if n == 'redstone_wire' else G if n in ('grass_block', 'short_grass', 'tall_grass', 'fern', 'large_fern', 'potted_fern', 'sugar_cane', 'bush') else (32, 128, 48) if n == 'lily_pad' else (255, 255, 255)
        out.append(cells(res(a['texture']), tint) if a else None)
    a, b = out; a = a or b; b = b or a
    if not a: continue
    rows.append(' '.join([n, ','.join('%x' % round(max(0, min(16, v))) for v in lo + hi), 'x' if cross else '-', a, b if b != a else '=']))
import gzip; open(OUT, 'w').write('\n'.join(rows)); open(OUT.replace('.txt', '.bin'), 'wb').write(gzip.compress(b''.join(TILE), 9, mtime=0)); print(len(rows), 'bloků', len(TILE), 'textur', os.path.getsize(OUT.replace('.txt', '.bin')) // 1024, 'kB')
