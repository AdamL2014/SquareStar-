"""Dinosauři: kosti jako u zoo.py, ale vlastní textura ve stylu Minecraftu (1 px = 1/16 bloku). python3 dino.py [nahled.png]
Prostor modelu: x vpravo, y nahoru od země, čelo -z. Výstup: modely zoo_d_*, dino.txt pro Rig.java"""
import sys,json,os,math,random; sys.path.insert(0,'/tmp/npc3d')
from lib import *
D={}
def cl(v): return max(0,min(255,v))
class Skin:
    """kůže: hřbet, břicho, pruhy; barva podle místa na těle, aby vzor plynule pokračoval přes díly"""
    def __init__(s,back,belly,mark,lo,hi,kind='pruhy',step=6): s.a,s.b,s.m=hx(back),hx(belly),hx(mark); s.lo,s.hi,s.kind,s.step=lo,hi,kind,step
    def leg(s): q=Skin('#000','#000','#000',-99,199,'nic') if 0 else object.__new__(Skin); q.a,q.b,q.m=s.a*.93,s.a*.8+s.b*.2,s.m; q.lo,q.hi,q.kind,q.step=-1e3,1e3,'nic',1; return q
    def at(s,x,y,z,side):
        r=random.Random((int(x*2)*73856093)^(int(y*2)*19349663)^(int(z*2)*83492791)^len(side)); k=(y-s.lo)/(s.hi-s.lo); c=s.b if k<.28+.10*r.random() and side!='up' or side=='down' else s.a
        if c is s.a and k>.5:
            if s.kind=='pruhy' and (z+abs(x)*.5+math.sin(y*.7)*1.2)%s.step<s.step*.36: c=s.m
            if s.kind=='skvrny' and random.Random(int(z//3)*31+int(y//3)*17+int(x//3)*7).random()<.30: c=s.m
        l={'up':1.10,'down':.72,'north':1.0,'south':.92}.get(side,.98); l*=1+(r.random()-.5)*.17
        if r.random()<.10: l*=.9
        return [cl(v*l) for v in c]
class Flat:
    def __init__(s,c,glow=0,var=.10): s.c=hx(c); s.glow=glow; s.var=var
    def at(s,x,y,z,side): r=random.Random((int(x*2)*73856093)^(int(y*2)*19349663)^(int(z*2)*83492791)); l={'up':1.08,'down':.75}.get(side,1)*(1+(r.random()-.5)*s.var); return [cl(v*l) for v in s.c]
class Sp:
    def __init__(s,n): s.n=n; s.b=[]; D[n]=s
    def bone(s,n,par,piv,*boxes): s.b.append([n,par,piv,list(boxes)]); return s
    def both(s,n,par,piv,*boxes):   # pravá + zrcadlová levá
        if n[:3] in('leg','shi','foo'): boxes=[dict(b,m=b['m'].leg() if isinstance(b['m'],Skin) and b['m'].kind!='nic' else b['m']) for b in boxes]
        s.bone(n+'R',par.replace('*','R'),piv,*boxes); s.bone(n+'L',par.replace('*','L'),(-piv[0],piv[1],piv[2]),*[dict(b,b=(-b['b'][3],b['b'][1],b['b'][2],-b['b'][0],b['b'][4],b['b'][5]),rot=None if not b['rot'] else (b['rot'][0],b['rot'][1] if b['rot'][0]=='x' else -b['rot'][1],(-b['rot'][2][0],)+tuple(b['rot'][2][1:]))) for b in boxes])
def X(x0,y0,z0,x1,y1,z1,m,rot=None,paint=None): return dict(b=(x0,y0,z0,x1,y1,z1),m=m,rot=rot,paint=paint)
TOOTH,CLAW,MOUTH=Flat('#f2ecd8'),Flat('#3a3430'),Flat('#9a3a3a')
def eye(col,pupil='#16120e',row=1,cx=2):   # oko na bocích hlavy: 2×2 px
    def f(t,w,h,side):
        if side not in('east','west'): return
        x=cx if side=='west' else w-cx-2   # blízko čela
        for i in(0,1):
            for j in(0,1): t[row+j,x+i,:3]=hx(col)
        t[row+(0),x+(0 if side=='west' else 1),:3]=hx(pupil); t[row+1,x+(0 if side=='west' else 1),:3]=hx(pupil)
        t[row-1,x-1:x+3,:3]*=.6
    return f
# --- raptor ---
def raptor(n,back,belly,mark,crest):
    s=Sp(n); K=Skin(back,belly,mark,9,30,'pruhy',5); F=Flat(crest)
    s.bone('body','',(0,18,0),X(-4,14,-9,4,23,9,K),X(-3.4,12.6,-7,3.4,14,6,K),X(-1,23,-7,1,24,8,F))
    s.bone('neck','body',(0,20,-7),X(-2.5,17,-12,2.5,28,-6.5,K)); s.bone('head','neck',(0,27,-10),X(-3,25,-16,3,31,-9,K,None,eye('#ffd23a',row=2,cx=2)),X(-2.5,25,-22,2.5,29,-16,K),X(-2,24.3,-21.5,2,25,-16,TOOTH),X(-.6,30,-13,.6,34,-7,F),X(-.6,28,-7.5,.6,32,-4,F))
    s.bone('jaw','head',(0,25,-13),X(-2.4,22.8,-21,2.4,24.4,-11,K),X(-2,24.4,-20.6,2,24.7,-13,MOUTH))
    s.bone('tail1','body',(0,19,8),X(-3,16,8,3,22.5,20,K)); s.bone('tail2','tail1',(0,19.5,19),X(-2,17.4,19,2,21.6,32,K)); s.bone('tail3','tail2',(0,19.6,31),X(-1.2,18.6,31,1.2,20.8,44,K),X(-.4,19,38,.4,23,47,F),X(-3,19.6,40,3,20,47,F))
    s.both('leg','',(4,17.5,2),X(2.6,8.5,-2,6.6,19.5,5.6,K)); s.both('shin','leg*',(4.6,10,3.6),X(3.1,3.4,3,6.1,11,6.4,K)); s.both('foot','shin*',(4.6,4,5),X(3.6,0,4,5.6,5,6,K),X(2.9,0,-1.6,6.3,1.6,5,K),X(3,0,-3,4,1.2,-1.6,CLAW),X(5.2,0,-3,6.2,1.2,-1.6,CLAW),X(2.4,1.2,-1,3.2,4,.4,CLAW))
    s.both('arm','body',(4,16.6,-6.4),X(3.4,10.6,-8,5.4,17.4,-5.4,K),X(3.4,10,-12,5.4,12,-6.4,K),X(3.6,9.6,-13.6,4.2,11,-12,CLAW),X(4.6,9.6,-13.6,5.2,11,-12,CLAW))
raptor('d_raptor','#4f7a3a','#d8c89a','#243a1e','#d8562a'); raptor('d_raptor_modry','#3f5f8a','#c8d4dc','#1b2a4a','#38c8d8')
# --- T-Rex ---
s=Sp('d_trex'); K=Skin('#7a5230','#cfa878','#46291a',26,60,'pruhy',9); RED=Skin('#7a4a2c','#c89a6a','#a83a22',46,62,'pruhy',7)
s.bone('body','',(0,38,0),X(-9,30,-18,9,48,16,K),X(-8,27.6,-14,8,30,12,K),*[X(-1,48,z,1,50,z+3,Flat('#46291a')) for z in(-14,-8,-2,4,10)])
s.bone('neck','body',(0,43,-15),X(-6.5,38,-26,6.5,56,-13,K)); s.bone('head','neck',(0,54,-22),X(-7,51,-34,7,63,-19,RED,None,eye('#ffb01f',row=3,cx=4)),X(-6,51,-45,6,60,-34,RED),X(-7.4,61,-32,-4,64.4,-26,Flat('#46291a')),X(4,61,-32,7.4,64.4,-26,Flat('#46291a')),X(-4,59.4,-44.4,-2,60.4,-42,CLAW),X(2,59.4,-44.4,4,60.4,-42,CLAW),*[X(q,48.6,z,q+1.4,51,z+1.6,TOOTH) for q in(-5.8,4.4) for z in(-44,-40.6,-37.2,-33.8)],*[X(q,48.6,-44.8,q+1.4,51,-43.4,TOOTH) for q in(-3,1.6)])
s.bone('jaw','head',(0,50,-22),X(-6,45,-43,6,48.6,-21,RED),X(-5,48.6,-42,5,49,-24,MOUTH),*[X(q,48.6,z,q+1.2,50.6,z+1.4,TOOTH) for q in(-5.4,4.2) for z in(-41,-37.6,-34)])
s.bone('tail1','body',(0,42,14),X(-7,33,14,7,47,34,K)); s.bone('tail2','tail1',(0,41.4,33),X(-4.6,36.4,33,4.6,45.6,53,K)); s.bone('tail3','tail2',(0,41.4,52),X(-2.6,39,52,2.6,44,74,K))
s.both('leg','',(9,38,2),X(5.6,20,-6,14,42,10,K)); s.both('shin','leg*',(10,23,5),X(7,9,3,13,24,11,K)); s.both('foot','shin*',(10,10,8),X(7.6,0,5,12.4,11,10,K),X(6,0,-6,14,3.6,8,K),*[X(q,0,-9,q+2,2.4,-6,CLAW) for q in(6.2,9,11.8)])
s.both('arm','body',(8.4,36,-15),X(7,28,-18.4,10,37,-14.6,K),X(7.2,27,-23,9.8,30,-17,K),X(7.2,26,-25,8.2,29,-23,CLAW),X(8.8,26,-25,9.8,29,-23,CLAW))
# --- triceratops ---
s=Sp('d_trike'); K=Skin('#6d7a5a','#b8ae8c','#4c5842',8,30,'skvrny'); FR=Skin('#8a6a4a','#b8ae8c','#c8562e',20,38,'skvrny')
def frill(t,w,h,side):
    if side not in('north','south'): return
    for x in range(w):
        for y in range(h):
            if y<2 and x%4<2: t[y,x,:3]=hx('#e6d8b0')
            elif 3<y<h-6 and (x-w//2)**2/40+(y-8)**2/16<1.6 and abs(x-w//2)>3: t[y,x,:3]=hx('#c8562e') if (x+y)%3 else hx('#e08a3a')
s.bone('body','',(0,20,0),X(-10,12,-16,10,30,18,K),X(-8,30,-10,8,32,12,K))
HORN=Flat('#eadfbe'); s.bone('head','body',(0,22,-15),X(-7,13,-30,7,26,-14,K,None,eye('#f0a830',row=4,cx=6)),X(-13,20,-17,13,40,-14,FR,None,frill),X(-5,14,-36,5,23,-30,K),X(-3,12,-39,3,20,-36,Flat('#4a4238')),X(-1.4,23,-35,1.4,28,-32,HORN),*[X(q,25,-27,q+3,29,-24,HORN,('x',-35,(0,26,-25))) for q in(-6.6,3.6)],*[X(q+.5,29,-26.5,q+2.5,40,-24.5,HORN,('x',-35,(0,26,-25))) for q in(-6.6,3.6)])
s.bone('jaw','head',(0,14,-18),X(-4.6,10.4,-35,4.6,13.4,-18,K)); s.bone('tail1','body',(0,22,17),X(-6,14.6,17,6,27,30,K)); s.bone('tail2','tail1',(0,21,29),X(-3.4,15.6,29,3.4,23,43,K))
for q,z in(('F',-10),('B',11)): s.both('leg'+q,'',(7,15,z),X(3.8,6.6,z-4,10.4,16.5,z+4,K)); s.both('shin'+q,'leg'+q+'*',(7,7,z),X(4.1,0,z-3.6,10.1,7.4,z+3.6,K),*[X(x,0,z-4.4,x+1.6,1.8,z-3.6,TOOTH) for x in(4.4,6.4,8.2)])
# --- brachiosaurus ---
s=Sp('d_brachio'); K=Skin('#5f7f86','#b9c6b6','#48636c',40,84,'skvrny'); KN=Skin('#5f7f86','#a9bab0','#48636c',60,150,'pruhy',11)
s.bone('body','',(0,62,0),X(-16,44,-24,16,80,24,K),X(-13,80,-18,13,84,18,K)); s.bone('neck1','body',(0,74,-20),X(-9,66,-34,9,98,-18,K)); s.bone('neck2','neck1',(0,96,-27),X(-6.4,94,-35,6.4,120,-22,KN)); s.bone('neck3','neck2',(0,118,-29),X(-5,116,-35,5,142,-25,KN))
s.bone('head','neck3',(0,141,-31),X(-5.4,140,-44,5.4,151,-28,KN,None,eye('#2a2018','#0c0906',row=4,cx=9)),X(-4.4,140,-53,4.4,147,-44,KN),X(-2.4,151,-42,2.4,155,-33,KN)); s.bone('jaw','head',(0,140.6,-36),X(-4.2,137.6,-52,4.2,140,-34,KN))
s.bone('tail1','body',(0,66,23),X(-10,50,23,10,74,45,K)); s.bone('tail2','tail1',(0,63,44),X(-6,54,44,6,69,67,K)); s.bone('tail3','tail2',(0,62,66),X(-3,58,66,3,65,89,K))
for q,z in(('F',-15),('B',15)): s.both('leg'+q,'',(10,48,z),X(4.4,24,z-6.5,16.4,52,z+6.5,K)); s.both('shin'+q,'leg'+q+'*',(10.4,23.8,z),X(5,0,z-6,15.8,25.6,z+6,K),*[X(x,0,z-7,x+2.4,3,z-6,TOOTH) for x in(5.8,9.2,12.6)])
# --- pteranodon ---
s=Sp('d_ptero'); K=Skin('#8a5a3a','#d8b890','#5a3622',4,16,'pruhy',6); ME=Skin('#b8784a','#c88a58','#8a4e2e',0,14,'pruhy',7); CR=Flat('#d8432e')
s.bone('body','',(0,9,0),X(-4,5,-10,4,13,10,K)); s.bone('head','body',(0,11,-9),X(-3,8.4,-17,3,14.4,-8,K,None,eye('#ffd23a',row=1,cx=3)),X(-1.6,9.6,-33,1.6,12.4,-17,Flat('#d8a04a')),X(-.8,13.6,-15,.8,18,3,CR)); s.bone('jaw','head',(0,9.4,-14),X(-1.4,7.6,-31,1.4,9.2,-13,Flat('#c08a3a')))
s.both('wing','body',(4,11.4,-5),X(4,10.4,-7,26,12.6,-4.6,K),X(4,11.2,-4.6,26,11.6,11,ME)); s.both('hand','wing*',(26,11.4,-5),X(26,10.7,-6.6,48,12.3,-4.8,K),X(26,11.2,-4.8,48,11.6,5,ME),X(25,10.4,-9,26.4,11.6,-7,CLAW))
s.both('leg','body',(2.4,6,8),X(1.4,3.6,8,3.4,6,18,K),X(1,3.6,18,3.8,5,21,CLAW)); s.bone('tail1','body',(0,9,9),X(-2,7,9,2,11,15,K))
# ---------- zápis ----------
SD=('north','south','west','east','up','down'); ATL={}; RPT=RP+'/textures/item/dino'; os.makedirs(RPT,exist_ok=True); os.makedirs(RP+'/models/item/zoo',exist_ok=True)
def face(b,sd):
    x0,y0,z0,x1,y1,z1=b['b']; w,h,d=[max(1,int(round(v))) for v in(x1-x0,y1-y0,z1-z0)]; W,H={'north':(w,h),'south':(w,h),'west':(d,h),'east':(d,h),'up':(w,d),'down':(w,d)}[sd]; t=np.zeros((H,W,4)); t[...,3]=255
    for v in range(H):
        for u in range(W):
            a,c=(u+.5)/W,(v+.5)/H
            p={'north':(x1-a*(x1-x0),y1-c*(y1-y0),z0),'south':(x0+a*(x1-x0),y1-c*(y1-y0),z1),'west':(x0,y1-c*(y1-y0),z0+a*(z1-z0)),'east':(x1,y1-c*(y1-y0),z1-a*(z1-z0)),'up':(x0+a*(x1-x0),y1,z0+c*(z1-z0)),'down':(x0+a*(x1-x0),y0,z1-c*(z1-z0))}[sd]
            t[v,u,:3]=b['m'].at(*p,sd)
    if b['paint']: b['paint'](t,W,H,sd)
    return np.clip(t,0,255).astype(np.uint8)
MD={}
def build():
    lines=[]
    for n,s in D.items():
        tl=[(i,j,sd,face(b,sd)) for i,q in enumerate(s.b) for j,b in enumerate(q[3]) for sd in SD]; order=sorted(range(len(tl)),key=lambda k:-tl[k][3].shape[0]); area=sum(t[3].shape[0]*t[3].shape[1] for t in tl); W=64
        while W*W<area*1.15: W*=2
        x=y=rh=0; pos={}; seen={}
        for k in order:
            a=tl[k][3]; h,w=a.shape[:2]; key=(w,h,a.tobytes())
            if key in seen: pos[k]=seen[key]; continue
            if x+w>W: x=0; y+=rh; rh=0
            pos[k]=seen[key]=(x,y); x+=w; rh=max(rh,h)
        H=16
        while H<y+rh: H*=2
        img=np.zeros((H,W,4),np.uint8)
        for k,(px,py) in pos.items(): a=tl[k][3]; img[py:py+a.shape[0],px:px+a.shape[1]]=a
        Image.fromarray(img,'RGBA').save(f'{RPT}/{n}.png'); ATL[n]=img; uv={}
        for k,(px,py) in pos.items(): i,j,sd,a=tl[k]; uv[(i,j,sd)]=[round(v,5) for v in(px*16/W,py*16/H,(px+a.shape[1])*16/W,(py+a.shape[0])*16/H)]
        for i,(bn,par,pv,bx) in enumerate(s.b):
            els=[]
            for j,b in enumerate(bx):
                f=[round(b['b'][k]-pv[k]+8,3) for k in range(3)]; t=[round(b['b'][k+3]-pv[k]+8,3) for k in range(3)]
                for v in f+t: assert -16<=v<=32,(n,bn,j,f,t)
                e={'from':f,'to':t,'faces':{sd:{'uv':uv[(i,j,sd)],'texture':'#t','tintindex':0} for sd in SD}}
                if b['rot']: e['rotation']={'axis':b['rot'][0],'angle':b['rot'][1],'origin':[round(b['rot'][2][k]-pv[k]+8,3) for k in range(3)]}
                els.append(e)
            nm=f'{n}_{bn.lower()}'; MD[nm]=els; tx=f'squarestar:item/dino/{n}'
            json.dump({'textures':{'t':tx,'particle':tx},'elements':els},open(f'{RP}/models/item/zoo/{nm}.json','w')); json.dump({'model':{'type':'minecraft:model','model':f'squarestar:item/zoo/{nm}','tints':[{'type':'minecraft:custom_model_data','index':0,'default':16777215}]}},open(f'{RP}/items/zoo_{nm}.json','w'))
            lines.append(f"{n} {bn} {par or '-'} {pv[0]} {pv[1]} {pv[2]} 1")
    open('/home/claude/squarestar-/src/main/resources/dino.txt','w').write('\n'.join(lines)+'\n'); print(len(D),'druhů',len(lines),'kostí')
def qm(x,y,z,w): return np.array([[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],[2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],[2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]])
def draw(view,n,pose,center,only=None):
    for p in pose:
        M=qm(*p[4:8]); T=np.array(p[1:4]); Sc=np.array(p[8:11])
        for e in MD[f'{n}_{p[0].lower()}']:
            f,t=(np.array(e['from'])-8)*Sc,(np.array(e['to'])-8)*Sc; ER=np.eye(3); O=np.zeros(3); q=e.get('rotation')
            if q: ER=rotm(q['axis'],math.radians(q['angle'])); O=np.array(q['origin'])-8
            x0,y0,z0=f; x1,y1,z1=t; Q={'north':((x1,y1,z0),(x0-x1,0,0),(0,y0-y1,0),(0,0,-1)),'south':((x0,y1,z1),(x1-x0,0,0),(0,y0-y1,0),(0,0,1)),'west':((x0,y1,z0),(0,0,z1-z0),(0,y0-y1,0),(-1,0,0)),'east':((x1,y1,z1),(0,0,z0-z1),(0,y0-y1,0),(1,0,0)),'up':((x0,y1,z0),(x1-x0,0,0),(0,0,z1-z0),(0,1,0)),'down':((x0,y0,z1),(x1-x0,0,0),(0,0,z0-z1),(0,-1,0))}
            for sd,(o,u,v,nn) in Q.items():
                a=e['faces'][sd]['uv']; I=ATL[n]; H,W=I.shape[:2]; tt=I[int(round(a[1]*H/16)):int(round(a[3]*H/16)),int(round(a[0]*W/16)):int(round(a[2]*W/16))]
                N=M@ER@np.array(nn,float); br=.58+.30*max(0,N@np.array([-.35,.85,-.45]))+.17*max(0,N@np.array([.6,.2,-.75]))+.05
                view.quad(M@(ER@(np.array(o,float)-O)+O)+T,M@ER@np.array(u,float),M@ER@np.array(v,float),N,tt,min(1.08,br),center)
def rest(n): return [[b[0],*b[2],0,0,0,1,1,1,1] for b in D[n].b]
def shot(n,pose,f,S,yaw,H=420,W=560,cy=380,pitch=12):
    a,b=(lambda v:(draw(v,n,pose,(W/2,cy)),np.array(v.image().convert('RGB'),float))[1])(View(W,H,S,yaw=yaw,pitch=pitch,bg=((0,)*3,(0,)*3))),(lambda v:(draw(v,n,pose,(W/2,cy)),np.array(v.image().convert('RGB'),float))[1])(View(W,H,S,yaw=yaw,pitch=pitch,bg=((255,)*3,(255,)*3)))
    al=1-(b-a).mean(2)/255; c=np.where(al[...,None]>.01,a/np.maximum(al,.01)[...,None],0); m=Image.fromarray(np.clip(np.dstack([c,al*255]),0,255).astype(np.uint8),'RGBA'); m.crop(m.getbbox()).save(f)
if __name__=='__main__':
    build()
    if len(sys.argv)>2 and sys.argv[1]=='karty':
        P=json.load(open(sys.argv[2])); O='/home/claude/squarestar-/tools/web/app/'; shot('d_trex',P['d_trex/fuse/8'],O+'pravek.png',4.4,42); shot('d_ptero',P['d_ptero/walk/4'],O+'rekordy.png',5.4,32,cy=230); shot('d_trike',P['d_trike/idle/0'],O+'krmeni.png',6,38); sys.exit()
    if len(sys.argv)>2:   # póza ze hry: python3 dino.py <náhled> <pozy.json>
        P=json.load(open(sys.argv[2])); acts=('walk','run','atk','fuse','idle'); sp=(('d_raptor',4.4),('d_trex',2.6),('d_trike',3.6),('d_brachio',1.45),('d_ptero',3)); o=Image.new('RGB',(8*230,len(sp)*250))
        for j,(n,S) in enumerate(sp):
            for i,(a,f) in enumerate((('walk',0),('walk',4),('walk',8),('walk',12),('atk',5),('atk',9),('fuse',8),('death',15))):
                V=View(230,250,S,yaw=62,pitch=10,bg=((110,140,170),(120,160,110))); draw(V,n,P[f'{n}/{a}/{f}'],(115,222 if n!='d_ptero' else 140)); o.paste(V.image(),(i*230,j*250))
        o.save(sys.argv[1])
    elif len(sys.argv)>1:
        o=Image.new('RGB',(1500,900),(120,150,120))
        for i,(n,S,yaw) in enumerate((('d_raptor',7,35),('d_raptor_modry',7,-140),('d_trex',4.2,35),('d_trike',5.5,35),('d_brachio',2.6,40),('d_ptero',4.6,30))):
            V=View(500,450,S,yaw=yaw,pitch=14,bg=((110,140,170),(120,160,110))); draw(V,n,rest(n),(250,390 if n!='d_ptero' else 250)); o.paste(V.image(),(i%3*500,i//3*450))
        o.save(sys.argv[1])
