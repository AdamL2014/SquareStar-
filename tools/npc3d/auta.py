# Auta do pravěkého parku podle skutečných proporcí (délka : šířka : výška asi 2,3 : 1 : 1). Jednotky 1/2 pixelu, předek = -z, server kreslí 1,6x větší (S v Auta.java).
# python3 auta.py <složka s vanilla texturami block/> [nahled.png]
import sys,os; _v=sys.argv; exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'nabytek.py')).read().split('# --- sezení')[0])
CARS=[]; SC=1.6
def car(id): q=It(id,K=.5,disp=D(ITEM,gui=rs((20,218,0),.6))); q.maxs=1.4; CARS.append(q); return q
f=lambda n,mul=None,**k: V(n,mul=mul,edge=0,**k)
BK=f('black_concrete'); PL=f('gray_concrete',mul='#b8bcc4'); DG=f('gray_concrete',mul='#8c9098'); CH=f('iron_block'); KO=f('iron_block',mul='#8a909a'); LT=f('sea_lantern',ox=5,oy=5,glow=1); HL=f('white_concrete',glow=1); RT=f('red_concrete',mul='#ff9a90',glow=1); AM=f('orange_concrete',glow=1); GLA=f('light_blue_stained_glass'); LEAT=f('brown_terracotta',mul='#ffd8b0'); LEA2=f('brown_terracotta',mul='#c8a080'); TY=f('black_concrete',mul='#ffffff')
def wheel(q,cx,cy,cz,out=0):                                   # kulatá pneumatika (16 stran), ráfek se 4 paprsky
    def rnd(x,w,R,m,e=.03):
        t=.1989*R
        for i,a in enumerate((0,22.5,45,-22.5)):
            r=('x',a,(0,cy,cz)) if a else None; k=e*i; q.box(cx+x+k,cy-R,cz-t,w-2*k,2*R,2*t,m,r); q.box(cx+x+k+e/2,cy-t,cz-R,w-2*k-e,2*t,2*R,m,r)
    rnd(-3.2,6.4,8.1,TY); rnd(-2.4,4.8,8.6,DG)
    rnd(-3.5,7,5.5,CH); rnd(-3.7,7.4,4.6,BK)
    for a in(0,45): r=('x',a,(0,cy,cz)) if a else None; q.box(cx-3.95,cy-4.8,cz-.8,7.9,9.6,1.6,CH,r); q.box(cx-3.9,cy-.8,cz-4.8,7.8,1.6,9.6,CH,r)
    rnd(-4.2,8.4,1.7,KO)
def seat(q,x,z):
    q.box(x,10.5,z,11,4,11,LEAT); q.box(x-.3,11.5,z+.4,2,4,10,LEA2); q.box(x+9.3,11.5,z+.4,2,4,10,LEA2); R=('x',9,(0,14,z+10)); q.box(x,13.5,z+9,11,14,2.6,LEAT,R); q.box(x-.3,14,z+8,2,12,3,LEA2,R); q.box(x+9.3,14,z+8,2,12,3,LEA2,R); q.box(x+3,28,z+9.4,5,4,2,LEA2,R)
def under(q,z0,z1):
    q.box(-11,6.4,z0,22,3.6,z1-z0,DG); [q.box(-14,7.4,z-1,28,2.2,2.2,KO) for z in(-29,28)]; q.box(8,4.4,28,2,2,z1-28,KO)
    for z in(-29,28): q.sym(10,19,z-10.5,7,1,21,BK); q.sym(9.6,9,z-10.5,.9,11,21,BK); q.sym(10,9,z-11,7,10,1,BK); q.sym(10,9,z+10,7,10,1,BK)
def arch(q,z,x,m,w=2.2,skip=()):                               # lem kolem kola z pěti kousků
    q.sym(x,19.2,z-6,w,1.8,12,m); q.sym(x,18.95,z-6.2,w,1.8,8.4,m,('x',-42,(0,19.9,z-6))) if 0 else None
    for s_ in(-1,1): q.sym(x,18.9,z+6*s_-(7.6 if s_<0 else 0),w,1.8,7.6,m,('x',-40*(-s_) if 0 else 40*s_,(0,20.7,z+6*s_))); q.sym(x,9.5,z+11.4*s_-.9,w,6.8,1.8,m)
def corner(q,z,x,w,m):                                         # výplň rohů nad kolem, aby byl podběh kulatý
    for s_ in(-1,1): [q.sym(x,19.5-h,z+s_*10.5-(0 if s_<0 else d),w,h+.9,d,m) for d,h in((1.2,5.4),(2.5,3.4),(4.2,1.6))]
def line(q,x,y,z,h,d,m=BK): q.sym(x,y,z,.14,h,d,m)
def claws(q,x,y,z,m,h=11): [q.sym(x,y+k*.8,z+k*3.4,.16,h-k*1.6,1.7,m,('x',-24,(0,y+h/2,z+k*3.4))) for k in range(3)]
# ---------------- vyhlídkové auto: uzavřené SUV s prosklenou střechou ----------------
B=V('white_concrete',mul='#3f8a55'); Bf=f('white_concrete',mul='#3f8a55'); OR=f('orange_concrete',mul='#ffc060')
q=car('auto_vyhlidka'); under(q,-45,45); q.box(-17.5,9,-17,35,1.4,61,DG)
q.sym(17.4,11,-18.4,2.6,14,35.8,Bf); q.sym(17.4,8,-18.4,2.8,3.2,35.8,PL); q.sym(17.4,20.4,17.4,2.6,4.6,21.2,Bf); q.sym(17.4,11,38.4,2.6,14,7.6,Bf); q.sym(17.4,8.4,39,2.8,3,6,PL); q.sym(17.4,20.4,-39.6,2.6,3.6,21.2,Bf); q.sym(17.4,11,-46,2.6,13,6.4,Bf)
[(arch(q,z,18.2,PL,2.6),corner(q,z,17.4,2.5,Bf)) for z in(-29,28)]
q.box(-17.5,22.5,-46,35,2,30,Bf); q.box(-15.5,24.4,-45,31,1.2,29,Bf); q.box(-9,25.5,-43,18,.8,26,Bf); q.sym(9.4,25.45,-42,.4,.3,25,BK); q.box(-17.4,24,-17.6,34.8,1.6,2.6,BK)
q.box(-19,14.5,-47,38,9.6,2,Bf); q.box(-10,16,-47.4,20,7,1,BK); [q.box(-10,y,-47.7,20,.9,.8,CH) for y in(17,19.2,21.4)]; q.box(-2,18.2,-47.95,4,3,.6,OR); q.sym(10.8,17.4,-47.5,7,5,1,BK); q.sym(11.3,17.9,-47.8,4.6,4,.8,HL); q.sym(16.2,17.9,-47.7,1.4,4,.8,AM); q.sym(18.6,18.4,-46.6,1.6,3.6,3,AM)
q.box(-20.4,8,-47.5,40.8,6.4,3.5,PL); q.box(-20,14.2,-47.6,40,.6,3,CH); q.sym(12,9.4,-48,3.6,2.8,.6,LT); q.box(-5,9.4,-47.8,10,3.4,.4,f('white_concrete')); q.box(-4,10.4,-48,8,1.2,.4,BK); q.box(-9,6.4,-46,18,2,3,KO)
WR=('x',35.5,(0,25,-17)); q.box(-16.6,25,-17,33.2,17,.6,GLA,WR); q.sym(16.4,25,-17.4,2.2,17.6,1.6,Bf,WR); [q.box(x,25.6,-17.5,9,.6,.5,BK,('z',12,(x,25.6,0))) for x in(-12,1)]
q.sym(12,38.6,-7.4,6.2,2.2,51.4,Bf); q.box(-12,38.6,-7.4,24,2.2,6,Bf); q.box(-12,38.6,36,24,2.2,8,Bf); q.sym(17.6,38,-7,1,1.6,50.4,BK); q.box(-12,40,-1.6,24,1.4,37.8,GLA); q.sym(11.4,40.4,-1.8,1,1.6,38,BK); [q.box(-12,40.4,z,24,1.5,1,BK) for z in(-2,16.6,35.4)]
q.sym(14.6,41.6,-3,1,1,40,CH); [q.sym(14.6,40.6,z,1,1.2,1.6,CH) for z in(-3,16,35)]
for z,d in((7,2.6),(23,2.4),(40.6,3)): q.sym(16.6,25,z,1.7,14,d,BK if z<30 else Bf)
q.sym(17,25.4,-9,.5,13,16,GLA); q.sym(17,25.4,-13.4,.5,6.4,4.4,GLA); q.sym(17,25.4,9.6,.5,13,13.4,GLA); q.sym(17,25.4,25.4,.5,13,15.2,GLA); q.sym(17.4,24.9,-15,2.7,.7,60,CH)
q.box(-17.4,11,43.6,34.8,14,2.6,Bf); q.box(-16.4,25,43,32.8,14,.6,GLA); q.sym(15.6,25,42.6,2.6,14,1.4,Bf); q.sym(15,15.6,46,4.8,8.4,.9,RT); q.sym(15,13.4,46,4.8,2,.9,AM); q.box(-6,14.6,46.1,12,4,.4,f('white_concrete')); q.box(-5,16,46.3,10,1.2,.4,BK); q.box(-4,20.4,46.1,8,1.2,.8,CH); q.box(-20.4,8,44.4,40.8,5.6,3.6,PL)
for z in(-15,8.2,23.6): line(q,19.95,12 if z<20 else 20.6,z,13 if z<20 else 4.4,.6)
line(q,19.95,12,-15,.6,32); [q.sym(20,20.8,z,.9,1.2,4,CH) for z in(3,17)]; [line(q,20,y,-18,h,35,OR) for y,h in((14,1.6),(16.4,.8))]; line(q,20,14,39,1.6,7,OR); claws(q,20.05,12.6,-9.6,OR,11)
q.sym(20,25.6,-12.6,1.6,1,1.4,BK); q.sym(21,25.6,-13.4,4,4.4,2.4,Bf); q.sym(21.4,26,-11.1,3.2,3.6,.3,GLA); q.sym(18.4,6.6,-17,3.2,1.2,33,KO)
q.box(-17.2,18,-17,34.4,6.6,7.4,BK); q.box(-17.2,21,-10,34.4,1,.8,CH); q.box(-3,17,-9.8,6,5,.8,LT(mul='#8fe0a0')); q.box(-1.8,10.4,-8,3.6,4,22,BK); q.box(-.5,14,-6,1,4,1,CH)
[seat(q,x,z) for x in(-14,3) for z in(-6.5,13)]
# ---------------- džíp: otevřený terénní vůz s ochranným rámem a plátěnou střechou ----------------
B=V('white_concrete',mul='#d8c08c'); Bf=f('white_concrete',mul='#d8c08c'); RD=f('red_concrete'); CV=f('brown_wool',mul='#b89a78')
q=car('auto_dzip'); under(q,-44,42); q.box(-15.6,9,-14,31.2,1.4,56,DG)
q.sym(15.5,10,-13,2.3,14,30.4,Bf); q.sym(15.5,20.4,17.4,2.3,6.2,21.2,Bf); q.sym(15.5,11,38.4,2.3,15.6,3.8,Bf); corner(q,28,15.5,2.2,Bf); q.sym(15.2,26.4,16.6,2.9,.9,25.8,BK); q.sym(15.3,24,-13,2.7,.7,29.4,BK)
q.box(-13,11,-44,26,12.6,31,Bf); q.box(-13.4,23.4,-44.4,26.8,1.6,31.6,Bf); q.box(-10.4,24.9,-43,20.8,.9,29,Bf); q.box(-5,25.7,-32,10,.8,9,BK); q.box(-15.6,11,-14,31.2,14.4,2.4,Bf); q.box(-15,25.2,-14.6,30,.9,3.4,BK)
q.sym(12.6,26,-40,1.2,.7,2.4,BK); q.sym(13.2,20.6,-26,.6,3,3,BK)
for z in(-29,28):                                               # ploché rozšířené blatníky
    q.sym(12.8 if z<0 else 16,19.4,z-7,8.2 if z<0 else 5,1.7,14,PL)
    for s_ in(-1,1): q.sym(12.8 if z<0 else 16,19.4,z+7*s_-(8.4 if s_<0 else 0),8.2 if z<0 else 5,1.7,8.4,PL,('x',42*s_,(0,21.1,z+7*s_)))
q.box(-14,11.4,-45.6,28,13,1.8,Bf); q.box(-5.4,12.6,-46,10.8,10.4,.8,BK); [q.box(-5.4,y,-46.3,10.8,1,.6,KO) for y in(13.8,16.2,18.6,21)]
for x in(-9.8,9.8): q.oct(-46.4,1.4,3.7,CH,ax='z',cx=x,cy=19.2); q.oct(-46.9,1,3,HL,ax='z',cx=x,cy=19.2)
q.sym(8.6,12.8,-46.2,2.6,1.8,.8,AM); q.box(-19,8.6,-47.6,38,4.4,2.8,KO); q.box(-6,12.6,-47.6,12,2.6,3.4,DG); q.box(-4,12.8,-48,8,2,.6,CH); q.sym(8,7.2,-48,1.8,2.4,2.4,RD); q.sym(13,13,-47.6,3.6,3.6,1.6,BK); q.sym(13.5,13.5,-47.9,2.6,2.6,.5,LT)
WR=('x',17,(0,26,-13)); q.box(-14.4,26.6,-12.8,28.8,13,.5,GLA,WR); q.sym(14,25.6,-13.4,1.9,15,1.7,Bf,WR); q.box(-15.8,39.4,-13.4,31.6,1.7,1.7,Bf,WR); q.box(-15.8,25.6,-13.4,31.6,1.4,1.7,Bf,WR); [q.box(x,27.2,-13.6,8,.5,.4,BK,('x',17,(0,26,-13))) for x in(-11,2)]
q.sym(13.6,24.6,13.4,1.9,15.4,1.9,BK); q.box(-15.5,38.8,13.4,31,1.9,1.9,BK); q.sym(13.6,38.8,-8.4,1.9,1.6,23,BK); q.sym(13.6,38.8,13.4,1.9,1.9,13,BK); q.box(-15.5,38.8,25.4,31,1.9,1.9,BK); q.sym(13.6,38.8,26.4,1.9,1.7,19.4,BK,('x',41,(0,40.4,26.4)))
q.box(-15.8,40.5,-9,31.6,1,36.4,CV); q.sym(15.4,39.2,-9,.6,2,36.4,CV); q.box(-11,41.4,-9.4,22,2.4,2,BK); [q.box(x,41.8,-9.8,3.6,1.6,.6,LT) for x in(-10.4,-5.2,0,5.2) for _ in(0,)]; q.box(7.4,41.8,-9.8,3,1.6,.6,LT)
q.box(-15.4,11,41.4,30.8,15.4,1.8,Bf); wheel_z=20
for i,a in enumerate((0,22.5,45,-22.5)):
    for R,z,d,m in((7.8,43,4,TY),(4.6,43,4.5,CH),(1.6,43,4.9,KO)): t=.1989*R; r=('z',a,(0,wheel_z,0)) if a else None; q.box(-R,wheel_z-t,z+.03*i,2*R,2*t,d-.06*i,m,r); q.box(-t,wheel_z-R,z+.03*i+.01,2*t,2*R,d-.06*i-.02,m,r)
q.sym(11.6,15,43,3.6,6.4,.9,RT); q.sym(11.6,13.2,43,3.6,1.6,.9,AM); q.box(-19,8.4,42,38,3.6,3,KO); q.box(-14.4,11.6,43.1,5,2.6,.4,f('white_concrete'))
for z in(-10.6,11.4): line(q,17.75,11.4,z,12.6,.6)
line(q,17.75,11.4,-10.6,.6,22.4); q.sym(17.8,20.4,6,.8,1.2,3.8,BK); [q.sym(17.8,y,-11.6,.7,1.6,2.6,BK) for y in(13.4,20.4)]; claws(q,17.85,12,-5,RD,10.4); q.box(-6,25.85,-20,12,.1,2,RD) if 0 else None
[q.box(x,25.82,-42,1.6,.12,9-abs(k-1)*2,RD,('y',18,(x,0,-38))) for k,x in enumerate((-4,-.4,3.2))]
q.sym(17.6,25.4,-12,2.4,1,1.2,BK); q.sym(19.2,25.4,-12.8,3.8,4,2,BK); q.sym(19.6,25.8,-10.9,3,3.2,.3,GLA); q.sym(17,6.4,-14,3.4,1.4,28,KO)
q.box(-15.4,18,-12.4,30.8,6.6,5,BK); q.box(-15.4,20.4,-7.6,30.8,.9,.7,Bf); q.sym(3,21.6,-7.6,2.6,2.2,.6,LT(mul='#8fe0a0')); q.box(-1.6,10.4,-5,3.2,3,14,BK); q.box(-.5,13,-3,1,5,1,CH)
[seat(q,x,z) for x in(-13.4,2.4) for z in(-6.5,13)]; q.box(-9,10.4,30,10,8,9,V('barrel_side','barrel_top')); q.box(4,10.4,31,8,9,5,f('red_concrete',mul='#c8b0a8')); q.box(6,19.4,32,4,1.4,3,BK)
# ---------------- další auta: společné díly ----------------
def body(q,x,w,yb,m,sill=PL,y0=11):                            # boky s podběhy (x = vnitřní hrana, w = tloušťka, yb = horní hrana)
    q.sym(x,y0,-18.4,w,yb-y0,35.8,m); q.sym(x,8,-18.4,w+.2,3.2,35.8,sill); q.sym(x,20.4,-39.6,w,yb-20.4,21.2,m); q.sym(x,20.4,17.4,w,yb-20.4,21.2,m); q.sym(x,y0,-46,w,yb-y0,6.4,m); q.sym(x,y0,38.4,w,yb-y0,7.6,m)
    [(corner(q,z,x,w-.1,m),q.sym(x+w-.5,19.4,z-7,1,1.4,14,BK)) for z in(-29,28)]
def nose(q,m,y=22.5,z=-47): q.box(-19.6,11,z,39.2,y-10,2,m); q.box(-20,7.4,z-.6,40,4.6,3.4,BK)
def tail(q,m,y=23): q.box(-19.6,11,44.6,39.2,y-11,2,m); q.box(-20,7.4,44.4,40,4.6,3.4,BK); q.box(-5,13,46.5,10,3.4,.4,f('white_concrete')); q.box(-4,14,46.7,8,1.2,.4,BK)
def dash(q): q.box(-16.6,17,-17,33.2,6,6.6,BK); q.box(-16.6,20,-10.7,33.2,.9,.6,CH); q.box(-2.6,16.4,-10.7,5.2,4.4,.7,LT(mul='#8fe0a0')); q.box(-1.8,10.4,-8,3.6,4,20,BK); q.box(-.5,14,-6,1,4,1,CH)
def mirror(q,m,x=19.8): q.sym(x,24.6,-13,1.4,1,1.4,BK); q.sym(x+1,24.6,-13.8,3.6,3.8,2.2,m); q.sym(x+1.4,25,-11.7,2.8,3,.3,GLA)
def doors(q,zs,y0=11.6,y1=23,x=19.95): [line(q,x,y0,z,y1-y0,.6) for z in zs]; line(q,x,y0,min(zs),.6,max(zs)-min(zs)+.6)
# ---- sportovní roadster ----
Bf=f('red_concrete',mul='#ff7060'); WH=f('white_concrete')
q=car('auto_sport'); under(q,-45,45); q.box(-17.5,9,-17,35,1.4,58,DG); body(q,17.4,2.6,22.6,Bf,BK); nose(q,Bf,19); tail(q,Bf,22)
q.box(-17.5,18.6,-46,35,2,30,Bf); q.box(-15,20.4,-38,30,1.4,22,Bf); q.box(-12,21.6,-30,24,.9,13.4,Bf); [q.box(x,20.4,-46.2,3,.35,8.6,WH) for x in(-5,2)]; [q.box(x,21.6,-38.1,3,.35,8.2,WH) for x in(-5,2)]; [q.box(x,22.3,-30.1,3,.4,13.2,WH) for x in(-5,2)]; [q.sym(8.6,22.4,z,2.6,.3,1,BK) for z in(-27,-24.6,-22.2)]
q.sym(11,15.2,-47.4,8,2.6,1,BK); q.sym(11.6,15.7,-47.7,6.6,1.6,.8,HL); q.box(-9,12,-47.4,18,4,.8,BK); [q.box(-9,y,-47.7,18,.6,.5,KO) for y in(13,14.6)]; q.sym(13,8.6,-47.9,4,2.4,.6,DG); q.box(-20,6.4,-48,40,1.2,4,Bf)
WR=('x',45,(0,23,-17)); q.box(-16,23,-17,32,11,.5,GLA,WR); q.sym(16,23,-17.3,1.6,11.6,1.3,BK,WR); q.box(-16,33.6,-17.3,32,1.2,1.3,BK,WR)
q.box(-17.5,20.6,17,35,2.4,28,Bf); [q.sym(5,22.9,17+i*3.4,8,3.6-i*.8,3.5,Bf) for i in range(4)]; q.sym(5.6,22.9,16,6.6,6.4,1.4,BK); [q.box(-3.6,22.9,22+i*3.4,7.2,.4,1.4,BK) for i in range(4)]
q.sym(11,23,39,1.8,5,2.4,BK); q.box(-19.4,27.8,37,38.8,1.3,7.6,Bf); q.sym(19,26.4,36.6,.9,3.6,8.4,BK); q.box(-17,17.6,46.4,34,2.6,.6,BK); q.sym(8.4,18,46.6,8.2,1.7,.6,RT); [q.oct(45.6,2.4,1.5,CH,ax='z',cx=x,cy=9.6) for x in(-6.4,6.4)]
doors(q,(-14,9.6),11.6,22.4); q.sym(20,18.6,5.4,.7,1.1,3.2,CH); q.sym(20,13,11.6,.3,5.6,5,BK); [q.sym(20.1,14+i*1.6,11.8,.4,.6,4.4,KO) for i in range(3)]; mirror(q,Bf); dash(q); [seat(q,x,-4) for x in(-14,3)]
# ---- pickup s korbou na náklad ----
Bf=f('blue_concrete',mul='#9ab8ff'); WD=f('spruce_planks')
q=car('auto_pickup'); under(q,-45,45); q.box(-17.5,9,-17,35,1.4,26,DG); body(q,17.4,2.6,25,Bf); [arch(q,z,18.2,BK,2.6) for z in(-29,28)]
nose(q,Bf,24.4); q.box(-17.5,23.4,-46,35,2,30,Bf); q.box(-11,25.2,-44,22,1,27,Bf); q.box(-20.4,8,-47.8,40.8,5.6,3.8,CH); q.box(-10.5,14.4,-47.4,21,8.4,1,BK); [q.box(-10.5,y,-47.8,21,1.3,.8,CH) for y in(15.4,18,20.6)]; q.sym(11.4,16.4,-47.5,7,6,1,BK); q.sym(12,17,-47.8,4.4,4.8,.8,HL); q.sym(17,17,-47.7,1.3,4.8,.8,AM); q.sym(11,9.2,-48,4,2.6,.6,LT)
WR=('x',30,(0,25.4,-17)); q.box(-16.4,25.4,-17,32.8,15.6,.6,GLA,WR); q.sym(16.2,25.4,-17.4,2.2,16.4,1.6,Bf,WR); q.box(-18,38.6,-9.4,36,2.4,21,Bf); q.box(-15,40.9,-7,30,.8,16,Bf); [q.box(x,41.6,-7.6,2.6,1.4,1.6,AM) for x in(-9,-1.3,6.4)]
q.sym(16.4,25,9.4,2,14,2.2,Bf); q.box(-16.4,25,10.2,32.8,13.8,.6,GLA); q.box(-17.6,11,9.6,35.2,14,2,Bf); q.sym(17,25.2,-9,.5,13.4,18.6,GLA); q.sym(17,25.2,-13,.5,6.4,4.2,GLA)
q.box(-17.4,14.4,11.4,34.8,1.4,33.4,WD); [q.sym(x,15.7,11.6,.8,.35,33,DG) for x in(4,11.6)]; q.sym(12.2,15.7,18,5.2,5.4,20,BK); q.sym(17.2,24.9,11.4,3,1.1,34.8,BK); q.box(-17.4,24.9,11.2,34.8,1.1,1.4,BK)
[q.sym(17.6,26,z,1.2,3,1.4,KO) for z in(14,28,42)]; q.sym(17.5,28.6,13,1.4,1.3,31.4,CH); tail(q,Bf,25); q.box(-17.4,24.9,44.4,34.8,1.1,2.4,BK); q.box(-4,20.4,46.5,8,1.6,.8,BK); q.sym(15.6,14,46.4,4,9,.8,RT); q.sym(15.6,17,46.5,4,2.4,.9,AM); q.box(-20.4,8,45,40.8,3.4,3,CH)
q.box(-9,15.8,14,14,8,10,WD); q.box(-9.3,18,13.7,14.6,1.4,10.6,KO); q.box(-3.6,19.4,24,3,3,.5,CH) if 0 else None
doors(q,(-15,8.2)); q.sym(20,20.6,3.4,.9,1.2,4,CH); mirror(q,BK); q.sym(18.4,6.4,-17,3.2,1.2,27,CH); dash(q); [seat(q,x,-5.6) for x in(-14,3)]
# ---- bugina: trubkový rám, otevřená kola ----
Bf=f('orange_concrete'); TU=f('iron_block',mul='#5a606a')
q=car('auto_bugina'); q.box(-13,8,-36,26,2,70,DG); [q.box(-14,7.4,z-1,28,2.2,2.2,KO) for z in(-29,28)]
q.sym(13,9.6,-15,2,2.2,30,TU); q.sym(13,19,-15,2,2,30,TU); [q.sym(13,10,z,2,10,2,TU) for z in(-15,13)]; q.sym(13.4,11.8,-13,1,7.2,26,Bf)
q.box(-9,10,-42,18,8,26,Bf); q.box(-7.4,17.9,-40,14.8,2,24,Bf); q.box(-5.6,19.8,-36,11.2,1.4,20,Bf); q.box(-9.4,17.9,-18,18.8,5,3,BK); q.box(-2,21,-34,4,.5,16,BK); q.box(-6,10.6,-42.6,12,5.4,.8,BK); [q.box(-6,y,-42.9,12,.7,.5,KO) for y in(11.6,13.6)]
[q.oct(-43.4,2,3,CH,ax='z',cx=x,cy=20.6) for x in(-6.4,6.4)]; [q.oct(-43.9,.8,2.4,HL,ax='z',cx=x,cy=20.6) for x in(-6.4,6.4)]; q.box(-16,8,-46,32,2,2,TU); q.sym(9,8,-46,2,2.2,10,TU); q.sym(14,8.2,-46,2,8,2,TU); q.box(-16,15,-46,32,1.8,2,TU)
for z in(-29,28):                                               # pružiny a blatníky
    q.oct(10,10,2,Bf,cx=11.4,cz=z); q.oct(10,10,2,Bf,cx=-11.4,cz=z); [q.sym(9.1,12+i*2.2,z-2.3,4.6,.7,4.6,CH) for i in range(4)]; q.sym(13,19.4,z-6,8,1.2,12,Bf); q.sym(13,19.4,z+5.6,8,1.2,6,Bf,('x',38,(0,20,z+6)))
A=('x',17,(0,20,-13)); q.sym(13,20,-14,1.8,23,1.8,TU,A); q.sym(13,19,13,1.8,23,1.8,TU); q.sym(13,40.4,-7.6,1.8,1.8,22.4,TU); q.box(-14.8,40.4,-7.6,29.6,1.8,1.8,TU); q.box(-14.8,40.4,13,29.6,1.8,1.8,TU); q.sym(13,40,14,1.8,1.8,29,TU,('x',45,(0,41,14))); q.box(-13,41.6,-6,26,.7,19,Bf); q.box(-14.8,30,13.2,29.6,1.5,1.5,TU)
q.box(-12,42.2,-7.6,24,2,2,BK); [q.box(x,42.4,-8,4,1.7,.6,LT) for x in(-11,-5,1,7)]
q.box(-9,10,17,18,11,20,KO); q.box(-7,20.8,19,14,4,14,BK); [q.box(-7.3,21.6+i*1.1,19.4,14.6,.5,13.2,CH) for i in range(3)]; [q.oct(24,9,1.4,CH,cx=x,cz=36) for x in(-7,7)]; [q.sym(9,13+i*2.4,20,2,1.2,12,CH) for i in range(3)]; q.box(-15,9,40,30,2,2,TU); q.sym(8,9,36,2,2,5,TU); q.sym(10,12,41,3.4,2.4,1,RT)
q.box(-13,18,-15.4,26,3.4,3,BK); [seat(q,x,-4) for x in(-13,2)]
# ---- sedan: policie a taxi ----
def sedan(id,top,side,roof):
    q=car(id); under(q,-45,45); q.box(-17.5,9,-17,35,1.4,61,DG); body(q,17.4,2.6,24,side,BK); nose(q,top,23); tail(q,top,24)
    q.box(-17.5,21.4,-46,35,2,30,top); q.box(-13,23.2,-44,26,1,27,top); q.sym(9,24,-42,.4,.3,24,BK); q.box(-9.5,14,-47.4,19,6,1,BK); [q.box(-9.5,y,-47.7,19,.7,.6,CH) for y in(15,17,19)]; q.sym(11,15.4,-47.5,8,4.6,1,BK); q.sym(11.6,15.9,-47.8,5,3.6,.8,HL); q.sym(17,15.9,-47.7,1.6,3.6,.8,AM); q.sym(13,8.6,-47.9,3.6,2,.5,LT); q.box(-5,8.8,-47.9,10,3,.4,f('white_concrete')); q.box(-4,9.7,-48,8,1.1,.3,BK)
    WR=('x',42,(0,24.4,-17)); q.box(-16.4,24.4,-17,32.8,18.4,.6,GLA,WR); q.sym(16.2,24.4,-17.4,2,19,1.6,roof,WR); q.box(-18,37.8,-5,36,2.2,33,roof); q.box(-15,39.9,-3,30,.7,29,roof)
    RR=('x',-40,(0,24.4,38)); q.box(-16.4,24.4,37.6,32.8,17.4,.6,GLA,RR); q.sym(16.2,24.4,37,2,18,1.8,roof,RR); q.box(-17.5,22.6,36,35,2,9.6,top); q.sym(16.6,24,9.4,1.7,14,2.4,BK)
    q.sym(17,24.4,-5,.5,13.6,14.4,GLA); q.sym(17,24.4,-11,.5,7,6,GLA); q.sym(17,24.4,11.8,.5,13.6,13.6,GLA); q.sym(17,24.4,25.4,.5,7,6.4,GLA); q.sym(17.4,23.8,-15,2.7,.7,52,CH)
    q.sym(9.6,16.6,46.4,10,4.6,.8,RT); q.sym(14,16.8,46.6,3,1.6,.8,HL); [q.oct(45.6,2.2,1.3,CH,ax='z',cx=x,cy=8.6) for x in(-12,12)]; doors(q,(-14,10,22),11.6,23.4); [q.sym(20,20,z,.8,1.2,3.6,CH) for z in(5,17.4)]; mirror(q,top); dash(q); [seat(q,x,z) for x in(-14,3) for z in(-6,14)]; return q
BC=f('black_concrete',mul='#b8c0d0'); BLL=f('light_blue_concrete',mul='#4a7dff',glow=1); RDL=f('red_concrete',mul='#ff6060',glow=1); YE=f('yellow_concrete')
q=sedan('auto_policie',BC,WH,WH); q.box(-13,40.5,4,26,1,5,BK); q.box(-12.6,41.4,4.2,10.6,3,4.6,BLL); q.box(2,41.4,4.2,10.6,3,4.6,RDL); q.box(-2,41.4,4,4,2.6,5,CH); q.sym(20,14.6,-18.3,.25,2.4,35.6,f('light_blue_concrete',mul='#4a7dff')); q.sym(20.05,16,-3,.35,6,1.8,YE); q.sym(20.05,18,-5.1,.35,1.8,6,YE); q.sym(7,8,-48,2,9,1.4,BK); q.box(-9,15.6,-48,18,1.6,1,BK); q.box(-9,8,-48,18,1.4,1,BK)
q=sedan('auto_taxi',YE,YE,YE); q.box(-7,40.5,2,14,1,6,BK); q.box(-6.4,41.4,2.6,12.8,4.4,4.8,LT(mul='#ffe890')); q.box(-6.4,43,2.4,12.8,1.2,5.2,BK)
for i in range(18): q.sym(20,12.6+(i%2)*1.8,-18+i*1.96,.25,1.8,1.96,BK); q.sym(20.02,12.6+((i+1)%2)*1.8,-18+i*1.96,.2,1.8,1.96,WH)
# ---- formule ----
Bf=f('lime_concrete',mul='#c8ffc0')
q=car('auto_formule'); q.box(-13,5,-24,26,1.6,60,BK); [q.box(-14,8,z-.7,28,1.2,1.4,KO) for z in(-31,-27,26,30)]
q.box(-3.6,8.4,-48,7.2,4.6,9,Bf); q.box(-4.6,8.2,-39.4,9.2,6.4,9,Bf); q.box(-5.8,8,-30.6,11.6,8.4,9,Bf); q.box(-7,7.6,-22,14,10.4,8,Bf); q.box(-1.2,12.9,-48,2.4,.4,8.8,WH); q.box(-1.2,14.5,-39.4,2.4,.4,8.8,WH); q.box(-1.2,16.3,-30.6,2.4,.4,8.6,WH); q.box(-7.4,17.9,-19,14.8,2.8,5,BK)
q.sym(6.6,7.6,-14.4,2.2,11.6,28,Bf); q.box(-7,7.6,-14.4,14,1.6,28,BK); q.sym(6.4,19,-14.4,2.6,1,28,BK); q.sym(8.8,6.6,-10,7.6,9.6,36,Bf); q.sym(9.2,8,-10.6,6.8,6.6,1,BK); q.sym(9.6,16,-8,6,.8,30,Bf); q.sym(16.3,9,-6,.3,3,28,WH); [q.sym(16.35,13.2,4+i*3,.3,2.2,1.4,BK) for i in range(5)]
q.box(-6.4,8,13,12.8,17,3,BK); q.box(-4.6,9,15,9.2,21,8,Bf); q.box(-3.4,24.6,14.6,6.8,4.4,.8,BK); [q.box(-3.8,9,23+i*5,7.6,18-i*3.6,5.1,Bf) for i in range(4)]; q.box(-.6,24,24,1.2,8,16,Bf)
q.box(-1,20.6,-13,2,12,1.4,BK,('x',22,(0,20.6,-13))) ; q.sym(6.6,31,-8,1.6,1.4,21,BK); q.box(-8.2,31,-9,16.4,1.4,1.8,BK)
q.box(-21,5.4,-48,42,1,7,BK); q.box(-21,7,-44.4,42,1,3.6,Bf); q.sym(20.4,5.4,-48,.9,5.6,8,Bf); q.sym(2.4,6.2,-46,.8,3,4,KO)
q.sym(5,10,40,1,17,3.4,BK); q.box(-17,26,36,34,1.2,7,BK); q.box(-17,29,41,34,1.2,4.4,Bf); q.sym(16.8,19,35.6,.9,12,10,Bf); q.box(-1.2,10,43,2.4,3,2.4,RT); [q.sym(2,10,41,2.4,2.4,4.4,CH) for _ in(0,)]
[q.sym(10,22,-15,3.6,2.4,1.2,Bf) for _ in(0,)]; [q.sym(6.6,21.6,-14.6,4,.7,.7,KO) for _ in(0,)]; q.box(-5.4,9.2,2,10.8,3,10,BK); q.box(-5.4,11,10,10.8,14,2.6,BK,('x',14,(0,11,11)))
# ---------------- kolo a volant zvlášť (točí se), karoserie bez nich, do inventáře celé auto ----------------
for q in list(CARS):
    t=car(q.id+'_telo'); t.b=list(q.b); [wheel(q,x,8.6,z) for x in(-17,17) for z in(-29,28)]
q=car('auto_kolo'); wheel(q,0,16,0)
q=car('auto_volant')
for i,a in enumerate((0,22.5,45,-22.5)):
    r=('z',a,(0,16,0)) if a else None
    for s_ in(-1,1): q.box(-1.25,16+4.7*s_-.6,-.6+.02*i,2.5,1.2,1.2,BK,r); q.box(4.7*s_-.6,14.75,-.6+.02*i,1.2,2.5,1.2,BK,r)
q.box(-4.4,15.3,-.4,8.8,1.4,.8,KO); q.box(-.7,11.6,-.4,1.4,4,.8,KO); q.box(-1.7,14.4,-.8,3.4,3.2,1.4,BK); q.box(-1,10,.4,2,6,7,BK,('x',0,(0,0,0))) if 0 else None
for q in CARS: q.write(sub='auto')
print([(q.id,len(q.b)) for q in CARS])
if len(_v)>2:
    from view2 import *
    P=It('figurka',K=.5); P.b=[]; SKN=f('white_terracotta'); SH=f('gray_concrete',mul='#4aa0b0'); JN=f('gray_concrete',mul='#5060a0')
    P.box(-8,0,-4,16,24,8,SH); P.box(-8,24,-8,16,16,16,SKN); P.box(-8.2,34,-8.2,16.4,6.4,16.4,LEA2); P.box(-8,0,-24,7.8,8,24,JN); P.box(.2,0,-24,7.8,8,24,JN); P.box(-16,4,-16,8,8,20,SKN); P.box(8,4,-16,8,8,20,SKN); P.write(sub='auto',items=False)
    W,H=560,400; LK={'auto_sport':(-8.2,10.4,4,1,17),'auto_bugina':(-7.4,13,4,1.25,18.5),'auto_formule':(0,7.4,2,1,18),'auto_policie':(-8.2,12.4,2,1,17),'auto_taxi':(-8.2,12.4,2,1,17)}; ids=[c.id for c in CARS if c.id not in('auto_kolo','auto_volant')]; im=Image.new('RGB',(W*3,H*len(ids)))
    for r_,id in enumerate(ids):
        sx,sy,sz,ws,wx=LK.get(id,(-8.2,13.8,2,1,17))
        for c,(yaw,pit) in enumerate(((35,20),(90,4),(215,22))):
            v=View(W,H,96,yaw=0,pitch=0,bg=((120,150,180),(130,150,110)),SS=2); R=rotm('x',math.radians(-pit))@rotm('y',math.radians(yaw+180))
            def add(m,p,k,ro=np.eye(3)):
                for O,u,w,n_,tx,em in quads(m)[0]: v.quad(R@(ro@O*k+np.array(p)),R@(ro@u)*k,R@(ro@w)*k,R@(ro@n_),tx,1 if em else light(ro@n_),(W/2,H*.40))
            u=SC/32; Y=-1.0; add('squarestar:item/auto/'+id+('_telo' if os.path.exists(f'{RP}/models/item/auto/{id}_telo.json') else ''),(0,Y+.5*SC,0),SC)
            for x in(-wx,wx):
                for z in(-29,28): add('squarestar:item/auto/auto_kolo',(x*u,Y+8.6*ws*u,z*u),SC*ws)
            add('squarestar:item/auto/auto_volant',(sx*u,Y+(sy+8.2)*u,(sz-8.4)*u),SC*(.8 if id=='auto_formule' else 1),rotm('x',math.radians(-25))); add('squarestar:item/auto/figurka',(sx*u,Y+sy*u+.44,sz*u),.94)
            im.paste(v.image().convert('RGB'),(c*W,r_*H))
    im.save(_v[2]); [os.remove(f'{RP}/{p}') for p in('models/item/auto/figurka.json','textures/item/auto/figurka.png')]
