import sys; sys.path.insert(0,'/tmp/str')
from vox import *
sin,cos,pi=math.sin,math.cos,math.pi
SB=mix(('stone_bricks',60),('cracked_stone_bricks',14),('mossy_stone_bricks',14),('andesite',8)); DB=mix(('deepslate_bricks',60),('cracked_deepslate_bricks',20),('polished_deepslate',20)); GR=lambda x,y,z:'grass_block'
def flora(d,*p):
    def f(x,z):
        v=h(x,9,z)
        if v<d: return p[int(h(x,3,z)*len(p))%len(p)]
    return f
def ship():
    s=S()
    def frame(yaw,tilt): return rotm('y',yaw)@rotm('z',tilt)
    def part(c,R,L0,L1,prof,ca,cb):
        c=np.array(c,float); A=R.T
        for x in range(-32,33):
            for y in range(-6,24):
                for z in range(-28,29):
                    t,u,w=A@(np.array([x,y,z])-c)
                    if t<L0-.5 or t>L1+.5: continue
                    r=prof(t); d=math.hypot(u,w); a=math.atan2(u,w); rag=2.6*(.5+.5*math.sin(a*3+1))+1.6*h(x,y,z,3)
                    if d>r+.2 or ca and t<L0+rag or cb and t>L1-rag: continue
                    if d>r-1.05:
                        k=int(math.floor(t+100)); burn=ca and t<L0+rag+2 or cb and t>L1-rag-2
                        b='light_gray_concrete' if k%7==0 else 'white_concrete'
                        if -.2<u<1.9 and prof(t)>4 and abs(w)>2: b='gray_concrete' if k%7==0 else ('light_blue_stained_glass' if k%7 in(2,3,5,6) else 'white_concrete')
                        if -2.4<u<=-1.1 and prof(t)>4: b='red_concrete'
                        if u<-4.2: b='gray_concrete'
                        if burn: b=['black_concrete','gray_concrete','magma_block','black_concrete'][int(h(x,y,z,5)*4)%4]
                        s.set(x,y,z,b)
                    elif -2.6<u<=-1.6: s.set(x,y,z,'smooth_stone')
                    elif u<=-2.6: s.set(x,y,z,'gray_concrete')
                    else: s.set(x,y,z,'air')
    nose=lambda t:6 if t>-9 else 6*math.sqrt(max(0,1-((-9-t)/10.5)**2)); R=frame(-.22,.12); c=np.array([-10,4.0,3.]); part(c,R,-19,7,nose,0,1)
    for sg in(1,-1):
        for i in range(4): p=c+R@np.array([-14+i,2.3-i*.05,sg*(1.2+i*.75)]); s.line(p,p,1.0,'black_stained_glass' if 0 else 'light_blue_stained_glass',over=True) if (int(p[0]),int(p[1]),int(p[2])) in s.b else None
    R2=frame(.34,-.09); c2=np.array([14,5.2,-4.]); body=lambda t:6 if t<5 else 6-(t-5)*.22; part(c2,R2,-8,10,body,1,0); P=lambda *q:c2+R2@np.array(q,float)
    s.tube(P(10,0,0),P(11,0,0),4.6,'gray_concrete')
    for a in(.5,2.6,4.7): v,w=2.7*sin(a),2.7*cos(a); s.tube(P(11,v,w),P(15,v,w),1.5,'light_gray_concrete',2.3); s.tube(P(15,v,w),P(16,v,w),2.4,'black_concrete',2.4,1.6); s.tube(P(14.6,v,w),P(15.4,v,w),1.5,'shroomlight')
    def plate(o,ux,uz,n,ln,off,m):   # křídlo: lichoběžník bez děr
        for i in np.arange(0,n,.45):
            for j in np.arange(0,ln-i*.62,.45):
                p=P(*(np.array(o)+np.array(ux)*(j+i*off)+np.array(uz)*i)); q=P(*(np.array(o)+np.array(ux)*(j+i*off)+np.array(uz)*i-np.array([0,.6,0] if uz[1]<.5 else [0,0,.6]))); b='red_concrete' if i>n-2.4 or j<1 else 'light_gray_concrete' if int(i)%4==0 else m; s.set(*p,b); s.set(*q,b)
    plate((-3,-1,5.6),(1,0,0),(0,.05,1),13,11,.55,'white_concrete'); plate((-3,-1,-5.6),(1,0,0),(0,.05,-1),13,11,.55,'white_concrete'); plate((2,5.5,.3),(1,0,0),(0,1,0),9,8,.6,'white_concrete')
    for i in range(60):
        x,z=int(h(i,1)*56-28),int(h(i,2)*36-18); 
        if (x,0,z) in s.b or abs(z)>12: continue
        s.set(x,0,z,['iron_block','gray_concrete','white_concrete','magma_block','light_gray_concrete'][i%5]); i%5==3 and s.set(x,1,z,'fire')
    tr=lambda x,z:abs(z+x*.22-.5)
    s.ground(31,lambda x,y,z:mix(('coarse_dirt',5),('magma_block',.35),('gravel',2),('dirt',2))(x,y,z) if tr(x,z)<8.5+2*h(x,0,z) and x<26 else 'grass_block',dy=lambda x,z:-max(0,2.4-tr(x,z)*.3) if x<27 else 0,dec=lambda x,z:None if tr(x,z)<10 else flora(.12,'short_grass','fern')(x,z)); return s
def obs():
    s=S(); s.cyl(0,0,9,0,0,DB); s.cyl(0,0,8,1,1,SB)
    s.cyl(0,0,7,2,15,lambda x,y,z:'chiseled_stone_bricks' if y==8 else 'polished_deepslate' if y in(3,9) else SB(x,y,z),True); s.cyl(0,0,6,2,14,'air'); s.cyl(0,0,6,8,8,'spruce_planks'); s.cyl(0,0,6,2,2,'spruce_planks')
    for i in range(8):
        a=i*pi/4+pi/8; 
        for y in range(0,14): r=9.2-y*.17; s.line((7*cos(a),y,7*sin(a)),(r*cos(a),y,r*sin(a)),.4,DB)
        a=i*pi/4
        for y in(4,5,6,11,12,13): s.set(7*cos(a),y,7*sin(a),'light_blue_stained_glass' if y%7 not in(4,) else 'chiseled_stone_bricks')
        s.set(8*cos(a),7,8*sin(a),'lantern')
    s.cyl(0,0,9.6,15,15,'spruce_planks'); s.cyl(0,0,9.6,16,16,'spruce_fence',True); s.cyl(0,0,8,16,17,lambda x,y,z:'waxed_cut_copper' if y==16 else 'waxed_oxidized_cut_copper',True); s.cyl(0,0,7,15,17,'spruce_planks'); s.cyl(0,0,7,16,17,'air')
    CU=mix(('waxed_oxidized_copper',8),('waxed_oxidized_cut_copper',3))
    def rib(x,z): r=max(1,math.hypot(x,z)); a=math.atan2(z,x)/(pi/5); return abs(a-round(a))*pi/5*r<.62
    s.ell(0,18,0,8,8,8,lambda x,y,z:'waxed_cut_copper' if rib(x,z) and math.hypot(x,z)>2 else CU(x,y,z),True,lambda x,y,z:y>=18 and not(abs(x-z)<3.4 and x+z<1))
    d=np.array([-1,1.05,-1.])/1.76; p=np.array([2,18.5,2.]); Q=lambda k:p+d*k; TB=s.tube
    TB(Q(-3),Q(0),1.4,'polished_blackstone'); TB(Q(0),Q(9),2.2,'waxed_cut_copper'); TB(Q(9),Q(10),2.6,'gold_block'); TB(Q(10),Q(16),1.9,'waxed_copper_block'); TB(Q(16),Q(17),2.4,'gold_block'); TB(Q(17),Q(19),2.8,'waxed_cut_copper'); TB(Q(19.4),Q(20),2.8,'gold_block',2.8,1.9); TB(Q(19.2),Q(19.6),1.9,'light_blue_stained_glass'); TB(Q(18.3),Q(18.6),1.8,'sea_lantern')
    s.box(1,17,1,3,18,3,'polished_blackstone')
    # přístavek
    s.box(8,0,-4,15,0,4,DB); s.box(9,1,-3,14,5,3,lambda x,y,z:'stripped_spruce_log' if (x in(9,14) and z in(-3,3)) else 'white_terracotta' if y>2 else SB(x,y,z)); s.box(9,1,-2,13,5,2,'air')
    for i in range(5):
        for x in range(8,17): s.set(x,5+i,-4+i,'dark_oak_stairs[facing=south]'); s.set(x,5+i,4-i,'dark_oak_stairs[facing=north]')
        s.box(14,5,-4+i+1,14,5+i,4-i-1,'white_terracotta')
    s.box(8,9,0,16,9,0,'dark_oak_slab'); s.box(14,2,-1,14,3,1,'yellow_stained_glass'); s.set(11,3,-3,'yellow_stained_glass'); s.set(12,3,-3,'yellow_stained_glass'); s.box(11,1,-4,12,1,-4,'barrel'); s.box(12,8,2,12,11,2,'bricks'); s.set(12,12,2,'campfire')
    for i in range(16):
        a=pi*.9+i*.13; r=10.2; 
        for k in(0,1): s.set((r-k)*cos(a),i if i<15 else 14,(r-k)*sin(a),'stone_brick_slab' if i%1 else 'stone_bricks')
        if i%4==1: s.box(int(round(r*cos(a))),0,int(round(r*sin(a))),int(round(r*cos(a))),i-1,int(round(r*sin(a))),'stone_brick_wall')
    s.box(-1,1,-9,1,1,-8,'stone_brick_stairs[facing=south]'); s.box(-1,2,-7,1,5,-7,SB); s.box(0,2,-7,0,4,-7,'air')
    s.ground(20,GR,dy=lambda x,z:-max(0,(math.hypot(x,z)-14))*.35-.0,dec=flora(.14,'short_grass','poppy','cornflower','fern')); return s
def mill():
    s=S(); CO=mix(('cobblestone',5),('mossy_cobblestone',3),('stone_bricks',2))
    for y in range(0,20):
        r=6.4-y*.14; st=y<7
        for x in range(-8,9):
            for z in range(-8,9):
                d=max(abs(x),abs(z),(abs(x)+abs(z))*.72)
                if d<=r+.3:
                    if d<=r-.75: s.set(x,y,z,'spruce_planks' if y in(0,7,13) else 'air')
                    else:
                        cor=abs(abs(x)-abs(z)*.39)<.9 and abs(z)>abs(x) or abs(abs(z)-abs(x)*.39)<.9 and abs(x)>abs(z)
                        s.set(x,y,z,CO if st else 'stripped_dark_oak_log' if cor or y in(7,13,19) else 'white_terracotta' if h(x,y,z)>.12 else 'light_gray_terracotta')
    for i in range(8):
        r=6-i*.8
        for x in range(-8,9):
            for z in range(-8,9):
                d=max(abs(x),abs(z),(abs(x)+abs(z))*.72)
                if r-1.6<d<=r+.3: s.set(x,20+i,z,mix(('dark_prismarine',6),('waxed_oxidized_cut_copper',4))(x,i,z))
    s.box(0,28,0,0,30,0,'lightning_rod'); s.set(0,28,0,'gold_block')
    # hřídel + lopatky
    s.tube((0,17,-3),(0,17,-9),.9,'stripped_dark_oak_wood'); s.box(-1,16,-9,1,18,-9,'waxed_copper_block'); s.set(0,17,-10,'gold_block')
    for k in range(4):
        dx,dy=[(1,0),(0,1),(-1,0),(0,-1)][k]; px,py=-dy,dx; ax='x' if dx else 'y'
        for i in range(2,15): s.set(dx*i,17+dy*i,-9,'stripped_dark_oak_log[axis=%s]'%ax)
        for i in range(4,15):
            for j in(1,2,3,4): s.set(dx*i+px*j,17+dy*i+py*j,-9,'dark_oak_planks' if j==4 or i in(4,14) else 'white_wool' if i not in(9,) else 'dark_oak_planks')
        for j in(1,2,3): s.set(dx*(6+j)+px*j,17+dy*(6+j)+py*j,-9,'red_wool')
    def gear(cx,cy,cz,r,ax,n,m,hub):
        for u in range(-int(r)-2,int(r)+3):
            for v in range(-int(r)-2,int(r)+3):
                d=math.hypot(u,v); a=math.atan2(v,u); tooth=(a*n/(2*pi))%1<.5
                if d<=r+.3 and (d>r-1.6 or abs(u)<.6 or abs(v)<.6 or d<1.7) or tooth and d<=r+1.5 and d>r:
                    b=hub if d<1.7 else m
                    if ax=='z': s.set(cx+u,cy+v,cz,b)
                    else: s.set(cx,cy+v,cz+u,b)
    gear(8,9,0,5,'x',12,mix(('waxed_copper_block',3),('waxed_cut_copper',2),('waxed_exposed_copper',1)),'gold_block'); s.line((5,9,0),(9,9,0),.4,'stripped_dark_oak_wood'); gear(8,1.5,9,4,'x',10,mix(('waxed_weathered_copper',3),('waxed_exposed_cut_copper',2)),'iron_block'); s.line((7,1.5,9),(12,1.5,9),.4,'stripped_dark_oak_wood'); s.box(12,0,8,13,3,10,CO)
    s.box(-1,1,-6,1,4,-6,'stripped_dark_oak_log'); s.box(0,1,-6,0,3,-6,'air'); s.set(0,1,-7,'cobblestone_stairs[facing=south]'); s.set(0,0,-7,'cobblestone'); s.set(0,0,-8,'cobblestone_stairs[facing=south]')
    for x,z in((-3,-6),(3,-6),(6,-3),(6,3),(-6,0)): s.set(x,4,z,'yellow_stained_glass'); s.set(x,3,z,'yellow_stained_glass')
    for x,z in((-3,-5),(3,-5)): s.box(x,10,z,x,11,z,'yellow_stained_glass')
    s.set(-2,4,-7,'lantern'); s.set(2,4,-7,'lantern'); s.cyl(0,0,7,13,13,lambda x,y,z:'dark_oak_slab[type=top]' if math.hypot(x,z)>5.5 else None)
    for i in range(5): x,z=-9-i%3*2,-6+i*2; s.set(x,0,z,'hay_block'); (i%2 and s.set(x,1,z,'hay_block'))
    for z in range(-10,11):
        for x in range(-18,-13): s.g[(x,0,z)]='hay_block' if 0 else 'bush'
    s.ground(20,lambda x,y,z:'dirt_path' if abs(x)<1.6 and z<-6 else 'farmland' if 0 else 'grass_block',dec=flora(.16,'short_grass','poppy','dandelion','azure_bluet')); return s
def tree():
    s=S(); LG=mix(('oak_wood',6),('stripped_oak_wood',.6),('dark_oak_wood',2)); LV=mix(('oak_leaves',7),('azalea_leaves',2),('flowering_azalea_leaves',1.6)); LV2=mix(('jungle_leaves',3),('oak_leaves',5),('azalea_leaves',1))
    s.curve([(0,-1,0),(1.5,9,.5),(-1.5,17,-.5),(0,25,0)],5.2,LG,2.6)
    for i in range(9): a=i*2*pi/9+.3; L=9+4*h(i); s.curve([(3*cos(a),5,3*sin(a)),(7*cos(a),3.5,7*sin(a)),(L*cos(a+.2),-1.4,L*sin(a+.2))],1.7,LG,.7)
    B_=[(0.3,14,13,20,4.6),(1.7,16,12,23,4.4),(2.9,13,14,19,4.8),(4.1,17,12,24,4.6),(5.3,15,13,21,4.8),(0,22,1,31,6.5)]
    for a,y0,L,y1,r in B_:
        e=(L*cos(a),y1,L*sin(a)); s.curve([(1.5*cos(a),y0,1.5*sin(a)),(L*.6*cos(a),y0+1,L*.6*sin(a)),e],1.7,LG,.8)
        for k in range(5): q=(e[0]+(h(k,a*9)-.5)*7,e[1]+(h(k,a*9,1)-.2)*3.4,e[2]+(h(k,a*9,2)-.5)*7); rr=r*(.72+.4*h(k,a*9,4)); s.ell(*q,rr,rr*.62,rr,LV if k%2 else LV2,True,lambda x,y,z:h(x,y,z,2)>.07,False)
        for k in range(6): x,z=int(e[0]+(h(k,a*7,8)-.5)*8),int(e[2]+(h(k,a*7,9)-.5)*8); y=int(e[1]); 
        y=int(y1-r*.62-1); s.set(e[0],y+1,e[2],'iron_chain'); s.set(e[0],y,e[2],'iron_chain'); s.set(e[0],y-1,e[2],'lantern')
    # dveře a okna v kmeni
    s.ell(0,2,-1,3,3.2,3,'air'); s.cyl(0,-1,3,-1,-1,'oak_planks'); s.box(-1,0,-6,1,3,-3,'air'); 
    for x in(-2,2): s.box(x,0,-5,x,3,-5,'stripped_oak_log')
    s.box(-2,4,-5,2,4,-5,'stripped_oak_log[axis=x]'); s.set(-2,3,-6,'lantern'); s.set(2,3,-6,'lantern')
    for a,y in((.9,8),(3.4,7),(5.0,10),(2.2,11)): s.line((4*cos(a),y,4*sin(a)),(5*cos(a),y,5*sin(a)),1,'yellow_stained_glass')
    # domečky na plošinách
    for a,y,R in((3.95,9,10),(5.6,11,10),(.6,8,10)):
        cx,cz=int(R*cos(a)),int(R*sin(a)); s.cyl(cx,cz,4,y,y,'spruce_planks'); s.cyl(cx,cz,4,y+1,y+1,'spruce_fence',True); s.line((4*cos(a),y-5,4*sin(a)),(cx,y-1,cz),.9,LG); s.line((3*cos(a),y,3*sin(a)),(cx,y,cz),1,'spruce_planks')
        s.cyl(cx,cz,2.6,y+1,y+4,lambda x,yy,z:'stripped_birch_log' if (x+z)%4==0 else 'birch_planks',True); s.cyl(cx,cz,1.7,y+1,y+4,'air'); s.set(cx,y+2,cz-3,'yellow_stained_glass'); s.set(cx-3,y+2,cz,'yellow_stained_glass'); s.set(cx+3,y+2,cz,'yellow_stained_glass')
        for i,r in enumerate((4,3,2,1)): s.cyl(cx,cz,r,y+5+i,y+5+i,mix(('red_terracotta',3),('orange_terracotta',2),('brown_terracotta',1)),i<3,1.6)
        s.set(cx,y+9,cz,'lantern'); s.box(cx,y+1,cz-2,cx,y+2,cz-2,'air') if 0 else None
    s.ground(20,lambda x,y,z:'podzol' if h(x,0,z)<.35 and math.hypot(x,z)<13 else 'moss_block' if h(x,2,z)<.2 else 'grass_block',dec=flora(.22,'short_grass','fern','blue_orchid','allium','red_mushroom')); return s
def leviathan():
    s=S(); BO=mix(('bone_block[axis=x]',9),('smooth_quartz' if 0 else 'calcite',.9)); BV=lambda x,y,z:'bone_block'; N=9
    P=lambda t:np.array([-27+40*t,1.5+9.5*sin(pi*min(1,.06+t*.93))**.8-(2 if t>.9 else 0),4.5*sin(t*4.2-.8)])
    L=[P(i/160) for i in range(161)]
    for i,p in enumerate(L):
        t=i/160; r=.5+1.0*min(1,t*4); s.line(p,p,r if i%5 else r+.35,BO)
        if i%7==3 and t>.06: 
            H=1.6+2.6*sin(t*pi)
            for k in range(int(H*2)): s.set(p[0]-k*.22,p[1]+r+k*.5,p[2],BV); 
    for i in range(N):
        t=.27+i*.066; p=P(t); w=3.2+5.2*sin(pi*(.16+i*.085))
        for sg in(1,-1):
            full_=(i,sg) not in((2,-1),(6,1),(7,1)); a=[p,p+(0,1.6,sg*w*.95),p+(-.6,-p[1]*.35,sg*w*1.45),(p[0]-1.2,-1,p[2]+sg*w*.85)]
            if full_: s.curve(a,.8,BV,.45,n=30)
            else: s.curve([a[0],a[1],p+(-.4,.4,sg*w)],.8,BV,.45)
        for z in(-1,1): s.set(p[0],p[1]-1,p[2]+z,BV)
    hx,hy,hz=P(1.0); hx+=6; hy=4.6; SK=lambda x,y,z:'bone_block' if h(x,y,z)>.06 else 'calcite'
    s.curve([P(1),(hx-4,hy+3,hz),(hx-2,hy+1,hz)],1.5,BO)
    for x in range(int(hx-5),int(hx+14)):      # lebka: široká vzadu, zúžený čumák
        t=(x-(hx-5))/18; w=4.4-2.4*max(0,t-.25)/.75; top=hy+3.6-4.2*max(0,t-.3)/.7+(.8 if .22<t<.42 else 0); bot=hy-1
        for z in range(int(hz-w-1),int(hz+w+2)):
            dz=abs(z-hz)
            if dz>w+.3: continue
            tt=top-(dz/w)**2*1.4
            for y in range(int(bot),int(round(tt))+1): s.set(x,y,z,SK)
    for sg in(1,-1):
        zz=hz+sg*3.6; s.ell(hx+1.5,hy+1.6,zz,2.1,1.5,1.7,'air'); s.set(hx+1.5,hy+1,hz+sg*1.9,'soul_lantern'); s.box(int(hx+10),int(hy),int(round(hz+sg*1.2)),int(hx+11),int(hy),int(round(hz+sg*1.2)),'air')
        s.curve([(hx-3,hy-1,hz+sg*4),(hx+3,0,hz+sg*4.4),(hx+12,1.2,hz+sg*1.8)],.9,SK,.7)
        s.curve([(hx-3,hy+3,hz+sg*3),(hx-7,hy+6,hz+sg*5),(hx-14,hy+6.5,hz+sg*5.5)],1.25,SK,.45); s.curve([(hx-1,hy+3.6,hz+sg*1.6),(hx-4,hy+7,hz+sg*2),(hx-8,hy+8.5,hz+sg*2)],.8,SK,.4)
        for k in range(7):
            x=hx+3+k*1.5; w=4.4-2.4*max(0,(x-(hx-5))/18-.25)/.75; s.set(x,hy-2,hz+sg*(w-.3),'smooth_quartz'); k%2 or s.set(x,hy-3,hz+sg*(w-.3),'smooth_quartz')
    def tent(cx,cz,c,w=3,l=6):
        for i in range(w+1):
            for z in range(-l//2,l//2+1): b=c if (z+20)%3 else 'white_wool'; s.set(cx-w+i,i,cz+z,b); s.set(cx+w-i,i,cz+z,b)
        s.set(cx,w+1,cz-l//2-1,'stripped_acacia_log[axis=z]'); s.set(cx,w+1,cz+l//2+1,'stripped_acacia_log[axis=z]')
        for z in(-l//2,l//2): s.box(cx,0,cz+z,cx,w,cz+z,'acacia_fence')
        s.box(cx-1,0,cz-1,cx-1,0,cz+1,'red_carpet'); s.set(cx+1,0,cz+1,'barrel')
    tent(-13,-15,'red_wool'); tent(-3,-18,'orange_wool'); s.set(-7,0,-14,'campfire')
    for x,z in((-8,-12),(-5,-13),(-7,-16)): s.set(x,0,z,'stripped_acacia_log[axis=x]')
    for x,z in((3,-15),(4,-15),(3,-14),(-18,-12)): s.set(x,0,z,'barrel')
    s.set(3,1,-15,'barrel'); s.box(-9,0,-10,-9,2,-10,'acacia_fence'); s.set(-9,3,-10,'lantern')
    for x,z,H in((-22,-12,3),(15,-13,2),(-14,15,4),(8,16,3),(22,11,2)): s.box(x,0,z,x,H-1,z,'cactus')
    s.ground(30,mix(('sand',14),('smooth_sandstone',1.2)),'sandstone',dy=lambda x,z:1.3*sin(x*.16+.6)*cos(z*.14)-.5 if abs(z)>9 or 1 else 0,dec=flora(.025,'dead_bush')); return s
def ice():
    s=S(); IC=mix(('packed_ice',6),('blue_ice',3),('snow_block',1.6)); BI=mix(('blue_ice',5),('packed_ice',2)); W=lambda x,y,z:'packed_ice' if y==5 else 'polished_diorite' if y==0 or h(x,y,z)<.10 else 'snow_block'
    def crystal(p,q,r,m=IC): s.line(p,q,r,m,.35)
    crystal((0,0,0),(0,34,0),5.2); 
    for i in range(12): a=i*pi/6*1.0+.2; L=5+4*h(i,1); crystal((3.4*cos(a),0,3.4*sin(a)),((3.4+L)*cos(a),12+11*h(i,5),(3.4+L)*sin(a)),2.1,IC if i%3 else BI)
    s.ell(0,5,0,4,4.6,4,'air'); s.cyl(0,0,4,0,0,'polished_diorite'); s.box(-1,1,-9,1,4,0,'air'); s.box(0,1,0,0,2,0,'chiseled_quartz_block' if 0 else 'quartz_block'); s.set(0,3,0,'sea_lantern')
    for y in range(9,29,3):
        for q in range(4):
            a=y*.5+q*pi/2; r=6.5
            while r>0 and s.get(int(round(r*cos(a))),y,int(round(r*sin(a))))=='air': r-=.25
            if r>0: s.set(r*cos(a),y,r*sin(a),'sea_lantern')
    R=14
    for i in range(6):
        a=i*pi/3; x,z=R*cos(a),R*sin(a); s.cyl(x,z,2.6,0,8,W); s.cyl(x,z,3.2,9,9,'polished_diorite'); s.cyl(x,z,3.2,10,10,lambda X,Y,Z_:'diorite_wall' if (X+Z_)%2 else 'polished_diorite',True); crystal((x,9,z),(x,19,z),2.0,BI); s.box(round(x),4,round(z),round(x),5,round(z),'sea_lantern')
        b=a+pi/3; x2,z2=R*cos(b),R*sin(b)
        if i!=4:
            n=30
            for k in range(n+1):
                X,Z_=x+(x2-x)*k/n,z+(z2-z)*k/n; s.cyl(X,Z_,.7,0,5,W,over=False); s.set(X,6,Z_,'packed_ice' if k%4<2 else 'snow_block'); s.set(X,3,Z_,'blue_ice') if k%5==0 else None
    a=-pi/2; 
    for sg in(1,-1): s.cyl(3*sg,-12,1.4,0,8,W); crystal((3*sg,8,-12),(3*sg,15,-12),1.2,BI); s.set(3*sg,4,-14,'soul_lantern'); s.line((3*sg,3,-13),(8*sg if 0 else 7*sg,3,-12),.4,W); None
    s.curve([(-3,6,-12),(0,10,-12),(3,6,-12)],.9,'packed_ice'); [s.box(4*g,0,-12,7*g,5,-12,W,False) for g in(1,-1)]
    for z in range(-20,-5): s.box(-1,0,z,1,0,z,'polished_diorite' if z%4 else 'blue_ice'); 
    for x,z,H in((-18,-9,7),(18,-6,9),(-17,8,6),(16,11,8),(-9,-19,5)): crystal((x,0,z),(x+2*(h(x)-.5)*3,H,z+1),1.7,BI)
    s.ground(23,mix(('snow_block',8),('packed_ice',.6),('powder_snow',0)),'dirt',dy=lambda x,z:.8*sin(x*.2)*cos(z*.23) if math.hypot(x,z)>17 else 0); return s
def dome():
    s=S(); PR=mix(('prismarine_bricks',5),('prismarine',3),('dark_prismarine',1.5)); GL=lambda x,y,z:'light_blue_stained_glass' if h(x,y,z,3)>.15 else 'cyan_stained_glass'
    def D(cx,cz,r,brk=None,n=8):
        s.cyl(cx,cz,r+1.4,-1,-1,'dark_prismarine'); s.cyl(cx,cz,r+1.2,0,0,PR,True,2); s.cyl(cx,cz,r-1,-1,-1,mix(('moss_block',5),('grass_block',3)))
        def f(x,y,z):
            a=(math.atan2(z-cz,x-cx)/(2*pi/n))%1; w=.42/max(.35,math.hypot(x-cx,z-cz)/r)/ (r*.75)
            if brk and brk(x-cx,y,z-cz): return None
            return PR(x,y,z) if min(a,1-a)<w or y in(int(r*.5),) or math.hypot(x-cx,z-cz)<1.6 else GL(x,y,z)
        s.ell(cx,0,cz,r,r,r,f,True,lambda x,y,z:y>=0); s.line((cx,r,cz),(cx,r+4,cz),1.1,PR,.4); s.set(cx,r+5,cz,'sea_lantern')
    s.box(6,0,-2,18,4,2,PR); D(-4,0,11,lambda x,y,z:x>-1 and z<-2 and y>4 and h(x//2,y//2,z//2)<.8 and math.hypot(x-4,z+7)<7+3*h(x,y,z)); D(17,1,6,None,6)
    for x in range(6,14): 
        for y in range(1,4): s.box(x,y,-1,x,y,1,'air')
        if x%3: s.box(x,4,-1,x,4,1,'light_blue_stained_glass'); s.box(x,2,-2,x,3,-2,'light_blue_stained_glass')
    s.box(17,0,1,17,2,1,'quartz_block'); s.set(17,3,1,'sea_lantern')
    # zahrada a ruiny uvnitř
    s.curve([(-7,0,3),(-7,4,3),(-8,6,2)],.8,'stripped_warped_hyphae' if 0 else 'warped_stem'); s.ell(-8,7,2,3.2,2,3.2,mix(('warped_wart_block',5),('shroomlight',.9)))
    for x,z,H in((-1,-4,5),(1,-1,3),(-3,-7,4),(-10,-4,6),(2,4,2)): s.box(x,0,z,x,H,z,'quartz_pillar' if 0 else 'smooth_quartz'); s.set(x,H+1,z,'smooth_quartz_slab')
    s.box(-10,7,-4,-8,7,-4,'smooth_quartz'); s.cyl(-3,2,1.6,0,0,'prismarine_bricks',True); s.set(-3,0,2,'water'); s.set(-3,1,2,'sea_lantern') if 0 else None
    for i in range(26): a=h(i,3)*7; r=h(i,4)*8.5; s.set(-4+r*cos(a),0,r*sin(a),['sea_pickle','warped_roots','blue_orchid','fern','lantern'][i%5] if i%5 else 'soul_lantern',False)
    for i in range(40):
        a=h(i,1)*2*pi; r=16+9*h(i,2); x,z=int(r*cos(a)),int(r*sin(a)); c=['tube_coral_block','brain_coral_block','bubble_coral_block','fire_coral_block','horn_coral_block'][i%5]
        if math.hypot(x-17,z-1)<8 or math.hypot(x+4,z)<13: continue
        if i%3: s.ell(x,0,z,1+h(i,5),1+1.4*h(i,6),1+h(i,7),c); s.set(x,int(2+1.4*h(i,6)),z,c.replace('_block',''))
        else: s.box(x,0,z,x,int(4+6*h(i,8)),z,'kelp')
    s.ground(26,mix(('sand',7),('gravel',2),('clay',.6)),'stone',dy=lambda x,z:.9*sin(x*.2+1)*cos(z*.21) if math.hypot(x+4,z)>13 and math.hypot(x-17,z-1)>8 else 0,dec=flora(.16,'seagrass')); return s
def shrooms():
    s=S(); ST=mix(('mushroom_stem',8),('white_terracotta',1.5)); 
    def house(cx,cz,r,H,R,ch,col,dots,door=(0,-1),flat=False):
        s.cyl(cx,cz,r,0,H,ST); s.cyl(cx,cz,r+.8,0,0,'mossy_cobblestone',True); s.cyl(cx,cz,r-1,0,0,'spruce_planks'); s.cyl(cx,cz,r-1,1,H,'air'); s.cyl(cx,cz,r-1,5,5,'spruce_planks') if H>8 else None
        for x in range(cx-R-1,cx+R+2):
            for z in range(cz-R-1,cz+R+2):
                for y in range(0,ch+2):
                    d=math.sqrt(((x-cx)/(R+.3))**2+((z-cz)/(R+.3))**2+(y/(ch+.3))**2)
                    if d<=1:
                        i=(1-d)*min(R,ch)
                        if y==0 and math.hypot(x-cx,z-cz)>r-1: s.set(x,H,z,'brown_mushroom_block' if 0 else 'mushroom_stem' if (int(math.degrees(math.atan2(z-cz,x-cx)))//15)%2 else 'white_terracotta')
                        elif i<1.3:
                            a=math.atan2(z-cz,x-cx); dot=any(math.dist((x,y,z),(cx+R*.86*cos(q)*cos(p),ch*sin(p),cz+R*.86*sin(q)*cos(p)))<1.55 for q,p in dots) or (y>=ch and math.hypot(x-cx,z-cz)<1.6)
                            s.set(x,H+y,z,'white_wool' if dot else col)
                        elif y>0: s.set(x,H+y,z,'air')
        dx,dz=door; s.box(cx+dx*r-abs(dz),1,cz+dz*r-abs(dx),cx+dx*r+abs(dz),4,cz+dz*r+abs(dx),'stripped_spruce_log'); s.box(cx+dx*r,1,cz+dz*r,cx+dx*r,3,cz+dz*r,'air'); s.set(cx+dx*r,1,cz+dz*r,'spruce_door[facing=%s]'%('south' if dz<0 else 'east')) ; s.set(cx+dx*r,2,cz+dz*r,'spruce_door[facing=%s]'%('south' if dz<0 else 'east')); s.set(cx+dx*(r+1)+abs(dz)*2,3,cz+dz*(r+1)+abs(dx)*2,'lantern')
        for a in range(4):
            u,v=[(1,0),(-1,0),(0,1),(0,-1)][a]
            if (u,v)!=door:
                for q in(-1,1): s.set(cx+u*r+v*q,3,cz+v*r+u*q,'yellow_stained_glass')
            if H>8: s.set(cx+u*r,7,cz+v*r,'yellow_stained_glass'); s.set(cx+u*r,8,cz+v*r,'yellow_stained_glass')
    D1=[(i*1.05+.2,.45) for i in range(6)]+[(i*2.1+.8,.95) for i in range(3)]
    house(0,3,4,10,9,7,mix(('red_mushroom_block',9),('red_wool',2)),D1); house(-13,-4,3,5,6,4,mix(('red_mushroom_block',9),('red_terracotta',1)),D1); house(12,-6,3,6,7,3,mix(('brown_mushroom_block',9),('brown_terracotta',1.5)),[(i*1.26,.5) for i in range(5)]); house(10,11,2,4,5,3,mix(('purple_wool',5),('magenta_wool',1)),[(i*1.57+.4,.45) for i in range(4)])
    s.box(3,15,5,4,19,6,'bricks'); s.set(3,20,5,'campfire')
    for i in range(4): s.cyl(0,3,5+0*i,6,6,lambda x,y,z:'spruce_slab[type=top]' if z<3 else None,True)
    for x,z in((-6,-8),(5,-10),(-4,-13),(6,-3),(-7,1)): s.set(x,0,z,'spruce_fence'); s.set(x,1,z,'spruce_fence'); s.set(x,2,z,'lantern')
    for i in range(18):
        x,z=int(h(i,1)*38-19),int(h(i,2)*38-19)
        if (x,0,z) in s.b or math.hypot(x,z-3)<8 or abs(x)<3 and z<0: continue
        H=1+int(3*h(i,3)); s.box(x,0,z,x,H-1,z,'mushroom_stem'); c='red_mushroom_block' if i%2 else 'brown_mushroom_block'; s.box(x-1,H,z-1,x+1,H,z+1,c); s.set(x,H+1,z,c)
    s.cyl(-5,12,2.4,-1,-1,'water'); s.cyl(-5,12,3.4,0,0,lambda x,y,z:'mossy_cobblestone_slab' if h(x,0,z)<.7 else None,True)
    s.ground(21,lambda x,y,z:'dirt_path' if (abs(x+.9*sin(z*.5))<1.5 and z<-1) or (abs(z+6+.3*x*(.1))<1.2 and -11<x<10) else 'mycelium' if h(x//3,0,z//3)<.35 else 'podzol' if h(x,0,z)<.2 else 'grass_block',dec=flora(.2,'red_mushroom','brown_mushroom','fern','short_grass')); return s
def crater():
    s=S(); MC=mix(('crying_obsidian',3),('obsidian',3),('magma_block',2),('amethyst_block',3),('blackstone',2)); 
    def dy(x,z): d=math.hypot(x,z)+1.2*h(x//3,0,z//3); return -7+max(0,(d-4)*.62) if d<15.3 else max(0,3-(d-15.3)*.55) if d<21 else 0
    s.ell(0,-4,0,4.3,4,4.3,MC); 
    for i in range(12): a=i*.55; s.line((3*cos(a),-3+3*h(i),3*sin(a)),((5.5+3*h(i,2))*cos(a),-1+5*h(i,3),(5.5+3*h(i,2))*sin(a)),.8,mix(('amethyst_block',4),('purpur_block',1),('purple_stained_glass',1.5)),.35)
    WH_=mix(('white_concrete',7),('light_gray_concrete',1.4)); gy=3
    # lávka kolem kráteru
    for i in range(140):
        a=i/140*2*pi
        for r in(9.6,10.5): s.set(r*cos(a),2,r*sin(a),'smooth_stone_slab[type=top]' if i%2 else 'polished_andesite')
        s.set(8.8*cos(a),2,8.8*sin(a),'smooth_stone_slab[type=top]'); s.set(8.4*cos(a),3,8.4*sin(a),'iron_bars',False); s.set(11.3*cos(a),3,11.3*sin(a),'iron_bars',False)
    for i in range(6):
        a=i*pi/3+.26; x,z=10*cos(a),10*sin(a); s.box(round(x),-6,round(z),round(x),1,round(z),'polished_blackstone_wall' if 0 else 'gray_concrete')
        s.curve([(x,2,z),(x*.95,11,z*.95),(x*.35,11,z*.35)],.7,'yellow_concrete' if i%2 else 'black_concrete'); s.box(round(x*.35),8,round(z*.35),round(x*.35),10,round(z*.35),'iron_chain'); s.set(x*.35,7,z*.35,'end_rod'); s.set(x*.35,6,z*.35,'end_rod')
    s.cyl(0,0,3.6,11,11,'gray_concrete',True); s.cyl(0,0,2.6,11,11,'sea_lantern',True)
    def mod(x0,z0,x1,z1,H):
        s.box(x0,-1,z0,x1,2,z1,'gray_concrete'); s.box(x0,gy,z0,x1,gy+H,z1,WH_); s.box(x0+1,gy,z0+1,x1-1,gy+H-1,z1-1,'air'); s.box(x0,gy+1,z0,x1,gy+1,z1,lambda x,y,z:('yellow_concrete' if (x+z)%4<2 else 'black_concrete') if x in(x0,x1) or z in(z0,z1) else 'air')
        s.box(x0+1,gy+2,z0,x1-1,gy+3,z0,'light_blue_stained_glass'); s.box(x1,gy+2,z0+1,x1,gy+3,z1-1,'light_blue_stained_glass'); s.box(x0,gy+2,z0+1,x0,gy+3,z1-1,'light_blue_stained_glass')
        for x in(x0,x1):
            for z in(z0,z1): s.box(x,gy,z,x,gy+H,z,'gray_concrete')
        s.box(x0+1,gy+H+1,z0+1,x1-1,gy+H+1,z1-1,'smooth_stone_slab'); s.box((x0+x1)//2,gy+H-1,(z0+z1)//2,(x0+x1)//2,gy+H-1,(z0+z1)//2,'sea_lantern')
    mod(9,-21,19,-13,5); mod(-20,-6,-12,3,4); mod(-19,-17,-13,-11,3)
    s.box(-16,gy,-10,-16,gy+2,-7,'light_gray_stained_glass'); s.box(-17,gy,-10,-17,gy+2,-7,'light_gray_stained_glass')
    s.cyl(-16,-14,2,7,9,'light_blue_stained_glass'); s.ell(-16,9,-14,2.4,2,2.4,'light_blue_stained_glass')
    s.box(14,9,-17,14,17,-17,'iron_bars'); s.box(13,9,-17,13,13,-17,'iron_bars'); s.set(14,18,-17,'redstone_lamp')
    s.ell(17,11,-15,2.6,2.6,2.6,'smooth_quartz',True,lambda x,y,z:(x-17)+(y-11)*.6-(z+15)*.3<.6); s.box(17,9,-15,17,10,-15,'gray_concrete')
    for a in(-1.05,2.9,-2.4): x,z=10.5*cos(a),10.5*sin(a); s.line((x,2,z),(x*1.45,3,z*1.45),1,'polished_andesite'); 
    s.ground(25,lambda x,y,z:mix(('blackstone',3),('magma_block',.9),('basalt',2),('gravel',2),('tuff',3))(x,y,z) if math.hypot(x,z)<14 else mix(('coarse_dirt',4),('tuff',2),('gravel',1))(x,y,z) if math.hypot(x,z)<19 else 'grass_block','stone',dy=dy,depth=6,dec=lambda x,z:flora(.1,'short_grass')(x,z) if math.hypot(x,z)>20 else ('fire' if h(x,8,z)<.012 else None)); return s
def colossus():
    s=S(); K=mix(('stone_bricks',4),('stone',4),('andesite',3),('mossy_stone_bricks',2),('cobblestone',1.6),('mossy_cobblestone',1.6)); K2=mix(('polished_andesite',4),('smooth_stone',2),('andesite',3)); GO=mix(('waxed_weathered_cut_copper',3),('waxed_oxidized_cut_copper',3),('waxed_exposed_copper',1))
    for i in range(4): s.box(-13+i,i,-10+i,13-i,i,10-i,lambda x,y,z:'chiseled_stone_bricks' if h(x,y,z)<.05 else K(x,y,z))
    for i in range(4): s.box(-3,i,-14+i,3,i,-10+i,'stone_brick_stairs[facing=south]' if 0 else K); s.box(-2,i,-14+i,2,i,-14+i,'stone_brick_stairs[facing=south]')
    Y=4
    for sg in(1,-1):
        s.curve([(3.5*sg,Y+2,3),(12.5*sg,Y+2,0),(10*sg,Y+1.3,-6),(1.5*sg,Y+1.4,-7)],2.7,K,2.0)   # zkřížené nohy
        s.line((10.5*sg,Y+4.4,-1),(11*sg,Y+4.4,-1.6),1.6,GO); 
        s.curve([(6.6*sg,Y+16,2),(11.5*sg,Y+14,1),(10.5*sg,Y+7.5,-1)],2.4,K,2.0); s.curve([(10.5*sg,Y+7.6,-1),(8*sg,Y+6,-6),(2.6*sg,Y+7,-8.5)],2.0,K,1.6); s.ell(7.2*sg,Y+17,2,3.6,2.6,3.4,GO); s.curve([(9.4*sg,Y+7,-3.4),(7.2*sg,Y+6.2,-6.4)],2.4,GO,2.2)
        s.line((2.4*sg,Y+7.4,-9),(.6*sg,Y+6.7,-10.2),1.3,K)
    s.ell(0,Y+5,3,6.6,5,5,K); s.ell(0,Y+12,2.6,6.6,6.4,4.6,K); s.ell(0,Y+13,0,4.4,3.6,2.6,K2); s.ell(0,Y+9.6,-1,1.6,1.6,1.4,'sea_lantern'); s.cyl(0,3,2.4,Y+17,Y+19,K)
    s.box(-6,Y+3,-3,6,Y+3,7,GO,False); s.ell(0,Y+3.6,3,6.9,1.1,5.3,GO)
    HY=Y+22; s.ell(0,HY,1.6,4.6,4.8,4.4,K); s.box(-3,HY-3,-3,3,HY+1,-2,K2); s.box(-4,HY+2,-4,4,HY+3,-2,K); s.box(-1,HY-2,-4,1,HY+1,-4,K2); s.box(-1,HY-1,-5,1,HY-1,-5,'stone_brick_slab'); 
    for sg in(1,-1): s.box(2*sg,HY,-3,3*sg,HY+1,-3,'shroomlight'); s.box(2*sg,HY,-4,3*sg,HY+1,-4,'air'); s.box(5*sg,HY-2,0,5*sg,HY+2,3,GO); s.curve([(4*sg,HY+3,1),(7*sg,HY+6,1),(6.5*sg,HY+9.5,1)],1.1,GO,.4)
    s.box(-3,HY-3,-4,3,HY-3,-4,'stone_brick_slab[type=top]'); s.box(-2,HY-4,-3,2,HY-4,-2,K); s.ell(0,HY+4.4,1.6,3.6,1.4,3.6,GO); s.line((0,HY+5,0),(0,HY+8,.6),.9,'gold_block',.4); s.set(0,HY+3,-4,'gold_block')
    s.cyl(0,-10,2.2,Y+5,Y+5,'polished_blackstone'); s.cyl(0,-10,2.4,Y+6,Y+6,'polished_blackstone',True); s.cyl(0,-10,1.3,Y+6,Y+6,'magma_block'); 
    for x,z in((0,-10),(1,-10),(-1,-10),(0,-9),(0,-11)): s.set(x,Y+7,z,'fire')
    s.set(0,Y+8,-10,'fire'); s.box(-1,0,-9,1,3,-6,'air') if 0 else None
    for i in range(150):   # mech a popínavky
        x,z=int(h(i,1)*26-13),int(h(i,2)*22-10); ys=[y for (a,y,b) in s.b if a==x and b==z and s.b[(a,y,b)]!='air'] 
        if ys and max(ys)<HY+5:
            t=max(ys)
            if s.b[(x,t,z)] in('magma_block','polished_blackstone','fire','gold_block'): continue
            s.set(x,t+1,z,'moss_carpet') if i%3 else (s.set(x,t,z,'moss_block'),s.set(x,t+1,z,'fern'))
    for sx in(-8,8):
        s.box(sx,4,-9,sx,6,-9,'polished_blackstone_wall' if 0 else 'stone_brick_wall'); s.set(sx,7,-9,'campfire')
    for i,(x,z) in enumerate(((-17,-9),(17,-8),(-16,9),(15,12))): s.box(x-1,0,z-1,x+1,0,z+1,K); s.box(x,1,z,x,[6,3,4,7][i],z,'polished_andesite'); s.set(x,[7,4,5,8][i],z,'stone_brick_slab')
    s.ground(22,lambda x,y,z:'moss_block' if h(x//2,0,z//2)<.25 else 'grass_block' if abs(x)>2 or z>-10 else 'mossy_cobblestone',dec=flora(.2,'short_grass','fern','fern','azure_bluet')); return s
T=[('lod',ship,22,24),('observator',obs,30,22),('mlyn',mill,22,20),('strom',tree,30,20),('leviatan',leviathan,18,24),('ledova',ice,16,24),('kopule',dome,32,30),('houby',shrooms,28,30),('krater',crater,30,38),('kolos',colossus,24,20)]
if __name__=='__main__':
    for n,f,yw,pt in T:
        if len(sys.argv)>1 and n not in sys.argv[1:]: continue
        s=f(); im=render(s,f'/tmp/str/{n}.png',yaw=yw,pitch=pt,bg=((30,80,130),(60,130,165)) if n=='kopule' else ((120,165,225),(205,225,240))); print(n,sum(v!='air' for v in s.b.values()))
