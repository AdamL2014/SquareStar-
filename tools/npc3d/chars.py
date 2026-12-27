import sys; sys.path.insert(0,'/tmp/npc3d')
from lib import *
SK=Mat('#e6aa80','skin',.7); SK2=Mat('#c98a62','skin',.7); WD=Mat('#8a5a30','wood'); DK=Mat('#2b2a36'); BLK=Mat('#1c1b24'); GOLD=Mat('#e8a820','metal',1.1); STEEL=Mat('#aab4c2','metal',1.1); IRON=Mat('#6d7686','metal',1.1); WHITE=Mat('#e4e8f0','cloth',.7); LEA=Mat('#7a4a2a'); RED=Mat('#c8322e'); 
def G(c): return Mat(c,'glow',glow=1)
EY={'w':'#fbfbff','k':'#241a2c','b':'#4a2c1c'}
def eyes(iris,brow='#3a2418',y=4,mouth=True,mc='#8c4a3c',lash=None):
    """obličej 10×9: velké oči s leskem, obočí, nos, pusa"""
    P={'w':'#ffffff','i':iris,'d':'#1d1626','B':brow,'m':mc,'n':'#c98560','c':'#ee9a86'}
    rows=['.BBB..BBB.','.wdd..ddw.','.wid..diw.','c...nn...c','...mmmm...' if mouth else '..........']
    return art(rows,P,0,y-1)
def legs(c,pant,boot,sole=None,knee=None):
    c.sym('leg',.3,2.6,-2.4,4.6,6.6,4.8,pant); c.sym('leg',0,0.8,-3.6,5.2,3,6.4,boot); c.sym('leg',-.2,0,-3.9,5.6,1,7,sole or DK)
    if knee: c.sym('leg',.7,4.6,-3,3.8,2.6,.8,knee)
def torso(c,m,belt=LEA,buck=GOLD,**a):
    c.box('body',-5,9,-3,10,10,6,m,**a); c.box('body',-5.4,9.2,-3.4,10.8,2,6.8,belt)
    if buck: c.box('body',-1.4,9,-3.9,2.8,2.4,.8,buck)
def arms(c,sl,hand=SK,cuff=None,pad=None):
    c.sym('arm',5,11,-2.4,4,8,4.8,sl); c.sym('arm',5.1,8.4,-2.2,3.8,3,4.4,hand)
    if cuff: c.sym('arm',4.7,10.6,-2.8,4.6,2,5.6,cuff)
    if pad: c.sym('arm',4.6,16.6,-3.1,5.4,3.2,6.2,pad)
def head(c,face,skin=SK,hair=None):
    c.box('head',-5,19,-5,10,9,10,skin,north=face)
    if hair:
        c.box('head',-5.4,26,-5.4,10.8,2.8,10.8,hair); c.box('head',-5.4,20.5,0,10.8,6,5.5,hair); c.sym('head',4.6,22.6,-3.4,.9,4,3.6,hair)
CH=[]
def new(i): c=Char(i); CH.append(c); return c

# ===== 1 PvP – gladiátor =====
c=new('pvp'); c.pv['itr']=(7.1,9.6,0); R1=Mat('#b3241f'); 
legs(c,SK2,Mat('#6a3b22'),None,GOLD)
c.sym('leg',.1,2.6,-2.9,5,1,5.8,GOLD)
abs_=art(['..gggggg..','.g......g.','....gg....','...gggg...','....gg....'],{'g':'#ffe08a'},0,1)
torso(c,Mat('#a8772a','metal'),LEA,GOLD,north=abs_)
for i in range(4): c.box('body',-5.2+i*2.7,5.6,-3.7,2.2,4,1,R1 if i%2 else LEA)
for i in range(4): c.box('body',-5.2+i*2.7,5.6,2.7,2.2,4,1,R1 if i%2 else LEA)
c.sym('body',4.6,6,-2.6,1,3.6,5.2,LEA)
arms(c,SK,SK,LEA,GOLD); c.sym('arm',5.6,18.8,-1.6,3.2,1.4,3.2,GOLD)
head(c,eyes('#3f8f4a'))
H=Mat('#d8982a','metal',1.1)
c.box('head',-5.7,26,-5.7,11.4,3.4,11.4,H); c.sym('head',4.4,20,-5.2,1.4,6.4,10.6,H); c.box('head',-5.7,19.6,4.3,11.4,6.8,1.4,H); c.box('head',-1,23.2,-6.2,2,4,1,H); c.sym('head',3.6,19.4,-5.8,1.8,4,1.2,H)
c.box('head',-6.1,25.6,-6.1,12.2,1.2,12.2,GOLD)
PL=Mat('#d8261f','fur')
c.box('head',-1.3,29.2,-5.4,2.6,3,10.8,PL); c.box('head',-1.1,31.8,-4,2.2,2,9.6,PL); c.box('head',-1.2,24,5.6,2.4,8.6,2.4,PL); c.box('head',-1,20.4,6.4,2,4.4,2,PL,('x',-12,(0,24,7)))
# meč + štít
BL=Mat('#c9d6e6','metal',1.2)
c.box('itr',6.3,8.8,-3.6,1.6,1.6,4.8,LEA); c.box('itr',5,8.4,-5,4.2,2.4,1.4,GOLD); c.box('itr',6.4,8.6,-18,1.4,2.2,13.2,BL); c.box('itr',6.4,9,-20,1.4,1.4,2.2,BL); c.box('itr',6.3,8.8,1,1.6,1.6,1.6,GOLD)
em=art(['.....gg.....','....gggg....','...gg..gg...','..gg.gg.gg..','...gg..gg...','....gggg....','.....gg.....'],{'g':'#ffd86a'},0,2)
SH=Mat('#a51f1c')
c.box('forel',-11,8,-5,1.6,11,10,SH,west=None); c.box('forel',-11,6.4,-3.4,1.6,14.2,6.8,SH); c.box('forel',-11.5,12,-1.8,1,3.6,3.6,GOLD)
c.box('forel',-11.3,18.6,-3.6,2,1.2,7.2,GOLD); c.box('forel',-11.3,7.2,-3.6,2,1.2,7.2,GOLD); c.box('forel',-11.3,8.4,-5.3,2,10.2,1.2,GOLD); c.box('forel',-11.3,8.4,4.1,2,10.2,1.2,GOLD)
CP=Mat('#8e1c1c'); c.box('body',-4.6,4,3.4,9.2,14.6,1,CP,('x',7,(0,18,3.4))); c.sym('body',2.4,17,-3.6,2.4,2.4,1,GOLD)

# ===== 2 Bitvy – velitel s postelí na zádech =====
c=new('battle'); c.pv['itr']=(9.7,9.6,-3.7); BU=Mat('#2f5fc4'); BD=Mat('#223f86')
legs(c,Mat('#d8d4cc','cloth',.7),BLK,DK)
c.sym('leg',.1,3.4,-3,5,1.2,5.6,LEA)
bt=art(['.yyyyyyyy.','..........','..yyyyyy..','..........','...yyyy...','..........'],{'y':'#ffd65a','w':'#eef0f6'},0,1)
torso(c,BU,BLK,GOLD,north=bt)
c.box('body',-5.3,7.4,-3.2,10.6,2,6.4,BU); c.box('body',-5,17.8,-3.4,10,1.6,6.8,BD)
c.sym('body',2.4,14,-3.5,1.6,1.6,.7,GOLD)
arms(c,BU,WHITE,GOLD); c.sym('arm',4.8,18,-2.8,4.8,1.4,5.6,GOLD); 
for z in(-2.4,-.8,.8): c.sym('arm',9.2,16.4,z,.8,1.8,1.2,GOLD)
MU={'w':'#ffffff','i':'#3a78d8','d':'#1d1626','B':'#5a3418','h':'#6e4120','H':'#8c5a30','n':'#c98560','m':'#8c4a3c'}
fc=art(['.BBB..BBB.','.wdd..ddw.','.wid..diw.','....nn....','.hHHHHHHh.','hh.mmmm.hh'],MU,0,2)
head(c,fc,SK,Mat('#6e4120','fur'))
c.box('head',-5.8,26.6,-5.8,11.6,3,11.6,BU); c.box('head',-6.4,28.8,-6.2,12.8,2.2,12.6,BU); c.box('head',-5.9,26.4,-5.9,11.8,1,11.8,GOLD); c.box('head',-5.2,25.8,-8.4,10.4,1,3.2,BLK,('x',-10,(0,26,-5.6))); c.box('head',-1.2,27.6,-6.8,2.4,2.4,1,GOLD)
# postel na zádech
BR=Mat('#c62a2c'); c.box('body',-6.4,10,4.2,12.8,3,3,WD,('z',0,(0,0,0))); c.box('body',-6.4,9.6,3.2,12.8,11,1.4,WD); c.box('body',-5.8,10.2,4.4,11.6,7.6,3,BR); c.box('body',-5.9,17.4,4.4,11.8,3.4,3.2,WHITE); c.box('body',-5.9,16.6,4.3,11.8,1.2,3.3,Mat('#f0d9d9','cloth',.7))
c.sym('body',5.2,8.2,3.4,1.4,1.6,4,WD); c.sym('body',2.4,9.4,-3.6,1.5,9.8,.7,LEA)
# prapor
c.box('itr',9,1.4,-4.4,1.4,33,1.4,WD); c.box('itr',8.6,34,-4.8,2.2,2.2,2.2,GOLD)
fl=art(['rrrrbbbb']*7,{'r':'#d8362f','b':'#2f6fe0'}); 
FR=Mat('#d8362f'); FB=Mat('#2f6fe0'); c.box('itr',10.4,23.4,-4.1,5.4,10,.8,FR); c.box('itr',15.8,22.8,-4.4,5.4,10,.8,FB); c.box('itr',13.6,26.6,-4.9,4.4,3.6,.7,GOLD)

# ===== 3 Schovávaná – tajemník v sudu =====
c=new('hide'); BW=Mat('#9a6636','wood',1.1); HO=Mat('#4a4f5c','metal'); 
c.pv['armr']=(9.1,16.5,0); c.pv['arml']=(-9.1,16.5,0); c.el=13; c.kn=None; c.pv['itr']=(9.1,9.5,-1.4)
c.sym('leg',.4,0.8,-3.4,4.6,2.6,5.8,Mat('#5a2f7a')); c.sym('leg',.2,0,-3.7,5,1,6.4,DK); c.sym('leg',.9,3,-1.8,3.4,3,3.6,DK)
c.box('body',-7,5,-7,14,13,14,BW); c.box('body',-7.9,7,-5.6,15.8,9,11.2,BW); c.box('body',-5.6,7,-7.9,11.2,9,15.8,BW)
for y in(6,14.6): c.box('body',-7.4,y,-7.4,14.8,1.6,14.8,HO); c.box('body',-8.3,y,-5.4,16.6,1.6,10.8,HO); c.box('body',-5.4,y,-8.3,10.8,1.6,16.6,HO)
qm=art(['.yyy.','y...y','...y.','..y..','.....','..y..'],{'y':'#ffd04a'},3,1); c.box('body',-5.4,8.4,-8.5,10.8,5.6,.5,WD,north=qm)
c.sym('arm',7.4,11,-2.2,3.4,6,4.4,Mat('#6a3a94')); c.sym('arm',7.1,8.4,-2.4,4,3.2,4.8,WHITE); c.sym('arm',7,10.8,-2.6,4.2,1.2,5.2,Mat('#d8a83a','metal'))
# hlava: temný klobouk pod poklopem, svítící oči
NI=Mat('#2a1f3c'); c.box('head',-5.4,13,-5.4,10.8,11,10.8,NI)
c.sym('head',1.2,19.6,-5.9,2.8,2.6,.7,G('#ffe36a')); c.sym('head',2,20,-6.2,1.2,1.8,.5,BLK)
c.box('head',-5.8,15.6,-5.9,11.6,2.8,11.8,Mat('#7b3fae'))
c.box('head',-7.4,24,-7.4,14.8,1.8,14.8,BW); c.box('head',-8.2,24,-5.4,16.4,1.8,10.8,BW); c.box('head',-5.4,24,-8.2,10.8,1.8,16.4,BW); c.box('head',-6,25.6,-6,12,.8,12,WD); c.box('head',-1.6,26,-1.6,3.2,1.8,3.2,HO)
# lupa
c.box('itr',8.4,8.8,-8,1.4,1.4,7,LEA); c.box('itr',5.8,6.4,-9,6.6,1.2,1.4,GOLD); c.box('itr',5.8,12.4,-9,6.6,1.2,1.4,GOLD); c.box('itr',5.2,7,-9,1.2,6,1.4,GOLD); c.box('itr',11.8,7,-9,1.2,6,1.4,GOLD); c.box('itr',6.3,7.5,-8.7,5.6,5,.8,Mat('#a8e4ff','glow',alpha=130))

# ===== 4 Závody – závodník =====
c=new('race'); c.pv['itr']=(7,9.6,-3.4); CY=Mat('#12b5d6'); W=Mat('#eef2f8','cloth',.7); OR=Mat('#ff7a1c')
legs(c,DK,W,G('#38f0ff'),CY); c.sym('leg',-.1,1.8,-3.8,5.4,.9,6.4,OR)
n=art(['..wwwwww..','.....ww...','....ww....','...ww.....','...ww.....'],{'w':'#ffffff'},0,2)
torso(c,CY,DK,None,north=n); c.sym('body',4.2,11,-3.3,1.2,8,6.6,W); c.box('body',-5.1,17.6,-3.3,10.2,1.6,6.6,W)
arms(c,CY,DK,W); c.sym('arm',4.8,16.2,-2.7,4.6,1.4,5.4,OR); c.sym('arm',4.8,17.8,-2.7,4.6,1.4,5.4,W)
c.box('head',-5.6,19,-5.6,11.2,10.4,11.2,W); c.box('head',-4.8,29.2,-4.8,9.6,1,9.6,W); c.box('head',-6,21.6,-5,12,6,9,W)
vs=art(['..ww......','.ww.......','ww........'],{'w':'#c8fbff'},1,0); c.box('head',-5,22,-6.6,10,5,1.4,Mat('#152a52','metal'),north=vs); c.sym('head',4.6,22,-6.2,1.8,5,4,Mat('#152a52','metal'))
c.box('head',-1.6,28,-5.9,3.2,2.6,11.9,OR); c.box('head',-3.4,19.2,-6.8,6.8,2.4,2,DK); c.box('head',-2,20,-7,4,.8,.6,G('#38f0ff')); c.sym('head',5.7,23,-1.8,1,3.4,3.6,OR); 
c.box('head',-.8,29.8,3.4,1.6,3.6,4.6,OR)
# jetpack a šála
c.sym('body',.7,10.4,3.2,3.6,8,3.6,W); c.sym('body',1,18.2,3.5,3,1.4,3,OR); c.sym('body',1.2,9,3.7,2.6,1.6,2.6,IRON); c.sym('ex',1.6,6.4,4.1,1.8,2.8,1.8,G('#ffb02e')); c.sym('ex',2,4.6,4.5,1,2,1,G('#fff0a0'))
SC=Mat('#ff5a1c'); c.box('body',-5.4,18.2,-4,10.8,2,8,SC); c.box('body',-3.4,17.6,3.8,2.6,1.6,7,SC,('x',14,(0,18,4))); c.box('body',-3.4,18.6,10.2,2.6,1.4,5.4,SC,('x',26,(0,19,10)))
# šachovnicová vlajka
def chk(t,w,h,s):
    for y in range(h):
        for x in range(w): put(t,x,y,'#f4f6fa' if (x//2+y//2)%2 else '#17161f')
c.box('itr',6.4,4,-4,1.2,24,1.2,IRON); c.box('itr',7.6,18,-3.8,6,9,.8,Mat('#ffffff',deco=chk)); c.box('itr',13.6,17.4,-4.1,5,9,.8,Mat('#ffffff',deco=chk)); c.box('itr',6,27.8,-4.4,2,1.8,2,OR)

# ===== 5 Zábava – TNT maskot =====
c=new('fun'); c.pv['head']=(0,10,0); c.pv['body']=(0,9,0); c.pv['ex']=(0,10,0)
TR=Mat('#d8322a'); 
c.sym('leg',1.4,2.6,-1.6,3.2,7,3.2,WHITE); c.sym('leg',.3,.9,-5,5.6,3.4,7.8,Mat('#ffbf1e')); c.sym('leg',.1,0,-5.3,6,1.1,8.4,WHITE); c.sym('leg',.8,3.8,-3.6,4.6,1,2.6,WHITE)
def tnt(t,w,h,s): 
    for x in range(w):
        if x%3==2:
            for y in range(h): t[y,x,:3]*=.82
c.box('head',-7.5,9,-7.5,15,17,15,Mat('#dc352b',deco=lambda t,w,h,s:tnt(t,w,h,s) if s in DIRS[:4] else None))
c.box('head',-8,8.6,-8,16,1.4,16,Mat('#8e1b18')); c.box('head',-8,25,-8,16,1.4,16,Mat('#8e1b18'))
ban=art(['kkk.k..k.kkk','.k..kk.k..k.','.k..k.kk..k.','.k..k..k..k.'],{'k':'#1e1a24'},2,1); PAP=Mat('#f1ead8','cloth',.6)
c.box('head',-8.1,10.6,-8.1,16.2,5.6,16.2,PAP,north=ban,south=ban,east=ban,west=ban)
fa=art(['wwww...wwww','wwdd...wwdd','wwdd...wwdd','wwww...wwww','...........','.k.......k.','.kwwwwwwwk.','..krrrrrk..'],{'w':'#ffffff','d':'#1d1626','k':'#5a0f10','r':'#ff8a7a'},2,0); c.box('head',-7.5,16.6,-8.2,15,8.2,.6,Mat('#dc352b'),north=fa)
c.sym('arm',8.6,12,-1.6,3,7,3.2,Mat('#dc352b')); c.sym('arm',7.7,8.2,-2.6,5,4.2,5.2,WHITE); c.sym('arm',8,12,-2.2,4.2,1.2,4.4,Mat('#ffbf1e'))
for g in('armr','arml'): c.pv[g]=(10.1 if g=='armr' else -10.1,18,0)
c.el=13.6; c.ha=10.3; c.kn=5.4; c.pv['itr']=(10.1,9.6,-.7)
# party čepice + zápalná šňůra
for i,(w,m) in enumerate(((9,'#35c46a'),(7,'#ffd23a'),(5,'#3aa0ff'),(3,'#ff5aa8'))): c.box('head',-w/2-1.5,26.4+i*2.4,-w/2,w,2.4,w,Mat(m))
c.box('head',-3,35.8,-1.5,3,3,3,Mat('#ffffff','fur',.7)); c.box('head',3.6,26.2,1.4,1.4,4,1.4,Mat('#b8a888'),('z',-18,(4,26,2))); c.box('ex',4.4,29.6,1,2.4,2.4,2.4,G('#ffb02e')); c.box('ex',5,30.2,.6,1.2,1.2,3.2,G('#fff6b0'))
c.pv['head']=(0,9,0)
# balónek v ruce
c.box('itr',9.8,9,-1,.6,17,.6,WHITE); BA=Mat('#ffd23a','metal'); c.box('itr',6.6,26,-4,7,8,7,BA); c.box('itr',5.9,27.4,-3,8.4,5.2,5,BA); c.box('itr',7.6,27.4,-4.7,5,5.2,8.4,BA); c.box('itr',9.2,25,-1.4,1.8,1.2,1.8,OR)

# ===== 6 Survival – průzkumník =====
c=new('survival'); c.pv['itr']=(7.15,9.6,-2.45); PL1=Mat('#c0392b'); 
def plaid(t,w,h,s):
    for y in range(h):
        for x in range(w):
            if x%4==1: t[y,x,:3]*=.72
            if y%4==2: t[y,x,:3]*=.72
SHI=Mat('#cf4434',deco=plaid); JE=Mat('#3d5f95'); YE=Mat('#f2b41c','metal')
legs(c,JE,Mat('#8a5a2c'),DK,Mat('#c9a06a')); c.sym('leg',.1,3.2,-3.2,5,1.3,5.8,Mat('#d8b98a','fur'))
torso(c,SHI,LEA,GOLD); c.sym('body',2.4,11,-3.5,1.6,8.2,.7,LEA); c.sym('body',2.4,11,2.9,1.6,8.2,.7,LEA); c.sym('body',4.6,7.8,-2.6,1.8,3.4,3.4,LEA); c.sym('body',2.5,14.6,-3.9,1.4,1.4,.5,GOLD)
arms(c,SHI,Mat('#b9793f'),Mat('#d8604a'))
F6=art(['.BBB..BBB.','.wdd..ddw.','.wid..diw.','h...nn...h','hhHHHHHHhh','hHhmmmmhHh','hhHhhhhHhh'],{'w':'#fff','i':'#4a9a3a','d':'#1d1626','B':'#7a3d14','h':'#a8541c','H':'#c96a28','n':'#c98560','m':'#7c3a30'},0,2) if False else art(['.BBB..BBB.','.wdd..ddw.','.wid..diw.','h...nn...h','hhHHHHHHhh','hHhmmmmhHh','hhHhhhhHhh'],{'w':'#ffffff','i':'#4a9a3a','d':'#1d1626','B':'#7a3d14','h':'#a8541c','H':'#c96a28','n':'#c98560','m':'#7c3a30'},0,2)
BE=Mat('#b05a20','fur'); head(c,F6,SK,BE); c.box('head',-4.6,17,-5.7,9.2,4,2,BE); c.box('head',-3.2,15.4,-5.5,6.4,2,1.6,BE); c.sym('head',3.8,18.6,-5.6,1.5,5,3,BE); c.box('head',-1,22.4,-5.9,2,1.8,1,SK2)
c.box('head',-5.9,26.2,-5.9,11.8,3.2,11.8,YE); c.box('head',-4.8,29,-4.8,9.6,1.8,9.6,YE); c.box('head',-1.2,29.4,-5.4,2.4,2.2,10.8,Mat('#ffcf4a','metal')); c.box('head',-6.9,25.8,-7.6,13.8,1.1,14.6,YE)
c.box('head',-2.2,27,-7.6,4.4,3.8,2,IRON); c.box('head',-1.6,27.6,-8,3.2,2.6,.6,G('#fff2a8'))
c.box('body',-5,10,3,10,9,4.6,Mat('#6f7d3a')); c.box('body',-4,11,7.4,8,4.6,1.6,Mat('#5d6a30')); c.box('body',-5.2,17.4,2.9,10.4,2,5.2,Mat('#7f8f45')); c.box('body',-6.6,19.4,3.4,13.2,3.6,3.6,Mat('#d9c08c')); c.sym('body',3.2,19.2,3.2,1.2,4,4,LEA); c.sym('body',5,11,3.6,1.8,5,3,Mat('#5d6a30'))
c.box('itr',6.4,6.6,-3.2,1.5,24,1.5,WD); PK=Mat('#5fd9e8','metal',1.2); c.box('itr',5.9,28.4,-3.8,2.6,3,2.6,IRON); c.box('itr',6.1,29.2,-9.4,2.1,2.1,14,PK); c.box('itr',6.2,27.6,-12,1.9,2.2,3.2,PK); c.box('itr',6.2,27.6,4,1.9,2.2,3.2,PK); c.box('itr',6.3,26,-13.2,1.7,2,1.8,PK); c.box('itr',6.3,26,6.6,1.7,2,1.8,PK)

# ===== 7 Redstone – robot =====
c=new('redstone'); c.pv['armr']=(7.7,17.2,0); c.pv['arml']=(-7.7,17.2,0); CO=Mat('#d2743f','metal',1.1); CO2=Mat('#9c4f2a','metal'); RG=G('#ff3a2a')
c.sym('leg',.8,2.6,-1.8,3.4,6.6,3.6,IRON); c.sym('leg',.2,4.6,-2.4,4.6,2.2,4.8,CO); c.sym('leg',-.1,1,-4,5.4,3,7,CO2); c.sym('leg',-.3,0,-4.3,5.8,1.2,7.6,DK); c.sym('leg',1,2,-4.4,3,1,.6,RG)
c.box('body',-3,8.6,-2.4,6,2.4,4.8,IRON); c.box('body',-6,10.4,-3.8,12,8.8,7.6,CO); c.box('body',-6.3,17.6,-4.1,12.6,1.6,8.2,CO2); c.box('body',-6.3,10.2,-4.1,12.6,1.4,8.2,CO2)
ga=art(['..kkkk..','.kwwwwk.','kwwwrwwk','kwwrwwwk','kwwkwwwk','.kwwwwk.'],{'k':'#2a2430','w':'#f3efe2','r':'#e0261c'},0,0); c.box('body',-4,11.6,-4.4,8,6,.8,CO,north=ga); c.sym('body',4.6,12,-4.5,.9,4.8,.6,RG)
c.box('body',-3.6,11.6,3.6,7.2,6,2,IRON); c.sym('body',.8,12.2,5.4,1.8,4.8,.6,RG); c.sym('body',3.6,14,3.4,2,8,2,CO2); c.sym('body',3.4,21.6,3.2,2.4,1.2,2.4,DK)
c.sym('arm',5.9,15,-2.4,3.6,4,4.8,CO2); c.sym('arm',6.7,11.6,-1.2,2,4,2.4,STEEL); c.sym('arm',5.9,8,-2.4,3.8,4.4,4.8,CO); c.sym('arm',5.8,10.8,-2.6,4,1,5.2,RG); c.sym('arm',5.8,5.6,-2.6,1.4,2.8,3.4,IRON); c.sym('arm',8.4,5.6,-2.6,1.4,2.8,3.4,IRON)
c.box('head',-1.8,18.6,-1.8,3.6,2,3.6,IRON)
LF=art(['kkkkkkkkkkk','kwwwkkkwwwk','kwwwkkkwwwk','kwwwkkkwwwk','kkkkkkkkkkk','kwkwkwkwkwk','kkkkkkkkkkk'],{'k':'#5a1410','w':'#fff0a0'},0,0)
c.box('head',-6,20.4,-5.4,12,9.6,10.8,CO); c.box('head',-6.4,29,-5.8,12.8,1.6,11.6,CO2); c.box('head',-6.4,20,-5.8,12.8,1.4,11.6,CO2); c.box('head',-5.5,21.6,-5.9,11,7.2,.8,DK,north=LF)
c.sym('head',1.4,24.6,-6.2,3.2,3.2,.5,G('#ffd34a')); c.box('head',-3.6,22.4,-6.1,7.2,1.2,.4,RG); c.sym('head',5.9,22.6,-2.4,1.6,5,4.8,IRON); c.sym('head',7.3,23.8,-1.2,.8,2.6,2.4,RG)
c.box('head',-.7,30.4,-.7,1.4,4.6,1.4,WD); c.box('head',-1.2,34.6,-1.2,2.4,2.4,2.4,RG); c.box('head',-1.9,34.2,-1.9,3.8,3.4,3.8,Mat('#ff5a3a','glow',alpha=70))

# ===== 8 VidRift – filmař =====
c=new('vidrift'); c.pv['itr']=(6.6,8,-10.1); c.pv['itl']=(-7,9.2,-6.6); PU=Mat('#7a3ff0'); PK_=Mat('#ff4fb0'); CYN=Mat('#25c8f0')
legs(c,Mat('#2b2f45'),W,G('#ff5ac0'))
c.sym('leg',.1,2.4,-3.8,5,.8,3,CYN)
pl=art(['..........','...w......','...www....','...wwwww..','...www....','...w......'],{'w':'#ffffff'},0,1)
torso(c,PU,DK,None,north=pl); c.box('body',-5.3,8.4,-3.3,10.6,2.4,6.6,PU); c.box('body',-5.1,17.2,-3.6,10.2,2.2,7.2,PK_); c.box('body',-4,15.4,2.9,8,4.4,2.6,PU); c.sym('body',1.4,13.6,-3.6,.8,4,.6,WHITE)
arms(c,PU,SK,PK_); c.sym('arm',4.8,14,-2.6,4.4,1.2,5.2,CYN)
F8=art(['..........','kkkkkkkkkk','krrrkkcccK','krrrkkccck','kkkk..kkkk','....nn....','...mmmm...'],{'k':'#1b1a26','K':'#1b1a26','r':'#ff3b4e','c':'#36d8ff','n':'#c98560','m':'#8c4a3c'},0,1)
head(c,F8,SK,Mat('#3a2230','fur')); c.box('head',-5.3,21.9,-5.6,10.6,3.2,.8,BLK,north=art(['kkkkkkkkkkk','krrrrkcccck','krwrrkcwcck'],{'k':'#1b1a26','r':'#ff3b4e','c':'#36d8ff','w':'#ffffff'},0,0)); c.sym('head',5,23.4,-5.2,.6,1,5,BLK)
c.box('head',-5.8,26,-5.8,11.6,3.4,11.6,PK_); c.box('head',-4.8,29,-4.8,9.6,1.4,9.6,PK_); c.box('head',-6,25.6,-6,12,1.6,12,Mat('#ff7ac6','fur')); 
c.sym('head',5.4,20.8,-2.2,2,5.2,4.4,CYN); c.sym('head',7.2,21.8,-1.2,.7,3.2,2.4,G('#9cf4ff')); c.sym('head',5.9,25.8,-.9,1.4,3.6,1.8,DK); c.box('head',-7.2,29.2,-.9,14.4,1.4,1.8,DK)
def clap(t,w,h,s):
    for y in range(h):
        for x in range(w): put(t,x,y,'#f4f6fa' if ((x+y)//2)%2 else '#17161f')
c.box('itr',5.2,6,-10.6,10,7,1,Mat('#22212c'),north=art(['..........','.wwwwwwww.','..........','.www..www.','..........','.wwwwww...'],{'w':'#cfd6e4'},0,0)); c.box('itr',5.2,13,-10.8,10,1.8,1.4,Mat('#fff',deco=clap) if False else Mat('#ffffff',deco=clap)); c.box('itr',5.2,14.8,-10.8,10,1.8,1.4,Mat('#ffffff',deco=clap),('z',22,(5.2,14.8,-10)))
def pop(t,w,h,s):
    for y in range(h):
        for x in range(w):
            if (x//2)%2: put(t,x,y,'#f4f1ea')
c.box('itl',-9.8,8,-9.4,5.6,6.6,5.6,Mat('#e0322c',deco=pop)); c.box('itl',-10.1,14.2,-9.7,6.2,1.6,6.2,Mat('#ffe9a0','fur')); c.box('itl',-9,15.6,-8.8,4,1.4,3.6,Mat('#fff4c8','fur'))

# ===== 9 AdrrexAI – vznášející se robot =====
c=new('ai'); c.el=c.kn=None; c.pv['ex']=(0,14,0); WA=Mat('#eef3fb','metal',.8); NV=Mat('#16203c'); CG=G('#3ff0ff'); BLU=Mat('#3f7cf0','metal')
FA=art(['..............','..cc......cc..','.cccc....cccc.','.cwcc....cwcc.','.cccc....cccc.','..cc......cc..','..............','....c....c....','.....cccc.....'],{'c':'#46f2ff','w':'#ffffff'},0,0)
c.box('head',-8,18,-6.4,16,12.4,12.8,WA); c.box('head',-8.8,19.6,-5,17.6,9.2,10,WA); c.box('head',-6.6,17.2,-5,13.2,14,10,WA); c.box('head',-7.2,19,-7,14,10,1,NV); c.box('head',-7,19.4,-7.3,14,9,.5,NV,north=FA)
c.sym('head',8.6,21.4,-2.6,1.4,5.6,5.2,BLU); c.sym('head',9.8,22.6,-1.4,.7,3.2,2.8,CG); c.box('head',-.6,31,-.6,1.2,3.4,1.2,BLU); c.box('head',-1.3,34.2,-1.3,2.6,2.6,2.6,CG); c.sym('head',3,30,-3,3.4,1.2,6,BLU)
c.box('body',-5,8.4,-3.6,10,8,7.2,WA); c.box('body',-3.8,5.8,-2.8,7.6,3,5.6,WA); c.box('body',-2.4,4,-1.8,4.8,2.2,3.6,BLU); c.box('body',-5.4,14.6,-4,10.8,1.4,8,BLU); c.box('body',-1.9,10,-4.1,3.8,3.8,.8,NV); c.box('body',-1.3,10.6,-4.4,2.6,2.6,.6,CG); c.box('body',-1.4,1.6,-1,2.8,2.6,2,CG); c.box('body',-.8,-.4,-.6,1.6,2.2,1.2,G('#c8fcff'))
c.sym('arm',8,9.4,-2.4,4,5.2,4.8,WA); c.sym('arm',7.7,13.6,-2.7,4.6,1.2,5.4,BLU); c.sym('arm',8.2,7.6,-2.8,1.4,2.4,1.8,WA); c.sym('arm',10.4,7.6,-2.8,1.4,2.4,1.8,WA); c.sym('arm',9.3,10.8,-2.8,1.6,1.6,.6,CG); c.pv['armr']=(10,15,0); c.pv['arml']=(-10,15,0)
for k in range(8):
    a=k*45; R_=15; c.box('ex',-3.4,14.4,-R_-.6,6.8,1.1,1.2,G('#3fc8ff') if k%2 else BLU,('y',0,(0,0,0))) if k==0 else None
for (x,z,w,d) in ((-6,-14.6,12,1.2),(-6,13.4,12,1.2),(-14.6,-6,1.2,12),(13.4,-6,1.2,12)): c.box('ex',x,14.2,z,w,1.2,d,G('#3fc8ff'))
c.b=[b for b in c.b if not (b['g']=='ex' and b['s'][0]==6.8)]
for sx in(1,-1):
    for sz in(1,-1): c.box('ex',sx*10-5.6,14.4,sz*10-.5,11.2,.9,1,BLU,('y',45*sx*sz,(sx*10,14.8,sz*10)))

# ===== 10 Kosmodrom – pilot rakety =====
c=new('rocket'); c.pv['itr']=(7.4,8.4,-6.4); O=Mat('#ff7a1c'); 
legs(c,W,O,DK,Mat('#c9d0dc','metal')); c.sym('leg',.1,4,-2.9,5,1.1,5.8,O)
pn=art(['..........','.rr.bb.gg.','..........','.kkkkkkkk.','.kccckyyk.','.kkkkkkkk.'],{'r':'#ff3b30','b':'#2f7bff','g':'#3ad06a','k':'#4a5266','c':'#5ff0ff','y':'#ffd23a'},0,1)
torso(c,W,Mat('#8b94a6','metal'),O,north=pn); c.box('body',-5.4,17.6,-3.6,10.8,2,7.2,Mat('#b9c2d0','metal')); c.sym('body',4.4,11,-3.2,.9,6.6,6.4,O)
arms(c,W,O,Mat('#b9c2d0','metal')); c.sym('arm',4.8,14.6,-2.7,4.6,1.3,5.4,O); c.sym('arm',9,15.6,-1.4,.6,2.6,2.8,Mat('#2f6fe0'))
head(c,eyes('#3a78d8','#c98a2a'),SK,Mat('#e8b23c','fur')); c.b=[b for b in c.b if not(b['g']=='head' and b['s'][1]==2.8)]; c.box('head',-5.2,25.4,-5.3,10.4,2.8,10.4,Mat('#e8b23c','fur'))
c.box('head',-6.8,18.4,-6.8,13.6,1.8,13.6,Mat('#b9c2d0','metal')); c.box('head',-6.6,20,1.4,13.2,10.4,5.6,W); c.box('head',-6.6,28.6,-6.6,13.2,2,9,W); c.sym('head',5.6,20,-6.4,1.2,9,8,Mat('#bfeaff','glow',alpha=70)); c.box('head',-5.7,20,-6.8,11.4,8.8,.6,Mat('#bfeaff','glow',alpha=60)); c.sym('head',6.5,22,-1.4,1.4,4.6,4.4,O); c.box('head',-1.6,30.4,-5.6,3.2,.8,11.6,O); c.box('head',6.6,26.6,1,1,7,1,IRON); c.box('head',6.2,33.4,.6,1.8,1.8,1.8,G('#ff4a3a'))
c.box('body',-4.8,9.6,3,9.6,9.4,4.4,W); c.box('body',-3.6,11,7.2,7.2,5.6,1,Mat('#b9c2d0','metal')); c.sym('body',4.6,10.4,3.6,2,7.6,3.2,O); c.sym('body',.8,12,8,1.8,1.8,.5,G('#5ff0ff'))
# raketka v ruce
c.box('itr',5.2,10.4,-8.6,4.4,10,4.4,W); c.box('itr',5.7,20.4,-8.1,3.4,2.4,3.4,RED); c.box('itr',6.4,22.6,-7.4,2,2,2,RED); c.box('itr',4.9,12.6,-8.9,5,1.2,5,RED); c.box('itr',6.4,15.6,-9,2,2.2,.6,G('#5ff0ff')); c.box('itr',3.2,8.6,-7,2.2,4.6,1.2,RED); c.box('itr',9.4,8.6,-7,2.2,4.6,1.2,RED); c.box('itr',6.8,8.6,-10.4,1.2,4.6,2.2,RED); c.box('itr',6.4,8.2,-7.4,2,2.4,2,IRON); c.box('itr',6.6,5.4,-7.2,1.6,3,1.6,G('#ffb02e'))

# ===== 11 Sir Adrian – rytíř =====
c=new('knight'); ST=Mat('#b9c4d4','metal',1.2); S2=Mat('#7f8ba0','metal',1.1); BC=Mat('#2a55c8')
c.sym('leg',.3,2.6,-2.6,4.6,6.6,5.2,ST); c.sym('leg',.6,4.6,-3.5,4,2.6,1.4,GOLD); c.sym('leg',0,.8,-3.8,5.2,2.8,6.8,S2); c.sym('leg',-.2,0,-4,5.6,1,7.2,DK)
cr=art(['....yy....','....yy....','..yyyyyy..','....yy....','....yy....','....yy....'],{'y':'#ffd65a'},0,1)
torso(c,ST,LEA,GOLD); c.box('body',-3.8,5.6,-4,7.6,12.4,1,BC,north=art(['........','...yy...','...yy...','.yyyyyy.','...yy...','...yy...','...yy...'],{'y':'#ffd65a'},0,1)); c.box('body',-5.4,9.2,-4.3,10.8,1.6,1.2,LEA); c.box('body',-1.3,8.8,-4.9,2.6,2.4,.8,GOLD); c.box('body',-5.4,17.4,-3.7,10.8,2,7.4,GOLD)
arms(c,S2,S2,ST); c.sym('arm',4.4,15.4,-3.6,6,4.6,7.2,ST); c.sym('arm',4.8,19.6,-2.6,5,1.4,5.2,ST); c.sym('arm',4.2,15,-3.8,6.4,1,7.6,GOLD)
c.box('head',-5.4,19,-5.4,10.8,10,10.8,ST); c.box('head',-4.6,28.8,-4.6,9.2,1.6,9.2,ST); c.box('head',-5.9,22.8,-6,11.8,3.2,8,S2); c.box('head',-4.6,23.7,-6.3,9.2,1.4,.6,BLK); c.sym('head',1.4,23.9,-6.5,2.2,1,.4,G('#6fd8ff')); c.box('head',-.7,19.4,-6.6,1.4,10.4,1.6,GOLD); c.box('head',-5.8,18.8,-5.8,11.6,1.4,11.6,GOLD); c.sym('head',5.7,23,-3.4,1.2,3,3,GOLD)
for y in(20.4,21.6): c.sym('head',1.6,y,-5.7,2.8,.6,.5,BLK)
PB=Mat('#2f66e8','fur'); c.box('head',-1.1,30,-1,2.2,4.4,2.4,PB); c.box('head',-1.4,32.6,.6,2.8,3.2,5,PB); c.box('head',-1.3,29.4,4.8,2.6,5,2.6,PB); c.box('head',-1,26,6,2,4.4,2,PB)
CC=Mat('#234ab0'); c.box('body',-5.2,2.4,3.6,10.4,16.4,1,CC,('x',8,(0,18,3.6))); c.box('body',-5.4,1.6,3.4,10.8,1.4,1.4,GOLD,('x',8,(0,18,3.6)))
# obouruční meč opřený o zem
BB=Mat('#d3deec','metal',1.2); c.box('itr',-1.3,1,-9.6,2.6,12,1.2,BB); c.box('itr',-.4,1.4,-9.9,.8,11,1.8,Mat('#8fb4e8','metal')); c.box('itr',-.8,0,-9.5,1.6,1.2,1,BB); c.box('itr',-4.6,12.8,-10,9.2,1.8,2,GOLD); c.sym('itr',4.2,12.2,-10.2,1.6,3,2.4,GOLD); c.box('itr',-.8,14.4,-9.8,1.6,5.4,1.6,LEA); c.box('itr',-1.4,19.6,-10.4,2.8,2.6,2.8,GOLD); c.box('itr',-.6,20.2,-10.7,1.2,1.2,.5,G('#6fd8ff'))
c.pv['itr']=(0,17,-9)
# ===== 12 Herna – hráč s gamepadem =====
c=new('arcade'); PI=Mat('#ff2f8e'); NA=Mat('#262a4a'); YE=Mat('#ffd23a'); CYG=G('#3ff0ff'); c.pv['itr']=(7,9.6,0)
legs(c,NA,YE,W,Mat('#ff2f8e')); c.sym('leg',.1,2.3,-3.8,5,.8,3,W)
pac=art(['..........','...yyyy...','..yyyy....','..yyy..w.w','..yyyy....','...yyyy...'],{'y':'#ffd23a','w':'#ffffff'},0,1)
torso(c,PI,NA,None,north=pac); c.box('body',-5.3,8.4,-3.3,10.6,2.2,6.6,PI); c.box('body',-5.1,17.2,-3.5,10.2,2,7,NA); c.sym('body',4.3,11,-3.3,1,6.4,6.6,NA)
arms(c,PI,SK,NA); c.sym('arm',4.8,14.4,-2.6,4.4,1.2,5.2,YE)
head(c,art(['.hhh..hhh.','.wdd..ddw.','.wid..diw.','c...nn...c','..mWWWWm..','...mmmm...'],{'h':'#2479ad','w':'#ffffff','W':'#ffffff','i':'#8a4ff5','d':'#1d1626','m':'#8c4a3c','n':'#c98560','c':'#ee9a86'},0,2),SK,Mat('#3fb8f0','fur')); HR=Mat('#3fb8f0','fur')
c.box('head',-5.2,25.4,-6.4,4.4,2.6,1.6,HR); c.box('head',-1.4,26,-6.6,5,2.2,1.6,HR); c.box('head',2.8,25.2,-6.2,2.4,2.4,1.2,HR); c.box('head',-3.6,28.6,-3.6,3,2.4,5,HR,('z',14,(-2,28.6,0))); c.box('head',.8,28.6,-2.6,3,2,4.6,HR,('z',-12,(2,28.6,0)))
c.sym('head',5.4,20.8,-2.4,2,5.4,4.8,NA); c.sym('head',7.2,21.8,-1.4,.7,3.4,2.8,CYG); c.sym('head',5.9,26,-.9,1.4,4.2,1.8,NA); c.box('head',-7.2,29.8,-.9,14.4,1.4,1.8,NA)
c.box('head',-7.4,20.2,-6.6,1,1,5.4,NA); c.box('head',-7.4,20.2,-7.2,3,1,1,CYG)
GP=Mat('#eef2fa','cloth',.8)   # gamepad drží oběma rukama
c.box('itr',2.6,8.8,-1.9,8.8,1.9,3.8,GP); c.box('itr',1.6,8.4,-.2,2.8,2.1,3.6,GP); c.box('itr',9.6,8.4,-.2,2.8,2.1,3.6,GP)
c.box('itr',3.3,10.6,-.9,2.4,.4,.8,DK); c.box('itr',4.1,10.6,-1.7,.8,.41,2.4,DK); c.box('itr',8.6,10.6,-1.5,.9,.5,.9,G('#ff4f6a')); c.box('itr',9.8,10.6,-.4,.9,.5,.9,G('#4fe08a')); c.box('itr',5.5,10.6,.4,1,.8,1,DK); c.box('itr',7.5,10.6,.4,1,.8,1,DK); c.box('itr',6.5,10.6,-1.2,1,.4,.6,CYG)

# ===== 13 Vesmírný bezdomovec – ztroskotaný kosmonaut u sudu s ohněm =====
c=new('beggar'); c.pv['itr']=(7,9.6,-1.4); c.pv['itl']=(0,0,0)
SU=Mat('#b9b19a','fur',.8); SU2=Mat('#8f8874','cloth'); GR=Mat('#55735a','cloth'); RE=Mat('#b04a38','cloth'); BL=Mat('#4a6c94','cloth'); MU_=Mat('#c79a3c','cloth'); TAPE=Mat('#a9adb5','metal',.8); BRD=Mat('#6b4a30','fur',1.1); BRD2=Mat('#8b6644','fur',1.1); BT=Mat('#5a4030'); GLV=Mat('#3c3a40','cloth')
# nohy: každá bota jiná, z pravé kouká palec
c.sym('leg',.3,2.6,-2.4,4.6,6.6,4.8,SU); c.sym('leg',.05,2.2,-2.8,5,1.3,5.6,SU2)
c.box('shinr',-.0,.8,-3.4,5.2,2.2,6.2,BT); c.box('shinr',-.2,0,-3.7,5.6,.9,6.8,DK); c.box('shinr',1.2,.9,-4.5,1.7,1.4,1.4,SK2); c.box('shinr',2.9,.9,-4.1,1.2,1.1,1,SK2); c.box('shinr',-.15,1.7,-2.2,5.5,.8,2,TAPE)
c.box('shinl',-5.2,.8,-3.6,5.2,2.4,6.4,GR); c.box('shinl',-5.4,0,-3.9,5.6,.9,7,DK); c.box('shinl',-3.6,2.6,-3.8,2,.8,3,WHITE)
c.box('legr',1.2,4.9,-2.85,3,2.8,.7,RE); c.box('legl',-4.4,6,-2.8,2.4,2.2,.7,BL)
# potrhaný skafandr se záplatami, zhaslý panel, šála
st=art(['..........','.d......d.','..........','..........','.......d..','.d........','..........'],{'d':'#7d765f'},0,1)
torso(c,SU,LEA,None,north=st); c.box('body',-5.3,8.4,-3.3,10.6,1.8,6.6,SU2)
c.box('body',.4,11.6,-3.7,3.8,3.2,.9,DK); c.box('body',1,13.2,-3.95,.8,.8,.4,G('#ff4a34')); c.box('body',2.2,13.2,-3.9,.8,.8,.4,IRON); c.box('body',1,12.1,-3.9,2.6,.6,.4,IRON)
c.box('body',-4.4,12.4,-3.4,3,3,.6,MU_); c.box('body',-3.4,9.9,-3.6,1.6,2.6,.5,TAPE,('z',18,(-2.6,11.2,-3.4)))
c.box('body',-5.6,17,-4,11.2,2.8,8,RE); c.box('body',-5.7,17.9,-4.1,11.4,.9,8.2,MU_); c.box('body',2,11.4,-4.7,2.6,6.4,1,RE,('z',7,(3.3,17,-4.2))); c.box('body',2,12.6,-4.8,2.6,1,1.2,MU_,('z',7,(3.3,17,-4.2)))
# deka přes záda
c.box('body',-6.2,7.4,3,12.4,11.4,1.2,GR); c.box('body',-5.4,9.4,4,4.2,3.8,.4,BL); c.box('body',1.2,12.6,4,3.4,3.4,.4,MU_); c.box('body',-6.3,7,2.9,12.6,1,1.4,MU_)
arms(c,SU,SK2,GLV); c.sym('arm',5,10.2,-2.45,4,1.4,4.9,GLV); c.box('armr',8.6,14,-1.6,.7,3,3.2,BL); c.box('armr',4.8,14.4,-2.8,4.4,.9,5.6,TAPE); c.box('arml',-9.3,13.8,-1.4,.7,2.8,2.8,RE); c.sym('arm',4.6,17.2,-2.9,4.8,2.2,5.8,GR)
# hlava: rozcuchané vlasy, vousy, červený nos, pletená čepice
fb=art(['.BB....BB.','.wBB..BBw.','.wid..diw.','.cc....cc.','..........'],{'B':'#5a3d26','w':'#ffffff','i':'#4f9a58','d':'#1d1626','c':'#cf7f66'},0,2)
c.box('head',-5,19,-5,10,9,10,SK2,north=fb)
c.sym('lids',.95,21.95,-5.3,3.15,2.15,.35,SK2,north=art(['...','ddd'],{'d':'#4a2f22'},0,0))
c.box('head',-1.3,20.9,-6.6,2.6,2,1.8,Mat('#d8705a','skin',.7))
c.box('head',-5.3,18.6,-5.7,10.6,2.4,3,BRD); c.box('head',-4.4,16.4,-6,8.8,2.6,3,BRD); c.box('head',-3,14.6,-5.8,6,2.2,2.4,BRD); c.box('head',-1.5,13.2,-5.6,3,1.8,1.8,BRD2); c.sym('head',.5,20.1,-6.3,3.8,1.3,1.6,BRD2); c.box('head',-1.3,19,-6.0,2.6,.8,.6,Mat('#7c3a34','skin'))
c.sym('head',4.5,18.4,-4.6,1.3,6.6,4.4,BRD); c.box('head',-5.6,17.4,-.4,11.2,8.4,6.2,BRD); c.sym('head',2.6,16.2,2.4,2.8,2,2.8,BRD2)
BE=Mat('#3f7f86','fur',1.1); BE2=Mat('#2f5f68','fur',1.1)
c.box('head',-5.7,26.6,-5.7,11.4,3,11.4,BE); c.box('head',-4.9,29.2,-4.9,9.8,1.8,9.8,BE); c.box('head',-3.4,30.8,-3.4,6.8,1.1,6.8,BE); c.box('head',-6.1,25,-6.1,12.2,2.4,12.2,BE2); c.box('head',1,27.6,-6,3,2.6,.6,MU_); c.box('head',-3.4,25.4,-6.4,2.2,1.6,.5,TAPE)
# plechovka s mincemi v ruce
TIN=Mat('#b7bec9','metal',1.1)
c.box('itr',4.8,8.2,-3.6,4.4,5,4.4,TIN); c.box('itr',4.65,9.4,-3.75,4.7,2.4,4.7,Mat('#c23b32')); c.box('itr',5.2,12.7,-3.2,3.6,.8,3.6,GOLD); c.box('itr',5.6,13.2,-2.4,1.6,.7,1.6,GOLD); c.box('itr',7,13.1,-3,1.5,1.2,.6,GOLD)
# holub
PG=Mat('#8d95a6','fur'); PG2=Mat('#5e6679','fur'); PN=Mat('#3f8f78','metal'); OR_=Mat('#e8843a')
c.box('itl',-1.7,1,-2.2,3.4,3.2,5,PG); c.box('itl',-1.2,1.9,2.4,2.4,1.3,2.8,PG2); c.sym('itl',1.5,1.7,-1.2,.7,2.2,4.4,PG2); c.box('itl',-1.2,3.4,-2.9,2.4,2,2.3,PN); c.box('itl',-1.3,5,-3.2,2.6,2.3,2.6,PG); c.box('itl',-.45,5.5,-4.3,.9,.8,1.3,OR_); c.sym('itl',1.15,6,-2.6,.35,.8,.8,Mat('#ff9a2a')); c.sym('itl',.4,0,-.4,.7,1.2,.7,OR_)
# tábor: karton, deka, bedna, batoh, sud s ohněm, cedule
CB=Mat('#b98a58','wood',.7); CB2=Mat('#a47746','wood',.7)
c.box('ped',-12,0,-10.5,24,.7,20.5,CB,('y',4,(0,0,0))); c.box('ped',-18.8,.05,-7.4,22,.75,14.4,CB2,('y',-3,(0,0,0))); c.box('ped',-7.4,.6,-9.4,14.8,1,14,GR); c.box('ped',-7.5,.62,-9.6,15,1.02,1.4,MU_); c.box('ped',-7.5,.62,-6.6,15,1.02,1,RE)
c.box('ped',-6,1.6,-2.8,12,4,8.6,WD); c.box('ped',-6.4,1.5,-3.2,1.4,4.2,9.4,LEA); c.box('ped',5,1.5,-3.2,1.4,4.2,9.4,LEA); c.box('ped',-6.2,4.6,-3.1,12.4,1,9.2,LEA); c.box('ped',-5.6,5.4,-2.6,11.2,.4,8,BL)
c.box('ped',-13.4,.7,-1.6,6.4,7.4,6,Mat('#6a5a3c')); c.box('ped',-13.7,6.6,-1.9,7,2.4,6.6,Mat('#84714a')); c.box('ped',-14,9,-.6,7.6,2.8,3.2,RE); c.box('ped',-12.6,2,-2.4,4.8,3.2,1,Mat('#84714a')); c.box('ped',-10.7,6.2,-2.3,1.2,1.6,.6,GOLD)
sg=art(['ddd...ggg..','d....gGGGg.','dd..gGgggGg','..d.gGgggGg','dd...gGGGg.','......ggg..'],{'d':'#33241a','g':'#c98a12','G':'#ffd23a'},1,1)
c.box('ped',-18.2,.8,-5.6,13,8,.8,CB,('x',16,(-11,.7,-5)),north=sg)
c.box('ped',7.8,.6,-7.8,6,7.4,6,Mat('#6b4334','metal',1.2)); c.box('ped',7.5,2.2,-8.1,6.6,.8,6.6,IRON); c.box('ped',7.5,6,-8.1,6.6,.8,6.6,IRON); c.box('ped',9,3.6,-8.05,1.2,1.6,.5,G('#ff8a1e')); c.box('ped',11.4,3.4,-8.05,1.2,1.8,.5,G('#ffb52e')); c.box('ped',8.3,7.6,-7.3,5,.8,5,G('#ff6a14')); c.box('ped',9,8.2,-6.6,1.6,2.6,1.6,G('#ff8a1e')); c.box('ped',10.9,8.2,-5.4,1.5,3.6,1.5,G('#ffb52e')); c.box('ped',10.4,8.2,-7,1.2,1.8,1.2,G('#fff0a0'))
c.box('ped',2.6,1.6,-8.6,1.6,.4,1.6,GOLD); c.box('ped',.6,1.6,-7.8,1.6,.4,1.6,GOLD)

# ===== podstavce: tmavý osmiúhelník + otáčející se svítící prstenec v barvě postavy =====
ACC=dict(pvp='#ff4136',battle='#3f8bff',hide='#c05cff',race='#2fe6ff',fun='#ffc21f',survival='#ffb52e',redstone='#ff3a2a',vidrift='#ff5ac8',ai='#3ff0ff',rocket='#ff8a2a',knight='#5fa8ff',arcade='#ff2f9e')
PB_=Mat('#343a4c','metal'); PT=Mat('#4a5268','metal',.8)
for c in CH:
    c.pv['ped']=(0,0,0); c.pv['ring']=(0,0,0)
    if c.id=='beggar': continue   # má vlastní tábor místo podstavce
    g=G(ACC[c.id])
    for a in(0,45):
        r=('y',a,(0,0,0)) if a else None
        c.box('ped',-11,0,-4.6,22,.9,9.2,PB_,r); c.box('ped',-4.6,0.01,-11,9.2,.9,22,PB_,r); c.box('ped',-9,.9,-3.8,18,.7,7.6,PT,r); c.box('ped',-3.8,.91,-9,7.6,.7,18,PT,r)
    for k in range(8):   # segmenty prstence po 45°, osa y smí mít max 45°
        a=k*45; ax=(k//2)*90; rest=a-ax; R_=10
        x,z=[(0,-R_),(R_,0),(0,R_),(-R_,0)][k//2]
        w,d=(6,.8) if k//2%2==0 else (.8,6)
        c.box('ring',x-w/2,.95,z-d/2,w,.5,d,g,('y',-rest,(0,0,0)) if rest else None)
