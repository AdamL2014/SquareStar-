# Zbraně ze staveb: 15 modelů, každý pro jednu stavbu. python3 zbrane.py (potřebuje /tmp/npc3d)
import sys; sys.path.insert(0,'/tmp/npc3d')
import items3d as I
from items3d import *
N0=len(REG)
def W(id,y=-2,g=.74,off=(-.5,-.5,0),tpz=.85): s=It(id,disp=D(TOOL,gui=rs((20,205,-42),g,off),tp=rs((0,-90,10),tpz,(0,4,.5)))); s.oy=y; return s
WOOD=M('#6b4526',1); DW=M('#3a2416',.9); LEA=M('#7a4a2a',1.1); BONE=M('#efe6cf',.9); BON2=M('#cdbf9d',.9); JADE=M('#2f9e6e',1); SAND=M('#dcc68a',1); OBS=M('#2a2140',.9); WHITE=M('#eef3f8',.8)
def grip(s,y0,h,m=LEA,w=3.2,ring=GOLD):
    s.c(y0,w,h,w,m)
    for k in range(int(h//2.6)): s.c(y0+.6+k*2.6,w+.5,.9,w+.5,ring if k%2==0 and ring else DW)
def blade(s,y0,h,w,t,m,edge=None,tip=4):   # čepel se špičkou z čím dál užších dílků
    s.c(y0,w,h,t,m); edge and s.sym(w/2-.2,y0+.5,-t*.3,1.1,h-.6,t*.6,edge)
    for k in range(tip): q=w*(1-(k+1)/(tip+1)); s.c(y0+h+k*1.7,q,1.7,t*(.95-.08*k),m)
# havarovaná loď: plazmový meč s reaktorem v záštitě
s=W('w_plazma'); grip(s,0,9,BLK,3.4,STEEL); s.oct(-2,2,2.6,STEEL); s.c(9,13,3,4.4,IRON); s.sym(5.4,8,-1.6,2.4,7,3.2,BLK); s.c(9.6,4.4,4.6,5,G('#ff7a3a')); s.c(13.4,2.4,27,1.4,STEEL); s.sym(1.6,14,-.9,2.2,27,1.8,G('#ff8c42',215)); s.sym(1.2,41,-.7,1.6,3,1.4,G('#ffd0a0',215)); [s.c(17+k*6,8,1.2,2.8,IRON) for k in range(4)]
# observatoř: hvězdná hůl s kroužícími prstenci
s=W('w_hvezda',g=.7); s.oct(0,34,1.5,M('#24346b',1)); [s.oct(y,1.4,2.2,GOLD) for y in(0,8,16,24,33)]; s.sym(2,34,-1,2,8,2,GOLD,('z',-24,(2,34,0))); s.c(36,5,5,5,G('#fff3b0')); s.c(37,7,3,3,G('#ffe066')); s.c(34.9,3,7.2,3,G('#ffe066')); s.box(-6.5,38,-.6,13,1.2,1.2,BRASS,('z',22,(0,38.5,0))); s.box(-.6,38,-6.5,1.2,1.2,13,BRASS,('x',22,(0,38.5,0))); s.box(6,40.3,-.9,1.8,1.8,1.8,G('#8fd3ff'))
# mlýn: palcát s pilovým kotoučem
s=W('w_pila',g=.72); grip(s,0,14,WOOD,3,BRASS); s.oct(14,16,1.5,DW); s.c(28,4.6,8,4.6,BRASS)
for a in(0,22.5,45,-22.5): s.box(-8.6,31-1.7,-.8,17.2,3.4,1.6,STEEL,('z',a,(0,31,0))); s.box(-1.7,31-8.6,-.79,3.4,17.2,1.58,STEEL,('z',a,(0,31,0)))
for a in(0,-45): s.box(-10.2,31-.8,-.5,20.4,1.6,1,IRON,('z',a+11,(0,31,0))); s.box(-.8,31-10.2,-.5,1.6,20.4,1,IRON,('z',a+11,(0,31,0)))
s.c(29,4,4,3.4,COPPER if 'COPPER' in dir(I) else BRASS); s.c(30,2,2,4.4,G('#ff5a3a'))
# strom světů: trnové kopí, liána a květ
s=W('w_trn',g=.66,off=(-1,-1,0)); s.oct(0,36,1.4,WOOD); LF=M('#4faa3a',1.1); [s.box(-2.2,3+k*4.6,-2.2,4.4,1.3,4.4,LF,('z',18 if k%2 else -18,(0,3.6+k*4.6,0))) for k in range(7)]; blade(s,36,6,5,1.8,M('#8fd14f',1),G('#c8ff7a'),4); s.sym(2,32,-.8,1.6,7,1.6,WOOD,('z',-32,(2,32,0))); s.box(1.6,27,-2.6,3,3,3,M('#ff7ab8',1)); s.box(2.4,27.8,-3,1.4,1.4,1.2,G('#fff08a'))
# leviatan: kostěná kosa
s=W('w_kosa',g=.66,off=(1,-1,0)); s.oct(0,38,1.5,BON2); [s.oct(y,2,2.2,BONE) for y in(0,9,18,27,36)]; s.c(37,5,5,4,BONE)
for k in range(8): s.box(-2-k*2.5,39.5-k*k*.24,-.9+.02*k,3.4,5.2-k*.52,1.8-.1*k,BONE,('z',4+k*4.4,(-k*2.5,40-k*k*.24,0)))
s.box(2,38,-1.2,4,3,2.4,BONE); s.sym(.8,38.6,-2.4,1.2,1.4,1,G('#ff3a3a'))
# ledová pevnost
ICE=G('#bfeaff',205); IC2=G('#6cc6ff',225)
s=W('w_led'); grip(s,0,9,M('#2c4a7a',1),3.2,WHITE); s.c(-2.4,4,2.6,4,IC2); s.sym(1,9,-1.6,6,2.6,3.2,WHITE); s.sym(6.4,9.6,-1.2,2.4,5,2.4,IC2,('z',-20,(6.4,10,0))); s.c(11,4.4,28,1.8,IC2); s.sym(2,12,-.6,1.8,22,1.2,ICE); [s.sym(3,15+k*7,-.5,3.4,2,1,ICE,('z',34,(3,15+k*7,0))) for k in range(3)]; [s.c(39+k*1.8,3.4-k*.9,1.8,1.6-.1*k,ICE) for k in range(3)]
# potopená kopule: příbojový trojzubec
SEA=M('#2a8f8a',1); s=W('w_priboj',g=.64,off=(-1,-1,0)); s.oct(0,30,1.5,SEA); [s.oct(y,1.5,2.2,GOLD) for y in(0,13,28)]; s.c(30,13,2.4,2.6,GOLD); s.c(32,2.2,13,2,SEA); s.sym(4.6,31,-1,2.2,11,2,SEA); s.c(45,1.2,2.4,1.2,G('#7ffff0')); s.sym(5.1,42,-.6,1.2,2.2,1.2,G('#7ffff0')); s.c(29.6,3.4,3.4,3.6,G('#4be3ff')); s.sym(3.2,38,-.7,1.6,1.6,1.4,SEA)
# houbová vesnička: palcát z muchomůrky
s=W('w_houba',g=.74); grip(s,0,8,DW,3,None); s.oct(8,16,2,M('#e9dcc0',1.1)); s.oct(22,2,3.2,M('#f7eeda',1)); RD=M('#c9302c',1.1); s.oct(24,4,9,RD); s.oct(28,3.4,7,RD); s.oct(31.4,2.4,4.2,RD); s.oct(23.2,.9,8,M('#f2e4c6',1))
for x,y,z,q in((-3,33.2,-1,2.6),(2,30.8,-6,2.4),(-6,30.6,-2,2.4),(4.6,30.8,2,2.4),(-4,26,-9.6,3),(5,25.4,-8.4,2.4),(8.2,26,-1.4,2.6),(-9.8,25.6,0,2.6),(-1,30.8,4.6,2.4),(2,25.6,7.6,2.6)): s.box(x,y,z,q,q*.8,q,WHITE)
# kráter: ozářená sekera
s=W('w_uran',g=.72); grip(s,0,30,M('#2b2f36',1),2.8,STEEL); s.c(27,5,12,4.4,OBS); s.box(-12,26,-1.4,10,14,2.8,OBS); s.box(-14,24.5,-.8,2.6,17,1.6,G('#7cff4f')); s.box(-15.4,27,-.5,1.8,12,1,G('#c9ffb0')); s.box(2,29,-1.2,6,6,2.4,OBS); s.box(7.6,30.4,-.8,3,3,1.6,G('#7cff4f')); s.c(31,3,4,5.2,G('#b4ff8a')); s.box(-9,31,-1.7,4,1.2,3.4,G('#7cff4f'))
# kolos: kamenná pěst na násadě
RK=M('#8b8f8a',1.3); MO=M('#5e8a3c',1.2); s=W('w_kolos',g=.7); grip(s,0,20,DW,3.4,GOLD); s.c(20,9,3,8,GOLD); s.c(23,15,12,12,RK); [s.box(-7.4+k*3.8,28,-8.4,3.4,7,4,RK) for k in range(4)]; s.box(7,24,-6,3.4,8,5,RK); s.c(34.8,13,1.4,10,MO); s.box(-7.8,23.6,2,4,8,4.4,MO); s.c(27,3.4,3.4,12.6,G('#ffd24a')); s.box(3,22.4,-6.3,3,3,.6,MO)
# geoda: krystalové kopí
A1=G('#b266ff',235); A2=G('#e3bcff',220); s=W('w_krystal',g=.66,off=(-1,-1,0)); s.oct(0,30,1.4,OBS); [s.oct(y,1.3,2.1,M('#d9d3e8',1)) for y in(0,10,20,29)]; s.c(31,5.4,9,3.4,A1); s.c(40,3.8,4,2.6,A1); s.c(44,2,3,1.6,A2); s.sym(2,30,-1.2,2.6,9,2.4,A2,('z',-26,(2,30,0))); s.sym(1.6,28,-1,2,6,2,A1,('z',-45,(2,29,0))); s.box(-1,29,1,2,7,2,A2,('x',24,(0,29,1))); s.box(-1,29,-3,2,7,2,A2,('x',-24,(0,29,-1)))
# pagoda: katana
s=W('w_katana',g=.72); grip(s,0,13,M('#1d1d24',.8),2.8,M('#b3202a',1)); s.c(-1.4,3.4,1.6,3.4,GOLD); s.oct(13,1.3,3.6,GOLD); s.c(14.3,2.6,2,1.8,BRASS)
for k in range(9): s.box(-1.3+k*k*.055,16+k*3.2,-.6,2.7-k*.06,3.4,1.2,STEEL); s.box(-1.9+k*k*.055,16+k*3.2,-.3,.8,3.4,.6,WHITE)
s.box(3.4,44.6,-.5,1.4,2,1,WHITE); s.box(1.4,8,1.4,1,7,.8,M('#b3202a',1),('x',20,(1.4,14,1.4))); s.box(-1.4,6.4,1.4,1,8,.8,M('#d9404a',1),('x',28,(-1.4,14,1.4)))
# aréna: gladius
s=W('w_gladius'); grip(s,0,9,LEA,3.2,GOLD); s.oct(-3,3,2.8,GOLD); s.c(9,12,2.8,4.4,GOLD); s.sym(5.4,8.4,-1.6,2,4,3.2,GOLD); s.c(9.4,3,2.4,5,G('#ff3a3a')); blade(s,11.8,21,6.2,1.8,STEEL,WHITE,5); s.c(12,1.4,19,2.3,BRASS)
# strašidelný dům: duší dýka
s=W('w_duch',g=.9,off=(0,0,0)); grip(s,0,9,BLK,3,M('#5b6b78',1)); s.c(-3.4,4.6,4,4.4,WHITE); s.sym(.6,-2.4,-2.5,1.3,1.4,.6,BLK); s.c(9,9,2.2,3.4,M('#4a5560',1)); s.sym(4,9.6,-1,3,1.8,2,M('#4a5560',1),('z',24,(4,10,0)))
for k in range(6): s.box(-2+(.8 if k%2 else -.8),11.2+k*3,-.8,4-k*.42,3.1,1.6-.12*k,G('#9ffcff',200))
s.c(12,1.2,15,2,G('#ffffff',230))
# pyramida: chopeš
s=W('w_chopes',g=.74); grip(s,0,11,M('#1f5fa8',1),3.2,GOLD); s.oct(-2.4,2.4,2.6,GOLD); s.c(11,7,2.2,4,GOLD); s.c(13,3,12,1.8,GOLD); s.c(14,1.2,10,2.4,G('#38d6c8'))
for k in range(8): a=k*.36; s.box(1.2-7.6*math.sin(a)*1.0,25+k*1.9,-.8+.01*k,4.2,3.2,1.6,GOLD,('z',12-k*7,(1.2-7.6*math.sin(a)+2,26.5+k*1.9,0)))
s.c(24,4,3,3.4,G('#ff5a3a'))
if __name__=='__main__':
    for s in REG[N0:]: s.write(items=True)
    from view2 import sheet,fpsheet
    L=[s.id for s in REG[N0:]]; sheet(L,'/tmp/npc3d/zbrane.png',cols=5,S=230); fpsheet(L[:8],'/tmp/npc3d/zbrane_fp.png'); print(L)
