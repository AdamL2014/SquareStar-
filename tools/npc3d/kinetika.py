# Mechanické stroje (hřídele, ozubená kola, lis, mixér, vodní kolo, větrník…) z vanilla textur: andezit, smrk, měď. K=1, 1 jednotka = 1/16 bloku, předek = -z.
# Točivé díly mají osu podél z a střed v (0, 8, 0).   python3 kinetika.py <složka s vanilla texturami block/> [nahled.png]
import sys,os; _v=sys.argv; exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'nabytek.py')).read().split('# --- sezení')[0])
L=[]; ANI={}
def k(id,g=None): s=It(id,K=1,disp=D(BLOCK,**({'gui':rs(g,.6)} if g else {}))); s.maxs=.64 if not g else 1.2; L.append(s); return s
f=lambda n,mul=None,**a: V(n,mul=mul,edge=0,**a)
AN=V('polished_andesite'); ANf=f('polished_andesite'); AS=f('andesite',mul='#d8dcda'); AD=f('andesite',mul='#8f9492'); SP=V('spruce_planks'); SPf=f('spruce_planks'); SL_=V('stripped_spruce_log'); SLr=f('stripped_spruce_log',rot=1); DO=f('dark_oak_planks'); CC=V('cut_copper'); CO=V('copper_block'); COf=f('copper_block'); BR=f('gold_block',mul='#d8b070'); BRe=V('gold_block',mul='#d8b070'); IR=f('iron_block'); IRd=f('iron_block',mul='#8a8f98'); IRe=V('iron_block',mul='#b4b9c2'); BK=f('black_concrete'); CHA=f('gray_concrete'); RS=f('redstone_block'); GLW=f('shroomlight',glow=1)
def casing(s,inner=None,fr=None,y0=0,h=16,hole='z'):
    """skříň: andezitový rám a smrková výplň o pixel zapuštěná; hole = kudy jde hřídel"""
    inner=inner or SPf; fr=fr or AN; s.box(-7,y0+1,-7,14,h-2,14,inner)
    for x in(-8,6):
        for z in(-8,6): s.box(x,y0,z,2,h,2,fr)
    for y in(y0,y0+h-2):
        for q in(-8,6): s.box(-6,y,q,12,2,2,fr); s.box(q,y,-6,2,2,12,fr)
    if 'z' in hole: s.box(-3,5,-7.3,6,6,14.6,BK)
    if 'x' in hole: s.box(-7.3,5,-3,14.6,6,6,BK)
    if 'y' in hole: s.box(-3,y0+.7,-3,6,h-1.4,6,BK)
def bars(s,n,R,w,d,m,z=None,e=.02):                            # n zubů (n = 8 nebo 16) jako příčky přes střed
    st=360/n
    for i in range(n//2):
        a=(i*st)%180; z0=-d/2 if z is None else z
        if a<=45: s.box(-R,8-w/2,z0+e*i,2*R,w,d-2*e*i,m,('z',a,(0,8,0)) if a else None)
        elif a>=135: s.box(-R,8-w/2,z0+e*i,2*R,w,d-2*e*i,m,('z',a-180,(0,8,0)))
        else: s.box(-w/2,8-R,z0+e*i,w,2*R,d-2*e*i,m,('z',a-90,(0,8,0)) if a!=90 else None)
def disc(s,R,z,d,m,e=.02):                                     # kotouč z 16 hran
    t=.1989*R
    for i,a in enumerate((0,22.5,45,-22.5)): r=('z',a,(0,8,0)) if a else None; s.box(-R,8-t,z+e*i,2*R,2*t,d-2*e*i,m,r); s.box(-t,8-R,z+e*i+e/2,2*t,2*R,d-2*e*i-e,m,r)
def rod(s,z0=-8,z1=8): s.box(-2,6,z0,4,4,z1-z0,AS,north=lambda t,w,h,_:rc(t,1,1,2,2,'#6d7270'),south=lambda t,w,h,_:rc(t,1,1,2,2,'#6d7270'),up=lambda t,w,h,_:[rc(t,0,y,4,1,'#8f9492') for y in(2,h-3)],down=lambda t,w,h,_:[rc(t,0,y,4,1,'#8f9492') for y in(2,h-3)])
# ---- hřídele a kola ----
s=k('shaft',(24,235,0)); rod(s)
s=k('shaft_half'); rod(s,-8,0)
s=k('shaft_core'); casing(s,hole='xyz')
s=k('ozub_male',(22,215,0)); rod(s); bars(s,8,9,3.2,3,SLr); disc(s,6.2,-2,4,SP(edge=0)); disc(s,3.6,-2.8,5.6,ANf)
s=k('ozub_velke',(22,215,0)); rod(s); bars(s,16,17,3,3,SLr); disc(s,14,-2,4,SPf); disc(s,11.6,-2.4,4.8,DO); bars(s,4,13,3,5.4,SLr); disc(s,4,-3.2,6.4,ANf)
# ---- zdroje pohybu ----
def crank(s): rod(s,-6,8); s.box(-1.5,6.5,-8,3,3,3,SLr); s.box(-1.5,-1,-7.6,3,10,2,SLr); s.box(-1,-1.4,-13,2,2,6,DO)
s=k('klika_base'); s.box(-4,4,5,8,8,3,AN); s.box(-3,5,3,6,6,2,SP); s=k('klika_d'); crank(s); s=k('klika',(22,235,0)); s.b=list(L[-3].b); crank(s)
s=k('vodni_kolo',(18,235,0)); rod(s); bars(s,8,22,2.4,2.4,SLr,z=-7.6); bars(s,8,22,2.4,2.4,SLr,z=5.2)
for z in(-7.8,5.4):
    for a in(0,45):
        r=('z',a,(0,8,0)) if a else None; t=8.3
        for q in(-1,1): s.box(-t,8+19*q-1.2,z+.05*(a>0),2*t,2.4,2.3,SPf,r); s.box(19*q-1.2,8-t,z+.05*(a>0),2.4,2*t,2.3,SPf,r)
for a in(0,45):
    r=('z',a,(0,8,0)) if a else None
    for q in(-1,1): s.box(-1,8+(15 if q>0 else -23),-6.6,2,8,13.2,SP,r); s.box(15 if q>0 else -23,7,-6.6,8,2,13.2,SP,r)
disc(s,5,-6,12,ANf)
s=k('vetrnik_base'); casing(s); disc(s,5.6,-8.4,3,COf); s.b=[b for b in s.b]
def sails(s):
    disc(s,3.4,-2,6,ANf); disc(s,2,-3.4,8,COf)
    for r,(sx,sy) in enumerate(((0,1),(1,0),(0,-1),(-1,0))):
        if sx==0:
            y=8 if sy>0 else -16; s.box(-1,y,-.6,2,24,1.6,SLr); x=1 if sy>0 else -8; y2=13 if sy>0 else -15; s.box(x,y2,-.2,7,18,.6,f('white_wool')); [s.box(x,y2+q,-.5,7,.8,1,SPf) for q in(0,5.7,11.4,17.2)]; s.box(x+(6.4 if sy>0 else -.2),y2,-.5,.8,18,1,SPf)
        else:
            x=0 if sx>0 else -24; s.box(x,7,-.6,24,2,1.6,SLr); y=1 if sx>0 else 9; x2=5 if sx>0 else -23; s.box(x2,y-(1 if sx>0 else 0),-.2,18,7,.6,f('white_wool')); [s.box(x2+q,y-(1 if sx>0 else 0),-.5,.8,7,1,SPf) for q in(0,5.7,11.4,17.2)]; s.box(x2,y+(-1.2 if sx>0 else 6.4),-.5,18,.8,1,SPf)
s=k('vetrnik_d'); sails(s); s=k('vetrnik',(14,205,0)); sails(s); s.box(-6,2,4,12,12,12,SP); s.box(-7,1,5,14,2,10,AN); s.box(-7,13,5,14,2,10,AN)
def furn(s,on):
    s.box(-5,1.6,-8.3,10,9,1,BK); s.box(-4,2.4,-8.5,8,6,.6,f('magma',glow=1) if on else f('coal_block')); [s.box(x,2,-8.8,1,7,.6,IRd) for x in(-4,-1.5,1,3)]; s.box(-5.6,1,-8.8,11.2,1,1,COf); s.box(-5.6,10,-8.8,11.2,1,1,COf)
for on in(0,1):
    s=k('motor_base'+('_on' if on else '')); casing(s,h=13); furn(s,on); s.box(-7,13,-7,14,1,14,CC); s.box(2,14,1,5,6,5,V('bricks')); s.box(1.5,20,.5,6,1.4,6,COf); s.box(-7,14,-6,5,2,12,AN); s.box(-7.6,3,2,1,8,3,COf)
s=k('motor_wheel'); rnd=0
for i,a in enumerate((0,22.5,45,-22.5)): r=('x',a,(0,8,0)) if a else None; q=1.15; s.box(-9.4+.02*i,2.2,-q,1.6-.04*i,11.6,2*q,IRd,r); s.box(-9.4+.02*i,8-q,-5.8,1.6-.04*i,2*q,11.6,IRd,r)
s.box(-9.9,6.5,-1.5,2.6,3,3,COf); s.box(-10.6,11.6,-.7,1.4,1.4,1.4,RS)
s=k('motor_shaft'); s.box(-1,7,-5.6,2,2,11.2,AS); s.box(-1.6,5.4,-3,3.2,5.2,1.6,IR); s.box(-2.6,6.4,1.4,5.2,3.2,1.6,IR)
for on in(0,1):
    s=k('boiler_base'+('_on' if on else '')); s.c(0,16,2,16,AN); s.c(2,14,13,14,CC); s.oct(2,13,7.6,CO); [s.oct(y,1.2,8,COf) for y in(3,8.4,13.8)]; [s.box(x,2,z,2,13,2,COf) for x in(-8,6) for z in(-8,6)]
    s.box(-4,2.4,-8.4,8,5,1.2,BK); s.box(-3,3,-8.7,6,3.4,.6,f('magma',glow=1) if on else f('coal_block')); s.oct(-8.9,1.4,2.6,BR,ax='z',cy=11.6); s.oct(-9.1,.6,2,f('white_concrete'),ax='z',cy=11.6); s.box(-.3,11.5,-9.3,.6,1.8,.4,RS,('z',-40 if on else 40,(0,11.6,0))); s.sym(7,4,-1,1.4,9,2,COf)
s=k('boiler_lid'); s.oct(15,1.6,5,COf); s.oct(16.6,2.4,1.4,IRd); s.box(-3,18.6,-.6,6,1.2,1.2,IRd)
for on in(0,1):
    s=k('battery'+('_on' if on else '')); casing(s,f('redstone_lamp_on',glow=1) if on else f('redstone_lamp'),CO); s.sym(3,16,-1.6,3,2,3.2,COf); s.box(-5,3,-7.6,10,10,.8,BK,north=lambda t,w,h,_,on=on:[rc(t,1,1+q*3,8,2,('#ffce5a' if on else '#5a4030')) for q in range(3)])
    s=k('solar'+('_on' if on else '')); s.c(0,14,2,14,AN); s.c(2,4,6,4,SL_); R=('x',-22,(0,9,0)); s.box(-8,8,-8,16,1.6,16,COf,R); s.box(-7,9.4,-7,14,.8,14,f('daylight_detector_top' if not on else 'daylight_detector_top',mul='#ffffff' if on else '#a0a8b8',glow=0),R); s.box(-.5,9.7,-7,1,.8,14,COf,R); s.box(-7,9.7,-.5,14,.8,1,COf,R)
# ---- výroba ----
s=k('crusher_base'); casing(s,h=12,hole='z'); s.c(11,12,1,12,BK); [s.box(x,11,-8,2,4,16,AN) for x in(-8,6)]; [s.box(-6,11,z,12,3,2,SP) for z in(-8,6)]; s.box(-4,1,-8.4,8,3,1,BK)
s=k('crusher_roll')
for i,a in enumerate((0,45)): s.box(-2.2,5.8,-5.8+.03*i,4.4,4.4,11.6-.06*i,ANf,('z',a,(0,8,0)) if a else None)
for z in(-4.6,-1.4,1.8): s.box(-3.1,7.3,z,6.2,1.4,1.4,IRd); s.box(-.7,4.9,z+1.5,1.4,6.2,1.4,IRd)
for on in(0,1): s=k('press_base'+('_on' if on else '')); casing(s,hole='zy'); s.sym(3.4,-1,-3,1,2,6,AN); s.box(-4,-1,-4,8,1,1,AN); s.box(-4,-1,3,8,1,1,AN); s.box(-3,16,-3,6,1,6,COf)
s=k('press_head'); s.box(-2,0,-2,4,15,4,IRe); s.box(-3,0,-3,6,1.4,6,COf); s.box(-5,-3,-5,10,3,10,IRe); s.box(-4,-3.6,-4,8,.8,8,IRd)
for on in(0,1): s=k('mixer_base'+('_on' if on else '')); casing(s,hole='zy'); s.oct(-1.4,1.6,4,COf); s.oct(16,1.2,4,COf); s.oct(17,1.4,2.4,AS)
s=k('mixer_whisk'); s.box(-1,-7,-1,2,22,2,IRd); s.box(-3,-6,-3,6,1.2,6,IRe)
for a in(0,45):
    r=('y',a,(0,0,0)) if a else None; s.box(-4.6,-13,-.6,1.2,7,1.2,IR,r); s.box(3.4,-13,-.6,1.2,7,1.2,IR,r); s.box(-4.6,-13.6,-.6,9.2,1,1.2,IR,r); s.box(-.6,-13,-4.6,1.2,7,1.2,IR,r); s.box(-.6,-13,3.4,1.2,7,1.2,IR,r); s.box(-.6,-13.61,-4.6,1.2,1,9.2,IR,r)
for on in(0,1): s=k('assembler_base'+('_on' if on else '')); casing(s,f('dark_oak_planks'),BRe); s.box(-4,15,-4,8,1.4,8,COf); s.box(-1.5,16,3,3,8,3,AN); s.box(-4,4,-7.8,8,7,1,BK,north=lambda t,w,h,_,on=on:[rc(t,1,1+q*2,6-q,1,'#ffce5a' if on else '#6a5030') for q in range(3)])
s=k('assembler_arm'); s.box(-1.5,20,-5,3,2.6,7,SL_); s.box(-2,17,-6.4,4,5,3,AN); s.box(-1.6,14.6,-6,3.2,2.6,2.4,BR); s.sym(.4,13,-5.6,1,2,1.6,BR)
s=k('drill_base'); casing(s); disc(s,6,-9,2,ANf); s=k('drill_top')
for i,(r_,z) in enumerate(((5,-11),(4.2,-13),(3.2,-15),(2.2,-16),(1.2,-16))): 
    z0=(-11,-12.6,-14,-15.2,-16)[i]; dd=(2.4,2,1.8,1.4,1)[i]
    for a in(0,45): s.box(-r_,8-r_,z0+.02*(a>0),2*r_,2*r_,dd,IRe if i%2==0 else IRd,('z',a+(12 if a==0 else -12)*(i%2),(0,8,0)))
def bel(i,b,sd,q,t):
    if getattr(b[6],'belt',0) and sd=='up':
        h,w=t.shape[:2]
        for y in range(h):
            p=(y+q)%8
            for x in range(w):
                if p==7 : t[y,x,:3]*=.45
                if p==0 : t[y,x,:3]*=1.35
                if abs(abs(x-(w-1)/2)-.5-(p-2))<.6 and 2<=p<=5: t[y,x,:3]=(200,164,92)
    return t
for on in(0,1):
    s=k('conveyor'+('_on' if on else ''),None); BE=f('black_wool',mul='#c8c4bc'); BE.belt=1; s.box(-7,9.4,-8,14,3.4,16,BE); s.sym(6.2,8.6,-8,1.8,3.4,16,SLr); s.sym(5,0,-7,2,9,2,SL_); s.sym(5,0,5,2,9,2,SL_); s.box(-7,2,-6.6,14,1.4,1.4,SLr); s.box(-7,2,5.2,14,1.4,1.4,SLr); s.sym(7.6,9.4,-1,.8,2,2,AS); ANI[s.id]=(8 if on else 1,bel,1)
# ---- práce s věcmi ----
s=k('depo'); s.c(0,12,3,12,AN); s.c(3,8,7,8,SL_); s.c(10,14,1.6,14,AN); s.c(11.6,16,1.4,16,SP); s.c(12.4,12,.7,12,ANf)
s=k('kad'); s.c(0,12,2,12,AN); s.c(2,14,2,14,AD); [s.sym(6,2,-8,2,12,16,AN),s.box(-6,2,-8,12,12,2,AN),s.box(-6,2,6,12,12,2,AN)]; s.sym(6,13.9,-8.2,2.4,1.4,16.4,COf); s.box(-6,13.9,-8.2,12,1.4,2.2,COf); s.box(-6,13.9,6,12,1.4,2.2,COf); s.sym(8,6,-2,1,3,4,COf)
s=k('nasypka',(20,215,0)); s.box(-5,3,5,10,10,3,BRe); s.box(-6,2,0,12,12,5,CO); s.sym(6,1,-4,1.4,14,5,BRe); s.box(-6,13.6,-4,12,1.4,5,BRe); s.box(-6,1,-4,12,1.4,5,BRe); s.box(-6,2.4,-1,12,11.2,1.2,BK); [s.box(x,2.4,-3.4,2.6,8,.5,f('brown_wool')) for x in(-5.8,-2.8,.2,3.2)]
s=k('vetrak_base',(20,215,0)); s.box(-7,1,2,14,14,5,SPf); [s.box(x,0,z,2,16,2,AN) for x in(-8,6) for z in(-8,6)]; [(s.box(-6,y,z,12,2,2,AN),s.box(-8 if y else 6,y,-6,2,2,12,AN),s.box(-8 if not y else 6,y,-6,2,2,12,AN)) for y in(0,14) for z in(-8,6)]; s.sym(7,2,-6,.8,12,12,SPf); s.box(-6,.6,-6,12,.8,12,SPf); s.box(-6,14.6,-6,12,.8,12,SPf); [s.box(-6,y,-7.6,12,.8,.8,IRd) for y in(4,7.6,11.2)]; [s.box(x,2,-7.4,.8,12,.8,IRd) for x in(-3.6,2.8)]; s.box(-3,5,6.4,6,6,.9,BK)
s=k('vetrak_d'); rod(s,-4,8); [s.box(-5.6,6.9,-3.4,11.2,2.2,.8,CO,('z',a,(0,8,0)) if a else None) for a in(0,45,-45)]; s.box(-1.1,2.4,-3.42,2.2,11.2,.8,CO); disc(s,1.8,-4.4,2,BR)
s=k('vetrak',(20,215,0)); s.b=L[-3].b+L[-2].b
# ---- předměty: celý stroj i s díly do inventáře ----
B={q.id:q for q in L}
def full(id,*ps,g=None):
    s=k(id,g)
    for p in ps:
        n,dx,dy,dz=(p+(0,0,0))[:4] if isinstance(p,tuple) else (p,0,0,0)
        for b in B[n].b: r=b[7]; s.b.append((b[0]+dx,b[1]+dy,b[2]+dz,b[3],b[4],b[5],b[6],r and (r[0],r[1],(r[2][0]+dx,r[2][1]+dy,r[2][2]+dz)),b[8]))
full('motor','motor_base','motor_wheel',('motor_shaft',-4.4,9,0)); full('boiler','boiler_base','boiler_lid'); full('crusher','crusher_base',('crusher_roll',-3,5.4,0),('crusher_roll',3,5.4,0)); full('press','press_base',('press_head',0,-1,0),g=(16,215,0)); full('mixer','mixer_base','mixer_whisk',g=(16,215,0)); full('assembler','assembler_base','assembler_arm'); full('drill','drill_base','drill_top',g=(24,215,0))
IT=[]
def it(id,**a): q=It(id,K=1,disp=D(ITEM,**a)); q.maxs=1.5; IT.append(q); return q
for id,m,m2 in(('slitina',ANf,AS),('mosaz',BR,BRe)):
    q=it(id,gui=rs((30,225,0),.9)); q.box(-3,0,-6,6,2.6,12,m); q.box(-2.4,2.6,-5.4,4.8,1.6,10.8,m2)
q=it('bryle',gui=rs((10,200,0),.9),head=rs((0,180,0),1.0,(0,-6.2,-.2)))
q.box(-4.6,9.2,-5,9.2,1,1,LEATH:=f('brown_terracotta')); q.sym(4.2,9,-5,.8,2,10,LEATH); q.box(-4.6,9,4.4,9.2,2,.8,LEATH)
for x in(-2.2,2.2): q.oct(-6.4,2,1.9,BR,ax='z',cx=x,cy=10); q.oct(-6.7,1,1.4,f('light_blue_concrete',mul='#c8f0ff',glow=1),ax='z',cx=x,cy=10)
q.box(-.6,9.5,-6,1.2,1,1,BR); q.box(3.9,10.6,-5.8,1,1.6,1,COf)
for s in L:
    fr,fx,ft=ANI.get(s.id,(1,None,2)); s.write(sub='kin',items=True,frames=fr,fx=fx,ft=ft)
    if s.id.startswith('conveyor') and fr==1:                    # stojící pás má stejný vzor
        s.write(sub='kin',items=True,frames=2,fx=lambda i,b,sd,q,t:bel(i,b,sd,0,t),ft=100)
for q in IT: q.write(sub='kin')
print(len(L),'modelů',max((len(s.b),s.id) for s in L))
if len(_v)>2:
    import view2; from PIL import ImageDraw
    ids='shaft shaft_core ozub_male ozub_velke klika vodni_kolo vetrnik motor boiler battery solar crusher press mixer assembler drill conveyor depo kad nasypka vetrak slitina mosaz bryle'.split(); S=200; C=8; o=Image.new('RGB',(C*S,-(-len(ids)//C)*S))
    for i,q in enumerate(ids): o.paste(view2.gui('squarestar:item/kin/'+q,S,(58,56,70)).convert('RGB'),(i%C*S,i//C*S)); ImageDraw.Draw(o).text((i%C*S+4,i//C*S+S-12),q,fill=(255,230,120))
    o.save(_v[2])
