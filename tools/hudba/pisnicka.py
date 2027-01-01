# „Tlupa z Marsu“ – původní veselá skladba pro lobby SquareStaru (harmonika, pískání, tuba, banjo, žestě, bubínek).
# Všechno (noty, nástroje, bicí, dozvuk) vzniká jen výpočtem, žádné cizí nahrávky ani cizí melodie.  python3 pisnicka.py vystup.wav [stopy.npz]
import numpy as np, sys, wave
from scipy.signal import butter, sosfilt, fftconvolve
SR=44100; BPM=132; B=60/BPM; BAR=4*B; R=np.random.default_rng(2027); TAU=2*np.pi
BARS=92; N=int((BARS*BAR+6)*SR); bus={k:np.zeros((N,2)) for k in('bass','acc','mel','pluck','brass','bell','drum','kick','fx')}; send={k:np.zeros((N,2)) for k in('rev','dly')}
NN={'C':0,'D':2,'E':4,'F':5,'G':7,'A':9,'B':11}
def m(n):   # 'F#5' -> MIDI
    s=1 if '#' in n else 0; return NN[n[0]]+s+12*(int(n[-1])+1)
hz=lambda k:440*2**((k-69)/12)
_t={}
def table(kind,f,cut):
    """jedna perioda vlny jen s harmonickými pod 15 kHz (nic neskřípe); cut = měkký horní filtr"""
    key=(kind,round(f,1),int(cut)); 
    if key in _t: return _t[key]
    n=np.arange(1,max(2,int(15000/f))+1); a={'saw':1/n,'sq':(n%2)/n,'tri':(n%2)/n**2*np.where(n%4==1,1,-1),'org':np.where(n<9,1/n**1.5,0)}[kind].astype(float); a=a/np.sqrt(1+(n*f/cut)**4); p=np.arange(4096)/4096*TAU
    w=sum(q*np.sin(k*p) for k,q in zip(n,a) if abs(q)>1e-5); _t[key]=w/np.max(np.abs(w)); return _t[key]
def osc(w,f,n,ph=0.,vib=None):
    fr=np.full(n,f) if np.isscalar(f) else f; 
    if vib is not None: fr=fr*vib
    x=(ph+np.cumsum(fr)/SR)%1*4096; i=x.astype(int); q=x-i; return w[i%4096]*(1-q)+w[(i+1)%4096]*q
def env(n,a,d,s,r,hold):
    t=np.arange(n)/SR; e=np.where(t<a,t/max(a,1e-4),s+(1-s)*np.exp(-(t-a)/max(d,1e-4))); k=int(hold*SR)
    if k<n: e[k:]=e[min(k,n-1)]*np.exp(-np.arange(n-k)/SR/max(r,1e-3))
    return e
def put(b,t,x,g=1.,pan=0.,rev=0.,dly=0.):
    i=int(t*SR)
    if i>=N or i<0: return
    if x.ndim==1: x=np.stack([x*np.cos((pan+1)*np.pi/4),x*np.sin((pan+1)*np.pi/4)],1)*1.2
    x=x[:N-i]*g; bus[b][i:i+len(x)]+=x
    if rev: send['rev'][i:i+len(x)]+=x*rev
    if dly: send['dly'][i:i+len(x)]+=x*dly
flt=lambda x,c,k='low',o=2: sosfilt(butter(o,np.array(c)/(SR/2),k,output='sos'),x,axis=0)
# ---------------- nástroje ----------------
tt=lambda s:np.arange(int(s*SR))/SR
def harmonika(t,d,notes,g=.12,tr=0,pan=0,cut=3600,akc=1.):
    """tahací harmonika: každý tón hrají tři jazýčky trochu rozladěné proti sobě (proto se vlní)"""
    n=int((d+.09)*SR); x=np.arange(n)/SR; e=env(n,.014,.25,.78,.03,d)*(1+.35*akc*np.exp(-x*16)); o=np.zeros((n,2))
    for k in notes:
        f=hz(k+tr)
        for dt,p,w,c in((-.09,-.6,'saw',cut),(.0,0,'sq',cut*.8),(.1,.6,'saw',cut)): v=osc(table(w,f,c),f*2**(dt/12),n,R.random()); o[:,0]+=v*(1-p)/2; o[:,1]+=v*(1+p)/2
        o+=(osc(table('sq',f/2,1400),f/2,n,0)*.35)[:,None]
    o*=np.array([1-max(0,pan),1+min(0,pan)]); put('acc',t,o*e[:,None]*(1+.05*np.sin(TAU*6*x))[:,None],g/len(notes)**.6,rev=.16)
def piskani(t,d,k,g=.2,tr=0,pan=.1,prev=None):
    """pískání pusou: skoro čistý tón, náběh zespodu, vibrato a trocha dechu"""
    n=int((d+.08)*SR); f=hz(k+12+tr); x=np.arange(n)/SR; f0=hz(prev+12+tr) if prev else f*.9; fr=(f+(f0-f)*np.exp(-x/.018))*(1+.009*np.clip((x-.14)/.15,0,1)*np.sin(TAU*6.1*x)); ph=TAU*np.cumsum(fr)/SR; e=env(n,.022,.5,.85,.04,d)
    br=flt(R.normal(size=n),[min(f*.8,9000),min(f*1.3,14000)],'band',1)*.22; put('mel',t,(np.sin(ph)+.07*np.sin(2*ph)+.03*np.sin(3*ph)+br)*e,g,pan,rev=.38,dly=.12)
def struna(f,sec,jas=.5,tlum=.996):
    """drnknutá struna (Karplus–Strong): šum obíhá ve smyčce a postupně měkne"""
    n=int(sec*SR*1.04)+4; P=max(2,int(round(SR/f-.5*(1-.5*jas)))); b=R.uniform(-1,1,P); b=flt(np.tile(b,3),min(1500+jas*9000,15000),'low',1)[P:2*P]; b-=b.mean(); o=np.empty(n+P); o[:P]=b; i=P
    while i<n+P: q=o[i-P:i]; r=np.concatenate([[o[i-P-1] if i>P else q[-1]],q[:-1]]); c=tlum*(.5*(q+r)*(1-jas*.5)+q*jas*.5); j=min(P,n+P-i); o[i:i+j]=c[:j]; i+=P
    skut=SR/(P+.5*(1-jas*.5)); return np.interp(np.arange(int(sec*SR))*f/skut,np.arange(n),o[:n])   # doladění na přesnou výšku
def pizz(t,k,g=.4,pan=-.2,tr=0,b='pluck'):   # smyčce brnkané prsty
    f=hz(k+tr); x=tt(.5); y=struna(f,.5,.12,.975)*np.exp(-x*6)+.6*np.sin(TAU*f*x)*np.exp(-x*12); put(b,t,y*np.minimum(1,x/.002),g,pan,rev=.3)
def banjo(t,k,g=.2,pan=.45,tr=0): f=hz(k+tr); x=tt(.6); y=struna(f,.6,.75,.985)*np.exp(-x*5); put('pluck',t,flt(y,[260,7500],'band',1)*np.minimum(1,x/.001),g,pan,rev=.12)
def tuba(t,d,k,g=.5,tr=0):
    f=hz(k+tr); n=int((d+.06)*SR); x=np.arange(n)/SR; fr=f*(1-.06*np.exp(-x*45)); e=env(n,.016,.18,.62,.035,d); y=osc(table('saw',f,330),fr,n)*(1+.5*np.exp(-x*14))+.8*np.sin(TAU*f*x)+.25*osc(table('saw',f,900),fr,n)*np.exp(-x*9); put('bass',t,np.tanh(y*.9)*e,g)
def zeste(t,d,notes,g=.2,tr=0):              # žesťový sbor: ostrý nástup, pak se zavře
    n=int((d+.07)*SR); x=np.arange(n)/SR; e=env(n,.02,.16,.7,.04,d); o=np.zeros((n,2))
    for i,k in enumerate(notes):
        f=hz(k+tr); fr=f*(1-.03*np.exp(-x*38)); hot=np.exp(-x*7)
        for dt,p in((-.06,-.7),(.05,.7)): v=osc(table('saw',f,1300),fr*2**(dt/12),n,R.random())+osc(table('saw',f,4200),fr*2**(dt/12),n,R.random())*(.25+.7*hot); o[:,0]+=v*(1-p)/2; o[:,1]+=v*(1+p)/2
    put('brass',t,o*e[:,None],g/len(notes)**.6,rev=.3)
def zvonky(t,k,g=.1,pan=0,tr=0): f=hz(k+12+tr); x=tt(1.3); put('bell',t,(np.sin(TAU*f*x)*np.exp(-x*4)+.4*np.sin(TAU*f*2.76*x)*np.exp(-x*9)+.16*np.sin(TAU*f*5.4*x)*np.exp(-x*20))*np.minimum(1,x/.001),g,pan,rev=.35,dly=.08)
def fagot(t,d,k,g=.3,tr=0): f=hz(k+tr); n=int((d+.05)*SR); x=np.arange(n)/SR; y=osc(table('saw',f,1500),f,n); y=flt(y,[330,640],'band',1)*1.6+y*.35; put('mel',t,y*env(n,.02,.3,.75,.03,d),g,-.25,rev=.25)
def hej(t,g=.3,hi=0):
    """parta křikne „hej!“ – hlasivky (pila) přes formanty, které se posunou z e do j"""
    x=tt(.34); n=len(x); o=np.zeros((n,2)); w=np.clip((x-.09)/.14,0,1)
    for i in range(9):
        f=(150,165,185,210,240,262,290,310,135)[i]*(1+.03*R.normal())*(1+.15*hi); fr=f*(1.12-.3*x/.34); src=osc(table('saw',f,6000),fr,n,R.random())+.25*R.normal(size=n)*np.exp(-x*30); y=0
        for a,c,q in((530,300,1.),(1750,2250,.7),(2500,2900,.4)): y=y+(flt(src,[a*.86,a*1.16],'band',1)*(1-w)+flt(src,[c*.86,c*1.16],'band',1)*w)*q
        y*=np.minimum(1,x/.012)*np.exp(-np.maximum(0,x-.13)*15); p=(i-4)/4.5; d=int(R.uniform(0,.014)*SR); y=np.roll(y,d); y[:d]=0; o[:,0]+=y*(1-p)/2; o[:,1]+=y*(1+p)/2
    put('fx',t,o,g,rev=.35)
# ---------------- bicí ----------------
def kopak(t,g=.9): x=tt(.3); put('kick',t,np.tanh((np.sin(TAU*(56*x+95*.03*(1-np.exp(-x/.03))))*np.exp(-x*11)+.2*np.exp(-x*380)*R.normal(size=len(x)))*1.4),g*.6)
def bubinek(t,g=.4): x=tt(.2); y=flt(R.normal(size=(len(x),2)),[1400,9500],'band',1)*np.exp(-x*24)[:,None]*1.2+(np.sin(TAU*215*x)*np.exp(-x*32))[:,None]*.7; put('drum',t,y,g*.5,rev=.14)
def tambur(t,g=.14,pan=.4): x=tt(.16); put('drum',t,(flt(R.normal(size=len(x)),6800,'high',2)+.3*np.sin(TAU*8300*x)+.25*np.sin(TAU*9700*x))*np.exp(-x*26)*np.minimum(1,x/.004),g*.6,pan)
def drivko(t,f=900,g=.2,pan=-.4): x=tt(.12); put('drum',t,(np.sin(TAU*f*x)+.5*np.sin(TAU*f*1.52*x))*np.exp(-x*48),g,pan,rev=.25)
def tlesk(t,g=.3): x=tt(.22); e=sum(np.where(x>=o,np.exp(-(x-o)*(170 if o<.02 else 26)),0) for o in(0,.009,.019,.026)); put('drum',t,flt(R.normal(size=(len(x),2)),[1000,7000],'band',1)*e[:,None],g*.35,rev=.25)
def cinel(t,g=.2): x=tt(2.2); put('drum',t,flt(R.normal(size=(len(x),2)),4800,'high',2)*np.exp(-x*2.4)[:,None],g*.4,rev=.2)
def virblik(t,d,a,z):
    for i in range(int(d/(B/8))): q=i/(d/(B/8)); bubinek(t+i*B/8,a+(z-a)*q)
def sklouz(t,d,f0,f1,g=.1): x=tt(d); q=x/d; put('fx',t,np.sin(TAU*np.cumsum(f0*(f1/f0)**q)/SR)*np.sin(np.pi*np.clip(q*1.02,0,1))**.5,g,.2,rev=.35)   # píšťalka na posuvníku
def prasklo(t,g=.25): x=tt(.12); put('fx',t,np.sin(TAU*np.cumsum(260+1500*x/.12)/SR)*np.exp(-x*30),g,0,rev=.2)
# ---------------- noty (vlastní melodie, a moll / C dur) ----------------
CH={'Am':['A2','E2',['A3','C4','E4']],'Dm':['D2','A2',['A3','D4','F4']],'E':['E2','B2',['G#3','B3','E4']],'F':['F2','C3',['A3','C4','F4']],'C':['C3','G2',['G3','C4','E4']],'G':['G2','D2',['G3','B3','D4']]}
CA='Am Am Dm E Am F Dm/E Am'.split(); CB='C C G G F C G E'.split(); CS='Dm Am E Am Dm Am E Am'.split()
A_=[['E5','C5','A4','C5','E5:2','A5:2'],['G#5','A5','G#5','E5','C5:2','A4','-'],['F5','D5','A4','D5','F5:2','A5:2'],['G#5','B5','A5','G#5','E5:3','-'],['E5','C5','A4','C5','E5:2','A5:2'],['C6','A5','F5','A5','C6:2','A5:2'],['D5','F5','A5','F5','E5','D5','C5','B4'],['A4','E5','A5','-','A4:2','-:2']]
B_=[['G5:3','E5','C5:2','E5:2'],['G5','A5','G5','E5','C5:3','-'],['D5:3','B4','G4:2','B4:2'],['D5','E5','D5','B4','G4:3','-'],['A4','C5','F5:2','A5:2','G5','F5'],['E5:2','G5:2','C6:3','-'],['B5','A5','G5','F5','D5:2','B4:2'],['E5','F5','G#5','B5','E5:2','-:2']]
S_=[['D4','-','F4','-','A4','G#4','A4:2'],['C4','-','E4','-','A4','G#4','A4:2'],['B3','-','D4','-','G#4','F4','E4:2'],['A3','C4','E4','A4','C5:2','-:2'],['D4','-','F4','-','A4','G#4','A4:2'],['E4','-','A4','-','C5','B4','C5:2'],['B4','G#4','F4','E4','D4','B3','G#3','B3'],['A3:2','E4:2','A3:2','-:2']]
SW=.13   # houpavý rytmus: každá druhá osmina trochu později
def mel(M,b0):
    o=[]
    for i,br in enumerate(M):
        p=0
        for q in br:
            n,_,l=q.partition(':'); l=int(l or 1)
            if n!='-': s=p*.5+(SW if p%2 else 0); e=(p+l)*.5+(SW if (p+l)%2 else 0); o.append(((b0+i)*BAR+s*B,(e-s)*B,m(n)))
            p+=l
        assert p==8,(i,br)
    return o
def akord(c,q): return c.split('/')[0 if q<2 or '/' not in c else 1]
def doprovod(b,c,tr=0,sila=1.,basa='tuba',akc='acc',hust=0):
    """um-pa um-pa: basa na těžkou dobu, akord na lehkou"""
    for q in range(4):
        d=CH[akord(c,q)]; t=b*BAR+q*B
        if q%2==0:
            k=m(d[0] if q==0 or '/' in c else d[1]); tuba(t,.62*B,k,.33*sila,tr) if basa=='tuba' else pizz(t,k+12,.5*sila,-.1,tr,'bass')
        else:
            n=[m(x) for x in d[2]]; harmonika(t,.3*B,n,.088*sila,tr,-.35) if akc=='acc' else [pizz(t+.008*i,x,.2*sila,-.4+.3*i,tr) for i,x in enumerate(n)]
            if hust: [banjo(t+.5*B+SW*B+.012*i,x+12,.2*sila,.5,tr) for i,x in enumerate(n)]
        if hust: banjo(t,m(d[2][q%3])+12,.3*sila,.5,tr)
def bici(b,kind,fill=False):
    t=b*BAR
    for q in range(4):
        if kind>=1: tambur(t+(q+.5)*B+SW*B,.13); tambur(t+q*B,.06)
        if kind>=2:
            if q%2==0: kopak(t+q*B)
            else: bubinek(t+q*B,.4); tlesk(t+q*B,.22 if kind>2 else .1)
            bubinek(t+(q+.5)*B+SW*B,.09)
    if kind>=3: kopak(t+1.5*B+SW*B,.5)
    if fill: [bubinek(t+3*B+i*B/4,.2+.07*i) for i in range(4)]
def hraj(M,b0,kdo,tr=0,g=1.):
    last=None
    for t,d,k in mel(M,b0):
        st=min(d*.8,d-.03)
        if kdo=='pisk': piskani(t,d*.9,k,.17*g,tr,.1,last)
        if kdo=='harm': harmonika(t,st,[k],.17*g,tr,.15,4600)
        if kdo=='zeste': zeste(t,st,[k,k-12],.23*g,tr)
        if kdo=='zvon': zvonky(t,k,.13*g,.35,tr)
        if kdo=='pizz': pizz(t,k,.5*g,-.15,tr); fagot(t,st*.8,k-12,.3*g,tr)
        if kdo=='banjo': banjo(t,k,.42*g,.35,tr)
        last=k
# ---------------- skladba ----------------
b=0
for i in range(4):                       # úvod: kdo to sem leze?
    for q in range(4): drivko(b*BAR+q*B,(900,1150)[q%2],.2,(-.4,.4)[q%2]); drivko(b*BAR+(q+.5)*B+SW*B,900,.08,-.4) if i else None
    if i<3: pizz(b*BAR,m('A2')+12,.5,-.1,0,'bass'); pizz(b*BAR+2*B,m('E2')+12,.45,-.1,0,'bass')
    if i==2: [pizz(b*BAR+(1+2*j)*B,m(x),.25,.2) for j in(0,1) for x in('A3','C4','E4')]
    b+=1
sklouz((b-1)*BAR,1.9*B,500,1900,.09); virblik((b-1)*BAR+2*B,2*B,.05,.4); hej((b-1)*BAR+2*B,.0); hej(b*BAR-B,.3)
def cast(M,C,kind,hraci,tr=0,basa='tuba',akc='acc',hust=0,sila=1.,hejy=()):
    global b
    s=b
    for k,g in hraci: hraj(M,s,k,tr,g)
    for i,c in enumerate(C): doprovod(b,c,tr,sila,basa,akc,hust); bici(b,kind,i==7); b+=1
    for i in hejy: hej((s+i)*BAR+3*B,.3)
cast(A_,CA,1,[('pisk',.85)],basa='pizz',akc='pizz',hejy=(7,),sila=1.5)                         # A: pískání
cinel(b*BAR,.2); cast(A_,CA,2,[('harm',1),('pisk',.55)],hust=1,hejy=(3,7))             # A: celá kapela
cinel(b*BAR,.24); cast(B_,CB,2,[('harm',.95),('zvon',.9)],hust=1)                      # B: dur
cinel(b*BAR,.2); cast(B_,CB,3,[('zeste',1),('pisk',.6),('zvon',.6)],hust=1,hejy=(1,3,5))
cinel(b*BAR,.24); cast(A_,CA,3,[('harm',1),('zeste',.55)],hust=1,hejy=(3,7))
sb=b; cast(S_,CS,0,[('pizz',1)],basa='pizz',akc='pizz',sila=.7)                         # plížení po špičkách
for i in range(8):
    for q in range(4): drivko((sb+i)*BAR+(q+.5)*B+SW*B,(1150,900)[q%2],.11,(.4,-.4)[q%2])
    if i>=4: [tambur((sb+i)*BAR+q*B,.07) for q in(1,3)]; zvonky((sb+i)*BAR+3*B,m('E5') if i%2 else m('A5'),.05,.5)
sklouz((sb+3)*BAR+3*B,.9*B,1500,500,.07); prasklo((sb+7)*BAR+3*B,.3)
for i,c in enumerate(['Dm','Dm','E','E']):                                               # natahování praku
    for q in range(8): x=b*BAR+(q*.5+(SW if q%2 else 0))*B; harmonika(x,.28*B,[m(k) for k in CH[c][2]],.05+.012*(i*8+q)/4,0,0); tuba(x,.3*B,m(CH[c][0]),.2+.006*(i*8+q))
    kopak(b*BAR,.7); kopak(b*BAR+2*B,.7); b+=1
virblik((b-4)*BAR,4*BAR-B,.02,.34); sklouz((b-2)*BAR,2*BAR-B,350,2600,.1); hej(b*BAR-B,.36,1); hraj([['A4','-','D5','-','F5','-','A5','-'],['F5','-','A5','-','D6:2','-:2'],['E5','-','G#5','-','B5','-','D6','-'],['B5','-','G#5','-','E5','-','-:2']],b-4,'zeste',0,.7)
cinel(b*BAR,.3); cast(A_,CA,3,[('harm',1),('pisk',.7),('zeste',.5)],2,hust=1,hejy=(3,7))   # o tón výš
cinel(b*BAR,.26); cast(B_,CB,3,[('zeste',1),('harm',.6),('zvon',.8)],2,hust=1,hejy=(1,3))
cinel(b*BAR,.2); cast(B_,CB,3,[('pisk',.95),('zeste',.55),('banjo',1),('zvon',.6)],2,hust=1,hejy=(1,3,5))
cinel(b*BAR,.28); cast(A_,CA,3,[('harm',1),('pisk',.8),('zeste',.7),('zvon',.6)],2,hust=1,hejy=(1,3,5,7))
hraj([['E5','C5','A4','C5','E5:2','A5:2'],['-:8'],['G#5','A5','G#5','E5','C5','B4','A4:2'],['-:8']],b,'pisk',2)   # konec: dopísknutí a bum
pizz(b*BAR,m('A2')+14,.5); pizz((b+1)*BAR,m('E2')+14,.4); [drivko((b+1)*BAR+q*B,(900,1150)[q%2],.16,(-.4,.4)[q%2]) for q in(1,2,3)]; pizz((b+2)*BAR,m('A2')+14,.5)
t=(b+3)*BAR; zeste(t,.35*B,[m(x) for x in('A3','C4','E4','A4')],.3,2); tuba(t,.5*B,m('A2')-12,.5,2); harmonika(t,.35*B,[m(x) for x in('A4','C5','E5')],.18,2); kopak(t); bubinek(t,.5); cinel(t,.3); hej(t+B,.34); b+=4
assert b==BARS,b
# ---------------- mix ----------------
def duck(depth):   # basa a plochy uhnou kopáku (pumpování)
    k=np.abs(bus['kick']).max(1); hop=256; e=np.array([k[i:i+hop].max() for i in range(0,N,hop)]); o=np.zeros(len(e)); v=0; r=np.exp(-hop/SR/.13)
    for i,x in enumerate(e): v=max(min(1,x*2.2),v*r); o[i]=v
    return 1-depth*np.interp(np.arange(N),np.arange(len(o))*hop,o)[:,None]
def ir(sec,pre=.018):
    n=int(sec*SR); x=np.arange(n)/SR; h=R.normal(size=(n,2)); lo=flt(h,2200)*np.exp(-x*6.9/sec)[:,None]*1.5; hi=(h-flt(h,2200))*np.exp(-x*6.9/(sec*.45))[:,None]*.6; h=np.vstack([np.zeros((int(pre*SR),2)),lo+hi]); return h/np.sqrt((h**2).sum(0))
def echo(x,t,fb=.42):   # odrazy střídavě vlevo a vpravo
    o=np.zeros_like(x); s=flt(x.mean(1),[300,5200],'band',1); d=int(t*SR); g=1.
    for i in range(1,8): g*=fb if i>1 else .75; o[d*i:,i%2]+=s[:N-d*i]*g; o[d*i:,1-i%2]+=s[:N-d*i]*g*.25
    return o
d1,d2=duck(.22),duck(.12); dl=echo(send['dly'],.75*B); rv=send['rev']+dl*.35; h=ir(1.5); rv=np.stack([fftconvolve(flt(rv[:,c],220,'high'),h[:,c])[:N] for c in(0,1)],1)
mix=flt(bus['bass'],34,'high')*d1+flt(bus['acc'],190,'high')*d2*.9+flt(bus['mel'],200,'high')+flt(bus['pluck'],150,'high')+flt(bus['brass'],200,'high')*.9+bus['bell']+bus['drum']+bus['kick']+bus['fx']+dl*.5+rv*.4
mid,sid=mix.mean(1),(mix[:,0]-mix[:,1])/2; sid=flt(sid,140,'high'); mix=np.stack([mid+sid,mid-sid],1)   # basy doprostřed
mix=mix+.22*flt(mix,7000,'high',1); mix/=np.sqrt((mix[int(40*SR):int(60*SR)]**2).mean())/.16
hop=128; pk=np.array([np.abs(mix[i:i+hop]).max() for i in range(0,N,hop)]); g=np.minimum(1,.86/np.maximum(pk,1e-6)); la=6; g=np.array([g[max(0,i-1):i+la].min() for i in range(len(g))]); o=np.ones(len(g)); v=1
for i,x in enumerate(g): v=min(x,v+(1-v)*.03); o[i]=v
mix=np.tanh(mix*np.interp(np.arange(N),np.arange(len(o))*hop,o)[:,None]*1.02)*.98; f=int(1.5*SR); mix[-f:]*=np.linspace(1,0,f)[:,None]**1.5
out=sys.argv[1]; wv=wave.open(out,'wb'); wv.setnchannels(2); wv.setsampwidth(2); wv.setframerate(SR); wv.writeframes((np.clip(mix+R.uniform(-1,1,mix.shape)/32768,-1,1)*32767).astype('<i2').tobytes()); wv.close(); print('delka %.1f s'%(N/SR))
if len(sys.argv)>2: np.savez(sys.argv[2],**{k:v[::1].astype('f4') for k,v in bus.items()})
