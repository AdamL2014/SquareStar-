# Mlha a kapka lávy do lobby: python3 marsfx.py <pack>
import sys, json, numpy as np
from PIL import Image, ImageFilter
A = sys.argv[1] + '/assets/squarestar/'
for n in (1, 2, 3):                                               # chuchvalec 64×32 v kostičkách, řídne do krajů
    r = np.random.default_rng(n); W, H = 64, 32; y, x = np.mgrid[0:H, 0:W]; f = np.zeros((H, W))
    for o, k in ((4, .5), (8, .3), (16, .2)): f += k * np.array(Image.fromarray((r.random((max(2, o // 2), o)) * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC), float) / 255
    e = np.clip(1 - ((x - 31.5) / 31) ** 2 - ((y - 20) / (19 if n else 1)) ** 2, 0, 1) ** .8; a = np.clip((f - .18) * 1.5, 0, 1) * e * np.clip((H - 1 - y) / 4, 0, 1); a = np.round(a * 9) / 9 * .5; l = np.clip(1.05 - y / H * .35 + (f - .5) * .5, 0, 1)
    c = np.dstack([255 * l, 176 * l, 138 * l, a * 255]); Image.fromarray(np.clip(c, 0, 255).astype(np.uint8), 'RGBA').save(A + f'textures/item/mlha_{n}.png')
    json.dump({'textures': {'0': f'squarestar:item/mlha_{n}', 'particle': f'squarestar:item/mlha_{n}'}, 'elements': [{'from': [0, 0, 8], 'to': [16, 16, 8], 'shade': False, 'faces': {s: {'uv': [0, 0, 16, 16], 'texture': '#0'} for s in ('north', 'south')}}]}, open(A + f'models/item/mlha_{n}.json', 'w'))
def box(a, b): return {'from': a, 'to': b, 'shade': False, 'faces': {s: {'uv': [4, 4, 12, 12], 'texture': '#0'} for s in ('north', 'south', 'east', 'west', 'up', 'down')}}
json.dump({'textures': {'0': 'minecraft:block/lava_still', 'particle': 'minecraft:block/lava_still'}, 'elements': [box([2, 2, 2], [14, 14, 14]), box([4, 0, 4], [12, 16, 12]), box([0, 4, 4], [16, 12, 12]), box([4, 4, 0], [12, 12, 16])]}, open(A + 'models/item/lava_kapka.json', 'w'))
for n in ('mlha_1', 'mlha_2', 'mlha_3', 'lava_kapka'): json.dump({'model': {'type': 'minecraft:model', 'model': f'squarestar:item/{n}'}}, open(A + f'items/{n}.json', 'w'))
