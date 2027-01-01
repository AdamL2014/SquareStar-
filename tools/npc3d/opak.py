# Dvě opačné dimenze (Obrov a Mrňov): brouci, stroje, bossové, předměty a rudy. python3 opak.py (potřebuje /tmp/npc3d, čelo modelů = -z)
import sys; sys.path.insert(0,'/tmp/npc3d')
import items3d as I
from items3d import *
N0=len(REG)
def P(id,K=.5): return It(id,K=K,disp=ITEM)
SK=Mat('#e6aa80','skin',.7); CH=M('#5a2416',1); CH2=M('#7a3420',1); EYE=G('#ffd84a'); GRN=M('#4f7a3a',1); GR2=M('#3a5c2c',1); ROCK=Mat('#a9a39a','cloth',1.2); ROC2=Mat('#8a847c','cloth',1.2); BLU=M('#3a6ae0',1); BRK=Mat('#b9785a','cloth',1.1)
# mravenec: tělo, nohy ve dvou střídavých trojicích
s=P('op_mravenec_telo'); s.oct(6,13,7.5,CH,'z',cy=12); s.oct(18.6,5,5,CH2,'z',cy=12); s.oct(-7,13,4.6,CH2,'z',cy=11); s.c(8,13,10,11,CH,('x',0,(0,0,0))); s.b[-1]=(-6.5,7.6,-18,13,10,11.4,CH,None,{})
s.sym(4.6,12.4,-16.6,2.4,3.6,4,EYE); s.sym(1.6,8,-24,2.2,2.2,6.6,BLK,('y',18,(1.6,8,-18))); s.sym(3.4,8.2,-26.4,1.6,1.8,4,BONE if 'BONE' in dir(I) else WHITE,('y',-22,(4,8,-24))); s.sym(2.6,17,-17,1.2,8,1.2,BLK,('x',-24,(0,17,-17))); s.sym(2.4,22.6,-27,1.4,1.4,7,BLK)
s.c(17.6,6,1.4,8,CH2); [s.box(-7.2+.4*k,9,8+k*4,14.4-.8*k,7,1,BLK) for k in range(3)]
for n,zz in(('a',((-5,1),(4,1),(0,-1))),('b',((-5,-1),(4,-1),(0,1)))):
    s=P('op_mravenec_noha_'+n)
    for z,sd in zz:
        a=20 if sd>0 else -20; x=4 if sd>0 else -16; s.box(x,9.6,z-.9,12,2,1.8,BLK,('z',a,(4*sd,10.6,z))); x2=13.6 if sd>0 else -15.4; s.box(x2,0,z-.8,1.8,14.4,1.6,CH,('z',10*sd,(14.4*sd,14,z)))
# beruška
LB=M('#d8281e',.9); s=P('op_beruska_telo'); s.c(4,24,4,26,BLK); s.c(8,26,6,26,LB); s.c(14,23,5,22,LB); s.c(19,16,3.4,15,LB); s.box(-.7,8,-12,1.4,14.9,25.4,BLK); s.box(-7,5,-21,14,10,9,BLK); s.sym(3.4,9.4,-21.8,3.4,3.8,2,WHITE); s.sym(4.4,10,-22.4,1.6,2.4,1,DK); s.sym(3,15,-18,1,7,1,BLK,('z',-20,(3,15,-18)))
for x,y,z,q in((9.2,10,-6,5),(8.4,15.6,2,5.4),(3.4,20,-4,4),(9.6,9.6,6,5),(3.6,20,4,3.6)): s.sym(x,y,z,q,3.2,q,BLK)
for n,o in(('a',0),('b',1)):
    s=P('op_beruska_noha_'+n); [s.box(11 if (k+o)%2 else -15,0,-9+k*8,4,5.6,2.2,BLK) for k in range(3)]
# šnek
SL=Mat('#c9b27a','skin',1); s=P('op_snek_telo'); s.c(0,13,5,46,SL); s.b[-1]=(-6.5,0,-22,13,5,46,SL,None,{}); s.box(-4.6,4,-24,9.2,12,9,SL,('x',-14,(0,4,-20))); s.sym(2,15,-25,1.6,11,1.6,SL,('z',-12,(2,15,-25))); s.sym(3.8,25,-25.6,3,3,3,DK)
SH=Mat('#a8643a','wood'); SH2=Mat('#d99a5a','wood'); s=P('op_snek_ulita'); s.oct(-7,14,14,SH,'x',cy=17,cz=4,m2=SH2); s.oct(-9,18,9,SH2,'x',cy=17,cz=4,m2=SH); s.oct(-10.4,20.8,4.4,SH,'x',cy=17,cz=4)
# tank
s=P('op_tank_telo'); s.b.append((-10,6,-15,20,9,30,GRN,None,{})); s.sym(10,1,-17,5.4,10,34,BLK); [s.sym(15,2.6,-14+k*7.4,1,6,6,STEEL) for k in range(4)]; s.box(-8,9,-16.4,16,4,2,GR2); s.sym(4,10,-16.9,3,2.4,1,G('#fff2a8')); s.box(-7,15,7,14,2,7,GR2)
s=P('op_tank_vez'); s.oct(15,7,8.4,GR2); s.oct(-24,18,1.7,STEEL,'z',cy=18.6); s.oct(-26.6,3.4,2.5,BLK,'z',cy=18.6); s.c(22,7,2,7,GRN); s.box(3.6,22,3,.8,12,.8,BLK); s.box(4.4,29,3,7,4.4,.7,RED); s.c(23,4.4,4.4,4.4,SK); s.c(26.6,5.2,2.2,5.2,BLU)
# letadélko
s=P('op_letadlo'); s.b.append((-4,6,-16,8,8,20,RED,None,{})); s.box(-2.8,7,4,5.6,6,16,RED); s.box(-26,5,-11,52,1.4,9,WHITE); s.box(-26,17,-11,52,1.4,9,RED); s.sym(18,6.4,-9,1,10.8,1,WD); s.sym(18,6.4,-5,1,10.8,1,WD); s.sym(3,13.6,-8,1,3.6,1,WD); s.box(-9,10,16,18,1.2,5,WHITE); s.box(-.7,10,15,1.4,9,6,RED); s.c(13.4,4.6,5,4.6,SK,z if False else None); s.b[-1]=(-2.3,13.4,-1,4.6,5,4.6,SK,None,{}); s.box(-2.7,16.6,-1.4,5.4,2.2,5.4,LE2); s.sym(.4,15.4,-1.8,1.8,1.6,.8,G('#9fe8ff')); s.sym(4,0,-10,1,6,1,BLK); s.sym(3.6,-1.4,-12,1.8,4,4,BLK)
s=P('op_vrtulka'); s.box(-10,-1,-1,20,2,.8,WD); s.box(-1,-10,-1.1,2,20,.8,WD); s.c(-1.4,2.8,2.8,2.8,GOLD)
# hrad na nohách s králem
s=P('op_hrad_telo'); s.c(20,42,16,34,ROCK); s.c(18,46,3,38,ROC2); [s.box(-21+k*7,36,z,4.4,4,3,ROCK) for k in range(7) for z in(-17,14)]; [s.sym(18,36,-11+k*7,3,4,4.4,ROCK) for k in range(4)]
for z in(-20,10): s.sym(14,16,z,10,28,10,ROC2); s.sym(13,44,z-1,12,3,12,ROCK); s.sym(14.6,47,z+.6,8.8,4,8.8,BLU); s.sym(16.4,51,z+2.4,5.2,4,5.2,BLU); s.sym(18.4,55,z+4.4,1.2,7,1.2,WD)
s.c(36,18,10,16,ROCK); s.c(46,20,2.6,18,ROC2); s.box(-7,20,-18.2,14,12,2,BLK); [s.box(-6+k*3.4,20,-18.8,1.4,12,1,STEEL) for k in range(4)]; s.sym(9,25,-17.8,5,5,1.4,G('#ffcf5a')); s.b+= [(-3.4,48.4,-5,6.8,7,5.6,RED,None,{}),(-3,55,-5.4,6,5.6,6,SK,None,{}),(-3.4,60,-5.8,6.8,1.8,6.8,GOLD,None,{})]; [s.box(x,61.6,z,1.4,2.2,1.4,GOLD) for x in(-3.4,-.7,2) for z in(-5.8,-.4)]; s.sym(.7,57.6,-5.9,1.3,1.4,.7,DK)
s.oct(-25,10,3,BLK,'z',cy=23.6,cx=14.5); s.oct(-25,10,3,BLK,'z',cy=23.6,cx=-14.5)
s=P('op_hrad_noha'); s.oct(6,15,4,STEEL); s.c(18,10,5,10,BRASS); s.c(0,14,6,18,IRON); s.b[-1]=(-7,0,-11,14,6,18,IRON,None,{}); [s.box(-6.4+k*4.6,0,-13,3.6,4,3,BRASS) for k in range(3)]
# obří bota
LT=Mat('#6a4028','cloth',1.2); s=P('op_bota'); s.box(-9,0,-26,18,3.6,52,Mat('#2a2622','cloth',1)); [s.box(-9.4,-1,-25+k*6.6,18.8,2,3.6,BLK) for k in range(8)]; s.box(-8,3.4,-24,16,11,26,LT); s.box(-7,13,-16,14,5,16,LT); s.box(-8,3.4,1,16,36,23,LT); s.box(-9,37,0,18,5,25,Mat('#8a5a3a','cloth',1.2)); s.box(-8.4,3.4,-25,16.8,6,7,Mat('#4a2c1c','cloth',1)); [s.box(-5.6,14+k*3.6,-14.5+k*4.4,11.2,1.6,2,Mat('#e8d8a8','cloth',.8)) for k in range(4)]; s.box(-5.4,40,3,10.8,8,18,Mat('#3a5a9a','cloth',1.2))
# ---- zbraně a předměty ----
def W(id,y=-2,g=.74,off=(-.5,-.5,0)): s=It(id,disp=D(TOOL,gui=rs((20,205,-42),g,off),tp=rs((0,-90,10),.85,(0,4,.5)))); s.oy=y; return s
def grip(s,y0,h,m,w=3.2):
    s.c(y0,w,h,w,m); [s.c(y0+.6+k*2.6,w+.5,.9,w+.5,GOLD) for k in range(int(h//2.6))]
s=W('w_kusadla'); grip(s,0,10,LEA); s.c(10,9,5,6,CH); s.sym(1.6,11.6,-3.6,2,2.4,1,EYE)
for k in range(7): s.sym(3.4+2.6*math.sin(k*.5)-.3*k*(k>3),15+k*3.4,-1.3+.1*k,3.4-k*.3,3.8,2.6-.2*k,CH2 if k%2 else CH,('z',-14+k*8,(4+2.6*math.sin(k*.5),16+k*3.4,0)))
s.sym(.6,37.6,-.6,1.6,3,1.2,G('#a8ff5a'))
s=W('w_pero',g=.68,off=(-1,-1,0)); s.oct(0,42,1.1,Mat('#f4ead2','cloth',.6))
for k in range(14): w=3+7*math.sin((k+1.2)/15.5*math.pi); s.sym(.6,10+k*2.5,-.5+.01*k,w,2.3,1,Mat(('#ffffff','#f2e2c8')[k%2] if k<9 else('#e88a3a','#c85a28')[k%2],'cloth',.9),('z',24,(.6,10+k*2.5,0)))
s=It('w_delo',disp=D(TOOL,gui=rs((20,215,0),.7),fp=rs((0,-4,0),.62,(1,3,0)),tp=rs((0,0,0),.7,(0,3,-3)))); s.oct(-20,26,4.6,DK,'z',cy=12); s.oct(-22,4,5.8,GOLD,'z',cy=12); s.oct(-22.6,3,3.4,G('#ff8a3a'),'z',cy=12); s.oct(3,4,5.4,GOLD,'z',cy=12); s.oct(7,5,3,DK,'z',cy=12); s.sym(5,2,-6,2,9,12,WD); s.oct(-9,18,4.4,WD,'x',cy=4,cz=-3) ; s.c(-4,3.4,10,3.4,LEA); s.box(-.6,16,8,1.2,5,1.2,WHITE); s.box(-1.1,20.6,7.6,2.2,2.2,2.2,G('#ffd84a'))
s=It('kral_koruna',disp=D(ITEM,head={'translation':[0,13.2,0],'scale':[1.02]*3},gui=rs((18,205,0),1))); s.c(0,20,6,20,GOLD); s.c(.4,17,6.4,17,RED); [s.box(x-2,6,z-2,4,5,4,GOLD) for x in(-8,0,8) for z in(-8,8)]; [s.box(x-2,6,-2,4,5,4,GOLD) for x in(-8,8)]; [s.box(x-1.3,11,z-1.3,2.6,2.6,2.6,G(c)) for x,z,c in((-8,-8,'#5fc3ff'),(0,-8,'#ff4a5a'),(8,-8,'#5fc3ff'),(-8,8,'#5cff7a'),(0,8,'#ffd84a'),(8,8,'#5cff7a'))]; [s.box(x-1.6,1.6,-10.8,3.2,3.2,1.4,G(c)) for x,c in((-6,'#5cff7a'),(0,'#ff4a5a'),(6,'#5cff7a'))]
AM=G('#ffa51e',225); AM2=G('#ffd27a',235); s=It('medovec'); s.c(0,14,16,11,AM); s.c(3,18,9,8,AM); s.c(4,9,16,8,AM2); s.b.append((-2,8,-6.4,4,3,2,DK,None,{})); s.sym(2,7,-6.2,3,1,1,DK,('z',-24,(2,7.5,-6))); s.sym(2,10.6,-6.2,3,1,1,DK,('z',24,(2,11,-6)))
TQ=G('#3ae0d0',235); s=It('drobit'); [s.box(x,y,z,q,q*1.5,q,TQ if k%2 else G('#a8fff4',235),('z',a,(x,y,z))) for k,(x,y,z,q,a) in enumerate(((-8,0,-3,6,12),(0,0,-5,7,-8),(4,0,2,5,-22),(-4,0,3,5,16),(-2,7,-2,5,4)))]
s=It('zlate_vejce'); s.oct(0,4,7,GOLD); s.oct(3,10,9,GOLD); s.oct(13,5,7.4,GOLD); s.oct(18,4,5,GOLD); s.oct(22,2,2.6,GOLD); [s.box(x,y,z,2.4,2.4,1.4,G('#fff6c0')) for x,y,z in((-5,7,-9.6),(2,11,-9.6),(-1,15.6,-8.2))]
s=It('pecet'); s.oct(-2.6,5.2,11,RED,'z',cy=12); s.oct(-3.6,7.2,7.6,M('#e84a40',.9),'z',cy=12); s.box(-5,9,-4.8,10,3,1.4,GOLD); [s.box(x,11.8,-4.8,2.4,4.4,1.4,GOLD) for x in(-5,-1.2,2.6)]; s.sym(1,-7,-1,5,9,1.6,BLU,('z',14,(1,2,0)))
s=It('houbomet'); s.oct(0,12,3.6,Mat('#f2e6cc','cloth',1)); s.oct(12,4,11,RED); s.oct(16,4,8,RED); s.oct(20,2.4,4.6,RED); s.oct(-11,4,8,M('#9a6a42',1)); s.oct(-14.6,3.6,5,M('#9a6a42',1)); [s.box(x,y,z,3.4,3,3.4,WHITE) for x,y,z in((-8,15,-7),(3,15.4,-9),(-2,19,-6.6),(6,14,1))]; s.sym(1,4,-4.2,1.4,2,.8,DK); s.oct(5,2,4.6,GOLD)
if __name__=='__main__':
    for s in REG[N0:]: s.write(items=True)
    from PIL import ImageDraw; import random
    for id,base,cols in(('medovec_ruda','coarse_dirt',('#8a4a10','#e8901a','#ffc04a','#fff0b0')),('drobit_ruda','stone',('#0f6a66','#22b8ac','#5cf0e0','#e0fffa'))):
        im=Image.open(f'/tmp/van/assets/minecraft/textures/block/{base}.png').convert('RGBA').crop((0,0,16,16)); random.seed(7); d=ImageDraw.Draw(im)
        for x,y in((2,2),(9,1),(5,7),(11,8),(1,11),(8,12)):
            for dx,dy,c in((0,0,0),(3,0,0),(0,3,0),(3,3,0),(1,0,1),(2,0,1),(0,1,1),(0,2,1),(3,1,0),(3,2,0),(1,3,0),(2,3,0),(1,1,3),(2,1,2),(1,2,2),(2,2,1)): d.point(((x+dx)%16,(y+dy)%16),cols[c])
        im.save(f'{RP}/textures/block/{id}.png'); json.dump({'parent':'minecraft:block/cube_all','textures':{'all':f'squarestar:block/{id}'}},open(f'{RP}/models/block/{id}.json','w')); json.dump({'model':{'type':'minecraft:model','model':f'squarestar:block/{id}'}},open(f'{RP}/items/{id}.json','w'))
    f='/tmp/rpnew/assets/minecraft/blockstates/note_block.json'; b=json.load(open(f))
    for n,id in((23,'medovec_ruda'),(24,'drobit_ruda')):
        for q in('false','true'): b['variants'][f'instrument=bit,note={n},powered={q}']={'model':f'squarestar:block/{id}'}
    json.dump(b,open(f,'w'))
    from view2 import sheet,fpsheet
    L=[s.id for s in REG[N0:]]; sheet(L,'/tmp/npc3d/opak.png',cols=8,S=230); fpsheet(['w_kusadla','w_pero','w_delo','houbomet'],'/tmp/npc3d/opak_fp.png'); print(len(L))
