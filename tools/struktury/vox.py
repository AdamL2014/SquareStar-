import sys,json,io,zipfile,math; sys.path.insert(0,'/tmp/npc3d')
from lib import *
Z=zipfile.ZipFile('/tmp/client.jar'); NM=set(Z.namelist()); TC={}
def h(x,y=0,z=0,s=0):
    n=(int(x)*374761393+int(y)*668265263+int(z)*2147483647*3+s*1274126177)&0xffffffff; n=((n^(n>>13))*1274126177)&0xffffffff; return ((n^(n>>16))&0xffff)/65535
def mix(*a):   # ('blok',váha)…
    tot=sum(w for _,w in a)
    def f(x,y,z):
        v=h(x,y,z,7)*tot
        for b,w in a:
            v-=w
            if v<=0: return b
        return a[-1][0]
    return f
class S:
    def __init__(s): s.b={}; s.g={}
    def set(s,x,y,z,b,over=True):
        k=(int(round(x)),int(round(y)),int(round(z)))
        if callable(b): b=b(*k)
        if b is None: return
        if not over and k in s.b and s.b[k]!='air': return
        s.b[k]=b
    def get(s,x,y,z): return s.b.get((x,y,z)) or s.g.get((x,y,z)) or 'air'
    def box(s,x0,y0,z0,x1,y1,z1,b,over=True):
        for x in range(min(x0,x1),max(x0,x1)+1):
            for y in range(min(y0,y1),max(y0,y1)+1):
                for z in range(min(z0,z1),max(z0,z1)+1): s.set(x,y,z,b,over)
    def cyl(s,cx,cz,r,y0,y1,b,hollow=False,th=1.0,over=True):
        for x in range(int(cx-r-1),int(cx+r+2)):
            for z in range(int(cz-r-1),int(cz+r+2)):
                d=math.hypot(x-cx,z-cz)
                if d<=r+.3 and (not hollow or d>r+.3-th):
                    for y in range(y0,y1+1): s.set(x,y,z,b,over)
    def ell(s,cx,cy,cz,rx,ry,rz,b,hollow=False,cond=None,over=True):
        for x in range(int(cx-rx-1),int(cx+rx+2)):
            for y in range(int(cy-ry-1),int(cy+ry+2)):
                for z in range(int(cz-rz-1),int(cz+rz+2)):
                    d=math.sqrt(((x-cx)/(rx+.3))**2+((y-cy)/(ry+.3))**2+((z-cz)/(rz+.3))**2)
                    if d<=1 and (not hollow or d>1-1.15/min(rx,ry,rz)) and (cond is None or cond(x,y,z)): s.set(x,y,z,b,over)
    def line(s,p,q,r,b,r2=None,over=True):
        p=np.array(p,float); q=np.array(q,float); n=int(np.linalg.norm(q-p)*2)+1
        for i in range(n+1):
            t=i/n; c=p+(q-p)*t; R=r if r2 is None else r+(r2-r)*t
            if R<.6: s.set(*c,b,over); continue
            k=int(R+1)
            for x in range(-k,k+1):
                for y in range(-k,k+1):
                    for z in range(-k,k+1):
                        P=np.round(c+np.array([x,y,z]))
                        if np.linalg.norm(P-c)<=R: s.set(*P,b,over)
    def tube(s,p,q,r,b,r2=None,hollow=0):   # válec s rovnými konci
        p=np.array(p,float); q=np.array(q,float); L=np.linalg.norm(q-p); d=(q-p)/L; R=max(r,r2 or r)+1; lo=np.floor(np.minimum(p,q)-R).astype(int); hi=np.ceil(np.maximum(p,q)+R).astype(int)
        for x in range(lo[0],hi[0]+1):
            for y in range(lo[1],hi[1]+1):
                for z in range(lo[2],hi[2]+1):
                    v=np.array([x,y,z])-p; t=v@d
                    if -.35<=t<=L+.35:
                        k=r if r2 is None else r+(r2-r)*min(1,max(0,t/L)); e=np.linalg.norm(v-d*t)
                        if e<=k+.2 and e>=hollow: s.set(x,y,z,b)
    def curve(s,pts,r,b,r2=None,n=24,over=True):
        P=np.array(pts,float); m=len(P)-1; L=[]
        for i in range(n+1):
            t=i/n; q=P.copy()
            for k in range(m): q=q[:-1]*(1-t)+q[1:]*t
            L.append(q[0])
        for i in range(n):
            a=r if r2 is None else r+(r2-r)*i/n; c=r if r2 is None else r+(r2-r)*(i+1)/n; s.line(L[i],L[i+1],a,b,c,over)
        return L
    def ground(s,R,top,under='dirt',dy=None,depth=3,dec=None):
        for x in range(-R,R+1):
            for z in range(-R,R+1):
                d=math.hypot(x,z)
                if d>R+.3-1.3*h(x,1,z): continue
                y=-1+(int(round(dy(x,z))) if dy else 0)
                for k in range(depth): 
                    if (x,y-k,z) not in s.b: s.g[(x,y-k,z)]=(top(x,y,z) if callable(top) else top) if k==0 else under
                if dec and (x,y+1,z) not in s.b:
                    q=dec(x,z)
                    if q: s.g[(x,y+1,z)]=q
# ---------------- vykreslení ----------------
FC={'grass':(.48,.72,.32),'oak':(.40,.62,.24),'vine':(.40,.62,.24)}
ALT={'grass_block':('grass_block_top','grass_block_side','dirt'),'campfire':('campfire_log_lit',)*3,'soul_campfire':('soul_campfire_log_lit',)*3,'snow_block':('snow',)*3,'magma_block':('magma',)*3,'dirt_path':('dirt_path_top','dirt_path_side','dirt'),'hay_block':('hay_block_top','hay_block_side','hay_block_top'),'water':('water_still',)*3,'lava':('lava_still',)*3,'quartz_block':('quartz_block_side',)*3,'smooth_quartz':('quartz_block_bottom',)*3,'smooth_stone':('smooth_stone',)*3,'bone_block':('bone_block_top','bone_block_side','bone_block_top'),'sandstone':('sandstone_top','sandstone','sandstone_bottom'),'smooth_sandstone':('sandstone_top',)*3,'barrel':('barrel_top','barrel_side','barrel_bottom'),'bookshelf':('oak_planks','bookshelf','oak_planks'),'crafting_table':('crafting_table_top','crafting_table_side','oak_planks'),'furnace':('furnace_top','furnace_front','furnace_top'),'deepslate':('deepslate_top','deepslate','deepslate_top'),'polished_basalt':('polished_basalt_top','polished_basalt_side','polished_basalt_top'),'basalt':('basalt_top','basalt_side','basalt_top'),'fire':('fire_0',)*3,'soul_fire':('soul_fire_0',)*3,'podzol':('podzol_top','podzol_side','dirt'),'mycelium':('mycelium_top','mycelium_side','dirt'),'cactus':('cactus_top','cactus_side','cactus_bottom'),'bell':('bell_side',)*3,'chest':('barrel_top','barrel_side','barrel_top'),'respawn_anchor':('respawn_anchor_top','respawn_anchor_side4','respawn_anchor_bottom'),'sculk_catalyst':('sculk_catalyst_top','sculk_catalyst_side','sculk_catalyst_bottom'),'chain':('iron_chain',)*3,'iron_chain':('iron_chain',)*3,'reinforced_deepslate':('reinforced_deepslate_top','reinforced_deepslate_side','reinforced_deepslate_bottom'),'kelp':('kelp_plant',)*3,'tall_grass':('short_grass',)*3,'farmland':('farmland',)*3,'smoker':('smoker_top','smoker_side','smoker_bottom')}
GLOW={'sea_lantern','shroomlight','glowstone','magma_block','lantern','soul_lantern','redstone_lamp','fire','soul_fire','lava','end_rod','ochre_froglight','pearlescent_froglight','verdant_froglight','campfire','soul_campfire','crying_obsidian','torch','jack_o_lantern','sea_pickle','redstone_torch','amethyst_cluster'}
CROSS=('fire','soul_fire','short_grass','fern','poppy','dandelion','blue_orchid','kelp','seagrass','cornflower','torch','redstone_torch','amethyst_cluster','red_mushroom','brown_mushroom','dead_bush','allium','azure_bluet','oxeye_daisy','sweet_berry_bush','coral','bush','hanging_roots','warped_roots','crimson_roots','lily_of')
def base(n):
    for a in('_stairs','_slab','_wall','_fence','_carpet','_trapdoor','_pane','_button'):
        if n.endswith(a):
            r=n[:-len(a)]
            if a=='_pane': return r
            if a=='_trapdoor': return n
            for c in(r,r+'s',r+'_planks',r+'_block',r+'_wool',r+'_top'):
                if f'assets/minecraft/textures/block/{c}.png' in NM or c in ALT: return c
            return r
    return n
def tx(n,k):
    if (n,k) in TC: return TC[(n,k)]
    b=base(n)
    if b.startswith('waxed_'): b=b[6:]
    if b.endswith('_wood') or b.endswith('_hyphae'): b=b.replace('_wood','_log').replace('_hyphae','_stem'); q=(b,b,b)
    elif b in ALT: q=ALT[b]
    elif b.endswith(('_log','_stem')) and b!='mushroom_stem': q=(b+'_top',b,b+'_top')
    else:
        T=lambda c:f'assets/minecraft/textures/block/{c}.png' in NM
        q=(b+'_bottom',)*3 if b.endswith('_door') else (b+'_top' if T(b+'_top') else b,b if T(b) else b+'_side',b+'_top' if T(b+'_top') else b)
    f=f'assets/minecraft/textures/block/{q[k]}.png'
    if f not in NM:
        f=next((c for c in(f'assets/minecraft/textures/block/{b}_{e}.png' for e in('side1','side','front','side0')) if c in NM),'assets/minecraft/textures/block/spruce_planks.png')
    im=Image.open(io.BytesIO(Z.read(f))).convert('RGBA'); a=np.array(im.crop((0,0,16,16)))
    t=None
    if b=='grass_block': 
        if k==0: t=FC['grass']
    elif b.endswith('_leaves') and not b.startswith(('azalea','flowering','cherry','pale')) or b in('vine','short_grass','fern','tall_grass','bush'): t={'spruce_leaves':(.38,.6,.38),'birch_leaves':(.5,.65,.33)}.get(b,FC['oak'])
    elif b=='water': t=(.25,.46,.9)
    if t: a=a.copy().astype(float); a[...,:3]*=np.array(t)*(1.15 if b!='water' else 1); a=np.clip(a,0,255).astype(np.uint8)
    if b=='water': a=a.copy(); a[...,3]=150
    TC[(n,k)]=a; return a
def boxes(s,p,n,st):
    x,y,z=p; H=.5
    if n.endswith('_slab'): return [(0,.5,0,1,1,1)] if st.get('type')=='top' else [(0,0,0,1,.5,1)]
    if n.endswith('_stairs'):
        f=st.get('facing','north'); t=st.get('half')=='top'; o=(0,.5,0,1,1,1) if t else (0,0,0,1,.5,1); y0,y1=(0,.5) if t else (.5,1)
        return [o,{'north':(0,y0,0,1,y1,.5),'south':(0,y0,.5,1,y1,1),'west':(0,y0,0,.5,y1,1),'east':(.5,y0,0,1,y1,1)}[f]]
    if n.endswith(('_fence','_wall','_pane','iron_bars')):
        w=.125 if n.endswith('_fence') else .25 if n.endswith('_wall') else .06; r=[(H-w,0,H-w,H+w,1,H+w)]; q=w*.75; y0,y1=(.4,.9) if n.endswith('_fence') else (0,.85) if n.endswith('_wall') else (0,1)
        for dx,dz,bb in((1,0,(H,y0,H-q,1,y1,H+q)),(-1,0,(0,y0,H-q,H,y1,H+q)),(0,1,(H-q,y0,H,H+q,y1,1)),(0,-1,(H-q,y0,0,H+q,y1,H))):
            m=s.get(x+dx,y,z+dz).split('[')[0]
            if m!='air' and (m==n or full(m) or m.endswith(('_fence','_wall','_pane','bars'))): r.append(bb)
        return r
    if n in('lantern','soul_lantern'): return [(.31,.0,.31,.69,.5,.69),(.42,.5,.42,.58,.62,.58)]
    if n in('iron_chain','chain'):
        a=st.get('axis','y'); return [{'y':(.42,0,.42,.58,1,.58),'x':(0,.42,.42,1,.58,.58),'z':(.42,.42,0,.58,.58,1)}[a]]
    if n=='end_rod': return [(.44,0,.44,.56,1,.56)]
    if n in('lightning_rod',): return [(.44,0,.44,.56,1,.56)]
    if n.endswith('_carpet') or n=='snow': return [(0,0,0,1,.0625 if n!='snow' else .125*int(st.get('layers',1)),1)]
    if n.endswith('campfire'): return [(0,0,0,1,.4,1)]
    if n=='dirt_path': return [(0,0,0,1,.94,1)]
    if n.endswith('_trapdoor'):
        if st.get('open')!='true': return [(0,.81,0,1,1,1)] if st.get('half')=='top' else [(0,0,0,1,.19,1)]
        return [{'north':(0,0,.81,1,1,1),'south':(0,0,0,1,1,.19),'west':(.81,0,0,1,1,1),'east':(0,0,0,.19,1,1)}[st.get('facing','north')]]
    if n.endswith('_door'): return [{'north':(0,0,.81,1,1,1),'south':(0,0,0,1,1,.19),'west':(.81,0,0,1,1,1),'east':(0,0,0,.19,1,1)}[st.get('facing','north')]]
    if n=='vine': return [{'north':(0,0,.02,1,1,.05),'south':(0,0,.95,1,1,.98),'west':(.02,0,0,.05,1,1),'east':(.95,0,0,.98,1,1)}[st.get('on','north')]]
    return [(0,0,0,1,1,1)]
def cross(n): return n.startswith(CROSS) and not n.endswith(('_block','_stem','_planks')) or n.endswith(('_coral','_sapling','_tulip','_bud'))
def full(n): return n!='air' and not cross(n) and not n.endswith(('_slab','_stairs','_fence','_wall','_pane','_carpet','_trapdoor','_door','campfire','lantern','chain','rod','bars','_button')) and n not in('vine','snow') or n in('sea_lantern','jack_o_lantern')
def opaque(n): return full(n) and not n.endswith(('glass','leaves')) and n not in('water','ice','cactus','dirt_path')
def render(s,out,W=900,H=760,yaw=32,pitch=30,size=None,bg=((120,165,225),(205,225,240)),cy=None,night=False):
    al={**s.g,**{k:v for k,v in s.b.items() if v!='air'}}
    for k,v in s.b.items():
        if v=='air': al.pop(k,None)
    op={k for k,v in al.items() if opaque(v.split('[')[0])}; R=rotm('x',math.radians(-pitch))@rotm('y',math.radians(yaw))
    C=np.array([[k[0]+.5,k[1]+.5,k[2]+.5] for k in al]); Q=(R@C.T).T; mn,mx=Q.min(0),Q.max(0); sz=size or min((W-50)/(mx[0]-mn[0]+1.5),(H-50)/(mx[1]-mn[1]+1.5))
    V=View(W,H,sz,yaw=yaw,pitch=pitch,bg=bg); cen=(W/2+(mn[0]+mx[0])/2*sz,H/2+(mn[1]+mx[1])/2*sz)
    B={'up':1.0,'north':.80,'east':.62,'west':.62,'south':.8,'down':.45}
    dirs=[('up',(0,1,0)),('north',(0,0,-1)),('south',(0,0,1)),('west',(-1,0,0)),('east',(1,0,0))]
    dirs=[d for d in dirs if (R@np.array(d[1],float))[2]<-1e-6]
    top={}
    for x,y,z in op: top[(x,z)]=max(top.get((x,z),-99),y)
    lights=[k for k,v in al.items() if v.split('[')[0] in GLOW]; Lg={}
    for lx,ly,lz in lights:
        for dx in range(-3,4):
            for dy in range(-3,4):
                for dz in range(-3,4):
                    d=abs(dx)+abs(dy)+abs(dz)
                    if d<5: k=(lx+dx,ly+dy,lz+dz); Lg[k]=max(Lg.get(k,0),1-d/5)
    U=np.linspace(0,1,16)
    for (x,y,z),v in al.items():
        n=v.split('[')[0]; st=dict(q.split('=') for q in v[:-1].split('[')[1].split(',')) if '[' in v else {}
        gl=n in GLOW
        if cross(n):
            t=tx(n,1)
            for a,b in(((0,1,0),(1,0,1)),((1,1,0),(-1,0,1))):
                nn=np.array([b[2],0,-b[0]],float); nn/=np.linalg.norm(nn)
                if (R@nn)[2]>0: nn=-nn; 
                V.quad(np.array([x+a[0],y+a[1],z+a[2]],float),np.array(b,float),np.array([0,-1,0.]),nn,t,1.0 if gl else .9,cen)
            continue
        fl=full(n); tr=n.endswith('glass') or n in('water','ice') or n.endswith('_pane')
        for bx in boxes(s,(x,y,z),n,st):
            x0,y0,z0,x1,y1,z1=bx
            for sd,dv in dirs:
                nb=(x+dv[0],y+dv[1],z+dv[2]); edge={'up':y1==1,'north':z0==0,'south':z1==1,'west':x0==0,'east':x1==1}[sd]
                if edge and nb in op: continue
                if fl and tr and al.get(nb,'air').split('[')[0]==n: continue
                t=tx(n,0 if sd=='up' else 1)
                if n.endswith('_log') and st.get('axis','y')!='y': t=tx(n,0) if (st['axis']=='x' and sd in('west','east') or st['axis']=='z' and sd in('north','south')) else np.rot90(tx(n,1))
                iu=lambda a,b2:(int(a*16),max(int(a*16)+1,int(math.ceil(b2*16))))
                if sd=='up': a,b2=iu(x0,x1),iu(z0,z1); t=t[b2[0]:b2[1],a[0]:a[1]]; o=(x0,y1,z0); u=(x1-x0,0,0); w=(0,0,z1-z0)
                else:
                    r=iu(1-y1,1-y0); c=iu(x0,x1) if sd in('north','south') else iu(z0,z1); t=t[r[0]:r[1],c[0]:c[1]]
                    o,u={'north':((x1,y1,z0),(x0-x1,0,0)),'south':((x0,y1,z1),(x1-x0,0,0)),'west':((x0,y1,z0),(0,0,z1-z0)),'east':((x1,y1,z1),(0,0,z0-z1))}[sd]; w=(0,y0-y1,0)
                if gl: br=1.12
                else:
                    br=B[sd]; ax=np.array(u,float); aw=np.array(w,float); ax/=np.linalg.norm(ax); aw/=np.linalg.norm(aw); ax=ax.astype(int); aw=aw.astype(int); O=lambda i,j:(nb[0]+i*ax[0]+j*aw[0],nb[1]+i*ax[1]+j*aw[1],nb[2]+i*ax[2]+j*aw[2]) in op
                    e=[[1-.17*(O(i,0)+O(0,j)+(O(i,j) or (O(i,0) and O(0,j)))) for i in(-1,1)] for j in(-1,1)]
                    if edge and (e[0][0],e[0][1],e[1][0],e[1][1])!=(1,1,1,1):
                        th,tw=t.shape[:2]; X=np.linspace(0,1,tw)[None,:]; Y=np.linspace(0,1,th)[:,None]; m=(e[0][0]*(1-X)+e[0][1]*X)*(1-Y)+(e[1][0]*(1-X)+e[1][1]*X)*Y; t=t.astype(float).copy(); t[...,:3]*=m[...,None]
                    cov=top.get((nb[0],nb[2]),-99)-nb[1]
                    if cov>0: br*=.80 if cov<4 else .68
                    lg=Lg.get(nb,0)
                    if lg: t=t.astype(float).copy(); t[...,:3]=np.minimum(255,t[...,:3]*(1+lg*np.array([.55,.38,.12])))
                V.quad(np.array([x+o[0],y+o[1],z+o[2]],float),np.array(u,float),np.array(w,float),np.array(dv,float),t,br,cen)
    im=V.image(); im.save(out); return im
