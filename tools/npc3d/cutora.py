# Čutora na vodu. python3 cutora.py (potřebuje /tmp/npc3d)
import sys; sys.path.insert(0,'/tmp/npc3d')
import items3d as I
from items3d import *
s=It('cutora',disp=D(ITEM,gui=rs((14,205,8),1.02,(0,0,0)))); L=M('#8a5a34',1.2); L2=M('#6b4324',1); B=M('#b98a4e',1)
q=.414*10
for i,a in enumerate((0,45)):
    r=('z',a,(0,11,0)) if a else None
    s.box(-10,11-q,-3.6+i*.02,20,2*q,7.2-i*.04,L,r); s.box(-q,11-10,-3.6+i*.03,2*q,20,7.2-i*.06,L,r)
    s.box(-10.8,11-q*.95,-1.2,21.6,1.9*q,2.4,L2,r); s.box(-q*.95,11-10.8,-1.2+i*.01,1.9*q,21.6,2.4,L2,r)
s.c(6.5,9,9,8.2,B); s.c(8.6,4.6,4.6,9,G('#4baaff')); s.c(12.6,2,2,9.02,G('#4baaff'))
s.c(21,6,3,5,L2); s.oct(24,3.4,2.4,IRON); s.oct(27.4,2.4,1.8,DW if 'DW' in dir(I) else L2); s.sym(8.4,17,-1,2,6,2,GOLD,('z',-18,(8.4,17,0)))
s.write(items=True)
from view2 import sheet
sheet(['cutora'],'/tmp/npc3d/cutora.png',cols=1,S=360)
