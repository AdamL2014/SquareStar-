# Díly letadel a vodorovných raket: šikmý kokpit, špičatý nos, kulatý trup, tryska a ploutev. python3 letadla.py [nahled.png]  (potřebuje /tmp/npc3d; předek = -z)
import sys; sys.path.insert(0,'/tmp/npc3d')
from items3d import *
L=[]
def q(id,g): s=It(id,K=1,disp=D(BLOCK,gui=rs(g,.6))); s.maxs=.66; L.append(s); return s
PL=Mat('#e4e9f1','metal',.6); PB=Mat('#c3ccd9','metal',.7); ST=Mat('#d8362f','metal',.8); NV=Mat('#2c3a5c','metal',.8); Z='z'
def seams(t,w,h,_): [put(t,x,y,'#a9b3c2') for x in(0,w-1) for y in range(h)]
# nos: špička, která se plynule zužuje
s=q('nosovka',(18,222,0))
for i,(R,m) in enumerate(((7.9,PL),(7.7,PL),(7.3,ST),(6.7,ST),(6,PL),(5.1,PL),(4,PL),(2.8,ST),(1.5,ST))): s.oct(8-2-i*2+(.2 if i==8 else 0),2.04,R,m,ax=Z,cy=8)
s.oct(-12.4,2.4,.6,STEEL,ax=Z,cy=8); s.box(-1,15.2,3.4,2,.9,2,G('#7dff4a'))
# trup: kulatý díl s okénky
s=q('valec',(20,228,0)); s.oct(-8,16,7.9,PL,ax=Z,cy=8); s.oct(-8,1.2,8.05,PB,ax=Z,cy=8); s.oct(6.8,1.2,8.05,PB,ax=Z,cy=8); s.sym(7.5,5.2,-7.9,.55,1.3,15.8,ST)
for z in(-5.4,-1.5,2.4): s.sym(7.45,7.6,z-.3,.5,3.6,3.6,NV); s.sym(7.7,8,z+.1,.5,2.8,2.8,G('#9fe0ff'))
# kokpit: spodek jako trup, sedačka, palubní deska a zakulacený překryt se sklem
s=q('cockpit',(20,222,0)); s.box(-3.3,.1,-8,6.6,2,16,PL); s.sym(3.27,.1,-8,6.5,1.6,16,PL,('z',45,(3.27,.1,0))); s.sym(6,4.6,-8,1.9,2.1,16,PL); s.sym(7.5,3.6,-7.9,.55,1.3,15.8,ST); s.box(-7.85,4.5,-7.98,15.7,2.4,2.2,PL); s.box(-5.4,1.6,-7.97,10.8,3.2,1.4,PL); s.box(-7.85,4.5,6.38,15.7,3.4,1.6,PL); s.box(-5.4,1.6,6.37,10.8,3.2,1.6,PL); s.box(-5.5,7.6,6.5,11,3.2,1.3,PL); s.box(-5,2,-6.6,10,.5,13,M('#3b404c'))
s.box(-5.9,5,-5.8,11.8,2.4,2.6,M('#3b404c')); s.box(-4.6,5.6,-3.3,9.2,1.5,.5,BLK); [s.box(x,6.05,-3,1.3,.7,.5,G(c)) for x,c in((-4,'#ff4a3a'),(-1.9,'#7dff4a'),(.5,'#4fc6ff'),(2.7,'#ffd23a'))]
s.box(-3.4,2.6,0,6.8,2.2,5.6,CU); s.box(-3.4,4.6,4.4,6.8,7.6,1.8,CU,('x',-8,(0,4.6,5))); s.box(-2.2,11.4,4.6,4.4,2,1.5,BLK,('x',-8,(0,4.6,5))); s.box(-.5,2.6,-2.2,1,3.6,1,IRON); s.box(-1.7,6,-2.4,3.4,.9,1.3,RED)
CG=GLASS('#8fdcff',78); s.box(-5.6,6.9,-7.6,11.2,.5,11.4,CG,('x',-43,(0,6.9,-7.6))); s.sym(5.6,6.8,-3.6,.5,5,9.8,CG); s.box(-5.4,14.3,.6,10.8,.5,3,CG); s.box(-5.6,14.4,3.4,11.2,.5,5.6,CG,('x',42,(0,14.4,3.4)))
s.sym(5.3,6.8,-7.9,.8,.8,11.8,ST,('x',-43,(0,6.9,-7.6))); s.sym(5.3,14.2,.5,.8,.8,3.2,ST); s.sym(5.3,14.2,3.3,.8,.8,6,ST,('x',42,(0,14.4,3.4))); s.box(-5.6,14.3,.3,11.2,.8,.9,ST); s.sym(5.7,6.6,-7.8,1.4,.7,14.6,PB)
# tryska: turbína vepředu, rozšířené hrdlo a žhavý plamen vzadu
s=q('tryska',(18,42,0)); s.oct(-8,9,7.9,PL,ax=Z,cy=8); s.oct(-8,1.2,8.05,ST,ax=Z,cy=8); s.oct(1,1.6,6.9,COP,ax=Z,cy=8); [s.oct(2.6+i*1.5,1.54,R,M('#4b505c',1.2) if i%2 else M('#616876',1.2),ax=Z,cy=8) for i,R in enumerate((5.4,6,6.6,7.1))]; s.oct(8.4,.5,6,G('#ff7a1e'),ax=Z,cy=8); s.oct(8.7,.5,4.2,G('#ffc24a'),ax=Z,cy=8); s.oct(9,.5,2.2,G('#fff3c8'),ax=Z,cy=8); [s.box(-1,15,z,2,1,2.4,COP) for z in(-5,-1)]; s.sym(7,7,-6,1.4,2,6,COP)
# ploutev: zkosené svislé křídlo
s=q('ploutev',(18,250,0))
for i in range(7): y=i*2.2; s.box(-.9+i*.05,y,-7+i*1.75,1.8-i*.1,2.24,14.4-i*1.45,ST if i in(4,5) else PL)
s.box(-1.6,0,-7.4,3.2,1.4,15,PB); s.box(-.7,15.2,3.6,1.4,1,2,G('#ff4a3a'))
def zar(i,b,sd,k,t):
    if b[6].glow: t[...,:3]=np.clip(t[...,:3]*(1,.84,.95,.76,1.05,.88,1,.8)[(k+i*3)%8],0,255)
    return t
if __name__=='__main__':
    for s in L: s.write(frames=8 if s.id=='tryska' else 1,fx=zar if s.id=='tryska' else None,ft=2)
    if len(sys.argv)>1:
        from view2 import sheet; sheet([s.id for s in L],sys.argv[1],cols=5,S=260)
