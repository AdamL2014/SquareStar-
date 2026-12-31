# Velká brána parku: věže z kamene a kulatiny, trám s cedulí a dvoukřídlá vrata. Každý díl má 3×3 bloky (48 px), hustota jako vanilla (K=1), předek = -z.
# python3 brana.py <složka s vanilla texturami block/> [nahled.png]
import sys,os; _v=sys.argv; exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'nabytek.py')).read().split('# --- sezení')[0])
P_=[]
def b(id): q=It(id,K=1,disp=D(ITEM,gui=rs((20,205,0),.33))); q.maxs=1.4; P_.append(q); return q
f=lambda n,mul=None,**k: V(n,mul=mul,edge=0,**k)
ST=f('stone_bricks'); MO_=f('mossy_stone_bricks'); CR=f('cracked_stone_bricks'); CO=f('cobblestone',mul='#c8c8cc'); LG=V('stripped_dark_oak_log','dark_oak_log_top',edge=0); BR=V('dark_oak_log','dark_oak_log_top',edge=0); PLK=f('dark_oak_planks'); SPK=f('spruce_planks',mul='#d8c8b0'); IR=f('iron_block',mul='#6a6e78'); IR2=f('iron_block',mul='#9aa0aa'); AMB=f('honeycomb_block',mul='#ffd070',glow=1); FL=f('orange_concrete',mul='#ffc040',glow=1); FL2=f('yellow_concrete',mul='#fff0a0',glow=1); LEAF=f('green_wool',mul='#8fd070'); LEAF2=f('green_wool',mul='#6aa850'); BONE=V('bone_block_side','bone_block_top',edge=0)
def claw(q,x,y,z,m): [q.box(x+i*3.2,y-i*1.2,z,1.4,13-i*1.6,.5,m,('z',-14,(x+i*3.2,y,0))) for i in range(3)]
def corner(q,y,h): [q.box(x,y,z,5,h,5,BR) for x in(-17,12) for z in(-17,12)]
def vine(q,x,y,h,z=-16.6): q.box(x,y,z,3,h,.8,LEAF); q.box(x+1.4,y-4,z+.1,2,6,.7,LEAF2); q.box(x-1.4,y+h*.4,z+.15,2,h*.4,.6,LEAF2)
q=b('brana_vez0'); q.c(-16,34,4,34,CO); q.c(-12,30,36,30,ST); q.c(24,31,8,31,MO_); corner(q,-12,44); q.c(-12,33,3,33,CO); q.c(10,33.4,2.4,33.4,IR); [q.box(x,10.3,z,1.8,1.8,.7,IR2) for x in(-9,-1,7) for z in(-17.2,16.5)]; vine(q,8,-10,24,-15.7); vine(q,-11,-12,12,-15.6); q.box(-8,-8,-15.5,12,6,.6,CR); q.box(-3,18,15,9,6,.6,CR)
q=b('brana_vez1'); q.c(-16,30,48,30,ST); corner(q,-16,48); [q.c(y,33.4,2.4,33.4,IR) for y in(-10,22)]; q.box(-7,-2,-15.6,14,20,1,PLK); claw(q,-6,2,-16,BONE); q.box(4,-14,-15.5,7,5,.6,CR); vine(q,-10,20,10,-15.6); q.box(-8,-2,15,16,20,.6,MO_)
q=b('brana_vez2'); q.c(-16,30,26,30,ST); corner(q,-16,30); q.c(8,35,4,35,LG); q.c(12,38,3,38,PLK); [q.box(x,15,z,6,5,6,ST) for x in(-18,-3,12) for z in(-18,12)]; [q.box(x,15,-3,6,5,6,ST) for x in(-18,12)]; q.c(15,18,3,18,IR); q.c(18,13,3,13,IR2); q.c(20.6,9,5,9,FL); q.c(24,6,5,6,FL2,('y',45,(0,0,0))); q.c(27,3,4,3,FL2); q.box(-5,-8,-15.8,10,10,1,IR); q.box(-3.6,-6.6,-16.2,7.2,7.2,.8,AMB); q.box(-.6,-6.6,-16.5,1.2,7.2,.5,IR); q.box(-3.6,-3.6,-16.5,7.2,1.2,.5,IR); vine(q,-12,-6,14,-15.6)
q=b('brana_tram'); [q.box(-24,y,-8,48,6,16,LG(rot=1)) for y in(-16,14)]; q.box(-24,-10,-5,48,24,10,PLK); [q.box(x,-10,z,4,24,1.4,BR) for x in(-24,20) for z in(-6.2,4.8)]; q.box(-24,20,-9,48,2.4,18,SPK); [q.box(x,22,-2,3,6-abs(i-2)*1.2,4,BONE) for i,x in enumerate((-20,-11,-1.5,8,17))]; [q.box(x,-15,z,2,4,.6,IR2) for x in(-18,-1,16) for z in(-8.5,7.9)]; q.box(-24,-16.0,-9,48,1.6,18,IR)
def door(id,y0,h,top):
    q=b(id)
    for i in range(6): q.box(-24+i*8,y0,-3,7.7,h,6,PLK if i%2 else SPK)
    [q.box(-24,y,-4,48,3.4,8,IR) for y in(-10,8,24)]; [q.box(x,y+.8,z,1.8,1.8,.7,IR2) for y in(-10,8,24) for x in(-21,-13,-5,3,11,19) for z in(-4.5,3.8)]; q.box(-24,y0,-3.6,3,h,7.2,LG); q.box(21,y0,-3.6,3,h,7.2,LG)
    if top: claw(q,-6,-4,-4.2,BONE); q.box(-24,28.4,-3.6,48,3.4,7.2,LG)
    else: q.box(-24,-16,-3.6,48,4,7.2,LG); q.box(14,12,-6,3,9,2,IR2); q.box(14,12,4,3,9,2,IR2)
door('brana_vrata0',-16,48,0); door('brana_vrata1',-16,48,1)
q=b('brana'); K_=.28                                             # malý model do ruky
def mini(src,dx,dy,k=K_):
    for x,y,z,w,h,d,m,rot,a in src: q.b.append((x*k+dx,(y+16)*k+dy,z*k,w*k,h*k,d*k,m,(rot[0],rot[1],(rot[2][0]*k+dx,(rot[2][1]+16)*k+dy,rot[2][2]*k)) if rot else None,a))
D_={s.id:s.b for s in P_}
for s_ in(-1,1):
    for i in range(3): mini(D_[f'brana_vez{i}'],s_*17.92,-16+i*13.44)
    mini(D_['brana_tram'],s_*6.72,10.88); [mini(D_[f'brana_vrata{i}'],s_*6.72,-16+i*13.44) for i in(0,1)]
for q in P_: q.write(sub='brana')
print([(q.id,len(q.b)) for q in P_])
if len(_v)>2:
    from view2 import *
    W,H=900,700; v=View(W,H,70,yaw=0,pitch=0,bg=((120,150,180),(130,150,110)),SS=2); R=rotm('x',math.radians(-12))@rotm('y',math.radians(180+25))
    def add(m,p,ro=np.eye(3)):
        for O,u,w,n_,tx,em in quads('squarestar:item/brana/'+m)[0]: v.quad(R@(ro@O+np.array(p)),R@(ro@u),R@(ro@w),R@(ro@n_),tx,1 if em else light(ro@n_),(W/2,H*.5))
    Y=-4
    for s_ in(-1,1):
        for i in range(3): add(f'brana_vez{i}',(s_*4,Y+.5+i*3+1-1,0))
        add('brana_tram',(s_*1.5,Y+6.5,0))
        ro=rotm('y',math.radians(s_*55)); h=np.array((s_*3,0,0)); 
        for i in(0,1): add(f'brana_vrata{i}',h+np.array((0,Y+.5+i*3,0))+ro@np.array((-s_*1.5,0,0)),ro)
    v.image().convert('RGB').save(_v[2])
