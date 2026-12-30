# Druhá várka staveb: geoda, pagoda, aréna, strašidelný dům, pyramida. Vchod je vždy na -z, povrch y = -1.
import sys; sys.path.insert(0, '/tmp/str')
from vox import *
import math
def flora(d, *p): return lambda x, z: p[int(h(x, 5, z) * len(p))] if h(x, 3, z) < d else None
M = None   # vloží export: chest, mark, ladder, door

def geoda():
    s = S(); BA = mix(('smooth_basalt', 6), ('basalt', 2), ('tuff', 1)); AM = mix(('amethyst_block', 7), ('budding_amethyst', 2)); CY = 4
    R = [(13, BA), (11.9, 'calcite'), (10.9, AM)]
    for x in range(-14, 15):
        for y in range(-4, 19):
            for z in range(-14, 15):
                d = math.sqrt(x*x + ((y-CY)*1.05)**2 + z*z) + 1.1*(h(x//3, y//3, z//3)-.5)
                crack = z < -2 and abs(x + 1.4*math.sin(y*.7)) < 3.2 + (y-CY)*.34 and y >= 0      # puklina = vchod
                hole = y > 12 + 2*h(x//2, 1, z//2) and x > -3
                if d > 13.3 or crack and d > 9.5 or hole and d > 9.5: 
                    continue
                if y <= -1 and d < 10: s.set(x, y, z, AM if y == -1 else 'calcite'); continue
                if d < 10: s.set(x, y, z, 'air')
                else: s.set(x, y, z, BA if d > 12.2 else 'calcite' if d > 11 else AM)
    s.box(-2, 0, -15, 2, 3, -8, 'air')
    # obří krystaly uvnitř i venku
    for p, q, r in (((4, -1, 5), (7, 9, 8), 1.7), ((-5, -1, 4), (-7, 8, 7), 1.6), ((0, -1, 8), (0, 11, 7), 1.9), ((6, -1, -2), (9, 5, -3), 1.2), ((-6, -1, -3), (-8, 5, -4), 1.2), ((2, -1, 7), (4, 6, 4), 1.0),
                    ((15, -2, -9), (19, 8, -13), 1.7), ((14, -2, -11), (13, 5, -16), 1.1), ((-15, -2, -8), (-19, 6, -11), 1.4), ((-16, -2, 8), (-20, 9, 11), 1.6), ((15, -2, 10), (19, 5, 13), 1.3), ((9, 11, 6), (12, 18, 9), 1.3), ((-8, 11, 5), (-11, 19, 7), 1.5), ((-3, 14, 9), (-4, 20, 12), 1.1)):
        s.line(p, q, r, AM, .8)
    for x in range(-9, 10):
        for z in range(-9, 10):
            if s.get(x, -1, z) in ('amethyst_block',) and s.get(x, 0, z) == 'air' and abs(x) > 1 and h(x, 9, z) < .34: s.set(x, 0, z, ('amethyst_cluster[facing=up]', 'large_amethyst_bud[facing=up]', 'medium_amethyst_bud[facing=up]')[int(h(x, 8, z)*3)])
    for x, z in ((-3, 1), (3, 1), (-3, 6), (3, 3)): s.set(x, -1, z, 'pearlescent_froglight')
    s.box(-1, -1, -14, 1, -1, 3, mix(('calcite', 3), ('smooth_basalt', 1)))
    s.ground(22, lambda x, y, z: 'calcite' if math.hypot(x, z) < 16 and h(x//2, 2, z//2) < .4 else 'smooth_basalt' if math.hypot(x, z) < 17 and h(x, 3, z) < .35 else 'grass_block', dec=flora(.16, 'short_grass', 'allium', 'short_grass', 'fern')); return s

def pagoda():
    s = S(); W = 'white_concrete'; P = 'stripped_crimson_stem'; RF = 'dark_prismarine'; BM = 'stripped_dark_oak_log'; K = mix(('stone_bricks', 5), ('polished_andesite', 2))
    s.box(-10, 0, -10, 10, 0, 10, K); s.box(-9, 1, -9, 9, 1, 9, 'spruce_planks'); s.box(-10, 1, -10, 10, 1, 10, 'smooth_stone_slab', False)
    for i in range(2): s.box(-2, i, -12+i, 2, i, -12+i, 'stone_brick_stairs[facing=south]')
    s.box(-2, 1, -10, 2, 1, -10, 'spruce_planks'); y = 2
    for k, a in enumerate((7, 6, 5, 4)):
        H = 5 if k == 0 else 4
        s.box(-a, y, -a, a, y+H-1, a, W); s.box(-a+1, y, -a+1, a-1, y+H-1, a-1, 'air')
        for c in range(-a, a+1):
            if (c+a) % (a if a != 5 else 5) == 0 or abs(c) == a:
                for q in (-a, a): s.box(c, y, q, c, y+H-1, q, P); s.box(q, y, c, q, y+H-1, c, P)
        for c in range(-a+1, a):   # papírová okna
            if s.get(c, y, a) == W:
                for q in (-a, a):
                    for yy in range(y+1, y+H-1): s.set(c, yy, q, 'white_stained_glass'); s.set(q, yy, c, 'white_stained_glass')
                    s.set(c, y, q, 'spruce_planks'); s.set(q, y, c, 'spruce_planks')
        s.box(-a, y+H-1, -a, a, y+H-1, -a, BM+'[axis=x]'); s.box(-a, y+H-1, a, a, y+H-1, a, BM+'[axis=x]'); s.box(-a, y+H-1, -a, -a, y+H-1, a, BM+'[axis=z]'); s.box(a, y+H-1, -a, a, y+H-1, a, BM+'[axis=z]')
        t = y+H; e = a+3
        for r in range(4):                                                   # prohnutá střecha
            w = e-r
            if r == 3 and k < 3: break
            for c in range(-w, w+1):
                for sx, f1, f2 in ((-1, 'south', 'east'), (1, 'north', 'west')):
                    s.set(c, t+r-(r == 0 and 0), sx*w, f'{RF}_stairs[facing={f1}]'); s.set(sx*w, t+r, c, f'{RF}_stairs[facing={f2}]')
            for sx in (-1, 1):
                for sz in (-1, 1):
                    s.set(sx*w, t+r, sz*w, RF)
                    if r == 0: s.set(sx*w, t, sz*w, 'gold_block'); s.set(sx*w, t+1, sz*w, RF+'_slab'); s.set(sx*w, t-1, sz*w, 'lantern[hanging=true]')
            s.box(-w+1, t+r, -w+1, w-1, t+r, w-1, 'spruce_planks' if r == 0 else 'air')
        s.box(-a+1, t, -a+1, a-1, t, a-1, 'spruce_planks'); y = t+1
        if k < 3:                                                             # podlaží nad střechou
            b = (6, 5, 4)[k]; s.box(-b-1, t+1, -b-1, b+1, t+2, b+1, 'air'); 
            for r in (1, 2):
                w = e-r
                for c in range(-w, w+1):
                    for sx, f1, f2 in ((-1, 'south', 'east'), (1, 'north', 'west')):
                        if w > b: s.set(c, t+r, sx*w, f'{RF}_stairs[facing={f1}]'); s.set(sx*w, t+r, c, f'{RF}_stairs[facing={f2}]')
                for sx in (-1, 1):
                    for sz in (-1, 1): s.set(sx*w, t+r, sz*w, RF)
    for r in range(4, 8):
        w = 7-r
        if w >= 0: s.box(-w, t+r-0, -w, w, t+r, w, RF)
    for i, b in enumerate(('gold_block', 'gold_block', 'lightning_rod')): s.set(0, t+8+i-1, 0, b)
    s.floors = (2, 8, 13, 18)
    # zahrada: jezírko, mostek, třešně, lucerny
    for x in range(11, 20):
        for z in range(-6, 7):
            d = math.hypot((x-15)/4.2, z/6)
            if d < 1: s.set(x, -1, z, 'water'); s.set(x, -2, z, 'clay'); (h(x, 4, z) < .14) and s.set(x, 0, z, 'lily_pad')
            elif d < 1.25: s.set(x, -1, z, 'moss_block')
    for x in range(11, 20): s.box(x, 0 if x in (11, 19) else 1, -1, x, 0 if x in (11, 19) else 1, 1, 'crimson_slab' if x in (11, 19) else 'crimson_planks' if x in (12, 18) else 'crimson_slab[type=bottom]')
    for x, z, H in ((-15, -10, 6), (-16, 6, 7), (13, 14, 6), (12, -14, 5)):
        s.curve([(x, -1, z), (x+1, H*.6, z), (x-1, H, z+1)], .5, 'cherry_log'); LV = lambda a, b, c: 'cherry_leaves' if h(a, b, c, 3) < .9 else None
        s.ell(x-1, H+1, z+1, 3.6, 2.2, 3.6, LV, over=False); s.ell(x+1, H, z-1, 2.6, 1.7, 2.6, LV, over=False)
    for x, z in ((-4, -14), (4, -14), (-4, -18), (4, -18)): s.set(x, 0, z, 'stone_brick_wall'); s.set(x, 1, z, 'chiseled_stone_bricks'); s.set(x, 2, z, 'lantern'); s.set(x, 3, z, 'stone_brick_slab') if 0 else None
    for sx in (-4, 4): s.box(sx, 0, -20, sx, 6, -20, 'stripped_crimson_stem')                  # brána torii
    s.box(-6, 7, -20, 6, 7, -20, 'crimson_planks'); s.box(-5, 5, -20, 5, 5, -20, 'crimson_planks'); s.box(-7, 8, -20, 7, 8, -20, 'blackstone_slab'); s.set(0, 6, -20, 'gold_block')
    s.ground(22, lambda x, y, z: ('gravel' if h(x, 1, z) < .5 else 'stone_bricks') if abs(x) <= 1 and z < -10 else 'moss_block' if h(x//3, 2, z//3) < .3 else 'grass_block', dec=lambda x, z: None if abs(x) <= 2 and z < -10 else flora(.2, 'short_grass', 'pink_petals[flower_amount=4]', 'pink_petals[flower_amount=3]', 'fern')(x, z)); return s

def arena():
    s = S(); SA = mix(('smooth_sandstone', 5), ('sandstone', 3), ('cut_sandstone', 2)); PI = 'chiseled_sandstone'
    for x in range(-23, 24):
        for z in range(-23, 24):
            d = math.hypot(x, z); an = math.atan2(z, x)
            if d > 22.4: continue
            if d <= 12.4: s.set(x, -1, z, mix(('sand', 6), ('sandstone', 1), ('red_sand', .6))); s.box(x, 0, z, x, 12, z, 'air'); continue
            if d <= 13.4: s.box(x, 0, z, x, 3, z, SA); s.set(x, 4, z, 'sandstone_wall'); continue
            ruin = 11 - int(4.2*max(0, math.sin(an*2+.6)) + 2.4*h(int(an*4), 3, 0))                      # rozbitá koruna
            if d <= 20: 
                st = 3 + int((d-13.4)/1.25); s.box(x, 0, z, x, min(st, ruin), z, SA); continue
            arch = abs(((an*180/math.pi+360) % 15)-7.5) < 3.6
            for y in range(0, ruin+1):
                b = None if d > 21.3 and arch and y % 6 in (1, 2, 3) else 'smooth_sandstone' if y % 6 == 5 else SA
                if b: s.set(x, y, z, b)
                else: s.set(x, y, z, 'air')
    for a in (-90, 90):                                                                                  # dvě brány
        g = -1 if a < 0 else 1
        s.box(-2, 0, 12*g, 2, 3, 23*g, 'air'); s.box(-3, 0, 12*g, -3, 4, 22*g, SA); s.box(3, 0, 12*g, 3, 4, 22*g, SA); s.box(-3, 4, 12*g, 3, 4, 22*g, 'cut_sandstone'); s.box(-2, -1, 12*g, 2, -1, 22*g, 'smooth_sandstone')
        for x in (-2, 2): s.set(x, 3, 13*g, 'iron_bars'); s.set(x, 3, 21*g, 'lantern[hanging=true]')
        s.box(-1, 3, 13*g, 1, 3, 13*g, 'iron_bars')
    s.box(13, 4, -3, 18, 8, 3, 'air'); s.box(12, 3, -3, 18, 3, 3, 'red_terracotta'); s.box(12, 4, -3, 12, 4, 3, 'sandstone_wall')          # lóže
    for z in (-3, 3): s.box(13, 4, z, 13, 7, z, PI); s.box(18, 4, z, 18, 7, z, PI)
    s.box(12, 8, -4, 19, 8, 4, 'red_wool'); s.box(12, 8, -2, 19, 8, -2, 'white_wool'); s.box(12, 8, 2, 19, 8, 2, 'white_wool'); s.set(16, 4, 0, 'gold_block'); s.set(17, 4, 0, 'gold_block'); s.set(17, 5, 0, 'gold_block')
    for z in range(4, 8): s.box(13, z-0 if 0 else 4, z, 19, 9, z, 'air')                                 # schodiště k lóži
    for i in range(5): s.box(9+i-1, i-1, 9, 9+i-1, i-1, 10, 'air') if 0 else None
    for i in range(4): s.box(-11, i, -2+i, -10, i, -2+i, 'sandstone_stairs[facing=south]'); s.box(-11, 0, -1+i, -10, i-1 if i else 0, -1+i, SA) if i else None
    for a in range(0, 360, 45):
        x, z = round(8.5*math.cos(math.radians(a+22))), round(8.5*math.sin(math.radians(a+22))); H = (3, 1, 4, 2)[a//45 % 4]; s.box(x, 0, z, x, H, z, 'cut_sandstone'); s.set(x, H+1, z, 'campfire' if H > 2 else 'sandstone_slab')
    s.ground(24, lambda x, y, z: 'coarse_dirt' if h(x//2, 1, z//2) < .3 else 'grass_block', dec=flora(.12, 'short_grass', 'dead_bush', 'short_grass')); return s

def dum():
    s = S(); D = mix(('dark_oak_planks', 5), ('spruce_planks', 1.4)); LG = 'stripped_dark_oak_log'; K = mix(('cobbled_deepslate', 4), ('mossy_cobblestone', 2), ('cobblestone', 2))
    s.box(-9, 0, -6, 9, 0, 7, K); s.box(-8, 0, -5, 8, 0, 6, 'dark_oak_planks')
    s.box(-8, 1, -5, 8, 9, 6, D); s.box(-7, 1, -4, 7, 4, 5, 'air'); s.box(-7, 5, -4, 7, 5, 5, 'dark_oak_planks'); s.box(-7, 6, -4, 7, 9, 5, 'air')
    for x in (-8, -3, 3, 8):
        for z in (-5, 6): s.box(x, 1, z, x, 9, z, 'dark_oak_log')
    for z in (0,): s.box(-8, 1, z, -8, 9, z, 'dark_oak_log'); s.box(8, 1, z, 8, 9, z, 'dark_oak_log')
    s.box(-8, 5, -5, 8, 5, -5, LG+'[axis=x]'); s.box(-8, 5, 6, 8, 5, 6, LG+'[axis=x]')
    for yy in (2, 7):                                                                                     # okna, některá zatlučená
        for x in (-6, -5, 5, 6):
            for z in (-5, 6):
                for k in (0, 1): s.set(x, yy+k, z, 'gray_stained_glass_pane' if h(x, yy+k, z) < .6 else 'cobweb' if h(x, yy+k, z) < .8 else 'air')
        for z in (-3, -2, 2, 3):
            for x in (-8, 8):
                for k in (0, 1): s.set(x, yy+k, z, 'gray_stained_glass_pane' if h(x, yy+k, z, 2) < .6 else 'air')
    for x in (-1, 0, 1): s.box(x, 7, -5, x, 8, -5, 'gray_stained_glass_pane')
    for i in range(8):                                                                                    # střecha (hřeben podél x), děravá
        y = 10+i; z0, z1 = -6+i, 7-i
        if z0 > z1: break
        for x in range(-9, 10):
            hol = h(x//2, i//2, 3) < .10
            if not hol: s.set(x, y, z0, 'deepslate_tile_stairs[facing=south]'); s.set(x, y, z1, 'deepslate_tile_stairs[facing=north]')
        for x in (-8, 8): s.box(x, y, z0+1, x, y, z1-1, D) if z0+1 <= z1-1 else None
        if z0+1 <= z1-1: s.box(-7, y, z0+1, 7, y, z1-1, 'air')
    s.box(-9, 16, 0, 9, 16, 1, 'deepslate_tile_slab')
    for x in (-8, 8): s.set(x, 12, 0, 'cobweb'); s.set(x, 12, 1, 'gray_stained_glass_pane')
    s.box(5, 10, 2, 6, 18, 3, K); s.set(5, 19, 2, 'campfire'); s.set(6, 19, 3, 'cobblestone_wall')
    # věžička
    s.box(-12, 0, -8, -8, 13, -4, D); s.box(-11, 1, -7, -9, 13, -5, 'air'); s.box(-11, 0, -7, -9, 0, -5, 'dark_oak_planks')
    for x in (-12, -8):
        for z in (-8, -4): s.box(x, 0, z, x, 13, z, 'dark_oak_log')
    for yy in (3, 10): s.set(-10, yy, -8, 'gray_stained_glass_pane'); s.set(-10, yy+1, -8, 'gray_stained_glass_pane'); s.set(-12, yy, -6, 'gray_stained_glass_pane'); s.set(-12, yy+1, -6, 'gray_stained_glass_pane')
    for i in range(5):
        a = 3-(i+1)//2
        for yy in (14+2*i, 15+2*i): 
            if a > 0: s.box(-10-a, yy, -6-a, -10+a, yy, -6+a, 'deepslate_tiles'); a > 1 and s.box(-10-a+1, yy, -6-a+1, -10+a-1, yy, -6+a-1, 'air')
    s.box(-10, 22, -6, -10, 24, -6, 'dark_oak_fence'); 
    s.box(-9, 1, -4, -8, 3, -4, 'air')
    # veranda
    s.box(-4, 0, -9, 4, 0, -7, 'dark_oak_planks'); s.box(-1, 0, -10, 1, 0, -10, 'dark_oak_stairs[facing=south]')
    for x in (-4, 4): s.box(x, 1, -9, x, 3, -9, 'dark_oak_fence')
    s.box(-5, 4, -9, 5, 4, -6, mix(('dark_oak_slab', 6), ('air', 1))); s.set(3, 3, -8, 'soul_lantern[hanging=true]'); s.set(-3, 3, -8, 'cobweb'); s.box(0, 1, -5, 0, 2, -5, 'air')
    # zahrada: náhrobky, suché stromy, plot
    for x, z in ((13, -8), (16, -8), (13, -4), (16, -4), (13, 0), (16, 0)):
        s.set(x, 0, z, 'cobblestone_wall' if h(x, 1, z) < .4 else 'chiseled_stone_bricks'); s.set(x, 1, z, 'stone_brick_slab'); s.set(x, -1, z-1, 'podzol'); s.set(x, -1, z-2, 'podzol')
    for x, z, a in ((-16, 4, .5), (14, 9, 2.4), (-14, -14, 4)):
        s.line((x, -1, z), (x+1, 6, z), .8, 'dark_oak_log', .5)
        for k in range(5): b = a+k*1.35; s.curve([(x+.5, 3+k*.8, z), (x+2.4*math.cos(b), 5+k*.8, z+2.4*math.sin(b)), (x+4*math.cos(b), 6.6+k*.7, z+4*math.sin(b))], .4, 'dark_oak_wood')
    for x, z in ((-3, -14), (3, -14), (8, -12), (-6, -12)): s.set(x, 0, z, 'jack_o_lantern[facing=north]' if x % 2 else 'carved_pumpkin[facing=north]')
    for a in range(0, 360, 5):
        x, z = 20*math.cos(math.radians(a)), 20*math.sin(math.radians(a))
        if abs(x) > 2 and h(a, 1) < .8: s.set(x, 0, z, 'dark_oak_fence')
    s.ground(22, lambda x, y, z: 'podzol' if h(x//2, 1, z//2) < .4 else 'coarse_dirt' if h(x, 2, z) < .25 or abs(x) <= 1 and z < -9 else 'grass_block', dec=lambda x, z: None if abs(x) <= 1 and z < -9 else flora(.2, 'dead_bush', 'fern', 'brown_mushroom', 'short_grass')(x, z)); return s

def pyramida():
    s = S(); K = mix(('sandstone', 6), ('smooth_sandstone', 3), ('cut_sandstone', 2)); N = 18
    for y in range(N):
        a = N-y
        for x in range(-a, a+1):
            for z in range(-a, a+1):
                if max(abs(x), abs(z)) >= a-1 or y == 0: s.set(x, y, z, 'gold_block' if y >= N-2 else 'orange_terracotta' if y % 6 == 5 and max(abs(x), abs(z)) == a else K)
                else: s.set(x, y, z, 'sandstone')
        for c in range(-a, a+1):
            if h(c, y, 5) < .06 and y < N-3: s.set(c, y, -a, 'sandstone_stairs[facing=south]'); s.set(a, y, c, 'air') if h(c, y, 6) < .5 else None
    # vstupní portál
    s.box(-4, 0, -20, 4, 6, -14, 'cut_sandstone'); s.box(-5, 7, -21, 5, 7, -14, 'smooth_sandstone'); s.box(-4, 6, -21, 4, 6, -21, 'blue_terracotta'); s.set(0, 6, -21, 'gold_block')
    for x in (-3, 3): s.box(x, 0, -21, x, 5, -21, 'chiseled_sandstone')
    s.box(-1, 0, -21, 1, 3, -8, 'air'); s.box(-1, -1, -22, 1, -1, -8, 'smooth_sandstone')
    # chodba, síň s pokladem, boční komory
    s.box(-6, 0, -8, 6, 6, 6, 'air'); s.box(-6, -1, -8, 6, -1, 6, mix(('smooth_sandstone', 3), ('blue_terracotta', .6), ('orange_terracotta', .6)))
    for x in (-4, 4):
        for z in (-6, -1, 4): s.box(x, 0, z, x, 6, z, 'chiseled_sandstone'); s.set(x, 3, z, 'gold_block')
    s.box(-2, 0, 3, 2, 0, 6, 'red_sandstone'); s.box(-2, 0, 2, 2, 0, 2, 'red_sandstone_stairs[facing=south]'); s.box(-1, 1, 4, 1, 1, 5, 'gold_block'); s.box(-1, 2, 5, 1, 3, 5, 'blue_terracotta'); s.set(0, 4, 5, 'gold_block')      # sarkofág
    for x in (-5, 5): s.set(x, 0, -7, 'campfire'); s.set(x, 5, 5, 'lantern[hanging=true]'); s.set(x, 5, -2, 'lantern[hanging=true]'); s.set(x, 6, 5, 'sandstone_wall') ; s.set(x, 6, -2, 'sandstone_wall')
    for g in (-1, 1): s.box(7*g, 0, -2, 9*g, 2, -2, 'air'); s.box(10*g, 0, -5, 13*g, 3, 1, 'air'); s.box(10*g, -1, -5, 13*g, -1, 1, 'smooth_sandstone'); s.box(7*g, -1, -2, 9*g, -1, -2, 'smooth_sandstone'); s.set(13*g, 0, 1, 'decorated_pot'); s.set(13*g, 0, -5, 'decorated_pot'); s.set(12*g, 3, -2, 'lantern[hanging=true]')
    for g in (-1, 1):                                                                                     # obelisky a palmy
        s.box(9*g, 0, -22, 9*g, 7, -22, 'cut_sandstone'); s.set(9*g, 8, -22, 'gold_block'); s.box(9*g-1, 0, -23, 9*g+1, 0, -21, 'smooth_sandstone')
        x, z = 20*g, -14; s.curve([(x, -1, z), (x+1.5*g, 3, z), (x+2.5*g, 7, z)], .5, 'jungle_log'); 
        for k in range(8): b = k*math.pi/4; s.curve([(x+2.5*g, 7.6, z), (x+2.5*g+2*math.cos(b), 8.4, z+2*math.sin(b)), (x+2.5*g+3.8*math.cos(b), 6.6, z+3.8*math.sin(b))], .4, 'jungle_leaves', over=False)
    s.ground(27, 'sand', 'sandstone', dec=flora(.02, 'dead_bush')); return s

T = [('geoda', geoda, 18, 22), ('pagoda', pagoda, 24, 20), ('arena', arena, 24, 38), ('dum', dum, 24, 20), ('pyramida', pyramida, 24, 24)]

# ---------- zařízení: truhly, hlídky, obchodníci (chest/mark/ladder/door dodá export.py) ----------
def fix(E):
    def f_geoda(s):
        E.chest(s, 0, 0, 5, 'north', lv='2'); E.chest(s, -7, 0, 1, 'east'); E.chest(s, 7, 0, 2, 'west')
        for x, z in ((-3, -2), (3, -3), (-4, 3)): s.box(x, 0, z, x, 1, z, 'air'); E.mark('mob', x, 0, z)
    def f_pagoda(s):
        s.box(0, 2, -7, 0, 3, -7, 'air'); E.door(s, 0, 2, -7, 'south', 'crimson_door')
        F = s.floors
        for i in range(3): x = 2 if i % 2 else -2; s.box(x, F[i], 3, x, F[i+1]-1, 3, BMs); E.ladder(s, x, F[i], F[i+1]-1, 2, 'north'); s.box(x, F[i+1], 2, x, F[i+1]+1, 2, 'air')
        E.chest(s, 0, F[3], 2, 'north', lv='2'); E.chest(s, 4, F[1], 0, 'west'); E.chest(s, -3, F[2], 0, 'east'); E.mark('trader', 4, F[0], 2); E.mark('trader', -4, F[0], -2)
        for x, z in ((-5, 5), (5, 5), (5, -5)): s.set(x, F[0], z, 'potted_cherry_sapling' if x < 0 else 'lantern')
        s.box(-1, F[0], 1, 1, F[0], 1, 'red_carpet'); 
        for f in F: s.set(0, f+(4 if f == 2 else 3), 0, 'lantern[hanging=true]')
    def f_arena(s):
        E.chest(s, 15, 4, -2, 'south', lv='2'); E.chest(s, 14, 4, 2, 'north'); 
        for i in range(4): s.box(11-0, i, 6-i, 12, i, 6-i, 'sandstone_stairs[facing=north]'); i and s.box(11, 0, 6-i, 12, i-1, 6-i, 'smooth_sandstone'); s.box(11, i+1, 6-i, 12, i+3, 6-i, 'air')
        s.box(11, 0, 2, 12, 3, 2, 'smooth_sandstone'); s.box(11, 4, 0, 12, 6, 2, 'air'); s.box(12, 4, 2, 13, 4, 2, 'air'); s.box(11, 0, 1, 11, 3, 1, 'smooth_sandstone')
        E.chest(s, -2, 0, 16, 'east'); E.mark('trader2', 2, 0, -17)
        for x, z in ((-5, 0), (5, 3), (0, 6), (-3, -6), (6, -4)): E.mark('mob', x, 0, z)
    def f_dum(s):
        E.door(s, 0, 1, -5, 'south', 'dark_oak_door'); s.box(3, 1, 4, 3, 9, 4, 'dark_oak_log'); E.ladder(s, 3, 1, 9, 3, 'north'); s.box(-7, 10, -4, 7, 10, 5, 'dark_oak_planks'); s.box(3, 6, 3, 3, 7, 3, 'air'); E.ladder(s, 3, 1, 10, 3, 'north'); s.box(3, 11, 3, 3, 12, 3, 'air')
        E.chest(s, -6, 1, 4, 'east'); E.chest(s, 6, 6, 4, 'west'); E.chest(s, 0, 11, 0, 'south', lv='2'); E.chest(s, -10, 1, -7, 'south')
        s.box(5, 1, 2, 6, 3, 3, 'air'); s.box(6, 1, 5, 6, 1, 5, 'campfire'); s.box(-3, 1, 0, -1, 1, 0, 'dark_oak_slab[type=top]'); s.set(-2, 2, 0, 'soul_lantern')
        for x, y, z in ((-7, 4, -4), (7, 4, 5), (-7, 9, 5), (7, 9, -4), (-5, 12, 0), (6, 11, 1)): s.set(x, y, z, 'cobweb')
        for x in (-7, -5, -4): s.box(x, 1, 5, x, 3, 5, 'bookshelf') if x != -7 else None
        s.set(-4, 4, -1, 'soul_lantern[hanging=true]'); s.set(3, 9, 0, 'soul_lantern[hanging=true]')
        for x, y, z in ((-4, 1, -2), (4, 1, -1), (-4, 6, 1), (5, 6, -2), (14, 0, -6), (-4, 11, 0)): s.box(x, y, z, x, y+1, z, 'air'); E.mark('mob', x, y, z)
    def f_pyramida(s):
        E.chest(s, 0, 1, 3, 'north', lv='2'); E.chest(s, 13, 0, -2, 'west'); E.chest(s, -13, 0, -2, 'east'); s.set(12, 0, -4, 'gold_block'); s.set(-12, 0, 0, 'gold_block')
        for x, z in ((-2, -4), (2, -2), (0, -6), (11, -1), (-11, -3)): E.mark('mob', x, 0, z)
    BMs = 'stripped_dark_oak_log'
    return dict(geoda=f_geoda, pagoda=f_pagoda, arena=f_arena, dum=f_dum, pyramida=f_pyramida)
