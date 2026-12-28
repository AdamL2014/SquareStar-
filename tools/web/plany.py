"""Stavební plánky: prázdný model pro 'tělo' strojů, ikona plánku a obrázky staveb na karty (z opravdových modelů). Použití: python3 plany.py <resource pack> <client.jar>"""
import sys, os, json, zipfile
H0 = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, H0)
import numpy as np
from PIL import Image, ImageDraw
import mcr
from mcr import View, T, R, model
A = sys.argv[1] + '/assets/'
def loadtex(m, k):
    v = m['textures'].get(k.lstrip('#'), k)
    while v.startswith('#'): v = m['textures'][v[1:]]
    ns, n = v.split(':') if ':' in v else ('minecraft', v); p = A + ns + '/textures/' + n + '.png'; key = (p,)
    if key in CC: return CC[key]
    r = np.array(Image.open(p).convert('RGBA')); h = json.load(open(p + '.mcmeta'))['animation'].get('height', r.shape[1]) if os.path.exists(p + '.mcmeta') else r.shape[0]
    r = r[:h]; w = max(r.shape[:2]); CC[key] = np.array(Image.fromarray(r).resize((w, w), 0)); return CC[key]
CC = {}; mcr.tex = loadtex
def plans():
    d = {}; cur = None
    for l in open(H0 + '/../../src/main/resources/plany.txt', encoding='utf8'):
        l = l.strip()
        if not l or l[0] == '#': continue
        if '|' in l: cur = d[l.split('|')[0]] = []
        else: a = l.split(); cur.append((int(a[0]), int(a[1]), int(a[2]), a[3], a[4]))
    return d
YAW = {'F': 0, 'B': 180, 'L': 90, 'R': -90}
def art(cells, w=200, h=92, ss=2):
    """stavba zešikma, průhledné pozadí"""
    c = np.array([q[:3] for q in cells], float); mid = (c.min(0) + c.max(0)) / 2; best = None
    for dist in (4.5, 5.5, 6.5, 7.5, 9, 11, 13):
        v = View(w * ss, h * ss, T(0, 0, -dist) @ R('x', 22) @ R('y', 215), 30, bg=(255, 0, 255))
        for r, u, f, id, fc in cells:
            m = model('squarestar:block/' + {'hull_plate': 'hull'}.get(id, id)) if id in ('sail', 'hull_plate') else model('squarestar:item/i3d/' + id)
            v.model(m, T(r - mid[0], u - mid[1], -(f - mid[2])) @ R('y', YAW[fc]) @ T(-.5, -.5, -.5))
        a = (v.c != np.array([255, 0, 255])).any(-1); ys, xs = np.where(a)
        if ys.min() > 1 and ys.max() < h * ss - 2 and xs.min() > 1 and xs.max() < w * ss - 2: best = (v.c, a); break
    im = Image.fromarray(np.dstack([best[0], best[1] * 255]).astype(np.uint8), 'RGBA'); im = im.crop(im.getbbox())
    k = min((w - 24) / im.width, (h - 6) / im.height); return im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS)
def pack():
    js = json.loads(zipfile.ZipFile(sys.argv[2]).read('assets/minecraft/blockstates/trial_spawner.json')); js['variants']['ominous=true,trial_spawner_state=inactive'] = {'model': 'squarestar:block/telo'}
    json.dump(js, open(A + 'minecraft/blockstates/trial_spawner.json', 'w')); json.dump({'textures': {'particle': 'minecraft:block/copper_block'}, 'elements': []}, open(A + 'squarestar/models/block/telo.json', 'w'))
    m = Image.new('RGBA', (16, 16)); d = ImageDraw.Draw(m); d.rectangle((1, 3, 14, 13), fill=(28, 84, 168)); d.rectangle((1, 3, 14, 3), fill=(74, 140, 224)); d.rectangle((1, 13, 14, 13), fill=(16, 50, 108))
    for x in range(3, 14, 3): d.line((x, 4, x, 12), fill=(44, 104, 192))
    for y in (6, 9, 12): d.line((2, y, 13, y), fill=(44, 104, 192))
    for x in (0, 15): d.line((x, 2, x, 14), fill=(236, 226, 200)); d.point((x, 14), fill=(176, 160, 128))
    W = (240, 248, 255); d.polygon(((7, 4), (8, 4), (9, 6), (9, 10), (6, 10), (6, 6)), outline=W); d.point((5, 10), fill=W); d.point((10, 10), fill=W); d.point((5, 11), fill=W); d.point((10, 11), fill=W); d.line((7, 11, 8, 11), fill=(255, 150, 60)); d.line((7, 12, 8, 12), fill=(255, 210, 90))
    m.save(A + 'squarestar/textures/item/plan.png'); json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'squarestar:item/plan'}}, open(A + 'squarestar/models/item/plan.json', 'w')); json.dump({'model': {'type': 'minecraft:model', 'model': 'squarestar:item/plan'}}, open(A + 'squarestar/items/plan.json', 'w'))
if __name__ == '__main__': pack()
