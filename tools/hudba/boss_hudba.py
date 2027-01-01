# Hudba k bossům (původní, vše počítané): led_uvod, led1 (120 BPM = 10 ticků na dobu), led2 (150 BPM = 8 ticků), led_vyhra, souboj (133,3 BPM = 9 ticků).
# Tempa jsou schválně taková, aby útoky bosse na serveru padaly přesně do rytmu.   python3 boss_hudba.py <slozka>
import sys, os, numpy as np
HERE=os.path.dirname(os.path.abspath(__file__)); SRC=open(HERE+'/pisnicka.py').read(); LIB=SRC[SRC.index('import numpy'):SRC.index('# ---------------- noty')]; MIX=SRC[SRC.index('# ---------------- mix'):SRC.index("out=sys.argv[1]")]
OWN=r'''
def smycce(t,d,notes,g=.12,att=.12,cut=2600,tr=0,tremolo=0):      # smyčcová sekce
    n=int((d+.35)*SR); x=np.arange(n)/SR; e=env(n,att,4,.85,.16,d); o=np.zeros((n,2))
    for k in notes:
        f=hz(k+tr)
        for dt,p in((-.11,-.8),(-.05,.3),(.04,-.2),(.1,.8)): v=osc(table('saw',f,cut),f*2**(dt/12),n,R.random(),1+.004*np.sin(TAU*5.4*x+R.random()*6)); o[:,0]+=v*(1-p)/2; o[:,1]+=v*(1+p)/2
    if tremolo: o*=(.6+.4*np.abs(np.sin(TAU*tremolo*x)))[:,None]
    put('acc',t,o*e[:,None],g/len(notes)**.6,rev=.45)
def spic(t,k,g=.15,tr=0,pan=-.3):                                  # krátké údery smyčcem
    f=hz(k+tr); x=tt(.24); n=len(x); y=sum(osc(table('saw',f,4200),f*2**(dt/12),n,R.random()) for dt in(-.08,0,.07))*np.exp(-x*17)+flt(R.normal(size=n),[1800,5200],'band',1)*np.exp(-x*70)*.5; put('pluck',t,y*np.minimum(1,x/.004),g,pan,rev=.28)
def sbor(t,d,notes,g=.14,tr=0,att=.25):                            # sbor „ááá“: pila přes hlasové formanty
    n=int((d+.5)*SR); x=np.arange(n)/SR; e=env(n,att,5,.9,.28,d); o=np.zeros((n,2))
    for k in notes:
        f=hz(k+tr); s=np.zeros((n,2))
        for dt,p in((-.14,-.9),(-.05,.5),(.06,-.4),(.13,.9)): v=osc(table('saw',f,5200),f*2**(dt/12),n,R.random(),1+.006*np.sin(TAU*(5+R.random())*x+R.random()*6))+.04*R.normal(size=n); s[:,0]+=v*(1-p)/2; s[:,1]+=v*(1+p)/2
        for c,w,a in((680,160,1.),(1120,200,.75),(2650,420,.3),(3400,500,.16)): o+=flt(s,[c-w/2,c+w/2],'band',1)*a
    put('brass',t,o*e[:,None]*1.5,g/len(notes)**.55,rev=.7)
def taiko(t,g=.8,f=58,pan=0): x=tt(.9); y=np.sin(TAU*(f*x+f*1.5*.04*(1-np.exp(-x/.04))))*np.exp(-x*6.2)+.35*np.sin(TAU*f*1.62*x)*np.exp(-x*10)+flt(R.normal(size=len(x)),[180,1600],'band',1)*np.exp(-x*42)*.8; put('kick',t,np.tanh(y*1.5),g*.5); put('drum',t,y*.3,g*.35,pan,rev=.35)
def rana(t,g=1.):                                                  # filmový úder
    x=tt(3.2); y=np.sin(TAU*(33*x+70*.22*(1-np.exp(-x/.22))))*np.exp(-x*1.7); put('kick',t,np.tanh(y*1.7),g*.45); z=flt(R.normal(size=(len(x),2)),[60,2600],'band',1)*np.exp(-x*5)[:,None]; put('drum',t,z,g*.5,rev=.6); cinel(t,.3*g)
def led(t,k,g=.08,pan=0,tr=0):                                     # ledová celesta
    f=hz(k+tr); x=tt(2.2); put('bell',t,(np.sin(TAU*f*x)*np.exp(-x*2.6)+.35*np.sin(TAU*f*3.01*x)*np.exp(-x*6)+.2*np.sin(TAU*f*6.8*x)*np.exp(-x*13))*np.minimum(1,x/.002),g,pan,rev=.8,dly=.3)
def naval(t,d,g=.16):                                              # nájezd
    n=int(d*SR); q=np.arange(n)/n; w=R.normal(size=(n,2)); o=np.zeros((n,2))
    for i in range(20): a,b=i*n//20,(i+1)*n//20; c=400*2**(i/20*4.4); o[a:b]=flt(w[max(0,a-700):b],[c,min(c*2.5,16000)],'band',1)[-(b-a):]
    put('fx',t,o*(q**2.4)[:,None],g,rev=.3)
def vitr(t,d,g=.05):
    n=int(d*SR); x=np.arange(n)/SR; w=R.normal(size=(n,2)); a=flt(w,[300,900],'band',1)*(.5+.5*np.sin(TAU*.13*x))[:,None]+flt(w,[1500,2600],'band',1)*(.5+.5*np.sin(TAU*.21*x+2))[:,None]*.4; put('fx',t,a*np.sin(np.pi*np.clip(x/d,0,1))[:,None]**.5,g,rev=.3)
CH={'Dm':['D2',['D4','F4','A4']],'Bb':['A#1',['D4','F4','A#4']],'Gm':['G1',['D4','G4','A#4']],'A':['A1',['C#4','E4','A4']],'F':['F2',['C4','F4','A4']],'C':['C2',['C4','E4','G4']],'Eb':['D#2',['D#4','G4','A#4']],'D':['D2',['D4','F#4','A4']],'G':['G1',['D4','G4','B4']],'Em':['E2',['E4','G4','B4']],'B':['B1',['D#4','F#4','B4']],'Am':['A1',['C4','E4','A4']]}
ch=lambda c:[m(x) for x in CH[c][1]]; rt=lambda c:m(CH[c][0])
def mel(M,b0,dl=1.):
    o=[]
    for i,br in enumerate(M):
        p=0
        for q in br:
            n,_,l=q.partition(':'); l=int(l or 1)
            if n!='-': o.append(((b0+i*dl)*BAR+p*dl*B/2,l*dl*B/2,m(n)))
            p+=l
        assert p==8,(i,br,p)
    return o
TEMA=[['D5:3','A4','F5:2','E5','D5'],['D5:2','C5','A#4','F5:4'],['G5:3','F5','E5:2','D5','A#4'],['C#5:4','E5:2','A4:2'],['D5:3','A4','F5:2','G5','A5'],['C6:3','A5','F5:4'],['G5','A5','A#5:2','A5','G5','E5:2'],['D5:6','-:2']]
TC='Dm Bb Gm A Dm F Gm Dm'.split()
def zpev(M,b0,g=1.,tr=0,kdo='zeste',dl=1.):
    for t,d,k in mel(M,b0,dl):
        if 'zeste' in kdo: zeste(t,d*.93,[k,k-12],.21*g,tr)
        if 'smyc' in kdo: smycce(t,d*.97,[k,k+12],.11*g,.04,3200,tr)
        if 'sbor' in kdo: sbor(t,d*.97,[k,k-12],.15*g,tr,.07)
        if 'led' in kdo: led(t,k+12,.075*g,.3,tr)
def ostin(b,c,g=.15,tr=0,pat=(0,0,2,0,1,0,2,1),st=8):
    r=rt(c)+24; s=[r,ch(c)[1]-12 if ch(c)[1]-12>r-3 else ch(c)[1],ch(c)[2]-12 if ch(c)[2]-12>r-3 else ch(c)[2]]
    for i in range(st): spic(b*BAR+i*4*B/st,s[pat[i%len(pat)]],g*(1.25 if i%(st//2)==0 else .8+.15*(i%2==0)),tr,-.35); spic(b*BAR+i*4*B/st,s[pat[i%len(pat)]]-12,g*.9,tr,.3)
def basa(b,c,g=.34,tr=0,st=8):
    for i in range(st): tuba(b*BAR+i*4*B/st,4*B/st*.7,rt(c)+(12 if rt(c)<m('C2') else 0),g*(1 if i%2==0 else .75),tr)
'''
TR={}
TR['led_uvod']=(120,5,3.,r'''
vitr(0,11,.09); smycce(0,4*BAR,[m('D3'),m('A3')],.10,2.,900); sbor(.2,2*BAR,[m('D4'),m('A4')],.10,0,1.5)
for i,(t,k) in enumerate(((0,'A5'),(1.5,'F5'),(3,'E5'),(4,'D5'),(5.5,'A#5'),(7,'A5'))): led(t*B,m(k),.11,(-.5,.5)[i%2])
rana(2*BAR,.55); sbor(2*BAR,BAR*.95,[m(x) for x in('D4','F4','A#4')],.14,0,.2); smycce(2*BAR,BAR,[m('D4'),m('G4'),m('A#4')],.13,.1,2200,0,8)
taiko(2*BAR+2*B,.6); taiko(2*BAR+3*B,.7); rana(3*BAR,.8); sbor(3*BAR,BAR*.95,[m(x) for x in('C#4','E4','A4')],.17,0,.1); smycce(3*BAR,BAR,[m('C#4'),m('E4'),m('A4')],.16,.05,3000,0,8); zeste(3*BAR,BAR*.9,[m('A2'),m('E3'),m('A3')],.28)
for i in range(8): taiko(3*BAR+i*B/2,.35+.06*i,58,(-.4,.4)[i%2])
naval(2.5*BAR,1.5*BAR,.22); rana(4*BAR,1.1); sbor(4*BAR,BAR*.8,[m(x) for x in('D4','A4','D5')],.22,0,.02); zeste(4*BAR,BAR*.7,[m(x) for x in('D2','D3','A3','D4')],.36); virblik(4*BAR+2*B,2*B,.06,.42); naval(4*BAR+B,3*B,.14)
''')
TR['led1']=(120,32,3.,r'''
for b,c in enumerate((TC*4)[:32]):
    part=b//8; ostin(b,c,(.13,.15,.11,.16)[part]); smycce(b*BAR,BAR,ch(c),(.06,.075,.085,.09)[part],.15,1900)
    if part!=2: basa(b,c,.27 if part else .22)
    else: tuba(b*BAR,BAR*.9,rt(c)+12,.26)
    for q,g in((0,.85),(1.5,.45),(2,.65),(3,.5),(3.5,.4)): taiko(b*BAR+q*B,g*(.75 if part==2 else 1),58,(-.3,.3)[int(q*2)%2])
    if part in(1,3):
        for q in(1,3): bubinek(b*BAR+q*B,.42)
        for q in range(8): tambur(b*BAR+q*B/2,.07)
        sbor(b*BAR,BAR*.95,ch(c),.085)
    if part==2: [led(b*BAR+q*B/2,ch(c)[[0,1,2,1,0,2,1,2][q]]+(24 if q%4==3 else 12),.055,np.sin(q*1.8)*.6) for q in range(8)]
    if b%8==7: [taiko(b*BAR+(2+i/4)*B,.4+.05*i,(80,80,70,70,62,62,55,55)[i],(-.5,.5)[i%2]) for i in range(8)]
    if b%8==0: cinel(b*BAR,.28); rana(b*BAR,.4)
zpev(TEMA,0,.8,0,'smyc led'); zpev(TEMA,8,1.,0,'zeste smyc'); zpev([['A4:4','D5:4'],['D5:4','A#4:4'],['G4:4','A#4:4'],['A4:8'],['A4:4','D5:4'],['F5:4','C5:4'],['A#4:4','D5:4'],['A4:8']],16,.9,0,'sbor'); zpev(TEMA,24,1.1,0,'zeste smyc sbor'); naval(15*BAR,BAR,.1); naval(22*BAR,2*BAR,.17)
''')
TR['led2']=(150,40,3.,r'''
for b in range(40):
    part=b//8; c=(TC if part!=2 else 'Gm Gm Dm Dm Eb Eb A A'.split())[b%8]; tr=3 if part>=3 else 0
    ostin(b,c,.15,tr,(0,0,2,0,1,0,2,0,0,2,0,1,0,2,1,0),16); basa(b,c,.28,tr); smycce(b*BAR,BAR,ch(c),.08,.06,2400,tr)
    for q in(range(4) if part!=2 else (0,2)): kopak(b*BAR+q*B,.9)
    for q in(1,3): bubinek(b*BAR+q*B,.5); tlesk(b*BAR+q*B,.25)
    for q in range(8): tambur(b*BAR+(q+.5)*B/2,.1)
    for q,g in((0,.7),(1.5,.5),(2.5,.5),(3.5,.45)): taiko(b*BAR+q*B,g,62,(-.3,.3)[int(q)%2])
    sbor(b*BAR,BAR*.95,ch(c),.1 if part else .07,tr)
    if b%2==0 and part==2: rana(b*BAR,.5); [zeste(b*BAR+q*B,.4*B,[rt(c)+12,rt(c)+24,ch(c)[1]],.27,tr) for q in(0,1.5,3)]
    if b%8==7: virblik(b*BAR+2*B,2*B,.1,.45)
    if b%8==0: cinel(b*BAR,.34); rana(b*BAR,.45)
zpev(TEMA,0,.9,0,'zeste smyc'); zpev(TEMA,8,1.,0,'zeste smyc sbor'); zpev([['D5','D5','D#5','D5','A#4:2','G4:2'],['D5','D5','D#5','D5','G5:4'],['A4','A4','A#4','A4','F4:2','D4:2'],['A4','A4','A#4','A4','D5:4'],['G5','G5','G#5','G5','D#5:2','A#4:2'],['G5','G5','A5','G5','A#5:4'],['A5','G5','E5','C#5','A4','C#5','E5','G5'],['A5:6','-:2']],16,1,0,'smyc zeste'); zpev(TEMA,24,1.1,3,'zeste smyc sbor led'); zpev(TEMA,32,1.1,3,'zeste smyc sbor led'); naval(22*BAR,2*BAR,.2)
''')
TR['led_vyhra']=(120,10,4.,r'''
rana(0,1.1); sbor(0,2*BAR,[m(x) for x in('D4','F#4','A4')],.14,0,.05); vitr(0,8,.04)
V=[['D5:3','A4','F#5:2','E5','D5'],['B4:2','D5:2','G5:4'],['A5:3','G5','F#5:2','E5:2'],['D5:2','E5:2','C#5:4'],['D5:3','A4','F#5:2','G5','A5'],['D6:3','B5','G5:4'],['A5:2','F#5:2','E5:2','C#5:2'],['D5:8']]
for b,c in enumerate('D G D A D G A D'.split()):
    t=(b+1)*BAR; smycce(t,BAR*(1 if b<7 else 1.7),ch(c),.1,.1,2600); basa(b+1,c,.24,0,4) if b<7 else tuba(t,BAR*1.5,rt(c),.4); sbor(t,BAR*(.95 if b<7 else 1.7),ch(c),.11)
    [led(t+q*B/2,ch(c)[q%3]+(24 if q%4>1 else 12),.05,np.sin(q)*.6) for q in range(8)]
    if b<7: [taiko(t+q*B,g,60) for q,g in((0,.8),(2,.6),(3.5,.4))]; [bubinek(t+q*B,.3) for q in(1,3)]
    else: rana(t,.9); zeste(t,BAR*1.4,[m(x) for x in('D3','A3','D4','F#4')],.34)
zpev(V,1,1.05,0,'zeste smyc led'); virblik(7*BAR+2*B,2*B,.06,.35)
''')
TR['souboj']=(400/3,32,3.,r'''
C1='Em Em C D# Em G Am B'.replace('D#','B').split(); M1=[['E5','-','E5','G5','F#5:2','E5','B4'],['E5','-','E5','G5','A5:2','G5:2'],['G5','-','E5','C5','E5:2','G5:2'],['F#5:3','D#5','B4:4'],['E5','-','E5','G5','F#5:2','E5','B4'],['D5','-','G5','B5','A5:2','G5:2'],['C6:2','B5','A5','G5:2','E5:2'],['F#5','G5','F#5','D#5','B4:4']]
for b in range(32):
    part=b//8; c=C1[b%8]; ostin(b,c,.15,0,(0,0,0,1,0,0,2,1) if part%2==0 else (0,0,2,0,1,0,2,0,0,2,0,1,0,2,1,0),8 if part%2==0 else 16); basa(b,c,.29); smycce(b*BAR,BAR,ch(c),.06+.015*(part%2),.08,2100)
    for q in range(4): kopak(b*BAR+q*B,.8) if part else taiko(b*BAR+q*B,.6 if q%2 else .8)
    for q in(1,3): bubinek(b*BAR+q*B,.45)
    for q in range(8): tambur(b*BAR+(q+.5)*B/2,.08)
    for q in(0,1.5,2.5): taiko(b*BAR+q*B,.55,64,(-.3,.3)[int(q)%2])
    if part==2: [zeste(b*BAR+q*B,.35*B,[rt(c)+12,rt(c)+24,ch(c)[1]],.24) for q in(0,1.5,3)]; sbor(b*BAR,BAR*.95,ch(c),.11)
    if b%8==7: virblik(b*BAR+2*B,2*B,.08,.4)
    if b%8==0: cinel(b*BAR,.3); rana(b*BAR,.35)
zpev(M1,0,.8,0,'smyc'); zpev(M1,8,1,0,'zeste smyc'); zpev([['B4:4','E5:4'],['G5:4','F#5:4'],['E5:4','C5:4'],['B4:8'],['B4:4','E5:4'],['D5:4','G5:4'],['E5:4','C5:4'],['D#5:8']],16,.9,0,'sbor'); zpev(M1,24,1.1,0,'zeste smyc sbor')
''')
def make(name,out):
    bpm,bars,tail,body=TR[name]; src=LIB.replace('BPM=132',f'BPM={bpm!r}').replace('BARS=92',f'BARS={bars}').replace('N=int((BARS*BAR+6)*SR)',f'N=int((BARS*BAR+{tail})*SR)')
    mx=MIX.replace('ir(1.5)','ir(2.4)').replace('mix[int(40*SR):int(60*SR)]','mix[int(.15*N):int(.85*N)]').replace("bus['acc'],190","bus['acc'],130").replace('/.16\n','/.17\n'); assert '/.17\n' in mx and 'ir(2.4)' in mx
    if 'f=int(1.5*SR)' in mx: mx=mx.replace('f=int(1.5*SR)',f'f=int({tail*.9}*SR)')
    g={}; exec(compile(src+OWN+body+mx,name,'exec'),g); x=g['mix']; import wave
    w=wave.open(out,'wb'); w.setnchannels(2); w.setsampwidth(2); w.setframerate(44100); w.writeframes((np.clip(x,-1,1)*32767).astype('<i2').tobytes()); w.close()
    db=lambda v:20*np.log10(np.sqrt((v**2).mean())+1e-9); print(name,'%.1f s, smyčka %.2f s'%(len(x)/44100,bars*4*60/bpm),{k:round(db(v),1) for k,v in g['bus'].items()})
if __name__=='__main__':
    for n in (sys.argv[2:] or TR): make(n,f'{sys.argv[1]}/{n}.wav')
