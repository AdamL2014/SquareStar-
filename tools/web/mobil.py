"""3D ikony aplikací (karty a_*, volá karty.py), záhlaví oken a čtverečky na kreslení fotek: python3 tools/web/mobil.py <resource pack>
Obrázky v tools/web/app vykresluje tools/npc3d/mobil.py z opravdových 3D modelů."""
import json, math, os, sys
from PIL import Image
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'app')
NAMES = ['zpravy', 'fotak', 'selfie', 'galerie', 'emoty', 'hry', 'svitilna', 'info', 'clovek', 'pravek', 'vejce', 'vylepseni', 'krmeni', 'rekordy']
# střed záře, okraj, barva pruhu
COL = {'pravek': ('e08a4a', '3a1408', 'b0401a'), 'vejce': ('7ab85a', '142a10', '3f8a2a'), 'vylepseni': ('b878e0', '241040', '6a2fb0'), 'krmeni': ('6ab0a0', '10302c', '1f8a78'), 'rekordy': ('6aa8e8', '102448', 'c08a14'), 'zpravy': ('4fae7a', '0c2a1c', '1f8a3f'), 'fotak': ('6fa8e8', '10244a', '2a5fc0'), 'selfie': ('e87fc0', '3c1030', 'b0307f'), 'galerie': ('5a8ab8', '14283e', 'c06a1a'), 'emoty': ('a86ad8', '2a1248', 'b88a14'), 'hry': ('7a5ae8', '180c3a', '5a28b8'), 'svitilna': ('34466e', '070a16', '2c3a5c'), 'info': ('e0905a', '3c1c10', '1a7f7f'), 'clovek': ('6a8ad8', '141e44', '3a56b0')}
def rgb(h): return [int(h[i:i + 2], 16) for i in (0, 2, 4)]
def load(n, h, w=999):
    m = Image.open(f'{A}/{n}.png').convert('RGBA'); k = min(h / m.height, w / m.width); return m.resize((round(m.width * k), round(m.height * k)), Image.LANCZOS)
def bg(n):
    a, b = rgb(COL[n][0]), rgb(COL[n][1]); m = Image.new('RGB', (102, 59)); px = m.load()
    for y in range(59):
        for x in range(102):
            r = math.hypot((x - 51) / 52, (y - 22) / 32); k = min(1, max(0, round(r * 8) / 8))
            c = [p + (q - p) * k for p, q in zip(a, b)]; f = .62 if y >= 40 else 1; px[x, y] = tuple(round(v * f) for v in c)
    return m
if __name__ == '__main__':
    R = sys.argv[1].rstrip('/') + '/assets/squarestar/'; f = R + 'font/hud.json'; j = json.load(open(f)); j['providers'] = [p for p in j['providers'] if 'pixel' not in p.get('file', '') and 'hud/app_' not in p.get('file', '')]
    for b in range(6):
        for r in range(3):       # ascent nesmí být větší než height (hra by zahodila celé písmo), proto má obrázek dole průhledné řádky
            a = 8 - r * 3; h = max(3, a); m = Image.new('RGBA', (3 * 2 ** b, h)); m.paste((255, 255, 255, 255), (0, 0, m.width, 3)); m.save(R + f'textures/font/hud/pixel{b}_{r}.png')
            j['providers'].append({'type': 'bitmap', 'file': f'squarestar:font/hud/pixel{b}_{r}.png', 'height': h, 'ascent': a, 'chars': [chr(0xE140 + r * 8 + b)]})
    for i, n in enumerate(NAMES):
        m = load(n, 138); m = m if m.width <= 256 else m.resize((256, round(138 * 256 / m.width)), Image.LANCZOS); m.save(R + f'textures/font/hud/app_{n}.png'); j['providers'].append({'type': 'bitmap', 'file': f'squarestar:font/hud/app_{n}.png', 'height': 46, 'ascent': 8, 'chars': [chr(0xE160 + i)]})
    json.dump(j, open(f, 'w'))
