# pohled očima hráče z výpisu lobby (numpy raycaster): python3 pov.py yaw out  (yaw 0 = +z, 90 = -x)
import sys,math,re; sys.path.insert(0,'/tmp/str')
import numpy as np, maps, vox
from PIL import Image,ImageDraw,ImageFont
_,s=maps.load('LOBBY_0'); W,H=960,600; X0,Y0,Z0=-126,78,-126; N=252; HY=70
pal={'air':0}; G=np.zeros((N,HY,N),np.uint16)
for (x,y,z),v in s.b.items():
    if 0<=x-X0<N and 0<=y-Y0<HY and 0<=z-Z0<N:
        i=pal.setdefault(v,len(pal)); G[x-X0,y-Y0,z-Z0]=i
names=list(pal); T=np.zeros((len(names),3,16,16,3),np.float32); kind=np.zeros(len(names),np.uint8)
for v,i in pal.items():
    n=v.split('[')[0]
    if n in('air','barrier','light','cave_air'): kind[i]=0; continue
    kind[i]=2 if 'glass' in n else 1
    if n in('iron_bars','end_rod','short_grass') or n.endswith(('_wall','_carpet','_fence')): kind[i]=1
    for k in range(3):
        try: t=vox.tx(n,(0,1,1)[k]); im=t if isinstance(t,Image.Image) else Image.fromarray(np.asarray(t).astype('uint8')); T[i,k]=np.asarray(im.convert('RGB').resize((16,16)),np.float32)
        except Exception: T[i,k]=(150,90,60)
    if n in('spruce_leaves','short_grass'): T[i]*=np.array([.45,.65,.4])/.9
    if n in('short_grass','allium','pink_tulip','azure_bluet','orange_tulip','fern','iron_chain'): kind[i]=0
def view(yaw,out,pitch=3,fov=80):
    eye=np.array([.5,101.62,.5]); a=math.radians(yaw); p=math.radians(-pitch if pitch<0 else -pitch)
    f=np.array([-math.sin(a)*math.cos(p),-math.sin(p),math.cos(a)*math.cos(p)]); r=np.array([-math.cos(a),0,-math.sin(a)]); u=np.cross(r,f); u=u if u[1]>0 else -u
    h=math.tan(math.radians(fov/2)); v=h*H/W; PX,PY=np.meshgrid((np.arange(W)+.5)/W*2-1,1-(np.arange(H)+.5)/H*2)
    D=(f+PX[...,None]*h*r+PY[...,None]*v*u).reshape(-1,3); D/=np.linalg.norm(D,axis=1)[:,None]; D[np.abs(D)<1e-6]=1e-6
    n=len(D); P=np.floor(np.tile(eye,(n,1))).astype(int); st=np.sign(D).astype(int); dl=1/np.abs(D); tm=(np.where(D>0,P+1,P)-eye)/D; ax=np.zeros(n,int); t=np.zeros(n)
    sky=np.stack([np.interp(D[:,1],[-.2,.8],c) for c in((190,60),(110,40),(80,60))],1); C=np.zeros((n,3)); A=np.ones(n); act=np.arange(n); dep=np.full(n,1e9)
    for _ in range(330):
        m=np.argmin(tm[act],1); t[act]=tm[act,m]; P[act,m]+=st[act,m]; tm[act,m]+=dl[act,m]; ax[act]=m
        q=P[act]-np.array([X0,Y0,Z0]); ins=((q>=0)&(q<np.array([N,HY,N]))).all(1); act=act[ins]; q=q[ins]
        if not len(act): break
        g=G[q[:,0],q[:,1],q[:,2]]; k=kind[g]; hit=np.nonzero(k)[0]
        if len(hit):
            I=act[hit]; gi=g[hit]; hp=eye+D[I]*t[I][:,None]; fr=hp-np.floor(hp); a2=ax[I]; U=np.where(a2==0,fr[:,2],fr[:,0]); V=np.where(a2==1,fr[:,2],1-fr[:,1]); fc=np.where(a2==1,0,1)
            col=T[gi,fc,np.clip((V*16).astype(int),0,15),np.clip((U*16).astype(int),0,15)]*np.where(a2==1,1,np.where(a2==0,.72,.86))[:,None]
            al=np.where(k[hit]==2,.22,1.); C[I]+=(A[I]*al)[:,None]*col; A[I]*=1-al; so=al==1; dep[I[so]]=t[I[so]]; act=np.delete(act,hit[so])
    C+=A[:,None]*sky; im=Image.fromarray(np.clip(C,0,255).astype('uint8').reshape(H,W,3)); dep=dep.reshape(H,W)
    def pr(q): d=np.array(q)-eye; z=d@f; return None if z<.3 else (W/2*(1+(d@r)/z/h),H/2*(1-(d@u)/z/v),z)
    FB=lambda z:ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',max(7,int(z)))
    dr=ImageDraw.Draw(im,'RGBA'); L=[]
    for l in open('/tmp/maps/LOBBY_0.txt.ent',encoding='utf8'):
        m=re.match(r'(\S+) (\S+) (\S+) (\S+) \{(.*?)\} ?(.*)',l)
        if m: L.append((math.dist(eye,[float(x) for x in m.groups()[1:4]]),*m.groups()))
    CZ=[('ss_model:pvp','PvP'),('BATTLE','Bitvy'),('HIDE','Schovávaná'),('RACE','Závody'),(':FUN','Zábava'),('ss_arc_enter','Herna'),('ss_npc_vidrift','VidRift'),('ss_ai_npc','AdrrexAI'),('ss_npc_redstone','Redstone týden'),('ss_beggar','Bezdomovec'),('sv_npc','Survival')]
    done=set()
    for d,ty,x,y,z,tag,tx in sorted(L,reverse=True):
        x,y,z=float(x),float(y),float(z)
        if d>32: continue
        if ty=='MANNEQUIN':
            nm=next((c for k,c in CZ if k in tag),''); b=pr((x,y,z)); t1=pr((x,y+1.9,z))
            if not b or not t1: continue
            hh=b[1]-t1[1]; w2=hh*.22; dr.rounded_rectangle((t1[0]-w2,t1[1]+hh*.27,t1[0]+w2,b[1]),4,fill=(60,130,220,255)); dr.rectangle((t1[0]-w2*.6,t1[1],t1[0]+w2*.6,t1[1]+hh*.26),fill=(240,196,160,255)); fo=FB(hh*.2); w3=dr.textlength(nm,font=fo); dr.rectangle((t1[0]-w3/2-4,t1[1]-hh*.32,t1[0]+w3/2+4,t1[1]-hh*.06),fill=(0,0,0,150)); dr.text((t1[0]-w3/2,t1[1]-hh*.32),nm,font=fo,fill='white')
        elif 'ss_holo_crate' in tag and (x,z) not in done:
            done.add((x,z)); q=pr((x,y,z)); 
            if q: nm={6:'Legendární bedna',0:'Vzácná bedna',-6:'Obyčejná bedna'}.get(int(z-.5)//5 if 0 else int(z-.5),'Bedna'); fo=FB(W/2/h/q[2]*.3); w3=dr.textlength(nm,font=fo); dr.rectangle((q[0]-w3/2-4,q[1]-4,q[0]+w3/2+4,q[1]+fo.size+4),fill=(0,0,0,150)); dr.text((q[0]-w3/2,q[1]),nm,font=fo,fill=(255,220,90))
    ZN=[('MINIHRY',0,1,(255,170,0)),('BEDNY',1,0,(255,170,0)),('OBJEVUJ',-1,0,(255,170,0)),('SURVIVAL',0,-1,(85,255,85))]
    for nm,ux,uz,c in ZN:
        for dist,yy,sc,flat in((21.44 if uz>0 else 23.44,106.4,1.25,0),):
            if nm=='SURVIVAL' and not flat: continue
            q=pr((.5+ux*dist,yy,.5+uz*dist))
            if q and abs(q[0]-W/2)<W: fo=FB(W/2/h/q[2]*sc*(.5 if flat else 1)); w3=dr.textlength(nm,font=fo); dr.text((q[0]-w3/2,q[1]-fo.size*.6),nm,font=fo,fill=(255,255,255) if flat else c)
    if yaw==0:
        import json
        M=json.load(open('/tmp/rpnew/assets/squarestar/models/item/lobby_title.json')); cl={'#gold':(250,225,150),'#top':(228,132,32),'#mid':(162,84,38),'#low':(150,70,26),'#rim':(48,43,52)}; k=8.4/16
        for e in sorted(M['elements'],key=lambda e:e['to'][2]):
            z=21.6-(e['to'][2]-8)*k; A=[pr((.5-(X-8)*k,111.9+(Y_-8)*k,z)) for X,Y_ in((e['from'][0],e['from'][1]),(e['to'][0],e['from'][1]),(e['to'][0],e['to'][1]),(e['from'][0],e['to'][1]))]
            if all(A): dr.polygon([a[:2] for a in A],fill=cl[e['faces']['south']['texture']],outline=None if e['faces']['south']['texture']=='#rim' else (0,0,0,40))
    if yaw==180:
        q=pr((.5,103.2,-16.5)); fo=FB(W/2/h/q[2]*1.3); w3=dr.textlength('SURVIVAL',font=fo); dr.text((q[0]-w3/2,q[1]-fo.size/2),'SURVIVAL',font=fo,fill=(120,230,90),stroke_width=3,stroke_fill=(50,30,20))
        q=pr((.5,109,-22.9)); g=W/2/h/q[2]; dr.rectangle((q[0]-4.1*g,q[1]-2.7*g,q[0]+4.1*g,q[1]+2.7*g),fill=(12,12,16,255)); fo=FB(.8*g); w3=dr.textlength('NEJVÍC VÝHER',font=fo); dr.text((q[0]-w3/2,q[1]-2.3*g),'NEJVÍC VÝHER',font=fo,fill=(255,170,0))
    im.save(out)
for y,o in((0,'vpredu'),(-90,'vlevo'),(90,'vpravo'),(180,'vzadu')): view(y,f'/tmp/maps/pov_{o}.png',pitch=6,fov=96)
im=Image.new('RGB',(2*W+10,2*H+10),(15,12,20)); F=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',34)
for i,(o,t) in enumerate((('vpredu','VEPŘEDU: minihry'),('vzadu','VZADU: survival'),('vlevo','VLEVO: bedny'),('vpravo','VPRAVO: VidRift, AI, akce'))):
    p=Image.open(f'/tmp/maps/pov_{o}.png'); d=ImageDraw.Draw(p); l=d.textlength(t,font=F); d.rounded_rectangle((12,12,l+40,62),10,fill=(15,12,20)); d.text((26,16),t,font=F,fill='white'); im.paste(p,(i%2*(W+10),i//2*(H+10)))
im.save('/home/claude/lobby-ctyri-strany.png')
