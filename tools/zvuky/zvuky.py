#!/usr/bin/env python3
"""Vlastní zvuky SquareStaru (dinosauři, mobil, nábytek): jen hlasy dinosaurů jsou složené z volných (CC0) nahrávek zvířat.
   použití: zvuky.py <složka resource packu> [spektrum.png]"""
import sys, os, json, subprocess, numpy as np
from scipy.signal import butter, sosfilt, lfilter, fftconvolve
SR=44100; R=np.random.default_rng(7)
T=lambda d: np.arange(int(d*SR))/SR
def cur(d,*p): t=T(d)/d; x,y=zip(*p); return np.interp(t,x,y)                      # křivka z bodů (0..1, hodnota)
def smooth(d,rate,k=1.0): n=max(4,int(d*rate)+3); return np.interp(T(d)*rate,np.arange(n),R.normal(0,k,n))
def bp(x,lo,hi,o=2): return sosfilt(butter(o,[max(20,lo),min(hi,SR*.49)],'band',fs=SR,output='sos'),x)
def lp(x,f,o=2): return sosfilt(butter(o,f,'low',fs=SR,output='sos'),x)
def hp(x,f,o=2): return sosfilt(butter(o,f,'high',fs=SR,output='sos'),x)
def res(x,f,bw):                                                                     # rezonance hrdla, f se může měnit
    f=np.broadcast_to(f,x.shape); N=512; y=np.zeros(len(x)); z=np.zeros(2); r=np.exp(-np.pi*bw/SR)
    for i in range(0,len(x),N):
        w=2*np.pi*f[i]/SR; a=[1,-2*r*np.cos(w),r*r]; b=[(1-r*r)*.5,0,-(1-r*r)*.5]; y[i:i+N],z=lfilter(b,a,x[i:i+N],zi=z)
    return y
def norm(x,p=.89): return x/max(1e-9,np.abs(x).max())*p
def fade(x,a=.004,b=.03): n,m=int(a*SR),int(b*SR); x=x.copy(); x[:n]*=np.linspace(0,1,n); x[-m:]*=np.linspace(1,0,m); return x
def room(x,d=.5,mix=.2,dark=2500):
    n=int(d*SR); h=lp(R.normal(0,1,n),dark)*np.exp(-np.linspace(0,7,n)); h/=np.sqrt((h**2).sum()); w=fftconvolve(np.r_[x,np.zeros(n)],h)[:len(x)+n]; return np.r_[x,np.zeros(n)]+w*mix
def voice(d,f0,form,env,rough=(28,.5),breath=.25,jit=.02,sub=0,drive=2.0,tilt=1.0):
    """hlas: hlasivky (pila s nepravidelnostmi) + dech -> rezonance hrdla -> zkreslení"""
    f=f0*(1+smooth(d,18,jit)+smooth(d,70,jit*.6)); ph=np.cumsum(f)/SR; s=np.zeros(len(ph))
    for k in range(1,40): m=f*k<SR*.42; s+=np.sin(2*np.pi*ph*k+k*k*.7)*m/k**tilt
    if sub: s+=sub*np.sin(2*np.pi*ph*.5)+sub*.6*np.sin(2*np.pi*ph*1.5)
    rf,ra=rough; rp=np.cumsum(rf*(1+smooth(d,9,.22)))/SR; am=1-ra+ra*np.clip(np.sin(2*np.pi*rp)*1.3+.4,0,1)**1.5
    n=R.normal(0,1,len(s)); src=s/np.abs(s).max()*am+breath*n*(.4+.6*am); out=.10*lp(src,1800)
    for fr,bw,g in form: out+=g*res(src,fr,bw)
    return np.tanh(norm(out*env,1)*drive)
E1=lambda d,*p: cur(d,*p)
def mixd(*xs):                                                                      # (zpoždění, hlasitost, zvuk)
    n=max(int(a*SR)+len(x) for a,g,x in xs); o=np.zeros(n)
    for a,g,x in xs: i=int(a*SR); o[i:i+len(x)]+=g*x
    return o
def thump(d,f,drop=.5,k=22): t=T(d); return np.sin(2*np.pi*np.cumsum(f*(drop+(1-drop)*np.exp(-t*30)))/SR)*np.exp(-t*k)
def grit(d,lo,hi,k): return bp(R.normal(0,1,int(d*SR)),lo,hi)*np.exp(-T(d)*k)
def snap(low=140): return norm(mixd((0,1,norm(grit(.09,900,6500,70))),(.004,.9,thump(.16,low)),(.022,.5,norm(grit(.07,1800,8000,90)))))

S={}   # jméno -> (varianty, dosah v blocích)
def add(name,dist,*xs): S[name]=([norm(fade(norm(x))) for x in xs],dist)
def var(n,fn): return [fn(1+R.uniform(-.09,.09)) for _ in range(n)]

# ---------------- opravdová zvířata (CC0 nahrávky ve složce zdroje, autoři v ZDROJE.txt) ----------------
SRC=os.path.join(os.path.dirname(os.path.abspath(__file__)),'zdroje/'); _C={}
def load(n):
    if n not in _C:
        raw=subprocess.run(['ffmpeg','-loglevel','error','-i',SRC+n+'.ogg','-f','f32le','-ac','1','-ar',str(SR),'-'],capture_output=True,check=True).stdout; _C[n]=hp(np.frombuffer(raw,'f4').astype(float),45)
    return _C[n]
def segs(n,thr=.16,gap=.12,mn=.12):                                               # hlasité úseky nahrávky, od nejsilnějšího
    x=load(n); h=int(.01*SR); e=np.array([np.sqrt((x[i:i+3*h]**2).mean()) for i in range(0,len(x)-3*h,h)]); on=e>e.max()*thr; out=[]; st=None; q=0
    for i,o in enumerate(np.r_[on,np.zeros(int(gap/.01)+1,bool)]):
        if o: st=i if st is None else st; q=0
        elif st is not None:
            q+=1
            if q>gap/.01: out.append((st,i-q+1)); st=None
    out=[(e[a:b].sum(),a,b) for a,b in out if (b-a)*.01>=mn]; return [x[max(0,a*h-300):b*h+2*h] for _,a,b in sorted(out,reverse=True)]
def rate(x,r):                                                                       # rychlost pásky: menší = hlubší a delší; r může být křivka
    if np.isscalar(r): p=np.arange(0,len(x)-1,r)
    else:
        g=np.interp(np.linspace(0,1,2000),np.linspace(0,1,len(r)),r); n=int(len(x)/g.mean()); p=np.cumsum(np.interp(np.linspace(0,1,n),np.linspace(0,1,2000),g)); p=p[p<len(x)-1]
    return np.interp(p,np.arange(len(x)),x)
def an(n,r,i=0,d=None,e=((0,0),(.05,1),(.8,.9),(1,0)),**k):                          # zvíře n, úsek i, rychlost r, nejvýš d vteřin
    l=segs(n,**k); x=rate(l[i%len(l)],r); x=x[:int(d*SR)] if d else x; return norm(x*np.interp(np.linspace(0,1,len(x)),*zip(*e)))
def sat(x,k=2.2): return np.tanh(norm(x,1)*k)
def rum(x,f=23,a=.6): t=T(len(x)/SR)[:len(x)]; x=x[:len(t)]; p=np.cumsum(f*(1+smooth(len(x)/SR+.01,7,.25)[:len(x)]))/SR; return x*(1-a+a*np.clip(np.sin(2*np.pi*p)*1.4+.4,0,1))   # aligátoří chvění
def chest(x,f=58,g=1): return x+g*bp(np.abs(hp(x,60))*np.sin(2*np.pi*f*T(len(x)/SR+.01)[:len(x)]),30,120)          # hrudní bas podle hlasitosti hlasu
def air(x,k=1): return room(x,1.1*k,.30,2600)

# ---------------- T-Rex: křik (prase) + bučení (kráva) + chvění a dech ----------------
def trex(k,a='pig_3-233151-A',i=0,cow='cow_3-163727-A',d=3.0):
    s=an(a,[.62*k,.50*k,.40*k],i,d,((0,0),(.04,.8),(.2,1),(.75,.8),(1,0))); c=an(cow,[.52*k,.44*k,.34*k],0,d+.3,((0,0),(.1,1),(.8,.9),(1,0))); r=rum(an('cow_5-194899-C',.27*k,0,d+.4),21,.75); b=an('breathing_1-30709-A',.6,0,d)
    x=mixd((.06,1.5,hp(lp(s,6500),260)),(0,.75,c),(.05,.7,r),(0,.16,b)); return air(sat(chest(norm(x),54,.8),2.6))
def growl(k,c='cow_5-194899-A',d=1.9): x=mixd((0,1,rum(an(c,.26*k,0,d),19,.9)),(0,.45,rum(an('cow_1-202111-A',.36*k,0,d),27,.8)),(.05,.22,an('breathing_4-205526-A',.5,0,d))); return air(sat(chest(norm(lp(x,2600)),47,.9),2.0),.5)
add('dino.trex.roar',72,trex(1),trex(1.07,'pig_1-260640-A',0,'cow_1-81269-A'),trex(.94,'pig_1-260640-C',0,'cow_3-163727-A')); add('dino.trex.idle',34,growl(1),growl(1.12,'cow_5-194899-D'),growl(.92,'cow_5-194899-C'))
add('dino.trex.hurt',44,trex(1.35,'pig_1-260640-A',0,'cow_5-194899-D',.9),trex(1.45,'pig_3-233151-A',0,'cow_5-194899-A',.8)); add('dino.trex.death',72,mixd((0,1,norm(trex(.86,d=3.4))),(2.2,.55,norm(growl(.8,d=2.4))),(3.7,.8,thump(.8,48,.5,6)),(3.7,.3,grit(.6,80,900,8))))
add('dino.trex.bite',28,*[mixd((0,.5,norm(growl(1.5*k,d=.5))),(.20,1,snap(95*k)),(.21,.35,norm(grit(.18,300,2400,24)))) for k in (1,1.12)])
add('dino.trex.step',38,*var(3,lambda k:room(mixd((0,1,thump(.7,44*k,.5,8)),(0,.5,thump(.25,92*k,.5,24)),(.0,.30,norm(grit(.35,70,700,13))),(.06,.10,norm(grit(.3,1200,4500,17)))),.9,.3,500)))
# ---------------- raptor: vrána + slepice + kočka, předení (žába), syčení (dech) ----------------
def purr(k): return room(mixd((0,1,lp(an('frog_5-187201-A',.34*k,0,1.1),4200)),(.1,.25,hp(an('breathing_2-54961-A',.9,0,1.0),900))),.35,.12,3000)
def bark(k,i=0): return mixd((0,1,an('crow_1-75162-A',.72*k,i,.55)),(0,.6,an('hen_3-187549-B',.62*k,i,.5)),(0,.35,rum(an('cat_2-110011-A',.6*k,0,.5),60,.7)))
def screech(k,i=0): return mixd((0,.9,rum(an('cat_4-120160-A',[.95*k,.86*k,.66*k],i,1.3),48,.55)),(0,.9,an('pig_3-233151-A',[1.05*k,.95*k,.75*k],0,1.3)),(.02,.7,an('crow_1-75162-A',.6*k,i+1,1.1)),(0,.18,hp(an('breathing_2-54961-A',.8,0,1.3),1500)))
add('dino.raptor.idle',30,purr(1),purr(1.2),room(mixd((0,1,norm(bark(1))),(.42,.7,norm(bark(.9,1)))),.4,.15,3500),room(norm(bark(1.08,2)),.4,.15,3500))
add('dino.raptor.roar',48,*[room(sat(screech(k,i),1.8),.8,.22,4200) for k,i in ((1,0),(.9,1),(1.1,0))]); add('dino.raptor.hurt',32,*[room(sat(an('pig_1-260640-A',1.35*k,0,.4),1.6),.3,.12,4500) for k in (1,1.15)])
add('dino.raptor.death',40,room(mixd((0,1,norm(screech(.85))*1),(.75,.7,norm(an('cat_3-146972-A',[.6,.42,.28],0,1.6)))),.7,.2,3200)); add('dino.raptor.bite',20,*[mixd((0,.6,norm(bark(1.2*k,i))[:int(.22*SR)]),(.13,1,snap(210*k))) for i,k in enumerate((1,1.1))])
add('dino.raptor.step',13,*var(3,lambda k:mixd((0,.7,thump(.12,110*k,.5,38)),(0,.6,norm(grit(.12,500,3600,45))))))
# ---------------- triceratops: kráva dolů + prasečí chrochtání a frkání ----------------
def bellow(k,c='cow_1-81269-A',d=2.2): return air(sat(chest(mixd((0,1,an(c,[.62*k,.66*k,.5*k],0,d)),(.05,.45,rum(an('cow_1-202111-A',.45*k,0,d),25,.7)),(0,.12,an('breathing_4-205526-A',.6,0,d))),72,.6),1.9),.7)
def snort(k,i=0): return room(mixd((0,1,an('pig_4-147240-A',.55*k,i,.7,thr=.25,gap=.05,mn=.05)),(.05,.5,lp(an('breathing_1-30709-A',.7,1,.6),2600))),.3,.12,2500)
add('dino.trike.idle',32,snort(1),snort(.9,1),mixd((0,.8,norm(bellow(.9,'cow_5-194899-D',.9))),(.7,.6,norm(snort(1,2)))),snort(1.1,3)); add('dino.trike.roar',56,bellow(1),bellow(.92,'cow_3-163727-A')); add('dino.trike.hurt',34,bellow(1.3,'cow_5-194899-A',.7),bellow(1.4,'cow_5-194899-C',.6))
add('dino.trike.death',48,mixd((0,1,norm(bellow(.8,d=2.8))),(2.3,.8,thump(.6,60,.5,8)))); add('dino.trike.bite',24,*[mixd((0,.7,norm(snort(1.2,i))),(.14,1,thump(.25,95,.5,18)),(.14,.7,norm(grit(.12,500,3000,40)))) for i in (0,1)]); add('dino.trike.step',24,*var(3,lambda k:room(mixd((0,1,thump(.35,62*k,.5,15)),(0,.4,norm(grit(.2,120,1200,24)))),.4,.15,600)))
# ---------------- brachiosaurus: hodně zpomalené mňoukání a kráva = velrybí zpěv ----------------
def song(k,c='cat_3-146965-A',d=4.4): return room(sat(chest(mixd((0,1,lp(an(c,[.24*k,.27*k,.20*k],0,d,((0,0),(.12,1),(.8,.8),(1,0))),2200)),(.15,.7,lp(an('cow_2-104877-A',[.42*k,.36*k],0,d-.3),1400))),66,.35),1.3),2.2,.5,1500)
add('dino.brachio.idle',80,song(1),song(.9,'cat_3-146972-A'),song(1.12)); add('dino.brachio.roar',80,song(1.25,d=3)); add('dino.brachio.hurt',50,song(1.5,'cat_3-146972-A',1.4)); add('dino.brachio.death',80,song(.75,d=4.6)); add('dino.brachio.bite',24,snort(.6)); add('dino.brachio.step',42,*var(3,lambda k:room(mixd((0,1,thump(.8,38*k,.5,7)),(0,.4,thump(.3,78*k,.5,20)),(0,.3,norm(grit(.4,60,500,11)))),1.0,.3,400)))
# ---------------- pteranodon: vrána a ovce ----------------
def caw(k,i=0,d=.9): return mixd((0,1,rum(an('crow_4-188287-A',.62*k,i,d),70,.4)),(0,.6,an('crow_1-75162-A',.55*k,i,d)),(.02,.35,an('sheep_1-121951-A',1.1*k,0,d)))
add('dino.ptero.idle',44,room(mixd((0,1,norm(caw(1))),(.6,.8,norm(caw(.92,1)))),1.2,.28,4000),room(norm(caw(1.1,2)),1.2,.28,4000),room(norm(caw(.88,3)),1.2,.28,4000)); add('dino.ptero.roar',56,*[room(sat(mixd((0,1,norm(caw(k,0,1.3))),(0,.8,an('pig_1-260640-A',1.1*k,0,1.2))),1.7),1.2,.28,4200) for k in (1,.9)]); add('dino.ptero.hurt',34,room(norm(caw(1.35,1,.4)),.4,.15)); add('dino.ptero.death',48,room(norm(caw(.7,0,1.6)),1.2,.28)); add('dino.ptero.bite',22,*var(2,lambda k: snap(260*k)))
def flap(k,d=.40): n=R.normal(0,1,int(d*SR)); return norm(bp(n,70,520*k)*E1(d,(0,0),(.35,1),(.5,.5),(1,0))+.18*bp(n,800,2800)*E1(d,(0,0),(.4,1),(.6,0),(1,0)))
add('dino.ptero.step',24,*var(3,flap))

# ---------------- mobil ----------------
def tone(f,d,k=9,h=((1,1),(2,.25),(3,.10),(4.02,.05))): t=T(d); return sum(g*np.sin(2*np.pi*f*m*t)*np.exp(-t*k*(1+.55*(m-1))) for m,g in h)*np.minimum(1,t/.003)
N=lambda s: 440*2**((s-69)/12)
def tune(seq,d=.5,k=9,**a): return room(mixd(*[(t,g,tone(N(n),d,k,**a)) for t,n,g in seq]),.35,.13,5000)
def sweep(a,b,d,e=((0,0),(.3,1),(1,0))): n=R.normal(0,1,int(d*SR)); return norm(res(n,cur(d,(0,a),(1,b)),500)*E1(d,*e))
glass=((1,1),(2.76,.35),(5.4,.12)); soft=((1,1),(2,.12)); game=((1,1),(3,.33),(5,.2),(7,.14))
add('mobil.otevrit',16,tune([(0,76,.8),(.07,83,1)],.4,10)); add('mobil.zavrit',16,tune([(0,81,.8),(.07,74,1)],.32,13))
add('mobil.klik',16,*[mixd((0,1,tone(1150*k,.05,75,soft)),(0,.25,norm(grit(.02,2500,8000,220)))) for k in (1,1.06)]); add('mobil.zpet',16,mixd((0,1,tone(780,.06,60,soft)),(.03,.6,tone(620,.06,60,soft))))
add('mobil.zprava',16,tune([(0,79,.9),(.11,84,.9),(.22,91,1)],.9,5.5,h=glass)); add('mobil.odeslat',16,room(mixd((0,.8,sweep(700,4200,.26)),(.16,.5,tone(N(91),.25,16,soft))),.25,.12,6000)); add('mobil.fotka',16,tune([(0,72,.8),(.09,76,.8),(.18,79,.8),(.27,84,1)],.8,6,h=glass))
add('mobil.odpocet',16,tone(N(84),.12,28,soft)); add('mobil.spoust',24,mixd((0,1,norm(grit(.05,1400,7500,110))),(.004,.5,thump(.06,260,.6,60)),(.085,.8,norm(grit(.06,1000,6000,90))),(.03,.18,sweep(2500,5200,.09)),(.09,.4,thump(.06,200,.6,60))))
add('mobil.tyc',16,mixd((0,.5,norm(grit(.34,1800,6500,7))),(.02,1,thump(.05,900,.5,70)),(.13,.9,thump(.05,1050,.5,70)),(.24,1,thump(.06,1250,.5,60))))
add('mobil.rozevrit',16,mixd((0,.4,norm(grit(.16,900,5200,7))),(.12,1,thump(.08,520,.5,60)),(.2,.7,tone(N(79),.3,10,soft)),(.28,.8,tone(N(86),.36,9,soft)))); add('mobil.odemceno',16,mixd((0,.8,thump(.04,1500,.5,80)),(.05,.9,tone(N(83),.2,14,soft)))); add('mobil.lista',16,norm(grit(.13,2200,7000,7)))
add('mobil.nabijim',16,tune([(0,67,.8),(.08,72,.9),(.16,79,1)],.7,7,h=glass)); add('mobil.slaba',16,tune([(0,76,1),(.14,72,1),(.28,67,1)],.4,11)); add('mobil.vybito',16,tune([(0,67,.9),(.16,62,.9),(.34,55,1)],.8,6)); add('mobil.srdce',16,mixd((0,.8,tone(N(84),.16,22,soft)),(.09,1,tone(N(91),.28,12,soft))))
add('mobil.hotovo',16,tune([(0,76,.9),(.08,81,1)],.5,8,h=glass)); add('mobil.chyba',16,tune([(0,60,1),(.13,56,1)],.22,16,h=game)); add('mobil.smazat',16,mixd((0,.9,sweep(3800,500,.28)),(.2,.7,thump(.12,150,.5,30)))); add('mobil.tisk',20,mixd(*[(i*.085,.8,norm(bp(R.normal(0,1,int(.06*SR)),900+i%2*500,3800)*np.hanning(int(.06*SR)))) for i in range(11)],(.96,.8,tone(N(88),.4,9,glass))))
add('mobil.svetlo_zap',16,mixd((0,1,norm(grit(.02,2000,7000,200))),(.01,.5,tone(1900,.12,30,soft)))); add('mobil.svetlo_vyp',16,mixd((0,1,norm(grit(.02,1500,5000,200))),(.01,.5,tone(1100,.10,34,soft))))
g8=lambda f0,f1,d,k: np.sign(np.sin(2*np.pi*np.cumsum(cur(d,(0,f0),(1,f1)))/SR))*np.exp(-T(d)*k)
b8=lambda x: lp(x,6500)*.7
add('mobil.hra.start',16,b8(mixd(*[(i*.075,1,g8(N(n),N(n),.09,9)) for i,n in enumerate((60,64,67,72))]))); add('mobil.hra.vyber',16,b8(g8(620,760,.05,18))); add('mobil.hra.jidlo',16,b8(mixd((0,1,g8(660,660,.05,10)),(.05,1,g8(990,990,.09,14))))); add('mobil.hra.skok',16,b8(g8(260,680,.13,9)))
add('mobil.hra.bod',16,b8(mixd((0,1,g8(988,988,.06,8)),(.06,1,g8(1319,1319,.2,12))))); add('mobil.hra.konec',16,b8(mixd(*[(i*.13,1,g8(N(n),N(n)*.96,.16,7)) for i,n in enumerate((67,63,60,53))]))); add('mobil.hra.rekord',16,b8(mixd(*[(i*.09,1,g8(N(n),N(n),.12 if i<5 else .5,6)) for i,n in enumerate((67,67,67,72,76,79))]))); add('mobil.hra.motor',16,b8(g8(180,330,.10,14))*.8)

# ---------------- nábytek ----------------
tick=lambda f: mixd((0,1,norm(res(np.r_[1.,np.zeros(int(.09*SR))],f,130))),(0,.4,norm(grit(.02,1500,6000,220))))
add('nabytek.hodiny',9,mixd((0,1,tick(1150)),(.75,.85,tick(860)))); add('nabytek.gong',26,room(mixd((0,1,tone(196,2.6,1.7,((1,1),(2.0,.6),(2.76,.45),(4.1,.25),(5.4,.15))))),.8,.2,3500))
def bubbles(): return mixd(*[(R.uniform(0,2.0),R.uniform(.3,1),(lambda d,f: np.sin(2*np.pi*np.cumsum(cur(d,(0,f),(1,f*1.9)))/SR)*np.hanning(int(d*SR)))(R.uniform(.03,.09),R.uniform(380,900))) for _ in range(12)])
add('nabytek.akvarium',9,bubbles(),bubbles(),bubbles())
def hum(d=3.2): t=T(d); return sum(np.sin(2*np.pi*f*t+f)*(.6+.4*np.sin(2*np.pi*r*t+r*9)) for f,r in ((73.4,.31),(110.3,.63),(146.8,.94),(220.6,.47)))*np.hanning(len(t))**.5+.25*bp(R.normal(0,1,len(t)),800,2600)*np.hanning(len(t))**2
add('nabytek.casostroj',12,hum()); 
def tv(sc): return bp(tune([(i*.21,n,.8) for i,n in enumerate(sc)],.4,8,h=game),350,3000)
add('nabytek.televize',12,tv((72,76,79,76,74,77,81,79)),tv((67,72,71,74,72,76,79,84)),tv((79,77,76,74,72,71,69,67)))
add('nabytek.lednice',7,lp(sum(np.sin(2*np.pi*f*T(3))*g for f,g in ((50,1),(100,.8),(150,.4),(300,.12)))*np.hanning(3*SR)**.5,500))

# ---------------- pravěký park ----------------
def loop(n,k,a,d=1.15): x=rate(load(n)[int(a*SR):int((a+d*k+.1)*SR)],k)[:int(d*SR)]; w=np.minimum(1,np.minimum(np.arange(len(x)),np.arange(len(x))[::-1])/(.22*SR)); return norm(x)*np.sin(w*np.pi/2)
def raw(x): return x
add('dino.spanek',22,*[room(mixd((0,1,lp(an('breathing_1-30709-A',.42*k,0,1.5),1800)),(.1,.6,rum(an('cow_5-194899-A',.24*k,0,1.4),17,.9))),.4,.15,1200) for k in (1,.9)])
add('park.klavesa',10,*[mixd((0,1,tone(f,.09,18,soft)),(0,.2,grit(.015,2500,7000,250))) for f in (1318,1397)]); add('park.ano',14,mixd((0,1,tone(1175,.12,8,game)),(.13,1,tone(1760,.35,8,game)))); add('park.ne',14,lp(mixd(*[(i*.2,1,np.sign(np.sin(2*np.pi*148*T(.15)))*np.hanning(int(.15*SR))**.3) for i in range(3)]),2600))
def servo(d,a,b): return .5*lp(np.sign(np.sin(2*np.pi*np.cumsum(cur(d,(0,a),(.2,b),(.85,b),(1,a*.7)))/SR)),900)*cur(d,(0,0),(.06,1),(.92,1),(1,0))+.35*bp(R.normal(0,1,int(d*SR)),900,5200)*cur(d,(0,1),(.12,.5),(.8,.35),(1,0))
add('park.dvere',24,room(mixd((0,.9,norm(grit(.16,300,3500,18))),(0,.6,thump(.2,90,.5,20)),(.08,.7,norm(servo(.55,60,120))),(.62,.9,thump(.25,70,.5,16)),(.62,.3,grit(.12,600,4000,35))),.7,.2,1800)); add('park.zavrit',24,room(mixd((0,.7,norm(servo(.45,120,65))),(.42,1,thump(.35,58,.5,11)),(.42,.5,norm(grit(.2,400,3800,26)))),.8,.25,1500))
def spark(): n=int(.4*SR); g=(R.random(n)<.004)*R.normal(0,1,n); return hp(lfilter([1],[1,-.93],g),700)*np.exp(-T(.4)*7)+.35*np.sign(np.sin(2*np.pi*100*T(.4)))*np.exp(-T(.4)*9)*(.5+.5*np.sin(2*np.pi*37*T(.4)))
add('park.vyboj',22,*[mixd((0,1,norm(spark())),(0,.7,norm(grit(.07,900,9000,60)))) for _ in range(3)]); add('park.proud',7,lp(sum(np.sin(2*np.pi*f*T(1.7))*g for f,g in ((100,1),(200,.6),(300,.5),(500,.25),(700,.2)))*np.hanning(int(1.7*SR))**.4,1500))
add('park.sirena',90,room(norm(sum(g*np.sin(2*np.pi*np.cumsum(cur(1.6,(0,420),(.5,760),(1,420)))*k/SR) for k,g in ((1,1),(2,.5),(3,.45),(5,.2)))*cur(1.6,(0,0),(.03,1),(.97,1),(1,0))),1.0,.25,2400))
add('park.strela',30,*var(2,lambda k:room(mixd((0,1,norm(bp(R.normal(0,1,int(.22*SR)),350*k,4200)*np.exp(-T(.22)*26))),(0,.8,thump(.12,170*k,.4,34)),(.09,.25,norm(grit(.05,2000,7000,90)))),.4,.12,3000))); add('park.nabit',12,mixd((0,.7,norm(grit(.035,1500,6000,110))),(.18,1,norm(grit(.04,900,4500,90))),(.18,.5,thump(.05,240,.6,60)),(.33,.5,norm(grit(.02,2500,7000,160))))); add('park.zasah',20,mixd((0,1,thump(.09,210,.5,45)),(0,.6,norm(grit(.05,900,5000,80))),(.04,.4,tone(1568,.18,18,soft))))
add('park.motor',26,loop('engine_4-186935-A',.62,.4)); add('park.jizda',40,loop('engine_5-243773-A',.95,1.0)); add('park.start',26,mixd((0,.7,norm(lp(np.sign(np.sin(2*np.pi*np.cumsum(27*np.ones(int(.55*SR)))/SR))*(.6+.4*np.sin(2*np.pi*9*T(.55))),1500)*cur(.55,(0,0),(.05,1),(.9,1),(1,0)))),(.5,1,norm(rate(load('engine_4-186935-A')[int(.4*SR):int(1.9*SR)],np.array([.5,1.0,.62])))*1)))
add('park.klakson',60,room(an('car_horn_4-178402-A',.92,0,.8,((0,1),(1,1))),.5,.15,3500)); add('park.brzda',26,norm(bp(R.normal(0,1,int(.5*SR)),1200,3400)*cur(.5,(0,0),(.1,1),(.6,.7),(1,0))+.6*res(R.normal(0,1,int(.5*SR)),1750,60)))

if __name__=='__main__':
    rp=sys.argv[1]; out=rp+'/assets/squarestar/sounds/'; J=rp+'/assets/squarestar/sounds.json'; j={k:v for k,v in json.load(open(J)).items() if k.split('.')[0] not in ('dino','mobil','nabytek','park')}; tot=0
    for name,(xs,dist) in S.items():
        cat={'dino':'neutral','mobil':'master','nabytek':'block','park':'block'}[name.split('.')[0]]; l=[]
        for i,x in enumerate(xs):
            assert np.isfinite(x).all() and .5<np.abs(x).max()<=.95,name; p=name.replace('.','/')+(str(i+1) if len(xs)>1 else ''); f=out+p+'.ogg'; os.makedirs(os.path.dirname(f),exist_ok=True)
            subprocess.run(['ffmpeg','-y','-loglevel','error','-f','f32le','-ar',str(SR),'-ac','1','-i','-','-c:a','libvorbis','-q:a','3',f],input=x.astype('f4').tobytes(),check=True); tot+=os.path.getsize(f); l.append({'name':'squarestar:'+p,'attenuation_distance':dist})
        j[name]={'sounds':l}
    json.dump(j,open(J,'w'),indent=1); print(len(S),'zvuků',sum(len(v[0]) for v in S.values()),'souborů',tot//1024,'kB')
    if len(sys.argv)>2:
        from scipy.signal import spectrogram; from PIL import Image,ImageDraw
        P=[n for n in S if n.startswith('dino') and n.split('.')[2] in('roar','idle','hurt','death')]+['mobil.zprava','mobil.spoust','mobil.hra.konec']; im=Image.new('RGB',(6*220,((len(P)+5)//6)*170),(20,20,30)); d=ImageDraw.Draw(im)
        for i,n in enumerate(P):
            x=S[n][0][0]; f,t,s=spectrogram(x,SR,nperseg=1024,noverlap=768); s=10*np.log10(s[:130]+1e-10); s=np.clip((s-s.max()+70)/70,0,1)[::-1]; a=(np.stack([s,s**2,(1-s)*s*2],-1)*255).clip(0,255).astype('u1'); X,Y=i%6*220,i//6*170; im.paste(Image.fromarray(a).resize((212,146)),(X,Y+18)); d.text((X+2,Y+3),f'{n} {len(x)/SR:.1f}s',fill=(255,230,120))
        im.save(sys.argv[2])
