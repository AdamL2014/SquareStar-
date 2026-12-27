"""Pohled ze sedačky v kině VidRift pro web (rozsvíceno / při filmu). Vstup: výpis sálu z -Dsskino=1. Spuštění: python3 tools/web/kino.py"""
import sys,os; sys.path.insert(0,'/tmp/str')
import numpy as np, maps, vox
from PIL import Image
ROOT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../web/src/img/'); W,H=1600,900
_,s=maps.load('KINO_0'); Y=99; X0,Y0,Z0=-14,96,-22; N=(28,20,30); G=np.zeros((N[0]*2,N[1]*2,N[2]*2),np.uint16); pal={'':0}
for (x,y,z),v in s.b.items():
    p=(x-X0,y-Y0,z-Z0)
    if not all(0<=p[i]<N[i] for i in range(3)): continue
    n,_,q=v.partition('['); 
    if n in('light','air','lodestone'): continue
    i=pal.setdefault(n,len(pal)); a=p[0]*2,p[1]*2,p[2]*2; C=np.ones((2,2,2),bool)
    if n.endswith('_slab'): C[:,1,:]=False
    if n.endswith('_stairs'):
        t='half=top' in q; h=0 if t else 1; f=q.split('facing=')[1].split(',')[0].split(']')[0]; C[:,h,:]=False
        if f=='north': C[:,h,0]=True
        if f=='south': C[:,h,1]=True
        if f=='west': C[0,h,:]=True
        if f=='east': C[1,h,:]=True
    G[a[0]:a[0]+2,a[1]:a[1]+2,a[2]:a[2]+2]=np.where(C,i,0)
T=np.zeros((len(pal),16,16,3),np.float32)
for n,i in pal.items():
    if not n: continue
    try: t=vox.tx(n,1); im=t if isinstance(t,Image.Image) else Image.fromarray(np.asarray(t).astype('uint8')); T[i]=np.asarray(im.convert('RGB').resize((16,16),0),np.float32)
    except Exception as e: T[i]=(90,60,40); print('chyb',n)
lamp=pal['redstone_lamp']; T[lamp]=T[lamp]*.4+np.array([255,205,130])*.75
eye=np.array([0.,Y+6.9,-.9])-np.array([X0,Y0,Z0]); eye*=2; f=np.array([0,0,-1.]); hw=.78; hh=hw*H/W
PX,PY=np.meshgrid((np.arange(W)+.5)/W*2-1,1-(np.arange(H)+.5)/H*2); D=np.stack([PX*hw,PY*hh,-np.ones_like(PX)],-1).reshape(-1,3); D/=np.linalg.norm(D,axis=1)[:,None]; D[np.abs(D)<1e-7]=1e-7
n=len(D); P=np.floor(np.tile(eye,(n,1))).astype(int); st=np.sign(D).astype(int); dl=1/np.abs(D); tm=(np.where(D>0,P+1,P)-eye)/D; t=np.zeros(n); ax=np.zeros(n,int); g=np.zeros(n,int); act=np.arange(n)
for _ in range(160):
    m=np.argmin(tm[act],1); t[act]=tm[act,m]; P[act,m]+=st[act,m]; tm[act,m]+=dl[act,m]; ax[act]=m; q=P[act]; ok=((q>=0)&(q<G.shape)).all(1); act=act[ok]; q=q[ok]
    if not len(act): break
    v=G[q[:,0],q[:,1],q[:,2]]; h=v>0; g[act[h]]=v[h]; act=act[~h]
hp=(eye+D*t[:,None])/2; fr=hp-np.floor(hp); U=np.where(ax==0,fr[:,2],fr[:,0]); V=np.where(ax==1,fr[:,2],1-fr[:,1]); col=(T[g,np.clip((V*16).astype(int),0,15),np.clip((U*16).astype(int),0,15)]/255)**2.2
nr=np.zeros((n,3)); nr[np.arange(n),ax]=-st[np.arange(n),ax]
def light(L,c,k,front=False):
    o=np.zeros(n)
    for l in L:
        d=np.array(l)-hp; r2=(d*d).sum(1)+.5; ca=(d*nr).sum(1)/np.sqrt(r2); w=np.clip(ca*.75+.25,.08,1); 
        if front: w*=np.clip(-d[:,2]/np.sqrt(r2)+.15,0,1)
        o+=w/r2
    return o[:,None]*np.array(c)*k
B=lambda x,h,z:(x-X0,Y+h-Y0,z-Z0); w=np.argwhere(G[::2,::2,::2]==lamp)
A=[tuple(l+np.array([.5+(.9 if l[0]<4 else -.9 if l[0]>22 else 0),.5-(.9 if l[1]>14 else 0),.5])) for l in w]
scr=[B(x,h,-17.4) for x in(-2,0,2) for h in(7.5,9.5)]
def out(E,emi,name):
    c=col*E; c[g==lamp]=col[g==lamp]*emi; c=c/(1+c*.35); im=np.clip(c,0,1)**(1/2.2)*255; yy=np.hypot(PX*.75,PY*.8).reshape(-1); im*=(1-np.clip(yy-.55,0,1)*.7)[:,None]
    Image.fromarray(im.astype('uint8').reshape(H,W,3)).save(ROOT+name,quality=84); print(name,os.path.getsize(ROOT+name)//1024,'kB')
out(.16+light(A,(1,.74,.46),7.5),1.7,'kino-svetlo.webp'); out(.02+light(scr,(.55,.7,1),2.6,True),.05,'kino-film.webp')
# obdélník plátna v procentech obrázku
e=eye/2; R=lambda x,h:((B(x,h,-18)[0]-e[0])/(e[2]-B(0,0,-18)[2])/hw*50+50, 50-(B(x,h,-18)[1]-e[1])/(e[2]-B(0,0,-18)[2])/hh*50); print('plátno %',R(-3,10),R(3,7),'opona',R(-5.1,11.4),R(5.1,2))
