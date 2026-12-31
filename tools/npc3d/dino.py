"""Dinosauři: kosti jako u zoo.py, ale vlastní textura ve stylu Minecraftu (1 px = 1/16 bloku). python3 dino.py [nahled.png]
Prostor modelu: x vpravo, y nahoru od země, čelo -z. Výstup: modely zoo_d_*, dino.txt pro Rig.java"""
import sys,json,os,math,random; sys.path.insert(0,'/tmp/npc3d')
from lib import *
D={}
def cl(v): return max(0,min(255,v))
BA=np.array([[0,8,2,10],[12,4,14,6],[3,11,1,9],[15,7,13,5]])/16.0
def hsh(*a):
    h=2166136261
    for v in a: h=((h^(int(v)&0xffffffff))*16777619)&0xffffffff
    h^=h>>15; h=(h*2246822519)&0xffffffff; return ((h^(h>>13))&0xffff)/65535
class Skin:
    """kůže jako ručně kreslená: šupiny, světlo shora, břišní pláty, pruhy zužující se od hřbetu nebo rozety"""
    def __init__(s,back,belly,mark,lo,hi,kind='pruhy',step=9,wide=.42,scale=(3,2),cut=.36): s.a,s.b,s.m=ramp(back,7,1.05),ramp(belly,7,.8),ramp(mark,7,1.0); s.lo,s.hi,s.kind,s.step,s.wide,s.sc,s.cut=lo,hi,kind,step,wide,scale,cut
    def leg(s,lo=None,hi=None): q=object.__new__(Skin); q.__dict__.update(s.__dict__); q.kind='noha'; q.cut=-9; return q
    def at(s,x,y,z,side,px=(0,0)):
        k=(y-s.lo)/(s.hi-s.lo); k=max(.5,min(.62,k)) if s.kind=='noha' else max(-.1,min(1.05,k)); u,v=(z,y) if side in('west','east') else (z,x) if side in('up','down') else (x,y); d=BA[int(math.floor(v))%4,int(math.floor(u))%4]
        belly=side=='down' and s.cut>0 or k+(d-.5)*.07+.035*math.sin(z*.55)<s.cut; t=3.2 if belly else 3.0
        if side in('west','east','north','south'): t+=(.9 if belly else 1.5)*(k-.55)
        t+={'up':.75,'down':-1.3,'north':.1,'south':-.35}.get(side,0)
        P=s.b if belly else s.a
        if belly and side!='down' or side=='down':
            if math.floor(z)%4==0: t-=.8                                     # břišní pláty
        else:
            w,h=s.sc; r=math.floor(v/h); c=(u+(r%2)*w/2)%w; e=v%h            # šupiny posunuté jako tašky na střeše
            if c<1: t-=.32 if s.kind=='noha' else .45
            elif e>=h-1: t+=.22 if s.kind=='noha' else .34
            if s.kind=='pruhy' and k>.42:
                zz=z+1.3*math.sin(y*.5)+abs(x)*.25; q=abs((zz%s.step)-s.step/2); lim=s.step*s.wide*.5*min(1.15,(k-.42)*2.6)
                if q<lim: P=s.m; t-=.3
                elif q<lim+1: t+=.45
            if s.kind=='rozety' and k>.4:
                g=s.step; best=9
                for i in(-1,0,1):
                    for j in(-1,0,1):
                        cu,cv=math.floor(u/g)+i,math.floor(v/g)+j; best=min(best,math.hypot(u-(cu+.25+.5*hsh(cu,cv,1))*g,v-(cv+.25+.5*hsh(cu,cv,2))*g)/g)
                if best<.20: P=s.m; t+=.2
                elif best<.32: P=s.m; t-=.7
            if s.kind=='noha': t+=.5*math.sin(y*.45)*.5
        t+=(hsh(math.floor(x*1.01),math.floor(y*1.01),math.floor(z*1.01))-.5)*.28; i=int(max(0,min(6,math.floor(t+d*.9-.2)))); return P[i]
class Flat:
    def __init__(s,c,glow=0,n=1): s.r=ramp(c,7,.9); s.n=n
    def at(s,x,y,z,side,px=(0,0)): t=3.2+{'up':.8,'down':-1.4,'south':-.4}.get(side,0)+(hsh(math.floor(x*2),math.floor(y*2),math.floor(z*2))-.5)*.9*s.n; return s.r[int(max(0,min(6,round(t))))]
class Grad:   # roh/dráp/zub: tmavý kořen, světlá špička
    def __init__(s,root,tip,ax,a,b): s.p,s.q=hx(root),hx(tip); s.ax,s.a,s.b=ax,a,b
    def at(s,x,y,z,side,px=(0,0)): k=max(0,min(1,((x,y,z)[s.ax]-s.a)/(s.b-s.a))); k=round(k*5)/5; l={'up':1.05,'down':.8,'south':.9}.get(side,1); return [cl(v*l) for v in s.p*(1-k)+s.q*k]
class Feather:   # pero: osten uprostřed, prapory do špičky (průhledné okraje)
    def __init__(s,c,tip,ax=2): s.r=ramp(c,7,1); s.t=ramp(tip,7,1); s.ax=ax
    def at(s,*a): return s.r[3]
class Sp:
    def __init__(s,n): s.n=n; s.b=[]; D[n]=s
    def bone(s,n,par,piv,*boxes):
        l=[]; [l.extend(b) if isinstance(b,list) else l.append(b) for b in boxes]; s.b.append([n,par,piv,l]); return s
    def both(s,n,par,piv,*boxes):   # pravá + zrcadlová levá
        l=[]; [l.extend(b) if isinstance(b,list) else l.append(b) for b in boxes]
        s.bone(n+'R',par.replace('*','R'),piv,*l); s.bone(n+'L',par.replace('*','L'),(-piv[0],piv[1],piv[2]),*[mir(b) for b in l])
def mir(b): x0,y0,z0,x1,y1,z1=b['b']; r=b['rot']; return dict(b,b=(-x1,y0,z0,-x0,y1,z1),flip=not b.get('flip'),rot=None if not r else (r[0],r[1] if r[0]=='x' else -r[1],(-r[2][0],)+tuple(r[2][1:])))
def X(x0,y0,z0,x1,y1,z1,m,rot=None,paint=None): return dict(b=(x0,y0,z0,x1,y1,z1),m=m,rot=rot,paint=paint)
def S2(*bs): l=[]; [l.extend(b) if isinstance(b,list) else l.append(b) for b in bs]; return l+[mir(b) for b in l]   # obě strany
def O(w,y0,y1,z0,z1,m,e=1,rot=None,paint=None,cx=0):
    """zaoblený díl (průřez se zkosenými rohy ve dvou stupních)"""
    f=.04; b=[X(cx-w,y0+2*e,z0,cx+w,y1-2*e,z1,m,rot,paint),X(cx-w+e,y0+e,z0+f,cx+w-e,y1-e,z1-f,m,rot),X(cx-w+2*e,y0,z0+2*f,cx+w-2*e,y1,z1-2*f,m,rot)]; return b if w>2*e and y1-y0>4.2*e else b[1:] if False else [X(cx-w,y0+e,z0,cx+w,y1-e,z1,m,rot,paint),X(cx-w+e,y0,z0+f,cx+w-e,y1,z1-f,m,rot)]
TOOTH=Flat('#f4ecd4',n=.3); CLAW=Flat('#2c2622'); MOUTH=Flat('#a8433f'); TONG=Flat('#d8706a',n=.5); GUM=Flat('#7a2c30')
def tooth(x,y,z,h,w=.8): return X(x,y-h,z,x+w,y,z+w,TOOTH) if h>0 else X(x,y,z,x+w,y-h,z+w,TOOTH)
def eyebox(x,y,z,s,iris,pupil='#120d0a',lid=None):
    def f(t,w,h,side):
        if side in('west','east'):
            t[:,:,:3]=hx(iris); t[0,:,:3]*=.6; c=w//2; t[:,max(0,c-(w>2)):c+1,:3]=hx(pupil); t[0,w-1 if side=='east' else 0,:3]=255
        else: t[...,:3]=hx(pupil)
    return X(x-.35,y,z,x+.35,y+s,z+s,lid or Flat(iris),None,None if lid else f)
def spots(cols):
    def f(t,w,h,side):
        for (sd,u,v,c) in cols:
            if side in sd and 0<=u<w and 0<=v<h: t[v,u,:3]=hx(c)
    return f
def vane(c,tip,alongx=False):
    A,B=ramp(c,7,1),ramp(tip,7,1)
    def f(t,w,h,side):
        big=w>1 and h>1
        for y in range(h):
            for x in range(w):
                L,W=(x/max(1,w-1),y) if w>=h else (y/max(1,h-1),x); n=h if w>=h else w; q=abs(W-(n-1)/2); P=B if L>.62 or L<.0 else A; i=3+(1 if q<.6 else 0)-(1 if int(L*20)%3==0 else 0)-(1 if q>n*.35 else 0); t[y,x,:3]=P[max(0,min(6,i))]; t[y,x,3]=255
                if big and (q>n/2-(n*.55)*max(0,L-.45)*1.6 or (L>.9 and q>.7)): t[y,x,3]=0
    return f
def toes(x,z,m,n=3,w=1.5,L=4,h=1.6,gap=1.8,cl_=1.7,lead=0):
    out=[X(x-n*gap/2+.1,0,z-1,x+n*gap/2-.1,h+.5,z+3,m)]
    for i in range(n): c=x+(i-(n-1)/2)*gap; l=L+(1 if i==(n-1)//2 and n%2 else 0); a=(i-(n-1)/2)*-9; o=(c,0,z); out+=[X(c-w/2,0,z-l,c+w/2,h,z,m,('y',a,o)),X(c-w/3,.02,z-l-cl_,c+w/3,h*.72,z-l+.2,CLAW,('y',a,o))]
    return out
# --- raptor ---
def raptor(n,back,belly,mark,crest,tip):
    s=Sp(n); K=Skin(back,belly,mark,12,25,'pruhy',7,.55); L=K.leg(); V=vane(crest,tip); F=Flat(crest)
    s.bone('body','',(0,18,0),O(4.6,13,23.4,-9,-2,K),O(4,14,23,-2.2,4.4,K),O(4.7,14,24,4,10.4,K),X(-2.6,14.4,-10,2.6,21.6,-8.8,K),*[X(-.12,23,z,.12,26.4,z+3.4,F,('x',38,(0,23,z)),V) for z in(-8,-4.6,-1.2,2.2,5.6)])
    s.bone('neck','body',(0,20,-8),O(2.7,17.5,27.5,-11.4,-5.6,K,1,('x',-22,(0,19,-8))),X(-1.9,18,-12.4,1.9,24,-9.4,K,('x',-22,(0,19,-8))),*[X(-.12,q,-6,.12,q+3,-1.4,F,('x',-30,(0,q,-6)),V) for q in(20.5,23.5,26)])
    KH=Skin(back,belly,mark,22,31,'pruhy',7,.6,cut=.42)
    H=[*O(3.1,25.6,31,-16.4,-9.6,KH),*O(2.5,25.6,30,-19.6,-16,KH),*O(2.1,25.4,29,-23.6,-19.4,KH,.8),X(-1.5,29,-22,1.5,29.6,-17,KH),*S2(X(2.2,30,-16,3.5,31.4,-11.6,KH,('z',-14,(2.6,30,-14))),X(1.75,27.9,-23.2,2.2,28.6,-22.2,CLAW)),*S2([tooth(1.55-.02*i,25.6,-23+i*1.55,1.1 if i%2 else .75,.55) for i in range(7)]),X(-2,25.2,-22.8,2,25.6,-12,GUM),*[X(-.12+o,30.4,-12+i*1.2,.12+o,33.4-i*.5,-6+i*1.4,F,('x',26+i*9,(0,30.4,-12)),V) for i,o in((0,0),(1,.9),(1,-.9),(2,0))]]
    s.bone('head','neck',(0,27,-11),H,*S2(eyebox(3.15,27.8,-15.4,2,'#ffc21f'))); s.bone('headb','neck',(0,27,-11),H,*S2(eyebox(3.15,27.8,-15.4,2,'#ffc21f',lid=KH)))
    s.bone('jaw','head',(0,25.4,-12),O(2.3,22.8,25.2,-16,-9.8,KH,.6),O(1.8,23.2,25,-22.6,-15.8,KH,.6),X(-1.6,25,-22.2,1.6,25.25,-12,MOUTH),*S2([tooth(1.2,24.9,-22+i*1.7,-.9,.5) for i in range(5)])); s.bone('tongue','jaw',(0,25.2,-13),X(-.8,25.1,-20.6,.8,25.7,-13,TONG))
    s.bone('tail1','body',(0,19.4,9.6),O(3.6,15.4,23.2,9.4,20,K)); s.bone('tail2','tail1',(0,19.6,19.6),O(2.7,16.8,22.4,19.6,30,K)); s.bone('tail3','tail2',(0,19.7,29.6),O(1.9,17.7,21.7,29.6,40,K,.8)); s.bone('tail4','tail3',(0,19.8,39.6),X(-1.1,18.8,39.6,1.1,20.9,50,K),*[X(-.1 if q==0 else min(0,q*5),20.4,43,.1 if q==0 else max(0,q*5),20.6,54,F,('y',q*12,(0,20,43)),V) for q in(-1,1)],X(-2,20.8,44,2,21,56,F,None,V),*S2(X(1,20.2,38,5,20.4,46,F,('y',22,(1,20,38)),V)))
    s.both('leg','',(4,18,2.6),O(2.4,8.6,19.8,-2,6,L,.9,('x',-12,(4,18,2)),cx=5),X(3.3,7.4,-2.8,6.7,13,2.6,L,('x',-12,(4,18,2)))); s.both('shin','leg*',(5,10,.8),O(1.7,2.8,10.8,.2,4.2,L,.6,('x',24,(5,10,1)),cx=5)); s.both('foot','shin*',(5,4.4,4.2),X(4,0.4,3,6,6,5.2,L,('x',-14,(5,4,4))),toes(5,1.8,L,2,1.5,3.6,1.5,2),X(3,1.4,-.6,3.9,4.6,.6,CLAW,('x',-30,(3.4,1.6,0))),X(3.1,.4,0,4,1.8,2.6,L))
    s.both('arm','body',(4.4,17.4,-6.6),X(3.8,11.6,-7.8,5.8,18.2,-5.2,L,('x',18,(4.8,17.4,-6.6)))); s.both('hand','arm*',(4.8,12.2,-5),X(4,11,-11.4,5.6,12.9,-4,L),*[X(4+i*.6,10.4-i*.1,-13.8,4.45+i*.6,11.6,-11.2,CLAW,('x',18,(4.8,11.4,-11.4))) for i in range(3)],*[X(5.5,11.6-i*.5,-10.6+i*2.2,5.7,12.6,-5+i*2.6,F,('x',28,(5.6,12.2,-10+i*2.2)),V) for i in range(3)])
raptor('d_raptor','#7d8a45','#e6d9ac','#2f3a22','#c8472a','#2a2420'); raptor('d_raptor_modry','#4a6f9c','#dce6ea','#1c2c50','#2fb8c8','#123a5a')
# --- T-Rex ---
s=Sp('d_trex'); K=Skin('#7c5a38','#d9bd8c','#35241a',28,52,'pruhy',12,.5,(4,2)); L=K.leg(); H_=Skin('#7c5a38','#cfa878','#8c2f20',44,65,'pruhy',10,.5,(3,2),.26); SPK=Grad('#3a2a1e','#8a7050',1,48,53)
s.bone('body','',(0,38,0),O(9.6,29,49.6,-18,-5,K,2),O(8.6,30,48.6,-5.4,6,K,2),O(9.8,31,50,5.4,17.4,K,2),X(-6,32,-20,6,46,-17.6,K),*[X(-1,48.2,z,1,51.8,z+3,SPK,('x',20,(0,49,z))) for z in range(-17,16,4)])
s.bone('neck','body',(0,43,-16),O(6.8,36.5,56,-26,-14,K,1.6,('x',-16,(0,42,-18))),X(-5,35,-27,5,48,-21,K,('x',-16,(0,42,-18))),*[X(-.9,53-q*2.6,-18.5+q*2.6,.9,56-q*2.4,-15.8+q*2.6,SPK,('x',-10,(0,52,-18))) for q in range(3)])
def fen(t,w,h,side):
    if side in('west','east'):
        for (u,v,W,H2) in((w-7 if side=='west' else 3,3,4,3),): 
            for j in range(H2):
                for i in range(W): t[v+j,u+i,:3]*=.62
HD=[*O(7.2,51,64.4,-32,-18.6,H_,1.4),*O(6.2,51,62.6,-39.4,-31.8,H_,1.2,None,fen),*O(5.2,51,61.2,-46,-39.2,H_,1.2),X(-2.6,61.4,-44,2.6,62.4,-34,H_),*S2(X(4.6,63,-33,7.6,66,-28.4,Flat('#4a2a1c'),('z',-16,(6,63,-30))),X(4.2,64,-28.6,6.6,65.6,-23,Flat('#5a3824')),X(4.6,59,-45.4,5.3,60.4,-43.6,CLAW),X(6.6,51.6,-26,8,58,-19.6,H_)),*S2([tooth(5.4-(.9 if z<-39 else 0),51.4,z,h,1.05) for z,h in((-45,2.2),(-43,3.0),(-41,2.2),(-39,3.3),(-37,2.5),(-35,3.1),(-33,2.2),(-31,2.4),(-29,1.6))]),*[tooth(q,51.4,-45.8,1.8,1) for q in(-3,-1.2,.4,2)],X(-5,50.6,-44.8,5,51.2,-22,GUM)]
s.bone('head','neck',(0,55,-23),HD,*S2(eyebox(7.25,58.6,-31,3,'#ff9d1a'))); s.bone('headb','neck',(0,55,-23),HD,*S2(eyebox(7.25,58.6,-31,3,'#ff9d1a',lid=H_)))
s.bone('jaw','head',(0,50.6,-23),O(6.4,44.6,50.2,-31,-19.4,H_,1.1),O(5.4,45.4,50,-44,-30.8,H_,1),X(-4.6,50,-43.4,4.6,50.5,-24,MOUTH),*S2([tooth(4.6-(.5 if z<-38 else 0),49.8,z,-h,.95) for z,h in((-43,2.4),(-40.8,1.8),(-38.6,2.6),(-36.4,1.9),(-34.2,2.2),(-32,1.6),(-29.8,1.6))])); s.bone('tongue','jaw',(0,50.4,-26),X(-2.2,50.2,-41,2.2,51.4,-26,TONG),X(-1.6,50.3,-42.4,1.6,51.2,-41,TONG))
s.bone('tail1','body',(0,42.4,16),O(7.6,33.4,49,16,33,K,1.6),*[X(-.8,48,z,.8,51,z+2.6,SPK,('x',20,(0,48,z))) for z in(18,22,26,30)]); s.bone('tail2','tail1',(0,42.2,32.4),O(5.6,36,47.6,32.4,49,K,1.3),*[X(-.7,47,z,.7,49.4,z+2.2,SPK,('x',20,(0,47,z))) for z in(34,38,42,46)]); s.bone('tail3','tail2',(0,42.2,48.4),O(3.9,38.2,46,48.4,65,K,1)); s.bone('tail4','tail3',(0,42.4,64.4),O(2.4,40.2,44.8,64.4,74,K,.7),X(-1.3,41.4,74,1.3,43.8,84,K))
s.both('leg','',(9,39,3),O(4.8,20,43,-6,10.4,L,1.6,('x',-10,(9,39,3)),cx=10.4),X(7,17,-8,13.8,29,3,L,('x',-10,(9,39,3)))); s.both('shin','leg*',(10.4,22.6,.4),O(3.4,8.6,24,-1.8,6.4,L,1.1,('x',22,(10.4,22,1)),cx=10.4),X(8.4,12,4,12.4,21,8.4,L,('x',22,(10.4,22,1)))); s.both('foot','shin*',(10.4,10,6.6),O(2.6,1,12,4,9.4,L,.8,('x',-12,(10.4,8,6)),cx=10.4),toes(10.4,2.6,L,3,3,7,3.2,3.3,2.6),X(9.4,.4,9,11.4,2.4,12.4,L))
s.both('arm','body',(8.8,35.6,-15.4),O(1.6,28.4,36.6,-17.6,-13.8,L,.6,('x',20,(9,35,-15.4)),cx=9.4)); s.both('hand','arm*',(9.4,29.4,-13.4),O(1.2,27.8,30.6,-20,-12.4,L,.5,None,None,cx=9.4),*[X(8.5+i*1.1,26.6,-23,9.2+i*1.1,28.6,-19.6,CLAW,('x',22,(9.4,28,-19.6))) for i in range(2)])
# --- triceratops ---
s=Sp('d_trike'); K=Skin('#76805e','#cfc39a','#474f3a',10,33,'rozety',8,.4,(4,3),.30); L=K.leg(); HN=Skin('#7e8262','#cfc39a','#4b4e38',12,29,'nic',8,.4,(3,2),.24)
def frill(t,w,h,side):
    if side not in('north','south'): return
    A=ramp('#8a5a3c',7,1); O_=ramp('#d8622a',7,1); Y=ramp('#f0b040',7,1)
    for y in range(h):
        for x in range(w):
            cx=abs(x-(w-1)/2); r=math.hypot(cx-w*.27,(y-h*.42)*1.15); n=BA[y%4,x%4]; P,i=A,3-(y/h)*1.2
            if r<1.6: P,i=ramp('#1a1412',7,1),2
            elif r<3: P,i=Y,3.4
            elif r<4.6: P,i=O_,3
            elif r<5.4: P,i=A,1.4
            elif int(math.degrees(math.atan2(y-h*1.1,cx+.01))/9)%2==0: i-=.8
            t[y,x,:3]=P[int(max(0,min(6,i+n*.8)))]
        t[y,:,:3]*=1 if y else 1.15
HRN=lambda a,b,ax=1: Grad('#8a7a5c','#f6eed6',ax,a,b)
s.bone('body','',(0,21,0),O(10.2,12,31.4,-16,-3,K,2),O(11.4,11,33,-3.4,9,K,2),O(9.8,12.6,31.6,8.6,18.6,K,2),X(-4,32,-9,4,34.4,12,K),X(-7,14,-18,7,29,-15.6,K))
HD=[*O(7,14,27.4,-29,-13.4,HN,1.4),*O(5.2,14.4,24.6,-34,-28.8,HN,1.1),X(-3.6,13.4,-37.4,3.6,22,-33.6,Flat('#4d4436')),X(-2.4,12,-39.4,2.4,20,-37,Flat('#3c342a')),X(-1.4,11.2,-40.2,1.4,14,-38.6,Flat('#3c342a')),X(-13.4,22,-16.6,13.4,39,-14.2,Skin('#8a5a3c','#cfc39a','#4b4e38',0,60,'nic'),('x',22,(0,24,-15)),frill),X(-10,38.8,-16.4,10,41.6,-14.4,Flat('#8a5a3c'),('x',22,(0,24,-15))),*[X(q-1.1,41.4 if abs(q)<9 else 38.6,-16,q+1.1,43.8 if abs(q)<9 else 41,-14.8,HRN(40,44),('x',22,(0,24,-15))) for q in(-11.6,-8,-4.6,-1.2,1.2+1,4.6+.6,8,11.6)],*S2([X(13.2,y,-16,15,y+2.2,-14.8,HRN(12,15,0),('x',22,(0,24,-15))) for y in(24,28,32,36)]),*S2(X(2.6,26,-26,6.2,29.6,-22.4,HRN(24,40),('x',-38,(4.4,26,-24))),X(3,29.4,-25.6,5.8,35,-22.8,HRN(24,40),('x',-38,(4.4,26,-24))),X(3.5,34.8,-25.1,5.3,40.6,-23.3,HRN(24,40),('x',-38,(4.4,26,-24))),X(3.9,40.4,-24.7,4.9,44,-23.7,HRN(24,40),('x',-38,(4.4,26,-24))),X(3.2,21.4,-36.6,3.8,22.4,-35.4,CLAW),X(6.4,15,-22,8.6,19,-17,HN)),X(-1.7,23.8,-34.6,1.7,27,-31.2,HRN(23,30),('x',-16,(0,24,-33))),X(-1.1,26.6,-34,1.1,30,-31.8,HRN(23,30),('x',-16,(0,24,-33)))]
s.bone('head','body',(0,23,-16.4),HD,*S2(eyebox(7.05,20.8,-26,2.4,'#e8902a'))); s.bone('headb','body',(0,23,-16.4),HD,*S2(eyebox(7.05,20.8,-26,2.4,'#e8902a',lid=HN)))
s.bone('jaw','head',(0,14,-18),O(4.8,10.6,14.2,-32,-16.4,HN,.9),X(-2.6,10.8,-36.4,2.6,13.4,-31.8,Flat('#4d4436'))); s.bone('tongue','jaw',(0,14,-22),X(-1.6,13.8,-33,1.6,14.6,-22,TONG))
s.bone('tail1','body',(0,23,17.6),O(6.6,14,27.8,17.4,28,K,1.4)); s.bone('tail2','tail1',(0,21.6,27.6),O(4.6,14.6,25,27.6,37,K,1.1)); s.bone('tail3','tail2',(0,20.4,36.6),O(2.8,15.4,22.4,36.6,45,K,.8)); s.bone('tail4','tail3',(0,19.4,44.6),X(-1.5,16.6,44.6,1.5,20.2,52,K))
for q,z in(('F',-10),('B',11)): s.both('leg'+q,'',(7,16,z),O(3.8,6.6,18.6,z-4.4,z+4.4,L,1.2,None,None,cx=7.4)); s.both('shin'+q,'leg'+q+'*',(7.4,7.6,z),O(3.1,1,8.6,z-3.4,z+3.4,L,.8,None,None,cx=7.4),O(3.7,0,2.6,z-4,z+3.8,L,.7,None,None,cx=7.4),*[X(7.4+i*2.3-.9,0,z-4.9,7.4+i*2.3+.9,1.9,z-3.8,TOOTH) for i in(-1,0,1)])
# --- brachiosaurus ---
s=Sp('d_brachio'); K=Skin('#6f8a86','#cbd2bd','#4a645f',44,86,'rozety',11,.4,(5,3),.26); L=K.leg(); KN=Skin('#6f8a86','#c3ccb6','#44605c',56,168,'pruhy',13,.4,(4,2),-9); KH=Skin('#7a948e','#c3ccb6','#44605c',138,152,'nic',9,.4,(3,2),.25)
s.bone('body','',(0,62,0),O(15.4,46,83,-23.6,-8,K,3),O(17,43,85,-8.4,9,K,3),O(15,46,81,8.6,23.6,K,3),X(-3,82.4,-18,3,86,16,K)); s.bone('neck1','body',(0,74,-19),O(9.6,64,97,-33,-17,KN,2,('x',-8,(0,72,-22)))); s.bone('neck2','neck1',(0,95,-26),O(6.8,92,118.6,-34.4,-22.6,KN,1.5)); s.bone('neck3','neck2',(0,117,-28.4),O(5.2,115,140.6,-33.6,-24,KN,1.2))
HD=[*O(5.4,139.6,149.6,-42,-28,KH,1.2),*O(4.6,139.8,146.4,-50,-41.8,KH,1.1),X(-3.8,140.6,-53,3.8,145.4,-49.8,KH),*O(2.6,148.6,154.4,-40.6,-32,KH,1),*S2(X(1,154,-39.4,1.9,154.8,-37.8,CLAW),X(2.4,145,-53.3,3.3,145.9,-52.2,CLAW),[tooth(3.9,140.6,-52.6+i*1.5,.8,.7) for i in range(6)])]
s.bone('head','neck3',(0,140.6,-30),HD,*S2(eyebox(5.45,144.2,-39,2.4,'#3a2a1a'))); s.bone('headb','neck3',(0,140.6,-30),HD,*S2(eyebox(5.45,144.2,-39,2.4,'#3a2a1a',lid=KH))); s.bone('jaw','head',(0,140,-33),O(4.4,136.8,139.9,-51.4,-32,KH,.8)); s.bone('tongue','jaw',(0,140,-38),X(-1.8,139.7,-50,1.8,140.6,-38,TONG))
s.bone('tail1','body',(0,66,22.6),O(10.6,51,76,22.4,42,K,2)); s.bone('tail2','tail1',(0,64,41.6),O(7.2,54,71,41.6,61,K,1.6)); s.bone('tail3','tail2',(0,62.6,60.6),O(4.4,56.6,67,60.6,80,K,1.1)); s.bone('tail4','tail3',(0,62,79.6),O(2.2,59.6,64.4,79.6,90,K,.7),X(-1.1,60.8,90,1.1,63,101,K))
for q,z in(('F',-15),('B',15)): s.both('leg'+q,'',(10,48,z),O(6.4,24,54,z-7,z+7,L,1.6,None,None,cx=10.6)); s.both('shin'+q,'leg'+q+'*',(10.6,24,z),O(5,2,27,z-5.4,z+5.4,L,1.3,None,None,cx=10.6),O(6,0,5,z-6.4,z+6,L,1,None,None,cx=10.6),*[X(10.6+i*3.6-1.5,0,z-7.6,10.6+i*3.6+1.5,3,z-6.2,TOOTH) for i in(-1,0,1)])
# --- pteranodon ---
s=Sp('d_ptero'); K=Skin('#9c6a44','#ead2a6','#5c3620',4,15,'pruhy',6,.5); L=K.leg(); BK=Grad('#a8622a','#f0b84a',2,-20,-40)
def mem(t,w,h,side):
    if side not in('up','down'): return
    A=ramp('#c07a4a',7,1) if side=='up' else ramp('#dca070',7,1)
    for y in range(h):
        for x in range(w):
            i=3.6-(y/h)*1.4+(.9 if (x*3+y)%11==0 else 0)-(1 if (x+y//2)%9==0 else 0); t[y,x,:3]=A[int(max(0,min(6,i+BA[y%4,x%4]*.7)))]; t[y,x,3]=255
            if y>h-3 and (x%9)>5-(h-1-y)*1.5 and x%9<8: t[y,x,3]=0                # vykrojený okraj blány
s.bone('body','',(0,9,0),O(4,5,13.4,-10,0,K),O(3.4,5.6,12.8,-.2,10,K),X(-2.2,6,-12,2.2,12,-9.8,K)); s.bone('neck','body',(0,11,-10),O(2,9,14,-16,-9.6,K,.7,('x',12,(0,11,-10))))
HD=[*O(2.7,10.4,16,-22,-14.6,K,.9),X(-1.7,11,-27,1.7,14.4,-21.8,BK),X(-1.3,11.2,-34,1.3,13.4,-26.8,BK),X(-.8,11.4,-39.2,.8,12.6,-33.8,BK),*[X(-.5+.08*i,14.4+i*.7,-20+i*4,.5-.08*i,17.4+i*1.0,-15.4+i*4.4,Grad('#7a2018','#f0603a',2,-20,0)) for i in range(4)]]
s.bone('head','neck',(0,12,-15.4),HD,*S2(eyebox(2.75,13,-20,1.8,'#ffd23a'))); s.bone('headb','neck',(0,12,-15.4),HD,*S2(eyebox(2.75,13,-20,1.8,'#ffd23a',lid=K))); s.bone('jaw','head',(0,10.8,-18),X(-1.5,9.2,-26,1.5,10.8,-17,BK),X(-1.1,9.6,-38,1.1,10.8,-25.8,BK)); s.bone('tongue','jaw',(0,10.8,-20),X(-.6,10.7,-31,.6,11.2,-20,TONG))
s.both('wing','body',(3.6,11.6,-5),X(3.4,10.2,-7.4,14,12.8,-4.4,L),X(13.6,10.5,-7.2,25,12.5,-4.7,L),X(3.6,11.3,-4.8,25,11.5,12,Flat('#c07a4a'),None,mem)); s.both('hand','wing*',(24.6,11.4,-6),X(24.2,10.7,-7.2,36,12.2,-5,L),X(36,10.9,-7,47.6,12,-5.4,L),X(24.6,11.32,-5.2,47.6,11.48,7,Flat('#c07a4a'),None,mem),*[X(23.6+i,10.4,-10,24.2+i,11.4,-7,CLAW,('x',18,(24,11,-7))) for i in range(3)])
s.both('leg','body',(2.4,6.4,8.6),X(1.5,4,8,3.5,6.8,14,L),X(1.8,4.2,13.8,3.2,5.8,20,L),*[X(1.5+i*.75,4.2,19.8,2+i*.75,4.9,23,CLAW) for i in range(3)]); s.bone('tail1','body',(0,9,9.6),O(1.7,7.4,11,9.6,16,K,.6))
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
                th=[t[k]-f[k] for k in range(3)]; thin=[('west','east'),('up','down'),('north','south')][th.index(min(th))] if min(th)<.3 else SD; e={'from':f,'to':t,'faces':{sd:{'uv':uv[(i,j,sd)],'texture':'#t','tintindex':0} for sd in SD if sd in thin}}
                if b['rot']: e['rotation']={'axis':b['rot'][0],'angle':b['rot'][1],'origin':[round(b['rot'][2][k]-pv[k]+8,3) for k in range(3)]}
                els.append(e)
            nm=f'{n}_{bn.lower()}'; MD[nm]=els; tx=f'squarestar:item/dino/{n}'
            json.dump({'textures':{'t':tx,'particle':tx},'elements':els},open(f'{RP}/models/item/zoo/{nm}.json','w')); json.dump({'model':{'type':'minecraft:model','model':f'squarestar:item/zoo/{nm}','tints':[{'type':'minecraft:custom_model_data','index':0,'default':16777215}]}},open(f'{RP}/items/zoo_{nm}.json','w'))
            lines.append(f"{n} {bn} {par or '-'} {pv[0]} {pv[1]} {pv[2]} 1")
    open('/home/claude/squarestar-/src/main/resources/dino.txt','w').write('\n'.join(lines)+'\n'); print(len(D),'druhů',len(lines),'kostí')
def qm(x,y,z,w): return np.array([[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],[2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],[2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]])
def draw(view,n,pose,center,only=None):
    for p in pose:
        if p[0]=='headb': continue
        M=qm(*p[4:8]); T=np.array(p[1:4]); Sc=np.array(p[8:11])
        for e in MD[f'{n}_{p[0].lower()}']:
            f,t=(np.array(e['from'])-8)*Sc,(np.array(e['to'])-8)*Sc; ER=np.eye(3); O=np.zeros(3); q=e.get('rotation')
            if q: ER=rotm(q['axis'],math.radians(q['angle'])); O=np.array(q['origin'])-8
            x0,y0,z0=f; x1,y1,z1=t; Q={'north':((x1,y1,z0),(x0-x1,0,0),(0,y0-y1,0),(0,0,-1)),'south':((x0,y1,z1),(x1-x0,0,0),(0,y0-y1,0),(0,0,1)),'west':((x0,y1,z0),(0,0,z1-z0),(0,y0-y1,0),(-1,0,0)),'east':((x1,y1,z1),(0,0,z0-z1),(0,y0-y1,0),(1,0,0)),'up':((x0,y1,z0),(x1-x0,0,0),(0,0,z1-z0),(0,1,0)),'down':((x0,y0,z1),(x1-x0,0,0),(0,0,z0-z1),(0,-1,0))}
            for sd,(o,u,v,nn) in Q.items():
                
                if sd not in e['faces']: continue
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
    if len(sys.argv)>2 and '--zblizka' not in sys.argv:   # póza ze hry: python3 dino.py <náhled> <pozy.json>
        P=json.load(open(sys.argv[2])); acts=('walk','run','atk','fuse','idle'); sp=(('d_raptor',4.4),('d_trex',2.6),('d_trike',3.6),('d_brachio',1.45),('d_ptero',3)); o=Image.new('RGB',(8*230,len(sp)*250))
        for j,(n,S) in enumerate(sp):
            for i,(a,f) in enumerate((('walk',0),('walk',4),('walk',8),('walk',12),('atk',5),('atk',9),('fuse',8),('death',15))):
                V=View(230,250,S,yaw=62,pitch=10,bg=((110,140,170),(120,160,110))); draw(V,n,P[f'{n}/{a}/{f}'],(115,222 if n!='d_ptero' else 140)); o.paste(V.image(),(i*230,j*250))
        o.save(sys.argv[1])
    elif len(sys.argv)>1:
        o=Image.new('RGB',(1500,900),(120,150,120))
        if '--zblizka' in sys.argv:
            for i,(n,S,yaw,cy) in enumerate((('d_raptor',13,52,560),('d_trex',12,55,960))): V=View(900,640,S,yaw=yaw,pitch=10,bg=((110,140,170),(120,160,110))); draw(V,n,rest(n),(400 if i else 500,cy)); V.image().save(sys.argv[1].replace('.png',f'{i}.png'))
            sys.exit()
        for i,(n,S,yaw) in enumerate((('d_raptor',7,35),('d_raptor_modry',7,-140),('d_trex',4.2,35),('d_trike',5.5,35),('d_brachio',2.6,40),('d_ptero',4.6,30))):
            V=View(500,450,S,yaw=yaw,pitch=14,bg=((110,140,170),(120,160,110))); draw(V,n,rest(n),(250,390 if n!='d_ptero' else 250)); o.paste(V.image(),(i%3*500,i//3*450))
        o.save(sys.argv[1])
