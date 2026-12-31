"""Kontrola resource packu před vydáním: písma (jedna chyba = hra zahodí celé písmo a místo něj jsou čtverečky), obrázky a zvuky. python3 kontrola.py <resource pack>"""
import json, glob, os, sys
from PIL import Image
A = sys.argv[1].rstrip('/') + '/assets/'; bad = []
def path(kind, ref, ext): ns, q = ref.split(':') if ':' in ref else ('minecraft', ref); return f'{A}{ns}/{kind}/{q}{ext}'
for f in glob.glob(A + '*/font/*.json'):
    seen = set()
    for p in json.load(open(f))['providers']:
        if p['type'] != 'bitmap': continue
        t = path('textures', p['file'], ''); n = os.path.basename(f) + ' ' + p['file']; h = p.get('height', 8); ch = p['chars']
        if not os.path.exists(t): bad.append(n + ': obrázek chybí'); continue
        w, H = Image.open(t).size; cw, cH = w / len(ch[0]), H / len(ch)
        if p['ascent'] > h: bad.append(f"{n}: ascent {p['ascent']} > height {h}")
        if len({len(r) for r in ch}) != 1: bad.append(n + ': různě dlouhé řádky')
        if cw > 256 or cH > 256: bad.append(f'{n}: znak {cw:.0f}x{cH:.0f} je větší než 256')
        for c in ''.join(ch):
            if c != '\0' and c in seen: bad.append(f'{n}: znak {ord(c):x} je dvakrát')
            seen.add(c)
S = A + 'squarestar/sounds.json'
for k, v in json.load(open(S)).items():
    for s in v['sounds']:
        s = s if isinstance(s, str) else s['name']
        if not os.path.exists(path('sounds', s, '.ogg')): bad.append(f'zvuk {k}: {s} chybí')
print('\n'.join(bad) or 'pack v pořádku'); sys.exit(bool(bad))
