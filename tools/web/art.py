"""Obrázky pro web: postavy a předměty (WebP s průhledností), textury vrstev Marsu, mapa lobby shora."""
import sys,os,json,math,random; sys.path[:0]=['/tmp/npc3d','/tmp/str']
from poses import *
import view2
from view2 import quads,disp,light,BLK
OUT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../web/src/img/'); os.makedirs(OUT,exist_ok=True)
def cut(v,name,H):
    im=v.image().convert('RGBA'); a=Image.fromarray(((v.z<1e8)*255).astype(np.uint8)).resize(im.size,Image.LANCZOS)
    for _,x0,y0,tr,z,cc,al in v.blend: pass
    im.putalpha(a); im=im.crop(a.getbbox()); im=im.resize((max(1,round(im.width*H/im.height)),H),Image.LANCZOS) if im.height>H else im
    im.save(OUT+name+'.webp',quality=88,method=6); return im.width,im.height
def npc(id,t,yaw,H=420,S=13):
    P=dump([id],[str(t)])[id][str(t)]; v=View(int(60*S),int(62*S),S,yaw=yaw,pitch=8,SS=2,bg=((60,34,30),(60,34,30)))
    for g,q in P.items(): v.model(id,g,qm(*q[3:]),np.array(q[:3])+[0,L,0],(30*S,54*S))
    print(id,cut(v,'npc-'+id,H))
def item(m,H=150):
    q,d=quads('squarestar:item/'+m); R,s,t=disp(d.get('gui'),BLK); F=rotm('y',math.pi); S=420; v=View(S,S,S*.8,yaw=0,pitch=0,bg=((60,34,30),(60,34,30)),SS=2)
    for o,u,w,n,tx,em in q:
        n2=F@R@(n/s); n2/=np.linalg.norm(n2); v.quad(F@(R@(o*s)+t),F@R@(u*s),F@R@(w*s),n2,tx,1 if em else light(F@n2),(S/2,S/2))
    print(m,cut(v,m.split('/')[-1],H))
for a in (('pvp',60,24),('battle',200,20),('hide',60,18),('race',290,-22),('fun',170,20),('survival',60,24),('redstone',300,20),('vidrift',290,-20),('ai',200,18),('rocket',200,22),('knight',60,16),('arcade',60,-20),('beggar',30,12)): npc(*a)
for m in ('i3d/meteorit_raw','i3d/motor','i3d/rocket','i3d/home','i3d/backpack','crate_legendary','i3d/launchpad','i3d/hammer','i3d/recipes','i3d/globe','i3d/music'): item(m)
for m in ('space_ration','moon_rock','meteor_grenade','star_shard','jetpack','gravity_boots','oxygen_helmet','laser_pistol','plasma_sword'):
    item(m,64); os.rename(OUT+m+'.webp',OUT+'loot-'+m+'.webp')
# ---------- vrstvy Marsu ----------
def tile(seed,base,spread,spots,n=32):
    r=random.Random(seed); b=np.array(hx(base)); t=np.zeros((n,n,3))
    for y in range(n):
        for x in range(n): t[y,x]=b*(1+r.choice([-1,-.4,0,0,.4,1])*spread)
    for _ in range(spots):
        x,y=r.randrange(n),r.randrange(n); k=1+r.choice([-2.6,2.2])*spread
        for dx,dy in ((0,0),(1,0),(0,1),(1,1)):
            if r.random()<.8: t[(y+dy)%n,(x+dx)%n]=b*k
    return np.clip(t,0,255)
LAY=(('a','#5c2c20',.055),('b','#4a251f',.055),('c','#3b1f1e',.06),('d','#2f1b1d',.06),('e','#251719',.07),('f','#1b1214',.08))
for i,(n,c,s) in enumerate(LAY):
    t=tile(i+3,c,s,14); Image.fromarray(t.astype(np.uint8)).quantize(24).save(OUT+f'layer-{n}.png',optimize=True)
    # zubatý horní okraj vrstvy (32×8 textura opakovaná 4×)
    r=random.Random(i+50); W=128; e=np.zeros((10,W,4),np.uint8); h=5
    for x in range(0,W,2):
        h=max(1,min(9,h+r.choice([-2,-1,0,0,1,2])));
        if x>W-10: h=round(h+(5-h)*.4)
        for y in range(10-h,10): e[y,x:x+2,:3]=t[(y-10)%32,[x%32,(x+1)%32]]*(1.22 if y==10-h else 1); e[y,x:x+2,3]=255
    Image.fromarray(np.clip(e,0,255),'RGBA').quantize(32).save(OUT+f'edge-{n}.png',optimize=True)
# hřídel a ozubené kolo na okraji stránky
sh=np.zeros((16,16,3)); base=[ '#3a3d45','#565b66','#7b818b','#a4abb6','#c3c9d2','#a4abb6','#7b818b','#565b66']
for x in range(16): sh[:,x]=hx(base[x%8])
sh[0]*=.75; sh[8]*=.88; Image.fromarray(sh.astype(np.uint8)).save(OUT+'shaft.png')
import lib
def gearimg(n,S,H):
    lib.RP='/tmp/webm/assets'; v=View(S,S,S/72,yaw=0,pitch=0,SS=2,bg=((60,34,30),(60,34,30))); v.model(n,'b',np.eye(3),np.zeros(3),(S/2,S/2)); im=v.image().convert('RGBA'); a=Image.fromarray(((v.z<1e8)*255).astype(np.uint8)).resize(im.size,Image.LANCZOS); im.putalpha(a); lib.RP=RP; im.resize((H,H),Image.LANCZOS).save(OUT+n+'.webp',quality=88,method=6)
gearimg('gear_l',620,280)
# ---------- mapa lobby shora ----------
from maps import load
import vox
_,s=load('LOBBY_0'); top={}
for (x,y,z),b in s.b.items():
    if y>116 or 'glass' in b or 'barrier' in b or 'light' == b.split('[')[0] or 'chain' in b: continue
    if (x,z) not in top or y>top[x,z][0]: top[x,z]=(y,b)
im=Image.new('RGBA',(161,161)); col={}
for (x,z),(y,b) in top.items():
    if abs(x)>80 or abs(z)>80 or math.hypot(x,z)>78: continue
    if b not in col:
        try: t=np.array(vox.tx(b.split('[')[0],1) if False else vox.tx(b,1)).astype(float).reshape(-1,vox.tx(b,1).shape[-1] if hasattr(vox.tx(b,1),'shape') else 4); m=t[t[:,3]>40] if t.shape[1]>3 else t; col[b]=m[:,:3].mean(0)
        except Exception as e: col[b]=np.array([120,80,60.])
    n=top.get((x,z-1),(y,))[0]; k=1+(.14 if y>n else -.14 if y<n else 0); c=np.clip(col[b]*k*(.82+min(30,max(0,y-96))*.012),0,255); im.putpixel((x+80,z+80),(*[int(q) for q in c],255))
im.save(OUT+'lobby.png',optimize=True); im.resize((805,805),0).save('/tmp/lobbytop.png')
