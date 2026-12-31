import sys; sys.path.insert(0,'/tmp/npc3d')
from lib import *
import lib
# ---------- stavebnice itemů: jednotky 1/32 bloku (K=.5) nebo 1/16 (K=1); střed x=z=0, y od 0 ----------
TOOL={'thirdperson_righthand':{'rotation':[0,-90,10],'translation':[0,4,.5],'scale':[.85]*3},'thirdperson_lefthand':{'rotation':[0,90,-10],'translation':[0,4,.5],'scale':[.85]*3},
 'firstperson_righthand':{'rotation':[0,-90,-14],'translation':[1.13,3.6,1.13],'scale':[.68]*3},'firstperson_lefthand':{'rotation':[0,90,14],'translation':[1.13,3.6,1.13],'scale':[.68]*3},
 'gui':{'rotation':[25,35,-38],'scale':[.8]*3},'ground':{'translation':[0,2,0],'scale':[.5]*3},'fixed':{'rotation':[0,180,0],'scale':[.9]*3},'head':{'translation':[0,14,0]}}
ITEM={'thirdperson_righthand':{'rotation':[78,0,0],'translation':[0,2.6,1.4],'scale':[.44]*3},'thirdperson_lefthand':{'rotation':[78,0,0],'translation':[0,2.6,1.4],'scale':[.44]*3},'firstperson_righthand':{'rotation':[6,206,0],'translation':[0,3.4,0],'scale':[.5]*3},'firstperson_lefthand':{'rotation':[6,154,0],'translation':[0,3.4,0],'scale':[.5]*3},
 'gui':{'rotation':[25,205,0],'scale':[.95]*3},'ground':{'translation':[0,3,0],'scale':[.4]*3},'fixed':{'rotation':[0,180,0],'scale':[.8]*3},'head':{'translation':[0,12,0],'scale':[.8]*3}}
BLOCK={'thirdperson_righthand':{'rotation':[75,225,0],'translation':[0,2.5,0],'scale':[.375]*3},'thirdperson_lefthand':{'rotation':[75,225,0],'translation':[0,2.5,0],'scale':[.375]*3},'firstperson_righthand':{'rotation':[0,220,0],'translation':[0,2,0],'scale':[.4]*3},'firstperson_lefthand':{'rotation':[0,140,0],'translation':[0,2,0],'scale':[.4]*3},
 'gui':{'rotation':[28,215,0],'scale':[.62]*3},'ground':{'translation':[0,3,0],'scale':[.25]*3},'fixed':{'scale':[.5]*3},'head':{'rotation':[0,180,0]}}
def D(base,**k):
    d={a:dict(b) for a,b in base.items()}
    for a,b in k.items():
        a={'fp':'firstperson_righthand','tp':'thirdperson_righthand'}.get(a,a); d[a]={**d.get(a,{}),**b}
        if a.endswith('righthand') : r=d[a].get('rotation',[0,0,0]); d[a.replace('right','left')]={**d[a],'rotation':[r[0],-r[1],-r[2]]}
    return d
def rs(r,s,t=(0,0,0)): return {'rotation':list(r),'scale':[s]*3 if not isinstance(s,(list,tuple)) else list(s),'translation':list(t)}
REG=[]
class It:
    def __init__(s,id,K=.5,disp=ITEM,oy=0): s.id=id; s.K=K; s.disp=disp; s.b=[]; s.oy=oy; REG.append(s)
    def box(s,x,y,z,w,h,d,m,rot=None,**a): s.b.append((x,y,z,w,h,d,m,rot,a)); return s
    def c(s,y,w,h,d,m,rot=None,**a): return s.box(-w/2,y,-d/2,w,h,d,m,rot,**a)   # vystředěná kostka
    def sym(s,x,y,z,w,h,d,m,rot=None,**a):
        s.box(x,y,z,w,h,d,m,rot,**a); r=None
        if rot: ax,an,o=rot; r=(ax,an if ax=='x' else -an,(-o[0],o[1],o[2]))
        a2=dict(a)
        if 'east' in a or 'west' in a: a2['east'],a2['west']=a.get('west'),a.get('east')
        return s.box(-x-w,y,z,w,h,d,m,r,**a2)
    def oct(s,y,h,R,m,ax='y',cx=0,cy=0,cz=0,m2=None):   # osmiboký válec podél osy
        q=.414*R; e=.02
        for i,a in enumerate((0,45)):
            mm=(m2 or m) if i else m; o=(cx,cy,cz) if ax!='y' else (cx,0,cz); r=(ax,a,o) if a else None; hh=h-2*e*i; yy=y+e*i
            if ax=='y': s.box(cx-R,yy,cz-q,2*R,hh,2*q,mm,r); s.box(cx-q,yy+e/2,cz-R,2*q,hh-e,2*R,mm,r)
            elif ax=='z': s.box(cx-R,cy-q,yy,2*R,2*q,hh,mm,r); s.box(cx-q,cy-R,yy+e/2,2*q,2*R,hh-e,mm,r)
            else: s.box(yy,cy-R,cz-q,hh,2*R,2*q,mm,r); s.box(yy+e/2,cy-q,cz-R,hh-e,2*q,2*R,mm,r)
        return s
    def write(s,name=None,items=True,sub='i3d',frames=1,fx=None,ft=2):
        """frames>1: animovaná textura; fx(i,box,strana,k,t) upraví dlaždici pro snímek k"""
        nm=name or s.id; W=64 if len(s.b)<40 and max(max(b[3:6]) for b in s.b)<=64 else 128; x=y=rh=0; cache={}; tl=[]
        for i,b in enumerate(s.b):
            for sd in DIRS:
                f=1; tw,th=[max(1,int(round(v*f))) for v in dims(sd,b[3],b[4],b[5])]; t=b[6].tex(tw,th,sd)
                if b[8].get(sd): b[8][sd](t,tw,th,sd)
                t=np.concatenate([fx(i,b,sd,k,t.astype(float).copy()) for k in range(frames)]) if frames>1 else t
                key=(tw,th,np.clip(t,0,255).astype(np.uint8).tobytes())
                if key not in cache:
                    if x+tw>W: x=0; y+=rh; rh=0
                    cache[key]=(x,y,tw,th,t); x+=tw; rh=max(rh,th)
                tl.append((i,sd,cache[key]))
        H=16
        while H<y+rh: H*=2
        img=np.zeros((H*frames,W,4),np.uint8)
        for r in cache.values():
            for k in range(frames): img[k*H+r[1]:k*H+r[1]+r[3],r[0]:r[0]+r[2]]=np.clip(r[4][k*r[3]:(k+1)*r[3]],0,255).astype(np.uint8)
        p=f'{RP}/textures/item/{sub}/{nm}.png'; os.makedirs(os.path.dirname(p),exist_ok=True); Image.fromarray(img,'RGBA').save(p); K=s.K; els=[]
        if frames>1: json.dump({'animation':{'width':W,'height':H,'frametime':ft}},open(p+'.mcmeta','w'))
        uv={(i,sd):[r[0]*16/W,r[1]*16/H,(r[0]+r[2])*16/W,(r[1]+r[3])*16/H] for i,sd,r in tl}
        P=lambda x,y,z:[round(8+x*K,4),round((y+s.oy)*K,4),round(8+z*K,4)]
        for i,(x_,y_,z_,w,h,d,m,rot,_) in enumerate(s.b):
            e={'from':P(x_,y_,z_),'to':P(x_+w,y_+h,z_+d),'faces':{sd:{'uv':[round(q,5) for q in uv[(i,sd)]],'texture':'#t'} for sd in DIRS}}
            for v in e['from']+e['to']: assert -16<=v<=32,(nm,i,e['from'],e['to'])
            if rot: assert abs(rot[1])<=45,nm; e['rotation']={'axis':rot[0],'angle':rot[1],'origin':P(*rot[2])}
            if m.glow: e['light_emission']=15; e['shade']=False
            els.append(e)
        g=dict(s.disp['gui']); rr=[math.radians(v) for v in g['rotation']]; R=rotm('x',rr[0])@rotm('y',rr[1])@rotm('z',rr[2]); pts=[]
        for e in els:
            q=e.get('rotation'); ER=rotm(q['axis'],math.radians(q['angle'])) if q else np.eye(3); o=np.array(q['origin']) if q else np.zeros(3)
            for a in(0,1):
                for b in(0,1):
                    for c in(0,1): pts.append(R@(ER@(np.array([e[('from','to')[a]][0],e[('from','to')[b]][1],e[('from','to')[c]][2]])-o)+o-8))
        pts=np.array(pts); lo,hi=pts.min(0),pts.max(0); sc=min(getattr(s,'maxs',1.4),15.2/max(hi[0]-lo[0],hi[1]-lo[1])); mid=(lo+hi)/2*sc
        g['scale']=[round(sc,3)]*3; g['translation']=[round(-mid[0],2),round(-mid[1],2),0]; s.disp={**s.disp,'gui':g}
        os.makedirs(f'{RP}/models/item/{sub}',exist_ok=True)
        json.dump({'textures':{'t':f'squarestar:item/{sub}/{nm}','particle':f'squarestar:item/{sub}/{nm}'},'elements':els,'display':s.disp},open(f'{RP}/models/item/{sub}/{nm}.json','w'))
        if items: json.dump({'model':{'type':'minecraft:model','model':f'squarestar:item/{sub}/{nm}'}},open(f'{RP}/items/{nm}.json','w'))
G=lambda c,a=255: Mat(c,'glow',glow=1,alpha=a)
M=lambda c,k=1.1: Mat(c,'metal',k)
GOLD=M('#e8a820'); STEEL=M('#aab4c2'); IRON=M('#6d7686'); DK=Mat('#2b2a36'); BLK=Mat('#1c1b24'); WD=Mat('#8a5a30','wood'); LEA=Mat('#8a5230'); LE2=Mat('#5f3820'); WHITE=Mat('#e8ecf2','cloth',.7); RED=Mat('#c8322e'); BRASS=M('#d9a441'); COP=M('#c96f42'); ANDE=M('#8b918c',.9)
GLASS=lambda c='#bfeaff',a=80: Mat(c,'glow',alpha=a)
# ===== suroviny =====
def raw(id,base,gem,glow=False):
    s=It(id); R=Mat('#5d5a66','fur') if id!='titan_raw' else Mat('#6b7482','fur'); B=M(base,1.25); C=G(gem) if glow else M(gem,1.2)
    s.box(-9,2,-6,14,11,12,R,('y',14,(0,0,0))); s.box(-3,1,-9,12,8,14,R,('y',-20,(0,0,0))); s.box(-6,11,-4,9,6,8,R,('z',10,(0,12,0))); s.box(3,1,1,9,6,8,B,('y',30,(5,0,4)))
    s.box(-10,5,-7.5,6,6,5,B,('y',14,(0,0,0))); s.box(-1,8,-7,7,7,5,B,('z',-14,(2,10,-5))); s.box(-5,15,-3,6,5,5,B,('z',18,(-2,16,0)))
    s.box(4,8,-3,3.4,11,3.4,C,('z',-24,(5,9,-1))); s.box(-8,12,-1,3,9,3,C,('z',26,(-6,12,0))); s.box(0,16,1,2.6,8,2.6,C,('x',18,(1,16,2))); s.box(7,3,-7,2.6,7,2.6,C,('z',-38,(8,4,-6)))
raw('meteorit_raw','#8a3fc0','#c86bff',True); raw('titan_raw','#c9d6e6','#eaf4ff'); raw('uran_raw','#3f9a2e','#7dff4a',True)
def dust(id,base,gl=None):
    s=It(id); B=Mat(base,'plain',1.15); B2=Mat(base,'plain',.7); r=np.random.RandomState(len(id)*3+ord(id[0])); 
    for i,(R,y,h) in enumerate(((12.5,0,3),(10,2.6,3.4),(7.2,5.6,3),(4.4,8.2,2.8),(2,10.6,2))):
        n=(9,8,6,4,1)[i]
        for k in range(n):
            a=2*math.pi*k/n+r.uniform(-.25,.25)+i; d=R*r.uniform(.5,.72) if n>1 else 0; w=R*r.uniform(.62,.86); hh=h+r.uniform(-.5,1.1); s.box(d*math.cos(a)-w/2,y if i else 0,d*math.sin(a)-w/2,w,hh,w*r.uniform(.8,1.15),B if (k+i)%3 else B2,('y',float(r.uniform(-44,44)),(d*math.cos(a),0,d*math.sin(a))))
        s.c(y,R*1.1,h,R*1.1,B,('y',float(i*20-40),(0,0,0)))
    g=G(gl) if gl else M('#ffffff',.6)
    for x,y,z in((-5,8,-6.4),(4,9.6,-4.6),(8,4.4,-7.6),(-2,12.2,-2.4),(1,5,-9.8),(-10,3.6,-3)): s.box(x,y,z,1.7,1.7,1.7,g,('y',45,(x+.8,y,z+.8)))
dust('meteorit_dust','#5a2a86','#d58bff'); dust('titan_dust','#dfe6ee'); dust('uran_dust','#49b833','#b6ff7a')
def ingot(id,base,mark=None):
    s=It(id,disp=D(ITEM,gui=rs((30,225,0),.95,(0,1,0)))); B=M(base,1.25)
    for dx,y,a in((-4.6,0,0),(4.9,0.02,4),(0,8,14)):
        r=('y',a,(dx,0,0)) if a else None
        s.box(dx-4.4,y,-12,8.8,2.4,24,B,r); s.box(dx-3.9,y+2.4,-11.4,7.8,2.4,22.8,B,r); s.box(dx-3.3,y+4.8,-10.7,6.6,2.2,21.4,B,r)
        s.box(dx-1.6,y+7,-4,3.2,.4,8,mark or M(base,.8),r)
ingot('titan_ingot','#d4e0ee',M('#9fb6d0')); ingot('steel_ingot','#6f83a8',M('#475878'))
def plate(id,base,gl=None):
    s=It(id,disp=D(ITEM,gui=rs((32,215,0),.95,(0,3,0)))); B=M(base,1.2); E=M(base,.9)
    for y,a,w in((0,0,11),(4,9,10.6),(8,-6,10.6)):
        r=('y',a,(0,0,0)) if a else None; s.box(-w,y,-w,2*w,1.8,2*w,B,r)
        for x,z in((-w+1.4,-w+1.4),(w-3.4,-w+1.4),(-w+1.4,w-3.4),(w-3.4,w-3.4)): s.box(x,y+1.8,z,2,.9,2,E,r)
    r=('y',-6,(0,0,0)); s.box(-6,9.8,-6,12,.7,12,E,r); s.box(-3.6,10.5,-3.6,7.2,.5,7.2,G(gl) if gl else B,r)
plate('meteorit_plate','#7a3bb0','#d07bff'); plate('titan_plate','#bcd2ea','#8fe4ff'); plate('iron_plate','#c9ced6'); plate('copper_plate','#d07a48')
# ===== články a díly rakety =====
def cell(id,liq,trim):
    s=It(id); L=G(liq); T=M(trim)
    s.oct(0,3,8.4,IRON); s.oct(3,2,7.4,T); s.oct(5,14,5.4,L); s.oct(5,14,7,GLASS('#dff6ff',60)); s.oct(19,2,7.4,T); s.oct(21,3,8.4,IRON); s.oct(24,2,4,STEEL); s.oct(26,2.4,2.4,T)
    for x,z in((6.4,6.4),(-6.4,6.4),(6.4,-6.4),(-6.4,-6.4)): s.box(x-1,4,z-1,2,16,2,STEEL)
    s.box(-3,9,-7.9,6,6,.8,BLK); s.box(-1.9,10.1,-8.3,3.8,3.8,.6,Mat('#ffd23a')); s.box(-.8,10.6,-8.6,1.6,2.8,.5,BLK)
cell('fuel_cell','#ff9a2e','#d9582a'); cell('uran_cell','#6dff3f','#e0c02a')
s=It('uran_ingot'); U=G('#7dff4a')
for x,z in((0,-4.4),(4.2,3),(-4.2,3)): s.oct(0,4,3.8,IRON,cx=x,cz=z); s.oct(4,18,2.7,U,cx=x,cz=z); s.oct(22,4,3.8,IRON,cx=x,cz=z); s.oct(26,1.4,2,BRASS,cx=x,cz=z)
s.oct(11.5,3,9.4,STEEL)
s=It('engine'); 
for i,(R,h) in enumerate(((10.4,2.4),(9.4,2.4),(8.2,2.4),(6.8,2.4),(5.2,2.4))): s.oct(i*2.4,h,R,M('#4b505c',1.2),m2=M('#5b616e',1.2))
s.oct(.3,1.2,8.4,G('#ff8a1e')); s.oct(12,2,6.6,COP); s.oct(14,8,8,STEEL); s.oct(15.4,1.6,8.7,BRASS); s.oct(19,1.6,8.7,BRASS); s.oct(22,3,5.4,IRON); s.oct(25,3,3,COP)
s.sym(8,9,-1.6,3,11,3.2,COP); s.sym(6.6,7.6,-1.3,3,2.6,2.6,COP); s.box(-3,15,-10.4,6,6,3,M('#c23a2c')); s.box(-1.5,16.5,-11,3,3,.8,G('#ffd34a'))
s=It('navigation'); CY=G('#3fe8ff')
scr=art(['..............','..c........c..','......cc......','.....c..c.....','....c.rr.c....','....c.rr.c....','.....c..c.....','......cc......','..c........c..','..............'],{'c':'#38d8f0','r':'#ff5a3a'},0,0)
s.c(0,20,3,14,IRON); s.box(-11,2,-4,22,18,8,M('#33405a')); s.box(-12,18.4,-5,24,2.4,10,BRASS); s.box(-12,1.6,-5,24,2.4,10,BRASS); s.box(-7,6,-4.6,14,10,.8,Mat('#0d1a2c'),north=scr); s.sym(8.4,6,-4.7,1.8,3,.8,G('#ff5a3a')); s.sym(8.4,11,-4.7,1.8,3,.8,G('#7dff4a'))
s.oct(20.8,1.6,5,STEEL); s.box(-.8,22,-.8,1.6,5,1.6,IRON); s.c(26,12,1.4,3,STEEL,('z',22,(0,26,0))); s.c(26.6,3,3,3,CY); s.sym(11,7,-2.4,2,6,4.8,COP)
s=It('heat_shield',disp=D(ITEM,gui=rs((20,200,0),.92))); s.oy=0
def hexd(t,w,h,_):
    for y in range(h):
        for x in range(w):
            if y%4==3 or (x+(y//4%2)*2)%4==3: t[y,x,:3]*=.62
O=Mat('#e8732a',deco=hexd,contrast=1.2)
s.oct(2,3,13,M('#3a3e4a'),ax='z',cy=14); s.oct(-.6,2.6,11.4,O,ax='z',cy=14); s.oct(-3,2.4,8.8,O,ax='z',cy=14); s.oct(-5,2,5.6,O,ax='z',cy=14); s.oct(-6.2,1.2,2.6,G('#ffb04a'),ax='z',cy=14); s.oct(5,2,6,STEEL,ax='z',cy=14); s.box(-9,12.8,5,18,2.4,1.6,BRASS); s.box(-1.2,5,5,2.4,18,1.6,BRASS)
s=It('hull'); W_=M('#e6ebf2',.8); s.oct(0,2.4,10.4,M('#8f9aab')); s.oct(2.4,20,9.6,W_); s.oct(6,2,10,M('#d8362f')); s.oct(17,2,10,M('#d8362f')); s.oct(22.4,2.4,10.4,M('#8f9aab')); s.oct(9,1,0.1,W_)
s.oct(-11,2,4.4,BRASS,ax='z',cy=12.6); s.oct(-11.5,1,3,G('#6fe0ff'),ax='z',cy=12.6); s.sym(3.2,3.4,-10,1,1,.8,IRON); s.sym(3.2,20.6,-10,1,1,.8,IRON); s.oct(24.8,.6,7.4,BLK)
s=It('rocket',disp=D(ITEM,gui=rs((20,205,-28),.86),fp=rs((8,206,8),.56,(0,3.6,0))))
s.oct(6,14,5,W_); s.oct(20,3,4.4,RED); s.oct(23,2.6,3.2,RED); s.oct(25.6,2.4,1.9,RED); s.oct(28,2,.8,GOLD); s.oct(8,1.8,5.4,RED); s.oct(4,2,3.8,IRON); s.oct(2.4,1.6,4.6,M('#4b505c')); s.oct(.4,2,3,G('#ffb02e')); s.oct(-2,2.6,1.7,G('#fff0a0'))
s.oct(-6,1.6,2.6,BRASS,ax='z',cy=15); s.oct(-6.4,1,1.7,G('#6fe0ff'),ax='z',cy=15)
for a in(0,): 
    s.sym(4.6,4,-.8,4.2,7,1.6,RED); s.sym(7.6,1.4,-.8,2.4,6,1.6,RED); s.box(-.8,4,-8.8,1.6,7,4.2,RED); s.box(-.8,1.4,-10,1.6,6,2.4,RED); s.box(-.8,4,4.6,1.6,7,4.2,RED); s.box(-.8,1.4,7.6,1.6,6,2.4,RED)
s.oy=2
def helm(): 
    s=It('oxygen_helmet',disp=D(ITEM,gui=rs((18,205,0),.92),head={'rotation':[0,0,0],'translation':[0,1.5,-.8],'scale':[1.45]*3})); 
    B=M('#dfe5ee',.8); s.c(0,20,3,20,M('#8f9aab')); s.c(2.6,21.4,1.6,21.4,M('#ff8a2a')); s.box(-9.4,4,1,18.8,15,8.4,B); s.box(-9.4,18,-9.4,18.8,2.6,18.8,B); s.box(-7.4,20.4,-7.4,14.8,1.4,14.8,B); s.box(-2,21.4,-8,4,1.2,16,M('#ff8a2a'))
    V=GLASS('#8fdcff',70); s.box(-8.6,4,-9.6,17.2,14.2,.6,V); s.sym(8.8,4,-9,.6,14.2,10,V); s.sym(8.8,4,-9.6,1,14.4,1.2,BRASS); s.box(-6,13,-9.9,2,3,.4,G('#ffffff',150)); s.box(-3.4,14,-9.9,1.4,2,.4,G('#ffffff',150))
    s.sym(9.2,7,1.6,2.8,8,6,M('#8f9aab')); s.sym(11.6,8.6,3,.8,4.6,3,G('#46f2ff')); s.sym(1.2,1,9.2,5,14,4,M('#c9d0dc')); s.sym(1.8,14.6,9.6,3.8,1.6,3.2,M('#ff8a2a')); s.box(8.4,20,5,1.2,6,1.2,IRON); s.box(8,25.6,4.6,2,2,2,G('#ff4a3a'))
helm()
# ===== nástroje a vybavení =====
s=It('wrench',disp=D(TOOL,gui=rs((22,205,-40),.95,(0,0,0)))); s.box(-2,2,-1.4,4,18,2.8,IRON); s.box(-2.5,3,-1.8,5,11,3.6,RED); s.box(-1,4.4,-2.1,2,8,4.2,Mat('#8e1c1c')); s.oct(-1.3,2.6,3.4,STEEL,ax='z',cy=1.8); s.box(-1.2,.6,-1.7,2.4,2.4,3.4,BLK)
s.box(-4.6,19,-1.8,9.2,5,3.6,IRON); s.box(-6.4,22,-1.8,4,8,3.6,STEEL,('z',8,(-4,22,0))); s.box(2.6,22,-1.8,4,7,3.6,STEEL,('z',-8,(4,22,0))); s.box(-1.4,23.4,-2.2,2.8,2.4,4.4,BRASS); s.box(-3.4,20.2,-2.1,1.6,1.6,4.2,IRON)
s=It('copper_heart',disp=D(ITEM,gui=rs((14,205,0),.95))); H=Mat('#cf6c42','plain',.8); HD=M('#8e4227',1.2)
rows=['.xxx.xxx.','xxxxxxxxx','xxxxxxxxx','xxxxxxxxx','.xxxxxxx.','..xxxxx..','...xxx...','....x....']
for i,r in enumerate(rows):
    import re
    for m in re.finditer('x+',r): s.box(-13.5+m.start()*3,3+(7-i)*3,-3.4,len(m.group())*3,3,6.8,H)
    for m in re.finditer('x+',r[1:-1] if i<6 and i>0 else ''): s.box(-10.5+m.start()*3,3+(7-i)*3,-4.6,len(m.group())*3,3,9.2,H)
s.oct(-6,2,5,BRASS,ax='z',cy=15); s.oct(-6.6,1.2,3.4,G('#5ff5c8'),ax='z',cy=15); s.oct(4,2,5,BRASS,ax='z',cy=15); s.sym(6.6,19,-5.2,2.4,2.4,1.2,HD); s.box(-8,25.6,-2,4,4,4,HD); s.box(4,25.6,-2,4,4,4,HD); s.box(-7,29,-1,2,2,2,M('#5fb89a')); s.box(-1,2,-4,2,3,8,HD); s.sym(3,8,-5,2,2,1,M('#5fb89a'))
s=It('rad_gunpowder'); B=Mat('#2f7a24','fur',1.3)
s.oct(0,12,9.4,Mat('#b89a68','cloth')); s.oct(1,9,10.4,Mat('#c9ab78','cloth')); s.oct(12,2,10.6,Mat('#d8bd8c','cloth')); s.oct(13,1.6,8.6,B); s.oct(14.6,1.8,6.4,B); s.oct(16.4,1.6,3.8,B)
rd=art(['..kkkkkk..','.kk.yy.kk.','kkk.yy.kkk','kkk....kkk','.....k....','..k....k..','.kkk..kkk.','..kkkkkk..'],{'k':'#1c1b24','y':'#ffd23a'},0,0); s.box(-5,2,-11,10,8,.8,Mat('#ffd23a'),north=rd)
for x,y,z in((-4,16,-4),(3,17.4,-2),(5,15.4,-5),(-1,18,1),(-6,15,1)): s.box(x,y,z,1.8,1.8,1.8,G('#9dff5a'),('y',45,(x+.9,y,z+.9)))
s.box(-7.6,10.4,-10.8,15.2,1.4,1.2,LEA)
s=It('backpack',disp=D(ITEM,gui=rs((18,208,0),.93))); 
s.box(-9,1,-5,18,19,11,LEA); s.box(-8,0,-4,16,2,9,LE2); s.box(-9.8,14,-6.4,19.6,8,13,LE2); s.box(-9,21.4,-5.6,18,1.6,11.4,LE2); s.box(-6,3,-8.4,12,9,3.8,Mat('#9c6238')); s.box(-6.6,10,-9,13.2,3,4.6,LE2); s.box(-1.4,8.6,-9.8,2.8,3.4,1.2,GOLD); s.sym(4.6,6,-7.2,1.8,13,1.6,Mat('#3f2616')); s.sym(4.2,11.4,-7.8,2.6,2.6,1.2,GOLD)
s.sym(9,3,-3,3.4,9,7,Mat('#9c6238')); s.sym(8.8,11,-3.4,4,2,7.8,LE2); s.oct(-10,20,3.6,Mat('#4f8a4a'),ax='x',cy=26,cz=0); s.oct(-10.6,1.2,2.4,Mat('#8fc27a'),ax='x',cy=26,cz=0); s.oct(9.4,1.2,2.4,Mat('#8fc27a'),ax='x',cy=26,cz=0); s.sym(5,22,-4.2,1.8,8,8.4,Mat('#3f2616')); s.sym(4,2,6,3,17,1.6,Mat('#3f2616'))
def bracelet(id,metal,gem):
    s=It(id,disp=D(ITEM,gui=rs((24,200,0),.95,(0,.5,0)))); B=M(metal,1.2); E=M(metal,.8)
    q=.414*11
    for i,a in enumerate((0,45)):
        r=('z',a,(0,14,0)) if a else None
        for sx in(1,-1): s.box(sx*11-1.6,14-q,-4+i*.02,3.2,2*q,8-i*.04,B,r); s.box(-q,14+sx*11-1.6,-4+i*.03,2*q,3.2,8-i*.06,B,r); s.box(sx*12-1,14-q*.9,-1.4,2,1.8*q,2.8,E,r); s.box(-q*.9,14+sx*12-1,-1.4,1.8*q,2,2.8,E,r)
    s.c(23,9,5,9,E); s.c(26,7,4,7,G(gem)); s.c(29.4,4.6,1.4,4.6,G(gem)); s.sym(5,23.6,-2,2.4,4,4,GOLD)
bracelet('bracelet_big','#e8a820','#ff5a3a'); bracelet('bracelet_small','#9fb6cf','#46e6ff')
def saber(id,c,glow):
    s=It(id,disp=D(TOOL,gui=rs((20,205,-42),.8,(-.5,-.5,0)))); s.oy=-2
    s.oct(0,2,2.6,BRASS); s.oct(2,9,2,BLK); 
    for y in(3,5.4,7.8): s.oct(y,1.2,2.4,STEEL)
    s.oct(11,2,2.8,STEEL); s.box(-5,12.4,-1.4,10,1.8,2.8,IRON); s.box(-1,8.6,-2.9,2,2,1,G(glow)); s.oct(14.2,30,1.4,G('#ffffff')); s.oct(14,31,2.3,G(c,120)); s.oct(45,1.6,1.2,G(c,150))
saber('saber_blue','#3a8bff','#6fd0ff'); saber('saber_red','#ff3a34','#ff9a7a')
s=It('rope'); RP_=Mat('#c79a5a',deco=lambda t,w,h,_:[t.__setitem__((y,x),np.append(t[y,x,:3]*.72,255)) for y in range(h) for x in range(w) if (x+y)%4==0])
for y,R in((1,11),(4.2,10.4),(7.4,11),(10.6,10.2)):
    q=.414*R
    for i,a in enumerate((0,45)):
        r=('y',a,(0,0,0)) if a else None
        for sg in(1,-1): s.box(sg*R-1.8,y+i*.03,-q,3.6,3.2,2*q,RP_,r); s.box(-q,y+i*.03+.01,sg*R-1.8,2*q,3.2,3.6,RP_,r)
s.box(-1.6,0,-13.6,3.2,14.6,1.4,RP_); s.box(-1.6,14,-13.4,3.2,1.6,5,RP_); s.box(8,14,-2,3,9,3,RP_,('z',-24,(9,14,0))); s.box(11.4,21.6,-3,3.4,3.4,5,IRON,('z',-24,(9,14,0)))
s=It('globe',disp=D(ITEM,gui=rs((18,200,0),.92))); SEA=Mat('#2f7fd8','cloth',1.1); 
s.c(0,16,2,16,WD); s.c(2,11,1.6,11,Mat('#a8713e','wood')); s.c(3.4,3,4,3,BRASS); s.sym(12,7,-1.2,2,16,2.4,BRASS); s.box(-13,5.6,-1.2,26,2,2.4,BRASS); s.sym(9.6,22,-1.2,3.4,2,2.4,BRASS)
def land(t,w,h,_,sd=3):
    r=np.random.RandomState(w*7+h*3+len(_)); 
    for k in range(3):
        cx,cy=r.randint(1,max(2,w-1)),r.randint(1,max(2,h-1)); a,b=r.randint(2,4),r.randint(1,4)
        for y in range(h):
            for x in range(w):
                if ((x-cx)/a)**2+((y-cy)/b)**2<1.1+.3*((x*3+y*5)%3): put(t,x,y,'#5fb646' if (x+y)%3 else '#4a9a38')
SL=Mat('#2f7fd8',deco=land); s.c(8,12,1.6,12,SEA); s.c(9.4,17,2.2,17,SL); s.c(11.4,20,9.2,20,SL); s.c(20.4,17,2.2,17,SL); s.c(22.4,12,1.8,12,WHITE); s.c(24.2,3,2,3,BRASS)
s=It('signpost',disp=D(ITEM,gui=rs((14,205,0),.92))); s.box(-2,0,-2,4,28,4,WD); s.c(28,6,2,6,Mat('#a8713e','wood')); s.c(0,8,2,8,ANDE)
a1=art(['..................','..ww.www.www.ww...','..ww.w.w.w.w.www..','..................'],{'w':'#3f2616'},0,1); PL=Mat('#b98046','wood'); s.box(-10,18,-4,20,7,2.4,PL,north=a1); s.box(10,19.4,-4,3,4.2,2.4,PL); s.box(12.8,20.6,-4,1.8,1.8,2.4,PL); s.box(-8,8.6,1.6,18,7,2.4,PL,('y',-14,(0,0,0))); s.box(-11,10,1.6,3,4.2,2.4,PL,('y',-14,(0,0,0))); s.box(-1,20.6,-4.6,2,2,.8,IRON); s.box(-11,23,-4.6,2,2,.6,G('#ff5a3a'))
STR=lambda c:Mat('#f4f1ea',deco=lambda t,w,h,_:[put(t,x,y,c) for y in range(h) for x in range(w) if (x//2)%2==0])
s=It('popcorn'); s.c(0,13,4,13,STR('#d8302a')); s.c(4,14.6,5,14.6,STR('#d8302a')); s.c(9,16.2,6,16.2,STR('#d8302a')); s.box(-4,4,-8.6,8,6,.8,Mat('#ffd23a'),north=art(['........','.k.k.kk.','.kkk.k..','.k.k.kk.'],{'k':'#c8322e'},0,0))
r_=np.random.RandomState(4)
for i in range(22): x,z=r_.uniform(-7,5,2); y=15+r_.uniform(-1,2.4)+(3.4-.45*max(abs(x+1),abs(z+1))); q=r_.uniform(2.8,4); s.box(x,y,z,q,q,q,Mat(['#fff3c4','#ffe9a0','#ffd970'][i%3],'fur',.7),('y',float(r_.uniform(-40,40)),(x,y,z)))
s=It('cinema_drink'); s.oct(0,5,5.4,Mat('#2f7bff')); s.oct(5,6,6.2,WHITE); s.oct(11,6,7,Mat('#2f7bff')); s.oct(17,2,7.8,WHITE); s.oct(19,1.2,6,WHITE); s.box(-1,18,-1,2,10,2,RED); s.box(-1,27,-1,6,2,2,RED,('z',18,(0,28,0))); s.box(-3,6,-6.9,6,4,.7,Mat('#ffd23a')); s.box(2,20.2,2,2.4,2.4,2.4,G('#d8f4ff',170))
s=It('recipes',disp=D(ITEM,gui=rs((38,200,0),.95,(0,1,0)))); PG=Mat('#f3ead2','cloth',.6); tx=art(['..........','.kkkkkkk..','..........','.kkkkk....','..........','.rr.bbb...','.rr.bbb...','..........','.kkkkkk...','..........','.kkkk.....'],{'k':'#6b5a48','r':'#d8462e','b':'#3a78d8'},0,1)
s.sym(0,3,-11,13,1.4,22,LEA,('z',10,(0,3,0))); s.sym(.2,4.4,-10,11.6,2.6,20,PG,('z',10,(0,3,0)),up=tx); s.box(-1.4,2,-11,2.8,2,22,LE2); s.box(3,7,-12.6,2,.6,8,RED,('z',10,(0,3,0))); s.sym(11.6,2.8,-11.2,1.8,2,3,GOLD,('z',10,(0,3,0))); s.sym(11.6,2.8,8.2,1.8,2,3,GOLD,('z',10,(0,3,0))); s.box(6,8.4,-3,2,2,12,Mat('#ffffff'),('y',24,(7,8,0))); s.box(6.3,8.7,-6,1.4,1.4,3,BLK,('y',24,(7,8,0)))
s=It('emotes',disp=D(ITEM,gui=rs((8,196,0),.95))); YE=Mat('#ffcf33','cloth',1.1); s.oct(-4,8,12.6,YE,ax='z',cy=14); s.oct(-5.4,2,10.6,YE,ax='z',cy=14); s.oct(3.4,2,10.6,YE,ax='z',cy=14); s.sym(2.4,16,-6,3.2,4.6,1,BLK); s.sym(4,18.8,-6.4,1.2,1.4,.8,Mat('#ffffff','glow')); s.box(-6.4,8,-6,12.8,2.2,1,BLK); s.box(-5,6,-6,10,2.2,1,BLK); s.box(-3,5.2,-6.2,6,1.6,1,Mat('#ff5a6a')); s.sym(7,10.6,-6,3,2,.8,Mat('#ff8a6a')); s.box(-5.4,9.2,-6.2,10.8,1.2,.8,WHITE)
s=It('home',disp=D(ITEM,gui=rs((24,212,0),.92))); s.c(0,24,2,24,Mat('#5fae3e')); s.c(1.6,16,11,15,Mat('#f0e4cc','cloth',.8)); 
for i in range(5): s.box(-10+i*2,12.4+i*2.3,-9.4,20-i*4,2.4,18.8,Mat('#d8402e',contrast=1.1))
s.box(-2.4,1.8,-8,4.8,8,.8,WD); s.box(1,5.4,-8.5,1,1,.6,GOLD); s.sym(4,5.4,-7.9,3,3.6,.7,G('#ffe58a')); s.box(4,16,2,3.4,9,3.4,Mat('#9a4a36')); s.box(-1.6,15,-9.9,3.2,3.2,.8,G('#ffe58a')); s.sym(9,2,-10,2,2.4,2,Mat('#3f8a2e','fur')); s.box(-2.4,2,-12,4.8,.3,4,Mat('#c9b48a'))
s=It('music',disp=D(ITEM,gui=rs((16,205,0),.95))); BO=M('#33304a'); s.box(-13,3,-4,26,15,8,BO); s.box(-13.6,2,-4.6,27.2,2,9.2,M('#ff4fb0')); s.box(-13.6,17,-4.6,27.2,2,9.2,M('#25c8f0'))
for x in(-7.6,7.6): s.oct(-5.4,1.6,5,STEEL,ax='z',cx=x,cy=10); s.oct(-5.9,1.2,3.6,BLK,ax='z',cx=x,cy=10); s.oct(-6.4,1.2,1.6,G('#ff4fb0') if x<0 else G('#25c8f0'),ax='z',cx=x,cy=10)
s.box(-2.2,7,-4.8,4.4,3.4,1,IRON)
for i,h in enumerate((2.4,4,3)): s.box(-2+i*1.5,11.6,-4.8,1.1,h,1,G(['#7dff4a','#ffd23a','#ff5a3a'][i]))
s.sym(9.6,19,-1,1.8,5,2,IRON); s.box(-11.4,23,-1,22.8,2,2,IRON); s.box(11,18.6,2,1,11,1,STEEL,('z',-16,(11,19,2)))
s=It('cog',disp=D(ITEM,gui=rs((8,200,0),.95))); s.oct(-2,4,10,BRASS,ax='z',cy=16); s.oct(-2.8,5.6,5.4,COP,ax='z',cy=16); s.oct(-3.4,6.8,2.4,IRON,ax='z',cy=16)
for a in(0,45): r=('z',a,(0,16,0)) if a else None; s.sym(9.4,14,-1.8,4,4,3.6,BRASS,r); s.box(-2,25.4,-1.8,4,4,3.6,BRASS,r); s.box(-2,2.6,-1.8,4,4,3.6,BRASS,r)
def disc(id,c1,c2):
    s=It(id,disp=D(ITEM,gui=rs((14,205,0),.95))); s.oct(-1,2,13,M('#22212b',.9),ax='z',cy=14); s.oct(-1.3,2.6,9.4,M('#33313f',.8),ax='z',cy=14); s.oct(-1.8,3.6,5.4,Mat(c1),ax='z',cy=14); s.oct(-2.2,4.4,2.6,Mat(c2),ax='z',cy=14); s.oct(-2.5,5,.9,BLK,ax='z',cy=14)
    s.box(4,19,-1.6,5,1,.4,G(c1),('z',35,(6,19,0)))
disc('disc_bounce','#3fe05a','#2f5bff'); disc('disc_calm4','#46c8ff','#ffffff'); disc('disc_flurry','#e8f4ff','#7ab8ff'); disc('disc_xmas1','#e0322c','#2f9a3e'); disc('disc_xmas2','#2f9a3e','#ffd23a')
# ===== zbraně =====
def dio(t,w,h,_):
    for y in range(h):
        for x in range(w):
            q=(x*5+y*3+(x*y)%7)%11
            if q in(0,4): t[y,x,:3]*=.80
            elif q==7: t[y,x,:3]=np.minimum(255,t[y,x,:3]*1.08)
DI=Mat('#dfddd8','cloth',.75,deco=dio); PD=M('#cfcdc8',.8)
def sling(name,pull):
    s=It(name,disp=D(TOOL,gui=rs((18,205,-20),.95,(0,-1,0)),fp=rs((0,-90,-8),.72,(1.13,3.4,1.13))))
    s.box(-2,0,-2,4,13,4,WD); s.box(-2.5,2,-2.5,5,8,5,LEA); s.box(-2.9,3.6,-2.9,5.8,1.2,5.8,GOLD); s.box(-2.9,7.6,-2.9,5.8,1.2,5.8,GOLD); s.box(-3.4,12,-2,6.8,3.6,4,WD); s.sym(2,13.6,-1.8,3.4,11,3.6,WD,('z',-20,(2.6,14,0))); s.sym(5.2,22.6,-2.2,4,3,4.4,BRASS,('z',-20,(2.6,14,0)))
    z=pull; an=math.degrees(math.atan2(z,9.4)); L=math.hypot(z,8.4)
    s.box(-2,22.8,z-1.4,4,3.4,2,LEA); s.box(-1.7,22.9,z-3.6 if z else -1.7,3.4,3.4,3.4,DI)
    an=min(44,an); s.sym(1.4,23.6,-.6,7.6,1.4,1.2,Mat('#b5653a')) if not z else s.box(8.6-L,23.6,-.6,L,1.4,1.2,Mat('#b5653a'),('y',an,(8.6,24,0))).box(-8.6,23.6,-.6,L,1.4,1.2,Mat('#b5653a'),('y',-an,(-8.6,24,0)))
    s.item=False; return s
sling('sling_0',0); sling('sling_1',4); sling('sling_2',8)
s=It('hammer',disp=D(TOOL,gui=rs((22,215,-38),.84,(0,-1,0)),fp=rs((0,-90,-10),.56,(1.4,3.4,.6)),tp=rs((0,-90,10),.8,(0,4,.5)))); s.oy=-2
s.box(-1.7,0,-1.7,3.4,30,3.4,WD); s.box(-2.3,2,-2.3,4.6,10,4.6,LEA)
for y in(3,6,9): s.box(-2.7,y,-2.7,5.4,1,5.4,LE2)
s.box(-2.6,-1.4,-2.6,5.2,2,5.2,BRASS); s.box(-5,24,-5,10,10,10,PD); s.sym(5,23,-6,6,12,12,DI); s.sym(10.4,24,-5,2,10,10,PD); s.sym(4,22.6,-6.4,1.8,12.8,12.8,BRASS); s.sym(12,26,-3,1,6,6,IRON); s.box(-2.4,33.4,-2.4,4.8,2.4,4.8,BRASS); s.box(-1.8,27,-5.6,3.6,3.6,1,G('#ffd36a')); s.box(-1.8,27,4.6,3.6,3.6,1,G('#ffd36a'))
s=It('grenade'); s.oct(1,3,6.4,DI); s.oct(4,8,8.6,DI); s.oct(12,3,6.4,DI); s.oct(7,2,9.2,BRASS); s.oct(0,1.4,4,PD); s.oct(15,3,3.6,BRASS); s.oct(18,2,2.4,IRON); s.box(-1.2,17.4,-9,2.4,1.4,9,STEEL,('x',-20,(0,18,0))); s.box(-1.2,10,-10.4,2.4,5,1.4,STEEL)
s.box(2.4,18.4,-.6,3,1.2,1.2,STEEL); 
for x,y,w,h in((5,16,1.2,6),(9.8,16,1.2,6),(5,15,6,1.2),(5,21.4,6,1.2)): s.box(x,y,-.6,w,h,1.2,GOLD)
s.box(-1.6,5.4,-9.8,3.2,3.2,.8,G('#ff5a3a'))
SHF=rs((0,-2,0),.62,(-1.6,2.4,1.6)); 
def shield(name,block):
    d={'firstperson_righthand':rs((0,-14,4),.42,(1.2,3.2,1)) if not block else rs((0,-4,0),.46,(-4.2,5.6,1)),'thirdperson_righthand':rs((90,-90,0),.66,(2.6,.4,2.2)) if not block else rs((36,-30,0),.66,(-1,4.4,1)),
       'gui':rs((12,205,0),.86),'ground':rs((0,0,0),.4,(0,3,0)),'fixed':rs((0,180,0),.85),'head':rs((0,0,0),.8,(0,12,0))}
    for h in('first','third'): a=d[h+'person_righthand']; r=a['rotation']; d[h+'person_lefthand']={**a,'rotation':[r[0],-r[1],-r[2]]}
    s=It(name,disp=d); s.oy=0
    s.box(-10,8,-1.4,20,20,2.8,DI); s.box(-8,4,-1.38,16,4,2.76,DI); s.box(-5,1,-1.36,10,3,2.72,DI); s.box(-2,-.6,-1.34,4,1.8,2.68,DI)
    s.box(-11,27,-2,22,2.4,4,BRASS); s.sym(9.4,8,-2,1.8,19.4,4,BRASS); s.sym(7.4,3.4,-1.98,1.8,5,3.96,BRASS); s.sym(4.4,.4,-1.96,3.4,3.4,3.92,BRASS); s.box(-4.6,-1.2,-1.94,9.2,1.8,3.88,BRASS)
    s.box(-1.4,.6,-2.2,2.8,26.6,1.4,BRASS); s.box(-9.6,16,-2.2,19.2,2.8,1.4,BRASS); s.oct(-3.4,1.6,5,PD,ax='z',cy=17.4); s.oct(-4.6,1.4,3.4,BRASS,ax='z',cy=17.4); s.oct(-5.4,1.2,1.8,G('#6fe0ff'),ax='z',cy=17.4)
    s.sym(5.6,21.6,-2,1.8,1.8,.8,IRON); s.sym(5.6,10.6,-2,1.8,1.8,.8,IRON); s.sym(3,10,1.4,1.4,14,1,LEA); s.box(-3.4,14,1.4,6.8,1.8,3.4,LEA); s.sym(2.4,14,1.4,1.4,1.8,3,LEA); s.item=False
shield('diorite_shield_i',False); shield('diorite_shield_b',True)
s=It('pebble'); s.box(-6,3,-5,12,8,10,DI,('y',12,(0,0,0))); s.box(-4.6,1.6,-6,9,9,12,DI,('y',-14,(0,0,0))); s.box(-4,9.4,-3.6,8,3,7.4,DI,('y',20,(0,0,0))); s.box(4,4,-2,4,5,6,DI)
s=It('cannonball'); s.c(1,12,3,12,DI); s.c(4,17,3,17,DI); s.c(7,20,8,20,DI); s.c(15,17,3,17,DI); s.c(18,12,3,12,DI); s.oct(9.6,2.6,11,IRON)
s=It('magnet',disp=D(ITEM,gui=rs((16,205,0),.95),fp=rs((-62,8,0),.62,(.6,4.4,-1.2)),tp=rs((0,0,0),.6,(0,4.4,.6)))); MR=M('#e0342e'); MB=M('#2f6fe8')
s.box(-11,2,-3,8,5.6,6,MB); s.box(3,2,-3,8,5.6,6,MR); s.box(-3.4,1.4,-3.4,3.4,6,6.8,MB); s.box(0,1.4,-3.4,3.4,6,6.8,MR); s.box(-12.4,5,-3,6,14,6,MB); s.box(6.4,5,-3,6,14,6,MR); s.sym(6,18.6,-3.4,6.8,6,6.8,STEEL); s.sym(5.8,17.6,-3.6,7.2,1.4,7.2,BRASS); s.box(-1.2,.6,-3.8,2.4,7.4,7.6,BRASS)
s.sym(7.4,24.6,-1.6,3.4,.6,3.4,G('#9ff0ff')); s.box(-10.6,10,-3.5,2.4,5,.6,WHITE); s.box(8.2,10,-3.5,2.4,5,.6,WHITE)
s=It('moon_rock'); R1=Mat('#a9adb8','fur',1.2); s.box(-9,2,-8,18,13,16,R1,('y',10,(0,0,0))); s.box(-7,0,-6,14,18,13,R1,('y',-16,(0,0,0))); s.box(-4,16,-4,9,4,9,R1,('y',22,(0,0,0))); s.box(6,3,-4,6,8,9,R1)
for x,y,w in((-5,8,5),(3,4,3.6),(-7,3.4,2.6)): s.box(x,y,-10,w,w,2.4,Mat('#6d717e')); s.box(x+.7,y+.7,-10.3,w-1.4,w-1.4,1,Mat('#4b4f5c'))
s.box(2,17,-1,2.6,7,2.6,G('#bfe4ff'),('z',-16,(3,18,0))); s.box(-3,18,1,2,5,2,G('#bfe4ff'),('z',20,(-2,18,2)))
s=It('black_hole',disp=D(ITEM,gui=rs((28,205,12),.9))); PU=G('#b04cff'); s.oct(9,12,6,Mat('#07060d',contrast=.3)); s.oct(7.4,15,4.4,Mat('#07060d',contrast=.3))
for i,(R,c,a) in enumerate(((13,'#ff9a3a',230),(11.4,'#ff5ac8',220),(9.6,'#b04cff',220),(7.8,'#ffffff',235))): s.oct(14.6-i*.12,.8+i*.24,R,G(c,a))
for x,z in((14,0),(-14,2),(3,14),(-6,-13.4)): s.box(x-1,14.4,z-1,2,2,2,G('#ffe0a0'),('y',45,(x,15,z)))

# ===== stroje a díly vozidel: K=1, 1 jednotka = 1/16 bloku, předek = -z =====
ACA=Mat('#7d837f','metal',.8); WF=Mat('#8a5d34','wood')
def casing(s,inner,frame,y0=0,h=16,R=8,inset=.7,t=2):
    """skříň s vystouplým rámem jako v Create"""
    s.c(y0+inset,2*(R-inset),h-2*inset,2*(R-inset),inner)
    for x in(-R,R-t):
        for z in(-R,R-t): s.box(x,y0,z,t,h,t,frame)
    for y in(y0,y0+h-t):
        for q in(-R,R-t): s.box(-R+t,y,q,2*R-2*t,t,t,frame); s.box(q,y,-R+t,t,t,2*R-2*t,frame)
def blk(id,**k): s=It(id,K=1,disp=D(BLOCK,**k)); s.maxs=.64; s.block=True; return s
def vent(s,x,y,z,w,n=3,c=BLK):
    for i in range(n): s.box(x,y+i*1.6,z,w,.8,.5,c)
s=blk('assembler'); casing(s,M('#38506e',.9),M('#5f7fa8')); s.c(15,10,1.4,10,M('#2b3c55')); s.c(16.2,7,.5,7,G('#4fc6ff')); s.box(-1,16,3,2,6,2,ANDE); s.box(-1,21,-3,2,2,8,M('#ff9a2e')); s.box(-1.4,18,-4.4,2.8,3.4,2.8,IRON); s.box(-.5,16.8,-3.4,1,1.4,1,G('#ffd34a')); s.box(-5,4,-7.9,10,8,.8,M('#1d2a3e'),north=art(['..........','.cc.c.cc..','.c..c..c..','.cc.c.cc..','..........','.gggggg...','..........','..........'],{'c':'#4fc6ff','g':'#7dff4a'},0,0)); s.sym(7.2,5,-3,1,6,6,M('#ff9a2e'))
s=blk('boiler'); s.c(0,16,3,16,ANDE); s.oct(3,11,7.4,COP); s.oct(5,1.4,7.9,BRASS); s.oct(11,1.4,7.9,BRASS); s.oct(14,2,5.6,COP); s.oct(16,1.2,3,BRASS); s.oct(17.2,3,1.4,IRON); s.oct(-8.6,1.4,3.2,BRASS,ax='z',cy=8.6); s.oct(-8.9,1,2.4,WHITE,ax='z',cy=8.6); s.box(-.3,8.4,-9.3,.7,2.2,.5,RED,('z',-30,(0,8.6,0))); s.box(-4,.7,-8.4,8,2,.8,G('#ff8a1e')); s.sym(7,4,-1.2,1.6,8,2.4,COP); s.box(3,14,3,2.6,6,2.6,COP); s.box(2.6,19.4,2.6,3.4,1,3.4,BRASS)
s=blk('conveyor'); s.c(0,16,4,16,ANDE); s.c(4,14,8,14,Mat('#4b5058','metal',.8)); s.sym(6.4,4,-8,1.6,9,16,M('#6f7680')); s.sym(6.2,12.4,-8,2,1.4,16,M('#ffc02e'))
def belt(t,w,h,sd,k=0):
    """gumový pás s příčkami a žlutými šipkami; k = posun dopředu (k -z)"""
    if sd!='up': return t
    for y in range(h):
        q=(y+k)%8
        for x in range(w):
            if q%4==3: t[y,x,:3]*=.5
            if abs(abs(x-(w-1)/2)-.5-(q-1))<.6 and 1<=q<=4 or abs(abs(x-(w-1)/2)-.5-(q-2))<.6 and 2<=q<=4: put(t,x,y,'#ffd23a')
    return t
BELT=Mat('#34363f'); s.c(11.6,12.4,1.6,16,BELT,up=belt)
for z in(-8.2,6.8): s.box(-6.4,9.4,z,12.8,3,1.4,IRON)
s.sym(7.7,5.4,-1.6,.8,3.2,3.2,BRASS)
s=blk('crusher'); casing(s,Mat('#5b5e66','metal'),M('#8d939c')); s.c(14.4,11,1.7,11,BLK)
for x in(-3,3): 
    s.oct(-5.4,10.8,2.4,M('#a9b0bb'),ax='z',cx=x,cy=14.6)
    for z in(-4,-1,2): s.box(x-.7,16.2,z,1.4,1.6,1.4,M('#d9dee6')); s.box(x-2.9,14.4,z+1.2,5.8,1.4,1.4,M('#d9dee6'))
s.box(-5,3,-8,10,6,.9,M('#ffb52e')); s.box(-4,4,-8.3,8,4,.6,BLK); s.box(-3,1.4,-8.6,6,1.6,1.4,IRON); s.sym(7.4,5,-3,1.2,6,6,M('#ffb52e')); s.sym(8.4,7,-1,.7,2,2,IRON)
s=blk('launchpad'); s.c(0,16,10,16,M('#7a808c')); hz=lambda t,w,h,_:[put(t,x,y,'#ffc21f' if ((x+y)//2)%2 else '#1c1b24') for y in range(h) for x in range(w)]; s.c(10,15.4,2,15.4,Mat('#ffc21f',deco=hz)); s.c(12,16,1.6,16,M('#9aa1ae')); s.oct(13.6,.8,7,M('#3b404c')); s.oct(14.3,.5,5.4,G('#ff5a2e')); s.oct(14.5,.7,4.2,M('#3b404c')); s.oct(15,.6,1.6,G('#ffd34a'))
for x in(-7.6,5.6):
    for z in(-7.6,5.6): s.box(x,13.4,z,2,2.6,2,M('#ffc21f')); s.box(x+.5,16,z+.5,1,.8,1,G('#ff4a3a'))
s.box(-4,3,-8.4,8,4,.8,BLK); vent(s,-3.4,3.4,-8.8,6.8,2,M('#ffc21f')); s.sym(7.8,2,-5,.7,6,10,M('#5b616e'))
s=blk('mixer'); casing(s,M('#3f5f66',.9),M('#8d939c')); s.c(14.6,12,1.6,12,M('#2a3f46')); s.oct(15.6,.7,5,G('#46e0c8')); s.oct(16,4,1.1,IRON); s.box(-5,16.6,-.8,10,1,1.6,BRASS); s.box(-.8,16.6,-5,1.6,1,10,BRASS); s.sym(4,15.6,-.8,1.6,1.6,1.6,BRASS); s.oct(19.4,1.6,2.2,BRASS); s.oct(-8.4,1.4,4.4,BRASS,ax='z',cy=8); s.oct(-8.7,1,3.4,G('#46e0c8'),ax='z',cy=8); s.box(-.5,5,-9,1,6,.5,IRON); s.sym(7.4,4,-2,1,8,4,COP)
s=blk('press'); s.c(0,16,4,16,M('#6f7680')); s.c(4,10,1.4,10,M('#9aa1ae')); s.c(5.4,5,.5,5,G('#ff9a2e')); s.sym(5.6,4,-6.6,2,10,2,STEEL); s.sym(5.6,4,4.6,2,10,2,STEEL); s.c(13,16,3,16,M('#6f7680')); s.c(16,8,2.4,8,M('#4b5058')); s.oct(18.4,1,2.4,BRASS); s.oct(8.8,5.6,2.2,STEEL); s.c(7,9,2,9,M('#c23a2c')); s.box(-5,13.6,-8.4,10,1.8,.8,Mat('#ffc21f',deco=hz)); s.box(-3,1,-8.4,6,2,.8,BLK); s.sym(6.6,13.4,-8.5,1,1,.7,G('#7dff4a'))
s=blk('solar'); s.c(0,14,3,14,ANDE); s.c(3,3,5,3,IRON); s.oct(-3,6,1.8,BRASS,ax='x',cy=8.4)
cl=lambda t,w,h,sd:[t.__setitem__((y,x),np.append(hx('#8fb4ff') if x%4==0 or y%4==0 else t[y,x,:3]*(1.25 if (x%4==1 and y%4==1) else 1),255)) for y in range(h) for x in range(w)] if sd=='up' else None
r=('x',-22,(0,9,0)); s.box(-8,8.6,-7.6,16,1.2,15.2,M('#c9d0dc'),r); s.box(-7.2,9.7,-6.8,14.4,.6,13.6,Mat('#2446a8','metal',deco=cl),r); s.box(-5,.8,-7.4,10,1.4,.8,G('#ffd23a'))
s=blk('motor'); casing(s,ANDE,WF,h=13); s.c(13,14,1.6,14,BRASS); s.box(-5,2.6,-8.2,10,6.6,.9,BLK); s.box(-4.2,3.2,-8.5,8.4,3.6,.5,G('#ff8a1e')); 
for x in(-3.6,-1.2,1.2,3.6): s.box(x-.4,2.8,-8.9,.8,6,.6,IRON)
s.box(-5.4,9,-8.8,10.8,1.2,1.4,BRASS); s.box(1.6,14.4,1.6,4.4,6,4.4,COP); s.box(1,19.6,1,5.6,1.4,5.6,BRASS); s.oct(-6,8,1.6,STEEL,ax='z',cx=-3.4,cy=16); s.oct(-4.6,1.6,2.4,BRASS,ax='z',cx=-3.4,cy=16); s.oct(.6,1.6,2.4,BRASS,ax='z',cx=-3.4,cy=16); s.oct(7.6,1.2,4.6,BRASS,ax='x',cy=6.6); s.oct(8.8,1.4,1.4,STEEL,ax='x',cy=6.6); s.oct(-8.8,1.2,2.6,BRASS,ax='x',cy=6.6); s.oct(-9.1,.8,1.9,WHITE,ax='x',cy=6.6)
for y,z in((9,-.7),(2.8,-.7),(5.9,2.4),(5.9,-3.8)): s.box(8.5,y,z,.7,1.4,1.4,Mat('#c8322e'))
s.box(-5.9,16.6,-3,1,1,3.4,RED)
s=blk('battery'); s.c(0,16,2,16,M('#4b5058')); s.c(2,14,11,14,M('#2f4a7c',.9)); s.c(13,16,2,16,M('#4b5058')); s.sym(3,15,-1.8,3.6,2.4,3.6,BRASS); s.box(3.6,17.2,-1.2,2.4,.6,2.4,G('#ff4a3a')); s.box(-6,17.2,-1.2,2.4,.6,2.4,G('#4fa8ff')); s.box(-4.6,3.4,-7.6,9.2,8.4,1,BLK)
for i in range(4): s.box(-3.6,4.2+i*1.9,-7.9,7.2,1.3,.6,G('#6dff4a'))
s.sym(6.8,3.6,-4,.8,8,8,M('#ffc21f')); s.box(-1,3,6.8,2,9,.8,M('#ffc21f'))
for x in(-8.1,6.1):
    for z in(-8.1,6.1): s.box(x,1.6,z,2,12,2,IRON)
s=blk('wheel',gui=rs((22,235,0),.6)); T1=Mat('#26262d',contrast=.9); T2=Mat('#17171c',contrast=.8)
s.oct(-3.4,6.8,7.4,T1,ax='x',cy=8); s.oct(-3.9,7.8,6.2,T2,ax='x',cy=8)
for a in(0,45):
    r=('x',a,(0,8,0)) if a else None
    for y,z in((14.9,-1.4),(-.9,-1.4)): s.box(-3.2,y,z,6.4,1.8,2.8,T2,r)
    for z in(-8.3,6.5): s.box(-3.2,6.6,z,6.4,2.8,1.8,T2,r)
s.oct(-4.4,8.8,4.4,BRASS,ax='x',cy=8); s.oct(-4.7,9.4,2.9,M('#8a5d1c'),ax='x',cy=8); s.oct(-5.4,10.8,1.7,STEEL,ax='x',cy=8)
for y,z in((10.6,-.5),(4.4,-.5),(7.5,2.6),(7.5,-3.6)): s.box(-4.9,y,z,9.8,1,1,IRON)
s=blk('seat',gui=rs((24,215,0),.6)); CU=Mat('#c8322e',contrast=1.1); s.c(0,12,2,12,WF); s.c(2,8,3,8,IRON); s.c(5,14,1.6,14,WF); s.box(-6.4,6.6,-6.4,12.8,3,12,CU); s.box(-6.2,9,3.4,12.4,9.6,3,CU); s.box(-6.8,7,6.2,13.6,12.4,1.4,WF); s.box(-4,17.8,3.2,8,3.2,2.8,CU); s.sym(6.2,9,-5.4,1.8,3.6,1.6,IRON); s.sym(5.9,12.2,-6,2.4,1.4,9.6,LEA); s.box(-2.4,12,2.9,4.8,3,.7,Mat('#e25a4e')); s.sym(6,9.4,3.6,.9,1,1,GOLD)
s=blk('steer',gui=rs((26,215,0),.6)); casing(s,ANDE,WF,h=7); s.c(7,12,1.2,12,BRASS); s.box(-1.2,7.6,-.6,2.4,8,2.4,IRON,('x',-22,(0,8,0))); r=('x',-22,(0,8,0))
for x,y,w,h in((-5,18.6,10,1.6),(-5,12,10,1.6),(-6.4,13.2,1.6,5.8),(4.8,13.2,1.6,5.8)): s.box(x,y,-1.8,w,h,1.6,LEA,r)
s.box(-5,15.2,-1.6,10,1.4,1.2,BRASS,r); s.box(-1.6,14.4,-2.2,3.2,3,1.8,BRASS,r); s.box(-.8,15.2,-2.5,1.6,1.4,.6,G('#ff4a3a'),r); s.sym(3.4,8.2,-5,1.4,.8,1.4,G('#7dff4a')); s.box(-4,2.4,-8.2,8,3,.8,BLK); s.box(-3.2,3.2,-8.5,6.4,1.4,.5,G('#4fc6ff'))
CB=Mat('#2c2c34',contrast=.9)
def cable(name,arms):
    s=blk(name,gui=rs((26,215,0),.7)); s.maxs=.9; s.c(5,6,6,6,COP); s.c(5.6,6.6,4.8,4.8,BRASS); s.c(6.6,2.8,2.8,6.8,G('#ffb02e')); s.c(6.6,6.8,2.8,2.8,G('#ffb02e'))
    for a in arms:
        ax,sg=a
        def bx(l0,l1,q,mm):
            lo,hi=(l0,l1) if sg>0 else (-l1,-l0)
            if ax=='x': s.box(lo,8-q,-q,hi-lo,2*q,2*q,mm)
            elif ax=='z': s.box(-q,8-q,lo,2*q,2*q,hi-lo,mm)
            else: s.box(-q,8+lo,-q,2*q,hi-lo,2*q,mm)
        bx(3,7.8,1.9,CB); bx(4.4,5.2,2.2,COP); bx(6.8,8,2.8,COP)
    s.item=name=='cable_icon'; return s
cable('cable_core',[]); ARM={'n':('z',-1),'s':('z',1),'w':('x',-1),'e':('x',1),'u':('y',1),'d':('y',-1)}
cable('cable_icon',[ARM[k] for k in'nsew'])
for k,v in ARM.items():
    s=cable('cable_'+k,[v]); s.b=s.b[4:]
def rod(id,z0,z1):
    s=blk(id,gui=rs((26,235,0),.7)); s.maxs=.9; L=z1-z0
    s.oct(z0,L,1.7,M('#b9c1cb'),ax='z',cy=8); s.box(-.5,9.2,z0+.05,1,.9,L-.1,Mat('#c8322e')); s.box(-.5,5.9,z0+.05,1,.9,L-.1,Mat('#c8322e'))
    s.oct(z0+.02,1.2,2.5,BRASS,ax='z',cy=8); return s
s=rod('shaft',-8,8); s.oct(6.78,1.2,2.5,BRASS,ax='z',cy=8); s.oct(-1,2,2.7,IRON,ax='z',cy=8)
rod('shaft_half',-8,-3).item=False
s=blk('shaft_core'); s.item=False; s.c(4,8,8,8,WF)
for x in(-5,3.4):
    for z in(-5,3.4): s.box(x,3,z,1.6,10,1.6,ACA)
for y in(3,11.4):
    for q in(-5,3.4): s.box(-3.4,y,q,6.8,1.6,1.6,ACA); s.box(q,y,-3.4,1.6,1.6,6.8,ACA)
s.oct(3.7,8.6,2.4,BRASS); s.oct(-4.3,8.6,2.4,BRASS,ax='z',cy=8); s.oct(-4.3,8.6,2.4,BRASS,ax='x',cy=8)
s=blk('drill',gui=rs((24,215,0),.56)); casing(s,ANDE,WF); s.oct(-9.4,1.6,6.4,BRASS,ax='z',cy=8); s.oct(-10.4,1.2,5.4,IRON,ax='z',cy=8)
for i,(R,h) in enumerate(((5,2),(4.2,2),(3.3,2),(2.4,2),(1.5,2),(.7,1.4))):
    z=-12.4-i*1.9; s.oct(z,h,R,STEEL if i%2 else M('#dfe6ee'),ax='z',cy=8); s.box(-R*1.1,7.3,z+.3,R*2.2,1.4,1.2,M('#f4f8fc'),('z',(i*30)%46,(0,8,0)))
s.c(15.6,8,.9,8,BRASS); s.oct(16.4,1,2,G('#ff8a1e')); s.sym(7.6,5,-2.6,1,6,6,COP)
s=blk('propeller',gui=rs((12,215,0),.6)); s.oct(2,6,3,ANDE,ax='z',cy=8); s.oct(-1,3,2,STEEL,ax='z',cy=8); s.oct(-4,3.4,2.8,BRASS,ax='z',cy=8); s.oct(-5.6,1.8,1.8,RED,ax='z',cy=8); s.oct(-6.6,1.2,.9,RED,ax='z',cy=8)
for a,sg in((0,1),(0,-1)):
    s.box(-1.7,8+2,-3,3.4,9.6,1,WD) if sg>0 else s.box(-1.7,-3.6,-3,3.4,9.6,1,WD); s.box(-1.9,17,-3.1,3.8,3,1.2,Mat('#ffc21f')) if sg>0 else s.box(-1.9,-4,-3.1,3.8,3,1.2,Mat('#ffc21f'))
s.sym(2,6.3,-3,9.6,3.4,1,WD); s.sym(9,6.1,-3.1,3,3.8,1.2,Mat('#ffc21f'))
s=blk('wing',gui=rs((34,215,0),.56)); 
stp=lambda t,w,h,sd:[put(t,x,y,'#c8322e') for y in range(h) for x in range(w) if (x//4)%2==0] if sd in('up','down') else None
SA=Mat('#efe8d8','cloth',.7,deco=stp); s.box(-8,6.6,-7,16,1.8,13,SA); s.box(-8,6.2,-8.4,16,2.6,2,BRASS); s.box(-8,7,5.6,16,1,3,Mat('#c8322e')); 
for x in(-7,-.8,5.4): s.box(x,5.6,-7,1.6,1.4,13,WD)
s.box(-8,5.4,-2,16,1.4,1.6,WD); s.sym(7,8.3,-6,1,.8,1,IRON)
s=blk('rotor',gui=rs((26,215,0),.52)); s.c(0,12,2,12,WF); s.c(2,10,5,10,ANDE); s.oct(7,2,4.4,BRASS); s.oct(9,3,1.6,STEEL); s.oct(12,1.8,3,BRASS); s.oct(13.8,1,1.6,RED)
for ax in(0,1):
    f=(lambda x,y,z,w,h,d,m:s.box(x,y,z,w,h,d,m)) if ax==0 else (lambda x,y,z,w,h,d,m:s.box(z,y,x,d,h,w,m))
    for sg in(1,-1):
        g=lambda x,w:x if sg>0 else -x-w
        f(g(2.4,13.6),12.4+ax*.02,-1.5,13.6,.8,3,M('#3b404c')); f(g(16,4),12.4+ax*.02,-1.5,4,.8,3,Mat('#ffc21f')); f(g(2,4),12.2,-.7,4,1.2,1.4,IRON)
s.box(-3,3,-5.4,6,3,.8,BLK); s.box(-2.2,4,-5.7,4.4,1,.5,G('#7dff4a'))
s=blk('burner',gui=rs((24,215,0),.58)); s.c(0,14,2,14,ANDE); s.oct(2,5,5.4,COP); s.oct(4,1.2,5.9,BRASS); s.oct(7,1.8,4.4,IRON); s.oct(8.4,1,3.2,G('#ff8a1e')); s.oct(9,4,2.3,G('#ffb02e',220)); s.oct(12.6,3,1.5,G('#ffe58a',220)); s.oct(15.4,1.8,.7,G('#fff8d0',220)); s.sym(4.8,2,-1,2.6,7,2,COP); s.sym(3.4,8,-.8,4,1.4,1.6,COP); s.box(-2,2.6,-6.8,4,2.4,1.6,RED); s.box(-1,3.2,-7.3,2,1.2,.8,G('#7dff4a'))
s=blk('rocket_engine',gui=rs((16,215,0),.56)); s.c(13,16,3,16,W_); s.c(12,14,1.2,14,M('#d8362f')); s.oct(9,3.2,4,STEEL); s.oct(7.4,2,5,COP)
for i,(R,h) in enumerate(((4,1.8),(5,1.8),(6,1.8),(7,2))): s.oct(5.8-i*1.9,h,R,M('#4b505c',1.2) if i%2 else M('#5b616e',1.2))
s.oct(-.1,.6,5.6,G('#ff8a1e')); s.sym(5,7,-1,1.6,6,2,COP); s.box(-1,7,-6.6,2,6,1.6,COP); s.box(-1,7,5,2,6,1.6,COP); s.box(-3,13.6,-8.4,6,1.8,.7,Mat('#ffc21f',deco=hz))
s=blk('cockpit',gui=rs((22,215,0),.54)); s.c(0,16,3,16,W_); s.box(-8,3,-8,16,3,5,W_); s.sym(7,3,-3,1,3.4,11,W_); s.box(-7,3,6.6,14,14,1.4,W_); s.box(-7.98,1,-8.3,15.96,1,.6,M('#d8362f')); s.box(-6,6,-7,12,2.4,3.4,M('#3b404c')); s.box(-4.6,7,-3.9,9.2,1.6,.6,BLK); 
for i,x in enumerate((-4,-1.6,.8,3.2)): s.box(x,8.3,-6,1.2,.4,1.2,G(['#ff4a3a','#7dff4a','#4fc6ff','#ffd23a'][i]))
s.box(-3.6,3,-.4,7.2,2.6,6,CU); s.box(-3.6,5,4.4,7.2,8.6,2,CU); s.box(-.5,3,-2.6,1,4,1,IRON); s.box(-1.4,6.6,-2.9,2.8,1,1.4,RED)
CG=GLASS('#8fdcff',75); s.box(-7,6.6,-7.4,14,10,.6,CG,('x',-18,(0,6.6,-7.4))); s.sym(7,6.4,-4,.6,10.4,10.6,CG); s.box(-7,16.4,-4.2,14,.6,11,CG); s.sym(6.8,6.2,-4.4,1,11,1,BRASS); s.box(-7.6,16.6,-4.6,15.2,1,1,BRASS)
s=blk('cannon',gui=rs((22,215,0),.5)); casing(s,ANDE,WF,h=6); s.oct(6,1.6,5,BRASS); s.sym(3.6,7.6,-3,1.8,6.4,7,ANDE); s.sym(5.2,10,-.4,.9,2,2,GOLD); s.oct(-15,3,3.6,PD,ax='z',cy=11); s.oct(-15.6,1,3,BRASS,ax='z',cy=11); s.oct(-15.8,.6,2,BLK,ax='z',cy=11); s.oct(-12.4,12,3,DI,ax='z',cy=11); s.oct(-7,1.6,3.5,BRASS,ax='z',cy=11); s.oct(-.6,6,3.8,PD,ax='z',cy=11); s.oct(5.4,1.4,2.4,BRASS,ax='z',cy=11); s.oct(6.6,1.8,1.2,IRON,ax='z',cy=11); s.box(-.5,14.6,2.6,1,2,1,G('#ff8a1e'))
s=blk('machinegun',gui=rs((22,215,0),.5)); casing(s,ANDE,WF,h=6); s.oct(6,1.6,5,BRASS); s.box(-3,7.6,-2.4,6,7,8,M('#4b5058')); s.box(-2,14.4,-1.6,4,1,5,BRASS); s.oct(-3.4,1.4,3.4,BRASS,ax='z',cy=11); s.oct(-11,1.2,3.2,BRASS,ax='z',cy=11)
for x,y in((1.9,11),(-1.9,11),(0,12.9),(0,9.1)): s.oct(-14.4,11.4,.85,STEEL,ax='z',cx=x,cy=y); s.oct(-14.7,.5,.5,BLK,ax='z',cx=x,cy=y)
s.oct(3,4.4,3.4,DI,ax='x',cy=11,cz=1.4); s.oct(7.2,.6,2,BRASS,ax='x',cy=11,cz=1.4); s.sym(1.2,9.4,5.6,1.2,4,1.6,LEA); s.box(-.5,15.2,-2,1,1.4,.8,G('#ff4a3a')); s.box(-3.8,9,-1,.9,3,4,G('#ffb02e'))
s=blk('coupler',gui=rs((24,215,0),.6)); s.c(0,12,3,14,ANDE); s.c(3,8,2,10,WF); s.oct(-2,10,3.2,IRON,ax='z',cy=8); s.oct(-3,1.4,4.4,BRASS,ax='z',cy=8); s.oct(5.4,1.6,5,BRASS,ax='z',cy=8); s.oct(6.8,1.2,5.8,IRON,ax='z',cy=8)
s.box(-1.4,6.6,-6,2.8,2.8,4.4,STEEL); s.sym(1.2,6.6,-8,1.8,2.8,3.4,STEEL); s.box(-3,6.6,-8,1.8,2.8,1.4,STEEL); s.box(-.9,4.4,-7.4,1.8,8.4,1.8,RED); s.box(-1.5,12.6,-8,3,1.2,3,BRASS); s.sym(3.6,5,-1,1.4,6,5,COP); s.c(12.2,3,2.6,3,G('#ffb02e'))
s=blk('hull_plate'); s.c(0,16,16,16,M('#d9dfe8',.7)); 
for x in(-8.06,-.2,7.66):
    pass
def pan(t,w,h,_):
    for y in range(h):
        for x in range(w):
            if x in(0,w-1) or y in(0,h-1): t[y,x,:3]*=.72
            elif x in(1,) or y in(1,): t[y,x,:3]=np.minimum(255,t[y,x,:3]*1.06)
    for x in(2,w-3):
        for y in(2,h-3): put(t,x,y,'#7c8696')
    for x in range(4,w-4): put(t,x,h//2,'#b3bccb'); 
s.b=[]; s.c(0,16,16,16,M('#dde3ec',.6),north=pan,south=pan,east=pan,west=pan,up=pan,down=pan)
def split(id,f):
    src=next(q for q in REG if q.id==id)
    for nm,flag in((id+'_base',False),(id+'_top',True)):
        n=It(nm,K=1,disp=src.disp); n.block=True; n.item=False; n.maxs=.64; n.b=[b for b in src.b if f(b)==flag]; assert n.b,nm
split('drill',lambda b:b[2]<-10.6); split('propeller',lambda b:b[2]<-1.5); split('rotor',lambda b:b[1]>=11.9)
# ---------- pohyblivé díly strojů: položený stroj = <id>_base + díly, v ruce celý model ----------
PARTS=[]
def parts(id,spec):
    src=next(q for q in REG if q.id==id); used=set()
    def new(nm,bs):
        n=It(nm,K=1,disp=src.disp); n.block=True; n.item=False; n.maxs=.64; n.b=bs; assert bs,nm; PARTS.append(n); return n
    for nm,f,(px,py,pz) in spec:
        ix=[i for i,b in enumerate(src.b) if f(b)]; used|=set(ix)
        if nm: new(nm,[(b[0]-px,b[1]+8-py,b[2]-pz,*b[3:7],b[7] and (b[7][0],b[7][1],(b[7][2][0]-px,b[7][2][1]+8-py,b[7][2][2]-pz)),dict(b[8])) for b in (src.b[i] for i in ix)])
    new(id+'_base',[(*b[:8],dict(b[8])) for i,b in enumerate(src.b) if i not in used])
roll=lambda b:b[1]>=12 and -5.9<b[2] and b[3]<=5.8
parts('crusher',[('crusher_roll',lambda b:roll(b) and b[0]+b[3]/2<0,(-3,14.6,0)),(None,lambda b:roll(b) and b[0]+b[3]/2>0,(0,0,0))])
parts('press',[('press_head',lambda b:b[1]==7 or 8.7<b[1]<8.9,(0,8,0))])
parts('mixer',[('mixer_whisk',lambda b:b[1]>=15.99,(0,8,0))])
parts('motor',[('motor_wheel',lambda b:b[0]>=7.55,(0,6.6,0)),('motor_shaft',lambda b:b[1]>=13.4 and b[0]<0 and b[3]<7 and b[0]+b[3]<0,(-3.4,16,0))])
parts('boiler',[('boiler_lid',lambda b:b[1]>=15.95 and b[0]<2,(0,8,0))])
parts('assembler',[('assembler_arm',lambda b:b[1]>=15.95 and b[3]<=2.8,(0,8,4))])
def flick(i,b,sd,k,t):   # oheň mihotá, obrazovky a kontrolky pulzují
    if b[6].glow: t[...,:3]*=(1,.8,.93,.7,1.06,.86,.98,.75)[(k+i*3)%8]
    return t
def charge(i,b,sd,k,t):   # baterie: dílky se postupně rozsvěcí
    if b[6].glow and b[5]==.6 and b[3]==7.2: t[...,:3]*=1.05 if round((b[1]-4.2)/1.9)<=k//2 else .3
    return t
def glint(i,b,sd,k,t):   # solární panel: po skle přejíždí odlesk
    if sd=='up' and b[3]==14.4:
        for y in range(t.shape[0]):
            for x in range(t.shape[1]):
                if (x+y-k*2)%32<3: t[y,x,:3]=t[y,x,:3]*.45+140
    return t
ON={'conveyor':(4,lambda i,b,sd,k,t:belt(b[6].tex(t.shape[1],t.shape[0],sd).astype(float).copy(),t.shape[1],t.shape[0],sd,k*2) if b[6] is BELT and sd=='up' else t,1),
    'motor_base':(8,flick,2),'boiler_base':(8,flick,2),'mixer_base':(8,flick,3),'assembler_base':(8,flick,3),'press_base':(8,flick,3),'battery':(8,charge,4),'solar':(16,glint,3)}
if __name__=='__main__':
    for s in REG: s.write(items=getattr(s,'item',True))
    for id,(n,fx,ft) in ON.items(): next(q for q in REG if q.id==id).write(name=id+'_on',frames=n,fx=fx,ft=ft)
    for s in PARTS+[q for q in REG if q.id in('shaft_half','shaft_core')]: json.dump({'model':{'type':'minecraft:model','model':'squarestar:item/i3d/'+s.id}},open(f'{RP}/items/{s.id}.json','w'))
    j=lambda m:{'type':'minecraft:model','model':'squarestar:item/i3d/'+m}
    json.dump({'model':{'type':'minecraft:condition','property':'minecraft:using_item','on_false':j('sling_0'),'on_true':{'type':'minecraft:range_dispatch','property':'minecraft:use_duration','scale':.05,'fallback':j('sling_0'),'entries':[{'threshold':.25,'model':j('sling_1')},{'threshold':.8,'model':j('sling_2')}]}}},open(f'{RP}/items/sling.json','w'))
    json.dump({'model':{'type':'minecraft:condition','property':'minecraft:using_item','on_false':j('diorite_shield_i'),'on_true':j('diorite_shield_b')}},open(f'{RP}/items/diorite_shield.json','w'))
    json.dump({'model':{'type':'minecraft:model','model':'squarestar:item/i3d/cable_icon'}},open(f'{RP}/items/cable.json','w'))
    json.dump({'model':{'type':'minecraft:composite','models':[j('cable_core')]+[{'type':'minecraft:condition','property':'minecraft:custom_model_data','index':i,'on_true':j('cable_'+k),'on_false':{'type':'minecraft:empty'}} for i,k in enumerate('nsweud')]}},open(f'{RP}/items/cable_live.json','w'))
    os.path.exists(f'{RP}/items/cable_icon.json') and os.remove(f'{RP}/items/cable_icon.json')
    for n in('drill','propeller','rotor'):
        for q in('_base','_top'): json.dump({'model':{'type':'minecraft:model','model':f'squarestar:item/i3d/{n}{q}'}},open(f'{RP}/items/{n}{q}.json','w'))
    import shutil; shutil.copy(f'{RP}/textures/item/i3d/hull_plate.png',f'{RP}/textures/block/hull_plate.png')
    q=json.load(open(f'{RP}/models/item/i3d/hull_plate.json')); q['textures']={'t':'squarestar:block/hull_plate','particle':'squarestar:block/hull_plate'}
    json.dump(q,open(f'{RP}/models/block/hull.json','w')); json.dump({'model':{'type':'minecraft:model','model':'squarestar:block/hull'}},open(f'{RP}/items/hull_plate.json','w'))
    from view2 import sheet,fpsheet
    ids=[s.id for s in REG if getattr(s,'item',True) and s.id!='cable_icon' and not getattr(s,'block',0)]+['sling','diorite_shield']; bl=[s.id for s in REG if getattr(s,'block',0) and getattr(s,'item',True) and s.id!='cable_icon']+['cable']; print(len(ids),len(bl))
    sheet(ids,'/tmp/npc3d/items_new.png',cols=10,S=130); sheet(bl,'/tmp/npc3d/blocks_new.png',cols=6,S=215)
    fpsheet(['diorite_shield','diorite_shield:1','sling','sling:2','hammer','grenade','magnet','wrench','saber_blue','rocket','fuel_cell','backpack','titan_ingot','globe','music','oxygen_helmet'],'/tmp/npc3d/fp_new.png')
