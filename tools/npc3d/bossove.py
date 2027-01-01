# Bossové s kostrou: Ledový král, Ledový strážný, Mutant, Obří mutant, Strážce kolosu + reaktorová bomba, rampouch, balvan.
# Postava se kreslí celá v jednotkách 1/32 bloku (nohy y=0, čelo -z, pravá ruka +x). Z kostí vzniknou modely, z animací soubor kostry.txt pro server.
import sys; sys.path.insert(0,'/tmp/npc3d')
import items3d as I
from items3d import *
import random
OUT=sys.argv[1] if len(sys.argv)>1 and sys.argv[1].endswith('.txt') else '/home/claude/squarestar-/src/main/resources/kostry.txt'
B=[]; ANIM={}; ARMY={}
def crack(col,n=3,seed=1,dark=None):
    def f(t,w,h,sd):
        if w<6 or h<6: return
        r=random.Random(seed*99+w*7+h)
        for _ in range(n if w*h>150 else max(1,n-1)):
            x,y=r.randrange(w),r.randrange(h)
            for k in range(r.randrange(4,9)):
                put(t,x,y,col)
                if dark: put(t,x+1,y,dark)
                x+=r.choice((-1,0,1)); y+=r.choice((0,1,1))
    return f
def frost(t,w,h,sd):   # jinovatka nahoře, lomy uvnitř ledu
    r=random.Random(w*31+h)
    if sd in('north','south','east','west') and h>5:
        for x in range(w):
            for y in range(r.randrange(1,3)): put(t,x,y,'#f4fdff')
    if w>4 and h>6:
        for k in range(max(1,w*h//70)):
            x,y=r.randrange(w),r.randrange(h)
            for q in range(r.randrange(3,6)):
                if 0<=x+q<w and 0<=y-q<h: t[y-q,x+q,:3]=t[y-q,x+q,:3]*.45+np.array([255,255,255])*.55
def moss(t,w,h,sd):
    r=random.Random(w*17+h*3)
    for x in range(w):
        k=r.randrange(0,max(2,min(6,h//3+1))) if sd in('north','south','east','west') else (h if sd=='up' else 0)
        for y in range(k):
            if r.random()<.85: put(t,x,y,r.choice(('#4f7a34','#5f8f3c','#456b2e','#78a848')))
    for k in range(w*h//60):
        x,y=r.randrange(w),r.randrange(h); t[y,x,:3]*=.72
        if x+1<w: t[y,x+1,:3]*=.8
def snow(t,w,h,sd):    # vločky na plášti, lem dole
    if sd not in('north','south') or w<10: return
    for cx in range(5,w-3,10):
        for cy in range(6+(cx//10%2)*5,h-5,11):
            for d in range(-2,3): put(t,cx+d,cy,'#9fd6f4'); put(t,cx,cy+d,'#9fd6f4')
            put(t,cx,cy,'#ffffff')
    for x in range(w):
        put(t,x,h-1,'#dff4ff'); put(t,x,h-2,'#8fbfe6' if x%3 else '#dff4ff')
def skinspots(t,w,h,sd):
    r=random.Random(w*13+h*5)
    for k in range(max(1,w*h//26)):
        x,y=r.randrange(w),r.randrange(h); c=r.choice(('#1e3b22','#5c8a3c','#2a5230','#86b04a')); put(t,x,y,c)
        if r.random()<.5: put(t,x+1,y,c)
ICE=Mat('#74c4ee','metal',1.1,deco=frost); ICE2=Mat('#3f8fd0','metal',1.2,deco=frost); DEEP=Mat('#25508f','metal',1.1); ARM=Mat('#2c3a66','metal',1.25); AR2=Mat('#1f2848','metal',1.1); SIL=M('#c9dcec',1.1); FURW=Mat('#eaf4fc','fur',.8); CAPE=Mat('#1c3a78','cloth',1.1,deco=snow); CAP2=Mat('#142a5a','cloth',1); FACE=Mat('#5f8fbf','cloth',1.1); GL=G('#8ff2ff'); GL2=G('#e6fdff'); BL=Mat('#0d1530'); SPK=Mat('#bfeaff','metal',1.1,deco=frost)
class Kost:
    """jedna kost: kreslí se v souřadnicích celé postavy, uloží se vůči kloubu"""
    def __init__(s,mob,name,parent,pv):
        s.mob,s.name,s.parent,s.pv=mob,name,parent,pv; s.it=It(f'b_{mob}_{name}'.lower(),K=.5,disp={**ITEM}); s.it.oy=16; B.append(s)
    def box(s,x,y,z,w,h,d,m,rot=None,**a): s.it.box(x,y,z,w,h,d,m,rot,**a); return s
    def sym(s,*a,**k): s.it.sym(*a,**k); return s
    def c(s,x,y,z,w,h,d,m,rot=None,**a): return s.box(x-w/2,y,z-d/2,w,h,d,m,rot,**a)
    def hrot(s,x,y,z,l,w,m,ax='z',an=0,tip=None,up=1):
        """ledový hrot: tři zužující se kvádry podél osy y, nakloněné kolem paty"""
        r=(ax,an,(x,y,z)) if an else None; q=(w,w*.68,w*.36); hh=(l*.42,l*.34,l*.26); yy=y
        for k in range(3):
            s.c(x,yy if up>0 else yy-hh[k],z,q[k],hh[k],q[k],(tip or m) if k==2 else m,r); yy+=hh[k]*up
        return s
    def done(s):
        px,py,pz=s.pv; s.it.b=[(x-px,y-py,z-pz,w,h,d,m,(r[0],r[1],(r[2][0]-px,r[2][1]-py,r[2][2]-pz)) if r else None,a) for x,y,z,w,h,d,m,r,a in s.it.b]
K=Kost
# ============ LEDOVÝ KRÁL (výška ~92 jednotek) ============
k=K('kral','pas','-',(0,30,0)); k.c(0,27,0,17,7,11,AR2); k.c(0,30.5,0,18.4,3,12.4,SIL); k.box(-3.4,28.4,-7.6,6.8,6.8,1.6,SIL); k.box(-2,29.8,-8.2,4,4,1.2,GL)
k.box(-5,11,-7.2,10,17,1.6,CAPE,('x',-6,(0,28,-7))); k.sym(5.4,13,-6.4,4.6,15,1.6,ARM,('z',-7,(6,28,-6))); k.sym(8.4,14,-4.6,1.8,14,9.6,ARM,('z',9,(9,28,0))); k.box(-7,10,5.4,14,18,1.4,CAP2,('x',6,(0,28,6)))
for x in(-5.6,5.6): k.hrot(x,13.4,-7.4,7,2.4,SPK,up=-1)
for sd,x in(('P',1),('L',-1)):
    k=K('kral','noha'+sd,'-',(x*5,28,0)); k.c(x*5,14,0,8,15,8.6,AR2); k.c(x*5,12,-.6,9.4,6,10,SIL); k.hrot(x*5,16,-5.4,7,3,SPK,'x',38)
    k=K('kral','holen'+sd,'noha'+sd,(x*5,14,0)); k.c(x*5,2,0,8.6,12,9.2,ARM); k.c(x*5,0,-2,9.8,4.4,14.4,SIL); k.box(x*5-1.2,4,-5.4,2.4,8,1.2,GL); k.sym(0,0,0,0.01,.01,.01,AR2)
    for q in(-3,0,3): k.c(x*5+q,0,-9.8,2,3,4,SPK)
    k.hrot(x*5+x*4.6,8,1,8,2.6,SPK,'z',-28*x)
k=K('kral','trup','pas',(0,32,0)); k.c(0,33,0,18,8,11,ARM); k.c(0,40,0,24,15,14,ARM); k.c(0,54,0,20,3,12,AR2); k.sym(2.6,41,-8.6,9,11,2.4,SIL,('y',-9,(3,41,-7))); k.sym(1.6,34,-6.6,6,5.6,1.4,SIL)
k.box(-3,40,-8.8,6,10,2.4,BL); k.box(-2,41,-9.6,4,8,1.6,GL); k.box(-1,39,-9.3,2,12,1.2,GL2)
k.sym(7,51,-9.4,7,5,18,FURW,('z',-10,(7,53,0))); k.c(0,53,7,20,6,6,FURW); k.sym(1,52,-10,8,4.4,5,FURW,('z',12,(1,54,-8))); k.box(-2.4,51,-11,4.8,4.8,2,SIL); k.box(-1.4,52,-11.6,2.8,2.8,1.2,GL)
for x,y,l,a in((-7,48,17,24),(0,50,21,0),(7,48,17,-24)): k.hrot(x,y,7,l,4,ICE,'z',a,SPK)
k=K('kral','hlava','trup',(0,56,0)); k.c(0,55,0,8,4,8,AR2); k.c(0,57,-.6,15,15,14.4,FACE); k.box(-7.9,67,-8.4,15.8,3.6,3,FACE); k.sym(1.6,62.6,-8.3,4.6,3,1,BL); k.sym(2.2,63,-8.9,3.2,1.8,1,GL); k.box(-1.3,59.6,-9.6,2.6,5,2,FACE); k.sym(1.2,66.2,-9.2,6,1.8,2,FURW,('z',16,(1.2,66,-9)))
k.c(0,58.4,2.6,16.4,12,9.6,FURW); k.sym(7,50,-2,2.4,12,7,FURW)
k.c(0,70,-.4,17.6,4,16.6,SIL); k.c(0,72.4,-.4,18.4,1.6,17.4,DEEP); k.box(-2.2,70,-10,4.4,5,1.8,DEEP); k.box(-1.3,71,-10.8,2.6,3,1.2,GL)
for x,z,l,w,ax,a in((0,-8.4,20,4.6,'x',-8),(-7,-7.4,12,3.6,'z',12),(7,-7.4,15,3.6,'z',-12),(-8.4,0,15,3.6,'z',17),(8.4,0,11,3.6,'z',-17),(-6,7.4,10,3.4,'x',14),(6,7.4,12,3.4,'x',14),(0,8,14,3.6,'x',12)): k.hrot(x,73.6,z,l,w,ICE,ax,a,GL2)
k=K('kral','vousy','hlava',(0,60,-4)); k.box(-7,54,-9.8,14,5,5,FURW); k.box(-3,58.6,-9.9,6,1.2,1,BL)
for x,l,w in((-5.6,7,2.8),(-2.9,11,3),(0,15,3.6),(2.9,10,3),(5.6,8,2.8)): k.hrot(x,55,-7.6,l,w,SPK,up=-1)
k=K('kral','plast','trup',(0,53,8)); k.box(-13,29,8,26,25,1.8,CAPE); k.box(-11.6,30,7.4,23.2,23,.8,CAP2); k.sym(8,50,6,5,5,4,FURW)
k=K('kral','plast2','plast',(0,30,9)); k.box(-14,4,8.1,28,26.4,1.6,CAPE); k.box(-12.6,5,7.5,25.2,25,.8,CAP2); k.sym(12.4,2,7.8,1.6,8,1.8,CAP2,('z',-6,(13,8,8)))
for sd,x in(('P',1),('L',-1)):
    k=K('kral','ruka'+sd,'trup',(x*14,50,0)); k.c(x*15.6,38,0,8,14,8.4,AR2); k.c(x*15.6,46,0,13,9,13,ARM); k.c(x*16,54,0,10.6,2.4,11,SIL); k.c(x*16,45,0,14,2,14,SIL)
    for px,pz,l,a in((14,-3,14,-8),(18,0,20,-22),(20,3,13,-38),(15.6,4.4,12,-12)): k.hrot(x*px,55,pz,l,4,ICE,'z',a*x,SPK)
    k=K('kral','predlokti'+sd,'ruka'+sd,(x*15.6,39,0)); k.c(x*15.6,27,0,9.6,11,10,ARM); k.c(x*15.6,35,0,11,3,11.4,SIL); k.c(x*15.6,26,0,11,2,11.4,SIL); k.box(x*15.6-1,28,-5.9,2,6.6,1.2,GL); k.c(x*15.6,20,-.4,8,6.6,8.6,FACE); k.c(x*15.6,24.6,0,8.6,2,9,AR2)
    for q in(-2.6,0,2.6): k.c(x*15.6+q,19,-3.6,2.2,3,3,AR2)
    k.hrot(x*20.6,30,0,11,3.4,ICE,'z',-34*x,SPK)
k=K('kral','mec','predloktiP',(15.6,22,-2)); k.it.b+=[(14.2,20.8,-9,2.8,2.8,18,Mat('#4a2f5f','cloth'),None,{}),(13.2,19.8,8,4.8,4.8,4,SIL,None,{}),(14.2,20.8,11.4,2.8,2.8,2,GL,None,{}),(7.6,20.4,-12,16,3.6,4,SIL,None,{}),(12.8,19.4,-13.4,5.6,5.6,5.6,DEEP,None,{}),(14.2,20.8,-14.6,2.8,2.8,1.6,GL,None,{})]
k.it.b+=[(11.6,20.6,-30,8,3.2,18,ICE,None,{}),(12.2,20.8,-40,6.8,2.8,10.4,ICE,None,{}),(13.2,21,-46,4.8,2.4,6.4,SPK,None,{}),(14.7,21,-49,1.8,2.4,3.6,SPK,None,{}),(14.9,19.9,-42,1.4,4.6,28,GL,None,{})]
k.box(18.6,20.9,-26,5,2.6,5,ICE2,('y',-38,(19,22,-24))); k.box(7.6,20.9,-33,5,2.6,5,ICE2,('y',38,(12,22,-31))); k.box(18,20.9,-37,4,2.4,4,SPK,('y',-38,(18,22,-35)))
# ============ LEDOVÝ STRÁŽNÝ (výška ~64) ============
k=K('ledovak','trup','-',(0,24,0)); k.c(0,22,0,13,6,8.6,AR2); k.c(0,26,0,15,15,10,ARM); k.c(0,23,0,14,2,9.6,SIL); k.sym(1,30,-6,6,9,1.6,SIL); k.box(-1.4,29,-6.4,2.8,8,1.4,GL); k.c(0,40,0,15,3.6,11,FURW); k.box(-4,12,-5,8,11,1.2,CAPE); k.box(-5,12,4,10,28,1.2,CAPE); k.sym(4.6,15,-4.4,4,8,1.2,ARM,('z',-8,(5,23,-4)))
for sd,x in(('P',1),('L',-1)): k=K('ledovak','noha'+sd,'-',(x*3.6,23,0)); k.c(x*3.6,3,0,6.4,20,6.8,AR2); k.c(x*3.6,2,0,7.4,8,7.8,ARM); k.c(x*3.6,0,-1.4,7.6,3.4,10.6,SIL); k.c(x*3.6,11,-.6,7.4,4,8,SIL); k.hrot(x*3.6,13,-4.2,5,2.2,SPK,'x',36)
k=K('ledovak','hlava','trup',(0,43,0)); k.c(0,43,0,12,12,12,FACE); k.c(0,51,0,14,5,14,ARM); k.c(0,49.6,0,14.8,1.8,14.8,SIL); k.sym(5.4,43,-7.2,1.8,9,13,ARM); k.box(-6.4,43,5.4,12.8,9,1.8,ARM); k.box(-1.1,45,-7.6,2.2,8,1.6,SIL); k.sym(1.6,46.4,-6.5,3.4,2,1,BL); k.sym(2,46.6,-6.9,2.4,1.4,.8,GL); k.box(-4,43,-6.6,8,2.4,1,FURW)
for x,l,a in((-3.4,8,10),(0,13,0),(3.4,9,-10)): k.hrot(x,55.4,0,l,3,ICE,'z',a,SPK)
for sd,x in(('P',1),('L',-1)):
    k=K('ledovak','ruka'+sd,'trup',(x*9,38,0)); k.c(x*10.4,22,0,6,17,6.6,AR2); k.c(x*10.4,23,0,7.4,8,8,ARM); k.c(x*10.6,35,0,9.4,6,9.6,SIL); k.hrot(x*11,40.6,0,10,3.4,ICE,'z',-18*x,SPK); k.c(x*10.4,20,0,5.6,3,6,FACE)
k=K('ledovak','kopi','rukaP',(10.4,21,0)); k.it.b+=[(9.6,20.2,-26,1.8,1.8,44,Mat('#5a7088','wood'),None,{}),(8.6,19.2,-28,3.8,3.8,3.4,SIL,None,{}),(8.8,20,-36,3.4,2.4,8.4,ICE,None,{}),(9.5,20.2,-42,2,2,6.4,SPK,None,{}),(10,19.3,-38,1,3.8,10,GL,None,{})]; k.sym(0,20,0,.01,.01,.01,SIL); k.box(6.4,20.1,-31,2.6,2.2,5,ICE2,('y',-30,(9,21,-28))); k.box(11.8,20.1,-31,2.6,2.2,5,ICE2,('y',30,(12,21,-28)))
k=K('ledovak','stit','rukaL',(-10.4,26,0)); k.it.b+=[(-16,16,-8,2.4,20,16,ICE2,None,{}),(-15.6,12.6,-5,2,4,10,ICE2,None,{}),(-17,24,-3,2,6,6,SIL,None,{}),(-17.6,25.6,-1.4,1.4,2.8,2.8,GL,None,{})]; k.box(-16.6,35,-8.6,3.4,2.6,17.2,SIL)
# ============ MUTANT – skákavý reaktorový skřet (výška ~46) ============
SKN=Mat('#3f7a3c','fur',1.1,deco=skinspots); SK2=Mat('#2c5630','fur',1.1,deco=skinspots); BEL=Mat('#a9b86a','skin',1); TOX=G('#9dff3a'); TO2=G('#e6ffb0'); PINK=Mat('#8a2c4a','skin',1); TOOTH=Mat('#efe6c4','cloth',.8); RUST=M('#8a4a2a',1.2); YEL=Mat('#e8b820','metal',1)
def haz(t,w,h,sd):
    if sd in('north','south','east','west'):
        for y in range(h):
            for x in range(w):
                if (x+y)%6<3: t[y,x,:3]=hx('#22201c')
HAZ=Mat('#f0c020','metal',1,deco=haz)
k=K('skret','telo','-',(0,15,2)); k.c(0,10,1,17,13,19,SKN); k.c(0,8.6,0,13,3,15,BEL); k.c(0,21,2,13,4,14,SK2); k.sym(5,17,-3,5,6,6,SK2)
k.box(-4,20,3,8,9,8,RUST); k.box(-4.6,27,2.4,9.2,2,9.2,HAZ); k.box(-4.6,20,2.4,9.2,2,9.2,HAZ); k.sym(2.8,22.4,5,1.6,4.2,4,TOX); k.box(-2,22.4,10.4,4,4.2,1,TOX); k.box(-1,29,6,2,3,2,DK); k.box(-.8,31.6,6.2,1.6,2,1.6,TO2)
for x,y,z,q in((7.4,14,4,3.4),(-9.6,17,0,3),(6.6,19,8,2.6),(-8.8,12,7,3.6)): k.box(x,y,z,q,q,q,TOX)
k=K('skret','hlava','telo',(0,20,-7)); k.c(0,18,-13,18,13,14,SKN); k.c(0,30,-12,14,2.4,11,SK2); k.sym(3.4,23.6,-20.8,5,5,1.6,BL); k.sym(4.2,24.4,-21.3,3.4,3.4,1,TOX); k.sym(5.2,25.2,-21.6,1.2,1.6,.6,BL); k.box(-1.8,28.4,-20.9,3.6,3.2,1.6,BL); k.box(-1.1,29,-21.4,2.2,2,1,TOX); k.c(0,16.8,-13.6,15,2,12,PINK)
k.sym(7.6,28,-12,3,9,3,SK2,('z',-28,(8.6,28,-10))); k.sym(7.9,35.6,-11.6,2.2,4,2.2,TOX,('z',-28,(8.6,28,-10)))
for x in(-6.4,-3,.4,3.9): k.box(x,15.2,-19.9,2.4,3.4,2,TOOTH)
k=K('skret','celist','hlava',(0,18,-7.6)); k.c(0,12.6,-13,16,4.6,13,SK2); k.c(0,16.6,-13,13,1,11,PINK); k.box(-3,17,-19,6,1,8,Mat('#c84a6a','skin'))
for x in(-7,-3.9,1.5,4.7): k.box(x,16.6,-19.4,2.2,3.4,2,TOOTH)
for sd,x in(('P',1),('L',-1)):
    for n,z in(('predni',-5),('zadni',8)):
        k=K('skret',n+sd,'-',(x*6.6,11,z)); k.c(x*7.6,3,z,6.4,9.4,6.6,SK2); k.c(x*7.6,0,z-1,7.6,3.6,8.6,SKN); [k.box(x*7.6+q-.9,0,z-7,1.8,2,2.4,TOOTH) for q in(-2.4,0,2.4)]; k.c(x*9.4,6,z,3.4,3.6,3.6,TOX)
# ============ OBŘÍ MUTANT – reaktorový behemot (výška ~92) ============
k=K('obr','trup','-',(0,32,4)); k.c(0,25,4,20,11,16,SK2); k.c(0,34,0,32,22,24,SKN); k.c(0,55,2,26,5,18,SK2); k.c(0,35,-10,22,16,7,BEL); k.sym(1.4,39,-14.8,7.6,9,2,SKN,('z',5,(2,42,-14))); k.box(-1.2,33,-14.4,2.4,17,1.4,TOX); k.sym(2,35.4,-14,7,1.6,1,TOX)
k.box(-11,36,11,22,24,12,RUST); k.box(-12,57,10,24,3,14,HAZ); k.box(-12,35,10,24,3,14,HAZ); k.box(-7,40,22.4,14,14,2,BL); k.box(-5.4,41.6,23.4,10.8,10.8,1.8,TOX); k.box(-1.2,40,24,2.4,14,1.8,RUST); k.box(-7,45.8,24,14,2.4,1.8,RUST); k.sym(6,60,13,4.4,14,4.4,RUST); k.sym(5.2,72,12.2,6,3,6,DK); k.sym(6.8,74.6,13.8,2.8,1.4,2.8,TOX)
k.sym(10.6,30,9,3,24,3,DK); k.sym(13,46,-13,3.6,3.6,3.6,TOX); k.sym(11,29,-9,3,3,3,TOX); k.sym(9,24,-6,4.4,7,5,HAZ)
k=K('obr','hlava','trup',(0,52,-10)); k.c(0,47,-17,20,16,16,SKN); k.c(0,62,-16,15,3.6,12,SK2); k.sym(3,54,-26,6,5.4,1.8,BL); k.sym(4,55,-26.7,4,3.2,1.2,TOX); k.box(-2.4,59,-26.2,4.8,4,1.8,BL); k.box(-1.5,59.8,-26.8,3,2.4,1.2,TOX); k.sym(1.6,58.6,-26.8,8,2.4,2.6,SK2,('z',-16,(2,59,-26))); k.c(0,45.4,-18,17,2,14,PINK)
k.sym(8,59,-18,5,8,5,SK2,('z',-36,(9,60,-16))); k.sym(8.6,66,-17.6,3.8,8,3.8,TOOTH,('z',-36,(9,60,-16))); k.sym(9.4,73,-17,2.2,5,2.2,TOX,('z',-36,(9,60,-16)))
for x in(-8,-4.6,2,5.4): k.box(x,42.4,-25.4,2.8,5,2.6,TOOTH)
k=K('obr','celist','hlava',(0,48,-11)); k.c(0,39,-18,19,6.6,16,SK2); k.c(0,45.2,-18,15,1,13,PINK); k.sym(6,43,-26.4,3.4,9,3.4,TOOTH); k.box(-2,40,-26.8,4,3,1.4,TOX)
for x in(-4.4,-1.2,2): k.box(x,45,-25.4,2.4,3.4,2,TOOTH)
for sd,x in(('P',1),('L',-1)):
    k=K('obr','ruka'+sd,'trup',(x*18,52,-2)); k.c(x*21,30,-2,12,20,12.6,SK2); k.c(x*21,43,-2,18,15,19,SKN); k.c(x*23,50,-2,10,10,12,SK2); [k.c(x*(20+q*2.6),57.6,z,4,5,4,TOX) for q,z in((0,-6),(1.4,1))]; k.c(x*21,38,-2,14.6,3.4,15,HAZ)
    k=K('obr','predlokti'+sd,'ruka'+sd,(x*21,31,-2)); k.c(x*21,10,-3,15,20,16,SKN); k.c(x*21,26,-2.4,13,5,13.6,SK2); k.c(x*21,2,-4,18,11,19,SK2); k.box(x*21-1.4,13,-11.8,2.8,13,1.4,TOX); k.c(x*28.6,16,-2,1.8,9,6,TOX)
    for q in(-6,0,6): k.c(x*21+q,0,-13.4,5,7,5,SKN); k.c(x*21+q,.6,-16.6,2.6,3,3,TOOTH)
    k=K('obr','noha'+sd,'-',(x*8.6,27,6)); k.c(x*9,8,6,12,19,13,SK2); k.c(x*9,0,4,14.4,9,18,SKN); [k.c(x*9+q,0,-6.4,3,3.6,4,TOOTH) for q in(-4.6,0,4.6)]; k.c(x*9,12,-.8,9,7,2.4,HAZ)
# ============ STRÁŽCE KOLOSU – kamenný obr (výška ~86) ============
ST=Mat('#8d918a','cloth',1.25,deco=moss); S2=Mat('#6a6f6b','cloth',1.2,deco=moss); S3=Mat('#a5a79c','cloth',1.1); RUN=G('#ffb13a'); RU2=G('#ffe7a0'); BARK=Mat('#6a4a2c','wood'); LEAF=Mat('#4f8a34','plain',1.3)
k=K('strazce','trup','-',(0,30,0)); k.c(0,26,0,20,9,15,S2); k.c(0,35,0,34,22,22,ST); k.c(0,56,0,26,5,17,S2); k.sym(3,38,-12.6,11,14,2.4,S3); k.box(-3.6,37,-12.8,7.2,15,2.4,BL); k.box(-2.4,42,-13.6,4.8,5,1.6,RU2); k.box(-1.2,38,-13.4,2.4,13,1.4,RUN); k.sym(5,47,-13.4,7,1.6,1.2,RUN); k.sym(5,41,-13.4,1.6,7,1.2,RUN); k.sym(6.6,41,-13.4,4,1.6,1.2,RUN); k.c(0,31,0,22,3.4,17,S3); k.box(-7,38,10.4,14,15,2.4,S2); k.box(-3,41,12,6,9,1.4,RUN)
k=K('strazce','hlava','trup',(0,57,-4)); k.c(0,55,-7,18,17,16,ST); k.c(0,71,-7,20,4.4,18,S2); k.box(-10,66,-17,20,4,4,S2); k.sym(2.4,62.4,-15.8,5.4,3,1.4,BL); k.sym(3.2,62.8,-16.4,3.8,2,1,RUN); k.box(-2,57.6,-17.4,4,8,3,S3); k.box(-6,57,-15.7,12,2,1.2,BL); k.sym(8.6,58,-10,2.4,8,6,S3); k.sym(9.4,74,-8,4,8,4,S2,('z',-20,(10,74,-6))); k.box(-1.4,71,-16.8,2.8,4,1.4,RUN)
k=K('strazce','celist','hlava',(0,58,-4)); k.c(0,51,-8,16,6,15,S2); k.sym(3,49,-15,3,4,2,LEAF); k.box(-2,47,-15,4,5,2,LEAF)
for sd,x in(('P',1),('L',-1)):
    k=K('strazce','ruka'+sd,'trup',(x*19,52,0)); k.c(x*22.6,34,0,11,16,12,S2); k.c(x*22.6,46,0,18,14,19,ST); k.c(x*23,59,0,13,3,14,S3); k.box(x*22.6-5,50,-10.4,10,1.6,1.2,RUN)
    if x<0: k.c(-22,60,1,4,13,4,BARK); k.c(-22,70,1,15,7,15,LEAF); k.c(-22,76,1,10,5,10,LEAF); k.c(-27,67,5,7,6,7,LEAF)
    else: [k.hrot(22.6+a,60,b,c,5,S2,'z',-10) for a,b,c in((-3,-3,12),(4,2,16),(-1,5,9))]
    k=K('strazce','predlokti'+sd,'ruka'+sd,(x*22.6,35,0)); k.c(x*22.6,17,0,15,17,16,ST); k.c(x*22.6,32,0,13,4,14,S2); k.c(x*22.6,4,-1,19,14,20,S2); k.c(x*22.6,17,0,17,2.6,18,S3); k.box(x*22.6-1,20,-8.8,2,11,1.4,RUN); k.box(x*22.6-5,23,-8.8,10,2,1.4,RUN)
    for q in(-6.4,0,6.4): k.c(x*22.6+q,3,-11,5.4,9,4,S3)
    k=K('strazce','noha'+sd,'-',(x*8,28,0)); k.c(x*8.4,10,0,12,18,13,S2); k.c(x*8.4,0,-1,15.4,12,18,ST); k.c(x*8.4,11,0,16,2.4,17,S3); k.box(x*8.4-3,3,-10.6,6,1.8,1.2,RUN)
# ============ REAKTOROVÁ BOMBA v chrámu (3 bloky = 96 jednotek při měřítku 2 -> 48) ============
BR=Mat('#b83226','metal',1.2,deco=crack('#5a1410',2,3)); BD=Mat('#7e1f1a','metal',1.2)
def sig(t,w,h,sd):   # trojlístek (radiace) kreslený po pixelech
    cx,cy=(w-1)/2,(h-1)/2
    for y in range(h):
        for x in range(w):
            r=math.hypot(x-cx,y-cy); a=(math.degrees(math.atan2(y-cy,x-cx))+390)%120
            if r<min(w,h)*.47: t[y,x,:3]=hx('#f2c81e')
            if r<min(w,h)*.1 or min(w,h)*.17<r<min(w,h)*.41 and a<60: t[y,x,:3]=hx('#1c1a18')
k=K('bomba','telo','-',(0,24,0)); k.c(0,3,0,40,42,40,BR); k.c(0,0,0,44,5,44,IRON); k.c(0,42,0,44,4,44,IRON); k.c(0,21,0,42,8,42,DK)
for x in(-1,1):
    for z in(-1,1): k.c(x*19.6,4,z*19.6,6,39,6,IRON); k.c(x*19.6,22,z*19.6,7,6,7,HAZ); k.c(x*17,46,z*17,5,2,5,STEEL)
k.box(-8,17,-22.4,16,16,2,DK); k.box(-8,17,20.4,16,16,2,DK); k.box(-22.4,17,-8,2,16,16,DK); k.box(20.4,17,-8,2,16,16,DK)
SG=Mat('#f2c81e','plain',.3); k.box(-7,18,-23,14,14,1,SG,north=sig); k.box(-7,18,22,14,14,1,SG,south=sig); k.box(-23,18,-7,1,14,14,SG,west=sig); k.box(22,18,-7,1,14,14,SG,east=sig)
k.sym(9.4,5,-20.8,4,15,1.4,BD); k.sym(9.4,34,-20.8,4,7,1.4,BD)
for a,b in((-13,-20.6),(11,-20.6),(-13,19.4),(11,19.4)): k.box(a,8,b,2,9,1.2,TOX)
k=K('bomba','viko','telo',(0,46,0)); k.c(0,46,0,26,3,26,HAZ); k.c(0,48.6,0,20,3,20,STEEL); k.c(0,50,0,13,5,13,G('#9dff3a')); k.c(0,54.6,0,15,2,15,IRON); [k.c(x*6.4,49,z*6.4,2.6,6.6,2.6,IRON) for x in(-1,1) for z in(-1,1)]
k=K('bomba','zapal','viko',(0,56,0)); k.c(0,56,0,5,3,5,IRON); k.c(0,59,0,2.4,5,2.4,Mat('#3a3630','cloth'),('z',10,(0,59,0))); k.c(-1,63,0,3.4,3.4,3.4,G('#ffb53a'),('z',10,(0,59,0)))
# drobnosti: házená bomba, rampouch, balvan
k=K('minibomba','telo','-',(0,8,0)); k.it.b=[]; k.c(0,2,0,11,12,11,BR); k.c(0,1,0,12.4,2.4,12.4,IRON); k.c(0,12.6,0,12.4,2.4,12.4,IRON); k.c(0,6.4,0,12,3.6,12,HAZ); k.c(0,15,0,5,2.4,5,TOX); k.c(0,17,0,1.8,4,1.8,DK); k.c(0,20.4,0,2.8,2.8,2.8,G('#ffb53a'))
k=K('rampouch','telo','-',(0,24,0)); k.c(0,38,0,16,7,16,FURW); k.c(0,26,0,13,13,13,ICE); k.c(0,14,0,9.4,13,9.4,ICE); k.c(0,5,0,5.8,10,5.8,SPK); k.c(0,0,0,2.6,6,2.6,GL2); [k.hrot(x,40,z,l,5,ICE,up=-1) for x,z,l in((-7,-3,20),(6,5,24),(4,-7,16),(-4,7,18))]
k=K('balvan','telo','-',(0,14,0)); k.c(0,2,0,22,22,22,ST,('y',12,(0,0,0))); k.c(0,5,0,26,15,17,S2,('y',-20,(0,0,0))); k.c(0,0,0,15,28,16,S3,('y',34,(0,0,0))); k.box(-4,8,-13.4,8,2.4,2,RUN); k.box(-1.2,5,-13.4,2.4,9,2,RUN)

# ledový hrot ze země, srdce zimy (krystal, který krále chrání)
k=K('hrot','telo','-',(0,24,0)); [k.hrot(x,0,z,l,w,ICE,ax,an,GL2) for x,z,l,w,ax,an in((0,0,46,11,'x',0),(-5,3,28,7,'z',16),(6,-2,32,7.4,'z',-14),(1,6,22,6,'x',18),(-2,-6,24,6.4,'x',-16))]; k.c(0,0,0,20,3,20,FURW)
k=K('srdce','telo','-',(0,24,0)); k.c(0,10,0,11,28,11,G('#7fe6ff',235),('y',45,(0,0,0))); k.c(0,5,0,7,38,7,G('#b9f4ff',240),('y',45,(0,0,0))); k.c(0,0,0,3.4,48,3.4,GL2,('y',45,(0,0,0))); k.c(0,13,0,14,3,14,SIL); k.c(0,32,0,14,3,14,SIL); [k.hrot(x*9,18,z*9,16,4,ICE,'z',-20*x,SPK) for x in(-1,1) for z in(-1,1)]
# ============ STRÁŽCI OSTATNÍCH STAVEB (lidské postavy ~60 jednotek, každá svoje) ============
def hv(seed=3,c='#ffffff',n=40):      # hvězdičky / tečky na látce
    def f(t,w,h,sd):
        r=random.Random(w*7+h+seed)
        for _ in range(max(1,w*h//n)): put(t,r.randrange(w),r.randrange(h),c)
    return f
def obvaz(t,w,h,sd):   # pruhy obinadla
    r=random.Random(w*3+h)
    for y in range(h):
        k=(y+ (w//3 if sd in('east','west') else 0))%4
        if k==3: t[y,:,:3]*=.66
        elif k==0: t[y,:,:3]=np.minimum(255,t[y,:,:3]*1.08)
    for _ in range(w*h//70): t[r.randrange(h),r.randrange(w),:3]=hx('#6a5a3a')
def lamely(t,w,h,sd):  # samurajské destičky
    for y in range(h):
        for x in range(w):
            if y%4==3: t[y,x,:3]*=.5
            elif x%3==2: t[y,x,:3]*=.8
def kura(t,w,h,sd):
    for x in range(w):
        if x%4==1:
            for y in range(h):
                if (y*3+x)%11: t[y,x,:3]*=.6
def roztrh(t,w,h,sd):  # roztřepený spodní okraj
    if sd in('up','down'): return
    r=random.Random(w+h*5)
    for x in range(w):
        for y in range(h-r.randrange(0,max(2,min(7,h//3))),h): t[y,x,3]=0
def clovek(mob,leg,body,arm,skin,sh=8,arms=6,wid=13,hands=None,boots=None,head=True):
    """základ postavy: vrací kosti, na které se přidává výbava"""
    R={}; k=R['trup']=K(mob,'trup','-',(0,23,0)); k.c(0,22,0,wid-.6,5,8,leg); k.c(0,26,0,wid,15,8.6,body)
    k=R['hlava']=K(mob,'hlava','trup',(0,42,0)); 
    if head: k.c(0,42,0,12,12,12,skin)
    for sd,x in(('P',1),('L',-1)):
        k=R['noha'+sd]=K(mob,'noha'+sd,'-',(x*3.4,23,0)); k.c(x*3.4,3,0,6.2,20,6.6,leg); k.c(x*3.4,0,-1,7,6,9.4,boots or DK)
        k=R['ruka'+sd]=K(mob,'ruka'+sd,'trup',(x*sh,39,0)); k.c(x*(sh+1.6),22,0,arms,18,arms+.4,arm); k.c(x*(sh+1.6),19.6,0,arms-.6,3.6,arms,hands or skin)
    return R
def oci(k,c,y=46.4,x=1.8,w=3,z=-6.5,h=1.8,pod=BL): k.sym(x,y,z,w,h,.9,pod); k.sym(x+.5,y+.1,z-.5,w-1,h-.4,.8,c)
ZB={}
def zbran(mob,item,x=9.6): ZB[mob]=item; B.append(type('Z',(),dict(mob=mob,name='zbran',parent='rukaP',pv=(x,21,-1),item=item,it=type('I',(),dict(id=item,b=[]))()))())
SKZ=Mat('#7fa36a','skin',1.1); BONE=Mat('#d8d0b8','cloth',1)
# 1 ztracený člen posádky
SU=Mat('#dfe3ea','cloth',1.1,deco=crack('#8d929c',2,5)); OR=Mat('#e0702a','cloth',1); R=clovek('posadka',SU,SU,SU,SKZ,hands=Mat('#5b616c'),boots=Mat('#5b616c'))
k=R['trup']; k.c(0,39.6,0,14,2.6,10,STEEL); k.box(-4,30,-5.6,8,6,1.6,Mat('#3a4150','metal')); k.box(-3,33,-6.2,2,2,.8,G('#ff4a3a')); k.box(0,33,-6.2,3,1.4,.8,G('#4affb0')); k.box(-6.8,26.4,-4.8,13.6,2,9.6,OR); k.box(-6,27,4.2,12,14,5.6,Mat('#aeb6c2','metal')); k.sym(1.6,28,9.4,3.4,11,2,OR); k.sym(5,38,4,2,2,6,DK); k.box(4.6,32,-5,2.2,6,.8,BL)
k=R['hlava']; oci(k,G('#d8ffb0')); k.box(-2.4,43.4,-6.3,5,1.4,.6,BL); k.c(0,41.4,0,16,2.4,16,STEEL); k.c(0,54.6,0,14.4,1.6,14.4,STEEL); GS=GLASS('#a8e4ff',70); k.box(-7.4,43.6,-7.8,14.8,11,.6,GS); k.sym(7.2,43.6,-7.6,.6,11,15,GS); k.box(-7.4,43.6,7,14.8,11,.8,SU); k.box(1,50,-8,5,.8,.5,G('#ffffff',190),('z',-34,(3,50,-8))); k.box(2,47,-8,4,.8,.5,G('#ffffff',190),('z',28,(3,47,-8))); k.box(5,55.6,2,1,7,1,DK); k.box(4.4,62,1.4,2.2,2.2,2.2,G('#ff4a3a'))
for sd,x in(('P',1),('L',-1)): R['ruka'+sd].c(x*9.6,37,0,7.6,4,8,OR); R['ruka'+sd].c(x*9.6,26,0,7,2,7.4,STEEL); R['noha'+sd].c(x*3.4,11,-.4,7,4,7.4,Mat('#aeb6c2','metal')); R['noha'+sd].c(x*3.4,18,0,6.8,2,7.2,OR)
# 2 pouštní bandita
TAN=Mat('#c9a268','cloth',1.1); BRN=Mat('#6e4526','cloth',1.1); SC=Mat('#a8342a','cloth',1.1); SKI=Mat('#b9825a','skin',1); R=clovek('bandita',BRN,TAN,TAN,SKI,boots=Mat('#3f2a1a'))
k=R['trup']; k.c(0,25,0,13.8,2.6,9.4,LEA); k.box(-1.6,24.8,-5.4,3.2,3.2,1,GOLD); k.box(-7,31,-5.2,14,2.6,1.2,LEA,('z',38,(0,33,-5))); [k.box(-5+q*2.6,30.2,-6.2,1.5,4,1.2,BRASS,('z',38,(0,33,-5))) for q in range(4)]; k.c(0,38.6,0,14.6,4,11,SC); k.box(-7,13,4.4,14,27,1.2,Mat('#8a5a34','cloth',1.1)); k.sym(4,14,-4.8,3.4,12,1,TAN,('z',-6,(5,25,-4))); k.box(-9,22,-3,3,6,6,LEA)
k=R['hlava']; oci(k,G('#ffd070')); k.c(0,41,-.4,13,5.6,13.2,SC); k.c(0,49,0,13.4,4,13.4,TAN); k.c(0,52.6,0,12,3.4,12,TAN); k.box(-6.8,48.4,-7.4,13.6,2,2,SC); k.box(-5.6,50.6,-7.6,4.6,3.6,1.6,BRASS); k.box(1,50.6,-7.6,4.6,3.6,1.6,BRASS); k.box(-4.8,51.3,-8,3,2.2,.8,G('#6fd0ff')); k.box(1.8,51.3,-8,3,2.2,.8,G('#6fd0ff')); k.box(2,38,6,4,12,1,SC,('x',14,(4,50,6))); k.box(-5,40,6,3.4,10,1,SC,('x',8,(-4,50,6)))
for sd,x in(('P',1),('L',-1)): R['ruka'+sd].c(x*9.6,24,0,6.8,7,7.2,BRN); R['ruka'+sd].c(x*9.8,36.6,0,8,4,8.4,LEA); R['noha'+sd].c(x*3.4,10,0,6.8,2,7.2,GOLD)
# 3 hvězdný učenec
RB=Mat('#24346b','cloth',1.2,deco=hv(3,'#ffe89a',34)); RB2=Mat('#1a244c','cloth',1.1); R=clovek('hvezdar',RB2,RB,RB,Mat('#c9c2d6','skin',1),boots=RB2)
k=R['trup']; k.c(0,9,0,15,15,11,RB); k.c(0,7.4,0,15.8,2,11.8,GOLD); k.c(0,24,0,14,2.4,9.8,GOLD); k.box(-2.2,9,-6.2,4.4,30,1,RB2); k.box(-1.6,31,-6.8,3.2,3.2,1,G('#8fd4ff')); k.c(0,38.6,0,15,3.4,11,GOLD); k.sym(6,34,-4,3.4,7,8,RB,('z',-20,(7,40,0))); k.box(-8,14,5,16,26,1,RB2)
k=R['hlava']; oci(k,G('#9fe0ff')); k.box(-4.4,34,-7,8.8,10.6,2.6,FURW); k.box(-2.6,29.4,-6.8,5.2,5,2,FURW); k.sym(1,43.6,-7.2,5,2,1.4,FURW); k.c(0,42.6,1.4,13,10,10.6,FURW); k.c(0,52.6,0,21,1.6,21,RB); k.c(0,54,0,13.4,5,13.4,RB); k.c(0,54,0,14,1.8,14,GOLD); k.c(0,59,.6,9.4,5,9.4,RB); k.c(0,63.6,1.8,6,5,6,RB,('x',14,(0,63,1))); k.c(0,68,3.6,3,5,3,RB,('x',26,(0,67,3))); k.c(0,72,6,3.4,3.4,3.4,G('#ffe89a')); k.box(-2,55.4,-7.4,4,4,1,G('#ffe89a'),('z',45,(0,57.4,-7)))
for sd,x in(('P',1),('L',-1)): R['ruka'+sd].c(x*9.8,21.4,0,9.6,9,10.4,RB); R['ruka'+sd].c(x*9.8,20.8,0,10.2,1.8,11,GOLD)
# 4 splašený stroj
CO=M('#b8683a',1.2); CO2=M('#8a4a2a',1.2); BRS=M('#d0a040',1.1); k=K('stroj','trup','-',(0,22,0)); k.oct(22,20,11,CO) if False else None; k.c(0,20,0,18,5,14,IRON); k.c(0,24,0,24,20,18,CO); k.c(0,27,0,25,2,19,BRS); k.c(0,39,0,25,2,19,BRS); k.c(0,44,0,18,3,14,CO2); k.box(-6,29,-10.2,12,9,1.6,DK); k.box(-5,30,-10.9,10,7,1,G('#ff8a2a')); [k.box(-5+q*3.2,30,-11.6,1,7,1,IRON) for q in range(4)]; k.sym(6,46,4,4,13,4,IRON); k.sym(5.4,58,3.4,5.2,2.6,5.2,BRS); k.sym(12,30,-3,1.6,6,6,BRS); [k.sym(a,b,-10,1.4,1.4,.8,STEEL) for a,b in((8.6,25),(8.6,41))]; k.box(-9,24,8.6,18,16,2,CO2)
k=K('stroj','ozub','trup',(0,32,11.6)); [k.box(-8,30.4,11,16,3.2,2,BRS,('z',a,(0,32,11.6))) if abs(a)<46 else k.box(-1.6,24,11,3.2,16,2,BRS) for a in(0,45,-45,90)]; k.box(-5,27,10.6,10,10,2.6,BRS); k.box(-2,30,10,4,4,4,IRON)
k=K('stroj','hlava','trup',(0,46,-2)); k.c(0,46,-3,15,11,13,CO); k.c(0,56.6,-3,11,2.6,9.6,CO2); k.box(-5.4,49,-10.6,10.8,5.6,1.6,DK); k.box(-2.4,49.6,-11.4,4.8,4.4,1.2,G('#ffd23a')); k.box(-1,50.8,-12,2,2,.8,BL); k.sym(7.4,49,-5,2,5,5,BRS); k.box(-4,46.4,-10.3,8,1.4,1,DK); k.box(-.6,59,-3,1.2,5,1.2,IRON); k.box(-1.4,63.6,-3.8,2.8,2.8,2.8,G('#ff4a3a'))
for sd,x in(('P',1),('L',-1)):
    k=K('stroj','ruka'+sd,'trup',(x*13,40,0)); k.c(x*16,36,0,8,9,11,CO2); k.c(x*16,24,0,5,13,5,IRON); k.c(x*16,14,0,10,11,11,CO); k.c(x*16,20,0,11,2,12,BRS); k.c(x*16+3,6,-1,3,9,5,STEEL); k.c(x*16-3,6,-1,3,9,5,STEEL); k.c(x*16,6,3,3,9,3,STEEL)
    k=K('stroj','noha'+sd,'-',(x*6,21,0)); k.c(x*6,8,0,6,14,6,IRON); k.c(x*6,11,0,8,3,8,BRS); k.c(x*6,0,-1,10,8.6,14,CO2)
# 5 lesní strážce
MO=Mat('#4f7a34','plain',1.2); BK=Mat('#6a4a2c','wood',1.1,deco=kura); BK2=Mat('#4e361f','wood',1.1,deco=kura); GR=G('#a8ff5a'); R=clovek('lesni',BK2,BK,BK,BK,boots=BK2)
k=R['trup']; k.c(0,36.6,0,17,5,13,MO); k.c(0,40,0,13,3,10,LEAF); k.box(-2,28,-5,4,7,1.2,BL); k.box(-1.2,29,-5.6,2.4,5,1,GR); k.box(-6.8,24,-5,13.6,2.4,10,MO); k.sym(2,14,-5,4.4,11,1.2,LEAF,('x',-6,(4,24,-5))); k.box(-6,13,4.4,12,12,1.2,LEAF); k.box(-5.4,31,-5.6,3.4,1.6,2.4,Mat('#d8442e')); k.box(-4.4,29.4,-5.2,1.4,2,1.4,BONE)
k=R['hlava']; oci(k,GR); k.box(-1.2,43.4,-7.6,2.4,4.6,1.8,BK2); k.c(0,40.6,-.6,11,3,11.4,MO); k.c(0,53,0,14,3,14,LEAF); k.c(0,55.6,0,10,2.4,10,MO); k.sym(5,48,-4,3,8,11,LEAF)
k.sym(4.6,55,-1,2.2,11,2.2,BK2,('z',-28,(5.6,55,0))); k.sym(9.6,62,-1,2,9,2,BK2,('z',10,(10.6,62,0))); k.sym(7.6,60,-1,6.6,1.9,1.9,BK2,('z',24,(8,60,0))); k.sym(9.4,70,-1.6,3.4,3,3.4,LEAF); k.box(-1.6,57.6,-4,3.2,3.2,3.2,Mat('#f06aa8'))
for sd,x in(('P',1),('L',-1)): R['ruka'+sd].c(x*10,34.6,0,9,6,9.4,LEAF); R['ruka'+sd].c(x*9.6,27,0,6.8,2.4,7.2,MO); R['noha'+sd].c(x*3.4,6,0,7,4,7.6,MO)
# 6 houbový skřet (malý, velký klobouk)
CAPR=Mat('#c8322e','skin',1.1); CRE=Mat('#efe2c4','skin',1); DOT=Mat('#fff6e4'); k=K('skritek','trup','-',(0,13,0)); k.c(0,11,0,14,14,11,CRE); k.c(0,13,0,15,2.6,12,LEA); k.box(-1.6,12.8,-6.8,3.2,3.2,1,GOLD); k.sym(2,14.6,-6,2,9,1,LEA); k.c(0,9.6,0,12.6,3,10,Mat('#7a5a34','cloth'))
k=K('skritek','hlava','trup',(0,24,0)); k.c(0,23,0,14,11,13,CRE); k.sym(2,27,-7.1,3.4,3.6,1,BL); k.sym(3.4,28.8,-7.6,1.4,1.4,.6,G('#ffffff')); k.box(-3,24.6,-7,6,1.4,.8,BL); k.sym(.6,23.4,-7.3,1.6,2,.8,DOT); k.box(-1.3,26,-8.4,2.6,2.4,2,Mat('#e0a890','skin')); k.c(0,33,0,29,6,28,CAPR); k.c(0,32,0,25,1.4,24,CRE); k.c(0,39,0,24,5,23,CAPR); k.c(0,44,0,16,4,15,CAPR); k.c(0,48,0,8,2,7,CAPR)
for x,y,z,w,h,d in((-9,35,-14.6,5,3,1),(3,34,-14.6,4,4,1),(-3,40,-12,5,3,1),(6,40.6,-12,4,2.6,1),(14.2,35,-4,.9,4,5),(-15,35,2,.9,3,5),(-5,43.6,-4,4,1,4),(4,47.6,-2,3,1,3),(-9,35,13.6,6,3,1),(4,40,11.2,5,3,1)): k.box(x,y,z,w,h,d,DOT)
for sd,x in(('P',1),('L',-1)):
    k=K('skritek','ruka'+sd,'trup',(x*7.4,22,0)); k.c(x*9.2,11,0,4.6,12,5,CRE); k.c(x*9.2,9,0,5.4,4,5.6,LEA)
    k=K('skritek','noha'+sd,'-',(x*3.6,12,0)); k.c(x*3.6,3,0,5.4,9,5.6,Mat('#7a5a34','cloth')); k.c(x*3.6,0,-1.6,6.6,4,9.6,LE2)
# 7 samuraj stínů
LAK=Mat('#9a1c24','metal',1.1,deco=lamely); LA2=Mat('#2a2230','metal',1.2,deco=lamely); R=clovek('samuraj',Mat('#26222e','cloth'),LAK,Mat('#26222e','cloth'),Mat('#2a2630','skin'),boots=Mat('#1c1a22'))
k=R['trup']; k.c(0,24,0,14,2.4,9.8,GOLD); k.box(-6.6,12,-5.6,6,12,1.4,LAK,('x',-7,(0,24,-5))); k.box(.6,12,-5.6,6,12,1.4,LAK,('x',-7,(0,24,-5))); k.sym(6.4,13,-4,1.4,11,8,LAK,('z',10,(6.6,24,0))); k.box(-6,13,4.4,12,11,1.4,LAK); k.c(0,38,0,13.6,3,10,LA2); k.box(-1.6,24.4,-6,3.2,3.2,1.4,RED); k.box(-3,30,-5.2,6,6,1,GOLD); k.box(-2,31,-5.6,4,4,.8,LA2)
k.box(-.8,26,5.4,1.6,43,1.6,WD); k.box(0,51,5.8,9,17,.8,Mat('#a81c24','cloth',1.1)); k.box(2,57,5.4,5,5,1.6,Mat('#f4e6c8')); k.box(-.8,68,5.4,10.4,1.4,1.4,WD)
k=R['hlava']; oci(k,G('#ff4a3a'),y=47); k.box(-5,42,-7.2,10,4.4,1.6,LAK); k.sym(1.6,42.6,-7.8,1.4,2.4,.8,BONE); k.box(-1.2,45,-8,2.4,2.4,1.4,LAK); k.c(0,50,0,14,4,14,LA2); k.c(0,53.6,0,11,3,11,LA2); k.c(0,56.4,0,5,2,5,GOLD); k.box(-7.4,49,-8.6,14.8,1.6,3,LA2); k.sym(6.8,41,-3,1.8,10,10,LAK,('z',14,(7,50,0))); k.box(-6.6,41,6,13.2,10,1.8,LAK,('x',-12,(0,50,6)))
k.sym(.8,52,-8,5,3,1.2,GOLD,('z',24,(.8,52,-8))); k.sym(5,54,-8,2.6,9,1.2,GOLD,('z',-10,(5.4,54,-8))); k.box(-1.6,51.4,-8.6,3.2,3.2,1.2,RED)
for sd,x in(('P',1),('L',-1)): R['ruka'+sd].c(x*10.4,31,0,9,9.6,10,LAK); R['ruka'+sd].c(x*10.4,40,0,8,1.4,9,GOLD); R['ruka'+sd].c(x*9.6,22.6,0,6.8,6,7.2,LA2); R['noha'+sd].c(x*3.4,4,-.4,7,9,7.6,LAK); R['noha'+sd].c(x*3.4,13,-.6,7.4,3,8,GOLD)
# 8 kamenný válečník
R=clovek('kamenak',S2,ST,ST,S3,arms=6.8,boots=S2); k=R['trup']; k.c(0,35,0,16,6,12,ST); k.c(0,24,0,14.6,3,10.6,S3); k.box(-3,29,-5.4,6,6,1.4,BL); k.box(-2,30,-6,4,4,1,RUN); k.sym(2.6,13,-5,4.6,11,1.4,S2); k.box(-6,13,4.2,12,11,1.4,S2); k.box(-1,27,-5.2,2,2.4,1,RUN)
k=R['hlava']; oci(k,RUN); k.box(-1.4,43,-7.8,2.8,5,2,S3); k.c(0,50,0,14.6,4,14.6,ST); k.c(0,54,0,10.6,2.6,10.6,S2); k.box(-7.4,48.6,-8,14.8,2,2.6,S2); k.sym(6.2,43,-2,1.8,8,7,S2); k.box(-1.2,55,-6,2.4,5,13,S3); k.box(-3.4,43.2,-6.6,6.8,1.2,.8,BL); k.box(3,56,1,2,3,2,LEAF)
for sd,x in(('P',1),('L',-1)): R['ruka'+sd].c(x*10,35,0,10,7,10.6,ST); R['ruka'+sd].box(x*9.6-2.4,29,-4.2,4.8,1.4,.9,RUN); R['ruka'+sd].c(x*9.6,21,0,8,6,8.4,S2); R['noha'+sd].c(x*3.4,10,-.4,7.4,4,8,S3)
k=K('kamenak','stit','rukaL',(-9.6,26,0)); k.it.b+=[(-16,15,-8,3,20,16,S2,None,{}),(-16.8,17,-6,1.4,16,12,ST,None,{}),(-17.6,22,-1,1.2,6,2,RUN,None,{}),(-17.6,24,-3,1.2,2,6,RUN,None,{})]
# 9 krystalový strážce
GEO=Mat('#5a5668','cloth',1.2); AME=Mat('#a45ae8','metal',1.2); AM3=Mat('#d6a0ff','metal',1.1); AG=G('#e6b8ff'); R=clovek('krystalak',GEO,GEO,GEO,GEO,arms=6.6,boots=Mat('#48445a','cloth',1.2)); k=R['trup']; k.c(0,34,0,15.6,7,11,GEO); k.box(-4.4,27,-5,8.8,12,1.4,BL); k.box(-3.2,28,-5.6,6.4,10,1.2,AME); k.box(-1.4,30,-6.2,2.8,6,1,AG); k.c(0,23.6,0,14,2.6,9.8,AME)
for x,y,z,l,w,a in((-4,40,3,13,4,16),(1,41,4,18,4.6,-4),(5,40,3,11,3.6,-22),(-1,36,6,10,3.4,6)): k.hrot(x,y,z,l,w,AME,'z',a,AG)
k=R['hlava']; oci(k,AG); k.box(-5,42.6,-6.8,10,2.6,1.2,AME); k.c(0,53,0,12.6,2,12.6,AME)
for x,z,l,w,a in((0,-3,15,4.6,0),(-4,-2,10,3.6,18),(4,-2,12,3.6,-18),(-3,3,9,3.4,12),(3,3,8,3.4,-10)): k.hrot(x,54,z,l,w,AME,'z',a,AG)
for sd,x in(('P',1),('L',-1)): R['ruka'+sd].hrot(x*10,40,0,13,4.6,AME,'z',-24*x,AG); R['ruka'+sd].hrot(x*12.6,38,2,9,3.4,AM3,'z',-44*x,AG); R['ruka'+sd].c(x*9.6,22,0,7.8,7,8,AME); R['noha'+sd].c(x*3.4,8,-.6,7.4,5,8,AME); R['noha'+sd].hrot(x*3.4,13,-4.4,6,2.6,AM3,'x',36,AG)
# 10 gladiátor
SKG=Mat('#c08a5e','skin',1.1); CRI=Mat('#b02a22','cloth',1.1); R=clovek('gladiator',SKG,SKG,SKG,SKG,arms=6.6,boots=LEA); k=R['trup']; k.box(-7,33,-4.8,14,2.6,9.6,LEA,('z',34,(0,34,0))); k.box(-2.6,33,-5.8,5.2,5.2,1.4,GOLD); k.c(0,23.4,0,14,3.4,9.8,GOLD); [k.box(-6.6+q*2.7,13,-5.2,2.3,10.6,1.2,LEA if q%2 else CRI) for q in range(5)]; [k.box(-6.6+q*2.7,13,4,2.3,10.6,1.2,LEA if q%2 else CRI) for q in range(5)]; k.sym(6.2,13,-3.6,1.2,10.6,7.2,CRI); k.sym(.6,28,-4.7,4.6,2.4,.8,Mat('#a8744a','skin'))
k=R['hlava']; oci(k,G('#ffcf6a')); k.c(0,48.6,0,14.4,6,14.4,GOLD); k.sym(5.6,42,-7,1.8,7.4,10,GOLD); k.box(-6.8,42,5.8,13.6,7,1.6,GOLD); k.box(-7.8,48,-9.4,15.6,1.6,4,GOLD); k.box(-1.1,44,-7.6,2.2,5,1.4,GOLD); k.box(-1.4,54,-8,2.8,5,16,Mat('#7a1c18','cloth')); k.box(-1.2,57,-7.4,2.4,5,15,CRI); k.box(-1.2,50,7,2.4,11,3,CRI)
for sd,x in(('P',1),('L',-1)): R['noha'+sd].c(x*3.4,5,-.6,7,9,7.6,GOLD); R['noha'+sd].c(x*3.4,0,-1,7,3,9.6,LE2)
for q in range(3): R['rukaP'].c(9.8,34-q*3.2,0,8.4-q*.4,3.6,8.8-q*.4,GOLD)
k=K('gladiator','stit','rukaL',(-9.6,26,0)); 
k.it.oct(-15.6,2.4,10,CRI,'x',cy=25,cz=0); k.it.oct(-14.8,1.6,11.2,GOLD,'x',cy=25,cz=0); k.it.oct(-17,1.6,3.6,GOLD,'x',cy=25,cz=0); k.it.b+=[(-16.2,16,-1,1,18,2,GOLD,None,{}),(-16.2,24,-9,1,2,18,GOLD,None,{})]
# 11 duch domu (bez nohou, průsvitný a roztřepený)
DU=Mat('#c9d4ea','glow',.8,alpha=205); DU2=Mat('#a9b8da','glow',.8,alpha=150,deco=roztrh); DB=Mat('#3a4262','cloth',1.1); GH=G('#7fe8ff'); k=K('duch','trup','-',(0,26,0)); k.c(0,25,0,13,15,9,DU); k.box(-6.9,20,-4.9,13.8,19,1,DB,north=roztrh) if False else k.box(-6.9,24,-5,4,15,1,DB); k.box(2.9,24,-5,4,15,1,DB); k.box(-6.9,24,4,13.8,15,1,DB); k.box(-2,35,-5.6,4,3,1,CRI); [k.box(-.7,26+q*3,-5.2,1.4,1.4,.7,GOLD) for q in range(3)]; k.c(0,38.4,0,14,2.4,10.4,DB)
k=K('duch','ocas','trup',(0,25,0)); k.c(0,14,.6,12,12,8,DU2); k=K('duch','ocas2','ocas',(0,15,.6)); k.c(0,5,1.6,8.4,11,6,DU2)
k=K('duch','hlava','trup',(0,41,0)); k.c(0,41,0,12,12.6,12,DU); k.sym(1.4,45.6,-6.6,3.8,4,1,BL); k.sym(2.4,46.6,-7.1,1.8,2,.8,GH); k.box(-2,42,-6.5,4,2.6,.8,BL); k.c(0,53,0,18,1.6,18,DB); k.c(0,54.4,0,12,8,12,DB); k.c(0,55,0,12.8,2,12.8,CRI)
for sd,x in(('P',1),('L',-1)): k=K('duch','ruka'+sd,'trup',(x*8,38,0)); k.c(x*9.6,27,0,6.6,12,7,DB); k.c(x*9.6,19.6,0,5,8,5.4,DU); k.c(x*9.6,26,0,7.4,1.6,7.8,DU)
k=K('duch','lucerna','rukaL',(-9.6,20,-1)); k.c(-9.6,18.4,-1,1.4,3,1.4,IRON); k.c(-9.6,16.6,-1,7,2,7,IRON); k.c(-9.6,10,-1,5,7,5,G('#8ff0ff')); k.c(-9.6,8.6,-1,7,2,7,IRON); [k.c(-9.6+a*2.9,10,-1+b*2.9,1,7,1,IRON) for a in(-1,1) for b in(-1,1)]
# 12 mumie
OB=Mat('#d9cda6','cloth',1,deco=obvaz); R=clovek('mumie',OB,OB,OB,OB,arms=6.4,boots=OB); k=R['trup']; k.c(0,37,0,15.4,4,11.4,GOLD); k.c(0,35.4,0,13.6,2,10,Mat('#2a5ac0','metal')); k.box(-2.2,35,-6.6,4.4,4.4,1.2,G('#3ae0d0')); k.c(0,23.6,0,13.8,2.6,9.6,GOLD); k.box(-2.4,11,-5.2,4.8,13,1,Mat('#2a5ac0','cloth')); k.box(-2.4,10,-5.4,4.8,1.6,1.2,GOLD); k.box(4,14,3.6,2.4,14,.8,OB,('x',12,(5,28,4))); k.box(-5,18,3.6,2,9,.8,OB,('x',18,(-4,27,4)))
k=R['hlava']; k.box(-5.4,45.8,-6.6,10.8,3,1,BL); k.box(2,46.3,-7.1,2.6,1.8,.8,G('#ffb52a')); k.box(-4.4,46.6,-7.1,1.8,1.2,.8,G('#ffb52a')); k.box(-6.4,49,-6.4,12.8,2,12.8,OB,('z',5,(0,50,0))); k.box(5.6,38,1,1,11,2.4,OB,('z',-14,(6,49,2))); k.c(0,53.4,0,10,1.4,10,OB); k.box(-3,42.8,-6.4,5,1.2,.7,BL)
for sd,x in(('P',1),('L',-1)): R['ruka'+sd].c(x*9.6,26,0,7,2.4,7.4,GOLD); R['noha'+sd].c(x*3.4,8,0,6.8,2,7.2,GOLD)
R['rukaP'].box(8.4,8,-2,2.4,13,.8,OB,('z',6,(9.6,21,-2))); R['rukaL'].box(-11,11,1,2,10,.8,OB,('z',-8,(-10,21,1)))
# 13 ozářený hlídač (protichemický oblek)
HZ=Mat('#e0b81e','cloth',1.2); HB=Mat('#26262c','cloth',1.1); R=clovek('ozareny',HZ,HZ,HZ,HZ,boots=HB,hands=HB); k=R['trup']; k.c(0,24,0,13.8,2.4,9.4,HB); k.box(-3,29,-5,6,6,1,SG,north=sig); k.box(-6.8,27,-4.9,2,10,1,HB); k.box(4.8,27,-4.9,2,10,1,HB); k.sym(.8,27,4.2,5,13,5,M('#5a6270')); k.sym(1.8,29,9,3,8,.8,TOX); k.box(-5,40,4.6,10,1.6,3,DK); k.c(0,40,0,13.4,2,10,HB)
k=R['hlava']; k.c(0,42,0,13.4,12.6,13,HZ); k.box(-5.6,45.4,-7.4,11.2,5.6,1.6,HB); k.sym(1,46.2,-8,4,4,1,G('#b8ff5a')); k.box(-3,41,-9.4,6,4.6,3.4,HB); k.sym(3,40.6,-9,4,4,4,M('#5a6270'),('y',-24,(3,42,-8))); k.sym(4,41.6,-10.4,2,2,1,TOX,('y',-24,(3,42,-8))); k.c(0,54,0,9,1.6,9,HB); k.box(4,39,-4,1.6,1.6,9,DK)
for x,y,z in((7,33,-3),(-7.6,28,2)): R['trup'].box(x,y,z,1.4,3.4,2.4,TOX)
for sd,x in(('P',1),('L',-1)): R['ruka'+sd].c(x*9.6,25,0,6.8,2,7.2,HB); R['noha'+sd].c(x*3.4,8,0,6.8,2,7.2,HB); R['noha'+sd].c(x*5.8,13,0,2,4,3,TOX)
# 14 hlídač hlubin (potápěč)
DS=Mat('#2f6a6e','cloth',1.2); KE=Mat('#3f8a3a','plain',1.2); R=clovek('potapec',DS,DS,DS,SKZ,boots=M('#5a5148'),hands=LEA); k=R['trup']; k.c(0,37.4,0,15,4,11.6,BRASS); k.c(0,24,0,14,3,9.8,LEA); k.box(-2,23.8,-5.6,4,3.4,1.2,BRASS); [k.box(a,38.4,-6.2,1.6,1.6,.8,STEEL) for a in(-5.6,-.8,4)]; k.sym(.6,26,4.2,5.4,12,5.6,M('#8a6a3a')); k.box(-7,27,-4.8,14,1.8,1,KE,('z',-24,(0,28,-4))); k.box(-6,31,-5,3,3,1.6,Mat('#e0788a')); k.box(4,15,-4.6,2,9,.8,KE)
k=R['hlava']; k.b0=None; k.c(0,42,0,15,13,15,BRASS); k.c(0,55,0,10.6,1.8,10.6,BRASS); k.c(0,56.6,0,3.4,2.4,3.4,COP); k.c(0,41,0,16.4,2.4,16.4,COP); k.box(-5.4,44,-8.6,10.8,8.6,1.4,COP); k.box(-4.2,45,-9.2,8.4,6.6,1,Mat('#0e3038')); k.sym(1,47,-9.7,2.4,2.4,.8,G('#7affe0')); k.box(-.6,45,-9.6,1.2,6.6,.8,COP); k.sym(7.2,45,-3,1.4,7,6,COP); k.sym(8,46.2,-1.8,1,4.6,3.6,G('#2fd8c0',210)); k.box(-7,52,3,3,5,2,KE,('z',18,(-6,53,4))); k.box(4,54,-5,3,2.4,3,Mat('#e0788a'))
for sd,x in(('P',1),('L',-1)): R['ruka'+sd].c(x*9.6,24,0,7,3,7.4,BRASS); R['ruka'+sd].c(x*9.6,35.6,0,7.4,3,7.8,KE); R['noha'+sd].c(x*3.4,0,-1.4,8.4,4,11,M('#6a6058')); R['noha'+sd].c(x*3.4,12,-.4,7,4,7.4,BRASS)
for m,i,x in(('posadka','w_plazma',9.6),('bandita','w_kosa',9.6),('hvezdar','w_hvezda',9.6),('lesni','w_trn',9.6),('skritek','w_houba',9.2),('samuraj','w_katana',9.6),('kamenak','w_kolos',9.6),('krystalak','w_krystal',9.6),('gladiator','w_gladius',9.6),('duch','w_duch',9.6),('mumie','w_chopes',9.6),('ozareny','w_uran',9.6),('potapec','w_priboj',9.6)): zbran(m,ARMY.get(m,i),x)
# ================= ANIMACE: {kost: [(čas v tickách,(rx,ry,rz) ve stupních)]}, 'kost+' = posun v jednotkách =================
def A(mob,name,n,loop,**t): ANIM[(mob,name)]=(n,loop,{a.replace('_','+') if a.endswith('_') else a:v for a,v in t.items()})
def S(*v): return [(t,(x,y,z)) for t,x,y,z in v]
def osc(n,a,b): return S((0,*a),(n/2,*b),(n,*a))
def walk(n,a): return S((0,a,0,0),(n/2,-a,0,0),(n,a,0,0))
def kl(n,a,ph): return S(*[(t,a*max(0,math.sin(2*math.pi*(t/n+ph))),0,0) for t in range(0,n+1,n//8)])
# --- král
A('kral','klid',80,1,pas_=osc(80,(0,0,0),(0,-.7,0)),trup=osc(80,(-2,0,0),(1,0,0)),hlava=S((0,0,0,0),(20,-3,8,0),(50,2,-9,0),(80,0,0,0)),vousy=osc(80,(0,0,0),(3,0,0)),plast=osc(80,(-4,0,0),(-8,0,0)),plast2=osc(80,(-3,0,0),(-9,0,0)),rukaP=osc(80,(4,0,7),(8,0,9)),predloktiP=osc(80,(26,0,0),(20,0,0)),mec=osc(80,(-54,0,0),(-50,0,0)),rukaL=osc(80,(0,0,-7),(-4,0,-10)),predloktiL=osc(80,(22,0,0),(30,0,0)))
A('kral','chuze',40,1,pas_=S((0,0,-.6,0),(10,0,.9,0),(20,0,-.6,0),(30,0,.9,0),(40,0,-.6,0)),pas=S((0,-4,5,0),(20,-4,-5,0),(40,-4,5,0)),trup=S((0,0,-8,2),(20,0,8,-2),(40,0,-8,2)),hlava=S((0,4,3,0),(20,4,-3,0),(40,4,3,0)),nohaP=walk(40,30),nohaL=walk(40,-30),holenP=kl(40,-38,.5),holenL=kl(40,-38,0),rukaL=S((0,30,0,-6),(20,-26,0,-8),(40,30,0,-6)),predloktiL=osc(40,(34,0,0),(14,0,0)),rukaP=S((0,-10,0,8),(20,14,0,8),(40,-10,0,8)),predloktiP=osc(40,(30,0,0),(38,0,0)),mec=osc(40,(-50,0,0),(-56,0,0)),plast=osc(20,(-16,0,0),(-24,0,0)),plast2=osc(20,(-10,0,0),(-24,0,0)),vousy=osc(20,(0,0,0),(6,0,0)))
A('kral','sek',26,0,pas=S((0,0,0,0),(9,0,-24,0),(14,-8,26,0),(20,-8,24,0),(26,0,0,0)),trup=S((0,0,0,0),(9,12,-22,0),(14,-22,24,0),(20,-18,20,0),(26,0,0,0)),rukaP=S((0,4,0,7),(9,165,-10,20),(14,48,20,-10),(20,34,18,-10),(26,4,0,7)),predloktiP=S((0,26,0,0),(9,58,0,0),(14,8,0,0),(20,10,0,0),(26,26,0,0)),mec=S((0,-54,0,0),(9,-20,0,0),(14,-10,0,0),(20,-26,0,0),(26,-54,0,0)),rukaL=S((0,0,0,-7),(9,-30,0,-26),(14,24,0,-30),(26,0,0,-7)),hlava=S((0,0,0,0),(9,0,20,0),(14,10,-20,0),(26,0,0,0)),vousy=S((0,0,0,0),(9,14,0,0),(14,-6,0,0),(26,0,0,0)),plast=S((0,-5,0,0),(14,-12,0,0),(26,-5,0,0)),plast2=S((0,-5,0,0),(16,-20,0,0),(26,-5,0,0)))
A('kral','kouzlo',34,0,trup=S((0,0,0,0),(10,8,14,0),(24,-8,-10,0),(34,0,0,0)),rukaL=S((0,0,0,-7),(10,168,0,-14),(22,172,0,-10),(26,80,0,0),(34,0,0,-7)),predloktiL=S((0,22,0,0),(10,20,0,0),(22,8,0,0),(26,6,0,0),(34,22,0,0)),rukaP=S((0,4,0,7),(10,-20,0,26),(26,-10,0,20),(34,4,0,7)),hlava=S((0,0,0,0),(10,24,10,0),(22,20,10,0),(26,-6,0,0),(34,0,0,0)),vousy=S((0,0,0,0),(8,16,0,0),(24,12,0,0),(34,0,0,0)),plast=S((0,-5,0,0),(12,-26,0,0),(34,-5,0,0)),plast2=S((0,-5,0,0),(14,-26,0,0),(34,-5,0,0)))
A('kral','uder',34,0,pas_=S((0,0,0,0),(10,0,3,0),(16,0,-7,0),(26,0,-7,0),(34,0,0,0)),pas=S((0,0,0,0),(10,8,0,0),(16,-12,0,0),(26,-12,0,0),(34,0,0,0)),trup=S((0,0,0,0),(10,18,0,0),(16,-26,0,0),(26,-22,0,0),(34,0,0,0)),hlava=S((0,0,0,0),(10,16,0,0),(16,18,0,0),(26,16,0,0),(34,0,0,0)),rukaP=S((0,4,0,7),(10,176,0,-12),(16,62,0,-22),(26,60,0,-22),(34,4,0,7)),predloktiP=S((0,26,0,0),(10,30,-8,0),(16,8,0,0),(26,10,0,0),(34,26,0,0)),mec=S((0,-54,0,0),(10,0,0,0),(16,-62,0,0),(26,-62,0,0),(34,-54,0,0)),rukaL=S((0,0,0,-7),(10,172,0,12),(16,60,0,22),(26,58,0,22),(34,0,0,-7)),predloktiL=S((0,22,0,0),(10,34,20,0),(16,16,10,0),(26,16,10,0),(34,22,0,0)),nohaP=S((0,0,0,0),(16,34,0,0),(26,34,0,0),(34,0,0,0)),holenP=S((0,0,0,0),(16,-40,0,0),(26,-40,0,0),(34,0,0,0)),nohaL=S((0,0,0,0),(16,-16,0,0),(26,-16,0,0),(34,0,0,0)),holenL=S((0,0,0,0),(16,-22,0,0),(26,-22,0,0),(34,0,0,0)),vousy=S((0,0,0,0),(10,18,0,0),(16,-4,0,0),(34,0,0,0)),plast=S((0,-5,0,0),(12,-4,0,0),(17,-10,0,0),(34,-5,0,0)),plast2=S((0,-5,0,0),(18,6,0,0),(34,-5,0,0)))
A('kral','rev',50,0,trup=S((0,0,0,0),(10,-16,0,0),(20,20,0,0),(40,18,0,0),(50,0,0,0)),hlava=S((0,0,0,0),(10,-16,0,0),(20,26,0,0),(25,26,8,0),(30,26,-8,0),(35,26,8,0),(40,24,0,0),(50,0,0,0)),vousy=S((0,0,0,0),(10,0,0,0),(18,34,0,0),(40,32,0,0),(50,0,0,0)),rukaP=S((0,4,0,7),(10,20,0,0),(20,-26,0,62),(40,-26,0,58),(50,4,0,7)),rukaL=S((0,0,0,-7),(10,20,0,0),(20,-26,0,-62),(40,-26,0,-58),(50,0,0,-7)),predloktiL=S((0,22,0,0),(20,44,0,0),(40,44,0,0),(50,22,0,0)),plast=S((0,-5,0,0),(20,-30,0,0),(40,-26,0,0),(50,-5,0,0)))
A('kral','smrt',46,0,pas_=S((0,0,0,0),(14,0,-13,0),(28,0,-14,0),(40,0,-22,-8),(46,0,-22,-8)),pas=S((0,0,0,0),(14,-6,0,0),(28,-10,0,0),(40,-66,0,0),(46,-70,0,0)),trup=S((0,0,0,0),(14,-18,10,0),(28,-22,-6,0),(40,-16,0,0),(46,-16,0,0)),hlava=S((0,0,0,0),(14,-26,0,0),(26,10,14,0),(40,24,20,0),(46,20,22,0)),nohaP=S((0,0,0,0),(14,62,0,0),(28,62,0,0),(40,20,0,0),(46,16,0,0)),holenP=S((0,0,0,0),(14,-90,0,0),(28,-90,0,0),(46,-90,0,0)),nohaL=S((0,0,0,0),(14,-8,0,0),(28,-6,0,0),(46,-6,0,0)),holenL=S((0,0,0,0),(14,-76,0,0),(46,-84,0,0)),rukaP=S((0,4,0,7),(14,40,0,20),(28,30,0,26),(40,110,0,50),(46,110,0,54)),rukaL=S((0,0,0,-7),(14,60,0,10),(40,120,0,-40),(46,120,0,-44)),plast=S((0,-5,0,0),(40,0,0,0),(46,0,0,0)))
SED=dict(pas_=(0,-11,1),nohaP_=(0,-11,1),nohaL_=(0,-11,1),nohaP=(82,0,7),nohaL=(82,0,-7),holenP=(-80,0,0),holenL=(-80,0,0),trup=(-7,0,0),rukaP=(34,0,16),predloktiP=(44,0,0),mec=(-166,0,0),rukaL=(22,0,-16),predloktiL=(58,0,0),hlava=(-22,10,-6),plast=(-2,0,0),plast2=(-4,0,0))
STOJ=dict(pas_=(0,0,0),nohaP_=(0,0,0),nohaL_=(0,0,0),nohaP=(0,0,0),nohaL=(0,0,0),holenP=(0,0,0),holenL=(0,0,0),trup=(0,0,0),rukaP=(4,0,7),predloktiP=(26,0,0),mec=(-54,0,0),rukaL=(0,0,-7),predloktiL=(22,0,0),hlava=(0,0,0),plast=(-5,0,0),plast2=(-5,0,0))
A('kral','trun',100,1,**{k:[(0,v),(50,(v[0]+(2 if k in('trup','hlava') else 0),v[1],v[2])),(100,v)] for k,v in SED.items()})
mid=dict(SED); mid.update(hlava=(14,0,0),trup=(-4,0,0))   # nejdřív pomalu zvedne hlavu, pak se opře o meč a vstane
lean=dict(STOJ); lean.update(pas_=(0,-5,-3),nohaP_=(0,-5,-3),nohaL_=(0,-5,-3),trup=(-28,0,0),hlava=(20,0,0),nohaP=(40,0,4),nohaL=(40,0,-4),holenP=(-46,0,0),holenL=(-46,0,0),rukaP=(50,0,10),predloktiP=(30,0,0),mec=(-150,0,0),rukaL=(20,0,-24))
A('kral','vstava',54,0,**{k:[(0,SED[k]),(16,mid[k]),(34,lean[k]),(54,STOJ[k])] for k in SED})
A('kral','stit',40,1,trup=osc(40,(14,0,0),(18,0,0)),hlava=osc(40,(22,0,0),(16,0,0)),rukaP=osc(40,(30,0,96),(36,0,104)),rukaL=osc(40,(30,0,-96),(36,0,-104)),predloktiP=osc(40,(20,0,30),(26,0,34)),predloktiL=osc(40,(20,0,-30),(26,0,-34)),mec=osc(40,(-20,0,0),(-14,0,0)),plast=osc(20,(-26,0,0),(-36,0,0)),plast2=osc(20,(-20,0,0),(-36,0,0)),vousy=osc(20,(8,0,0),(16,0,0)))
A('kral','klek',40,1,pas_=osc(40,(0,-13,0),(0,-14,0)),pas=osc(40,(-8,0,0),(-10,0,0)),trup=osc(40,(-22,0,0),(-28,0,0)),hlava=osc(40,(-26,-6,0),(-30,6,0)),nohaP_=S((0,0,-2,0),(40,0,-2,0)),nohaL_=S((0,0,-2,0),(40,0,-2,0)),nohaP=S((0,62,0,0),(40,62,0,0)),holenP=S((0,-78,0,0),(40,-78,0,0)),nohaL=S((0,-10,0,0),(40,-10,0,0)),holenL=S((0,-76,0,0),(40,-76,0,0)),rukaP=S((0,58,0,14),(40,58,0,14)),predloktiP=S((0,24,0,0),(40,24,0,0)),mec=S((0,-140,0,0),(40,-140,0,0)),rukaL=osc(40,(30,0,-10),(36,0,-10)),plast=osc(40,(6,0,0),(2,0,0)),plast2=osc(40,(4,0,0),(0,0,0)))
A('kral','tocka',20,1,pas=osc(20,(-8,0,4),(-8,0,-4)),trup=osc(20,(-10,0,0),(-8,0,0)),rukaP=osc(20,(20,0,88),(24,0,92)),predloktiP=osc(20,(4,0,0),(8,0,0)),mec=osc(20,(10,-70,0),(6,-70,0)),rukaL=osc(20,(10,0,-80),(14,0,-86)),predloktiL=osc(20,(20,0,0),(26,0,0)),nohaP=osc(20,(16,0,14),(-10,0,14)),nohaL=osc(20,(-10,0,-14),(16,0,-14)),plast=osc(20,(-50,0,0),(-56,0,0)),plast2=osc(20,(-20,0,0),(-28,0,0)))
A('kral','skok',40,0,pas_=S((0,0,0,0),(8,0,-9,0),(12,0,2,0),(26,0,0,0),(30,0,-12,0),(40,0,0,0)),trup=S((0,0,0,0),(8,-30,0,0),(13,14,0,0),(25,20,0,0),(30,-34,0,0),(40,0,0,0)),nohaP=S((0,0,0,0),(8,50,0,0),(13,-10,0,0),(22,50,0,0),(30,46,0,0),(40,0,0,0)),holenP=S((0,0,0,0),(8,-80,0,0),(13,-20,0,0),(22,-70,0,0),(30,-64,0,0),(40,0,0,0)),nohaL=S((0,0,0,0),(8,46,0,0),(13,-30,0,0),(22,20,0,0),(30,-10,0,0),(40,0,0,0)),holenL=S((0,0,0,0),(8,-76,0,0),(13,-30,0,0),(22,-60,0,0),(30,-50,0,0),(40,0,0,0)),rukaP=S((0,4,0,7),(8,-20,0,20),(14,170,0,-10),(25,176,0,-12),(30,60,0,-16),(40,4,0,7)),predloktiP=S((0,26,0,0),(14,30,0,0),(25,34,0,0),(30,8,0,0),(40,26,0,0)),mec=S((0,-54,0,0),(14,0,0,0),(25,0,0,0),(30,-58,0,0),(40,-54,0,0)),rukaL=S((0,0,0,-7),(8,-20,0,-20),(14,150,0,14),(25,170,0,12),(30,50,0,16),(40,0,0,-7)),plast=S((0,-5,0,0),(14,10,0,0),(25,-60,0,0),(30,-10,0,0),(40,-5,0,0)),plast2=S((0,-5,0,0),(14,6,0,0),(25,-30,0,0),(40,-5,0,0)))
# --- ledový strážný
A('ledovak','klid',60,1,trup_=osc(60,(0,0,0),(0,-.5,0)),hlava=S((0,0,0,0),(20,0,14,0),(40,0,-12,0),(60,0,0,0)),rukaP=osc(60,(10,0,8),(14,0,9)),kopi=osc(60,(56,0,0),(52,0,0)),rukaL=osc(60,(16,10,-8),(20,10,-9)))
A('ledovak','chuze',28,1,trup_=S((0,0,-.5,0),(7,0,.7,0),(14,0,-.5,0),(21,0,.7,0),(28,0,-.5,0)),trup=S((0,-6,6,0),(14,-6,-6,0),(28,-6,6,0)),nohaP=walk(28,36),nohaL=walk(28,-36),rukaP=S((0,-8,0,8),(14,20,0,8),(28,-8,0,8)),kopi=osc(28,(30,0,0),(20,0,0)),rukaL=S((0,34,10,-8),(14,8,10,-8),(28,34,10,-8)),hlava=osc(14,(4,0,0),(7,0,0)))
A('ledovak','sek',18,0,trup=S((0,0,0,0),(6,4,-34,0),(9,-16,30,0),(13,-12,24,0),(18,0,0,0)),rukaP=S((0,10,0,8),(6,-34,0,14),(9,82,0,0),(13,74,0,0),(18,10,0,8)),kopi=S((0,56,0,0),(6,24,0,0),(9,-74,0,0),(13,-70,0,0),(18,56,0,0)),hlava=S((0,0,0,0),(6,0,30,0),(9,8,-26,0),(18,0,0,0)))
A('ledovak','smrt',24,0,trup=S((0,0,0,0),(8,24,10,0),(18,82,14,0),(24,86,14,0)),trup_=S((0,0,0,0),(8,0,-2,2),(18,0,-16,8),(24,0,-17,8)),nohaP=S((0,0,0,0),(18,80,0,6),(24,84,0,6)),nohaL=S((0,0,0,0),(18,78,0,-8),(24,82,0,-8)),nohaP_=S((0,0,0,0),(18,0,-17,8),(24,0,-18,8)),nohaL_=S((0,0,0,0),(18,0,-17,8),(24,0,-18,8)),rukaP=S((0,10,0,8),(18,60,0,70),(24,40,0,80)),rukaL=S((0,16,0,-8),(18,60,0,-70),(24,40,0,-80)))
# --- skřet
A('skret','klid',50,1,telo_=osc(50,(0,0,0),(0,-1,0)),hlava=S((0,0,0,0),(15,-4,10,6),(35,2,-12,-6),(50,0,0,0)),celist=osc(25,(-6,0,0),(-16,0,0)))
A('skret','chuze',18,1,telo_=osc(9,(0,-.6,0),(0,2,0)),telo=S((0,4,0,5),(9,-4,0,-5),(18,4,0,5)),hlava=S((0,-4,0,-5),(9,5,0,5),(18,-4,0,-5)),celist=osc(18,(-8,0,0),(-20,0,0)),predniP=walk(18,42),zadniL=walk(18,42),predniL=walk(18,-42),zadniP=walk(18,-42))
A('skret','sek',16,0,telo_=S((0,0,0,0),(5,0,-3,4),(8,0,4,-8),(16,0,0,0)),telo=S((0,0,0,0),(5,-8,0,0),(8,14,0,0),(16,0,0,0)),hlava=S((0,0,0,0),(5,22,0,0),(8,-16,0,0),(16,0,0,0)),celist=S((0,-6,0,0),(5,-52,0,0),(8,0,0,0),(16,-6,0,0)),predniP=S((0,0,0,0),(8,60,0,0),(16,0,0,0)),predniL=S((0,0,0,0),(8,60,0,0),(16,0,0,0)))
A('skret','uder',24,0,telo_=S((0,0,0,0),(8,0,-5,0),(14,0,12,0),(17,0,-5,0),(24,0,0,0)),telo=S((0,0,0,0),(8,-8,0,0),(14,26,0,0),(17,-6,0,0),(24,0,0,0)),predniP_=S((0,0,0,0),(8,0,0,0),(14,0,12,0),(17,0,0,0),(24,0,0,0)),predniL_=S((0,0,0,0),(8,0,0,0),(14,0,12,0),(17,0,0,0),(24,0,0,0)),predniP=S((0,0,0,0),(14,70,0,14),(17,10,0,20),(24,0,0,0)),predniL=S((0,0,0,0),(14,70,0,-14),(17,10,0,-20),(24,0,0,0)),zadniP_=S((0,0,0,0),(8,0,0,0),(14,0,7,0),(17,0,0,0),(24,0,0,0)),zadniL_=S((0,0,0,0),(8,0,0,0),(14,0,7,0),(17,0,0,0),(24,0,0,0)),zadniP=S((0,0,0,0),(14,-40,0,0),(17,0,0,0),(24,0,0,0)),zadniL=S((0,0,0,0),(14,-40,0,0),(17,0,0,0),(24,0,0,0)),celist=S((0,-6,0,0),(12,-56,0,0),(18,-4,0,0),(24,-6,0,0)))
A('skret','hod',18,0,hlava=S((0,0,0,0),(7,-30,0,0),(11,34,0,0),(18,0,0,0)),celist=S((0,-6,0,0),(7,-4,0,0),(10,-60,0,0),(14,-50,0,0),(18,-6,0,0)),telo=S((0,0,0,0),(7,-12,0,0),(11,12,0,0),(18,0,0,0)))
A('skret','smrt',22,0,telo=S((0,0,0,0),(7,0,0,30),(16,0,0,96),(22,0,0,90)),telo_=S((0,0,0,0),(7,0,5,0),(16,-4,-3,0),(22,-4,-4,0)),celist=S((0,-6,0,0),(10,-50,0,0),(22,-40,0,0)),predniP=S((0,0,0,0),(16,40,0,90),(22,20,0,90)),predniL=S((0,0,0,0),(16,-40,0,60),(22,-20,0,70)),zadniP=S((0,0,0,0),(16,-40,0,90),(22,-20,0,90)),zadniL=S((0,0,0,0),(16,40,0,60),(22,20,0,70)))
# --- obr
A('obr','klid',70,1,trup_=osc(70,(0,0,0),(0,-1.2,0)),trup=osc(70,(-6,0,0),(-9,0,0)),hlava=S((0,6,0,0),(22,8,12,4),(50,4,-12,-4),(70,6,0,0)),celist=osc(35,(-6,0,0),(-14,0,0)),rukaP=osc(70,(8,0,6),(12,0,9)),rukaL=osc(70,(12,0,-9),(8,0,-6)),predloktiP=osc(70,(12,0,0),(8,0,0)),predloktiL=osc(70,(8,0,0),(12,0,0)))
A('obr','chuze',36,1,trup_=S((0,0,-1.4,0),(9,0,1.4,0),(18,0,-1.4,0),(27,0,1.4,0),(36,0,-1.4,0)),trup=S((0,-14,7,4),(18,-14,-7,-4),(36,-14,7,4)),hlava=S((0,14,-5,-4),(18,14,5,4),(36,14,-5,-4)),celist=osc(18,(-6,0,0),(-18,0,0)),nohaP=walk(36,34),nohaL=walk(36,-34),rukaP=S((0,-20,0,7),(18,44,0,7),(36,-20,0,7)),rukaL=S((0,44,0,-7),(18,-20,0,-7),(36,44,0,-7)),predloktiP=osc(36,(8,0,0),(20,0,0)),predloktiL=osc(36,(20,0,0),(8,0,0)))
A('obr','uder',34,0,trup=S((0,-8,0,0),(10,22,0,0),(15,-36,0,0),(25,-33,0,0),(34,-8,0,0)),trup_=S((0,0,0,0),(10,0,4,0),(15,0,-5,0),(25,0,-5,0),(34,0,0,0)),hlava=S((0,6,0,0),(10,16,0,0),(15,34,0,0),(25,32,0,0),(34,6,0,0)),celist=S((0,-6,0,0),(8,-44,0,0),(25,-30,0,0),(34,-6,0,0)),rukaP=S((0,8,0,6),(10,172,0,-6),(15,86,0,0),(25,83,0,0),(34,8,0,6)),rukaL=S((0,8,0,-6),(10,172,0,6),(15,86,0,0),(25,83,0,0),(34,8,0,-6)),predloktiP=S((0,10,0,0),(10,42,0,0),(15,0,0,0),(34,10,0,0)),predloktiL=S((0,10,0,0),(10,42,0,0),(15,0,0,0),(34,10,0,0)))
A('obr','hod',26,0,trup=S((0,-8,0,0),(9,6,-32,0),(14,-20,26,0),(26,-8,0,0)),rukaP=S((0,8,0,6),(9,-60,0,40),(14,118,0,0),(18,70,0,0),(26,8,0,6)),predloktiP=S((0,10,0,0),(9,74,0,0),(14,10,0,0),(26,10,0,0)),hlava=S((0,6,0,0),(9,8,26,0),(14,18,-22,0),(26,6,0,0)),celist=S((0,-6,0,0),(13,-44,0,0),(26,-6,0,0)))
ANIM[('obr','sek')]=(22,0,ANIM[('obr','hod')][2]); A('obr','rev',44,0,trup=S((0,-8,0,0),(10,-24,0,0),(18,16,0,0),(36,14,0,0),(44,-8,0,0)),hlava=S((0,6,0,0),(10,-10,0,0),(18,34,0,0),(24,34,12,0),(30,34,-12,0),(36,30,0,0),(44,6,0,0)),celist=S((0,-6,0,0),(16,-58,0,0),(36,-54,0,0),(44,-6,0,0)),rukaP=S((0,8,0,6),(18,-20,0,70),(36,-20,0,66),(44,8,0,6)),rukaL=S((0,8,0,-6),(18,-20,0,-70),(36,-20,0,-66),(44,8,0,-6)),predloktiP=S((0,10,0,0),(18,70,0,0),(36,66,0,0),(44,10,0,0)),predloktiL=S((0,10,0,0),(18,70,0,0),(36,66,0,0),(44,10,0,0)))
A('obr','smrt',44,0,trup=S((0,-8,0,0),(12,-34,0,8),(24,-28,0,-6),(38,-70,0,0),(44,-68,0,0)),trup_=S((0,0,0,0),(12,0,-8,0),(24,0,-9,0),(38,0,-9,0),(44,0,-10,0)),hlava=S((0,6,0,0),(12,-16,0,10),(24,30,0,-10),(38,40,0,0),(44,36,0,0)),celist=S((0,-6,0,0),(20,-50,0,0),(44,-30,0,0)),rukaP=S((0,8,0,6),(12,60,0,10),(38,150,0,40),(44,150,0,44)),rukaL=S((0,8,0,-6),(12,50,0,-10),(38,150,0,-40),(44,150,0,-44)),nohaP=S((0,0,0,0),(12,-14,0,6),(38,-40,0,8),(44,-44,0,8)),nohaL=S((0,0,0,0),(12,-14,0,-6),(38,-40,0,-8),(44,-44,0,-8)))
# --- strážce kolosu (pohyby jako obr, jen těžší)
for a,f in(('klid',1),('chuze',1),('uder',1),('hod',1),('sek',1),('rev',1),('smrt',1)): ANIM[('strazce',a)]=(ANIM[('obr',a)][0],ANIM[('obr',a)][1],{b:[(t,(x+(8 if b=='trup' and a!='smrt' else -6 if b=='hlava' else 0),y,z)) for t,(x,y,z) in v] if b!='celist' else [(t,(x*.4,y,z)) for t,(x,y,z) in v] for b,v in ANIM[('obr',a)][2].items()})
# --- bomba
A('bomba','klid',60,1,viko=S((0,0,0,0),(60,0,90,0)),viko_=osc(60,(0,0,0),(0,1.4,0)))
A('bomba','rev',40,0,telo=S((0,0,0,0),(5,0,0,2),(10,0,0,-2),(15,2,0,0),(20,-2,0,0),(25,0,0,3),(30,0,0,-3),(40,0,0,0)),viko_=S((0,0,0,0),(20,0,7,0),(40,0,0,0)),viko=S((0,0,0,0),(40,0,360,0)))

# --- strážci staveb: společný základ + vlastní povaha
LIDE=('posadka','bandita','hvezdar','lesni','skritek','samuraj','kamenak','krystalak','gladiator','duch','mumie','ozareny','potapec')
for m in LIDE:
    st=m in('kamenak','gladiator')
    for a in('klid','chuze','sek','smrt'):
        n,lp,tr=ANIM[('ledovak',a)]; tr={('zbran' if b=='kopi' else b):v for b,v in tr.items()}
        if not st and a=='klid': tr['rukaL']=osc(60,(0,0,-5),(4,0,-8))
        if not st and a=='chuze': tr['rukaL']=S((0,30,0,-6),(14,-26,0,-6),(28,30,0,-6))
        if a=='klid': tr['zbran']=osc(60,(6,0,0),(2,0,0))
        if a=='chuze': tr['zbran']=osc(28,(8,0,0),(0,0,0))
        if a=='sek': tr['zbran']=S((0,6,0,0),(6,24,0,0),(9,-50,0,0),(13,-54,0,0),(18,6,0,0))
        ANIM[(m,a)]=(n,lp,dict(tr))
def U(m,a,**t): ANIM[(m,a)][2].update({k.replace('_','+') if k.endswith('_') else k:v for k,v in t.items()})
U('mumie','klid',rukaP=osc(60,(76,0,4),(70,0,6)),rukaL=osc(60,(66,0,-4),(74,0,-6)),zbran=osc(60,(-46,0,0),(-40,0,0)),hlava=S((0,0,0,10),(30,4,8,-8),(60,0,0,10)))
U('mumie','chuze',rukaP=osc(28,(80,0,4),(70,0,6)),rukaL=osc(28,(68,0,-4),(78,0,-6)),zbran=osc(28,(-50,0,0),(-42,0,0)),trup=S((0,-4,8,6),(14,-4,-8,-6),(28,-4,8,6)),nohaP=walk(28,22),nohaL=walk(28,-22))
U('posadka','klid',hlava=S((0,0,0,0),(18,0,0,14),(22,0,0,-6),(26,0,0,12),(60,0,0,0)),trup=osc(60,(-4,0,3),(-8,0,-3)))
U('hvezdar','chuze',nohaP=walk(28,16),nohaL=walk(28,-16),trup=osc(28,(-4,3,0),(-4,-3,0)))
U('samuraj','klid',trup=osc(60,(-6,-14,0),(-8,-14,0)),rukaP=osc(60,(38,0,-8),(42,0,-8)),rukaL=osc(60,(44,-30,10),(48,-30,10)),zbran=osc(60,(4,0,0),(0,0,0)),hlava=osc(60,(4,14,0),(6,14,0)))
U('samuraj','sek',trup=S((0,-6,-14,0),(6,8,30,0),(9,-20,-34,0),(13,-16,-28,0),(18,-6,-14,0)),rukaP=S((0,38,0,-8),(6,150,0,-20),(9,46,0,10),(13,30,0,10),(18,38,0,-8)),rukaL=S((0,44,-30,10),(6,140,-20,30),(9,40,-30,0),(18,44,-30,10)),zbran=S((0,4,0,0),(6,-10,0,0),(9,-30,0,0),(13,-36,0,0),(18,4,0,0)))
for m in('duch',):
    for a in('klid','chuze'): n=ANIM[(m,a)][0]; U(m,a,trup_=osc(n,(0,2,0),(0,5,0)),ocas=osc(n,(-8,0,-5),(-16,0,5)),ocas2=osc(n,(-14,0,8),(-24,0,-8)),rukaL=osc(n,(50,0,-6),(58,0,-8)),lucerna=osc(n,(-44,0,10),(-60,0,-10)))
    U('duch','chuze',trup=osc(28,(-16,0,0),(-20,0,0)),hlava=osc(28,(14,0,0),(18,0,0)))
    ANIM[('duch','smrt')]=(24,0,dict(trup_=S((0,0,2,0),(24,0,26,0)),trup=S((0,0,0,0),(24,0,300,0)),rukaP=S((0,10,0,8),(10,40,0,90),(24,60,0,120)),rukaL=S((0,50,0,-6),(10,40,0,-90),(24,60,0,-120)),hlava=S((0,0,0,0),(24,34,0,0)),ocas=S((0,-10,0,0),(24,-30,0,0))))
U('skritek','chuze',trup_=osc(14,(0,-.5,0),(0,2.6,0)),trup=S((0,0,6,9),(14,0,-6,-9),(28,0,6,9)),hlava=S((0,0,0,-9),(14,0,0,9),(28,0,0,-9)),nohaP=walk(28,50),nohaL=walk(28,-50)); U('skritek','klid',hlava=S((0,0,0,0),(15,0,12,9),(45,0,-12,-9),(60,0,0,0)))
ANIM[('skritek','smrt')]=(20,0,dict(trup=S((0,0,0,0),(8,-20,0,0),(16,-88,0,0),(20,-86,0,0)),trup_=S((0,0,0,0),(8,0,3,0),(16,0,-6,0),(20,0,-6,0)),nohaP=S((0,0,0,0),(16,-80,0,0),(20,-76,0,0)),nohaL=S((0,0,0,0),(16,-70,0,0),(20,-76,0,0)),nohaP_=S((0,0,0,0),(16,0,-5,0),(20,0,-5,0)),nohaL_=S((0,0,0,0),(16,0,-5,0),(20,0,-5,0)),rukaP=S((0,10,0,8),(16,0,0,80),(20,0,0,76)),rukaL=S((0,0,0,-8),(16,0,0,-80),(20,0,0,-76))))
U('lesni','klid',trup=osc(60,(-3,0,2),(-5,0,-2))); U('potapec','klid',trup_=osc(60,(0,0,0),(0,1.4,0)),rukaL=osc(60,(14,0,-16),(4,0,-24)))
Q=S((0,0,0,0),(40,0,0,180),(80,0,0,360))
A('stroj','klid',80,1,trup_=osc(8,(0,0,0),(0,.3,0)) if False else S(*[(t,0,(t//5)%2*.5,0) for t in range(0,81,5)]),hlava=S((0,0,0,0),(14,0,26,0),(40,0,26,0),(44,0,-24,0),(70,0,-24,0),(80,0,0,0)),ozub=Q,rukaP=osc(80,(4,0,6),(8,0,8)),rukaL=osc(80,(8,0,-8),(4,0,-6)))
A('stroj','chuze',20,1,trup_=S((0,0,0,0),(5,0,1.6,0),(10,0,0,0),(15,0,1.6,0),(20,0,0,0)),trup=S((0,-6,0,5),(10,-6,0,-5),(20,-6,0,5)),nohaP=walk(20,34),nohaL=walk(20,-34),rukaP=S((0,-20,0,6),(10,40,0,6),(20,-20,0,6)),rukaL=S((0,40,0,-6),(10,-20,0,-6),(20,40,0,-6)),ozub=S((0,0,0,0),(10,0,0,180),(20,0,0,360)),hlava=osc(10,(6,0,-3),(6,0,3)))
A('stroj','sek',18,0,trup=S((0,0,0,0),(6,14,0,0),(9,-26,0,0),(13,-20,0,0),(18,0,0,0)),rukaP=S((0,6,0,6),(6,160,0,0),(9,60,0,0),(13,54,0,0),(18,6,0,6)),rukaL=S((0,6,0,-6),(6,160,0,0),(9,60,0,0),(13,54,0,0),(18,6,0,-6)),hlava=S((0,0,0,0),(6,10,0,0),(9,20,0,0),(18,0,0,0)))
A('stroj','smrt',30,0,trup=S((0,0,0,0),(5,0,0,8),(10,0,0,-8),(15,0,0,8),(22,-30,0,0),(26,-62,0,0),(30,-58,0,0)),trup_=S((0,0,0,0),(15,0,1,0),(26,0,-8,0),(30,0,-8,0)),hlava=S((0,0,0,0),(10,0,180,0),(20,0,360,0),(30,30,360,20)),rukaP=S((0,6,0,6),(12,-30,0,60),(26,90,0,30),(30,80,0,40)),rukaL=S((0,6,0,-6),(12,-30,0,-60),(26,90,0,-30),(30,80,0,-40)),ozub=S((0,0,0,0),(30,0,0,720)))

def sample(keys,t):
    if t<=keys[0][0]: return np.array(keys[0][1],float)
    for (a,u),(b,v) in zip(keys,keys[1:]):
        if t<=b: q=(t-a)/(b-a); q=.5-.5*math.cos(math.pi*q); return np.array(u,float)*(1-q)+np.array(v,float)*q
    return np.array(keys[-1][1],float)
BY={}
for k in B: BY.setdefault(k.mob,[]).append(k)
def pose(mob,anim,t):
    """-> {kost:(M,T)}: p_svět = M @ (p - kloub) + T (jednotky postavy)"""
    tr=ANIM.get((mob,anim),(1,0,{}))[2]; R={}
    for k in BY[mob]:
        r=sample(tr[k.name],t) if k.name in tr else np.zeros(3); p=sample(tr[k.name+'+'],t) if k.name+'+' in tr else np.zeros(3); L=E(*np.radians(r)); pv=np.array(k.pv,float)
        if k.parent in R: PM,PT=R[k.parent]; pp=np.array(next(q.pv for q in BY[mob] if q.name==k.parent),float); R[k.name]=(PM@L,PM@(pv+p-pp)+PT)
        else: R[k.name]=(L,pv+p)
    return R
def cellv(mob,anim,t,W=230,H=260,S=None,yaw=32,pitch=8,bg=((96,120,150),(150,170,185))):
    from view2 import quads
    hgt={'kral':98,'ledovak':70,'skret':44,'obr':92,'strazce':88,'bomba':68,'minibomba':24,'rampouch':46,'balvan':30,'hrot':50,'srdce':50}.get(mob,66); S=S or H*.8/hgt
    V=View(W,H,S,yaw=yaw,pitch=pitch,bg=bg)
    for k in BY[mob]:
        M_,T=pose(mob,anim,t)[k.name]
        zb=hasattr(k,'item'); sub='i3d/' if zb else 'boss/'
        if zb: M_=M_@rotm('x',-math.pi/2)@rotm('y',math.pi/2); T=T+M_@np.array([0,13*WS,0.])
        if k.it.id not in QC: QC[k.it.id]=quads('squarestar:item/'+sub+k.it.id)[0]
        for o,u,v,n,tx,em in QC[k.it.id]:
            nn=M_@n; br=1. if em else .58+.30*max(0,nn@np.array([-.35,.85,-.45]))+.17*max(0,nn@np.array([.6,.2,-.75]))+.05; zs=32*(WS if zb else 1); V.quad(M_@(o*zs)+T,M_@(u*zs),M_@(v*zs),nn,tx,min(1.08,br),(W/2,H*.93))
    return V.image()
QC={}; WS=1.0
def sheetb(rows,out,**k):
    ims=[[cellv(*c[:3],**{**k,**(c[3] if len(c)>3 else {})}) for c in r] for r in rows]; W,H=ims[0][0].size; o=Image.new('RGB',(W*max(map(len,ims)),H*len(ims)))
    for j,r in enumerate(ims):
        for i,im in enumerate(r): o.paste(im,(i*W,j*H))
    o.save(out)
def mark(id):
    f=f'{RP}/models/item/boss/{id}.json'; m=json.load(open(f))
    for e in m['elements']:
        for v in e['faces'].values(): v['tintindex']=0
    json.dump(m,open(f,'w')); json.dump({'model':{'type':'minecraft:model','model':f'squarestar:item/boss/{id}','tints':[{'type':'minecraft:custom_model_data','index':0,'default':16777215}]}},open(f'{RP}/items/{id}.json','w'))
if __name__=='__main__':
    for k in B:
        if hasattr(k,'item'): continue
        k.it.b=[b for b in k.it.b if b[3]>.1]; k.done(); k.it.write(items=True,sub='boss'); mark(k.it.id)
    L=[]
    for m,ks in BY.items():
        for k in ks: L.append('B %s %s %s %g %g %g'%(m,k.name,k.parent,*k.pv)+(' '+k.item if hasattr(k,'item') else ''))
    for (m,a),(n,lp,tr) in ANIM.items():
        L.append(f'A {m} {a} {n} {lp}')
        for b,v in tr.items(): L.append('K %s %s'%(b,' '.join('%g,%.4g,%.4g,%.4g'%(t,*p) for t,p in v)))
    open(OUT,'w').write('\n'.join(L)+'\n')
    sheetb([[('kral','klid',0),('kral','klid',0,{'yaw':200}),('ledovak','klid',0),('skret','klid',0)],[('obr','klid',0),('obr','klid',0,{'yaw':205}),('strazce','klid',0),('bomba','klid',0)]],'/tmp/npc3d/boss.png',W=300,H=340)
    print(len(B),'kostí')
