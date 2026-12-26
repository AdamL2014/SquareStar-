import sys; sys.path.insert(0,'/tmp/npc3d')
from lib import *
from audit import resolve,path,models
from PIL import ImageDraw,ImageFont
_tx={}
def tex(r):
    if r not in _tx:
        try:
            im=Image.open(path(r,'textures','.png')).convert('RGBA'); p=path(r,'textures','.png')+'.mcmeta'
            if os.path.exists(p):
                a=json.load(open(p)).get('animation',{}); h=a.get('height',im.size[0]); im=im.crop((0,0,a.get('width',im.size[0]),h))
            _tx[r]=np.array(im)
        except Exception: _tx[r]=np.full((16,16,4),200,np.uint8)
    return _tx[r]
def quads(m):
    """-> seznam (o,u,v,n,tex,emis) v blokových souřadnicích se středem v 0"""
    r=resolve(m); out=[]
    if r is None: return out,{}
    def T(k):
        while k.startswith('#'): k=r['t'].get(k[1:],'minecraft:missing')
        return tex(k)
    if not r['el']:
        if 'cube' in str(r['par']):
            t=r['t']; g=lambda *a: next((t[x] for x in a if x in t),None); els=[{'from':[0]*3,'to':[16]*3,'faces':{'north':g('side','all'),'south':g('side','all'),'west':g('side','all'),'east':g('side','all'),'up':g('top','all','end'),'down':g('bottom','all','end')}}]
            els[0]['faces']={k:{'texture':v} for k,v in els[0]['faces'].items()}
        else: els=[{'from':[0,0,7.5],'to':[16,16,8.5],'faces':{'south':{'texture':r['t'].get('layer0','minecraft:x')},'north':{'texture':r['t'].get('layer0','minecraft:x'),'uv':[16,0,0,16]}}}]
    else: els=r['el']
    for e in els:
        f=np.array(e['from'],float); t=np.array(e['to'],float); q=e.get('rotation'); ER=np.eye(3); EO=np.zeros(3)
        if q:
            if 'axis' in q: ER=rotm(q['axis'],math.radians(q['angle']))
            else: ER=rotm('z',math.radians(q.get('z',0)))@rotm('y',math.radians(q.get('y',0)))@rotm('x',math.radians(q.get('x',0)))
            EO=np.array(q['origin'],float)
        x0,y0,z0=f; x1,y1,z1=t
        Q={'north':((x1,y1,z0),(x0-x1,0,0),(0,y0-y1,0),(0,0,-1),[16-x1,16-y1,16-x0,16-y0]),'south':((x0,y1,z1),(x1-x0,0,0),(0,y0-y1,0),(0,0,1),[x0,16-y1,x1,16-y0]),'west':((x0,y1,z0),(0,0,z1-z0),(0,y0-y1,0),(-1,0,0),[z0,16-y1,z1,16-y0]),
           'east':((x1,y1,z1),(0,0,z0-z1),(0,y0-y1,0),(1,0,0),[16-z1,16-y1,16-z0,16-y0]),'up':((x0,y1,z0),(x1-x0,0,0),(0,0,z1-z0),(0,1,0),[x0,z0,x1,z1]),'down':((x0,y0,z1),(x1-x0,0,0),(0,0,z0-z1),(0,-1,0),[x0,16-z1,x1,16-z0])}
        for sd,(o,u,v,n,du) in Q.items():
            fc=e['faces'].get(sd)
            if not fc or not fc.get('texture'): continue
            tx=T(fc['texture']); H,W=tx.shape[:2]; a=fc.get('uv',du); xs=sorted((a[0],a[2])); ys=sorted((a[1],a[3]))
            X0,X1=int(xs[0]*W/16+.01),max(int(xs[0]*W/16+.01)+1,int(math.ceil(xs[1]*W/16-.01))); Y0,Y1=int(ys[0]*H/16+.01),max(int(ys[0]*H/16+.01)+1,int(math.ceil(ys[1]*H/16-.01)))
            tt=tx[max(0,Y0):Y1,max(0,X0):X1]
            if tt.size==0: continue
            if a[0]>a[2]: tt=tt[:,::-1]
            if a[1]>a[3]: tt=tt[::-1]
            k=int(fc.get('rotation',0))//90
            if k: tt=np.rot90(tt,-k)
            out.append(((ER@(np.array(o,float)-EO)+EO)/16-.5,ER@np.array(u,float)/16,ER@np.array(v,float)/16,ER@np.array(n,float),tt,bool(e.get('light_emission'))))
    return out,r['disp']
def disp(d,default=None):
    d=d or default or {}; r=[math.radians(x) for x in d.get('rotation',[0,0,0])]; s=np.array(d.get('scale',[1,1,1]),float); t=np.array(d.get('translation',[0,0,0]),float)/16
    return rotm('x',r[0])@rotm('y',r[1])@rotm('z',r[2]),s,t
def light(n): return min(1.05,.58+.30*max(0,n@np.array([.35,.85,.45]))+.17*max(0,n@np.array([-.6,.2,.75]))+.05)
BLK={'rotation':[30,225,0],'scale':[.625]*3}
def gui(m,S=96,bg=(139,139,139)):
    q,d=quads(m); r=resolve(m); R,s,t=disp(d.get('gui'),BLK if r and (r['el'] or 'cube' in str(r['par'])) else {})
    F=rotm('y',math.pi); v=View(S,S,S,yaw=0,pitch=0,bg=(bg,bg),SS=3)
    for o,u,w,n,tx,em in q:
        n2=F@R@(n/s); n2/=np.linalg.norm(n2); v.quad(F@(R@(o*s)+t),F@R@(u*s),F@R@(w*s),n2,tx,1 if em else light(F@n2),(S/2,S/2))
    return v.image()
def fp(m,W=320,H=180,left=False,key=None,prog=None):
    """pohled z první osoby (FOV 70)"""
    q,d=quads(m); k=key or ('firstperson_lefthand' if left else 'firstperson_righthand'); dd=d.get(k) or d.get('firstperson_righthand')
    R,s,t=disp(dd,{'rotation':[0,45,0],'scale':[.4]*3} if resolve(m)['el'] else {'rotation':[0,-90,25],'translation':[1.13,3.2,1.13],'scale':[.68]*3}); sg=-1 if left else 1
    if left: X=np.diag([-1,1,1]); R=X@R@X; t=t*np.array([-1,1,1])
    base=np.array([.56*sg,-.52,-.72]); SS=2; w_,h_=W*SS,H*SS; f=h_/2/math.tan(math.radians(35)); z=np.full((h_,w_),1e9)
    g=np.linspace(0,1,h_)[:,None,None]; c=np.broadcast_to(np.array((120,170,235))*(1-g)+np.array((150,190,120))*g,(h_,w_,3)).copy(); c[h_//2:]=(104,150,70)
    X_,Y_=np.meshgrid(np.arange(w_)+.5-w_/2,h_/2-np.arange(h_)-.5); D=np.stack([X_/f,Y_/f,-np.ones_like(X_)],-1)
    for o,u,v,n,tx,em in q:
        O=R@(o*s)+t+base; U=R@(u*s); V=R@(v*s); N=np.cross(V,U); 
        if N@O>=0: continue
        den=D@N; 
        with np.errstate(all='ignore'):
            tt=(N@O)/den; P=D*tt[...,None]-O; UU,VV,UV=U@U,V@V,U@V; pu,pv=P@U,P@V; dt=UU*VV-UV*UV
            if dt<1e-14: continue
            a=(pu*VV-pv*UV)/dt; b=(pv*UU-pu*UV)/dt; ok=(a>=0)&(a<1)&(b>=0)&(b<1)&(tt>.05)&(tt<z)
        if not ok.any(): continue
        th,tw=tx.shape[:2]; px=tx[np.clip((b[ok]*th).astype(int),0,th-1),np.clip((a[ok]*tw).astype(int),0,tw-1)].astype(float); nn=N/np.linalg.norm(N); br=1 if em else light(nn)
        A=px[:,3]/255; idx=np.where(ok); full=A>.98; c[idx]=c[idx]*(1-A[:,None])+px[:,:3]*br*A[:,None]; zi=z[idx]; zi[full]=tt[idx][full]; z[idx]=zi
    cx,cy=w_//2,h_//2; c[cy-1:cy+1,cx-8:cx+8]=255; c[cy-8:cy+8,cx-1:cx+1]=255
    return Image.fromarray(np.clip(c,0,255).astype(np.uint8)).resize((W,H),Image.LANCZOS)
FNT=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',10)
def sheet(ids,out,cols=12,S=110):
    rows=(len(ids)+cols-1)//cols; im=Image.new('RGB',(cols*S,rows*(S+14)),(60,60,66)); d=ImageDraw.Draw(im)
    for i,n in enumerate(ids):
        x,y=(i%cols)*S,(i//cols)*(S+14); ms=models(json.load(open(f'{RP}/items/{n}.json')),[]) ; im.paste(gui(ms[0],S-6),(x+3,y+3)); d.text((x+4,y+S-1),n[:18],fill=(255,230,150),font=FNT)
    im.save(out)
def fpsheet(ids,out,cols=4,W=320,H=180):
    rows=(len(ids)+cols-1)//cols; im=Image.new('RGB',(cols*W,rows*H)); d=ImageDraw.Draw(im)
    for i,n in enumerate(ids):
        k=None
        if ':' in n: n,k=n.split(':')
        m=models(json.load(open(f'{RP}/items/{n}.json')),[])[int(k or 0)]; x,y=(i%cols)*W,(i//cols)*H; im.paste(fp(m,W,H),(x,y)); d.text((x+4,y+3),n,fill=(0,0,0),font=FNT)
    im.save(out)
