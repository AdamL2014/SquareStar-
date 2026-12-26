import sys; sys.path.insert(0,'/tmp/str')
from vox import *
from PIL import ImageDraw,ImageFont
F=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',22)
def load(n):
    L=open(f'/tmp/maps/{n}.txt',encoding='utf-8').read().split('\n'); s=S(); pal=L[1].split('\t')
    for l in L[2:]:
        if l: x,y,z,i=map(int,l.split()); s.b[(x,y,z)]=pal[i]
    return L[0],s
def shot(n,W=640,H=520,yaw=30,pitch=35,cut=None):
    t,s=load(n)
    if cut: s.b={k:v for k,v in s.b.items() if cut(*k)}
    im=render(s,'/tmp/maps/x.png',W,H,yaw,pitch,bg=((60,34,40),(150,84,60))); d=ImageDraw.Draw(im); d.text((10,8),f'{n} {t}',fill='white',font=F,stroke_width=2,stroke_fill='black'); return im
def sheet(L,out,cols=3,**k):
    ims=[shot(*(q if isinstance(q,tuple) else (q,)),**k) if not isinstance(q,dict) else shot(**q) for q in L]; w,h=ims[0].size; im=Image.new('RGB',(cols*w,h*((len(ims)+cols-1)//cols)))
    for i,q in enumerate(ims): im.paste(q,((i%cols)*w,(i//cols)*h))
    im.save(out)
import vox
_tx=vox.tx
ALT2={'smooth_red_sandstone':'red_sandstone_top','cut_red_sandstone':'cut_red_sandstone','light':'glass','barrier':'glass','smooth_sandstone':'sandstone_top'}
def tx(n,k):
    q=n
    if 'golem_statue' in n: q='copper_block'
    if n.startswith('waxed_'): q=n[6:]
    if 'golem_statue' in n: q='copper_block'
    if n in ALT2: q=ALT2[n]
    try: return _tx(q,k)
    except KeyError:
        print('chybí textura',n); vox.TC[(q,k)]=_tx('stone',1); return vox.TC[(q,k)]
vox.tx=tx
_bx=vox.boxes
def boxes(s,p,n,st):
    if 'golem_statue' in n: return [(.3,0,.3,.7,.35,.7),(.25,.35,.25,.75,.75,.75)]
    return _bx(s,p,n,st)
vox.boxes=boxes
_f=vox.full
vox.full=lambda n:False if 'golem_statue' in n else _f(n)
def pov(n,eye,look,W=640,H=420,fov=75):   # pohled očima hráče: perspektiva přes rozdělení na quady
    pass
