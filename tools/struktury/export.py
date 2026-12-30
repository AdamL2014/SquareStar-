# Převod návrhů z ten.py do souborů pro server (src/main/resources/struktury/*.bin) + kontrola, že se hráč dostane ke každé truhle.
import sys,gzip,struct,math,collections; sys.path.insert(0,'/tmp/str')
import ten; from vox import *
OUT='/home/claude/squarestar-/src/main/resources/struktury/'
OPP={'north':'south','south':'north','east':'west','west':'east'}; DV={'north':(0,-1),'south':(0,1),'west':(-1,0),'east':(1,0)}
M=[]   # značky aktuální stavby (druh,x,y,z)
def chest(s,x,y,z,f,kind='chest',lv=''): s.set(x,y,z,f'{kind}[facing={f}]' if kind!='barrel' else 'barrel[facing=up]'); M.append(('loot'+lv,x,y,z))
def mark(k,x,y,z): M.append((k,x,y,z))
def door(s,x,y,z,f,m): s.set(x,y,z,f'{m}[facing={f},half=lower]'); s.set(x,y+1,z,f'{m}[facing={f},half=upper]')
def ladder(s,x,y0,y1,z,f): s.box(x,y0,z,x,y1,z,f'ladder[facing={f}]')
def lod(s):
    rub=mix(('coarse_dirt',4),('gravel',2),('gray_concrete',1.4),('light_gray_concrete',1))   # sesuv trosek: nástup do zadní části
    for x in range(1,12):
        for z in(-5,-4,-3,-2):
            for y in range(-3,4-(10-x)+1): s.set(x,y,z,rub,False)
            for y in range(max(-2,5-(10-x)),max(-2,5-(10-x))+3): (s.b.get((x,y,z)) and s.set(x,y,z,'air'))
    # truhly na podlaze obou částí lodi: hledají se vodorovná místa uvnitř trupu
    c=[]
    for (x,y,z),v in s.b.items():
        if v=='air' and s.b.get((x,y-1,z)) in('smooth_stone','gray_concrete') and s.b.get((x,y+1,z))=='air' and any(s.b.get((x,k,z),'air')!='air' for k in range(y+2,y+9)): c.append((x,y,z))
    c.sort(key=lambda p:h(*p,41)); got=[]
    for p in c:
        wall=[f for f,(dx,dz) in DV.items() if s.b.get((p[0]+dx,p[1],p[2]+dz),'air')!='air']
        if wall and all(math.dist(p,q)>7 for q in got): got.append(p); chest(s,*p,OPP[wall[0]])
        if len(got)==4: break
    for i,p in enumerate(q for q in c if all(math.dist(q,g)>2 for g in got)):
        if i%60==5 and i<300: mark('mob',*p)
def observator(s):
    ladder(s,0,3,16,6,'north'); s.set(0,17,7,'waxed_oxidized_cut_copper')
    chest(s,-4,3,3,'east'); chest(s,4,9,3,'west'); chest(s,12,1,1,'north')
    for x,z in((-3,-4),(-4,-3),(3,4),(4,-3)): s.box(x,9,z,x,10,z,'bookshelf')
    s.set(-4,9,2,'cartography_table'); s.set(3,3,-4,'lectern[facing=south]'); s.set(0,6,0,'iron_chain'); s.set(0,7,0,'iron_chain'); s.set(0,5,0,'lantern[hanging=true]'); s.set(-2,13,0,'lantern[hanging=true]'); s.box(-2,14,0,-2,14,0,'iron_chain')
    s.set(-1,16,5,'gold_block'); mark('dalekohled',-1,16,5); s.box(8,1,0,8,2,0,'air'); door(s,14,1,0,'west','spruce_door'); s.set(15,0,0,'stone_bricks'); s.box(16,1,0,16,3,0,'air')
def mlyn(s):
    # křídla se točí = jsou jako jeden model, z bloků pryč
    for k in [k for k in s.b if k[2]<=-9 and (abs(k[0])>1 or abs(k[1]-17)>1)and k[1]>1]: del s.b[k]
    mark('kridla',0,17,-9)
    s.box(3,1,0,3,13,0,'stripped_dark_oak_log'); ladder(s,2,1,13,0,'west')
    chest(s,-3,1,3,'east'); chest(s,0,8,4,'north'); chest(s,-3,14,0,'east')
    for x,y,z in((3,1,-3),(3,2,-3),(3,1,-2),(-2,8,-3)): s.set(x,y,z,'barrel[facing=up]')
    s.set(0,6,0,'lantern[hanging=true]'); s.set(0,12,0,'lantern[hanging=true]'); s.set(1,18,2,'lantern[hanging=true]'); s.set(1,19,2,'stripped_dark_oak_log'); s.set(-3,8,2,'crafting_table')
    s.set(0,1,-7,'air'); s.set(0,2,-7,'air'); s.set(0,0,-7,'cobblestone'); s.set(0,0,-8,'cobblestone_stairs[facing=south]'); door(s,0,1,-6,'south','dark_oak_door'); s.set(0,3,-6,'stripped_dark_oak_log')
def strom(s):
    for a,y,R in((3.95,9,10),(5.6,11,10),(.6,8,10)):
        cx,cz=int(R*math.cos(a)),int(R*math.sin(a)); g=1 if cz>0 else -1
        s.box(cx,0,cz+3*g,cx,y-1,cz+3*g,'stripped_oak_log'); s.box(cx,-1,cz+3*g,cx,-1,cz+3*g,'oak_log'); s.set(cx,y,cz+3*g,'spruce_planks')
        s.box(cx-1,0,cz+4*g,cx+1,y+3,cz+6*g,'air'); s.set(cx-1,y,cz+4*g,'spruce_planks'); s.set(cx+1,y,cz+4*g,'spruce_planks'); ladder(s,cx,0,y,cz+4*g,'south' if g>0 else 'north')
        s.box(cx,y+1,cz+3*g,cx,y+3,cz+3*g,'air'); door(s,cx,y+1,cz+2*g,'north' if g>0 else 'south','spruce_door'); chest(s,cx,y+1,cz-1*g,'south' if g>0 else 'north'); mark('trader',cx+1,y+1,cz); s.set(cx-1,y+1,cz,'crafting_table'); s.set(cx,y+4,cz,'lantern[hanging=true]')
    chest(s,2,0,-1,'west'); s.set(0,4,-1,'lantern[hanging=true]')
def leviatan(s):
    # lepší tábor: zásoby, hlavní truhla ve stínu žeber, víc ohňů
    chest(s,-15,0,-14,'east'); chest(s,-1,0,-17,'north'); chest(s,0,0,3,'south',lv='2'); s.set(0,0,2,'bone_block'); s.set(1,0,2,'bone_block'); s.set(-1,0,2,'bone_block'); s.set(-1,1,2,'soul_lantern'); s.set(1,1,2,'soul_lantern')
    s.set(6,0,4,'soul_campfire'); s.set(-6,0,5,'soul_campfire')
    for x,z in((-6,-12),(-9,-14),(0,-12),(2,6),(-3,7)): s.box(x,0,z,x,1,z,'air'); mark('mob',x,0,z)
def ledova(s):
    s.box(-1,1,-1,1,1,2,'polished_diorite'); s.set(0,1,2,'quartz_block'); s.box(-1,2,-1,1,3,1,'air'); s.set(0,2,1,'quartz_stairs[facing=south]'); s.set(0,3,2,'sea_lantern'); mark('boss',0,2,-3)
    chest(s,-3,1,1,'east'); chest(s,3,1,1,'west'); 
    for x,z in((-9,-4),(9,3),(-4,10),(5,-15)): mark('mob',x,0,z)
def kopule(s):
    import random
    # velká kopule zase celá (jinak by se zatopila), uvnitř vzduch, dveře místo díry
    PR=mix(('prismarine_bricks',5),('prismarine',3),('dark_prismarine',1.5))
    for (cx,cz,r) in((-4,0,11),(17,1,6)):
        for x in range(cx-r-1,cx+r+2):
            for z in range(cz-r-1,cz+r+2):
                for y in range(0,r+1):
                    d=math.sqrt(((x-cx)/(r+.3))**2+(y/(r+.3))**2+((z-cz)/(r+.3))**2)
                    if d<=1 and d>1-1.15/r and s.b.get((x,y,z),'air')=='air' and not(6<=x<=14 and abs(z)<=1 and 1<=y<=3): s.set(x,y,z,'light_blue_stained_glass')
                    elif d<=1-1.15/r and ((x,y,z) not in s.b or r==6 and s.b[(x,y,z)] not in('quartz_block','sea_lantern')): s.set(x,y,z,'air')
    for x in range(6,14):
        for y in range(1,4): s.box(x,y,-1,x,y,1,'air')
        s.box(x,0,-1,x,0,1,'prismarine_bricks')
    for (x0,z0,f) in((-4,-11,'south'),):
        s.box(x0-1,0,z0-1,x0+1,3,z0+1,'prismarine_bricks'); s.box(x0,0,z0-1,x0,0,z0+1,'dark_prismarine'); s.box(x0,1,z0+1,x0,2,z0+1,'air'); s.box(x0,1,z0-1,x0,2,z0-1,'water'); door(s,x0,1,z0,f,'warped_door'); s.set(x0-1,2,z0-1,'sea_lantern'); s.set(x0+1,2,z0-1,'sea_lantern'); s.box(x0,0,z0+2,x0,0,z0+2,'prismarine_stairs[facing=north]')
    chest(s,17,0,4,'north',lv='2'); chest(s,14,0,4,'east'); chest(s,-12,0,1,'east'); chest(s,3,0,-1,'west'); s.box(3,1,-1,3,2,-1,'air'); s.set(4,0,0,'prismarine_stairs[facing=east]'); s.set(5,0,0,'prismarine_bricks') if s.get(5,0,0)=='air' else 0; s.box(5,1,0,5,2,0,'air'); s.box(14,0,0,14,0,0,'prismarine_stairs[facing=west]')
    for x,z in((-20,8),(4,16),(10,-14)): mark('voda',x,2,z)
def houby(s):
    ladder(s,0,1,5,6,'north'); chest(s,2,1,4,'west'); chest(s,-2,6,3,'east'); chest(s,-13,1,-2,'north'); chest(s,12,1,-4,'north'); chest(s,10,1,12,'north')
    for x,z in((-1,2),): mark('trader2',x,1,z)
    for x,z in((-13,-4),(12,-6)): mark('trader',x,1,z)
    for x,z in((-6,-3),(4,-12),(6,1)): mark('krava',x,0,z)
def krater(s):
    T=tops(s)
    def dv(x,z,f,fy=3):
        dx,dz=DV[OPP[f]]; door(s,x,fy,z,f,'birch_door')
        for k in range(1,5):
            for q in(-1,0,1): X,Z_=x+dx*k+dz*q,z+dz*k+dx*q; s.set(X,fy-1,Z_,'polished_andesite'); s.box(X,fy-2,Z_,X,fy-4,Z_,'gray_concrete'); s.box(X,fy,Z_,X,fy+2,Z_,'air')
    dv(13,-13,'north'); dv(-12,-1,'west'); dv(-13,-14,'west')
    chest(s,17,3,-19,'west'); chest(s,11,3,-20,'south'); chest(s,-18,3,-4,'east'); chest(s,-17,3,-13,'north'); 
    for x,z in((-18,1),(-14,-4)): s.set(x,3,z,'brewing_stand'); 
    s.set(17,3,-15,'cauldron'); s.set(15,3,-20,'cartography_table')
    for x,y,z in((5,-4,3),(-5,-4,1),(1,-4,6),(-2,-4,-6),(4,-4,-5)):
        yy=T[(x,z)]+1
        while s.get(x,yy,z).split('[')[0]!='air' and yy<4: yy+=1
        s.set(x,yy,z,'stone'); mark('uran',x,yy,z)
    for x,z in((8,5),(-4,8),(-6,-8),(4,-8)):
        yy=T[(x,z)]+1
        while s.get(x,yy,z)!='air' and yy<4: yy+=1
        mark('mob',x,yy,z)
def kolos(s):
    # poklad uvnitř podstavce, vchod zezadu
    s.box(-4,0,-3,4,2,6,'air'); s.box(-5,-1,-4,5,-1,7,'mossy_stone_bricks'); s.box(-1,0,7,1,2,13,'air'); s.box(-2,0,7,-2,2,11,'stone_bricks'); s.box(2,0,7,2,2,11,'stone_bricks'); s.box(-2,3,7,2,3,11,'stone_bricks')
    for x in(-4,4):
        for z in(-3,6): s.box(x,0,z,x,2,z,'chiseled_stone_bricks')
    chest(s,0,0,-3,'south',lv='2'); chest(s,-4,0,1,'east'); chest(s,4,0,2,'west'); s.set(-2,2,0,'soul_lantern[hanging=true]'); s.set(2,2,3,'soul_lantern[hanging=true]')
    s.set(0,0,-17,'polished_blackstone'); s.set(0,1,-17,'lodestone'); s.set(-1,0,-17,'campfire'); s.set(1,0,-17,'campfire'); mark('obet',0,1,-17); mark('boss',0,0,-20)
FIX=dict(lod=lod,observator=observator,mlyn=mlyn,strom=strom,leviatan=leviatan,ledova=ledova,kopule=kopule,houby=houby,krater=krater,kolos=kolos)
WATERLOG=('_coral','sea_pickle')
def states(s,name):
    B={k:v for k,v in s.b.items() if v}; al={**s.g,**B}; g=lambda x,y,z:al.get((x,y,z),'air')
    for k in list(al):
        x,y,z=k; v=al[k]; n=v.split('[')[0]; src=B if k in B else s.g
        if n in('fire','soul_fire'): al[k]=src[k]='campfire' if name in('lod',) else 'air'; continue
        if n=='vine': al[k]=src[k]='air'; continue
        if n.endswith('_leaves'): src[k]=n+'[persistent=true,distance=1]'; continue
        if n.endswith(('_fence','_wall','_pane')) or n=='iron_bars':
            c=[]
            for f,(dx,dz) in DV.items():
                m=g(x+dx,y,z+dz).split('[')[0]
                if m!='air' and (m==n or (opaque(m) and not m.endswith('_leaves')) or m.endswith('glass') and n=='iron_bars' or m.endswith(('_fence','_wall')) and n.endswith(('_fence','_wall')) and m[-5:]==n[-5:]): c.append(f)
            src[k]=n+'['+','.join(f+('=low' if n.endswith('_wall') else '=true') for f in c)+(',' if c and n.endswith('_wall') else '')+('up=true' if n.endswith('_wall') else '')+']' if c or n.endswith('_wall') else n
        if n.endswith('_door') and 'half' not in v:
            f=v.split('facing=')[1][:-1].split(',')[0]; src[k]=f'{n}[facing={f},half=lower]'
            if g(x,y+1,z).split('[')[0]!=n: B[(x,y+1,z)]=f'{n}[facing={f},half=upper]'
            else: B[(x,y+1,z)]=f'{n}[facing={f},half=upper]'
        if n in('lantern','soul_lantern') and '[' not in v and g(x,y-1,z).split('[')[0] in('air','water') and g(x,y+1,z)!='air': src[k]=n+'[hanging=true]'
        if n=='kelp' and g(x,y+1,z).split('[')[0]=='kelp': src[k]='kelp_plant'
        if n=='sea_pickle': src[k]='sea_pickle[pickles=3,waterlogged=false]'
        if n in('short_grass','fern','poppy','dandelion','allium','azure_bluet','cornflower','blue_orchid','warped_roots','red_mushroom','brown_mushroom','dead_bush','bush','moss_carpet','red_carpet') and g(x,y-1,z).split('[')[0] in('air','water'): src[k]='air'
    s.b=B
PASS=lambda n:n in('air','water','ladder','kelp','kelp_plant','seagrass','sea_pickle') or cross(n) or n.endswith(('_door','_carpet','campfire','lantern','_coral')) or n=='iron_chain'
def tops(s):
    t={}
    for (x,y,z) in s.g: t[(x,z)]=max(t.get((x,z),-99),y if full(s.g[(x,y,z)].split('[')[0]) else -99)
    return t
def reach(s,name):
    al={**s.g,**s.b}; X=max(abs(k[0]) for k in al)+2; Z_=max(abs(k[2]) for k in al)+2
    T=tops(s); nm=lambda x,y,z:(al.get((x,y,z)) or ('air' if y>T.get((x,z),-1) else 'dirt')).split('[')[0]
    swim=name=='kopule'
    ok=lambda x,y,z:PASS(nm(x,y,z)) and PASS(nm(x,y+1,z))
    st=lambda x,y,z:swim and nm(x,y,z) in('air','water') and (x,y,z) not in s.b or not PASS(nm(x,y-1,z)) or nm(x,y,z)=='ladder' or nm(x,y-1,z)=='ladder' 
    Q=collections.deque([(X,0,Z_),(-X,0,-Z_),(0,0,-Z_)]); S_=set(Q)
    while Q:
        x,y,z=Q.popleft()
        cand=[(x+dx,yy,z+dz) for dx,dz in DV.values() for yy in(y,y+1)]
        if nm(x,y,z)=='ladder' or swim: cand.append((x,y+1,z))
        cand.append((x,y-1,z))
        for c in cand:
            if c in S_ or abs(c[0])>X or abs(c[2])>Z_ or c[1]<-9 or c[1]>45 or not ok(*c): continue
            if c[1]==y+1 and c[0:3:2]!=(x,z) and not PASS(nm(x,y+2,z)): continue
            if c[1]>y and not st(*c) : continue
            if c[1]==y and not st(x,y,z): continue   # ve vzduchu jen padá
            S_.add(c); Q.append(c)
    return S_
import nove; FIX.update(nove.fix(sys.modules[__name__])); ONLY=[a for a in sys.argv[1:] if a[0]!='-']
for n,f,_,_ in ten.T+nove.T:
    if ONLY and n not in ONLY: continue
    M=[]; globals()['M']=M; s=f(); FIX[n](s); states(s,n); R=reach(s,n)
    for m in M:
        x,y,z=m[1:]; near=any((x+dx,y+dy,z+dz) in R for dx in(-1,0,1) for dz in(-1,0,1) for dy in(-1,0,1,2))
        if not near and m[0]!='kridla': print('  !! NEDOSTUPNÉ',n,m)
        if m[0] in('mob','trader','trader2','krava','boss') and (not PASS(s.get(x,y,z).split('[')[0]) or not PASS(s.get(x,y+1,z).split('[')[0])): print('  !! ZABLOKOVANÉ',n,m,s.get(x,y,z),s.get(x,y+1,z))
    al=[(k,v,1) for k,v in s.g.items() if k not in s.b]+[(k,v,0) for k,v in s.b.items() if v]
    pal=sorted({v for _,v,_ in al}); ix={v:i for i,v in enumerate(pal)}; al.sort(key=lambda a:(a[0][1],a[0][0],a[0][2]))
    rad=max(math.hypot(k[0],k[2]) for k,_,_ in al)
    d=struct.pack('>HH',len(pal),len(M))
    for p in pal: b=p.encode(); d+=struct.pack('>H',len(b))+b
    for m in M: b=m[0].encode(); d+=struct.pack('>H',len(b))+b+struct.pack('>bbb',*m[1:])
    d+=struct.pack('>i',len(al))+b''.join(struct.pack('>bbbHb',*k,ix[v],q) for k,v,q in al)
    gzip.open(OUT+n+'.bin','wb').write(d); print(n,'bloků',len(al),'poloměr %.1f'%rad,'výška',max(k[1] for k,_,_ in al),'značky',collections.Counter(m[0] for m in M))
    if '-r' in sys.argv: render(s,f'/tmp/str/x_{n}.png',yaw=22,pitch=26)
