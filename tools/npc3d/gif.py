import sys; sys.path.insert(0,'/tmp/npc3d')
import chars, json
from lib import *
from multiprocessing import Pool
PO=json.load(open('/tmp/npc3d/poses.json')); L=1.6
def frame(a):
    ids,k,W,H,S,yaw=a; im=Image.new('RGB',(W*len(ids),H))
    for i,id in enumerate(ids):
        c=next(c for c in chars.CH if c.id==id); p=dict(PO[id][k]); v=View(W,H,S,yaw=yaw,SS=2)
        B=E(*p.get('body',(0,0,0)))
        for g in {b['g'] for b in c.b}:
            pv=np.array(c.pv[g],float); q=E(*p.get(g,(0,0,0))); off=np.array(p.get(g+'_o',(0,0,0)),float)
            if g=='ped': M,T=np.eye(3),pv
            elif g=='ring': M,T=rotm('y',k*3*.02),pv
            elif g[:3]=='leg': M,T=q,pv+off+[0,L,0]
            else: M=B if g=='body' else B@q; T=HIP+B@(pv+off-HIP)+[0,p['dy']+L,0]
            v.model(id,g,M,T,(W/2,H-45))
        im.paste(v.image(),(i*W,0))
    return im
if __name__=='__main__':
    out=sys.argv[1]; ids=sys.argv[2].split(','); st=int(sys.argv[3]) if len(sys.argv)>3 else 1
    for c in chars.CH: c.build()
    ks=([26] if out.endswith("w.png") else range(0,80,st))
    with Pool(2) as P: fr=P.map(frame,[(ids,k,230,330,6.6,24) for k in ks])
    if out.endswith('.gif'):
        pal=fr[0].quantize(200,method=Image.MEDIANCUT); f2=[f.quantize(palette=pal,dither=0) for f in fr]; f2[0].save(out,save_all=True,append_images=f2[1:],duration=150*st,loop=0)
    else:
        w,h=fr[0].size; s=Image.new('RGB',(w,h*len(fr))); [s.paste(f,(0,i*h)) for i,f in enumerate(fr)]; s.save(out)
