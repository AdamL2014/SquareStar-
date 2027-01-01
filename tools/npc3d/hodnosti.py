# Odznaky hodností v království: kovový štít se stuhou a znakem. python3 hodnosti.py
import sys; sys.path.insert(0,'/tmp/npc3d')
import items3d as I
from items3d import *
N0=len(REG); B=M('#3a6ae0',1)
def odznak(id,pole,lem,st):
    s=It(id); s.box(-9,2,-1.6,18,16,3.2,lem); s.box(-7,-2,-1.6,14,4,3.2,lem); s.box(-4,-5,-1.6,8,3,3.2,lem); s.box(-7.4,3.4,-2.6,14.8,13,2,pole); s.box(-5.6,-.6,-2.6,11.2,4,2,pole); s.box(-2.8,-3.4,-2.6,5.6,2.8,2,pole)
    for k in range(st): s.box(-9+(18-3)/max(1,st-1)*k if st>1 else -1.5,18,-1.4,3,3,2.8,lem)
    return s
SIL=Mat('#c8ccd4','metal') if False else STEEL
s=odznak('h_kral',M('#8a1f2a',1),GOLD,3); s.box(-5,5,-3.8,10,3,1.6,GOLD); [s.box(x,8,-3.8,2.4,4.6,1.6,GOLD) for x in(-5,-1.2,2.6)]; [s.box(x,12,-3.9,1.6,1.6,1.4,G('#ff5a6a')) for x in(-4.6,-.8,3)]
s=odznak('h_vevoda',M('#5a2a8a',1),GOLD,2); s.box(-5,5,-3.8,10,2.6,1.6,STEEL); [s.box(x,7.6,-3.8,2,3.4,1.6,STEEL) for x in(-5,-1,3)]; s.box(-1,1,-3.7,2,3,1.4,G('#d8a8ff'))
s=odznak('h_admiral',M('#14386a',1),GOLD,2); s.box(-1,0,-3.8,2,12,1.6,STEEL); s.box(-3.6,9,-3.8,7.2,1.8,1.6,STEEL); s.box(-1.8,12,-3.8,3.6,3,1.6,STEEL); s.box(-.7,12.8,-4,1.4,1.4,2,BLK); s.sym(1,-.6,-3.8,4,2,1.6,STEEL,('z',24,(1,0,0))); s.sym(4.4,1.4,-3.8,1.8,3.6,1.6,STEEL)
s=odznak('h_general',M('#3a5c2c',1),GOLD,4)
for a in(-45,45): s.box(-.9,-1,-3.8,1.8,15,1.4,STEEL,('z',a,(0,7,0))); s.box(-2.8,2,-4,5.6,1.4,1.6,GOLD,('z',a,(0,7,0)))
s=odznak('h_pokladnik',M('#a06a14',1),STEEL,1); [s.box(-4,2+k*3,-3.8,8,2.4,1.8,GOLD) for k in range(4)]; s.box(-1,12,-4.2,2,2,1.4,G('#fff0a8'))
s=odznak('h_stavitel',M('#b0562a',1),STEEL,1); s.box(-.9,-1,-3.8,1.8,12,1.4,WD,('z',-30,(0,6,0))); s.box(-4,10,-4.2,8,4,2.2,STEEL,('z',-30,(0,6,0)))
s=odznak('h_rytir',M('#4a6a9a',1),STEEL,1); s.box(-1,2,-3.8,2,11.6,1.4,WHITE); s.box(-3.6,3.6,-4,7.2,1.6,1.6,GOLD); s.box(-.9,-.6,-3.8,1.8,3,1.4,WD)
s=odznak('h_obcan',M('#7a8a5a',1),WD,0); s.box(-4,1,-3.8,8,6,1.5,Mat('#e0c080','cloth',1)); [s.box(-5+k,7+k*1.6,-4,10-2*k,1.6,1.8,RED) for k in range(4)]; s.box(-1.2,1,-4,2.4,3.6,1.4,BLK)
s=It('h_hrad'); s.box(-9,0,-5,18,10,10,Mat('#a9a39a','cloth',1.2)); [s.sym(6,0,z,6,15,6,Mat('#8a847c','cloth',1.2)) for z in(-7,1)]; [s.sym(6.6,15,z+.6,4.8,4,4.8,B) for z in(-7,1)]; s.box(-2.4,0,-5.6,4.8,6,1.4,BLK); s.box(-.6,10,-.6,1.2,12,1.2,WD); s.box(.6,17,-.5,6,4.6,1,RED)
if __name__=='__main__':
    for s in REG[N0:]: s.write(items=True)
    from view2 import sheet
    sheet([s.id for s in REG[N0:]],'/tmp/npc3d/hodnosti.png',cols=5,S=220)
