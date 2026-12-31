#!/usr/bin/env python3
"""Vlastní zvuky SquareStaru (dinosauři, mobil, nábytek): všechno se počítá z ničeho, nic není nahrané odjinud.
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
def add(name,dist,*xs): S[name]=([fade(norm(x)) for x in xs],dist)
def var(n,fn): return [fn(1+R.uniform(-.09,.09)) for _ in range(n)]

# ---------------- T-Rex: hluboký řev z hrudníku ----------------
def trex(k,d=2.7,top=118):
    f=cur(d,(0,62),(.12,top),(.45,top*.92),(.75,74),(1,44))*k; e=E1(d,(0,0),(.05,.7),(.16,1),(.6,.95),(.85,.45),(1,0)); o=cur(d,(0,300),(.15,620),(.6,560),(1,280))*k
    v=voice(d,f,[(o,130,1),(o*2.1,220,.6),(2300*k,500,.18)],e,(31,.62),.42,.045,.8,3.2,.9); low=voice(d,f*.5,[(110,70,1),(210,90,.6)],e,(17,.7),.1,.05,0,2.0)
    return room(v*.8+low*.75,.9,.28,1800)
def growl(k,d=1.5,f=41): e=E1(d,(0,0),(.2,.8),(.6,1),(1,0)); return room(voice(d,cur(d,(0,f),(.5,f*1.25),(1,f*.85))*k,[(230*k,90,1),(520*k,160,.5),(1100*k,300,.12)],e,(19,.85),.32,.06,.5,2.2),.5,.18,1500)
add('dino.trex.roar',64,*var(3,trex)); add('dino.trex.idle',32,*var(3,growl)); add('dino.trex.hurt',40,*var(2,lambda k:trex(k*1.15,.85,150)))
add('dino.trex.death',64,room(mixd((0,1,norm(trex(.95,3.2,96)*np.linspace(1,.6,len(trex(.95,3.2,96)))))),.6,.1)); add('dino.trex.bite',28,*var(2,lambda k:mixd((0,.6,norm(growl(1.4*k,.45,70))),(.20,1,snap(95*k)))))
add('dino.trex.step',30,*var(3,lambda k:mixd((0,1,thump(.5,58*k,.5,11)),(.0,.35,norm(grit(.28,90,900,16))),(.05,.12,norm(grit(.25,1500,5000,20))))))
# ---------------- raptor: štěkot, klapání, skřek ----------------
def bark(k,d=.34): f=cur(d,(0,430),(.18,860),(.5,720),(1,380))*k; return voice(d,f,[(1150*k,220,1),(2500*k,400,.6),(3900*k,700,.25)],E1(d,(0,0),(.08,1),(.55,.8),(1,0)),(62,.55),.35,.04,.5,2.6,.8)
def click(k,n=11):
    t=0; l=[]
    for i in range(n): c=np.r_[1.,np.zeros(int(.05*SR))]; c=norm(res(c,1350*k,160)+.6*res(c,2700*k,300)); l.append((t,.35+.65*np.sin(np.pi*(i+.5)/n),c)); t+=.052+R.uniform(-.006,.006)+i*.0016
    return mixd(*l)
def screech(k,d=1.15): f=cur(d,(0,520),(.10,1250),(.4,1420),(.7,1080),(1,600))*k*(1+.05*np.sin(2*np.pi*31*T(d))); return voice(d,f,[(1500*k,260,1),(2900*k,420,.8),(4300*k,800,.35)],E1(d,(0,0),(.06,1),(.65,.9),(1,0)),(74,.6),.45,.05,.7,3.2,.7)
add('dino.raptor.idle',28,*[room(click(k),.3,.12,4000) for k in (1,.88)],*[room(mixd((0,1,bark(k)),(.27,.7,bark(k*.92,.25))),.4,.15,4000) for k in (1,1.1)])
add('dino.raptor.roar',44,*[room(screech(k),.7,.2,4500) for k in (1,.92,1.08)]); add('dino.raptor.hurt',30,*[room(screech(k*1.2,.38),.3,.12,5000) for k in (1,1.12)])
add('dino.raptor.death',36,room(mixd((0,1,norm(screech(.95,.7)*np.linspace(1,.7,int(.7*SR)))),(.55,.6,norm(voice(.9,cur(.9,(0,700),(1,190)),[(900,200,1),(1900,350,.5)],E1(.9,(0,0),(.1,1),(1,0)),(34,.7),.4,.05))) ),.6,.2,3500))
add('dino.raptor.bite',20,*var(2,lambda k:mixd((0,.55,norm(bark(1.1*k,.2))),(.13,1,snap(210*k))))); add('dino.raptor.step',12,*var(3,lambda k:mixd((0,.7,thump(.12,120*k,.5,40)),(0,.6,norm(grit(.10,700,4000,55))))))
# ---------------- triceratops: troubení a frkání ----------------
def bellow(k,d=1.7,f0=122): f=cur(d,(0,f0*.8),(.2,f0*1.15),(.7,f0),(1,f0*.62))*k; return room(voice(d,f,[(390*k,110,1),(820*k,170,.65),(1700*k,350,.18)],E1(d,(0,0),(.1,.9),(.6,1),(1,0)),(24,.35),.2,.025,.4,2.3),.8,.22,2200)
def snort(k,d=.55): n=R.normal(0,1,int(d*SR)); e=E1(d,(0,0),(.06,1),(.25,.35),(.4,.8),(1,0)); return norm((bp(n,250*k,1100*k)+.5*bp(n,1500*k,4200*k)*np.clip(np.sin(2*np.pi*27*T(d))+.6,0,1))*e)
add('dino.trike.idle',30,*[room(snort(k),.3,.12) for k in (1,.85)],*[mixd((0,.7,norm(bellow(k,.8,86))),(.6,.5,snort(k))) for k in (1,.92)])
add('dino.trike.roar',52,*var(2,bellow)); add('dino.trike.hurt',32,*var(2,lambda k:bellow(k*1.2,.55,150))); add('dino.trike.death',44,bellow(.85,2.5,112)); add('dino.trike.bite',24,*var(2,lambda k:mixd((0,.7,snort(k,.3)),(.14,1,thump(.25,95*k,.5,18)),(.14,.7,norm(grit(.12,500,3000,40))))))
add('dino.trike.step',22,*var(3,lambda k:mixd((0,1,thump(.3,74*k,.5,17)),(0,.35,norm(grit(.18,150,1400,26))))))
# ---------------- brachiosaurus: dlouhé „velrybí“ volání ----------------
def song(k,d=3.4):
    f=cur(d,(0,95),(.25,172),(.5,150),(.72,196),(1,92))*k*(1+.012*np.sin(2*np.pi*4.6*T(d))); return room(voice(d,f,[(330*k,90,1),(640*k,140,.5),(1300*k,300,.10)],E1(d,(0,0),(.15,.8),(.5,.85),(.75,1),(1,0)),(12,.12),.08,.010,.35,1.5,1.3),1.5,.42,1600)
add('dino.brachio.idle',72,*[song(k) for k in (1,.88,1.08)]); add('dino.brachio.roar',72,song(1.15,2.4)); add('dino.brachio.hurt',48,song(1.3,.9)); add('dino.brachio.death',72,song(.72,3.8)); add('dino.brachio.bite',24,snort(.7)); add('dino.brachio.step',36,*var(3,lambda k:mixd((0,1,thump(.6,46*k,.5,9)),(0,.3,norm(grit(.35,80,600,13))))))
# ---------------- pteranodon: skřehotání a mávnutí blány ----------------
def caw(k,d=.6): f=cur(d,(0,760),(.15,1180),(.6,1010),(1,620))*k; return voice(d,f,[(1700*k,300,1),(3100*k,500,.7)],E1(d,(0,0),(.05,1),(.6,.8),(1,0)),(88,.7),.5,.05,.8,3.0,.6)
add('dino.ptero.idle',40,*[room(mixd((0,1,caw(k)),(.62,.75,caw(k*.95,.42))),.8,.22,4500) for k in (1,1.1,.9)]); add('dino.ptero.roar',52,*[room(caw(k,1.1),.9,.25,4500) for k in (1.05,.95)]); add('dino.ptero.hurt',32,room(caw(1.25,.3),.3,.15)); add('dino.ptero.death',44,room(caw(.8,1.2)*np.linspace(1,.5,int(1.2*SR)),.9,.25)); add('dino.ptero.bite',22,*var(2,lambda k:snap(260*k)))
def flap(k,d=.36): n=R.normal(0,1,int(d*SR)); return norm(bp(n,90,700*k)*E1(d,(0,0),(.35,1),(.5,.5),(1,0))+.25*bp(n,900,3500)*E1(d,(0,0),(.4,1),(.6,0),(1,0)))
add('dino.ptero.step',22,*var(3,flap))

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

if __name__=='__main__':
    rp=sys.argv[1]; out=rp+'/assets/squarestar/sounds/'; J=rp+'/assets/squarestar/sounds.json'; j={k:v for k,v in json.load(open(J)).items() if k.split('.')[0] not in ('dino','mobil','nabytek')}; tot=0
    for name,(xs,dist) in S.items():
        cat={'dino':'neutral','mobil':'master','nabytek':'block'}[name.split('.')[0]]; l=[]
        for i,x in enumerate(xs):
            assert np.isfinite(x).all() and .5<np.abs(x).max()<=.9,name; p=name.replace('.','/')+(str(i+1) if len(xs)>1 else ''); f=out+p+'.ogg'; os.makedirs(os.path.dirname(f),exist_ok=True)
            subprocess.run(['ffmpeg','-y','-loglevel','error','-f','f32le','-ar',str(SR),'-ac','1','-i','-','-c:a','libvorbis','-q:a','3',f],input=x.astype('f4').tobytes(),check=True); tot+=os.path.getsize(f); l.append({'name':'squarestar:'+p,'attenuation_distance':dist})
        j[name]={'sounds':l}
    json.dump(j,open(J,'w'),indent=1); print(len(S),'zvuků',sum(len(v[0]) for v in S.values()),'souborů',tot//1024,'kB')
    if len(sys.argv)>2:
        from scipy.signal import spectrogram; from PIL import Image,ImageDraw
        P=[n for n in S if n.startswith('dino') and n.split('.')[2] in('roar','idle','step')]+['mobil.zprava','mobil.spoust','mobil.hra.konec']; im=Image.new('RGB',(6*220,((len(P)+5)//6)*170),(20,20,30)); d=ImageDraw.Draw(im)
        for i,n in enumerate(P):
            x=S[n][0][0]; f,t,s=spectrogram(x,SR,nperseg=1024,noverlap=768); s=10*np.log10(s[:130]+1e-10); s=np.clip((s-s.max()+70)/70,0,1)[::-1]; a=(np.stack([s,s**2,(1-s)*s*2],-1)*255).clip(0,255).astype('u1'); X,Y=i%6*220,i//6*170; im.paste(Image.fromarray(a).resize((212,146)),(X,Y+18)); d.text((X+2,Y+3),f'{n} {len(x)/SR:.1f}s',fill=(255,230,120))
        im.save(sys.argv[2])
