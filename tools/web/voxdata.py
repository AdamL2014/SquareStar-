"""Vyrobí web/src/js/voxdata.js: 3D modely ze serverového resource packu (stroje, NPC s pózami, předměty) v malém binárním formátu + jeden atlas textur.
Spuštění: python3 tools/web/voxdata.py   (čte /tmp/rpnew a /tmp/npc3d jako ostatní nástroje)"""
import sys,os,json,math,base64,struct,subprocess,random
sys.path.insert(0,'/tmp/npc3d')
import numpy as np
from PIL import Image
import lib
from lib import *
PACK='/tmp/rpnew/assets/squarestar'; OUT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../web/src/js/voxdata.js')
TMP='/tmp/webm/assets'
def G(c): return Mat(c,'glow',glow=1)
# ---------- vlastní díly strojovny (ve hře jsou z bloků/displejů, tady jako modely) ----------
WD=Mat('#7a4f2c','wood'); WD2=Mat('#5d3a22','wood'); AND=Mat('#8d928c','plain',.7); AND2=Mat('#6d726f','plain',.7); BR=Mat('#d9a441','metal',1.1); CU=Mat('#c26a41','metal',1.1); IR=Mat('#7b818b','metal',1.1); DKM=Mat('#2d2f38','metal'); BELT=Mat('#23242b','cloth')
C=[]
def new(i): c=Char(i); c.el=c.kn=None; c.pv['b']=(0,0,0); C.append(c); return c
def gear(i,R,teeth,tm,hub,th=5,tl=4):
    c=new(i); step=360/teeth
    for k in range(teeth):
        a=k*step; q=round(a/90)%4; r=a-round(a/90)*90; rot=('z',r,(0,0,0)) if abs(r)>1e-6 else None; w=3.4
        x,y,W,H=[(-w/2,R-2,w,tl+2),(-R-tl,-w/2,tl+2,w),(-w/2,-R-tl,w,tl+2),(R-2,-w/2,tl+2,w)][q]; c.box('b',x,y,-th/2,W,H,th,tm,rot)
    n=8; s=2*R*math.tan(math.pi/n)
    for k in range(n):   # věnec
        a=k*45; q=round(a/90)%4 if a%90==0 else (a//90)%4; r=a-q*90; r=r if r<=45 else r-90; rot=('z',r,(0,0,0)) if r else None; t=R*.3
        x,y,W,H=[(-s/2,R-t,s,t),(-R,-s/2,t,s),(-s/2,-R,s,t),(R-t,-s/2,t,s)][q]; c.box('b',x,y,-th/2+.3+(k%2)*.05,W,H,th-.6-(k%2)*.1,WD,rot)
    for r in(0,45): c.box('b',-R*.85,-1.6,-1.3,R*1.7,3.2,2.6,WD2,('z',r,(0,0,0)) if r else None); c.box('b',-1.6,-R*.85,-1.25,3.2,R*1.7,2.5,WD2,('z',r,(0,0,0)) if r else None)
    for r in(0,45): c.box('b',-R*.26,-R*.26,-th/2-.8,R*.52,R*.52,th+1.6,hub,('z',r,(0,0,0)) if r else None)
    return c
gear('gear_l',26,24,WD,BR,6,4.5); gear('gear_m',15,16,WD,CU,5,3.6); gear('gear_s',8,8,BR,IR,5,3.2)
c=new('shaft'); c.box('b',-2,-2,-8,4,4,16,IR); c.box('b',-2,-2,-8,4,4,16,IR,('z',45,(0,0,0)))
c=new('shaftb'); c.box('b',-4,-4,-1.5,8,8,3,BR); c.box('b',-4,-4,-1.45,8,8,2.9,BR,('z',45,(0,0,0)))
def pl(m,**a): return m
def tiles(i,base,dots=None,edge=None,n=16):
    rnd=random.Random(i); r=ramp(base,6,.8)
    def d(t,w,h,s):
        for y in range(h):
            for x in range(w): t[y,x,:3]=r[rnd.choice([2,2,3,3,3,4])]
        if dots:
            for _ in range(7): put(t,rnd.randrange(w),rnd.randrange(h),dots)
        if edge:
            for x in range(w): t[0,x,:3]=r[5]; t[h-1,x,:3]=r[1]; t[x%h,0,:3]=r[4]; t[x%h,w-1,:3]=r[1]
    return Mat(base,'plain',deco=d)
for i,b,dt,e in (('b_sand','#c0673a','#d98a55',0),('b_terra','#9a4d31','#7d3a26',0),('b_rock','#6b3427','#532720',0),('b_deep','#43262a','#553038',0),('b_basalt','#2a2027','#382b34',0),('b_plate','#7d827f',None,1),('b_brick','#5a3a31',None,1),('b_white','#e6e9ee',None,1),('b_brass','#d9a441',None,1),('b_copper','#c26a41',None,1),('b_iron','#767c86',None,1),('b_wood','#7a4f2c',None,1),('b_belt','#25262e','#33353f',0),('b_grass','#5f9a3c','#74b04a',0),('b_dirt','#7a5236','#8d6242',0),('b_leaf','#3f7a34','#2f5f28',0),('b_log','#5d4128','#4a321e',0),('b_plank','#8a5c36',None,1),('b_red','#a3302a','#8a2420',0),('b_blue','#2f5f9c','#284f84',0)):
    c=new(i); c.box('b',-8,-8,-8,16,16,16,tiles(i,b,dt,e))
def grid(t,w,h,s):
    for y in range(h):
        for x in range(w):
            if x%4==0 or y%4==0: t[y,x,:3]=hx('#1a1a20')
            else: t[y,x,3]=0
c=new('b_grate'); c.box('b',-8,-8,-8,16,1,16,Mat('#333333','plain',deco=grid))
for i,col in (('g_fire','#ff8a2a'),('g_lamp','#ffd98a'),('g_cyan','#7fe0ea'),('g_red','#ff4a34'),('g_green','#7df06a')): c=new(i); c.box('b',-8,-8,-8,16,16,16,G(col))
c=new('b_glass'); c.box('b',-8,-8,-8,16,16,16,Mat('#a9ecf5','plain',alpha=46))
c=new('lever'); c.box('b',-1.2,0,-1.2,2.4,13,2.4,WD); c.box('b',-2.2,11.5,-2.2,4.4,4.4,4.4,Mat('#c8321f','metal',1.1))
c=new('leverb'); c.box('b',-6,-2,-5,12,4,10,AND); c.box('b',-4.4,1.4,-3.4,8.8,1.4,6.8,BR); c.box('b',-1.8,2,-3,3.6,1.2,6,DKM)
c=new('lamp'); c.box('b',-3,-5,-3,6,8,6,G('#ffd98a')); c.box('b',-3.8,2.6,-3.8,7.6,2,7.6,DKM); c.box('b',-3.8,-6,-3.8,7.6,1.4,7.6,DKM); c.sym('b',2.4,-5,2.4,1.2,8,1.2,DKM); c.sym('b',2.4,-5,-3.6,1.2,8,1.2,DKM); c.box('b',-.6,4,-.6,1.2,14,1.2,DKM)
c=new('pipe'); c.box('b',-3,-8,-3,6,16,6,CU); c.box('b',-3.8,-8,-3.8,7.6,2.4,7.6,BR); c.box('b',-3.8,5.6,-3.8,7.6,2.4,7.6,BR)
def dial(t,w,h,s):
    for y in range(h):
        for x in range(w):
            r=math.hypot(x-w/2+.5,y-h/2+.5)
            t[y,x,:3]=hx('#f1e6cf') if r<w*.40 else hx('#8a6420') if r<w*.5 else hx('#2d2f38')
    for a in range(-120,121,40):
        R=w*.32; put(t,int(w/2+math.sin(math.radians(a))*R),int(h/2-math.cos(math.radians(a))*R),'#3a2a1c' if a<80 else '#c8321f')
c=new('gauge'); c.box('b',-11,-11,-1.5,22,22,3,BR,None,north=dial)
c=new('needle'); c.box('b',-.7,-1.5,-.4,1.4,9.5,.8,Mat('#c8321f','plain')); c.box('b',-1.4,-1.4,-.6,2.8,2.8,1.2,DKM)
# ---------- stupně vítězů: tmavé cihly, tři brnění, zbraně a poháry (vše vlastní kresba) ----------
def bricks(seed,base='#4b515b',kind='brick'):
    rnd=random.Random(seed); r=ramp(base,6,1.05)
    def d(t,w,h,s):
        n=lambda: rnd.choice([-1,0,0,0,1])
        for y in range(h):
            for x in range(w):
                Y=y*16//h; X=x*16//w
                if kind=='brick':
                    row=Y//8; u=(X+(8 if row else 0))%16; v=Y%8; k=0 if v==7 or u==15 else 4 if v==0 else 4 if u==0 else 1 if v==6 or u==14 else 2+n()*(rnd.random()<.45)
                else:                                          # zdobený pás se zuby
                    k=0 if Y in(4,11) or (5<=Y<=7 and X%4==3) or (8<=Y<=10 and X%4==1) else 4 if Y in(0,5) else 1 if Y in(3,15) else 2+n()*(rnd.random()<.4)
                t[y,x,:3]=r[max(0,min(5,k))]
    return Mat(base,'plain',deco=d)
for i,k in (('d_brick','brick'),('d_brick2','brick'),('d_band','band')): c=new(i); c.box('b',-8,-8,-8,16,16,16,bricks(i,'#4b515b' if i!='d_brick2' else '#444a55',k))
def chain(t,w,h,s):
    for y in range(h):
        for x in range(w):
            if (x+y)%2: t[y,x,3]=0
            elif (x-y)%4==0: t[y,x,:3]=hx('#f2f5fa')
ARM={1:dict(m=Mat('#48434f','metal',1.15),t=Mat('#d9a441','metal',1.1),d=Mat('#2b2831','metal')),2:dict(m=Mat('#b9c0cc','metal',1.1,deco=chain),t=Mat('#dfe4ec','metal',1.1),d=Mat('#8d95a3','metal')),3:dict(m=Mat('#3cc4bf','metal',1.05),t=Mat('#a6f3ea','metal',1.0),d=Mat('#1f8d92','metal'))}
def part(k,name,*bs): c=new(f'ar{k}_{name}'); [c.box('b',*b) for b in bs]
for k,A in ARM.items():
    m,t,d=A['m'],A['t'],A['d']
    H=[(-4.6,29.3,-4.6,9.2,1.6,9.2,m),(-4.6,22.9,3.7,9.2,6.5,1,m),(3.7,23.3,-1.2,1,6.1,5,m),(-4.7,23.3,-1.2,1,6.1,5,m),(3.7,27.2,-4.6,1,2.2,3.5,m),(-4.7,27.2,-4.6,1,2.2,3.5,m),(-3.8,27.4,-4.7,7.6,2,1,m)]
    if k==1: H+=[(-.9,30.7,-5,1.8,1.3,10,t),(-4.9,26.9,-5,9.8,1,1.2,t),(2.5,22.9,-4.8,2.4,2.6,2.2,d),(-4.9,22.9,-4.8,2.4,2.6,2.2,d),(3.6,28.4,-1.4,2,4.2,2,t),(-5.6,28.4,-1.4,2,4.2,2,t)]
    if k==2: H+=[(-4.9,27,-5,9.8,.9,1.2,t),(-4.9,30.4,-.8,9.8,.9,1.6,t)]
    if k==3: H+=[(-1.1,28,-5.3,2.2,3.8,1.2,t),(3,22.9,-4.8,1.9,3.6,3.8,m),(-4.9,22.9,-4.8,1.9,3.6,3.8,m),(-4.9,30.5,-1,9.8,.9,2,d)]
    part(k,'head',*H)
    part(k,'chest',(-4.4,18.7,-2.7,8.8,4,5.4,m),*([(-3.7,19.1,-3.5,3.4,3,1,d),(.3,19.1,-3.5,3.4,3,1,d),(-.7,18.9,-3.8,1.4,3.4,1.2,t)] if k==1 else [(-4.5,21.8,-2.9,9,1,5.8,t)] if k==2 else [(-3.4,19.2,-3.4,6.8,2.8,.9,t),(-1,19.8,-3.9,2,1.6,.8,d)]))
    part(k,'waist',(-4.3,14.95,-2.6,8.6,3.85,5.2,m),*([(-3.2,16.9,-3.2,6.4,1.3,.8,d),(-2.7,15.1,-3.1,5.4,1.2,.7,d)] if k!=2 else []))
    part(k,'hip',(-4.35,11.2,-2.62,8.7,3.8,5.24,m),(-4.6,13.7,-2.9,9.2,1.3,5.8,d),(-1.2,13.4,-3.3,2.4,1.9,.9,t))
    for sd,q in (('r',1),('l',-1)):
        X=lambda x,w: x if q>0 else -x-w
        part(k,'arm'+sd,(X(3.5,4.7),19.7,-2.7,4.7,3.3,5.4,m),*([(X(4,5),21.6,-3.1,5,1.9,6.2,d),(X(3.9,5.2),19.3,-3,5.2,.8,6,t),(X(7.4,1.6),22.6,-1,1.6,2.6,2,t)] if k==1 else [(X(3.6,4.9),22.3,-2.9,4.9,1.2,5.8,t)] if k==2 else [(X(4.1,4.9),21.9,-3,4.9,1.5,6,t)]))
        part(k,'fore'+sd,(X(3.35,4.55),13.3,-2.28,4.55,2.1,4.56,d if k!=2 else t))
        part(k,'leg'+sd,(X(.03,4.2),5.7,-2.32,4.2,6,4.64,m))
        part(k,'shin'+sd,(X(.02,4.35),-.05,-2.45,4.35,4.5,4.9,d if k==1 else m),(X(-.05,4.6),3.6,-2.7,4.6,1.1,5.4,t),(X(.5,3),4.6,-3.1,3,2.4,1.2,d if k!=1 else t))
# zbraně: rukojeť v bodě 0, čepel/hlavice nahoru
AM=Mat('#9a4fe0','metal',1.15); AM2=Mat('#6a2fb0','metal',1.1); PK=Mat('#d9a2f5','metal')
c=new('w_mace'); c.box('b',-1.3,-8,-1.3,2.6,20,2.6,PK); c.box('b',-2.4,-11,-2.4,4.8,4.2,4.8,AM2); c.box('b',-1.1,-9.9,-2.7,2.2,2,5.4,G('#d08aff')); c.box('b',-2.1,9.4,-2.1,4.2,2,4.2,AM2); c.box('b',-5.4,11,-5.4,10.8,10.8,10.8,AM)
for x,y,z,w,h,dd in ((-2.3,21.6,-2.3,4.6,2.6,4.6),(5.2,14.1,-2.3,2.8,4.6,4.6),(-8,14.1,-2.3,2.8,4.6,4.6),(-2.3,14.1,-8,4.6,4.6,2.8),(-2.3,14.1,5.2,4.6,4.6,2.8)): c.box('b',x,y,z,w,h,dd,AM2)
for x in(-5.7,3.9):
    for z in(-5.7,3.9): c.box('b',x,10.7,z,1.8,11.4,1.8,PK)
c.box('b',-1.2,15.2,-8.3,2.4,2.4,.6,G('#e6b4ff'))
c=new('w_plasma'); c.box('b',-1,-6,-1,2,7,2,DKM); c.box('b',-1.5,-7.4,-1.5,3,1.8,3,IR); c.box('b',-3.6,.8,-1.4,7.2,1.8,2.8,IR); c.box('b',-1.7,2.4,-.7,3.4,17,1.4,G('#8a4dff')); c.box('b',-.7,2.6,-.95,1.4,18,1.9,G('#e9dcff')); c.box('b',-1.1,19.2,-.6,2.2,2.6,1.2,G('#b48cff'))
TL=Mat('#38bdb9','metal',1.1); TL2=Mat('#8ff0e6','metal'); WG=Mat('#6b4428','wood')
c=new('w_sword'); c.box('b',-.9,-6,-.9,1.8,6.6,1.8,WG); c.box('b',-1.4,-7.4,-1.4,2.8,1.8,2.8,TL); c.box('b',-4.2,.4,-1.2,8.4,2,2.4,TL); c.box('b',-5,1.6,-1,1.8,2,2,TL); c.box('b',3.2,1.6,-1,1.8,2,2,TL); c.box('b',-1.9,2.2,-.6,3.8,15,1.2,TL); c.box('b',-.6,2.2,-.85,1.2,16,1.7,TL2); c.box('b',-1.2,17,-.55,2.4,2.6,1.1,TL); c.box('b',-.6,19.4,-.5,1.2,1.6,1,TL2)
for n,b,hi in (('cup1','#e2ab3f','#ffe08a'),('cup2','#b8c1cf','#f3f7fc'),('cup3','#c26a41','#f0a87c')):
    a=Mat(b,'metal',1.15); h_=Mat(hi,'metal'); c=new(n); c.box('b',-2.6,-1.4,-2.6,5.2,1.3,5.2,DKM); c.box('b',-1.8,-.2,-1.8,3.6,.9,3.6,a); c.box('b',-.8,.6,-.8,1.6,1.8,1.6,a); c.box('b',-2.4,2.2,-2.4,4.8,1.3,4.8,a); c.box('b',-3,3.3,-3,6,3.6,6,a); c.box('b',-3.4,6.7,-3.4,6.8,1,6.8,h_); c.box('b',-2.6,7.2,-2.6,5.2,.6,5.2,DKM); c.box('b',3,5.4,-.6,2.2,1,1.2,h_); c.box('b',4.4,3.2,-.6,1,2.6,1.2,h_); c.box('b',-5.2,5.4,-.6,2.2,1,1.2,h_); c.box('b',-5.4,3.2,-.6,1,2.6,1.2,h_); c.box('b',-.9,4.3,-3.4,1.8,1.8,.6,h_)
lib.RP=TMP
globals()['RP']=TMP
for c in C: c.build()
# ---------- sběr modelů ----------
I=lambda n:(PACK,'item/i3d/'+n)
M={n:I(n) for n in 'assembler battery boiler burner conveyor crusher drill_top drill_base mixer motor press solar wheel coupler rocket_engine titan_raw titan_dust titan_plate titan_ingot meteorit_raw uran_cell hammer wrench'.split()}
M['rocket_big']=(PACK,'item/rocket_big'); M['hat_crown']=(PACK,'item/hat_crown'); M['crate_common']=(PACK,'item/crate_common'); M['crate_rare']=(PACK,'item/crate_rare'); M['crate']=(PACK,'item/crate_legendary'); M['crate_lid']=(PACK,'item/crate_lid_legendary')
HATS='hat_rocket hat_ufo earth oxygen_helmet star_shard hat_crown hat_halo hat_alien hat_saturn hat_propeller hat_satellite hat_mars hat_witch hat_santa pet_spider pet_chicken pet_slime pet_fox pet_endy pet_cat pet_raccoon pet_cthulhu pet_pigeon'.split()
COS=HATS+['balloon_'+c for c in 'red blue purple gold green white'.split()]+['crate_lid_common','crate_lid_rare']
for n in COS: M[n]=(PACK,'item/i3d/oxygen_helmet' if n=='oxygen_helmet' else 'item/'+n)
SEQ={}; HEAD={}
for c in C: M[c.id]=(TMP,f'item/npc3d/{c.id}_b')
import chars as CHM
NPC='pvp battle hide race fun arcade survival redstone vidrift ai rocket knight beggar'.split()
D=json.loads(subprocess.run(['bash','/tmp/posedump.sh',','.join(NPC)]+[str(t) for t in range(-20,360,4)],capture_output=True,text=True).stdout)
for i in NPC:
    for g in list(D[i]['0'])+['ped']+([] if i=='beggar' else ['ring']): M[f'{i}.{g}']=(PACK,f'item/npc3d/{i}_{g}')
tex={}; recs={}; alias={}
def vis(root,t):
    """snímky animované textury, ve kterých je póza vidět (jinak None)"""
    f=f'{root}/textures/{t}.png.mcmeta'
    if not os.path.exists(f): return None
    a=json.load(open(f))['animation']; return dict(ft=a.get('frametime',1),on=[int(q==0) for q in a['frames']],h=a.get('height'))
def load(root,ref):
    j=json.load(open(f'{root}/models/{ref}.json')); T={k:v for k,v in j['textures'].items()}
    def rt(k):
        while k.startswith('#'): k=T[k[1:]]
        return k
    out=[]
    for e in j['elements']:
        r=e.get('rotation'); ax,an,o=0,0,[8,8,8]
        if r and abs(r.get('angle',0))>1e-6: ax='xyz'.index(r['axis'])+1; an=r['angle']; o=r['origin']
        F=[]
        for s in ('north','south','west','east','up','down'):
            f=e['faces'].get(s)
            if not f: F.append(None); continue
            t=rt(f['texture']); t=t.split(':')[-1]; key=(root,t); uv=f.get('uv')
            if uv is None:
                x0,y0,z0=e['from']; x1,y1,z1=e['to']; uv={'north':[16-x1,16-y1,16-x0,16-y0],'south':[x0,16-y1,x1,16-y0],'west':[z0,16-y1,z1,16-y0],'east':[16-z1,16-y1,16-z0,16-y0],'up':[x0,z0,x1,z1],'down':[x0,16-z1,x1,16-z0]}[s]
            if key not in tex:
                im=Image.open(f'{root}/textures/{t}.png').convert('RGBA'); v=vis(root,t); im=im.crop((0,0,im.width,v['h'])) if v and v['h'] else im
                same=next((k for k,q in tex.items() if q.size==im.size and q.tobytes()==im.tobytes()),None)
                if same: alias[key]=same
                else: tex[key]=im
            pose=t; key=alias.get(key,key)
            F.append((key,uv,f.get('rotation',0)))
        out.append((e['from'],e['to'],ax,an,o,1 if e.get('light_emission') else 0,F,pose))
    return out
D2=lambda v:[8+(q-8)*2 for q in v]
for n,(r,ref) in M.items():
    recs[n]=load(r,ref)
    if n in HATS or n in COS:
        poses={}
        for e in recs[n]: poses.setdefault(e[7],[]).append(e)
        names=[]
        for t,els in poses.items():
            v=vis(r,t); k=f'{n}~{len(names)}'; names.append([k,v['ft'] if v else 0,''.join(map(str,v['on'])) if v else '']); recs[k]=[e[:7] for e in els]
        SEQ[n]=names; h=json.load(open(f'{r}/models/{ref}.json')).get('display',{}).get('head',{}); HEAD[n]=[h.get('translation',[0,0,0]),h.get('scale',[1,1,1])[0]]
        del recs[n]; continue
    recs[n]=[e[:7] for e in recs[n]]
    if r==TMP: recs[n]=[(D2(f),D2(t),ax,an,D2(o),em,F) for f,t,ax,an,o,em,F in recs[n]]   # vlastní díly jsou v poloviční velikosti
W=512; x=y=rh=0; pos={}
for k,im in sorted(tex.items(),key=lambda q:(-q[1].height,-q[1].width)):
    if x+im.width>W: x=0; y+=rh; rh=0
    pos[k]=(x,y); x+=im.width; rh=max(rh,im.height)
H=64
while H<y+rh: H*=2
at=Image.new('RGBA',(W,H)); [at.paste(tex[k],p) for k,p in pos.items()]; at.save('/tmp/webm/atlas.png')
buf=bytearray(); models={}
for n,bs in recs.items():
    models[n]=[len(buf),len(bs)]
    for f,t,ax,an,o,em,F in bs:
        mask=sum(1<<i for i,q in enumerate(F) if q); buf+=struct.pack('<6h',*[round(v*64) for v in list(f)+list(t)]); buf+=struct.pack('<4h',round(an*64),*[round(v*64) for v in o]); buf+=struct.pack('<4B',ax,em,mask,0)
        for q in F:
            if not q: buf+=struct.pack('<4H',0,0,0,0); continue
            k,uv,rot=q; im=tex[k]; px,py=pos[k]; assert not rot,(n,rot)
            buf+=struct.pack('<4H',*[round((px+uv[i]*im.width/16 if i%2==0 else py+uv[i]*im.height/16)*16) for i in range(4)])
npc={}
def lerp(a,b,k):
    a,b=np.array(a),np.array(b); 
    if a[3:]@b[3:]<0: b[3:]=-b[3:]
    c=a*(1-k)+b*k; c[3:]/=np.linalg.norm(c[3:]); return c
for i in NPC:
    P=list(D[i]['0']); npc[i]=[len(buf),P+['ped']+([] if i=='beggar' else ['ring']),len(P)]
    prev={}
    for f in range(90):
        for p in P:
            v=np.array(D[i][str(f*4)][p])
            if f>=85: v=lerp(v,D[i][str(f*4-360)][p],(f-84)/6)
            if p in prev and prev[p]@v[3:]<0: v[3:]=-v[3:]
            prev[p]=v[3:]; buf+=struct.pack('<7h',*[int(round(q*400)) for q in v[:3]],*[int(round(q*32000)) for q in v[3:]])
from io import BytesIO
b=BytesIO(); at.save(b,'PNG',optimize=True)
js='// Vygenerováno: tools/web/voxdata.py (3D modely serveru: stroje, NPC, předměty)\nexport const VOX = '+json.dumps(dict(cos=SEQ,head=HEAD,w=W,h=H,frames=90,models=models,npc=npc,atlas='data:image/png;base64,'+base64.b64encode(b.getvalue()).decode(),bin=base64.b64encode(bytes(buf)).decode()),separators=(',',':'))+';\n'
open(OUT,'w').write(js); print('atlas',W,H,len(b.getvalue()),'bin',len(buf),'js kB',len(js)//1024,'modelů',len(models))
