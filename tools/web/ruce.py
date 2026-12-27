"""Věci v ruce ve 3D: dveře/poklopy/žebřík/loďky nesené v podpaží, totem, ingoty, knihy, kyblíky a vypouklé jídlo, drahokamy, vajíčka…
-> resource pack v /tmp/rpnew. Spuštění: python3 tools/web/ruce.py"""
import json,os,io,sys
sys.path.insert(0,os.path.dirname(__file__))
from mcr import *
MC=RP+'minecraft/'; SS=RP+'squarestar/'
for d in('models/item/ruka','textures/item/ruka'): os.makedirs(SS+d,exist_ok=True)
for d in('items','models/item'): os.makedirs(MC+d,exist_ok=True)
def wr(p,o): json.dump(o,open(p,'w'),separators=(',',':'))
def van(p): return json.loads(Z.read('assets/minecraft/'+p))
# ---------- nošení v podpaží ----------
def tilt(ax,deg,V): M=R(ax,deg)[:3,:3]; return [M@np.array(v,float) for v in V]
def carry(s,cy=8.0,cz=-1.5,cx=-5.15,axes=((0,1,0),(0,0,-1),(-1,0,0)),deg=-7,fs=.5,fc=(.66,-.50,-.78)):
    """osy modelu: šířka svisle, výška dopředu, tloušťka do boku; střed v px těla (y dolů, -z dopředu)"""
    t=solve(HAND,tilt('x',deg,axes),(cx/16,cy/16,cz/16),s)
    # 1. osoba: deska trčí zprava dopředu, lehce natočená dovnitř (y nahoru, -z dopředu)
    A=[np.array(v,float)*(1,-1,1) for v in axes]; A=[np.array((-v[0],v[1],v[2])) for v in A]
    M=(R('y',9)@R('x',5))[:3,:3]; f=solve(FP,[M@v for v in A],fc,fs)
    return dict(thirdperson_righthand=t,firstperson_righthand=f)
def addisp(path,d):
    m=json.load(open(path)); m.setdefault('display',{}); [m['display'].pop(k,None) for k in('thirdperson_lefthand','firstperson_lefthand')]; m['display'].update(d); wr(path,m)
addisp(MC+'models/item/door.json',carry(.68))
addisp(MC+'models/item/ladder.json',carry(.8,fs=.6))
TR=((0,0,-1),(-1,0,0),(0,1,0))   # poklop leží, tloušťka je osa y (střed 1.5)
trap=[n.split('/')[-1][:-5] for n in Z.namelist() if n.startswith('assets/minecraft/items/') and n.endswith('_trapdoor.json')]
for n in trap:
    par=van(f'items/{n}.json')['model']['model']
    wr(SS+f'models/item/ruka/{n}.json',dict(parent=par,display=carry(.72,cx=-5.15-6.5*.72,axes=TR,fs=.6,fc=(.62+6.5*.6/16,-.5,-.8))))
    wr(MC+f'items/{n}.json',dict(model=dict(type='minecraft:model',model=f'squarestar:item/ruka/{n}')))
# loďka: dno k tělu, příď dopředu
B=((0,1,0),(-1,0,0),(0,0,1))
for n in('boat','chest_boat'):
    if os.path.exists(MC+f'models/item/{n}.json'): addisp(MC+f'models/item/{n}.json',carry(.42,cx=-7.2,cy=9,axes=B,fs=.36,fc=(.74,-.5,-.85)))
# ---------- držení v pěsti ----------
fist=lambda x=0,y=0,z=0:tuple((ARM()@np.array([(-1+x)/16,(10+y)/16,z/16,1]))[:3])
UP=((1,0,0),(0,-1,0),(0,0,-1))        # stojí, čelem dopředu
SIDE=((0,0,-1),(0,-1,0),(-1,0,0))     # stojí, čelem do boku
def hold(ax,s,off,f_rot,f_c,fs):
    M=np.eye(4)
    for a,d in f_rot: M=M@R(a,d)
    return dict(thirdperson_righthand=solve(HAND,ax,fist(*off),s),firstperson_righthand=solve(FP,[M[:3,i] for i in range(3)],f_c,fs))
GEN=dict(ground=dict(translation=[0,2,0],scale=[.5]*3),fixed=dict(rotation=[0,180,0]),head=dict(rotation=[0,180,0],translation=[0,13,7]))
def split(i,mod,extra=None):
    """v inventáři zůstává původní ikonka, všude jinde 3D model"""
    old=van(f'items/{i}.json')['model']
    wr(MC+f'items/{i}.json',dict(model=dict(type='minecraft:select',property='minecraft:display_context',cases=[dict(when='gui',model=old)],fallback=dict(type='minecraft:model',model=mod))))
def el(a,b,faces,**k): return {'from':list(a),'to':list(b),**k,'faces':faces}
def px(i): return Image.open(io.BytesIO(Z.read(f'assets/minecraft/textures/item/{i}.png'))).convert('RGBA')
def rects(m):
    m=set(m); o=[]
    while m:
        x,y=min(m,key=lambda p:(p[1],p[0])); w=h=1
        while (x+w,y) in m: w+=1
        while all((x+i,y+h) in m for i in range(w)): h+=1
        m-={(x+i,y+j) for i in range(w) for j in range(h)}; o.append((x,y,x+w,y+h))
    return o
def slab(r,z0,z1,t='#layer0',back=None,**k):
    x0,y0,x1,y1=r; bu=back or [x1,y0,x0,y1]
    return el((x0,16-y1,z0),(x1,16-y0,z1),dict(south=dict(uv=[x0,y0,x1,y1],texture=t),north=dict(uv=bu,texture=t),up=dict(uv=[x0,y0,x1,y0+1],texture=t),down=dict(uv=[x0,y1-1,x1,y1],texture=t),west=dict(uv=[x0,y0,x0+1,y1],texture=t),east=dict(uv=[x1-1,y0,x1,y1],texture=t)),**k)
# ---------- totem ----------
im=px('totem_of_undying'); al={(x,y) for x in range(16) for y in range(16) if im.getpixel((x,y))[3]>9}
E=[]; plain=[5,2,6,3]   # záda: hladká zlatá
def part(sel,z0,z1,**k):
    for r in rects(p for p in al if sel(*p)):
        e=slab(r,z0,z1,**k); E.append(e)
        if r[1]<8 and 'light_emission' not in k and r[2]-r[0]>2: e['faces']['north']['uv']=[5,2,11,3]
eyes={(x,y) for x,y in al if im.getpixel((x,y))[1]>180 and im.getpixel((x,y))[0]<100}
part(lambda x,y:y<8 and 4<=x<=11,5,11)                       # hlava
part(lambda x,y:8<=y<=12 and 5<=x<=10,6,10.5)                # tělo
part(lambda x,y:8<=y<=12 and (x==4 or x==11),6.5,10)
part(lambda x,y:8<=y<=12 and (x<4 or x>11),7,9)              # křidýlka
part(lambda x,y:y>12,6.5,9.8)                                # nohy
part(lambda x,y:x in(7,8) and 5<=y<=7,11,12.2)               # nos
for r in rects(eyes): 
    e=slab(r,11,11.35,light_emission=12,shade=False); e['faces'].pop('north'); E.append(e)
wr(SS+'models/item/ruka/totem.json',dict(gui_light='front',textures=dict(layer0='minecraft:item/totem_of_undying',particle='minecraft:item/totem_of_undying'),elements=E,
  display={**GEN,**hold(UP,.62,(0,-3.5,-5),[('y',-14),('x',-8)],(.52,-.30,-.86),.52)}))
split('totem_of_undying','squarestar:item/ruka/totem')
# ---------- ingoty ----------
def ingot(i,cols):
    d,m,l,h=[tuple(c)+(255,) for c in cols]; t=Image.new('RGBA',(16,16),m)
    def face(x,y,w,H,a,b,c):
        for X in range(w):
            for Y in range(H): t.putpixel((x+X,y+Y),b if X in(0,) or Y==0 else c if X==w-1 or Y==H-1 else a)
    face(0,0,12,6,l,h,m); [t.putpixel((x,y),h) for x,y in((2,3),(3,2),(4,2),(8,3),(9,3))]
    face(0,6,14,3,m,l,d); face(0,9,8,3,m,l,d); face(0,12,14,1,d,d,d)
    t.save(SS+f'textures/item/ruka/{i}.png'); T='#a'
    f=lambda u:dict(uv=u,texture=T)
    base=el((1,0,4),(15,3,12),dict(north=f([0,6,14,9]),south=f([0,6,14,9]),west=f([0,9,8,12]),east=f([0,9,8,12]),up=f([0,6,14,7]),down=f([0,12,14,13])))
    top=el((2,3,5),(14,5,11),dict(north=f([1,6,13,8]),south=f([1,6,13,8]),west=f([1,9,7,11]),east=f([1,9,7,11]),up=f([0,0,12,6])))
    A=((0,0,-1),(0,-1,0),(-1,0,0))
    wr(SS+f'models/item/ruka/{i}.json',dict(textures=dict(a=f'squarestar:item/ruka/{i}',particle='#a'),elements=[base,top],
      display=dict(ground=dict(translation=[0,3,0],scale=[.5]*3),fixed=dict(rotation=[-90,0,0],translation=[0,0,-3],scale=[.8]*3),head=dict(translation=[0,14,0]),
        **hold(A,.55,(0,-1.2,-1.5),[('x',22),('y',62)],(.48,-.27,-.80),.5))))
    split(i,f'squarestar:item/ruka/{i}')
def pal(i):
    c=sorted({im2 for im2 in (px(i).getpixel((x,y)) for x in range(16) for y in range(16)) if im2[3]>9},key=lambda c:sum(c[:3])); n=len(c)-1
    return [c[round(n*k)][:3] for k in(.12,.45,.75,1)]
for i in('iron_ingot','gold_ingot','copper_ingot','netherite_ingot','brick','nether_brick','resin_brick'): ingot(i,pal(i))
# ---------- knihy ----------
def book(i):
    P=pal(i); c,cl=P[1],P[2]; t=Image.new('RGBA',(16,16),(*c,255))
    for x in range(10):
        for y in range(13):
            if x in(0,9) or y in(0,12): t.putpixel((x,y),(*P[0],255))
            elif x==1 or y==1: t.putpixel((x,y),(*cl,255))
    gold=(236,196,84,255)
    for x,y in((4,5),(5,4),(6,5),(5,6)): t.putpixel((x,y),gold)
    for x in range(10,16):
        for y in range(16): t.putpixel((x,y),((238,230,206) if (x+y//16)%2 else (214,203,172))+(255,))
    t.save(SS+f'textures/item/ruka/{i}.png'); f=lambda u:dict(uv=u,texture='#a'); cov=lambda z0,z1:el((3,1.5,z0),(13,14.5,z1),dict(south=f([0,0,10,13]),north=f([10,0,0,13]),up=f([0,0,10,1]),down=f([0,12,10,13]),west=f([0,0,1,13]),east=f([9,0,10,13])))
    pg=el((3.8,2,6.7),(12.5,14,9.3),dict(up=f([10,0,13,9]) | dict(rotation=90),down=f([10,0,13,9]) | dict(rotation=90),east=f([10,0,13,12]),west=f([0,1,1,12])))
    sp=el((2.6,1.5,6.2),(3.8,14.5,9.8),{k:f([0,0,1,13]) for k in SH})
    wr(SS+f'models/item/ruka/{i}.json',dict(textures=dict(a=f'squarestar:item/ruka/{i}',particle='#a'),elements=[cov(9.3,10),cov(6,6.7),pg,sp],
      display={**GEN,**hold(((0,0,-1),(0,-1,0),(-1,0,0)),.6,(0,-1,-2),[('y',-20),('x',-18)],(.52,-.30,-.84),.52)}))
    split(i,f'squarestar:item/ruka/{i}')
for i in('book','enchanted_book','writable_book','written_book'): book(i)
# ---------- kyblíky ----------
def bucket(i,liq,em=0):
    P=pal('bucket'); t=Image.new('RGBA',(16,16),(*P[2],255))
    for x in range(16):
        for y in range(9): t.putpixel((x,y),(*(P[3] if x in(1,2) or y==0 else P[1] if x>=8 or y==8 else P[2]),255))
        for y in range(9,16): t.putpixel((x,y),(*P[0],255) if liq is None else (*[min(255,int(v*(1.14 if (x*3+y*5)%7<2 else 1))) for v in liq],255))
    t.save(SS+f'textures/item/ruka/{i}.png'); f=lambda u:dict(uv=u,texture='#a'); s=lambda w,h:f([0,0,w,h])
    E=[]
    def wall(x0,y0,z0,x1,y1,z1): E.append(el((x0,y0,z0),(x1,y1,z1),dict(north=s(min(10,x1-x0),y1-y0),south=s(min(10,x1-x0),y1-y0),east=s(z1-z0,y1-y0),west=s(z1-z0,y1-y0),up=f([1,0,2,1]),down=f([8,8,9,9]))))
    wall(4,0,4,12,1,12)
    for a,b,y0,y1 in((4,12,1,5),(3.4,12.6,5,9.5)): wall(a,y0,a,b,y1,a+1); wall(a,y0,b-1,b,y1,b); wall(a,y0,a+1,a+1,y1,b-1); wall(b-1,y0,a+1,b,y1,b-1)
    k=dict(light_emission=em,shade=False) if em else {}
    y=1.2 if liq is None else 8; E.append(el((4.2,y,4.2),(11.8,y,11.8),dict(up=f([0,9,7,16])),**k))
    for a in(3,12.4): wall(a,8.5,7.5,a+.6,14,8.5)
    wall(3,13.4,7.5,13,14,8.5)
    wr(SS+f'models/item/ruka/{i}.json',dict(textures=dict(a=f'squarestar:item/ruka/{i}',particle='#a'),elements=E,
      display=dict(ground=dict(translation=[0,3,0],scale=[.5]*3),fixed=dict(rotation=[0,180,0]),head=dict(translation=[0,14,0]),**hold(((0,0,-1),(0,-1,0),(-1,0,0)),.62,(0,4.2,0),[('y',28),('x',16)],(.56,-.44,-.86),.52))))
    split(i,f'squarestar:item/ruka/{i}')
bucket('bucket',None); bucket('water_bucket',(52,98,224)); bucket('lava_bucket',(240,110,20),14); bucket('milk_bucket',(244,246,248)); bucket('powder_snow_bucket',(226,238,246))
# ---------- vypouklé věci z obrázku ----------
DONE={'totem_of_undying','iron_ingot','gold_ingot','copper_ingot','netherite_ingot','brick','nether_brick','resin_brick','book','enchanted_book','writable_book','written_book','bucket','water_bucket','lava_bucket','milk_bucket','powder_snow_bucket'}
THIN=('paper','map','_pattern','_template','string','lead','feather','leather','sign','harness','horse_armor','nautilus_armor','wolf_armor','barrier','light','structure_void','bundle','spear','elytra','trident','hide','phantom_membrane','cobweb','bow','goat_horn','spyglass','brush','name_tag')
BALL=('egg','pearl','ball','apple','ender_eye','heart_of_the_sea','fire_charge','snowball','magma_cream','cookie_','chorus_fruit','spider_eye','coal','charcoal','melon_seeds_','beetroot','potato','nautilus_shell','nether_star_','wind_charge','diamond','emerald')
def dist(al):
    d={p:1 for p in al}; cur=set(al); k=1
    while cur:
        nx={(x,y) for x,y in cur if all((x+a,y+b) in cur for a,b in((1,0),(-1,0),(0,1),(0,-1)))}
        k+=1
        for p in nx: d[p]=k
        if nx==cur: break
        cur=nx
    return d
cnt=0; tot=0
for n in sorted(Z.namelist()):
    if not(n.startswith('assets/minecraft/items/') and n.endswith('.json')): continue
    i=n.split('/')[-1][:-5]
    if i in DONE or any(t in i for t in THIN): continue
    d=json.loads(Z.read(n))['model']
    if d.get('type')!='minecraft:model' or d.get('tints') or d['model']!=f'minecraft:item/{i}': continue
    try: m=van(f'models/item/{i}.json')
    except KeyError: continue
    par=m.get('parent','').split(':')[-1]; tx=m.get('textures',{})
    if par not in('item/generated','item/handheld') or list(tx)!=['layer0'] or not tx['layer0'].split(':')[-1].startswith('item/'): continue
    out=MC+f'models/item/{i}.json'
    if os.path.exists(out) and not json.load(open(out)).get('__ruce'): continue     # už má 3D z balíčku
    im=Image.open(io.BytesIO(Z.read(f"assets/minecraft/textures/{tx['layer0'].split(':')[-1]}.png"))).convert('RGBA')
    if im.width!=16: continue
    al={(x,y) for x in range(16) for y in range(16) if im.getpixel((x,y))[3]>25}
    H=(.7,1.7,2.6,3.2,3.6,3.8) if any(b in i for b in BALL) else (.5,1.05,1.6,2.0,2.3,2.4)
    dd=dist(al); E=[]
    for k in range(1,min(6,max(dd.values()))+1):
        for r in rects(p for p in al if dd[p]>=k): E.append(slab(r,8-H[k-1],8+H[k-1]))
    M=dict(__ruce=1,gui_light='front',parent='item/display_handheld' if par.endswith('handheld') else 'item/display_generated',textures=dict(layer0=tx['layer0'],particle=tx['layer0']),elements=E)
    if not par.endswith('handheld'): M['display']=hold(SIDE,.55,(0,-1.8,-2.4),[('y',-24),('x',-8)],(.50,-.30,-.84),.46)
    wr(out,M); cnt+=1; tot+=len(E)
print('poklopy',len(trap),'vypouklé',cnt,'kvádrů',tot)
