"""Atlas textur bloků pro vlastní 3D mapu SquareStaru.
Čte originální assety Minecraftu (rozbalený client.jar: assets/minecraft/{blockstates,models,textures}),
pro každý blok najde textury horní / boční / spodní stěny a poskládá je do jednoho PNG.
Výstup: blocks.png (atlas 16×16 dlaždic) + blocks.json {blok: [top, side, bottom]} – indexy dlaždic.
Použití: python3 blockatlas.py <rozbalený_client_jar> <výstupní_složka>
"""
import json, os, sys
from PIL import Image

SRC, OUT = sys.argv[1], sys.argv[2]
A = os.path.join(SRC, "assets/minecraft")
GRASS, FOLIAGE, WATER = (124, 189, 107), (89, 174, 48), (63, 118, 228)
TINTED_FOLIAGE = ("leaves", "vine", "lily_pad")

_models = {}
def model(name):
    name = name.replace("minecraft:", "")
    if not name.startswith("block/") and not name.startswith("item/"): name = "block/" + name
    if name in _models: return _models[name]
    p = os.path.join(A, "models", name + ".json")
    m = json.load(open(p)) if os.path.exists(p) else {}
    tex, el = {}, None
    if "parent" in m and not m["parent"].startswith("builtin"):
        pm = model(m["parent"]); tex.update(pm["textures"]); el = pm["elements"]
    tex.update(m.get("textures", {}))
    if "elements" in m: el = m["elements"]
    _models[name] = {"textures": tex, "elements": el}
    return _models[name]

def resolve(tex, ref, depth=0):
    while ref and ref.startswith("#") and depth < 10: ref = tex.get(ref[1:]); depth += 1
    return ref

def first_model(bs):
    if "variants" in bs:
        v = next(iter(bs["variants"].values()))
    elif "multipart" in bs:
        v = bs["multipart"][0]["apply"]
    else: return None
    if isinstance(v, list): v = v[0]
    return v.get("model")

tiles, tile_idx = [], {}
def tile(texname, tint=None):
    if not texname: return -1
    texname = texname.replace("minecraft:", "")
    key = (texname, tint)
    if key in tile_idx: return tile_idx[key]
    p = os.path.join(A, "textures", texname + ".png")
    if not os.path.exists(p): return -1
    im = Image.open(p).convert("RGBA")
    im = im.crop((0, 0, im.width, im.width)).resize((16, 16), Image.NEAREST)   # animované textury: první snímek
    if tint:
        px = im.load()
        for y in range(16):
            for x in range(16):
                r, g, b, a = px[x, y]; px[x, y] = (r * tint[0] // 255, g * tint[1] // 255, b * tint[2] // 255, a)
    tile_idx[key] = len(tiles); tiles.append(im)
    return tile_idx[key]

out = {}
for f in sorted(os.listdir(os.path.join(A, "blockstates"))):
    name = f[:-5]
    try:
        mname = first_model(json.load(open(os.path.join(A, "blockstates", f))))
        if not mname: continue
        m = model(mname); tex = m["textures"]
        faces = {}
        tints = {}
        if m["elements"]:
            # největší prvek modelu = hlavní tvar
            el = max(m["elements"], key=lambda e: abs((e["to"][0] - e["from"][0]) * (e["to"][1] - e["from"][1]) * (e["to"][2] - e["from"][2])) + 1)
            for k, fc in el.get("faces", {}).items():
                faces[k] = resolve(tex, fc.get("texture")); tints[k] = "tintindex" in fc
        def pick(*keys):
            for k in keys:
                if k in faces and faces[k]: return faces[k], tints.get(k, False)
            for k in ("all", "end", "top", "side", "texture", "cross", "pane", "particle"):
                if k in tex: return resolve(tex, "#" + k), False
            return None, False
        top, tt = pick("up"); side, ts = pick("north", "south", "east", "west"); bot, tb = pick("down")
        if name in ("water",): top = side = bot = "block/water_still"; tt = ts = tb = True
        def tn(t, tinted):
            if not tinted: return None
            if name == "water": return WATER
            return FOLIAGE if any(s in name for s in TINTED_FOLIAGE) else GRASS
        r = [tile(top, tn(top, tt)), tile(side, tn(side, ts)), tile(bot, tn(bot, tb))]
        if r[0] < 0 and r[1] < 0: continue
        r = [x if x >= 0 else max(r) for x in r]
        out[name] = r
    except Exception as e:
        print("skip", name, e)

W = 64
H = (len(tiles) + W - 1) // W
atlas = Image.new("RGBA", (W * 16, H * 16), (0, 0, 0, 0))
for i, im in enumerate(tiles): atlas.paste(im, ((i % W) * 16, (i // W) * 16))
os.makedirs(OUT, exist_ok=True)
atlas.save(os.path.join(OUT, "blocks.png"), optimize=True)
json.dump({"w": W, "h": H, "b": out}, open(os.path.join(OUT, "blocks.json"), "w"), separators=(",", ":"))
print(len(out), "bloků,", len(tiles), "textur, atlas", atlas.size)
