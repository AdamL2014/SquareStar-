import sys; sys.path.insert(0,'/tmp/npc3d')
from lib import *
import lib
K=.5   # návrh v jemných jednotkách -> dvojnásobné detaily
class Pet:
    def __init__(s): s.b=[]
    def box(s,x,y,z,w,h,d,m,rot=None,**a): s.b.append((x,y,z,w,h,d,m,rot,a)); return s
    def sym(s,x,y,z,w,h,d,m,rot=None,**a):
        s.box(x,y,z,w,h,d,m,rot,**a); r=None
        if rot: ax,an,o=rot; r=(ax,an if ax=='x' else -an,(-o[0],o[1],o[2]))
        s.box(-x-w,y,z,w,h,d,m,r,**a); return s
BK=Mat('#17151f'); WH=Mat('#f4f1ea','cloth',.6); PKN=Mat('#f28aa0')
def eye(P,x,y,z,blink,c='#17151f',s=2.4):
    if blink: P.sym(x,y+s*.4,z,s,.8,.5,Mat(c))
    else: P.sym(x,y,z,s,s,.5,Mat(c)); P.sym(x+.2 ,y+s-1.1,z-.15,.9,.9,.5,Mat('#ffffff','glow'))
def quad(P,i,bl,wag,ear,body,belly,paw,tail,tip,earin,fluff=True,mask=None):
    """sedící čtyřnohý mazlíček"""
    b=.35 if i%2 else 0
    P.box(-4.6,0,-2,9.2,7.6+b,8,body); P.box(-3.2,.4,-2.7,6.4,6.8+b,1.2,belly); P.sym(1,0,-4.6,2.8,5.4,3,body); P.sym(.9,0,-5.2,3,1.7,3.6,paw); P.sym(3.4,0,-1.2,2.6,4.2,6,body); P.sym(3.2,0,-3,2.8,1.6,3,paw)
    y=6.8+b; P.box(-5.8,y,-6.6,11.6,8.6,9.4,body); P.box(-5,y+8.4,-5.6,10,.9,7.4,body); P.sym(5.6,y+1,-4.8,.8,4.6,5,body)
    return y
def fox(i,bl,w,e):
    P=Pet(); O=Mat('#ee7a22','fur'); D=Mat('#3a2620'); y=quad(P,i,bl,w,e,O,WH,D,O,WH,D)
    P.sym(2.6,y,-7,3.4,3.6,3.6,WH); P.box(-2.2,y+.4,-9.6,4.4,3.2,3.4,WH); P.box(-1.6,y+3.4,-9.2,3.2,1,2.8,O); P.box(-.9,y+2.8,-10.1,1.8,1.5,.8,BK); eye(P,2.4,y+3.8,-7,bl)
    P.sym(2.2,y+8.6,-4,3.6,3.4,2.2,O,('z',-6-e*10,(3,y+8.6,-3))); P.sym(2.9,y+11.6,-3.8,2.2,2,1.8,D,('z',-6-e*10,(3,y+8.6,-3))); P.sym(2.9,y+8.8,-4.4,2.1,2.6,.6,WH,('z',-6-e*10,(3,y+8.6,-3)))
    t=('y',w,(0,2,5)); P.box(-2,1,5,4,4,5,O,t); P.box(-2.6,1.6,9,5.2,5.6,5,O,t); P.box(-2.2,5,12.4,4.4,5.4,4,O,t); P.box(-1.6,9.4,12.8,3.2,3.2,3.2,WH,t); return P
def cat(i,bl,w,e):
    P=Pet(); C=Mat('#e9dcc6','fur',.8); S=Mat('#54423e','fur'); y=quad(P,i,bl,w,e,C,WH,S,S,S,S)
    P.box(-3.4,y+.4,-7.1,6.8,4,.9,S); P.box(-1.8,y+.7,-7.9,3.6,2.4,1.2,WH); P.box(-.7,y+2.4,-8.2,1.4,1,.7,PKN); 
    if bl: P.sym(2.2,y+4.6,-7,2.6,.8,.5,BK)
    else: P.sym(2.2,y+3.8,-7,2.6,2.6,.5,Mat('#46b4ff')); P.sym(3,y+3.8,-7.2,1,2.6,.5,BK); P.sym(2.4,y+5.4,-7.3,.8,.8,.5,Mat('#ffffff','glow'))
    P.sym(2.4,y+8.6,-4,3.4,2.6,2,S,('z',-4-e*12,(3,y+8.6,-3))); P.sym(3,y+11,-3.8,2,1.4,1.6,S,('z',-4-e*12,(3,y+8.6,-3))); P.sym(3,y+8.8,-4.3,2,1.8,.5,PKN,('z',-4-e*12,(3,y+8.6,-3)))
    P.sym(2.4,y+1,-7.6,5,.35,.35,WH,('z',6,(2.4,y+1,-7))); P.sym(2.4,y+2.2,-7.6,5,.35,.35,WH,('z',-4,(2.4,y+2,-7)))
    P.box(-4.9,6.2,-3.2,9.8,1.3,7.4,Mat('#e0322c')); P.box(-1.1,4.8,-4.2,2.2,2.2,1.4,Mat('#ffc832','metal'))
    t=('y',w,(0,1,6)); P.box(-1.3,.6,6,2.6,2.6,4.6,S,t); P.box(-1.3,1.6,9.6,2.6,7,2.6,S,t); P.box(-1.3,7.6,8.4,2.6,2.6,2.6,S,t); return P
def raccoon(i,bl,w,e):
    P=Pet(); G_=Mat('#8b8f99','fur'); D=Mat('#33333d','fur'); y=quad(P,i,bl,w,e,G_,Mat('#c9cbd1','fur'),D,G_,D,D)
    P.sym(1.4,y+2.8,-7.1,4.6,3.6,1,D); P.sym(1,y+6.3,-7,4.6,1.2,.9,WH); P.box(-1,y+3,-6.9,2,5.4,.6,D); P.box(-2.4,y+.3,-8.6,4.8,3,2.4,WH); P.box(-1,y+2.6,-9.1,2,1.4,.9,BK); P.sym(3.4,y,-7,2.6,2.6,1,WH)
    if bl: P.sym(2.4,y+4.2,-7.4,2.4,.7,.5,Mat('#8b8f99'))
    else: P.sym(2.4,y+3.4,-7.4,2.4,2.4,.5,Mat('#ffffff')); P.sym(2.6,y+3.4,-7.6,1.5,1.9,.5,BK)
    P.sym(3,y+8.4,-4,3.2,2.8,2.2,G_,('z',-10-e*10,(3,y+8.6,-3))); P.sym(3.6,y+8.6,-4.4,2,1.8,.6,D,('z',-10-e*10,(3,y+8.6,-3)))
    t=('y',w,(0,2,5)); 
    for k in range(5): P.box(-2.6,1+k*.9,5+k*2.1,5.2,4.8,2.2,D if k%2 else G_,t)
    P.sym(3,3.6,-6.6,2,2,3.4,G_); P.box(-2.6,3.4,-8,5.2,2.6,2.2,Mat('#d99a4a')); P.box(-2.6,5.4,-8.2,5.2,.9,2.5,Mat('#ff8ac0')); return P   # svírá donut
def chicken(i,bl,w,e):
    P=Pet(); Y=Mat('#ffd84a','fur',.8); O=Mat('#ff8a1c'); hop=1.4*e; f=22*e
    P.sym(1.2,0,-1.6,1.2,2.4+hop,1.2,O); P.sym(.6,0,-3,2.4,.8,3.4,O)
    y=2+hop; P.box(-5,y,-4.4,10,8,10,Y); P.box(-4,y+1,5.2,8,5,1.8,Y); P.box(-1.8,y+4,6.4,3.6,3.4,2.2,Y,('x',-18,(0,y+4,6))); P.sym(4.8,y+1.8,-2.8,1.6,4.8,6.4,Mat('#f5c22e','fur'),('z',f,(5,y+6.4,0)))
    y+=7.4; P.box(-4.6,y,-6,9.2,8,8.4,Y); P.box(-3.8,y+7.8,-5.2,7.6,.9,6.6,Y); P.box(-2,y+2,-8.4,4,1.5,2.8,O); P.box(-1.6,y+1,-7.8,3.2,1.1,2.2,Mat('#e06a10')); eye(P,2,y+3.6,-6.4,bl); P.sym(3.2,y+1.8,-6.3,1.8,1.4,.5,Mat('#ff9a6a'))
    P.box(-.7,y+8.4,-2.6,1.4,2.4,1.4,Y,('x',14,(0,y+8,-2))); P.box(-.6,y+8.4,-1,1.2,1.7,1.2,Y,('x',-20,(0,y+8,-1))); return P
def pigeon(i,bl,w,e):
    P=Pet(); G_=Mat('#8d97a8','fur'); D=Mat('#59627a','fur'); N=Mat('#3fae8c','metal'); PU_=Mat('#8a5ac8','metal'); O=Mat('#f0705a')
    P.sym(1.2,0,-.6,1.1,2.6,1.1,O); P.sym(.5,0,-2.2,2.4,.7,3.4,O); P.box(-4.6,2.2,-4.6,9.2,7.4,10.4,G_); P.box(-3.6,3,-5.6,7.2,5.4,1.6,Mat('#a9b2c2','fur'))
    P.sym(4.4,3.2,-3.6,1.4,5.4,9.4,D,('z',14*e,(4.6,8.4,0))); P.sym(5.6,4,.4,.6,1.2,5,Mat('#2c3140'),('z',14*e,(4.6,8.4,0))); P.box(-3,4.2,5.4,6,2,6,D,('x',-8,(0,5,5.4))); P.box(-3.4,3.8,10.2,6.8,1.6,1.8,Mat('#2c3140'),('x',-8,(0,5,5.4)))
    n=-1.6 if i%4 in(1,2) else 0; P.box(-3,8.4,-5+n*.5,6,2.4,5.6,N); P.box(-2.9,10.2,-4.9+n*.8,5.8,1.6,5.4,PU_); y=11.4; z=-6+n
    P.box(-3.4,y,z,6.8,6.4,6.8,G_); P.box(-2.8,y+6.2,z+.6,5.6,.8,5.4,G_); P.box(-1,y+1.8,z-2.4,2,1.4,2.8,Mat('#3a3440')); P.box(-1.2,y+3,z-1.2,2.4,1,1.4,WH)
    if bl: P.sym(2.6,y+3.6,z+1,1.2,.7,2,D)
    else: P.sym(2.9,y+2.9,z+.9,.9,2.2,2.2,Mat('#ff8a2a')); P.sym(3.2,y+3.4,z+1.3,.8,1.2,1.2,BK)
    return P
def slime(i,bl,w,e):
    P=Pet(); s=[0,1,2,1][i%4]*.55; W=14+s*2; H=12-s*2; G1=Mat('#66d94e','glow',alpha=135); C=Mat('#2f9a34','metal')
    P.box(-W/2,0,-W/2,W,H,W,G1); P.box(-4.4,1.6,-4.4,8.8,H-3.4,8.8,C); y=H*.5
    if bl: P.sym(1.6,y+1,-W/2-.4,3,.9,.6,BK)
    else: P.sym(1.6,y,-W/2-.4,3,3,.6,BK); P.sym(1.9,y+1.8,-W/2-.6,1,1,.5,Mat('#ffffff','glow'))
    P.box(-1.6,y-2.4,-W/2-.4,3.2,1,.6,BK); P.box(-.8,y-3.2,-W/2-.4,1.6,1,.6,Mat('#ff6a7a')); P.sym(4.2,y-1.6,-W/2-.3,2,1.2,.5,Mat('#ff9ab0')); P.box(-W/2+1.4,H-.2,-W/2+1.4,3.4,.3,1.6,Mat('#d8ffc8','glow'))
    P.box(-3.6,H,-3.6,7.2,1.6,7.2,Mat('#ffc832','metal')); P.sym(2.1,H+1.4,-3.6,1.5,2,1.5,Mat('#ffc832','metal')); P.sym(2.1,H+1.4,2.1,1.5,2,1.5,Mat('#ffc832','metal')); P.box(-.8,H+1.4,-3.6,1.6,2.6,1.4,Mat('#ffc832','metal')); P.box(-.6,H+.4,-3.9,1.2,1,.5,Mat('#ff3a4a','glow')); return P
def spider(i,bl,w,e):
    P=Pet(); B=Mat('#4a3a63','fur'); B2=Mat('#6d568f','fur'); L_=Mat('#8a70b0','fur'); b=.7*(i%2); y=3+b
    P.box(-4.6,y+.6,2.4,9.2,8,8,B); P.box(-3.6,y+8.4,3.4,7.2,.9,6,B2); P.box(-3.6,y+1.6,10.2,7.2,6,1,B2); P.box(-1.4,y+9.1,4.4,2.8,.5,1.6,Mat('#ff5a6a')); P.box(-.7,y+9.1,6,1.4,.5,1.4,Mat('#ff5a6a')); P.box(-1.4,y+9.1,7.4,2.8,.5,1.4,Mat('#ff5a6a'))
    P.box(-5.4,y,-5.8,10.8,8.4,8.4,B); P.box(-4.6,y+8.2,-5,9.2,.9,6.8,B2); P.box(-4.4,y+.2,-6.4,8.8,2,.8,L_)
    if bl: P.sym(.6,y+4.2,-6.3,3.8,.8,.5,BK)
    else: P.sym(.6,y+2.8,-6.3,3.8,4,.5,BK); P.sym(1,y+4.9,-6.5,1.5,1.5,.4,Mat('#ffffff','glow')); P.sym(2.9,y+3.2,-6.5,.8,.8,.4,Mat('#b8a0ff','glow'))
    P.sym(4.6,y+5.6,-6.1,1,1.6,.5,BK); P.sym(1.2,y+7.2,-6.1,1.4,1.1,.5,BK); P.sym(.5,y-.8,-6.6,1.2,1.5,.9,WH); P.box(-2.2,y+9,-3.4,1.8,2,1.4,Mat('#ff6ab0'),('z',14,(-1,y+9,-3))); P.box(.4,y+9,-3.4,1.8,2,1.4,Mat('#ff6ab0'),('z',-14,(1,y+9,-3))); P.box(-.6,y+9.2,-3.6,1.2,1.3,1.6,Mat('#ff9ad0'))
    for k,z in enumerate((-5.2,-1.8,1.8,5.4)):
        l=1.3 if (k+i)%2 else 0; ya=(-20,-7,7,20)[k]; P.sym(5,y+3.4+l*.5,z,4.4,1.3,1.3,B2,('y',-ya,(5,y,z+.6))); zz=z+(-1.6,-.5,.5,1.6)[k]; P.sym(8.8,l,zz,1.3,y+4.6-l*.5,1.3,B); P.sym(8.6,l,zz-.2,1.7,1.5,1.7,L_)
    return P
def endy(i,bl,w,e):
    P=Pet(); B=Mat('#1d1a28','fur',1.3); PR=Mat('#e07bff','glow',glow=1); y=0
    P.sym(.8,0,-1.4,2.6,6,2.8,B); P.sym(.7,0,-2.4,2.8,1.2,4,B); P.box(-3.8,5.6,-2.2,7.6,6.4,4.4,B); P.sym(3.8,4,-1.2,2,7.6,2.4,B); P.sym(3.6,4.4,-4.6,2,2,4.4,B)
    P.box(-3.4,3.8,-9,6.8,6.2,5,Mat('#8a5a36')); P.box(-3.5,8.4,-9.1,7,1.8,5.2,Mat('#5fbf3e')); P.box(-.4,10,-7,.8,2.4,.8,Mat('#4aa032')); P.box(-1.2,12,-7.8,2.4,1.6,2.4,Mat('#ff5a7a'))
    y=12+(.5 if i%2 else 0); P.box(-6,y+1.6,-5.8,12,8.4,11,B); P.box(-5.2,y+9.8,-5,10.4,.8,9.4,B); P.box(-5.4,y,-5.2,10.8,2,10,B)
    if bl: P.sym(1,y+5,-6.2,4.2,.8,.5,PR)
    else: P.sym(1,y+4.2,-6.2,4.2,2.2,.5,PR); P.sym(2.4,y+4.2,-6.4,1.4,2.2,.4,Mat('#ffffff','glow',glow=1))
    return P
def cthulhu(i,bl,w,e):
    P=Pet(); G_=Mat('#3f9c78','metal',.9); D=Mat('#2a6e5c'); L=Mat('#8fe0b0'); a=9 if i%2 else -7
    P.box(-4.2,0,-2.4,8.4,7.4,6.4,G_); P.box(-3,.6,-3,6,6,1,L); P.sym(1.2,0,-5,3,1.8,4,G_); P.sym(4,3.4,-3.2,2,2,4.6,G_); wf=26*e
    P.sym(3,5,3.6,6.4,6.4,.7,D,('y',-24-wf*.6,(3,6,3.8))); P.sym(3.2,10.6,3.5,6.4,1,1,G_,('y',-24-wf*.6,(3,6,3.8)))
    y=7; P.box(-6,y+1.4,-5.8,12,8.6,10.4,G_); P.box(-5,y+9.8,-4.8,10,1.4,8.4,G_); P.box(-4.8,y,-5,9.6,1.6,8.8,G_); P.sym(5.6,y+4,-1.4,2.2,3.4,1,D,('y',-20,(5.6,y+4,-1))); P.sym(2,y+10.8,-1,1.2,1.4,3,D); P.box(-.6,y+11,-2.6,1.2,1.6,5,D)
    if bl: P.sym(1.8,y+6,-6.2,3,.8,.5,D)
    else: P.sym(1.8,y+4.8,-6.2,3,3,.5,Mat('#ffe04a','glow',glow=1)); P.sym(2.8,y+4.8,-6.4,.9,3,.4,BK)
    for k,x in enumerate((-4.4,-2.5,-.7,1.1,3)): h=5.4 if k%2==0 else 4.4; s_=a if k%2 else -a; P.box(x,y+3.4-h,-7.2,1.5,h,1.6,L if k%2 else G_,('x',s_,(x,y+3.2,-6.4))); P.box(x+.1,y+2.6-h,-7.6,1.3,1.4,1.6,L,('x',s_,(x,y+3.2,-6.4)))
    return P
F=dict(fox=fox,cat=cat,raccoon=raccoon,chicken=chicken,pigeon=pigeon,slime=slime,spider=spider,endy=endy,cthulhu=cthulhu)
#        (i, mrknutí, ocas°, ucho/křídlo 0..1)
POSES=[(0,0,0,0),(1,0,16,0),(2,0,0,.5),(3,0,-16,0),(0,1,0,0),(1,0,8,1)]
LINE={'fox':[0,1,2,3]*4+[0,4,0,0,2,5,2,5,0,0],'cat':[0,0,1,1,0,0,3,3]*2+[0,4,4,0,0,2,5,0,0,0],'raccoon':[0,1,0,3]*3+[0,4,0,0,5,2,0,0],'chicken':[0,0,2,5,2,0,0,4,0,0,1,1,0,2,5,2,5,2,0,0],
 'pigeon':[0,1,2,3,0,1,2,3,0,0,4,0,0,2,5,2,5,0,0],'slime':[0,1,2,1]*4+[4,1,2,1],'spider':[0,1]*6+[4,1,0,1,2,3],'endy':[0,0,0,1,1,1]*3+[4,0,0],'cthulhu':[0,0,1,1]*3+[4,0,2,5,5,2,0,0]}
FT={'cat':4,'raccoon':4,'slime':3,'spider':4,'endy':4,'chicken':3,'pigeon':4,'cthulhu':4,'fox':3}
def build(id):
    old=json.load(open(f'/tmp/npc3d/bak/pet_{id}.json')); line=LINE[id]; used=sorted(set(line)); els=[]; tex={}
    for k in used:
        P=F[id](*POSES[k]); W=64 if len(P.b)<60 else 128; x=y=rh=0; cache={}; tl=[]
        for i,b in enumerate(P.b):
            for sd in DIRS:
                tw,th=[max(1,int(round(v))) for v in dims(sd,b[3],b[4],b[5])]; t=b[6].tex(tw,th,sd); key=(tw,th,t.astype(np.uint8).tobytes())
                if key not in cache:
                    if x+tw>W: x=0; y+=rh; rh=0
                    cache[key]=(x,y,tw,th,t); x+=tw; rh=max(rh,th)
                tl.append((i,sd,cache[key]))
        H=16
        while H<y+rh: H*=2
        img=np.zeros((H*2,W,4),np.uint8)
        for r in cache.values(): img[r[1]:r[1]+r[3],r[0]:r[0]+r[2]]=np.clip(r[4],0,255).astype(np.uint8)
        nm=f'pet_{id}_{k}'; pth=f'{RP}/textures/item/pets/{nm}.png'; os.makedirs(os.path.dirname(pth),exist_ok=True); Image.fromarray(img,'RGBA').save(pth)
        json.dump({'animation':{'width':W,'height':H,'frametime':FT[id],'frames':[0 if q==k else 1 for q in line]}},open(pth+'.mcmeta','w'))
        tex[f'p{k}']=f'squarestar:item/pets/{nm}'; uv={(i,sd):[r[0]*16/W,r[1]*16/H,(r[0]+r[2])*16/W,(r[1]+r[3])*16/H] for i,sd,r in tl}
        for i,(x_,y_,z_,w,h,d,m,rot,_) in enumerate(P.b):
            e={'from':[round(8+x_*K,4),round(y_*K,4),round(8+z_*K,4)],'to':[round(8+(x_+w)*K,4),round((y_+h)*K,4),round(8+(z_+d)*K,4)],'faces':{sd:{'uv':[round(q,5) for q in uv[(i,sd)]],'texture':f'#p{k}'} for sd in DIRS}}
            if rot: assert abs(rot[1])<=45; e['rotation']={'axis':rot[0],'angle':rot[1],'origin':[round(8+rot[2][0]*K,4),round(rot[2][1]*K,4),round(8+rot[2][2]*K,4)]}
            if m.glow: e['light_emission']=15; e['shade']=False
            els.append(e)
    tex['particle']=tex['p0']; D=old['display']; D['gui']={'rotation':[20,150,0],'translation':[0,-.5,0],'scale':[.95]*3}
    json.dump({'textures':tex,'elements':els,'display':D},open(f'{RP}/models/item/pet_{id}.json','w')); return len(els)
def draw_pet(v,id,k,center,scale):
    m=json.load(open(f'{RP}/models/item/pet_{id}.json')); t=m['textures'].get(f'p{k}'); im=np.array(Image.open(f"{RP}/textures/{t.split(':')[1]}.png")); im=im[:im.shape[0]//2]
    es=[e for e in m['elements'] if e['faces']['up']['texture']==f'#p{k}']
    tmp=dict(elements=es); os.makedirs('/tmp/npc3d/tmp/models/item/npc3d',exist_ok=True); os.makedirs('/tmp/npc3d/tmp/textures/item/npc3d',exist_ok=True)
    json.dump(tmp,open('/tmp/npc3d/tmp/models/item/npc3d/x_y.json','w')); Image.fromarray(im).save('/tmp/npc3d/tmp/textures/item/npc3d/x.png'); r=lib.RP; lib.RP='/tmp/npc3d/tmp'; v.model('x','y',np.eye(3),np.array([0,16,0.]),center,scale); lib.RP=r
def gifp(out):
    pass
if __name__=='__main__':
    print({i:build(i) for i in F}); ks=(0,1,4,5); W,H=205,215; s=Image.new('RGB',(W*9,H*len(ks)))
    for r,k in enumerate(ks):
        for c,id in enumerate(F):
            q=k if k in LINE[id] else 0; v=View(W,H,9.2,yaw=30,pitch=14); draw_pet(v,id,q,(W/2,H-28),1); s.paste(v.image(),(c*W,r*H))
    s.save('/tmp/npc3d/pets.png')

    ids=list(F); fr=[]; W,H=165,185; cache={}
    for t in range(48):
        im=Image.new('RGB',(W*9,H))
        for c,id in enumerate(ids):
            q=LINE[id][(t*4//FT[id]//1)%len(LINE[id])] if False else LINE[id][t%len(LINE[id])]
            if (id,q) not in cache: v=View(W,H,7.3,yaw=30,pitch=14); draw_pet(v,id,q,(W/2,H-24),1); cache[(id,q)]=v.image()
            im.paste(cache[(id,q)],(c*W,0))
        fr.append(im)
    pal=fr[0].quantize(220,method=Image.MEDIANCUT); f2=[f.quantize(palette=pal,dither=0) for f in fr]; f2[0].save('/tmp/npc3d/peti.gif',save_all=True,append_images=f2[1:],duration=190,loop=0)
