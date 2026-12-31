# Nábytek do survivalu (3D bloky). python3 nabytek.py [nahled.png]  (potřebuje /tmp/npc3d; předek = -z, blok = x,z -16..16, y 0..32, postel sahá do z 48)
import sys; sys.path.insert(0,'/tmp/npc3d')
from items3d import *
PREV=len(sys.argv)>1; N=[]; LIVE={}
FUR={**{k:v for k,v in ITEM.items()},'gui':{'rotation':[25,205,0],'scale':[.62]*3}}
def n(id): s=It('nab_'+id,disp=FUR); s.maxs=1.4; N.append(s); return s
def T(c='#f2f2f2',k=.7): m=Mat(c if not PREV else {'#f2f2f2':'#e8743b','#dcdcdc':'#cf6430'}.get(c,c),'cloth',k); m.tint=True; return m    # látka: v balíčku bílá, barví ji server (16 barev)
CL,CL2=T(),T('#dcdcdc'); OAK=Mat('#b98a52','wood',.9); DWD=Mat('#6b4426','wood',.9); PALE=Mat('#e6dfd6','cloth',.4); CHR=Mat('#2f3340','cloth',.7); GR=Mat('#3f9a45','cloth',1.1); GR2=Mat('#2f7d3a','cloth',1.1); TERR=Mat('#c4683c','cloth',.9); WHT=Mat('#f3f5f8','cloth',.45); PIL=Mat('#fbfbff','cloth',.4)
def rc(t,x,y,w,h,c):
    for j in range(h):
        for i in range(w): put(t,x+i,y+j,c)
def legs(s,x,z,h,m,w=3,y=0): [s.sym(x,y,q,w,h,w,m) for q in(-z-w,z)]
# --- sezení ---
s=n('zidle'); legs(s,8.4,8.4,13,OAK); s.c(13,24,2.4,24,OAK); s.c(15.4,21,2.2,21,CL); s.sym(8.6,15,8.6,3,25,3,OAK); s.box(-9,34,9,18,5,2.2,OAK); s.box(-9,27,9,18,4,2.2,OAK); s.box(-9,20.6,9,18,3.4,2.2,OAK)
s=n('kreslo'); s.sym(10,0,-12,3,3,3,DWD); s.sym(10,0,10,3,3,3,DWD); s.box(-14,3,-13,28,8,28,CL2); s.box(-9.6,11,-13.6,19.2,5.6,22,CL); s.sym(9.6,9,-13.4,5.4,14,27,CL); s.box(-14.8,9,8,29.6,26,7,CL); s.box(-8,17,4.6,16,11,4,CL2,('x',-10,(0,17,8)))
for v,(l,r) in {'':(1,1),'_l':(1,0),'_r':(0,1),'_m':(0,0)}.items():     # l = opěrka u -x, r = u +x
    s=n('pohovka'+v); a=-15 if l else -16; b=15 if r else 16
    for q,on in((-14,l),(11,r)):
        if on: s.box(q,0,-12,3,3,3,DWD); s.box(q,0,11,3,3,3,DWD)
    s.box(a,3,-13,b-a,8,28,CL2); s.box(a,9,8,b-a,24,7,CL); A=-10 if l else -15.8; Bb=10 if r else 15.8; s.box(A,11,-14,Bb-A,5.4,22,CL); s.box(A+.4,17,4.6,Bb-A-.8,12,4.4,CL,('x',-9,(0,17,8)))
    if l: s.box(-15.6,9,-13.6,5.6,13,28,CL)
    if r: s.box(10,9,-13.6,5.6,13,28,CL)
    if v in('','_l'): s.box(-8.6 if l else -13,17.4,.4,9,9,3.4,Mat('#ffd24a','cloth',.8),('z',14,(-4,21,2)))
s=n('barovka'); s.oct(0,2,9,STEEL); s.oct(2,20,1.8,STEEL); s.oct(9,1.4,6.4,STEEL); s.oct(22,2,8.6,STEEL); s.oct(24,3.4,9.4,CL)
s=n('zidle_herni'); [s.box(-1.5,1.4,-12,3,2.2,24,CHR,('y',a,(0,0,0))) for a in(0,45,-45)]; s.box(-12,1.38,-1.5,24,2.2,3,CHR); s.sym(9.4,0,-1.4,2.4,2.6,2.8,BLK); s.box(-1.4,0,-12,2.8,2.6,2.4,BLK); s.box(-1.4,0,9.6,2.8,2.6,2.4,BLK); s.oct(3,9,2,STEEL); s.c(12,22,22,4.4,BLK) if 0 else s.box(-10.6,12,-11,21.2,4.6,22,BLK); s.box(-6,15,-11.6,12,2.4,21,CL); s.sym(10.4,15,-7,3.4,9,3,CHR); s.sym(9.8,24,-9,4.4,2,15,BLK)
R=('x',-9,(0,16,9)); s.box(-9.6,16,7,19.2,34,4.4,BLK,R); s.box(-5,18,6.2,10,29,2,CL,R); s.sym(9,24,6,2.4,18,4,CL2,R); s.box(-5,42,5,10,5,2.6,CHR,R)
# --- stoly ---
s=n('stul'); s.b=[]; s.box(-16,28,-16,32,4,32,OAK); s.box(-16,25.4,-16,32,2.6,32,DWD)
for k,(x,z) in enumerate(((12,-16),(12,12),(-16,12),(-16,-16))): s=n(f'stul_noha{k}'); s.box(x,0,z,4,25.6,4,OAK); s.box(x-.3,0,z-.3,4.6,2,4.6,DWD)
s=n('stolek'); s.sym(9,0,-13,3,11,3,DWD); s.sym(9,0,10,3,11,3,DWD); s.box(-12,4,-12,24,1.6,24,OAK); s.box(-15,11,-15,30,3,30,OAK); s.box(-9,14,-7,10,1.2,13,Mat('#d4483b','cloth')); s.box(-8.4,15.2,-6.4,9,1.2,12,WHT); s.oct(14,4.6,2.2,WHT,cx=8,cz=4); s.box(10,15.2,3.2,2.2,2.4,1.6,WHT)
s=n('nocni_stolek'); s.sym(8.6,0,-11,3,5,3,DWD); s.sym(8.6,0,8,3,5,3,DWD); s.box(-12,5,-11.6,24,17,24,OAK); s.box(-13,22,-12.6,26,2.4,26,DWD); [(s.box(-10.4,y,-12.4,20.8,6.6,1.2,PALE),s.oct(-13.6,1.4,1.5,BRASS,'z',cy=y+3.3)) for y in(6.4,14)]
s.box(5,24.4,-4,1.6,9,1.6,BRASS) if 0 else None
s=n('psaci_stul'); s.box(-16,24,-15,32,3,31,DWD); s.box(-15,0,-13,9,24,27,CHR); [s.box(-14,y,-13.8,7,6,1,STEEL) for y in(2,9.4,16.8)]; s.box(11,0,-13,3,24,3,STEEL); s.box(11,0,11,3,24,3,STEEL)
SCR=G('#10203a'); s.c(27,9,6,1.2,STEEL) if 0 else s.box(-5,27,4,10,1.2,7,STEEL); s.box(-1.2,28,7,2.4,6,2,STEEL); s.box(-13,33,5,26,17,2.4,BLK); s.box(-12,34,4.4,24,15,.8,SCR); s.box(-9,27,-10,14,1.4,6,CHR,up=lambda t,w,h,_:[put(t,x,y,('#ff5ab0','#5ad1ff','#7dff9a')[(x+y)%3]) for x in range(1,w-1) for y in range(1,h-1) if (x+y)%2]); s.box(8,27,-9,3,1.6,4.4,WHT)
def code(i,b,sd,k,t):
    if b[6] is SCR and sd=='north':
        for r in range(2,13,2): L=(r*5+3)%11+5; rc(t,2+(r%4),r,min(L,max(0,(k*3-r*2)%60)),1,('#5cff8a','#5ad1ff','#ffb84b','#ff7ac0')[r//2%4])
        if k%4<2: rc(t,2,13,2,1,'#ffffff')
    return t
LIVE['psaci_stul']=(16,code,4)
# --- úložiště ---
s=n('skrin'); s.box(-15,0,-10,30,3,24,DWD); s.box(-15.6,3,-11,31.2,56,26,OAK); s.box(-16,59,-12,32,4,28,DWD)
for q in(-1,1): x=-14.6 if q<0 else .4; s.box(x,5,-12.2,14.2,52,1.6,PALE); s.box(x+2,8,-12.8,10.2,20,1,OAK); s.box(x+2,31,-12.8,10.2,23,1,OAK); s.box(-2.4 if q<0 else 1.4,27,-14,1,8,1.8,BRASS)
s=n('knihovna'); s.box(-16,0,-4,32,32,20,OAK) if 0 else s.box(-16,0,12,32,32,4,DWD); s.box(-16,0,-6,2.6,32,18,OAK); s.box(13.4,0,-6,2.6,32,18,OAK); [s.box(-13.4,y,-6,26.8,2.2,18,OAK) for y in(0,14.6,29.8)]
import random as _r; q=_r.Random(4)
for y in(2.2,16.8):
    x=-13
    while x<9.5:
        w=q.choice((2.2,2.8,3.4)); h=q.uniform(8,11.6); s.box(x,y,q.uniform(-4,-2),w,h,11,Mat(q.choice(('#c8443a','#3a6fc8','#3fa05a','#e0a52e','#7a4ab8','#d8d2c4','#e0743a')),'cloth',.8)); x+=w+.1
s.box(10.2,16.8,-3,3,5,3,TERR); s.box(9.6,21,-3.6,4.2,4,4.2,GR)
s=n('lednice'); s.box(-14,0,-11,28,62,26,M('#dfe5ec',.6)); s.box(-13.6,2,-13,27.2,36,2.2,M('#eef2f7',.5)); s.box(-13.6,39.4,-13,27.2,21.6,2.2,M('#eef2f7',.5)); s.box(9.4,18,-15,1.8,16,2,STEEL); s.box(9.4,42,-15,1.8,12,2,STEEL); s.box(-9,46,-13.5,7,6,.8,G('#5ad1ff')); s.box(-8,24,-13.5,5,5,.7,Mat('#ffd84a')); s.box(-2,28,-13.5,4,3,.7,Mat('#ff6a5a')); s.box(-6,31,-13.5,3,3,.7,Mat('#6ad07a'))
# --- světla ---
SH=G('#ffeec0'); SHO=Mat('#e6dcc4','cloth',.5)
for v,L in(('',SHO),('_on',SH)):
    s=n('lampa'+v); s.oct(0,2.4,8,CHR); s.oct(2.4,42,1.3,BRASS); s.oct(42,14,9.6,L); s.oct(41,1.4,10,BRASS); s.oct(55.6,1.4,8,BRASS); s.box(6,33,-.4,.8,9,.8,BRASS)
    s=n('lampicka'+v); s.oct(0,2,6,DWD); s.oct(2,3,4.2,CL); s.oct(5,5,5.4,CL); s.oct(10,3,2.4,BRASS); s.oct(13,10,7.4,L); s.oct(12.4,1.2,7.8,BRASS)
    s=n('lustr'+v); s.oct(30,2,5,BRASS); s.box(-.7,18,-.7,1.4,12.4,1.4,BRASS); s.oct(15,3.4,3.4,BRASS)
    for x,z in((11,0),(-11,0),(0,11),(0,-11)): s.box(min(0,x)-.8 if x else -.8,15.6,min(0,z)-.8 if z else -.8,abs(x)+1.6 if x else 1.6,1.6,abs(z)+1.6 if z else 1.6,BRASS); s.oct(16.8,1.2,3,BRASS,cx=x,cz=z); s.oct(18,6,2.4,L,cx=x,cz=z)
for v in('','_on'):
    s=n('krb'+v); ST=Mat('#9aa0a8','plain',.8); s.box(-16,0,-2,8,26,18,ST); s.box(8,0,-2,8,26,18,ST); s.box(-8,0,12,16,26,4,DK); s.box(-8,20,-2,16,6,14,ST); s.box(-16,0,-7,32,2.6,24,DK); s.box(-16.0,26,-6,32,4,22,DWD); s.box(-6.4,2.6,2,12.8,3,3.4,DWD); s.box(-5,2.6,6.4,10,3,3.4,DWD); s.box(-4,5.4,4,9,3,3.2,DWD,('y',22,(0,6,5)))
    if v: FL=G('#ff9a2a',1); FL.fire=1; s.box(-7,3,3,14,17,.02,FL); s.box(-7,3,7,14,15,.02,FL); s.box(-7.4,2.4,1,14.8,.8,9,G('#ff6a1a'))
def fire(i,b,sd,k,t):
    if getattr(b[6],'fire',0):
        h,w=t.shape[:2]; t[...,3]=0
        for x in range(w):
            H=h*(.45+.28*math.sin(x*1.3+k*math.pi/4)+.22*math.sin(x*.7-k*math.pi/2+i))*(1-abs(x-w/2+.5)/w*.9)
            for y in range(h):
                e=(h-1-y)/max(1,H)
                if e<1: t[y,x]=list(hx('#fff3a8' if e<.3 else '#ffc83a' if e<.55 else '#ff8a22' if e<.8 else '#e0481a'))+[255]
    return t
LIVE['krb_on']=(8,fire,3)
# --- elektronika a dekorace ---
TV=G('#0e2038'); OFF=Mat('#15161d','metal',.6)
for v,L in(('',OFF),('_on',TV)):
    s=n('televize'+v); s.box(-16,0,-7,32,8,18,DWD); s.sym(1,1.4,-7.6,13.6,5,1,PALE); s.box(-5,8,-1,10,1.4,6,BLK); s.box(-1.4,9,1,2.8,3,2,BLK); s.box(-15.4,11,0,30.8,19.6,2.6,BLK); s.box(-14.6,11.9,-.6,29.2,17.8,.8,L)
def tv(i,b,sd,k,t):
    if b[6] is TV and sd=='north':
        h,w=t.shape[:2]
        for y in range(h):
            for x in range(w): t[y,x,:3]=hx('#1a1440')*(1-y/h)+hx('#e0683a')*(y/h)
        for a,c in((5,3),(12,5),(20,2),(25,6),(9,8)): put(t,(a+k//4)%w,c,'#ffffff')
        rc(t,0,h-4,w,4,'#8a3018'); X=k*2-3; rc(t,X,h-8+(k%4<2),5,2,'#e8ecf2'); rc(t,X+1,h-10+(k%4<2),3,2,'#5ad1ff'); [rc(t,X+o,h-6,1,1,'#22232b') for o in(0,4)]; rc(t,21,2,5,5,'#ffb27a')
    return t
LIVE['televize_on']=(16,tv,4)
WAT=G('#2f8fe0'); WAT.aq=1; s=n('akvarium'); s.box(-16,0,-10,32,8,22,DWD); s.box(-15,8,-9,30,21,20,WAT); s.box(-16,29,-10,32,3,22,CHR); s.box(-15,8,-9.6,30,2.6,1,Mat('#e6cf8a','plain')); s.sym(14.4,8,-10,1.6,21,1.6,CHR); s.sym(14.4,8,10.4,1.6,21,1.6,CHR)
def aq(i,b,sd,k,t):
    if getattr(b[6],'aq',0) and sd in('north','south','west','east'):
        h,w=t.shape[:2]
        for y in range(h): t[y,:,:3]=hx('#7fd0ff')*(1-y/h)+hx('#1a5fb0')*(y/h)
        rc(t,0,h-3,w,3,'#e6cf8a')
        for x in(3,w-6): [put(t,x+(1 if (y+k//2)%4<2 else 0),h-3-y,'#3fc060') for y in range(1,9)]
        for a,y,c,d in((0,5,'#ff8a2a',1),(w//2,11,'#ffe04a',-1),(w-4,8,'#ff5a8a',1)): x=int(a+d*k*w/16)%w; [put(t,(x+q)%w,y,c) for q in range(3)]; put(t,(x-d)%w if d>0 else (x+3)%w,y-1,c); put(t,(x+(2 if d>0 else 0))%w,y,'#1a1a22')
        put(t,w//2+3,h-4-(k%14),'#dff6ff'); put(t,6,h-4-((k+6)%14),'#dff6ff')
    return t
LIVE['akvarium']=(16,aq,5)
s=n('kvetinac'); s.oct(0,9,6.6,TERR); s.oct(8,2.6,7.6,TERR); s.oct(9.4,1.4,6,Mat('#4a3020','plain')); s.oct(10,12,1.1,DWD)
for k,(a,y,l) in enumerate(((0,20,11),(45,24,9),(-45,17,10))): s.box(-l-2,y,-2.6,l+2,1,5.2,GR if k%2 else GR2,('z',-22,(0,y,0))) if a==0 else s.box(-2.6,y,-l-2,5.2,1,l+2,GR,('x',22 if k%2 else 30,(0,y,0))); s.box(0,y+2,-2.6,l+2,1,5.2,GR2 if k%2 else GR,('z',24,(0,y+2,0))) if a!=45 else s.box(-2.6,y+1,0,5.2,1,l+2,GR2,('x',-24,(0,y+1,0)))
s.box(-3,22,-3,6,7,6,GR2,('y',45,(0,24,0)))
s=n('hodiny'); s.box(-9,0,-8,18,8,18,DWD); s.box(-7.4,8,-6.4,14.8,34,15,OAK); PEN=Mat('#3a2618'); PEN.pen=1; s.box(-5,11,-7,10,28,.8,PEN); s.box(-9,42,-8,18,17,18,DWD); s.box(-6.6,59,-6,13.2,3,14,DWD); s.oct(-8.8,1,6.6,WHT,'z',cy=50.4); s.box(-.5,50,-9.6,1,5,1,BLK); s.box(0,50,-9.6,4,1,1,BLK)
def pen(i,b,sd,k,t):
    if getattr(b[6],'pen',0) and sd=='north':
        x=4.5+3*math.sin(k*math.pi/8)
        for y in range(1,20): put(t,int(round(4.5+(x-4.5)*y/20)),y,'#d9a441')
        rc(t,int(round(x))-1,20,4,4,'#ffd05a'); rc(t,int(round(x)),21,1,1,'#fff2b0')
    return t
LIVE['hodiny']=(16,pen,2)
# --- kuchyň a koupelna ---
WORK=Mat('#3a3d47','plain',.6)
def cab(s,doors=1):
    s.box(-16,0,-12,32,3,28,CHR); s.box(-16,3,-13,32,25,29,PALE); s.box(-16,28,-15,32,4,31,WORK)
    if doors: [ (s.box(x,5,-14,14.4,21,1.2,WHT),s.box(h,19,-15,1.2,5,1.2,STEEL)) for x,h in((-15.2,-2.8),(.8,1.6))]
s=n('linka'); cab(s); s.oct(32,5,2.6,TERR,cx=9,cz=4) if 0 else None
s=n('drez'); cab(s); s.b=s.b[:2]+s.b[3:]; s.box(-16,28,-15,32,4,5,WORK); s.box(-16,28,9,32,4,7,WORK); s.box(-16,28,-10,5,4,19,WORK); s.box(11,28,-10,5,4,19,WORK); s.box(-11,27.4,-10,22,1.4,19,STEEL); s.box(-9,28.6,-8,18,1.2,15,G('#5ab8ff',150)); s.box(-1.2,32,10,2.4,9,2.4,STEEL); s.box(-1.2,40,2,2.4,2,9,STEEL); s.box(-1,37.6,2,2,2.6,2,STEEL); s.sym(3.4,32,10.4,1.8,3,1.8,STEEL)
s=n('sporak'); cab(s,0); s.box(-14,4,-14.2,28,16,1.4,BLK); s.box(-11,7,-14.8,22,9,1,G('#ff8a3a')); s.box(-12,18,-16,24,1.4,1.4,STEEL); [s.oct(-15.4,1.6,1.7,STEEL,'z',cx=x,cy=24.6) for x in(-11,-4,4,11)]; s.box(-15,32,-13,30,.8,27,BLK); [(s.oct(32.4,.8,4.6,G('#ff5a2a'),cx=x,cz=z),s.oct(32.5,.9,3,BLK,cx=x,cz=z)) for x,z in((-7,-6),(7,-6),(-7,7),(7,7))]
s=n('umyvadlo'); s.box(-3,0,1,6,20,8,WHT); s.box(-13,20,-11,26,8,25,WHT); s.box(-10,27.4,-8,20,.9,16,G('#5ab8ff',160)); s.box(-13,28,-11,26,1.6,3,WHT); s.box(-13,28,8,26,1.6,6,WHT); s.sym(10,28,-8,3,1.6,16,WHT); s.box(-1.2,29.6,10,2.4,6,2.4,STEEL); s.box(-1.2,34.6,3,2.4,2,8,STEEL)
s=n('zachod'); s.box(-6,0,-6,12,8,16,WHT); s.box(-9,8,-12,18,5,22,WHT); s.box(-9.6,13,-12.6,19.2,2,22,WHT); s.box(-5.6,14.6,-8.6,11.2,.7,13,G('#8ad4ff',190)); s.box(-10,11,9,20,19,6.6,WHT); s.box(-10.6,30,8.4,21.2,2,7.6,WHT); s.box(4,31.6,10,3,1,3,STEEL)
s=n('truhlar'); s.sym(11,0,-14,4,24,4,DWD); s.sym(11,0,10,4,24,4,DWD); s.box(-13,6,-13,26,2,26,OAK); s.box(-16,24,-16,32,6,32,OAK); s.box(-16.2,22,-12,32.4,2.2,24,DWD); s.box(-11,30,-8,18,.8,3,STEEL,('y',18,(-2,30,-6))); s.box(5,30,-10,6,3,5,DWD,('y',18,(8,30,-8))); s.box(2,30,4,2.4,2.4,12,DWD,('y',-24,(3,30,10))); s.box(0,30,1,7,4,4,IRON,('y',-24,(3,30,10))); s.box(-12,30,3,9,1,10,Mat('#4aa0e0','cloth'),('y',-12,(-8,30,8))); s.sym(4,8,-8,7,7,14,OAK)
# --- postele (celé obalí obyčejnou postel, která je uvnitř a na které se opravdu spí) ---
def bed(s,frame,h=6): s.box(-16.3,h,-16.4,32.6,12.2-h,64.6,frame); s.box(-16.2,12,-16.3,32.4,6.4,64.3,WHT); s.box(-16.8,9,-16.9,33.6,10.4,43,CL); s.box(-16.8,18.6,18,33.6,1.4,8,PIL)
def pil(s,two=1): [s.box(x,18.4,31,w,4,13,PIL) for x,w in(((-14.6,13.6),(1,13.6)) if two else ((-11,22),))]
s=n('postel_moderni'); [s.sym(9.6,0,z,6.7,6,6.7,CHR) for z in(-16.4,41.5)]; bed(s,CHR); pil(s); s.box(-16.6,0,45.6,33.2,36,2.5,CHR); [s.box(x,20,44,9.6,14,2.2,CL2) for x in(-15,-4.8,5.4)]; s.box(-16.9,8,-17.2,33.8,1.2,.8,G('#5ad1ff'))
s=n('postel_drevena'); [s.sym(9.8,0,z,6.7,26 if z<0 else 40,6.6,DWD) for z in(-17,41.4)]; bed(s,OAK); pil(s,0); s.box(-10,14,45,20,22,2.6,OAK); s.box(-10,12,-17.2,20,10,2.6,OAK); s.box(-8,18.4,-6,16,2,14,Mat('#ffd24a','cloth'),('y',8,(0,18,0))); s.box(-3,24,44.4,6,6,.8,DWD,('z',45,(0,27,44)))
s=n('postel_kralovska'); [s.sym(10,0,z,6.6,60,6.6,GOLD) for z in(-16.9,41.4)]; bed(s,DWD); pil(s); s.box(-10,14,45,20,30,2.6,CL2); s.box(-6,30,44.4,12,8,1,GOLD); s.box(-16.6,58,-17,33.2,3,65,CL); s.box(-16.9,52,-17.2,33.8,7,1.4,CL2); s.sym(16.2,52,-16.6,1,7,64,CL2); s.sym(10.4,20,36,5.6,38,5,CL,); s.sym(11.4,61,-16,4,3,4,GOLD); s.sym(11.4,61,42,4,3,4,GOLD)
s=n('postel_raketa'); bed(s,M('#e8ecf2',.7),0); s.sym(16.2,0,-14,1.6,24,60,M('#e8ecf2',.7)); s.sym(17,4,-10,1.4,6,40,M('#d8432e',.9)); pil(s,0); s.box(-16.4,0,45.8,32.8,34,2.4,M('#d8432e',.9)); s.oct(45,1.2,7,STEEL,'z',cy=26,m2=STEEL); s.oct(44.4,1.2,5,G('#5ad1ff'),'z',cy=26); s.sym(17.6,14,34,5,14,12,M('#d8432e',.9)); s.box(-12,2,-22,24,18,6,M('#d8432e',.9)); s.box(-7,5,-26,14,12,5,M('#d8432e',.9)); s.box(-3,8,-29,6,6,4,M('#ffd24a',.9))
s=n('postel_kapsle'); W2=M('#e8edf4',.6); bed(s,W2,0); pil(s,0); s.sym(16.2,0,-17,3.4,30,65,W2); s.box(-19.6,0,45,39.2,44,3,W2); s.sym(14,28,4,5.4,12,44,W2,('z',22,(17,29,0))); s.box(-14.6,39,4,29.2,3,44,W2); s.box(-12,38.4,8,24,.8,34,G('#cfeeff')); s.sym(19.4,16,-14,.8,2,58,G('#5ad1ff')); s.box(-8,30,44.4,16,8,1,G('#2a7ae0')); s.sym(8,32,-10,0.01+8,.01+1,.01+1,STEEL) if 0 else None
# ---------- zápis ----------
for s in N:
    s.b=[(x,y,z,w,h,min(d,48-z),*r) for x,y,z,w,h,d,*r in s.b]   # model smí sahat nejdál do 32 px
    k=s.id[4:]; fr,fx,ft=LIVE.get(k,(1,None,2)); tall=max(b[1]+b[4] for b in s.b); s.write(sub='nab',items=True,frames=fr,fx=fx,ft=ft)
    f=f'{RP}/models/item/nab/{s.id}.json'; m=json.load(open(f)); t=0
    for e,b in zip(m['elements'],s.b):
        if getattr(b[6],'tint',0): t=1; [q.update(tintindex=0) for q in e['faces'].values()]
        if getattr(b[6],'fire',0): e['faces']={a:q for a,q in e['faces'].items() if a in('north','south')}
    if tall>40 or 'postel' in k:
        for a,q in m['display'].items():
            if a!='gui': q['scale']=[v*.62 for v in q.get('scale',[1]*3)]
    json.dump(m,open(f,'w'))
    if t: json.dump({'model':{'type':'minecraft:model','model':f'squarestar:item/nab/{s.id}','tints':[{'type':'minecraft:custom_model_data','index':0,'default':0xE8743B}]}},open(f'{RP}/items/{s.id}.json','w'))
# stůl: nohy jen v rozích, kde nesousedí další stůl (vlajky 0-3 = noha schovaná)
mm=lambda x:{'type':'minecraft:model','model':f'squarestar:item/nab/nab_{x}'}
json.dump({'model':{'type':'minecraft:composite','models':[mm('stul')]+[{'type':'minecraft:condition','property':'minecraft:custom_model_data','index':k,'on_true':{'type':'minecraft:empty'},'on_false':mm(f'stul_noha{k}')} for k in range(4)]}},open(f'{RP}/items/nab_stul.json','w'))
f=f'{RP}/models/item/nab/nab_stul.json'; g=json.load(open(f))['display']; [ (lambda q,p:(q.update(display=g),json.dump(q,open(p,'w'))))(json.load(open(p)),p) for p in [f'{RP}/models/item/nab/nab_stul_noha{k}.json' for k in range(4)]]
print(len(N),'modelů')
if PREV:
    import view2; from PIL import ImageDraw
    ids=[s.id for s in N if 'noha' not in s.id and s.id not in('nab_pohovka_l','nab_pohovka_r','nab_lampa','nab_lampicka','nab_lustr','nab_krb','nab_televize')]; S=150; C=8; o=Image.new('RGB',(C*S,-(-len(ids)//C)*S))
    for i,q in enumerate(ids): o.paste(view2.gui('squarestar:item/nab/'+q,S,(58,56,70)).convert('RGB'),(i%C*S,i//C*S)); ImageDraw.Draw(o).text((i%C*S+4,i//C*S+S-12),q[4:],fill=(255,230,120))
    o.save(sys.argv[1])
