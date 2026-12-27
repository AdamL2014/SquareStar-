"""Vykreslí předmět v ruce tak, jak ho skládá Minecraft (3. osoba, 1. osoba)."""
import json,os,io,zipfile,numpy as np
from PIL import Image
RP='/tmp/rpnew/assets/'; Z=zipfile.ZipFile('/tmp/client.jar')
def rd(p):
    return open(RP+p,'rb').read() if os.path.exists(RP+p) else Z.read('assets/'+p)
ns=lambda s:s.split(':') if ':' in s else ('minecraft',s)
def model(n):
    a,b=ns(n)
    if b in('builtin/generated','item/generated') : return dict(gen=1,display=json.loads(rd('minecraft/models/item/generated.json')).get('display',{}))
    m=json.loads(rd(f'{a}/models/{b}.json')); r=model(m['parent']) if 'parent' in m else {}
    r=dict(r); r['textures']={**r.get('textures',{}),**m.get('textures',{})}; r['display']={**r.get('display',{}),**m.get('display',{})}
    if 'elements' in m: r['elements']=m['elements']; r.pop('gen',0)
    return r
def item(i,ctx):
    d=json.loads(rd(f'minecraft/items/{i}.json'))['model']
    while d['type'].split(':')[-1]!='model':
        t=d['type'].split(':')[-1]
        if t=='select':
            c=[x['model'] for x in d['cases'] if ctx in (x['when'] if isinstance(x['when'],list) else [x['when']])]; d=c[0] if c else d['fallback']
        elif t=='condition': d=d['on_false']
        elif t=='range_dispatch': d=d.get('fallback') or d['entries'][0]['model']
        else: raise Exception(t)
    return model(d['model'])
TC={}
def tex(m,k):
    v=m['textures'][k.lstrip('#')] if k.startswith('#') else k
    while isinstance(v,str) and v.startswith('#'): v=m['textures'][v[1:]]
    if isinstance(v,dict): v=v['sprite']
    if v not in TC:
        a,b=ns(v); im=Image.open(io.BytesIO(rd(f'{a}/textures/{b}.png'))).convert('RGBA'); w=im.width; TC[v]=np.array(im.crop((0,0,w,min(w,im.height))))
    return TC[v]
def T(x,y,z): m=np.eye(4); m[:3,3]=x,y,z; return m
def S(x,y=None,z=None): return np.diag([x,x if y is None else y,x if z is None else z,1.])
def R(ax,d):
    a=np.radians(d);c,s=np.cos(a),np.sin(a);m=np.eye(4);i,j=dict(x=(1,2),y=(2,0),z=(0,1))[ax];m[i,i]=c;m[j,j]=c;m[i,j]=-s;m[j,i]=s;return m
def disp(d):
    r=d.get('rotation',[0,0,0]);t=d.get('translation',[0,0,0]);s=d.get('scale',[1,1,1])
    return T(*[v/16 for v in t])@R('x',r[0])@R('y',r[1])@R('z',r[2])@S(*s)@T(-.5,-.5,-.5)
ARM=lambda xr=-18:T(-5/16,2/16,0)@R('x',xr)
HAND=ARM()@R('x',-90)@R('y',180)@T(1/16,.125,-.625)
FLIP=S(-1,-1,1)
FP=T(.56,-.52,-.72)
SH=dict(up=1,down=.5,north=.8,south=.8,east=.6,west=.6)
def quads(m):
    if m.get('gen') and 'elements' not in m:
        els=[]; t=tex(m,'#layer0')
        els=[dict(**{'from':[0,0,7.5],'to':[16,16,8.5]},faces=dict(south=dict(uv=[0,0,16,16],texture='#layer0'),north=dict(uv=[16,0,0,16],texture='#layer0')))]
    else: els=m['elements']
    for e in els:
        a,b=[np.array(e[k],float) for k in('from','to')]; (x0,y0,z0),(x1,y1,z1)=a,b
        C=dict(north=[(x1,y1,z0),(x0,y1,z0),(x0,y0,z0),(x1,y0,z0)],south=[(x0,y1,z1),(x1,y1,z1),(x1,y0,z1),(x0,y0,z1)],west=[(x0,y1,z0),(x0,y1,z1),(x0,y0,z1),(x0,y0,z0)],east=[(x1,y1,z1),(x1,y1,z0),(x1,y0,z0),(x1,y0,z1)],up=[(x0,y1,z0),(x1,y1,z0),(x1,y1,z1),(x0,y1,z1)],down=[(x0,y0,z1),(x1,y0,z1),(x1,y0,z0),(x0,y0,z0)])
        U=dict(north=[16-x1,16-y1,16-x0,16-y0],south=[x0,16-y1,x1,16-y0],west=[z0,16-y1,z1,16-y0],east=[16-z1,16-y1,16-z0,16-y0],up=[x0,z0,x1,z1],down=[x0,16-z1,x1,16-z0])
        M=np.eye(4); r=e.get('rotation')
        if r and 'axis' in r:
            o=np.array(r['origin']); M=T(*o)@R(r['axis'],r['angle'])@T(*-o)
        for f,q in e['faces'].items():
            u=q.get('uv',U[f]); uv=[(u[0],u[1]),(u[2],u[1]),(u[2],u[3]),(u[0],u[3])]; k=q.get('rotation',0)//90; uv=uv[-k:]+uv[:-k] if k else uv
            P=np.c_[np.array(C[f])/1.,np.ones(4)]@M.T; P[:,:3]/=16
            yield P,uv,tex(m,q['texture']),(SH[f] if e.get('shade',True) else 1)
class View:
    def __init__(s,w,h,view,fov,bg=(118,150,190)):
        s.w,s.h=w,h; s.V=view; s.f=h/2/np.tan(np.radians(fov/2)); s.c=np.full((h,w,3),bg,np.uint8); s.z=np.full((h,w),1e9)
    def quad(s,P,uv,t,sh):
        Q=P@s.V.T; z=-Q[:,2]
        if (z<.05).any():
            return
        X=s.w/2+Q[:,0]/z*s.f; Y=s.h/2-Q[:,1]/z*s.f
        for ix in((0,1,2),(0,2,3)):
            x,y,w=X[list(ix)],Y[list(ix)],1/z[list(ix)]; u=np.array([uv[i] for i in ix],float)
            d=(x[1]-x[0])*(y[2]-y[0])-(x[2]-x[0])*(y[1]-y[0])
            if abs(d)<1e-6: continue
            a0,a1=max(0,int(x.min())),min(s.w-1,int(x.max())+1); b0,b1=max(0,int(y.min())),min(s.h-1,int(y.max())+1)
            if a0>a1 or b0>b1: continue
            gx,gy=np.meshgrid(np.arange(a0,a1+1)+.5,np.arange(b0,b1+1)+.5)
            l1=((gx-x[0])*(y[2]-y[0])-(x[2]-x[0])*(gy-y[0]))/d; l2=((x[1]-x[0])*(gy-y[0])-(gx-x[0])*(y[1]-y[0]))/d; l0=1-l1-l2
            iw=l0*w[0]+l1*w[1]+l2*w[2]; ok=(l0>=0)&(l1>=0)&(l2>=0); zz=np.where(ok,1/np.where(ok,iw,1),1e9)
            uu=(l0*w[0]*u[0,0]+l1*w[1]*u[1,0]+l2*w[2]*u[2,0])*zz; vv=(l0*w[0]*u[0,1]+l1*w[1]*u[1,1]+l2*w[2]*u[2,1])*zz
            n=t.shape[1]; c=t[np.clip((np.where(ok,vv,0)*n/16).astype(int),0,t.shape[0]-1),np.clip((np.where(ok,uu,0)*n/16).astype(int),0,n-1)]
            Zs=s.z[b0:b1+1,a0:a1+1]; m=ok&(zz<Zs-1e-5)&(c[...,3]>25); Zs[m]=zz[m]; s.c[b0:b1+1,a0:a1+1][m]=(c[...,:3][m]*sh).astype(np.uint8)
    def model(s,m,M):
        N=M[:3,:3]
        for P,uv,t,sh in quads(m): s.quad(P@M.T,uv,t,sh)
    def box(s,a,b,col,M):
        t=np.zeros((16,16,4),np.uint8); t[...]=(*col,255); t[::4,:,:3]=np.array(col)*.93
        e=dict(textures=dict(a='x'),elements=[{'from':a,'to':b,'faces':{f:dict(uv=[0,0,16,16],texture='#a') for f in SH}}]); TC['x']=t
        s.model(e,M)
def person(v,arm=-18):
    M=FLIP
    v.box([-4,0,-2],[4,12,2],(70,110,150),M); v.box([-4,-8,-4],[4,0,4],(214,170,140),M); v.box([-4,-8.4,-4.3],[4.3,-4,4.3],(90,60,40),M)
    v.box([-4,12,-2],[0,24,2],(60,60,90),M); v.box([0,12,-2],[4,24,2],(66,66,98),M); v.box([4,0,-2],[8,12,2],(200,155,125),M)
    v.box([-3,-2,-2],[1,10,2],(224,178,148),M@ARM(arm))
def third(i,ang=35,w=300,h=340,zoom=2.9,ov=None):
    v=View(w,h,T(0,0,-zoom)@R('x',12)@R('y',ang)@T(0,.65,0),48); person(v); m=item(i,'thirdperson_righthand'); v.model(m,FLIP@HAND@disp(ov or m['display'].get('thirdperson_righthand',{}))); return v.c
def first(i,w=460,h=340,ov=None):
    v=View(w,h,np.eye(4),70); m=item(i,'firstperson_righthand'); v.model(m,FP@disp(ov or m['display'].get('firstperson_righthand',{}))); return v.c
def euler(Rm):
    """R = Rx Ry Rz"""
    y=np.arcsin(np.clip(Rm[0,2],-1,1)); x=np.arctan2(-Rm[1,2],Rm[2,2]); z=np.arctan2(-Rm[0,1],Rm[0,0]); return [float(np.degrees(a)) for a in(x,y,z)]
def solve(chain,axes,c,s):
    """axes: kam v cílovém prostoru míří osy modelu x,y,z; c = střed modelu (bloky)"""
    D=np.eye(4); D[:3,:3]=np.array(axes,float).T; D[:3,:3]/=np.linalg.norm(D[:3,:3],axis=0); D[:3,3]=c
    L=np.linalg.inv(chain)@D
    return dict(rotation=[round(v,2) for v in euler(L[:3,:3])],translation=[round(float(v)*16,2) for v in L[:3,3]],scale=[s]*3)
