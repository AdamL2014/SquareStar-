# Kouzelná hůlka. python3 hulka.py (potřebuje /tmp/npc3d)
import sys; sys.path.insert(0,'/tmp/npc3d')
from items3d import *
s=It('hulka',disp=D(TOOL,gui=rs((20,205,-42),.86,(-.5,-.5,0)))); s.oy=-1; W=M('#3b2352',1.1); W2=M('#5a3a78',1)
s.oct(0,26,1.5,W); [s.oct(y,1.3,2.2,GOLD) for y in(0,6,12,25)]; s.oct(-2,2,1.8,G('#c77dff'))
for k in range(4): s.box(-2,13+k*3,-2,4,1,4,W2,('z',20 if k%2 else -20,(0,13.5+k*3,0)))
s.c(26.3,5.4,1.8,5.4,GOLD); s.sym(2.2,27.4,-.9,1.6,9,1.8,GOLD,('z',-14,(2.2,27.4,0))); s.box(-.9,27.4,2.2,1.8,9,1.6,GOLD,('x',14,(0,27.4,2.2))); s.box(-.9,27.4,-3.8,1.8,9,1.6,GOLD,('x',-14,(0,27.4,-2.2)))
s.c(29,4.4,9,4.4,G('#b45cff')); s.c(30.6,5.4,5,5.4,G('#c98bff')); s.c(38,2.6,3,2.6,G('#ecd2ff')); s.c(41,1.2,1.6,1.2,G('#ffffff'))
s.write(items=True)
from view2 import sheet
sheet(['hulka'],'/tmp/npc3d/hulka.png',cols=1,S=300)
