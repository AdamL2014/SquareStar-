# Nábytek do survivalu z opravdových Minecraft textur: 1 pixel textury = 1/16 bloku, jen rovné kvádry (K=1).
# python3 nabytek.py <složka s vanilla texturami block/> [nahled.png]  (potřebuje /tmp/npc3d; předek = -z, blok = x,z -8..8, y 0..16, postel sahá do z 24)
import sys; sys.path.insert(0,'/tmp/npc3d')
from items3d import *
VAN=sys.argv[1].rstrip('/')+'/'; PREV=len(sys.argv)>2; N=[]; LIVE={}; _c={}
FUR={**{k:v for k,v in ITEM.items()},'gui':{'rotation':[25,205,0],'scale':[.62]*3}}
def van(n):
    if n not in _c: _c[n]=np.array(Image.open(VAN+n+'.png').convert('RGBA'),float)
    return _c[n]
class V(Mat):
    """vanilla textura vyříznutá 1:1; top = jiná textura nahoru a dolů, ox/oy = odkud, rot = vlákna svisle, mul = barva navíc, edge = tmavší obrys jako má truhla"""
    def __init__(s,n,top=None,ox=0,oy=0,rot=0,mul=None,edge=1,glow=0,front=None): s.n=n; s.top=top; s.ox=ox; s.oy=oy; s.rot=rot; s.mul=mul; s.edge=edge; s.glow=glow; s.front=front; s.kind='van'; s.deco=None; s.alpha=255; s.base='#888888'
    def __call__(s,**k): m=V(s.n,s.top,s.ox,s.oy,s.rot,s.mul,s.edge,s.glow,s.front); m.__dict__.update({a:b for a,b in s.__dict__.items() if a not in k}); m.__dict__.update(k); return m
    def tex(s,w,h,side):
        flat=side in('up','down'); n=s.top if flat and s.top else s.front if side=='north' and s.front else s.n; a=van(n); H=min(a.shape[0],16); ox,oy=(0,0) if (flat and s.top and s.top!=s.n) else (s.ox,s.oy); t=np.zeros((h,w,4))
        for y in range(h):
            for x in range(w): t[y,x]=a[(ox+x)%16,(oy+y)%16] if s.rot else a[(oy+y)%H,(ox+x)%16]
        if s.mul is not None: t[...,:3]*=hx(s.mul)/255
        if s.edge and not s.glow:
            e=.86 if s.edge==1 else .7
            if h>2: t[-1,:,:3]*=e; t[0,:,:3]*=1.05 if side!='down' else 1
            if w>2: t[:,0,:3]*=(1+e)/2; t[:,-1,:3]*=(1+e)/2
        return np.clip(t,0,255)
def n(id): s=It('nab_'+id,K=1,disp=FUR); s.maxs=1.4; N.append(s); return s
OAK,SPR,DOK=V('oak_planks'),V('spruce_planks'),V('dark_oak_planks'); LSP,LDK,LOK=V('stripped_spruce_log','stripped_spruce_log_top'),V('stripped_dark_oak_log','stripped_dark_oak_log_top'),V('stripped_oak_log','stripped_oak_log_top')
IRO,COP,GOL=V('iron_block'),V('copper_block'),V('gold_block'); STN,BRI,SMO,AND,DEP=V('stone_bricks'),V('bricks'),V('smooth_stone'),V('polished_andesite'),V('deepslate_tiles'); QU=V('quartz_block_side','quartz_block_top'); BLA=V('black_concrete'); CHR=V('gray_concrete'); TER=V('terracotta'); WWOOL=V('white_wool'); WCON=V('white_concrete'); RCON=V('red_concrete')
def cloth(k='#ffffff'): m=V('white_wool' if not PREV else 'orange_wool',mul=k); m.tint=True; return m
CL,CL2=cloth(),cloth('#d2d2d2')
def rc(t,x,y,w,h,c):
    for j in range(h):
        for i in range(w): put(t,x+i,y+j,c)
def legs(s,x,z,h,m,w=2,y=0): [s.sym(x,y,q,w,h,w,m) for q in(-z-w,z)]
def plane(s,x,y,z,w,h,m): m=m(glow=m.glow,edge=0); m.plane=1; s.box(x,y,z,w,h,.01,m)
# --- sezení ---
s=n('zidle'); legs(s,4,4,7,LSP); s.box(-6,7,-6,12,2,12,SPR); s.box(-5,9,-5,10,1,9,CL); s.sym(4,9,4,2,9,2,LSP); s.box(-4,15,4,8,2,2,SPR); s.box(-4,11,4,8,2,2,SPR(oy=4))
s=n('kreslo'); legs(s,5,5,2,LDK); s.box(-7,2,-7,14,3,14,DOK); s.box(-5,5,-7,10,3,10,CL); s.sym(5,5,-7,2,5,12,DOK); s.sym(4.5,10,-7.5,3,1,12,CL2); s.box(-7,5,4,14,11,3,DOK); s.box(-5,8,2,10,8,2,CL)
for v,(l,r) in {'':(1,1),'_l':(1,0),'_r':(0,1),'_m':(0,0)}.items():
    s=n('pohovka'+v); a=-7 if l else -8; e=7 if r else 8; A=-5 if l else -8; E=5 if r else 8
    for q,on in((-7,l),(5,r)):
        if on: [s.box(q,0,z,2,2,2,LDK) for z in(-7,5)]
    s.box(a,2,-7,e-a,3,14,DOK); s.box(A,5,-7,E-A,3,10,CL); s.box(a,5,4,e-a,9,3,DOK); s.box(A,8,2,E-A,7,2,CL)
    for q,on in((-7,l),(5,r)):
        if on: s.box(q,5,-7,2,5,11,DOK); s.box(q-.5,10,-7.5,3,1,11,CL2)
    if v in('','_l'): s.box(A+1,8,0,4,4,2,V('yellow_wool'))
s=n('barovka'); s.box(-1,0,-1,2,13,2,LDK); s.box(-5,0,-1,10,1,2,LDK(rot=1)); s.box(-1,.01,-5,2,1,10,LDK); legs(s,2,2,13,LSP,1); s.box(-4,4,-4,8,1,8,V('iron_block',mul='#9a9aa4')); s.box(-5,12,-5,10,2,10,V('barrel_side','barrel_top')); s.box(-4,14,-4,8,1,8,CL)
s=n('zidle_herni'); s.box(-6,0,-6,12,2,12,V('cut_copper')); s.box(-4,2,-4,8,3,8,V('waxed' if 0 else 'copper_block')); s.box(-7,5,-7,14,2,14,IRO); s.box(-5,7,-6,10,1,10,CL); s.sym(5,7,-6,2,4,10,IRO); s.sym(5,11,-6,2,1,3,V('redstone_block',edge=0)); s.box(-6,7,4,12,16,3,IRO); s.box(-4,8,3,8,14,1,CL); s.box(-3,23,4,6,2,3,V('copper_block'))
# --- stoly ---
s=n('stul'); s.box(-8,13,-8,16,3,16,SPR)
for k,(x,z) in enumerate(((5,-8),(5,5),(-8,5),(-8,-8))): s=n(f'stul_noha{k}'); s.box(x,0,z,3,13,3,LSP)
s=n('stolek'); legs(s,5,5,5,LSP); s.box(-7,5,-7,14,2,14,SPR); s.box(-5,7,-3,6,1,5,V('red_terracotta')); s.box(-4.5,7.5,-2.6,5,1,4.2,V('white_wool',edge=0)); s.box(3,7,1,2,3,2,V('candle',ox=0,oy=8,edge=0,mul='#f4e8c8')); s.box(3.5,10,1.5,1,1,1,BLA)
s=n('nocni_stolek'); legs(s,4,4,2,LSP); s.sym(5,2,-6,1,9,12,SPR); s.box(-5,2,5,10,9,1,SPR); s.box(-5,2,-6,10,1,11,SPR); s.box(-5,6,-6,10,1,11,SPR); s.box(-5,10,-6,10,1,11,SPR); s.box(-7,11,-7,14,1,14,SPR); s.box(2,12,1,2,3,2,V('candle',oy=8,edge=0,mul='#f4e8c8')); s.box(-5,12,-3,5,1,4,V('blue_wool'))
s=n('psaci_stul'); s.box(-8,11,-8,16,2,16,DOK); s.sym(6,0,-7,2,11,2,LDK); s.sym(6,0,5,2,11,2,LDK); s.box(-8,4,-6,5,7,13,V('barrel_side','barrel_top')); s.box(-5,13,0,10,1,6,CHR); SCR=V('black_concrete',edge=0,glow=1); s.box(-6,14,1,12,10,6,V('smooth_stone')); s.box(-5,15,.5,10,8,1,SCR); s.box(5,16,.4,.9,1,1,V('redstone_block',edge=0)); s.box(-5,13,-6,9,1,4,V('smooth_stone',mul='#8c8c94'),up=lambda t,w,h,_:[put(t,x,y,'#3a3a42' if (x+y)%4 else '#c02a1e') for x in range(1,w-1) for y in range(1,h-1) if x%2]); s.box(5.5,13,-5,2,1,3,V('redstone_block'))
def code(i,b,sd,k,t):
    if b[6] is SCR and sd=='north':
        t[...,:3]=hx('#0c1a10')
        for r in(1,3,5): L=(r*5+3)%7+2; rc(t,1,r,min(L,8,max(0,k-r)),1,'#38d64a')
        if k%4<2: rc(t,1,6,1,1,'#a8ffb0')
    return t
LIVE['psaci_stul']=(16,code,5)
# --- úložiště ---
s=n('skrin'); s.box(-8,0,-6,16,2,14,DOK); s.box(-7,28,-7,14,1,1,DOK); s.sym(7,2,-6,1,27,14,SPR); s.box(-7,2,6,14,27,2,SPR(mul='#8a8a8a')); s.box(-7,14,-5,14,1,11,OAK); s.box(-6,27,0,12,1,1,V('iron_block',mul='#8a8a92',edge=0)); [s.box(x,16,-3,2,11,8,V(w,edge=0)) for x,w in((-5,'red_wool'),(-2,'blue_wool'),(1,'lime_wool'),(4,'yellow_wool'))]; s.box(-6,2,-3,6,5,7,V('barrel_side','barrel_top')); s.box(-8,29,-7,16,3,15,DOK)
s=n('knihovna'); s.box(-8,0,4,16,16,4,DOK); s.sym(6,0,-6,2,16,10,DOK); [s.box(-6,y,-6,12,2,10,OAK) for y in(0,7,14)]; [s.box(-6,y,-4,12,5,8,V('bookshelf',ox=2,oy=o,edge=0)) for y,o in((2,10),(9,2))]
s=n('lednice'); s.sym(6,0,-6,1,31,14,IRO); s.box(-6,0,6,12,31,2,V('packed_ice',edge=0)); s.box(-6,0,-6,12,1,12,IRO); s.box(-6,30,-6,12,1,12,IRO); [s.box(-6,y,-5,12,1,11,V('light_blue_stained_glass',edge=0,mul='#ffffff')) for y in(6,12)]; s.box(-4,7,-3,3,4,3,V('hay_block_side',edge=0)); s.box(1,7,-2,3,3,3,V('melon_side',edge=0)); s.box(-5,13,-2,4,3,4,V('pumpkin_side',edge=0)); s.box(1,1,-3,4,4,4,V('honeycomb_block',edge=0)); s.box(-4,1,-3,3,3,4,V('red_mushroom_block',edge=0)); s.box(-7,19,-6.5,14,1,1,CHR(edge=0)); s.box(-7,31,-6,14,1,14,V('copper_block'))
# --- světla ---
for v,on in(('',0),('_on',1)):
    LA=V('redstone_lamp_on',edge=0,glow=1) if on else V('redstone_lamp',edge=0)
    s=n('lampa'+v); s.box(-4,0,-4,8,1,8,V('polished_deepslate')); s.box(-3,1,-3,6,1,6,V('polished_deepslate')); s.box(-1,2,-1,2,17,2,LDK); s.box(-4,19,-4,8,8,8,LA(ox=4,oy=4)); s.box(-5,18,-5,10,1,10,DOK); s.box(-5,27,-5,10,2,10,DOK); s.sym(4,19,-5,1,8,1,LDK); s.sym(4,19,4,1,8,1,LDK)
    s=n('lampicka'+v); s.box(-3,0,-3,6,1,6,DOK); s.box(-2,1,-2,4,3,4,CL); s.box(-1,4,-1,2,2,2,GOL(edge=0)); s.box(-3,6,-3,6,6,6,LA(ox=5,oy=5)); s.box(-4,12,-4,8,1,8,DOK); s.box(-4,5.5,-4,8,1,8,DOK)
    s=n('lustr'+v); s.box(-3,15,-3,6,1,6,V('polished_deepslate')); s.box(-1,8,-1,2,7,2,V('iron_block',mul='#4a4a56',edge=0)); s.box(-7,7,-1,14,1,2,V('iron_block',mul='#4a4a56')); s.box(-1,7.01,-7,2,1,14,V('iron_block',mul='#4a4a56'))
    FL=V('glowstone',edge=0,glow=1); IK=V('iron_block',mul='#4a4a56',edge=0)
    for x,z in((6,0),(-6,0),(0,6),(0,-6)): s.box(x-2,2,z-2,4,1,4,IK); s.box(x-1.5,3,z-1.5,3,3,3,V('lantern',ox=1,oy=4,edge=0,glow=1) if on else V('lantern',ox=1,oy=4,edge=0,mul='#5a5048')); s.box(x-2,6,z-2,4,1,4,IK)
for v in('','_on'):
    s=n('krb'+v); s.box(-8,0,-1,4,13,9,BRI); s.box(4,0,-1,4,13,9,BRI(ox=8)); s.box(-4,0,6,8,13,2,DEP); s.box(-4,10,-1,8,3,7,BRI(oy=8)); s.box(-8,0,-4,16,1,10,STN); s.box(-8,13,-3,16,3,11,DOK); LG=V('campfire_log_lit' if v else 'campfire_log',ox=0,oy=0,edge=0); s.box(-3,1,1,6,2,2,V('oak_log',rot=1)); s.box(-3,1,3.5,6,2,2,V('oak_log',rot=1,ox=4)); s.box(-1,3,.5,2,2,5,V('oak_log'))
    if v:
        for z in(2,4): m=V('campfire_fire',ox=3,oy=0,edge=0,glow=1); m.fire=z; m.plane=1; s.box(-4,3,z,8,8,.01,m)
        s.box(-3,1,0,6,.6,6,V('magma',edge=0,glow=1))
def fire(i,b,sd,k,t):
    if getattr(b[6],'fire',0):
        a=van('campfire_fire'); f=(k+b[6].fire)%(a.shape[0]//16); w=t.shape[1]; h=t.shape[0]
        for y in range(h):
            for x in range(w): t[y,x]=a[f*16+y*2+1 if y*2+1<16 else f*16+15,min(15,x*2)]
    return t
LIVE['krb_on']=(8,fire,3)
# --- elektronika a dekorace ---
for v in('','_on'):
    TV=V('black_concrete',edge=0,glow=1 if v else 0); TV.tv=1
    s=n('televize'+v); s.sym(5,0,-4,2,3,2,LDK); s.sym(5,0,4,2,3,2,LDK); s.box(-8,3,-5,16,12,12,DOK); s.box(-7,4,-6,11,10,1,V('smooth_stone',mul='#77777f')); s.box(-6,5,-6.4,9,8,1,TV); s.box(4.5,11,-6,2,2,1,GOL(edge=0)); s.box(4.5,8,-6,2,2,1,GOL(edge=0)); s.box(4.5,4,-5.6,3,3,1,V('iron_bars' if 0 else 'black_concrete')); s.box(-1,15,0,2,1,2,CHR)
    s.box(-5,16,0,1,1,1,CHR(edge=0)) if 0 else None; s.box(-1,15.5,.5,1,7,1,IRO(edge=0),('z',35,(-.5,16,1))); s.box(0,15.5,.5,1,7,1,IRO(edge=0),('z',-35,(.5,16,1)))
def tv(i,b,sd,k,t):
    if getattr(b[6],'tv',0) and sd=='north':
        h,w=t.shape[:2]; t[:h-2,:,:3]=hx('#2a1f55'); rc(t,0,h-4,w,2,'#c0603a'); rc(t,0,h-2,w,2,'#8a3420'); [put(t,x,y,'#ffffff') for x,y in((1,1),(4,0),(3,2))]; rc(t,6,1,2,2,'#ffb27a'); X=k//2-2; rc(t,X,h-4-(k%4<2),3,1,'#e8ecf2'); rc(t,X+1,h-5-(k%4<2),1,1,'#5ad1ff'); [put(t,X+o,h-3,'#22232b') for o in(0,2)]
    return t
LIVE['televize_on']=(24,tv,4)
WAT=V('water_still',mul='#3f8ae4',edge=0); WAT.aq=1; s=n('akvarium'); s.box(-8,0,-6,16,4,12,SPR); s.box(-7,4,-5,14,9,10,WAT); s.box(-8,13,-6,16,2,12,SPR(oy=4)); [s.box(x,4,z,1,9,1,V('light_blue_stained_glass',edge=0) if 0 else LDK) for x in(-8,7) for z in(-6,5)]
def aq(i,b,sd,k,t):
    if getattr(b[6],'aq',0) and sd in('north','south','west','east'):
        h,w=t.shape[:2]; a=van('water_still'); f=(k*2)%32; t[:]=a[f*16:f*16+h,:w] if w<=16 else t; t[...,:3]=t[...,:3]*hx('#5fa8ff')/255*1.15; t[...,3]=255; sd_=van('sand'); t[h-2:h]=sd_[:2,:w]
        for x in(1,w-3): kp=van('kelp'); [put(t,x+c-6,h-3-y,kp[15-y,c,:3]) for y in range(5) for c in(6,7,8,9) if kp[15-y,c,3]>100]
        for a0,y,c,c2,d in((0,2,'#ff8a2a','#ffffff',1),(w//2,5,'#f5d03a','#2a6fe0',-1)): x=int(a0+d*k*w/16)%w; put(t,x,y,c); put(t,(x-d)%w,y,c2); put(t,(x-2*d)%w,y,c); put(t,(x-3*d)%w,y-1,c); put(t,(x-3*d)%w,y+1,c)
    return t
LIVE['akvarium']=(16,aq,5)
s=n('kvetinac'); s.box(-4,0,-4,8,6,8,TER); s.box(-5,6,-5,10,2,10,TER); s.box(-4,7.2,-4,8,1,8,V('podzol_top',edge=0));
s=n('hodiny'); s.box(-5,0,-4,10,4,9,DOK); PEN=V('dark_oak_planks',mul='#6a6a6a'); PEN.pen=1; s.box(-4,4,-3,8,16,8,SPR); s.box(-3,5,-3.5,6,14,1,PEN); s.box(-5,20,-4,10,10,9,DOK); s.box(-4,30,-3,8,2,7,DOK); s.box(-4,21,-4.5,8,8,1,V('white_concrete'),north=lambda t,w,h,_:[rc(t,0,0,8,1,'#d9a441'),rc(t,0,7,8,1,'#d9a441'),rc(t,0,0,1,8,'#d9a441'),rc(t,7,0,1,8,'#d9a441'),rc(t,3,2,1,3,'#22232b'),rc(t,4,4,2,1,'#22232b')])
def pen(i,b,sd,k,t):
    if getattr(b[6],'pen',0) and sd=='north':
        x=2.5+1.6*math.sin(k*math.pi/8); [put(t,int(round(2.5+(x-2.5)*y/9)),y,'#c98a1e') for y in range(0,10)]; X=max(0,min(4,int(round(x-.5)))); rc(t,X,10,2,2,'#ffd84a'); put(t,X,10,'#fff6b0')
    return t
LIVE['hodiny']=(16,pen,2)
# --- kuchyň a koupelna ---
def cab(s,doors=1,top=1):
    s.box(-8,0,-6,16,1,14,DOK); s.box(-8,1,-7,16,13,15,SPR)
    if top: s.box(-8,14,-8,16,2,16,AND)
    if doors: s.box(-7,2,-7.05,14,11,.05,V('dark_oak_planks',mul='#555555',edge=0))
s=n('linka'); cab(s)
s=n('drez'); cab(s,1,0); s.box(-8,14,-8,16,2,3,AND); s.box(-8,14,5,16,2,3,AND); s.box(-8,14,-5,3,2,10,AND); s.box(5,14,-5,3,2,10,AND); s.box(-5,13.2,-5,10,1.8,10,V('water_still',mul='#3f76e4',edge=0)); s.box(-1,16,5,2,5,2,COP); s.box(-1,19,1,2,2,4,COP); s.sym(2,16,5,1,2,1,V('redstone_block',edge=0))
s=n('sporak'); s.box(-8,0,-8,16,15,16,V('smoker_side','smoker_top',edge=0,front='smoker_front_on')); s.box(-8,15,-8,16,1,16,V('blast_furnace_top')); [s.box(x,15.5,z,5,1,5,V('magma',edge=0,glow=1)) for x in(-6,1) for z in(-6,1)]; [s.box(x+q,16,z,1,1,5,V('iron_block',mul='#4a4a56',edge=0)) for x in(-6,1) for z in(-6,1) for q in(1,3)]
s=n('umyvadlo'); s.box(-3,0,-1,6,10,6,V('quartz_pillar','quartz_pillar_top')); s.box(-7,10,-6,14,2,13,QU); s.box(-7,12,-6,14,3,2,QU); s.box(-7,12,3,14,3,4,QU); s.box(-7,12,-4,2,3,7,QU); s.box(5,12,-4,2,3,7,QU); s.box(-5,12,-4,10,1.6,7,V('water_still',mul='#3f76e4',edge=0)); s.box(-1,15,4,2,4,2,COP); s.box(-1,17,1,2,2,3,COP)
s=n('zachod'); s.box(-6,0,-6,12,7,13,V('spruce_planks')); s.box(-6,7,-6,12,1,4,OAK); s.box(-6,7,1,12,1,6,OAK); s.box(-6,7,-2,3,1,3,OAK); s.box(3,7,-2,3,1,3,OAK); s.box(-3,6.5,-2,6,.6,3,V('water_still',mul='#3f76e4',edge=0)); s.box(-6,8,5,12,8,2,OAK(rot=1)); s.box(-1,11,4.5,2,2,1,IRO(edge=0)); s.box(4,8,2,2,2,2,WWOOL)
s=n('truhlar'); s.sym(5,0,-8,3,12,3,LSP); s.sym(5,0,5,3,12,3,LSP); s.box(-7,3,-7,14,2,14,SPR); s.box(-8,12,-8,16,4,16,V('crafting_table_side','oak_planks')); s.box(-6,16,-5,9,.5,2,V('iron_block',mul='#c8c8d0',edge=0),up=lambda t,w,h,_:[put(t,x,1,'#8a8a92') for x in range(0,w,2)]); s.box(3,16,-5,3,1,2,DOK(edge=0)); s.box(-6,16,1,5,.4,5,V('cartography_table_top',ox=8,oy=2,edge=0)); s.box(-5,5,-5,5,5,10,LOK(rot=0)); s.box(1,5,-4,4,4,8,V('barrel_side','barrel_top'))
# --- stroj času (dva bloky vysoký) ---
AM=V('amethyst_block',edge=0,glow=1); PD=V('polished_deepslate'); s=n('casostroj'); s.box(-8,0,-8,16,3,16,PD); s.box(-7,3,-7,14,2,14,V('cut_copper')); PO=V('nether_portal',edge=0,glow=1); PO.por=1
s.sym(5,5,-2,3,20,4,V('copper_block')); s.box(-8,25,-2,16,4,4,V('copper_block')); s.sym(4.5,8,-3,4,2,6,GOL); s.sym(4.5,20,-3,4,2,6,GOL); s.box(-5,5,-.5,10,20,1,PO); s.box(-3,26,-3,6,6,6,PD); s.sym(5.5,5,-7,2,4,2,AM); s.sym(5.5,5,5,2,5,2,AM); s.sym(6,3,-8.4,1,1,1,V('redstone_block',edge=0)); s.box(-1,3,-8.4,2,2,1,GOL)
def portal(i,b,sd,k,t):
    if getattr(b[6],'por',0): a=van('nether_portal'); f=(k*2)%32; h,w=t.shape[:2]; [put(t,x,y,a[f*16+y%16,x%16,:3]*np.array([.75,1.5,1.25])) for y in range(h) for x in range(w)]; t[...,3]=255; t[...,:3]=np.clip(t[...,:3],0,255)
    return t
LIVE['casostroj']=(16,portal,3)
PARTS_={}
OWN={'skrin':['d_skrin0','d_skrin1'],'linka':['d_linka0','d_linka1'],'drez':['d_linka0','d_linka1'],'lednice':['d_lednice0','d_lednice1'],'nocni_stolek':['d_suplik0','d_suplik1'],'knihovna':['d_kniha'],'truhlar':['d_kladivo'],'casostroj':['d_kolo'],'kvetinac':['d_listy'],'zachod':['d_vicko'],'dvere_kod':['d_dvere0','d_dvere1']}
# --- pravěký park ---
HZ=lambda t,w,h,_: [put(t,x,y,'#e8b820' if (x+y)//2%2 else '#26262c') for x in range(w) for y in range(h)]
CON=V('light_gray_concrete'); GRC=V('gray_concrete'); s=n('dvere_kod'); s.sym(6.5,0,-4,1.5,32,8,GRC); s.box(-6.5,30,-4,13,2,8,GRC); s.box(-6.5,30.4,-4.3,13,1.2,8.6,V('yellow_concrete',edge=0),north=HZ,south=HZ)
def keyp(t,w,h,_): rc(t,0,0,w,h,'#23262e'); rc(t,0,0,w,1,'#58e07a'); [put(t,x,y,'#c9d2de') for x in range(w) for y in range(2,h)]
for z in(-4.8,4): s.box(6.4,13,z,1.6,6,.8,GRC(edge=0),north=keyp,south=keyp)
s.box(-7.6,24,-4.6,1.2,2,9.2,V('redstone_block',edge=0,glow=1))
for v in('','_on'):
    s=n('plot'+v); s.sym(6.5,0,-1.5,1.5,32,3,V('iron_block',mul='#6d727c')); s.box(-8,0,-2.5,16,2,5,CON); W1=V('iron_block',mul='#c9d4e0',edge=0) if not v else V('light_blue_concrete',mul='#d8f6ff',edge=0,glow=1); W1.wire=1
    for y in(6,11,16,21,26,30): s.box(-6.5,y,-.5,13,1,1,W1); s.sym(6,y-.5,-2,1,2,4,V('yellow_concrete',edge=0))
    if not v: s.box(-3,14,-1.2,6,6,1,V('yellow_concrete'),north=art(['......','..kk..','.kk...','.kkkk.','..kk..','.kk...'],{'k':'#26262c'}))
    else: s.box(-3,14,-1.2,6,6,1,V('yellow_concrete',glow=1,edge=0),north=art(['......','..rr..','.rr...','.rrrr.','..rr..','.rr...'],{'r':'#d8281e'}))
def zap(i,b,sd,k,t):
    if getattr(b[6],'wire',0):
        h,w=t.shape[:2]
        if w>4: q=(k*3+int(b[1])*5)%(w*2); [put(t,x,y,'#ffffff') for x in range(max(0,q-2),min(w,q+1)) for y in range(h)]
    return t
LIVE['plot_on']=(8,zap,2)
for v in('','_on'):
    s=n('majak'+v); s.box(-5,0,-5,10,3,10,GRC); s.box(-4,3,-4,8,1,8,V('iron_block',mul='#8a8a92')); RL=V('red_stained_glass' if 0 else 'redstone_block',edge=0,glow=1 if v else 0,mul='#ff9a8a' if v else '#b06a64'); RL.bea=1; s.box(-3,4,-3,6,6,6,RL); s.box(-4,10,-4,8,1,8,GRC); s.sym(3,4,-3.6,.8,6,.8,V('iron_block',edge=0)); s.sym(3,4,2.8,.8,6,.8,V('iron_block',edge=0)); s.box(-2,1,-7,4,3,2,V('iron_block',mul='#9a9aa4')); s.box(-3,.4,-8.4,6,4.4,1.4,V('light_gray_concrete'),north=lambda t,w,h,_:rc(t,1,1,w-2,h-2,'#26262c'))
def beac(i,b,sd,k,t):
    if getattr(b[6],'bea',0) and sd in('north','east','south','west'):
        j=('north','east','south','west').index(sd); f=max(0,math.cos((k/8*4-j)*math.pi/2)); t[...,:3]=np.clip(t[...,:3]*(.55+.9*f)+f*70,0,255)
    return t
LIVE['majak_on']=(8,beac,1)
for v in('','_on'):
    s=n('lihen'+v); s.box(-8,0,-7,16,6,14,CON); s.box(-7,1,-7.5,14,3,1,GRC(edge=0),north=lambda t,w,h,_:[rc(t,1,1,5,1,'#ffb03a'),put(t,8,1,'#58e07a'),put(t,10,1,'#e04a3a'),put(t,12,1,'#58b8ff')]); s.box(-7,6,-6,14,1,12,V('hay_block_side',edge=0)); EG=V('white_terracotta',mul='#c8b088')
    for x,z,c in((-5,-3,'#8fbf6a'),(0,1,'#e0a878'),(3,-4,'#b08a6a')): E_=V('white_terracotta',mul=c); s.box(x,7,z,3,4,3,E_); s.box(x+.5,11,z+.5,2,1,2,E_)
    s.sym(7,6,-7,1,9,1,GRC); s.sym(7,6,6,1,9,1,GRC); s.box(-8,15,-7,16,2,14,GRC); s.box(-6,14.4,-5,12,.8,10,V('shroomlight',edge=0,glow=1) if v else V('orange_terracotta',edge=0)); s.sym(7.4,6,-6,.3,9,12,V('light_blue_stained_glass',edge=0)); s.box(-7,6,6.3,14,9,.3,V('light_blue_stained_glass',edge=0))

# --- pohyblivé díly: střed otáčení je uprostřed modelu (0, 8, 0) ---
def part(id,px,py,pz):
    q=n(id); q.b=[]; q.full=[]; q.pv=(px,py,pz); o=q.box
    def bx(x,y,z,w,h,d,m,rot=None,**a): q.full.append((x,y,z,w,h,d,m,rot,a)); return o(x-px,y-py+8,z-pz,w,h,d,m,rot and (rot[0],rot[1],(rot[2][0]-px,rot[2][1]-py+8,rot[2][2]-pz)),**a)
    q.box=bx; PARTS_[id]=q; return q
KOV=V('iron_block',mul='#8a8a92',edge=0); KOV2=V('iron_block',mul='#7c7c86',edge=0)
for k,x in((0,-7),(1,0)):
    q=part(f'd_skrin{k}',-7 if k==0 else 7,8,-6.5); [q.box(x,y,-7,7,13,1,V(f'spruce_door_{t}',ox=1,oy=1)) for y,t in((2,'bottom'),(15,'top'))]; q.box(-1.5 if k==0 else .5,14,-8,1,3,1,KOV)
    q=part(f'd_linka{k}',-7 if k==0 else 7,8,-7.5); q.box(x,2,-8,7,11,1,V('spruce_trapdoor',ox=1,oy=2)); q.box(-1.5 if k==0 else .5,9,-8.6,1,2,1,KOV)
q=part('d_lednice0',-7,8,-6.5); q.box(-7,0,-7,14,19,1,IRO); q.box(4,8,-8,1,8,1,KOV2); q=part('d_lednice1',-7,24,-6.5); q.box(-7,20,-7,14,11,1,IRO); q.box(4,22,-8,1,5,1,KOV2); q.box(-5,23,-7.4,6,5,1,V('packed_ice'))
for k,y in((0,3),(1,7)): q=part(f'd_suplik{k}',0,y,-6); q.box(-5,y,-7,10,3,1,V('stripped_spruce_log',rot=1)); q.box(-1,y+1,-7.5,2,1,1,GOL(edge=0)); q.box(-4.8,y,-6,9.6,.6,9,OAK); q.box(-4.8,y,-6,.6,2,9,OAK); q.box(4.2,y,-6,.6,2,9,OAK)
q=part('d_kladivo',4,16,7); q.box(1,16,1,1,1,6,LDK); q.box(-1,16,0,5,2,2,IRO(mul='#9a9aa4')); q=part('d_kniha',0,2,0); q.box(-1.5,2,-5,2,5,5,V('red_wool',edge=0)); q.box(-1.3,2.3,-4.8,1.6,4.4,4.9,WWOOL(edge=0))
q=part('d_kolo',0,29,-4); [q.box(a,b-.0,-4.4,w,h,.8,GOL(edge=0),r) for a,b,w,h,r in((-3,28,6,2,None),(-1,26,2,6,None),(-3,28,6,2,('z',45,(0,29,-4))),(-1,26,2,6,('z',45,(0,29,-4))))]; q.box(-2,27,-4.8,4,4,1.4,V('copper_block',edge=0)); q.box(-.6,28.4,-5.2,1.2,1.2,1,V('redstone_block',edge=0))
q=part('d_listy',0,9,0); q.box(-1,8,-1,2,5,2,V('jungle_log')); LV=V('flowering_azalea_leaves',edge=0); q.box(-6,12,-5,11,8,11,LV); q.box(-4,20,-3,7,4,7,LV(ox=5,oy=3)); q.box(3,14,-7,5,5,6,LV(ox=2,oy=7))
q=part('d_vicko',0,7.5,5); q.box(-5,8,-4,10,1,9,SPR); q=part('d_proud',0,21,0); q.box(-.5,15,0,1,6,1,V('water_still',mul='#5a9cff',edge=0))
DVL=V('iron_block',mul='#aab2bd')
for k,x in((0,-6.5),(1,0)):
    q=part(f'd_dvere{k}',0,8,0); q.box(x,0,-1.5,6.5,30,3,DVL); q.box(x,13,-1.8,6.5,3,3.6,V('yellow_concrete',edge=0),north=HZ,south=HZ); q.box(x+1.5,20,-1.7,3.5,6,3.4,V('light_blue_concrete',mul='#9fd8e8',edge=0)); q.box(5.0 if k else -6,4,-1.8,1,6,3.6,V('iron_block',mul='#6d727c',edge=0))
# --- postele (celé obalí obyčejnou postel, na které se opravdu spí) ---
def bed(s,frame,h=3,two=1):
    s.box(-8.15,h,-8.2,16.3,6-h,32.2,frame); s.box(-8.1,6,-8.15,16.2,3.2,32.1,WWOOL); s.box(-8.4,5,-8.45,16.8,4.6,21.5,CL); s.box(-8.4,9.3,9,16.8,.7,4,WWOOL)
    for x,w in(((-7,6),(1,6)) if two else ((-5,10),)): s.box(x,9.2,16,w,2,6,WWOOL)
s=n('postel_moderni'); [s.sym(5,0,z,3.2,3,3.3,LDK) for z in(-8.2,20.7)]; bed(s,DOK); s.box(-8,0,23,16,17,1,DOK); [s.box(x,9.6,22,4,6,1,CL2) for x in(-7,-2,3)]; s.box(-8,17,22,16,1,2,LDK(rot=1))
s=n('postel_drevena'); [s.sym(5.2,0,z,3,h,3,V('spruce_log','spruce_log_top')) for z,h in((-8.4,13),(21,19))]; bed(s,SPR,3,0); [s.box(-5.2,y,22,10.4,3,2,LSP(rot=1)) for y in(9,13)]; s.box(-5.2,9,-8.3,10.4,2,2,LSP(rot=1)); s.box(-5,9.3,0,8,.7,6,V('yellow_wool'))
s=n('postel_kralovska'); [s.sym(5.4,0,z,3,28,3,LDK) for z in(-8.4,21)]; bed(s,DOK); s.box(-5.4,9,22.6,10.8,13,1.2,CL2); s.box(-3,14,22,6,5,1,GOL); s.box(-8,28,-8,16,2,32,CL); s.box(-8.4,25,-8.4,16.8,3,1,CL2); s.sym(7.5,25,-7.4,1,3,31,CL2); [s.sym(5.9,30,z,2,2,2,GOL(edge=0)) for z in(-8,22)]; s.sym(5.6,10,18,2.4,15,3,CL)
s=n('postel_raketa'); bed(s,WCON,0,0); s.sym(8.1,0,-7,1,12,30,WCON); s.sym(8.4,2,-5,1,3,20,RCON); s.box(-8,0,23,16,18,1,RCON); s.box(-3,11,22,6,5,1,V('light_blue_stained_glass',edge=0,mul='#ffffff') if 0 else V('sea_lantern',ox=5,oy=5,edge=0,glow=1)); s.sym(9,0,17,2,9,6,RCON); s.box(-6,1,-11,12,9,3,RCON); s.box(-4,2,-13,8,7,2,RCON); s.box(-2,4,-15,4,3,2,V('gold_block'))
s=n('postel_kapsle'); bed(s,IRO,0,0); s.sym(8.1,0,-8,1.6,14,32,IRO); s.sym(9.2,3,-6,.7,1,28,V('sea_lantern',ox=4,oy=4,edge=0,glow=1)); s.box(-9.6,0,23,19.2,22,1,V('cut_copper')); s.sym(8,14,5,1.6,8,18,IRO); s.box(-9.6,22,4,19.2,2,20,V('cut_copper')); s.box(-6,21.5,8,12,1,12,V('sea_lantern',edge=0,glow=1)); s.sym(8.05,16,8,1.7,4,11,V('light_blue_concrete',edge=0) if 0 else V('blue_ice'))
# ---------- zápis ----------
for k,ps in OWN.items():   # do inventáře celý zavřený nábytek, v bloku jen tělo (díly kreslí server zvlášť)
    a=next(q for q in N if q.id=='nab_'+k); t=n(k+'_telo'); t.b=list(a.b); a.b=a.b+[b for q in ps for b in PARTS_[q].full]
    if k in LIVE: LIVE[k+'_telo']=LIVE[k]
for s in N:
    s.b=[(x,y,z,w,h,min(d,24-z),*r) for x,y,z,w,h,d,*r in s.b]; k=s.id[4:]; fr,fx,ft=LIVE.get(k,(1,None,2)); tall=max(b[1]+b[4] for b in s.b); s.write(sub='nab',items=True,frames=fr,fx=fx,ft=ft)
    f=f'{RP}/models/item/nab/{s.id}.json'; m=json.load(open(f)); t=0
    for e,b in zip(m['elements'],s.b):
        if getattr(b[6],'tint',0): t=1; [q.update(tintindex=0) for q in e['faces'].values()]
        if getattr(b[6],'plane',0): e['faces']={a:q for a,q in e['faces'].items() if a in('north','south')}
    if tall>20 or 'postel' in k:
        for a,q in m['display'].items():
            if a!='gui': q['scale']=[v*.62 for v in q.get('scale',[1]*3)]
    json.dump(m,open(f,'w'))
    if t: json.dump({'model':{'type':'minecraft:model','model':f'squarestar:item/nab/{s.id}','tints':[{'type':'minecraft:custom_model_data','index':0,'default':0xE8743B}]}},open(f'{RP}/items/{s.id}.json','w'))
# stůl: nohy jen v rozích, kde nesousedí další stůl (vlajky 0-3 = noha schovaná)
mm=lambda x:{'type':'minecraft:model','model':f'squarestar:item/nab/nab_{x}'}
json.dump({'model':{'type':'minecraft:composite','models':[mm('stul')]+[{'type':'minecraft:condition','property':'minecraft:custom_model_data','index':k,'on_true':{'type':'minecraft:empty'},'on_false':mm(f'stul_noha{k}')} for k in range(4)]}},open(f'{RP}/items/nab_stul.json','w'))
f=f'{RP}/models/item/nab/nab_stul.json'; g=json.load(open(f))['display']; g['gui']={'rotation':[25,205,0],'scale':[.6]*3}; [ (lambda q,p:(q.update(display=g),json.dump(q,open(p,'w'))))(json.load(open(p)),p) for p in [f]+[f'{RP}/models/item/nab/nab_stul_noha{k}.json' for k in range(4)]]
# ---------- věci z pravěku ----------
SM=[]; 
def it(id,**k): q=It(id,K=1,disp=D(ITEM,**k)); q.maxs=1.6; SM.append(q); return q
AMB=V('honey_block_top',edge=0,glow=1); q=it('jantar'); q.box(-3,1,-3,6,8,6,AMB); q.box(-4,2,-2,8,6,4,AMB(ox=3)); q.box(-2,0,-4,4,7,8,AMB(oy=4)); q.box(-1,4,-4.6,2,1,1,BLA(edge=0)); q.box(-2,5,-4.6,1,1,1,BLA(edge=0)); q.box(1,5,-4.6,1,1,1,BLA(edge=0))
SC=V('green_glazed_terracotta' if 0 else 'moss_block',mul='#9ad08a'); q=it('supina'); q.box(-4,2,-1,8,7,2,SC); q.box(-3,0,-1,6,2,2,SC(oy=5)); q.box(-3,9,-1,6,1,2,SC); q.box(-2,3,-1.8,4,5,1,V('lime_terracotta',edge=0)); q.box(-1,1,-1.6,2,8,1,V('green_terracotta',edge=0))
TO=V('bone_block_side'); q=it('zub'); q.box(-3,8,-2,6,4,4,V('terracotta')); q.box(-2.5,4,-1.5,5,4,3,TO); q.box(-2,1,-1,4,3,2,TO(oy=4)); q.box(-1,-2,-.5,2,3,1,TO(ox=5))
for k,(a,b_) in {'raptor':('#8fbf6a','green_concrete'),'trike':('#c8b088','brown_concrete'),'ptero':('#e0a878','orange_concrete'),'trex':('#b08a6a','red_concrete')}.items():
    E=V('white_terracotta',mul=a); q=it('vejce_'+k); q.box(-4,0,-4,8,2,8,E); q.box(-5,2,-5,10,6,10,E(ox=2)); q.box(-4,8,-4,8,3,8,E(oy=3)); q.box(-3,11,-3,6,2,6,E(ox=5)); SP=V(b_,edge=0); [q.box(x,y,-5.3,2,2,1,SP) for x,y in((-3,5),(1,3),(2,6))]; [q.box(-5.3,y,z,1,2,2,SP) for y,z in((3,-2),(6,1))]; [q.box(4.3,y,z,1,2,2,SP) for y,z in((3,1),(5,-3))]; q.box(-1,8,-4.3,2,2,1,SP)
def shine(i,b,sd,k,t):
    h,w=t.shape[:2]; p=k*2-6
    for y in range(h):
        for x in range(w):
            d=x+y+(b[0]+b[1])-p
            if 0<=d<2.2: t[y,x,:3]=t[y,x,:3]*.55+255*.45
    if b[6].glow: t[...,:3]*=1+.10*math.sin(k*math.pi/8)
    return t
for q in SM: q.write(frames=16,fx=shine,ft=3)
# ---------- auta (K=1, předek = -z, server je kreslí 1,35x větší) a uspávačka ----------
CARS=[]
def car(id,**k): q=It(id,K=1,disp=D(ITEM,gui=rs((22,215,0),.6),**k)); q.maxs=1.4; CARS.append(q); return q
BK=V('black_concrete',edge=0); GR=V('gray_concrete'); KO=V('iron_block',mul='#7c828c'); LT=V('sea_lantern',ox=5,oy=5,edge=0,glow=1); RT=V('redstone_block',edge=0,glow=1); SK=V('brown_wool'); GLZ=V('light_blue_stained_glass',edge=0)
def claw(c):                                                                       # tři škrábance od drápů
    def f(t,w,h,_):
        for k in range(3):
            for y in range(h):
                x=w//2-5+k*4+y//2
                if 1<=y<h-1: put(t,x,y,c); put(t,x+1,y,c)
    return f
q=car('auto_kolo'); q.oct(-2.5,5,5,BK,ax='x',cy=8); q.oct(-2.9,5.8,3,V('iron_block',mul='#b9c0ca'),ax='x',cy=8); q.oct(-3.2,6.4,1.1,KO,ax='x',cy=8)
for a in(0,45): 
    for x,y in((-2.6,12.6),(-2.6,2.6)): q.box(x,y,-.8,5.2,.8,1.6,GR(edge=0),('x',a,(0,8,0)))
    for z in(4.6,-5.4): q.box(-2.6,7.2,z,5.2,1.6,.8,GR(edge=0),('x',a,(0,8,0)))
q=car('auto_volant'); [q.box(x,y,-.5,w,h,1,BK) for x,y,w,h in((-3,10.5,6,1),(-3,4.5,6,1),(-3.5,5,1,6),(2.5,5,1,6),(-3,7.5,6,1))]; q.box(-1,7,-.8,2,2,1.4,KO)
def chassis(q,B,ST,top):
    q.box(-7,3,-21,14,3,42,GR); q.box(-10,4,-24,20,3,2,KO); q.box(-10,4,21,20,3,2,KO); q.sym(6,2.6,-24,2,3,2,V('red_concrete',edge=0))
    q.box(-7,6,-22,14,8,16,B); q.box(-6,14,-21,12,1,14,B,up=claw(ST)); q.box(-5,7,-22.6,10,5,1,BK,north=lambda t,w,h,_:[rc(t,x,1,1,h-2,'#c9ced6') for x in range(1,w,2)]); q.sym(5,8,-22.8,2,3,1,LT); q.sym(5,6.4,-22.7,2,1,1,V('orange_concrete',edge=0,glow=1))
    for z in(-20,8.5): q.sym(7,11,z,4,1.4,12,GR); q.sym(9.8,8,z,1.2,3,1.4,GR); q.sym(9.8,8,z+10.6,1.2,3,1.4,GR)
    q.sym(7,4,-7.5,3,1.4,15,KO); q.box(-7,6,-6,14,1.2,27,GR); q.sym(7,6,-6,1.6,top-6,14,B,east=claw(ST),west=claw(ST)); q.sym(7,8,8,1.6,top-8,13,B); q.box(-8.6,6,20,17.2,top-6,1.6,B); q.sym(6.4,9,21.2,1.8,3,.8,RT)
    q.box(-7,11,-7,14,4,3,BK); q.box(1.5,12.4,-4.4,4,1.4,.5,LT(glow=1,mul='#8fe0a0')); q.sym(8.6,14,-6,2.4,2,1,KO)
    for z in(-1.5,10):
        q.sym(1,7.2,z,5.4,2.6,5.4,SK); q.sym(1,9.8,z+4.4,5.4,8,1.8,SK); q.sym(2,17.8,z+4.6,3.4,2.2,1.4,SK)
SAND=V('white_concrete',mul='#e2cfa4'); q=car('auto_dzip'); chassis(q,SAND,'#b8321e',13); F=('x',14,(0,14,-6)); q.sym(6.4,14,-6.6,1.2,10,1,KO,F); q.box(-7.6,23,-6.6,15.2,1.2,1,KO,F); q.box(-6.4,15,-6.3,12.8,8,.3,GLZ,F)
q.sym(6.6,13,6.6,1.6,14,1.6,KO); q.sym(6.6,13,18.6,1.6,14,1.6,KO); q.box(-8.2,27,6.6,16.4,1.5,1.6,KO); q.box(-8.2,27,18.6,16.4,1.5,1.6,KO); q.sym(6.6,27,8,1.6,1.4,11,KO)
for x in(-7,-3,1,5): q.box(x,28.5,5.8,2.4,2.4,2,BK); q.box(x+.3,28.8,5.4,1.8,1.8,.6,LT)
q.oct(21.6,2.3,4,BK,ax='z',cy=10); q.oct(21.9,2.05,2,KO,ax='z',cy=10); q.box(-8.6,13,9,3,4,7,V('green_wool')); q.box(6,13,12,3,3,5,V('barrel_side','barrel_top'))
TUR=V('white_concrete',mul='#4f8f5a'); OR='#f0a020'; q=car('auto_vyhlidka'); chassis(q,TUR,OR,15); F=('x',18,(0,15,-6)); q.sym(6.6,15,-6.4,1.4,10,1.2,TUR,F); q.box(-6.8,15.4,-6,13.6,8.6,.3,GLZ,F)
for z in(5.6,20): q.sym(7,15,z,1.4,9,1.4,TUR)
q.sym(7.5,15,-3.4,.4,9,9.4,GLZ); q.sym(7.5,15,7,.4,9,13,GLZ); q.box(-7,15,20.6,14,8,.4,GLZ); q.sym(5,24,-3.6,3.6,1.6,25,TUR); q.box(-5,24,-3.6,10,1.6,4,TUR); q.box(-5,24,17.4,10,1.6,4,TUR)
q.box(-5,25.6,.4,10,3,17,GLZ); q.sym(4.4,25.6,.2,.8,3.2,17.4,KO); q.box(-5,28.4,.2,10,.6,.8,KO); q.box(-5,28.4,16.8,10,.6,.8,KO); q.sym(6.4,25.6,-3,1.6,1.6,3,LT)
q.sym(8.62,8,-5,.2,2,26,V('orange_concrete',edge=0)); q.oct(21.6,2.3,4,BK,ax='z',cy=10); q.oct(21.9,2.05,2,KO,ax='z',cy=10); q.box(-2,14.9,-21.2,4,.4,2,V('orange_concrete',edge=0))
GD={'firstperson_righthand':rs((0,4,0),.62,(1.6,3.4,-1.2)),'firstperson_lefthand':rs((0,-4,0),.62,(1.6,3.4,-1.2)),'thirdperson_righthand':rs((80,0,0),.72,(0,1.6,-2.4)),'thirdperson_lefthand':rs((80,0,0),.72,(0,1.6,-2.4)),'gui':rs((18,235,12),.8),'ground':rs((0,0,0),.5,(0,2,0)),'fixed':rs((0,90,0),.9),'head':rs((0,0,0),.8,(0,12,0))}
def gun(id,oy=0): q=It(id,K=.5,disp={a:dict(b) for a,b in GD.items()}); q.oy=oy; q.maxs=1.4; CARS.append(q); return q
WO=V('stripped_dark_oak_log',rot=1); ST_=V('iron_block',mul='#5c626c'); q=gun('uspavacka',6)
q.box(-1.5,6,-34,3,3,30,ST_); q.box(-2,5.6,-36,4,4,3,BK); q.box(-2,3,-22,4,3.4,18,WO); q.box(-2.5,4,-6,5,6,14,ST_); q.box(-2,1,6,4,6,6,WO,('x',-14,(0,5,6))); q.box(-2,1,11,4,8,13,WO,('x',-6,(0,6,11))); q.box(-2.2,.4,23.4,4.4,9,2,V('orange_concrete')); q.box(-1.2,-3,1,2.4,7,3.4,WO,('x',-18,(0,3,2))); q.box(-.5,.4,-3.4,1,.8,5,ST_); q.box(-.5,1.6,-1.2,1,2.4,.8,BK)
q.box(-1.5,12,-9,3,3,16,BK); q.box(-2,11.6,-12,4,4,3.4,BK); q.box(-2,11.6,6,4,4,3,BK); q.box(-1.2,12.4,-12.4,2.4,2.4,.6,V('light_blue_concrete',edge=0,glow=1)); [q.box(-1,10,z,2,2,2,ST_) for z in(-6,3)]
q.box(2.4,5,-4,2,3,9,V('light_blue_stained_glass',edge=0)); q.box(2.8,5.5,-3.4,1.2,2,7.6,V('lime_concrete',edge=0,glow=1)); q.box(-1.8,6.5,-28,3.6,2,3,V('orange_concrete',edge=0))
q=gun('sipka_uspavaci'); q.disp['gui']=rs((20,235,30),.8); q.box(-.5,7.5,-14,1,1,8,V('iron_block',edge=0)); q.box(-1.5,6.5,-6,3,3,9,V('light_blue_stained_glass',edge=0)); q.box(-1,7,-5,2,2,7,V('lime_concrete',edge=0,glow=1)); q.box(-2,6,3,4,4,2,ST_); q.box(-2,7.5,5,4,1,5,V('orange_wool',edge=0)); q.box(-.5,6,5,1,4,5,V('orange_wool',edge=0))
for d in range(10):      # klávesy číselného zámku
    q=It(f'klavesa_{d}',K=1,disp=D(ITEM,gui=rs((0,180,0),1))); q.maxs=1.0; CARS.append(q)
    q.box(-8,0,-1,16,16,2,V('gray_concrete',edge=2)); DG={'0':'757','1':'262','2':'0','3':'0'}
    P5=['111101101101111','010110010010111','111001111100111','111001111001111','101101111001001','111100111001111','111100111101111','111001010010010','111101111101111','111101111001111'][d]
    q.box(-7,1,-2,14,14,1,V('light_gray_concrete'),north=lambda t,w,h,_,P5=P5:[rc(t,4+i%3*2,2+i//3*2,2,2,'#20242c') for i in range(15) if P5[i]=='1'])
for id,c,A in(('klavesa_c','red_concrete',['x.....x','.x...x.','..x.x..','...x...','..x.x..','.x...x.','x.....x']),('klavesa_ok','lime_concrete',['.......','......x','.....x.','x...x..','.x.x...','..x....','.......'])):
    q=It(id,K=1,disp=D(ITEM,gui=rs((0,180,0),1))); q.maxs=1.0; CARS.append(q); q.box(-8,0,-1,16,16,2,V('gray_concrete',edge=2)); q.box(-7,1,-2,14,14,1,V(c),north=lambda t,w,h,_,A=A:[rc(t,x+3,y+3,2 if x<6 else 1,1,'#ffffff') for y,r in enumerate(A) for x,ch in enumerate(r) if ch=='x'])
for v,c in((0,'#1a2a1e'),(1,'#5dff8a'),(2,'#ff5a4a')):
    q=It(f'zamek_{v}',K=1,disp=D(ITEM,gui=rs((0,180,0),1))); q.maxs=1.0; CARS.append(q); q.box(-8,0,-1,16,16,2,V('black_concrete',edge=0)); q.box(-7,2,-1.6,14,12,1,V('black_concrete',edge=0,mul='#ffffff'),north=lambda t,w,h,_,c=c:[rc(t,0,0,w,h,'#101a14'),rc(t,w//2-2,h//2-2,4,4,c)])
def base(q):                    # tělo zvlášť (kola a volant kreslí server), do inventáře celé auto
    t=car(q.id+'_telo'); t.b=list(q.b)
    for x in(-9.3,9.3):
        for z in(-14,14.5): q.oct(x-2.4,4.8,5,BK,ax='x',cy=5,cz=z); q.oct(x-2.7,5.4,3,V('iron_block',mul='#b9c0ca'),ax='x',cy=5,cz=z)
for q in [c for c in CARS if c.id in('auto_dzip','auto_vyhlidka')]: base(q)
for q in CARS: q.write(sub='auto')
print(len(N),'modelů')
if PREV:
    import view2; from PIL import ImageDraw
    ids=[] ; view2.sheet(['nab_casostroj' if 0 else 'jantar','supina','zub','vejce_raptor','vejce_trike','vejce_ptero','vejce_trex'],'/tmp/npc3d/sm.png',cols=7,S=150)
    ids=[s.id for s in N if 'noha' not in s.id and '_d_' not in s.id and '_telo' not in s.id and s.id not in('nab_pohovka_l','nab_pohovka_r','nab_lampa','nab_lampicka','nab_lustr','nab_krb','nab_televize')]; S=190; C=7; o=Image.new('RGB',(C*S,-(-len(ids)//C)*S))
    for i,q in enumerate(ids): o.paste(view2.gui('squarestar:item/nab/'+q,S,(58,56,70)).convert('RGB'),(i%C*S,i//C*S)); ImageDraw.Draw(o).text((i%C*S+4,i//C*S+S-12),q[4:],fill=(255,230,120))
    o.save(sys.argv[2])
