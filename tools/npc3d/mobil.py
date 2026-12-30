# Mobil se svítící obrazovkou. python3 mobil.py (potřebuje /tmp/npc3d)
import sys; sys.path.insert(0,'/tmp/npc3d')
from items3d import *
s=It('mobil',disp=D(ITEM,gui=rs((14,205,-14),1.0,(0,0,0)),fp=rs((8,196,4),.52,(1.4,3.6,1)),tp=rs((62,180,0),.46,(0,3,1.2)))); C=M('#20242e',.8)
s.c(0,15,28,2.6,C); s.box(-7.9,1,-1,15.8,26,2,STEEL); s.box(-6.6,3,-1.5,13.2,22.4,.5,G('#16324f'))
s.box(-6.6,22.6,-1.62,13.2,2.8,.3,G('#2a86ff')); cols=['#38d66a','#3a9bff','#ff5ab0','#ffb02e','#ffe03a','#9a5aff']
for i,c in enumerate(cols): s.box(3.2-(i%3)*4.2,16.4-(i//3)*5,-1.62,2.8,3.4,.3,G(c))
s.box(-5,5,-1.62,10,3.4,.3,G('#8fe3ff')); s.box(-1.2,1.2,-1.55,2.4,1,.4,G('#dff4ff')); s.box(-1,25.9,-1.55,2,.7,.4,BLK)
s.box(1.4,19.4,1.2,5,6.4,.9,BLK); s.box(2.6,22.6,1.9,2.6,2.6,.5,G('#7ac8ff')); s.box(2.6,20,1.9,2.2,2,.5,G('#7ac8ff')); s.box(7.4,16,-.6,.6,4,1.2,GOLD)
s.write(items=True)
from view2 import sheet
sheet(['mobil'],'/tmp/npc3d/mobil.png',cols=1,S=300)
