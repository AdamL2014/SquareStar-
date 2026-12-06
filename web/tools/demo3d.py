"""Ukázková data pro 3D mapu v náhledu webu (bez serveru): export lobby z testovacího serveru + jen potřebné textury.
Použití: python3 demo3d.py lobby3d.json ../../src/main/resources/web3d  -> src/js/map3d_demo.js"""
import json, sys, base64, io
from PIL import Image
d = json.load(open(sys.argv[1])); src = sys.argv[2]
b = json.load(open(src + "/blocks.json")); atlas = Image.open(src + "/blocks.png")
need = {p["n"] for p in d["palette"]} | {m["m"] for m in d["models"] if m["k"] == "b"}
tiles, remap, out = [], {}, {}
for n in sorted(need):
    if n not in b["b"]: continue
    r = []
    for t in b["b"][n]:
        if t not in remap:
            remap[t] = len(tiles); tiles.append(atlas.crop(((t % b["w"]) * 16, (t // b["w"]) * 16, (t % b["w"]) * 16 + 16, (t // b["w"]) * 16 + 16)))
        r.append(remap[t])
    out[n] = r
W = 16; H = (len(tiles) + W - 1) // W
im = Image.new("RGBA", (W * 16, H * 16))
for i, t in enumerate(tiles): im.paste(t, ((i % W) * 16, (i // W) * 16))
buf = io.BytesIO(); im.save(buf, "PNG", optimize=True)
js = "// Ukázková 3D data lobby pro náhled webu (vygenerováno tools/demo3d.py)\nexport async function demo3d() { return " + json.dumps({"data": d, "blocks": {"w": W, "h": H, "b": out}, "atlas": "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()}, separators=(",", ":")) + "; }\n"
open("src/js/map3d_demo.js", "w").write(js)
print(len(tiles), "textur,", len(js) // 1024, "kB")
