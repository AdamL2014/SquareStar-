"""Spodní lišta: oranžové sloty, kamenná lišta s planetou (level), Mars Coiny, online a plačící réva. -> resource pack. Spuštění: python3 tools/web/lista.py"""
import json,math,os,random
from PIL import Image
P='/tmp/rpnew/assets/'; G=P+'minecraft/textures/gui/sprites/hud/'; F=P+'squarestar/textures/font/hud/'; os.makedirs(F,exist_ok=True); R=random.Random(11)
hx=lambda h:tuple(int(h[i:i+2],16) for i in(1,3,5)); mix=lambda a,b,t:tuple(round(x*(1-t)+y*t) for x,y in zip(a,b))
OUT,V1,V2,V3,V4=map(hx,('#1c0c0c','#5a0a10','#96141a','#d2302a','#ff7a3c'))
def put(im,x,y,c,a=255):
    if 0<=x<im.width and 0<=y<im.height: im.putpixel((x,y),c+(a,))
def vine(im,x,y,n,up=False):
    """šlahoun plačící révy: tmavý stonek, lístky do stran, svítivá špička"""
    for i in range(n):
        yy=y-i if up else y+i; last=i==n-1; put(im,x,yy,V4 if last else V3 if i%3==0 else V2)
        if not last and i%2==1:
            s=1 if (i//2)%2 else -1; put(im,x+s,yy,V2 if i%4==1 else V1)
            if R.random()<.45: put(im,x+s,yy+(-1 if up else 1),V1)
# ---- sloty 182×22 ----
im=Image.new('RGBA',(182,22)); A,B=hx('#e98f52'),hx('#a9522a')
for x in range(182):
    for y in range(22):
        d=min(x,181-x)+min(y,21-y)
        if d<2: continue
        e=x in(0,181) or y in(0,21) or d==2; c=OUT if e else hx('#7a3a22') if y>1 else hx('#ffbf86'); put(im,x,y,c)
for s in range(9):
    for x in range(18):
        for y in range(18):
            X,Y=2+s*20+x,2+y; e=x in(0,17) or y in(0,17); cn=(x in(0,17)) and (y in(0,17))
            if cn: continue
            if y==0 or x==0: c=hx('#5a2818')
            elif y==17 or x==17: c=hx('#ffb57a')
            else: c=mix(A,B,y/17); c=mix(c,(0,0,0),.10*((x*5+y*3+s)%7==0)); c=mix(c,(255,235,200),.10*((x*3+y*7+s*2)%11==0))
            put(im,X,Y,c)
for s in range(10):
    x=min(180,max(1,s*20+1)); put(im,x-1,10,OUT); put(im,x-1,11,OUT)
for x,n in((1,9),(4,4),(180,8),(177,5),(61,4),(121,3)): vine(im,x,1,n)
im.save(G+'hotbar.png')
# ---- vybraný slot 24×23 ----
sel=Image.new('RGBA',(24,23))
for x in range(24):
    for y in range(23):
        d=min(x,23-x,y,22-y); c4=min(x,23-x)+min(y,22-y)
        if c4<1 or d>3: continue
        c=OUT if d in(0,3) else hx('#fff1b8') if d==1 and y<12 else hx('#ffc53c') if d==1 else hx('#ff8a2a')
        put(sel,x,y,c)
for x in(0,23):
    for y in(9,10,11,12): put(sel,x,y,V4)
sel.save(G+'hotbar_selection.png')
# ---- lišta: 214×48, dole končí hranou obrazovky ----
W,H=214,48; im=Image.new('RGBA',(W,H)); x0,x1,y0,y1=11,202,8,24   # tělo
for x in range(x0,x1+1):
    for y in range(y0,y1+1):
        if min(x-x0,x1-x)+min(y-y0,y1-y)<2: continue
        e=x in(x0,x1) or y in(y0,y1) or min(x-x0,x1-x)+min(y-y0,y1-y)==2; n=((x//3*7+y//2*13+x//5*y)%9-4)*2
        c=OUT if e else tuple(v+n for v in mix(hx('#75707a'),hx('#4a4550'),(y-y0)/(y1-y0)))
        if y==y0+1 and not e: c=hx('#a39da8')
        if y==y1-1 and not e: c=hx('#35303a')
        put(im,x,y,c)
for x,y in((x0+3,y0+3),(x1-3,y0+3),(x0+3,y1-3),(x1-3,y1-3)): put(im,x,y,hx('#c9c2cf')); put(im,x+1,y+1,OUT)
def well(a,b,c,d):
    for x in range(a,b+1):
        for y in range(c,d+1): e=x in(a,b) or y in(c,d); put(im,x,y,(hx('#25202a') if y==c or x==a else hx('#8a8490')) if e else hx('#17121a'))
well(18,92,10,19); well(121,195,10,19)                     # políčka pro coiny a online
well(18,92,20,23); well(121,195,20,23)                     # XP
for x in range(7,16):                                       # kamenné sloupky po stranách
    for sx in(x,W-1-x):
        for y in range(20,48):
            if x>=x0 and y<=y1: continue
            e=x in(7,15) or y==20; n=((x*5+y*3)%7-3)*2; put(im,sx,y,OUT if e else tuple(v+n for v in(mix(hx('#6d6872'),hx('#3f3a45'),(y-20)/28))) if (y%7) else hx('#2c2731'))
cx,cy=106.5,12.5                                            # planeta s levelem
for x in range(W):
    for y in range(H):
        d=math.hypot(x-cx,y-cy)
        if d<13:
            if d>11.6: c=OUT
            elif d>10.2: c=hx('#cfc8d6') if (x+y)<118 else hx('#6d6675')
            elif d>9.5: c=OUT
            else:
                l=((x-cx)*-.6+(y-cy)*-.8)/9.5; c=mix(hx('#d9612a'),hx('#ffae62'),max(0,l)) if l>0 else mix(hx('#d9612a'),hx('#7a2814'),-l)
                if (y+int(2*math.sin(x*.5)))%7==0: c=mix(c,hx('#8a3416'),.35)
            put(im,x,y,c)
R.seed(5)
for x in range(14,200):                                     # réva po horní hraně
    if abs(x-cx)<13: continue
    if R.random()<.72: put(im,x,y0-(R.random()<.35),V2 if R.random()<.6 else V3); put(im,x,y0+1,V1)
    if R.random()<.12: put(im,x,y0-2,V4)
for x,n in((13,7),(16,4),(97,3),(116,4),(199,8),(196,4)): vine(im,x,y0+2,n)
for x,n in((17,6),(36,5),(56,8),(77,4),(136,5),(157,7),(176,5),(197,6)): vine(im,x,y1,n)   # visí přes sloty, jen v mezerách mezi nimi
for x,n in((8,24),(11,14),(14,19),(W-9,22),(W-12,12),(W-15,17)): vine(im,x,y1,n)
for a in(205,225,250,290,320,340): t=math.radians(a); vine(im,round(cx+12*math.cos(t)),round(cy+12*math.sin(t)),3+a%4,a%20==0)
put(im,W-1,0,(0,0,0),1)   # neviditelný bod drží plnou šířku obrázku
im.save(F+'lista.png')
# ---- ikony, číslice, XP ----
ic=['..oooo..','.oyyyyo.','oywyynoo','oyynnyyo','oyynnyyo','oynyyyno','.onnnno.','..oooo..']; PAL=dict(o=hx('#5a2a08'),y=hx('#ffd447'),n=hx('#e08a1e'),w=hx('#fff7cf'),b=hx('#0c2a36'),c=hx('#62e6ff'),d=hx('#2498c4'))
on=['...bb...','..bccb..','..bccb..','...bb...','.bbccbb.','bcccccdb','bccccddb','bbbbbbbb']
def art(rows,n): m=Image.new('RGBA',(8,8)); [put(m,x,y,PAL[c]) for y,r in enumerate(rows) for x,c in enumerate(r) if c!='.']; m.save(F+n+'.png')
art(ic,'coin'); art(on,'online')
D=['.###.|#...#|#..##|#.#.#|##..#|#...#|.###.','..#..|.##..|..#..|..#..|..#..|..#..|.###.','.###.|#...#|....#|..##.|.#...|#....|#####','.###.|#...#|....#|..##.|....#|#...#|.###.','...#.|..##.|.#.#.|#..#.|#####|...#.|...#.','#####|#....|####.|....#|....#|#...#|.###.','..##.|.#...|#....|####.|#...#|#...#|.###.','#####|....#|...#.|..#..|..#..|..#..|..#..','.###.|#...#|#...#|.###.|#...#|#...#|.###.','.###.|#...#|#...#|.####|....#|...#.|.##..']
for nm,(c,s) in dict(cis=((255,255,255),(60,40,20)),lvl=((255,250,235),(92,30,10))).items():
    m=Image.new('RGBA',(60,8))
    for i,d in enumerate(D):
        put(m,i*6+5,7,(0,0,0),1); put(m,i*6,0,(0,0,0),1)   # neviditelné body drží stejnou šířku číslic
        for y,r in enumerate(d.split('|')):
            for x,ch in enumerate(r):
                if ch=='#': put(m,i*6+x+1,y+1,s)
        for y,r in enumerate(d.split('|')):
            for x,ch in enumerate(r):
                if ch=='#': put(m,i*6+x,y,c)
    m.save(f'{F}{nm}.png')
m=Image.new('RGBA',(4,2)); [put(m,x,y,hx('#9dff6a') if y==0 else hx('#3fae2c')) for x in range(4) for y in range(2)]; m.save(F+'xp.png')
T=lambda t:t-65   # vzdálenost horní hrany od spodku obrazovky -> ascent
b=lambda f,h,t,ch:dict(type='bitmap',file=f'squarestar:font/hud/{f}.png',height=h,ascent=T(t),chars=[ch])
sp={chr(0xE000+i):-(1<<i) for i in range(9)}; sp.update({chr(0xE010+i):1<<i for i in range(9)})
json.dump({"providers":[dict(type='space',advances=sp),b('lista',48,48,'\ue100'),b('coin',8,37,'\ue101'),b('online',8,37,'\ue102'),b('xp',2,27,'\ue103'),b('cis',8,37,'0123456789'),b('lvl',8,39,''.join(chr(0xe110+i) for i in range(10)))]},open(P+'squarestar/font/hud.json','w'))
# náhled
def dig(n,s): d=Image.open(F+n+'.png'); return d.crop((int(s)*6,0,int(s)*6+6,8))
bg=Image.new('RGBA',(260,64),hx('#a8603e')+(255,)); hb=Image.open(G+'hotbar.png'); bg.alpha_composite(hb,(39,42)); se=Image.open(G+'hotbar_selection.png'); bg.alpha_composite(se,(38+20*3,41)); l=Image.open(F+'lista.png'); bg.alpha_composite(l,(23,16))
bg.alpha_composite(Image.open(F+'coin.png'),(43,27)); [bg.alpha_composite(dig('cis',c),(54+i*6,27)) for i,c in enumerate('2450')]; bg.alpha_composite(Image.open(F+'online.png'),(146,27)); [bg.alpha_composite(dig('cis',c),(157+i*6,27)) for i,c in enumerate('17')]; [bg.alpha_composite(dig('lvl',c),(124+i*6,25)) for i,c in enumerate('12')]
for i in range(18): bg.alpha_composite(Image.open(F+'xp.png'),(42+i*4,37))
for i in range(5): bg.alpha_composite(Image.open(F+'xp.png'),(145+i*4,37))
bg.resize((1300,320),0).convert('RGB').save('/tmp/lista.png')
