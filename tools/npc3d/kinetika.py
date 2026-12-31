# Díly soustrojí (kola, klika, vodní kolo, turbína, větrák, stolek, káď, násypka) ve stejném stylu jako ostatní stroje z items3d.py: ocel, mosaz, měď a svítící prvky.
# K=1, 1 jednotka = 1/16 bloku, předek = -z. Točivé díly mají osu podél z a střed (0, 8, 0).   python3 kinetika.py [nahled.png]
import sys; _v=sys.argv; from items3d import *
L=[]
def k(id,g=None,m=None): s=It(id,K=1,disp=D(BLOCK,**({'gui':rs(g,.6)} if g else {}))); s.maxs=m or (.64 if not g else 1.2); L.append(s); return s
STE=M('#8d939c'); DST=M('#4b5058'); NAV=M('#33405a'); BLU=M('#38506e',.9); YEL=M('#ffb52e'); ORA=M('#ff9a2e'); CYA=G('#4fc6ff'); TEA=G('#46e0c8'); WHI=M('#e6ebf2',.8); REM=M('#d8362f'); HZ=lambda t,w,h,_:[put(t,x,y,'#ffc21f' if ((x+y)//2)%2 else '#1c1b24') for y in range(h) for x in range(w)]
def bars(s,n,R,w,d,m,z=None,e=.02):                            # n zubů jako příčky přes střed
    for i in range(n//2):
        a=(i*360/n)%180; z0=-d/2 if z is None else z; v=a if a<=45 else a-180 if a>=135 else a-90; r=('z',v,(0,8,0)) if v else None
        if a<=45 or a>=135: s.box(-R,8-w/2,z0+e*i,2*R,w,d-2*e*i,m,r)
        else: s.box(-w/2,8-R,z0+e*i,w,2*R,d-2*e*i,m,r)
def disc(s,R,z,d,m,e=.02):                                     # kotouč z 16 hran
    t=.1989*R
    for i,a in enumerate((0,22.5,45,-22.5)): r=('z',a,(0,8,0)) if a else None; s.box(-R,8-t,z+e*i,2*R,2*t,d-2*e*i,m,r); s.box(-t,8-R,z+e*i+e/2,2*t,2*R,d-2*e*i-e,m,r)
def rod(s,z0=-8,z1=8): s.oct(z0,z1-z0,1.7,M('#b9c1cb'),ax='z',cy=8); s.box(-.5,9.2,z0+.05,1,.9,z1-z0-.1,Mat('#c8322e')); s.box(-.5,5.9,z0+.05,1,.9,z1-z0-.1,Mat('#c8322e'))
s=k('ozub_male',(22,215,0)); rod(s); bars(s,8,9,3.2,3,STEEL); disc(s,6.4,-2,4,BRASS); disc(s,4.6,-2.5,5,DST); disc(s,3,-3.2,6.4,BRASS); bars(s,4,4.4,1,5.4,STEEL)
s=k('ozub_velke',(22,215,0)); rod(s); bars(s,16,17,3,3,STEEL); disc(s,14.2,-2,4,BRASS); disc(s,11.8,-2.4,4.8,NAV); bars(s,8,12,2,5.4,STEEL); disc(s,6,-2.9,5.8,BRASS); disc(s,3.6,-3.4,6.8,ORA)
def crank(s): rod(s,-6,8); s.oct(-8,3,2.6,BRASS,ax='z',cy=8); s.box(-1.4,-1,-7.6,2.8,9,2,STEEL); s.oct(-13,6,1.5,REM,ax='z',cy=0); s.oct(-13.4,1,1.8,BRASS,ax='z',cy=0)
s=k('klika_base'); s.oct(5,3,5,STE,ax='z',cy=8); s.oct(3.4,2,3.6,BRASS,ax='z',cy=8); s=k('klika_d'); crank(s); s=k('klika',(22,235,0)); s.b=list(L[-3].b); crank(s)
s=k('vodni_kolo',(18,235,0)); rod(s)
for z in(-7.8,5.4):
    bars(s,8,21,1.8,1.8,STEEL,z=z+.3)
    for i,a in enumerate((0,22.5,45,-22.5)):
        r=('z',a,(0,8,0)) if a else None; t=4.3
        for q in(-1,1): s.box(-t,8+20.6*q-1.2,z+.03*i,2*t,2.4,2.3-.06*i,BRASS if i%2 else STE,r); s.box(20.6*q-1.2,8-t,z+.03*i,2.4,2*t,2.3-.06*i,STE if i%2 else BRASS,r)
for a in(0,45):
    r=('z',a,(0,8,0)) if a else None
    for q in(-1,1): s.box(-.8,8+(14 if q>0 else -23),-6.4,1.6,9,12.8,M('#2f7fd8'),r); s.box(14 if q>0 else -23,7.2,-6.4,9,1.6,12.8,M('#2f7fd8'),r)
disc(s,4.6,-6.4,12.8,DST); disc(s,3,-7.6,15.2,ORA)
s=k('vetrnik_base'); casing(s,BLU,STE); s.oct(-9,2,5.4,BRASS,ax='z',cy=8); s.box(-4,3,7.4,8,3,.8,CYA); s.sym(7.4,5,-3,.9,6,6,ORA)
def turb(s):                                                   # turbína: čtyři bílé listy s červenou špičkou
    for q in(0,1):
        for w,y0,h,m in((4.6,3,9,WHI),(3.8,12,6,WHI),(3,18,4,REM)):
            if q==0: s.box(-w+1,8+y0,-.6,w,h,1.2,m,('y',14,(0,8,0))); s.box(-1,8-y0-h,-.6,w,h,1.2,m,('y',-14,(0,8,0)))
            else: s.box(y0,8-1,-.6,h,w,1.2,m,('x',14,(0,8,0))); s.box(-y0-h,8-w+1,-.6,h,w,1.2,m,('x',-14,(0,8,0)))
    s.oct(-2,5,3.6,STEEL,ax='z',cy=8); s.oct(-4,2.2,2.6,ORA,ax='z',cy=8); s.oct(-5.2,1.4,1.4,BRASS,ax='z',cy=8)
s=k('vetrnik_d'); turb(s); s=k('vetrnik',(14,205,0)); turb(s); s.oct(3,9,5.4,BLU,ax='z',cy=8); s.oct(5,1.4,5.9,BRASS,ax='z',cy=8)
s=k('vetrak_base'); [s.box(x,0,z,2,16,2,STE) for x in(-8,6) for z in(-8,6)]; [(s.box(-6,y,z,12,2,2,STE),s.box(-8,y,-6,2,2,12,STE),s.box(6,y,-6,2,2,12,STE)) for y in(0,14) for z in(-8,6)]; s.sym(6.4,2,-6,1,12,12,BLU); s.box(-6,.8,-6,12,1,12,BLU); s.box(-6,14.2,-6,12,1,12,BLU); s.box(-6,2,2,12,12,4.6,BLU); s.oct(6.6,1.6,4,BRASS,ax='z',cy=8); [s.box(-6,y,-7.6,12,.8,.8,ORA) for y in(4,7.6,11.2)]; s.sym(7.6,5,-2,.7,6,4,CYA)
s=k('vetrak_d'); rod(s,-4,8); [s.box(-5.6,6.9,-3.4,11.2,2.2,.8,STEEL,('z',a,(0,8,0)) if a else None) for a in(0,45,-45)]; s.box(-1.1,2.4,-3.42,2.2,11.2,.8,STEEL); s.oct(-4.6,2,1.9,ORA,ax='z',cy=8); s=k('vetrak',(20,215,0)); s.b=L[-3].b+L[-2].b
# prodloužená hlava lisu a metla mixéru: vyjedou dolů, jen když je pod strojem stolek, pás nebo káď
s=k('lis_pist'); s.oct(0,16,2.2,STEEL); s.oct(0,1.6,3.4,BRASS); s.c(-3,9,3,9,REM); s.c(-3.8,7.6,.9,7.6,STE)
s=k('metla'); s.oct(-7,23,1.2,STEEL); s.oct(-7,1.6,3,BRASS)
for a in(0,45):
    r=('y',a,(0,0,0)) if a else None; s.sym(3.4,-13,-.6,1.2,6.4,1.2,STEEL,r); s.box(-4.6,-13.6,-.6,9.2,1,1.2,TEA,r); s.box(-.6,-13,-4.6,1.2,6.4,1.2,STEEL,r); s.box(-.6,-13,3.4,1.2,6.4,1.2,STEEL,r); s.box(-.6,-13.61,-4.6,1.2,1,9.2,TEA,r)
s=k('depo'); s.c(0,14,2,14,STE); s.oct(2,8,4,NAV); s.oct(4,1.2,4.6,BRASS); s.oct(8,1.2,4.6,BRASS); s.c(10,16,2.6,16,STE); s.c(11.4,16.2,.9,16.2,Mat('#ffc21f',deco=HZ)); s.c(12.5,13,.6,13,DST); s.box(-3,10.4,-8.3,6,1,.5,CYA)
s=k('kad'); s.c(0,14,2,14,STE); s.c(2,13,1.4,13,DST); [s.sym(6,2,-8,2,12,16,BLU),s.box(-6,2,-8,12,12,2,BLU),s.box(-6,2,6,12,12,2,BLU)]; s.sym(5.8,13.6,-8.3,2.6,1.6,16.6,BRASS); s.box(-6,13.6,-8.3,12,1.6,2.4,BRASS); s.box(-6,13.6,5.9,12,1.6,2.4,BRASS); [s.sym(6.6,1.6,z,1.8,12.6,1.8,STE) for z in(-8.4,6.6)]; s.box(-3,4,-8.4,6,6,.6,BLK); s.box(-2.4,4.6,-8.6,4.8,2.4,.5,TEA); s.sym(8,6,-2,1,3,4,COP)
s=k('nasypka',(20,215,0)); s.box(-5,3,5,10,10,3,STE); s.box(-6,2,0,12,12,5,BLU); s.sym(6,1,-4,1.4,14,5,ORA); s.box(-6,13.6,-4,12,1.4,5,ORA); s.box(-6,1,-4,12,1.4,5,ORA); s.box(-6,2.4,-1,12,11.2,1.2,BLK); [s.box(-6,y,-3,12,.8,.8,STEEL) for y in(5,8,11)]; s.sym(7.2,6,1,.7,3,3,CYA)
IT=[]
def it(id,**a): q=It(id,K=1,disp=D(ITEM,**a)); q.maxs=1.5; IT.append(q); return q
for id,m,m2 in(('slitina',M('#8fa6c4',1.2),M('#5f7fa8')),('mosaz',M('#f0b83a',1.25),M('#c98a22'))):
    q=it(id,gui=rs((30,225,0),.9)); q.box(-3,0,-6,6,1.6,12,m2); q.box(-2.6,1.6,-5.5,5.2,1.6,11,m); q.box(-2.1,3.2,-5,4.2,1,10,m); q.box(-.9,4.2,-1.8,1.8,.3,3.6,m2)
q=it('bryle',gui=rs((10,200,0),.9),head=rs((0,180,0),1.0,(0,-6.2,-.2))); q.box(-4.7,9,-5,9.4,2.2,1,NAV); q.sym(4.2,9.2,-5,.8,1.8,10,NAV); q.box(-4.6,9.2,4.4,9.2,1.8,.8,NAV); q.box(-4,9.3,-5.6,8,1.8,.8,CYA); q.box(-4.4,11.1,-5.7,8.8,.5,1.2,ORA); q.sym(4.6,9.4,-3,.7,1.4,2.4,ORA)
for s in L+IT: s.write(sub='kin')
ST='shaft shaft_half shaft_core motor motor_base motor_base_on motor_wheel motor_shaft boiler boiler_base boiler_base_on boiler_lid battery battery_on solar solar_on crusher crusher_base crusher_roll press press_base press_base_on press_head mixer mixer_base mixer_base_on mixer_whisk assembler assembler_base assembler_base_on assembler_arm drill drill_base drill_top conveyor conveyor_on'.split()
for i in ST: assert os.path.exists(f'{RP}/models/item/i3d/{i}.json'),i; json.dump({'model':{'type':'minecraft:model','model':f'squarestar:item/i3d/{i}'}},open(f'{RP}/items/{i}.json','w'))   # stroje mají vzhled z items3d.py
import glob; keep={s.id for s in L+IT}
for f in glob.glob(f'{RP}/models/item/kin/*.json')+glob.glob(f'{RP}/textures/item/kin/*'):
    if os.path.basename(f).split('.')[0] not in keep: os.remove(f)
print(len(L),'modelů')
if len(_v)>1:
    import view2; from PIL import ImageDraw
    ids='i3d/motor i3d/press i3d/mixer i3d/crusher i3d/shaft kin/ozub_male kin/ozub_velke kin/klika kin/vodni_kolo kin/vetrnik kin/vetrak kin/depo kin/kad kin/nasypka kin/lis_pist kin/metla kin/slitina kin/mosaz kin/bryle i3d/conveyor'.split(); S=220; C=7; o=Image.new('RGB',(C*S,-(-len(ids)//C)*S),(58,56,70))
    for i,q in enumerate(ids): o.paste(view2.gui('squarestar:item/'+q,S,(58,56,70)).convert('RGB'),(i%C*S,i//C*S)); ImageDraw.Draw(o).text((i%C*S+4,i//C*S+S-12),q[4:],fill=(255,230,120))
    o.save(_v[1])
