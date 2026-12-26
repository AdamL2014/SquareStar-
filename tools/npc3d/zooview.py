import sys,json,io,zipfile; sys.path.insert(0,'/tmp/npc3d')
from lib import *
Zf=zipfile.ZipFile('/tmp/client.jar'); TX={}; MD={}
def tex(p):
    if p not in TX: TX[p]=np.array(Image.open(io.BytesIO(Zf.read('assets/minecraft/textures/'+p.split(':')[1]+'.png'))).convert('RGBA'))
    return TX[p]
def qm(x,y,z,w): return np.array([[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],[2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],[2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]])
def draw(view,sp,bones,center,scale=1,blink=False,tint=None):
    names={b[0] for b in bones}
    for b in bones:
        n=b[0]
        if n=='headb' and not blink or n=='head' and blink and 'headb' in names: continue
        M=qm(*b[4:8]); T=np.array(b[1:4]); Sc=np.array(b[8:11]); k=f'{sp}_{n.lower()}'
        if k not in MD: MD[k]=json.load(open(f'{RP}/models/item/zoo/{k}.json'))
        for e in MD[k]['elements']:
            x0,y0,z0=(np.array(e['from'])-8)*Sc; x1,y1,z1=(np.array(e['to'])-8)*Sc
            Q={'north':((x1,y1,z0),(x0-x1,0,0),(0,y0-y1,0),(0,0,-1)),'south':((x0,y1,z1),(x1-x0,0,0),(0,y0-y1,0),(0,0,1)),'west':((x0,y1,z0),(0,0,z1-z0),(0,y0-y1,0),(-1,0,0)),'east':((x1,y1,z1),(0,0,z0-z1),(0,y0-y1,0),(1,0,0)),
               'up':((x0,y1,z0),(x1-x0,0,0),(0,0,z1-z0),(0,1,0)),'down':((x0,y0,z1),(x1-x0,0,0),(0,0,z0-z1),(0,-1,0))}
            for sd,(o,u,v,nn) in Q.items():
                f=e['faces'].get(sd)
                if not f: continue
                t=tex(MD[k]['textures'][f['texture'][1:]]); H,W=t.shape[:2]; a=f['uv']; X0,X1=sorted((a[0],a[2])); Y0,Y1=sorted((a[1],a[3]))
                t=t[int(round(Y0*H/16)):max(int(round(Y0*H/16))+1,int(round(Y1*H/16))),int(round(X0*W/16)):max(int(round(X0*W/16))+1,int(round(X1*W/16)))]
                if a[0]>a[2]: t=t[:,::-1]
                if a[1]>a[3]: t=t[::-1]
                if f.get('rotation'): t=np.rot90(t,-f['rotation']//90)
                if tint is not None: t=t.astype(float).copy(); t[...,:3]*=np.array(tint)
                nn=M@np.array(nn,float); br=1.0 if e.get('light_emission') else 0.58+0.30*max(0,nn@np.array([-.35,.85,-.45]))+0.17*max(0,nn@np.array([.6,.2,-.75]))+0.05
                view.quad((M@np.array(o,float)+T)*scale,(M@np.array(u,float))*scale,(M@np.array(v,float))*scale,nn,t,min(1.08,br),center)
D=json.load(open('/tmp/zoo/f.json'))
def cell(sp,ac,f,W=170,H=170,S=4.2,yaw=35,pitch=14,blink=False):
    V=View(W,H,S,yaw=yaw,pitch=pitch,bg=((110,140,170),(120,160,110))); t=(1,.5,.5) if ac in('hurt','death') and f<8 else None
    draw(V,sp,D[f'{sp}/{ac}/{f}'],(W/2,H*.86),1,blink,t)
    if sp=='sheep': draw(V,'sheep_wool',D[f'sheep_wool/{ac}/{f}'],(W/2,H*.86),1,False,t)
    return V.image()
def sheet(rows,out,**k):
    ims=[[cell(sp,ac,f,**k) for f in fs] for sp,ac,fs in rows]; w,h=ims[0][0].size; im=Image.new('RGB',(w*max(map(len,ims)),h*len(ims)))
    for j,r in enumerate(ims):
        for i,q in enumerate(r): im.paste(q,(i*w,j*h))
    im.save(out)
if __name__=='__main__':
    sheet([(s,'idle',[0]) for s in()] or [('zombie','idle',[0,5]),]*0 or [(s,a,f) for s in('zombie','skeleton','cow') for a,f in(('walk',[0,2,4,6,8,10,12,14]),('atk' if s!='cow' else 'graze',[0,2,4,6,8,10,12,14]))],'/tmp/zoo/a.png',yaw=60)
    sheet([(s,a,f) for s in('pig','sheep','chicken','creeper','spider') for a,f in(('walk',[0,2,4,6,8,10,12,14]),)]+[('spider','atk',list(range(0,16,2))),('creeper','fuse',list(range(0,16,2))),('zombie','death',list(range(0,16,2)))],'/tmp/zoo/b.png',yaw=40)
