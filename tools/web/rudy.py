"""Svítící rudy: vlastní 3D krystaly, rám a záře (light_emission, bez modů). -> resource pack. Spuštění: python3 tools/web/rudy.py"""
import json,os,glob
from PIL import Image
A='/tmp/rpnew/assets/'; MC=A+'minecraft/'; SS=A+'squarestar/'; os.makedirs(SS+'textures/block/ruda',exist_ok=True)
# tvary krystalů: 1 tmavá … 4 odlesk
S=dict(
 dia=['.4.','432','321','.2.'], dia2=['43','21'], gem=['.33.','3422','3221','.11.'], gem2=['42','21'], nug=['.33.','3432','2321','.21.'], nug2=['.3.','321'], lump=['.22.','2321','2211','.1..'], lump2=['32','21'],
 slab=['3443','2332','.11.'], slab2=['343','211'], dust=['.3..','3432','.221'], dust2=['32','.1'], fleck=['4.2','.31'], fleck2=['3','2'], shard=['...4','..43','.32.','21..'], shard2=['.4','31'], coil=['3322','4..1','3221'], star=['.3.','343','.2.'])
LAY=dict(a=[('A',3,2),('B',9,3),('B',3,8),('A',8,7),('B',5,12),('B',12,11)],b=[('A',8,2),('B',3,4),('A',3,8),('B',10,8),('B',8,12),('B',12,5)],c=[('A',2,3),('B',8,2),('A',9,5),('B',4,9),('A',7,10),('B',12,10)])
hx=lambda h:tuple(int(h[i:i+2],16) for i in(1,3,5)); mix=lambda a,b,t:tuple(round(x*(1-t)+y*t) for x,y in zip(a,b))
ST,DS,NR=(126,126,126),(80,80,84),(98,38,38)
#        velký, malý, rozložení, tmavá, střední, světlá, odlesk
O=dict(coal=('lump','lump2','a','#2a1a14','#5a3420','#ff7a2a','#ffd08a'),iron=('slab','slab2','b','#8a5434','#d89668','#ffcfa6','#fff4e6'),copper=('coil','lump2','a','#1f8a6c','#e0703a','#ff9a5c','#8cffd8'),gold=('nug','nug2','c','#b06a00','#f5a800','#ffd93a','#fffbd0'),
 redstone=('dust','dust2','b','#8a0008','#e0101a','#ff3a3a','#ffc0b0'),emerald=('gem','gem2','a','#00702c','#0cc455','#48ff8c','#e6fff0'),lapis=('fleck','fleck2','c','#0c2c9c','#1e54e8','#4f8cff','#d4e4ff'),diamond=('dia','dia2','b','#0a8c98','#1cd8dc','#74fff4','#ffffff'))
def rects(mask):
    m=set(mask); R=[]
    while m:
        x,y=min(m,key=lambda p:(p[1],p[0])); w=1
        while (x+w,y) in m: w+=1
        h=1
        while all((x+i,y+h) in m for i in range(w)): h+=1
        for i in range(w):
            for j in range(h): m.discard((x+i,y+j))
        R.append((x,y,x+w,y+h))
    return R
def pix(big,small,lay,pal,base):
    P=dict(zip('1234',map(hx,pal))); px={}; cry=set()
    for t,x0,y0 in LAY[lay]:
        for j,r in enumerate(S[big if t=='A' else small]):
            for i,c in enumerate(r):
                if c!='.' and 2<=x0+i<=13 and 2<=y0+j<=13: px[x0+i,y0+j]=P[c]; cry.add((x0+i,y0+j))
    fr={(x,y) for x in range(16) for y in range(16) if x in(0,15) or y in(0,15)}
    for x,y in fr: k=min(min(x,15-x)+min(y,15-y),7); px[x,y]=mix(P['3'],P['4'],.45) if k<=1 else P['3'] if k<5 else P['2']
    halo={(x,y) for x in range(1,15) for y in range(1,15) if (x,y) not in cry and (x in(1,14) or y in(1,14) or any((x+a,y+b) in cry for a,b in((1,0),(-1,0),(0,1),(0,-1))))}
    for x,y in halo: n=((x*7+y*13+x*y*3)%5-2)*5; px[x,y]=tuple(max(0,min(255,c+n)) for c in mix(base,P['3'],.34 if x in(1,14) or y in(1,14) else .26))
    return px,cry,fr,halo
def tex(px,path,ft,hot=0):
    F=[-.10,.08,.30,.08]; im=Image.new('RGB',(16,64))
    for f,k in enumerate(F):
        for (x,y),c in px.items(): im.putpixel((x,y+f*16),mix(c,(255,255,255),min(1,k+hot)) if k+hot>0 else tuple(round(v*(1+k)) for v in c))
        for x in range(16):
            for y in range(16):
                if (x,y) not in px: im.putpixel((x,y+f*16),(90,90,90))
    im.save(path); json.dump({"animation":{"frametime":ft,"interpolate":True}},open(path+'.mcmeta','w'))
def quad(face,x0,y0,x1,y1,d,em,sides):
    """obdélník v pixelech textury -> kvádr vystouplý o d ze stěny"""
    if face=='north': a,b=[16-x1,16-y1,-d],[16-x0,16-y0,0]; sd=dict(up='t',down='b',west='r',east='l')
    if face=='south': a,b=[x0,16-y1,16],[x1,16-y0,16+d]; sd=dict(up='t',down='b',east='r',west='l')
    if face=='west': a,b=[-d,16-y1,x0],[0,16-y0,x1]; sd=dict(up='t',down='b',south='r',north='l')
    if face=='east': a,b=[16,16-y1,16-x1],[16+d,16-y0,16-x0]; sd=dict(up='t',down='b',north='r',south='l')
    if face=='up': a,b=[x0,16,y0],[x1,16+d,y1]; sd=dict(north='t',south='b',east='r',west='l')
    if face=='down': a,b=[x0,-d,16-y1],[x1,0,16-y0]; sd=dict(south='t',north='b',east='r',west='l')
    E=dict(t=[x0,y0,x1,y0+1],b=[x0,y1-1,x1,y1],l=[x0,y0,x0+1,y1],r=[x1-1,y0,x1,y1]); F={face:dict(uv=[x0,y0,x1,y1],texture='#g',cullface=face)}
    if sides:
        for s,e in sd.items(): F[s]=dict(uv=E[e],texture='#g',cullface=face)
    return dict([('from',a),('to',b),('shade',False),('light_emission',em),('faces',F)])
SIDES=('north','south','east','west','up','down')
def model(P,path,g,base,emf=13):
    px,cry,fr,halo=P; el=[{"from":[0,0,0],"to":[16,16,16],"faces":{f:dict(uv=[0,0,16,16],texture='#t' if f in('up','down') else '#s',cullface=f) for f in SIDES}}]
    for f in SIDES:
        for r in rects(halo): el.append(quad(f,*r,.02,5,False))
        for r in rects(cry): el.append(quad(f,*r,.8,15,True))
        for r in((0,0,16,1),(0,15,16,16),(0,1,1,15),(15,1,16,15)): el.append(quad(f,*r,.04,emf,False))
    s,t=base; json.dump({"parent":"minecraft:block/block","textures":{"particle":s,"s":s,"t":t,"g":g},"elements":el},open(path,'w'),separators=(',',':')); return len(el)
def state(block,m,lit=False):
    V=lambda n:[{"model":n,**({"y":y} if y else {})} for y in(0,90,180,270)]
    json.dump({"variants":{"lit=false":V(m),"lit=true":V(m+'_on')} if lit else {"":V(m)}},open(f'{MC}blockstates/{block}.json','w'))
prev=[]
for i,(n,(bg,sm,l,*pal)) in enumerate(O.items()):
    for pre,bc,bt in(('',ST,'minecraft:block/stone'),('deepslate_',DS,'minecraft:block/deepslate')):
        k=f'{pre}{n}_ore'; P=pix(bg,sm,l,pal,bc); g=f'squarestar:block/ruda/{pre}{n}'; tex(P[0],f'{SS}textures/block/ruda/{pre}{n}.png',11+i*2)
        base=(bt,'minecraft:block/deepslate_top' if pre else bt); c=model(P,f'{MC}models/block/{k}.json',g,base)
        if n=='redstone': tex(P[0],f'{SS}textures/block/ruda/{pre}{n}_on.png',5,.28); model(P,f'{MC}models/block/{k}_on.json',g+'_on',base,15)
        state(k,f'minecraft:block/{k}',n=='redstone'); prev.append((k,P[0],bc)); 
        if not pre: print(k,'prvků',c)
for k,(bg,sm,l,*pal) in dict(nether_gold_ore=('nug','nug2','b','#b06a00','#f5a800','#ffd93a','#fffbd0'),nether_quartz_ore=('shard','shard2','a','#b89c8c','#ecdccf','#fff4ea','#ffffff')).items():
    P=pix(bg,sm,l,pal,NR); tex(P[0],f'{SS}textures/block/ruda/{k}.png',17); model(P,f'{MC}models/block/{k}.json',f'squarestar:block/ruda/{k}',('minecraft:block/netherrack',)*2); state(k,f'minecraft:block/{k}'); prev.append((k,P[0],NR))
P=pix('coil','lump2','c',('#4a2a1c','#8a5038','#ffb070','#ffe6c4'),(94,66,58)); tex(P[0],SS+'textures/block/ruda/ancient_debris.png',21); model(P,MC+'models/block/ancient_debris.json','squarestar:block/ruda/ancient_debris',('minecraft:block/ancient_debris_side','minecraft:block/ancient_debris_top')); state('ancient_debris','minecraft:block/ancient_debris'); prev.append(('ancient_debris',P[0],(94,66,58)))
for k,(bg,sm,l,*pal) in dict(meteorit_ore=('star','fleck','b','#4a1a78','#8a3ae0','#ff8a2a','#ffe0a0'),titan_ore=('shard','shard2','c','#8496bc','#c0d0f0','#e4eeff','#ffffff'),uran_ore=('star','gem2','a','#1e7a10','#3fd820','#8cff4a','#f0ffd0')).items():
    P=pix(bg,sm,l,pal,ST); tex(P[0],f'{SS}textures/block/ruda/{k}.png',13); model(P,f'{SS}models/block/{k}.json',f'squarestar:block/ruda/{k}',('minecraft:block/stone',)*2); prev.append((k,P[0],ST))
# staré kreslené textury rud už nic nepoužívá
for f in glob.glob(MC+'textures/block/*_ore*.png'): os.remove(f)
Q=9; o=Image.new('RGB',(8*(16*Q+8),6*(16*Q+8)),(0,0,0))
for i,(k,px,bc) in enumerate(prev):
    for nt in(0,1):
        im=Image.new('RGB',(16,16))
        for x in range(16):
            for y in range(16): n=((x*5+y*11+x*y)%7-3)*4; im.putpixel((x,y),px.get((x,y)) or tuple(int((c+n)*(.13 if nt else 1)) for c in bc))
        o.paste(im.resize((16*Q,16*Q),0),(i%8*(16*Q+8),(i//8+nt*3)*(16*Q+8)))
o.save('/tmp/rudy.png')
