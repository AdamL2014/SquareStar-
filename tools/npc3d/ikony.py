# Ikonky aplikací do mobilu: hranaté 3D modely ve stejném stylu jako foťák a automat z mobil.py. python3 ikony.py <repo>/tools/web/ikony3d  (potřebuje /tmp/npc3d)
import sys,shutil; sys.path.insert(0,'/tmp/npc3d')
from items3d import *
A={}
def app(id,rot=(20,208,0)): s=It('app_'+id,disp=D(ITEM,gui=rs(rot,1))); s.maxs=3; A[id]=s; return s
WH=Mat('#f2f5fa','cloth',.5); BL=M('#3a7be0',1); GR=M('#3fae4a',.9); OR=M('#f0882a',.9); PU=M('#7a3fd8',1); DG=M('#4a5266',.9); WO=Mat('#9a6a3a','wood'); SK=Mat('#e6aa80','skin',.7); ST=Mat('#9aa0a8','cloth',1)
def face(t,w,h,_): [put(t,x,y,'#3a2a6a') for x in(3,4,w-5,w-4) for y in(6,7)]; [put(t,x,11,'#a05a40') for x in range(w//2-2,w//2+2)]
# ovladač
s=app('minihry',(34,206,0)); s.box(-15,10,-4,30,13,8,DG); s.sym(9,3,-4.4,9,14,8.8,DG,('z',-14,(13,16,0))); s.sym(9,22.6,-2,7,2,5,RED); s.box(-12.6,15,-5.4,8,2.8,1.8,WH); s.box(-10,12.4,-5.5,2.8,8,1.8,WH)
for x,y,c in((8,18.6,'#5cff7a'),(8,12.6,'#4aa8ff'),(5,15.6,'#ff5a4a'),(11,15.6,'#ffd84a')): s.box(x,y,-5.6,2.8,2.8,2,G(c))
s.sym(2.4,9.6,-6.4,4.6,4.6,3,BLK); s.box(-1.6,18,-4.8,3.2,1.6,1,G('#dfe8ff'))
# vystavená fotka se srdcem
s=app('gram',(12,206,0)); s.box(-13,0,-2,26,31,3,WH); s.box(-11,7,-2.6,22,21,1,G('#ff9a5a')); s.box(-11,7,-2.8,22,7,1,GR); s.box(4,20,-2.9,5,5,1,G('#ffe86a'))
for x,y,w,h in((-8,14,4,5),(-6,11,12,6),(4,14,4,5),(-4,8.6,8,3),(-2,6.4,4,3),(-7,17,5,3),(2,17,5,3)): s.box(x,y,-6,w,h,3.4,M('#e8283c',.8))
# přátelé
s=app('pratele',(12,206,0))
for x,c,h,z in((-9,'#3a7be0','#5a3420',0),(8,'#e0503a','#2a2430',3)): C=M(c,.9); s.box(x-7,0,z-4,14,13,8,C); s.box(x-6,13,z-6,12,12,12,SK,north=face); s.box(x-6.5,22,z-6.5,13,5,13,Mat(h,'cloth',1)); s.box(x-6.5,15,z+2,13,8,5,Mat(h,'cloth',1))
# klobouk s korunkou
s=app('kosmetika',(16,208,0)); s.c(2,32,3,28,Mat('#3a3148','cloth',1)); s.c(5,21,19,19,Mat('#3a3148','cloth',1)); s.c(5,21.8,5,19.8,RED); s.box(-4,5.4,-11,8,4.4,1.6,GOLD); s.c(24,23,2,21,Mat('#4a4060','cloth',1))
# obchod: truhlička s mincemi
s=app('obchod',(24,210,0)); s.c(0,28,12,18,WO); s.sym(12,0,-9.6,2.6,12.6,19.2,GOLD); s.c(11,28.4,2,18.4,GOLD); s.box(-14,13,4,28,11,5,WO,('x',-14,(0,13,8))); [s.box(x,12.4,z,5,2.2,5,GOLD) for x,z in((-11,-7),(-4.6,-6),(2.4,-7.4),(7,-4),(-8,-1),(0,-1))]; [s.box(x,14.5,z,5,2.2,5,M('#ffd23c',.8)) for x,z in((-7,-5),(0,-4.4),(5,-3))]; s.box(-2.4,6,-10.4,4.8,6,2,STEEL)
# noty
s=app('hudba',(20,210,0)); s.c(0,26,20,24,WO); s.c(20,27,3,25,Mat('#6a3f22','wood')); s.c(0,27,3,25,Mat('#6a3f22','wood')); s.c(22.6,15,.9,15,BLK); s.c(23,6,.9,6,GOLD); s.box(-8,6,-12.8,16,11,1.4,BLK); [s.box(-6.6+i*3.6,7.6,-13.4,2.4,h,1,G(c)) for i,(h,c) in enumerate(((4,'#5cff7a'),(7,'#ffd84a'),(5,'#ff8a3a'),(8,'#ff4a6a')))]; NO=G('#7df0ff'); s.box(4,26,-4,6,5,4,NO); s.box(8,29,-3.6,2,13,3,NO); s.box(8,39,-3.6,8,3,3,NO)
# úkoly: deska se seznamem
s=app('ukoly',(12,206,0)); s.box(-12,0,-1.4,24,32,3,WO); s.box(-10,2,-2.4,20,26,1.4,WH); s.box(-5,27,-3.2,10,5,4,STEEL)
for y in(21,14,7): s.box(-8.4,y,-3.2,4.4,4.4,1.2,GR); s.box(-2,y+1.2,-3,10,2,1,ST)
s.box(1,1,-6,3,16,3,OR,('z',-32,(2,4,0)))
# megafon
s=app('novinky',(16,246,0)); [s.box(-R,12-R,z,2*R,2*R,4.1,M(c,.9)) for z,R,c in((-16,11,'#f2f5fa'),(-12,9.4,'#e8402e'),(-8,7.6,'#e8402e'),(-4,6,'#e8402e'),(0,4.6,'#e8402e'),(4,4,'#4a5266'),(8,4,'#4a5266'))]; s.box(-7,5,-16.5,14,14,1,G('#ffd86a')); s.box(-2,0,2,4,9,4,BLK)
# slunce za mrakem
s=app('pocasi',(14,206,0)); s.box(2,14,4,16,16,6,G('#ffc92e')); [s.box(x,y,5,4,4,4,G('#ffa51e')) for x,y in((8,32),(20,20),(-4,30),(19,31))]; s.box(-19,2,-7,34,9,12,WH); s.box(-14,11,-6,20,7,10,WH); s.box(-9,18,-5,10,5,8,WH); [s.box(x,-6,-3,2,5,2,G('#5fc3ff')) for x in(-13,-3,7)]
# ozubené kolo
s=app('nastaveni',(14,208,0)); s.oct(-4,8,11,STEEL,'z',cy=16); s.oct(-5,10,6.4,DG,'z',cy=16); s.oct(-5.6,11.2,2.8,G('#5fc3ff'),'z',cy=16)
for k in range(4): s.box(-3,1.4,-3.4,6,29.2,6.8,STEEL,('z',(0,45,-45,0)[k],(0,16,0))) if k<3 else s.box(-14.6,13,-3.4,29.2,6,6.8,STEEL)
# domky
def house(id,wall,roof,x=0): 
    s=app(id,(20,212,0)); s.box(-11+x,0,-9,22,15,18,wall); [s.box(-14+i*3+x,14+i*3,-11,28-i*6,3.1,22,roof) for i in range(5)]; s.box(-3+x,0,-9.8,6,10,1.2,WO); s.box(1+x,4,-10.4,1.4,1.4,.8,GOLD); [s.box(q+x,6,-9.8,4,4.6,1.1,G('#8fdcff')) for q in(-9.4,5.4)]; s.box(6+x,18,3,4,11,4,M('#9a5a48',.9)); return s
house('spawn',Mat('#d9b98a','cloth',1),M('#3a7be0',.9)); s=house('rezidence',Mat('#e8d8b8','cloth',1),M('#c8402e',.9)); s.box(-18,-1.4,-14,34,1.6,26,Mat('#5aa83a','cloth',1.2)); s.box(-17,0,-12,6,5,6,Mat('#3f8f3a','cloth',1.2)); s.box(11.4,0,-12,2,7,2,WO); s.box(9.4,6,-14,6,6,6,Mat('#3f8f3a','cloth',1.2))
# spawn survivalu: stan s vlajkou
s=app('zakladna',(18,212,0)); [s.box(-16+i*2.7,i*4,-10,32-i*5.4,4.1,20,M('#3fae4a' if i%2 else '#2f8f3c',.9)) for i in range(6)]; s.box(-4,0,-10.8,8,11,1.4,BLK); s.box(-2.4,11,-10.8,4.8,4,1.4,BLK); s.box(-1,22,-1,2,14,2,WO); s.box(1,29,-.8,10,6.4,1.6,RED)
# recepty: otevřená kniha s mřížkou
s=app('recepty',(40,206,0)); [s.box(x,0,-12,16,2.4,25,WO) for x in(-16,0)]; [s.box(x,2.3,-11,14.6,2.6,23,WH) for x in(-14.8,.2)]; [s.box(3+i*3.6,4.8,-6+j*3.6,3,1.2,3,c) for i in range(3) for j,c in enumerate((GOLD,OR,BL))]; [s.box(-12.6,4.8,-7+j*4,w,.8,1.8,ST) for j,w in enumerate((10,7,10,6))]; s.box(-1.2,2,-14,2.4,3.4,27,RED)
# koruna
s=app('kralovstvi',(16,206,0)); s.c(0,30,8,16,GOLD); s.c(8,26,2,12,M('#a8201e',.8)); [(s.box(x-3,8,-8,6,h,3,GOLD),s.box(x-2.2,8+h,-7.6,4.4,4.4,2.6,G(c))) for x,h,c in((-12,8,'#5fc3ff'),(0,13,'#ff4a5a'),(12,8,'#5fc3ff'))]; [s.box(x-2,8,-8,4,4,3,GOLD) for x in(-6,6)]; [s.box(x-3,8,5,6,8,3,GOLD) for x in(-12,0,12)]; [s.box(x-2,2,-9,4,4,1.6,G(c)) for x,c in((-9,'#5cff7a'),(0,'#ff4a5a'),(9,'#5cff7a'))]
# úložiště: skříňka se šuplíky
s=app('uloziste',(18,212,0)); s.c(0,26,32,20,BL); s.c(31,27.4,2.4,21.4,DG)
for y in(2,12,22): s.box(-11,y,-11.4,22,8,2,WH); s.box(-4,y+3,-13,8,2.4,2,GOLD)
# klapka
s=app('studio',(14,208,0)); s.box(-15,0,-2.4,30,20,5,DG); s.box(-15,20.4,-2.4,30,5.4,5,WH); s.box(-15,26.4,-2.4,30,5.4,5,WH,('z',16,(-15,26,0))); [s.box(-13+i*8,20.3,-2.9,4,5.6,1,BLK) for i in range(4)]; [s.box(-13+i*8,26.3,-2.9,4,5.6,1,BLK,('z',16,(-15,26,0))) for i in range(4)]; [s.box(-12,y,-3,w,2,1,WH) for y,w in((14,24),(9,16),(4,20))]
# dílna: kladivo a tužka
s=app('dilna',(12,206,0)); s.box(-1.8,0,0,3.6,30,3.6,WO,('z',34,(0,14,0))); s.box(-7,24,-2,14,8,7.6,STEEL,('z',34,(0,14,0))); s.box(-2,4,-4.4,4,26,4,OR,('z',-36,(0,14,0))); s.box(-2,0,-4.3,4,4.1,3.8,WH,('z',-36,(0,14,0))); s.box(-1,-2.4,-3.4,2,2.6,2,BLK,('z',-36,(0,14,0))); s.box(-2,30,-4.3,4,3,3.8,RED,('z',-36,(0,14,0)))
# vylepšení: zlatá šipka nahoru
s=app('vylepseni',(12,204,0)); s.box(-5.5,0,-4,11,15,8,GOLD); [s.box(-16+i*4,14+i*4,-4,32-i*8,4.1,8,GOLD) for i in range(4)]; s.box(-2.4,2,-4.9,4.8,14,1.2,G('#fff2a8')); [s.box(-9+i*4,15.4+i*4,-4.9,18-i*8,2.4,1.2,G('#fff2a8')) for i in range(3)]
# radar: talíř na stojanu
s=app('radar',(10,214,0)); s.c(0,18,3,16,DG); s.c(3,6,10,6,STEEL); s.oct(-3,3,13,WH,'z',cy=20); s.oct(-5,2.1,11,M('#c8d2e0',.8),'z',cy=20); s.oct(-5.4,.6,7,BL,'z',cy=20); s.box(-1,19,-14,2,2,9,STEEL); s.box(-2.2,17.8,-16,4.4,4.4,3,G('#ff4a3a'))
# mikrofon
s=app('hlas',(12,212,-16)); s.oct(16,15,7,STEEL); [s.oct(y,1.4,7.3,DG) for y in(18.4,22,25.6)]; s.oct(30.8,2,5,STEEL); s.oct(13,3,7.6,GOLD); s.oct(0,13,4,BLK); s.box(-1.2,6,-4.8,2.4,4,1.2,G('#5cff7a'))
# parta: dort
s=app('parta',(20,208,0)); s.c(0,28,9,24,Mat('#ffb0cf','cloth',.8)); s.c(9,28.6,3,24.6,WH); s.c(12,20,8,17,Mat('#ffd9a0','cloth',.8)); s.c(20,20.6,2.6,17.6,WH); [(s.box(x-1.1,22.6,-3,2.2,7,2.2,M(c,.8)),s.box(x-.9,29.6,-2.8,1.8,3,1.8,G('#ffc83a'))) for x,c in((-6,'#4aa8ff'),(0,'#ff5a4a'),(6,'#5cd86a'))]; [s.box(-14.2+i*6.4,7,-12.6,3,3.4,1.4,WH) for i in range(5)]
# pohár
s=app('rekordy',(14,208,0)); s.c(0,18,5,14,WO); s.c(5,8,3,8,GOLD); s.c(8,4,6,4,GOLD); s.c(13,14,4,11,GOLD); s.c(17,20,14,16,GOLD); s.c(30,22,2.4,18,M('#ffd23c',.8)); s.sym(10,20,-1.6,6,2.6,3.2,GOLD); s.sym(13.4,20,-1.6,2.6,9,3.2,GOLD); s.sym(10,26.6,-1.6,6,2.6,3.2,GOLD); s.box(-3.4,20.6,-8.9,6.8,6.8,1.2,G('#fff2a8'))
# dárek
s=app('advent',(22,210,0)); s.c(0,26,18,26,RED); s.c(18,29,6,29,M('#d8362f',.8)); s.c(-.2,6,24.6,29.6,GOLD); s.box(-14.8,-.2,-3,29.6,24.6,6,GOLD); s.sym(1,24,-2,8,6,4,GOLD,('z',22,(1,24,0)))
# hry hráčů: kostka s očima ve čtyřech barvách
for i,c in enumerate(('#4fdc6a','#4b9cff','#b06aff','#ffa04a')): s=app(f'g{i}',(18,208,0)); B=M(c,1); s.c(4,24,22,22,B); s.sym(5,0,-9,6,4,18,M(c,1.2)); [s.box(x,14,-11.8,6,8,1.2,WH) for x in(-9,3)]; [s.box(x,15,-12.6,3,5,1.2,BLK) for x in(-7,5)]; s.box(-5,8,-11.8,10,2.6,1.2,BLK); s.c(26,3,5,3,STEEL); s.c(31,6,4,6,G('#ffe86a'))
# lišta: zvonek, zámek, telefon
s=app('zvuk',(14,206,0)); s.c(3,26,3.4,24,GOLD); s.c(6,20,11,18,GOLD); s.c(17,15,7,13,GOLD); s.c(24,5,4,5,GOLD); s.c(-1,7,4.2,7,DG); s.box(-7,9,-9.8,3,9,1.2,G('#fff2a8'))
s=app('heslo',(14,206,0)); s.c(0,24,18,12,GOLD); s.sym(5.6,17,-2.6,5,11,5.2,STEEL); s.box(-10.6,26,-2.6,21.2,5,5.2,STEEL); s.box(-2.4,8,-6.9,4.8,5,1.2,BLK); s.box(-1.2,3.6,-6.9,2.4,5,1.1,BLK)
s=app('telefon',(12,208,0)); s.c(0,18,33,4,DG); s.box(-7.6,3,-2.7,15.2,27,1,G('#2f6fe8')); [s.box(-6+i%3*4.4,20-i//3*5.4,-3.2,3.2,3.2,.8,G(c)) for i,c in enumerate(('#5cff7a','#ffd84a','#ff5a4a','#ff8ad8','#8affff','#ffffff'))]; s.box(-2,31,-2.6,4,1,.8,BLK)
for q in A.values(): q.write(sub='app',items=False)
if __name__=='__main__':
    from view2 import *; OUT=sys.argv[1]; os.makedirs(OUT,exist_ok=True)
    for n in A:
        a,b=(np.array(gui('squarestar:item/app/app_'+n,144,(v,)*3).convert('RGB'),float) for v in(0,255)); al=1-(b-a).mean(2)/255; c=np.where(al[...,None]>.01,a/np.maximum(al,.01)[...,None],0); m=Image.fromarray(np.clip(np.dstack([c,al*255]),0,255).astype(np.uint8),'RGBA'); m.crop(m.getbbox()).save(f'{OUT}/{n}.png')
        for f in(f'models/item/app/app_{n}.json',f'textures/item/app/app_{n}.png'): os.remove(f'{RP}/{f}')
    for n in('zpravy','fotak','galerie','emoty','hry','svitilna','selfie','pravek'): shutil.copy(f'{OUT}/../app/{n}.png',f'{OUT}/{n}.png')
