"""Díly postavy pro emoty (každý pixel skinu = barva z custom_model_data), batoh na záda, slot na záda a sklo bez rámečků. -> resource pack. python3 tools/web/postava.py"""
import json,os,io,zipfile,random
from PIL import Image
P='/tmp/rpnew/assets/'; S=P+'squarestar/'; Z=zipfile.ZipFile('/tmp/client.jar'); ROOT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../..')
for d in('models/item/emo','items','textures/item'): os.makedirs(S+d,exist_ok=True)
def wr(p,o): json.dump(o,open(p,'w'),separators=(',',':'))
Image.new('RGBA',(16,16),(255,)*4).save(S+'textures/item/bila.png')
K=.9375
# díl: levý horní roh ve skinu, šířka, výška, hloubka celé části, výřez od–do, posun druhé vrstvy
L=dict(hip=(16,16,8,12,4,8,12,(0,16)),waist=(16,16,8,12,4,4,8,(0,16)),chest=(16,16,8,12,4,0,4,(0,16)),head=(0,0,8,8,8,0,8,(32,0)),
 right_arm=(40,16,4,12,4,0,6,(0,16)),right_forearm=(40,16,4,12,4,6,12,(0,16)),left_arm=(32,48,4,12,4,0,6,(16,0)),left_forearm=(32,48,4,12,4,6,12,(16,0)),
 right_leg=(0,16,4,12,4,0,6,(0,16)),right_foreleg=(0,16,4,12,4,6,12,(0,16)),left_leg=(16,48,4,12,4,0,6,(-16,0)),left_foreleg=(16,48,4,12,4,6,12,(-16,0)))
MAP={}
def limb(name,U,V,W,H,D,a,b,ov):
    h=b-a; px=[]; ix={}; E=[]; cx,cy,cz=W/2,h/2,D/2; c=lambda v,o:round(8+(v-o)*K,4)
    def col(u,v):
        if (u,v) not in ix: ix[u,v]=len(px); px.append((u,v))
        return ix[u,v]
    def cell(face,x0,y0,z0,x1,y1,z1,u,v): E.append({'from':[c(x0,cx),c(y0,cy),c(z0,cz)],'to':[c(x1,cx),c(y1,cy),c(z1,cz)],'faces':{face:dict(uv=[0,0,16,16],texture='#w',tintindex=col(u,v))}})
    for j in range(h):
        y1=h-j; y0=y1-1; v=V+D+a+j
        for i in range(W): cell('north',W-i-1,y0,0,W-i,y1,0,U+D+i,v); cell('south',i,y0,D,i+1,y1,D,U+2*D+W+i,v)
        for i in range(D): cell('east',W,y0,D-i-1,W,y1,D-i,U+i,v); cell('west',0,y0,i,0,y1,i+1,U+D+W+i,v)
    for i in range(W):
        for j in range(D):      # víčka: horní a dolní konec části, v ohybu barva hrany (aby v lokti nebyla díra)
            z=D-j-1; tv=V+D+a if j>=D/2 else V+D+a; edge=lambda row:(U+D+i,row) if j>=D//2 else (U+2*D+W+(W-1-i),row)
            cell('up',W-i-1,h,z,W-i,h,z+1,*((U+D+i,V+j) if a==0 else edge(V+D+a))); cell('down',W-i-1,0,z,W-i,0,z+1,*((U+D+W+i,V+j) if b==H else edge(V+D+b-1)))
    wr(S+f'models/item/emo/{name}.json',dict(textures=dict(w='squarestar:item/bila',particle='#w'),elements=E))
    wr(S+f'items/emo_{name}.json',dict(model=dict(type='minecraft:model',model=f'squarestar:item/emo/{name}',tints=[dict(type='minecraft:custom_model_data',index=i,default=0xB0B0B0) for i in range(len(px))])))
    MAP[name]=dict(px=[n for p in px for n in p],ov=ov)
for n,v in L.items():
    limb(n,*v)
    if 'arm' in n: limb(n+'_slim',v[0],v[1],3,*v[3:])
wr(ROOT+'/src/main/resources/emoty_dily.json',MAP)
# náhradní skin (skafandr), když se opravdový nepodaří stáhnout
sk=Image.new('RGBA',(64,64)); R=random.Random(3)
def box(U,V,W,H,D,f):
    for y in range(V,V+D+H):
        for x in range(U,U+2*(W+D)):
            if y<V+D and not U+D<=x<U+D+2*W: continue
            c=f(x-U,y-V-D); n=R.randint(-5,5); sk.putpixel((x,y),tuple(max(0,min(255,q+n)) for q in c)+(255,))
wh,gr,org,dk=(214,216,222),(150,154,164),(232,120,48),(52,54,64)
def headc(x,y):
    if 8<=x<16 and 1<=y<7: return (60,40,28) if y==1 else (250,250,250) if y==3 and x in(9,14) else (58,110,190) if y==3 and x in(10,13) else (150,92,72) if y==5 and 10<=x<=13 else (226,176,142)
    return org if y==0 else wh
box(0,0,8,8,8,headc); box(16,16,8,12,4,lambda x,y:dk if y==9 else (240,90,60) if y==3 and x==6 else (80,200,240) if y==3 and x==8 else gr if 2<=y<=4 and 5<=x<=10 else wh)
for U,V in((40,16),(32,48)): box(U,V,4,12,4,lambda x,y:dk if y>=10 else org if y in(2,3) else wh)
for U,V in((0,16),(16,48)): box(U,V,4,12,4,lambda x,y:dk if y>=9 else org if y==5 else wh)
sk.save(ROOT+'/src/main/resources/skafandr.png')
# ---------- batoh na záda (12×13×6 px, popruhy k tělu na +z) ----------
hx=lambda h:tuple(int(h[i:i+2],16) for i in(1,3,5))
C=dict(k=('#9a5a2e',0),t=('#7a4322',4),p=('#b87038',8),o=('#e8772e',12),s=('#3c2a22',16),m=('#d9c07a',20),b=('#5c7a48',24),w=('#c8d2b4',28)); t=Image.new('RGBA',(32,32)); R=random.Random(8)
for h,y0 in C.values():
    for x in range(32):
        for y in range(4): n=R.randint(-9,9)+(8 if y==0 else -8 if y==3 else 0); t.putpixel((x,y0+y),tuple(max(0,min(255,v+n)) for v in hx(h))+(255,))
t.save(S+'textures/item/batoh_zada.png'); E=[]
def bx(m,x0,y0,z0,x1,y1,z1,rot=None):
    v=C[m][1]/2; dx,dy,dz=(min(15,abs(q)) for q in(x1-x0,y1-y0,z1-z0)); f=lambda a:dict(uv=[0,v,min(16,max(1,a/2)),v+2],texture='#t'); e={'from':[x0,y0,z0],'to':[x1,y1,z1],'faces':dict(north=f(dx),south=f(dx),east=f(dz),west=f(dz),up=f(dx),down=f(dx))}
    if rot: e['rotation']=rot
    E.append(e)
bx('k',3,2,5,13,11,10); bx('t',2.7,1.5,4.7,13.3,3,10.2); bx('p',2.6,9.5,4.4,13.4,13,10.3); bx('p',2.6,7.5,4.2,13.4,10,5); bx('t',4.5,3,3.2,11.5,7.4,5); bx('p',4.3,6.4,3,11.7,7.8,5)
for x in(5,10): bx('s',x,6,4,x+1,13.3,4.4); bx('m',x-.2,8,3.8,x+1.2,9,4.2)
bx('m',7.5,5.6,2.8,8.5,6.8,3.2); bx('b',2,13,5.2,14,16,8.2); bx('w',1.7,13.2,5.4,2,15.8,8); bx('w',14,13.2,5.4,14.3,15.8,8)
for x in(4,11): bx('s',x,12.8,5,x+1,16.3,8.4)
for x in(1.7,13): bx('t',x,3,5.8,x+1.3,7,9); 
bx('o',13.1,8.6,6.6,13.8,11.6,7.4)
for x in(3.8,10.8): bx('s',x,2.6,10,x+1.4,12.6,10.5)
wr(S+'models/item/batoh_zada.json',dict(textures=dict(t='squarestar:item/batoh_zada',particle='#t'),elements=E,display=dict(gui=dict(rotation=[24,205,0],scale=[.86]*3)))); wr(S+'items/batoh_zada.json',dict(model=dict(type='minecraft:model',model='squarestar:item/batoh_zada')))
# prázdný slot na záda: obrys batohu
im=Image.new('RGBA',(16,16)); G=['......oooo......','.....o....o.....','...oooooooooo...','..o..........o..','..o..........o..','..o.oooooooo.o..','..o.o......o.o..','..o.o..oo..o.o..','..o.oooooooo.o..','..o.o......o.o..','..o.o......o.o..','..o.o......o.o..','..o.oooooooo.o..','..o..........o..','...oooooooooo...','................']
[im.putpixel((x,y),(96,78,72,210)) for y,r in enumerate(G) for x,c in enumerate(r) if c=='o']; im.save(S+'textures/item/slot_zada.png')
wr(S+'models/item/slot_zada.json',dict(parent='minecraft:item/generated',textures=dict(layer0='squarestar:item/slot_zada'))); wr(S+'items/slot_zada.json',dict(model=dict(type='minecraft:model',model='squarestar:item/slot_zada')))
SL=dict(helma=['................','................','....oooooooo....','...o........o...','..o..........o..','..o..........o..','..o..........o..','..o..oooooo..o..','..o..o....o..o..','..o..o....o..o..','..oooo....oooo..']+['................']*5,
 hrud=['................','..ooo......ooo..','.o...o....o...o.','.o....oooo....o.','.o............o.','.ooo........ooo.','...o........o...','...o........o...','...o........o...','...o........o...','...o........o...','...o........o...','...oooooooooo...']+['................']*3,
 kalhoty=['................','...oooooooooo...','...o........o...','...o........o...','...o........o...','...o..oooo..o...','...o..o..o..o...','...o..o..o..o...','...o..o..o..o...','...o..o..o..o...','...o..o..o..o...','...o..o..o..o...','...oooo..oooo...']+['................']*3,
 boty=['................','................','................','..oooo....oooo..','..o..o....o..o..','..o..o....o..o..','..o..o....o..o..','..o..o....o..o..','.oo..o....o..oo.','o....o....o....o','oooooo....oooooo']+['................']*5,
 stit=['................','...oooooooooo...','...o...oo...o...','...o...oo...o...','...o...oo...o...','...oooooooooo...','...oooooooooo...','...o...oo...o...','...o...oo...o...','....o..oo..o....','.....o.oo.o.....','......oooo......','.......oo.......']+['................']*3,
 zamek=['................']*4+['......oooo......','.....o....o.....','.....o....o.....','....oooooooo....','....oooooooo....','....ooo..ooo....','....oooooooo....','....oooooooo....']+['................']*4)
for n,g in SL.items():
    im=Image.new('RGBA',(16,16)); [im.putpixel((x,y),(96,78,72,120 if n=='zamek' else 210)) for y,r in enumerate(g) for x,c in enumerate(r) if c=='o']; im.save(S+f'textures/item/slot_{n}.png')
    wr(S+f'models/item/slot_{n}.json',dict(parent='minecraft:item/generated',textures=dict(layer0=f'squarestar:item/slot_{n}'))); wr(S+f'items/slot_{n}.json',dict(model=dict(type='minecraft:model',model=f'squarestar:item/slot_{n}')))
# ---------- sklo bez rámečků: sousední skla splynou v jednu tabuli ----------
B=P+'minecraft/textures/block/'; os.makedirs(B,exist_ok=True)
g=Image.new('RGBA',(16,16))
for x,y in((3,5),(4,4),(5,3),(4,6),(5,5),(11,12),(12,11)): g.putpixel((x,y),(226,244,250,255))
g.save(B+'glass.png')
for n in Z.namelist():
    f=n.split('/')[-1]
    if not n.startswith('assets/minecraft/textures/block/') or not(f.endswith('_stained_glass.png') or f=='tinted_glass.png'): continue
    s=Image.open(io.BytesIO(Z.read(n))).convert('RGBA'); s=s.crop((0,0,16,16)); q=[s.getpixel((x,y)) for x in range(2,14) for y in range(2,14)]; c=tuple(sum(p[i] for p in q)//len(q) for i in range(3)); a=170 if f=='tinted_glass.png' else 112
    o=Image.new('RGBA',(16,16),c+(a,))
    for x,y in((3,5),(4,4),(5,3),(11,12),(12,11)): o.putpixel((x,y),tuple(min(255,v+26) for v in c)+(a+14,))
    o.save(B+f)
print('díly',len(MAP),{k:len(v['px'])//2 for k,v in MAP.items()})
