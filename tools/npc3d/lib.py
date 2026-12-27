import numpy as np, json, os, math, colorsys
from PIL import Image
RP='/tmp/rpnew/assets/squarestar'
def hx(h):
    h=h.lstrip('#'); return np.array([int(h[i:i+2],16) for i in (0,2,4)],float)
def ramp(base,n=6,contrast=1.0):
    """tmavá -> světlá; stíny do modrofialova, světla do žluta (jako ruční pixel art)"""
    r,g,b=[v/255 for v in hx(base)]; h,l,s=colorsys.rgb_to_hls(r,g,b); out=[]
    for i in range(n):
        t=(i-(n-1)*0.55)/(n-1)*contrast
        target=0.70 if t<0 else 0.14
        dh=((target-h+0.5)%1)-0.5
        hh=(h+dh*abs(t)*0.16)%1; ll=min(0.97,max(0.03,l+t*(0.52 if t<0 else 0.40)*(0.55+0.5*min(l,1-l)*2)))
        ss=min(1,s*(1+(0.18 if t<0 else -0.10)*abs(t)*2))
        out.append(np.array(colorsys.hls_to_rgb(hh,ll,ss))*255)
    return out
BAY=np.array([[0,2],[3,1]])/4.0
class Mat:
    def __init__(s,base,kind='cloth',contrast=1.0,glow=0,alpha=255,deco=None): s.r=ramp(base,6,contrast); s.kind=kind; s.glow=glow; s.alpha=alpha; s.deco=deco; s.base=base
    def tex(s,w,h,side):
        t=np.zeros((h,w,4)); t[...,3]=s.alpha
        for y in range(h):
            for x in range(w):
                if s.kind=='glow': v=4.2-1.2*((abs(x-(w-1)/2)/(w/2+.01))**2+(abs(y-(h-1)/2)/(h/2+.01))**2)
                else:
                    v=3.35-1.35*(y/max(1,h-1)) if side in('north','south','west','east') else (3.6 if side=='up' else 1.4)
                    if s.kind=='metal':
                        v+=1.0 if (x+y)%7 in(1,) and h>3 and w>3 else 0
                        v+=0.35
                    if s.kind=='wood': v+=((-1.1 if x%4==3 else 0.3) if side in('north','south','west','east') and h>4 else (-0.8 if (y%3==2) else 0.2))+(-0.5 if (x*7+y*3)%23==0 else 0)
                    if s.kind=='fur': v+=0.38*math.sin(x*2.1+y*1.3)
                    if s.kind=='plain': v=3.0+0.75*math.sin((x*12.9+y*78.2)*1.7) if side!='down' else 1.6
                    if s.kind!='plain' and side in('north','south','west','east'):
                        if h>=4:
                            if y==0: v+=1.0
                            if y==h-1: v-=0.8
                        if w>=5:
                            if x==0: v+=0.35 if s.kind!='metal' else 0.7
                            if x==w-1: v-=0.55
                    elif s.kind!='plain' and side=='up' and w>=4 and h>=4:
                        if x in(0,w-1) or y in(0,h-1): v-=0.5
                i=int(math.floor(v+BAY[y%2,x%2]*0.30)); i=max(0,min(5,i)); t[y,x,:3]=s.r[i]
        if s.deco: s.deco(t,w,h,side)
        return t
def put(t,x,y,c):
    h,w=t.shape[:2]
    if 0<=x<w and 0<=y<h:
        t[y,x,:3]=hx(c) if isinstance(c,str) else c; t[y,x,3]=255
def art(rows,pal,ox=0,oy=0):
    def f(t,*a):
        for y,r in enumerate(rows):
            for x,ch in enumerate(r):
                if ch not in '. ': put(t,x+ox,y+oy,pal[ch])
    return f
DIRS=['north','south','west','east','up','down']
def dims(side,w,h,d): return {'north':(w,h),'south':(w,h),'west':(d,h),'east':(d,h),'up':(w,d),'down':(w,d)}[side]
class Char:
    def __init__(s,id): s.id=id; s.b=[]; s.pv={'body':(0,9,0),'head':(0,19,0),'armr':(7,17.5,0),'arml':(-7,17.5,0),'legr':(2.5,9,0),'legl':(-2.5,9,0),'ex':(0,9,0),'lids':(0,19,0)}
    # klouby: výška lokte, kolene a dlaně (None = končetina se neohýbá); stejná čísla má NpcModels.java
    el=13.4; kn=5.2; ha=9.6
    def split(s):
        """rozdělí ruce a nohy v lokti/koleni; díly se v kloubu překrývají, takže při ohnutí nevznikne díra"""
        out=[]
        for b in s.b:
            g=b['g']; J=s.el if g in('armr','arml') else s.kn if g in('legr','legl') else None
            if J is None: out.append(b); continue
            low=('fore' if g[:3]=='arm' else 'shin')+g[3]; x,y,z=b['p']; w,h,d=b['s']; X=1.9 if g[:3]=='arm' else 2.0
            if y<J-1 and y+h>J+1:
                assert not b['rot']
                a=max(y,J-X); out.append(dict(b,p=(x,a,z),s=(w,y+h-a,d),full=(y,h)))
                t=min(y+h,J+X); f=.07; out.append(dict(b,g=low,p=(x-f,y,z-f),s=(w+2*f,t-y,d+2*f),full=(y,h),fs=b['s']))
            else: out.append(b if y+h/2>J else dict(b,g=low))
        s.b=out
        ax,ay,_=s.pv['armr']; lx,ly,_=s.pv['legr']
        for k,q in(('r',1),('l',-1)): s.pv['fore'+k]=(q*ax,s.el or 0,0); s.pv['shin'+k]=(q*lx,s.kn or 0,0)
    def box(s,g,x,y,z,w,h,d,m,rot=None,**a):   # rot=(axis,angle,(ox,oy,oz)); a: north=fn...
        s.b.append(dict(g=g,p=(x,y,z),s=(w,h,d),m=m,rot=rot,a=a)); return s
    def sym(s,g,x,y,z,w,h,d,m,rot=None,**a):   # zrcadlově podle x=0 (g může být 'arm'/'leg')
        gr,gl=(g+'r',g+'l') if g in('arm','leg') else (g,g)
        s.box(gr,x,y,z,w,h,d,m,rot,**a)
        r2=None
        if rot: ax,an,o=rot; r2=(ax,an if ax=='x' else -an,(-o[0],o[1],o[2]))
        a2=dict(a)
        if 'east' in a or 'west' in a: a2['east']=a.get('west'); a2['west']=a.get('east'); a2={k:v for k,v in a2.items() if v}
        s.box(gl,-x-w,y,z,w,h,d,m,r2,**a2); return s
    def build(s):
        s.split()
        W=128; x=y=rh=0; tiles=[]; cache={}
        for i,b in enumerate(s.b):
            for sd in DIRS:
                F=b.get('full'); bs=b.get('fs',b['s']); tw,th=[max(1,int(round(v))) for v in dims(sd,bs[0],F[1] if F else bs[1],bs[2])]
                t=b['m'].tex(tw,th,sd)
                if b['a'].get(sd): b['a'][sd](t,tw,th,sd)
                if F and sd not in('up','down'):   # výřez textury celé končetiny
                    top=F[0]+F[1]; r0=int(round((top-b['p'][1]-b['s'][1])/F[1]*th)); r1=max(r0+1,int(round((top-b['p'][1])/F[1]*th))); t=t[r0:r1]; th=t.shape[0]
                key=(tw,th,t.astype(np.uint8).tobytes())
                if key in cache: tiles.append((i,sd,cache[key])); continue
                if x+tw>W: x=0; y+=rh; rh=0
                r=(x,y,tw,th,t); cache[key]=r; tiles.append((i,sd,r)); x+=tw; rh=max(rh,th)
        H=16
        while H<y+rh: H*=2
        img=np.zeros((H,W,4),np.uint8)
        for r in cache.values(): img[r[1]:r[1]+r[3],r[0]:r[0]+r[2]]=np.clip(r[4],0,255).astype(np.uint8)
        os.makedirs(f'{RP}/textures/item/npc3d',exist_ok=True); os.makedirs(f'{RP}/models/item/npc3d',exist_ok=True); os.makedirs(f'{RP}/items',exist_ok=True)
        Image.fromarray(img,'RGBA').save(f'{RP}/textures/item/npc3d/{s.id}.png')
        uv={(i,sd):[r[0]*16/W,r[1]*16/H,(r[0]+r[2])*16/W,(r[1]+r[3])*16/H] for i,sd,r in tiles}
        groups={}
        for i,b in enumerate(s.b):
            pv=s.pv[b['g']]; f=[8+(b['p'][k]-pv[k])*.5 for k in range(3)]; t=[f[k]+b['s'][k]*.5 for k in range(3)]
            for v in f+t: assert -16<=v<=32,(s.id,b)
            e={'from':[round(v,4) for v in f],'to':[round(v,4) for v in t],'faces':{sd:{'uv':[round(q,5) for q in uv[(i,sd)]],'texture':'#t'} for sd in DIRS}}
            if b['rot']: ax,an,o=b['rot']; assert abs(an)<=45; e['rotation']={'axis':ax,'angle':an,'origin':[round(8+(o[k]-pv[k])*.5,4) for k in range(3)]}
            if b['m'].glow: e['light_emission']=15; e['shade']=False
            groups.setdefault(b['g'],[]).append(e)
        for g,els in groups.items():
            json.dump({'textures':{'t':f'squarestar:item/npc3d/{s.id}','particle':f'squarestar:item/npc3d/{s.id}'},'elements':els},open(f'{RP}/models/item/npc3d/{s.id}_{g}.json','w'))
            json.dump({'model':{'type':'minecraft:model','model':f'squarestar:item/npc3d/{s.id}_{g}'}},open(f'{RP}/items/npc3d_{s.id}_{g}.json','w'))
        return groups
# ------------ náhled přímo z JSON modelů (z-buffer) ------------
def rotm(ax,a):
    c,s=math.cos(a),math.sin(a)
    return np.array({'x':[[1,0,0],[0,c,-s],[0,s,c]],'y':[[c,0,s],[0,1,0],[-s,0,c]],'z':[[c,-s,0],[s,c,0],[0,0,1]]}[ax])
def E(x=0,y=0,z=0): return rotm('x',x)@rotm('y',y)@rotm('z',z)
class View:
    def __init__(s,W,H,S,yaw=28,pitch=12,SS=2,bg=((38,30,58),(92,48,44))):
        s.SS=SS; s.W=W*SS; s.H=H*SS; s.S=S*SS; s.R=rotm('x',math.radians(-pitch))@rotm('y',math.radians(yaw)); s.z=np.full((s.H,s.W),1e9)
        g=np.linspace(0,1,s.H)[:,None,None]; s.c=np.broadcast_to(np.array(bg[0])*(1-g)+np.array(bg[1])*g,(s.H,s.W,3)).copy(); s.blend=[]
    def quad(s,o,u,v,n,tex,bright,center):
        # o levý horní roh, u doprava, v dolů (svět); kamera kouká na postavu zepředu (postava kouká do -z)
        def pr(p): q=s.R@p; return np.array([-q[0]*s.S+center[0]*s.SS, -q[1]*s.S+center[1]*s.SS, q[2]])
        nn=s.R@n
        if nn[2]>=-1e-6: return
        P0=pr(o); U=pr(o+u)-P0; V=pr(o+v)-P0
        det=U[0]*V[1]-U[1]*V[0]
        if abs(det)<1e-9: return
        xs=[P0[0],P0[0]+U[0],P0[0]+V[0],P0[0]+U[0]+V[0]]; ys=[P0[1],P0[1]+U[1],P0[1]+V[1],P0[1]+U[1]+V[1]]
        x0,x1=max(0,int(min(xs))),min(s.W-1,int(max(xs))+1); y0,y1=max(0,int(min(ys))),min(s.H-1,int(max(ys))+1)
        if x1<x0 or y1<y0: return
        X,Y=np.meshgrid(np.arange(x0,x1+1)+.5,np.arange(y0,y1+1)+.5); dx=X-P0[0]; dy=Y-P0[1]
        a=(dx*V[1]-dy*V[0])/det; b=(dy*U[0]-dx*U[1])/det
        m=(a>=0)&(a<1)&(b>=0)&(b<1); z=P0[2]+a*U[2]+b*V[2]
        th,tw=tex.shape[:2]; ti=np.clip((a*tw).astype(int),0,tw-1); tj=np.clip((b*th).astype(int),0,th-1); c=tex[tj,ti].astype(float)
        sub=s.z[y0:y1+1,x0:x1+1]; op=m&(z<sub)&(c[...,3]>250)
        cc=c[...,:3]*bright; s.c[y0:y1+1,x0:x1+1][op]=cc[op]; sub[op]=z[op]
        tr=m&(c[...,3]>5)&(c[...,3]<=250)
        if tr.any(): s.blend.append((z.mean(),x0,y0,tr,z,cc,c[...,3]/255))
    def model(s,cid,g,M,T,center,scale=1.0,tint=None):
        m=json.load(open(f'{RP}/models/item/npc3d/{cid}_{g}.json')); tx=np.array(Image.open(f'{RP}/textures/item/npc3d/{cid}.png').convert('RGBA')); H,W=tx.shape[:2]
        for e in m['elements']:
            f=(np.array(e['from'])-8)*2; t=(np.array(e['to'])-8)*2; r=e.get('rotation'); ER=np.eye(3); EO=np.zeros(3)
            if r: ER=rotm(r['axis'],math.radians(r['angle'])); EO=(np.array(r['origin'])-8)*2
            x0,y0,z0=f; x1,y1,z1=t
            Q={'north':((x1,y1,z0),(x0-x1,0,0),(0,y0-y1,0),(0,0,-1)),'south':((x0,y1,z1),(x1-x0,0,0),(0,y0-y1,0),(0,0,1)),
               'west':((x0,y1,z0),(0,0,z1-z0),(0,y0-y1,0),(-1,0,0)),'east':((x1,y1,z1),(0,0,z0-z1),(0,y0-y1,0),(1,0,0)),
               'up':((x0,y1,z0),(x1-x0,0,0),(0,0,z1-z0),(0,1,0)),'down':((x0,y0,z1),(x1-x0,0,0),(0,0,z0-z1),(0,-1,0))}
            for sd,(o,u,v,n) in Q.items():
                fc=e['faces'].get(sd)
                if not fc: continue
                a=fc['uv']; tex=tx[int(round(a[1]*H/16)):int(round(a[3]*H/16)),int(round(a[0]*W/16)):int(round(a[2]*W/16))]
                o=ER@(np.array(o,float)-EO)+EO; u=ER@np.array(u,float); v=ER@np.array(v,float); n=ER@np.array(n,float)
                n=M@n; br=1.0 if e.get('light_emission') else 0.58+0.30*max(0,n@np.array([-.35,.85,-.45]))+0.17*max(0,n@np.array([.6,.2,-.75]))+0.05
                s.quad((M@o+T)*scale,(M@u)*scale,(M@v)*scale,n,tex,min(1.08,br),center)
    def image(s):
        for _,x0,y0,tr,z,cc,al in sorted(s.blend,key=lambda q:-q[0]):
            h,w=tr.shape; sub=s.z[y0:y0+h,x0:x0+w]; k=tr&(z<sub); A=al[...,None]; reg=s.c[y0:y0+h,x0:x0+w]; reg[k]=(reg*(1-A)+cc*A)[k]
        im=Image.fromarray(np.clip(s.c,0,255).astype(np.uint8)); return im.resize((s.W//s.SS,s.H//s.SS),Image.LANCZOS)
HIP=np.array([0,9,0.])
def draw(view,ch,pose,center,scale=1.0):
    """pose: {'root':(dy),'body':(rx,ry,rz),'head':..., ...}; stejné skládání jako v NpcModels.java"""
    B=E(*pose.get('body',(0,0,0))); dy=np.array([0,pose.get('dy',0),0.])
    for g in {b['g'] for b in ch.b}:
        pv=np.array(ch.pv[g],float); L=E(*pose.get(g,(0,0,0)))
        off=np.array(pose.get(g+'_o',(0,0,0)),float)
        if g in('legr','legl'): M=L; T=pv+off
        elif g=='body': M=B; T=HIP+B@(pv-HIP)+dy
        else: M=B@L; T=HIP+B@(pv+off-HIP)+dy
        view.model(ch.id,g,M,T,center,scale)
