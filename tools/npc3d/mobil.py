# Mobil s animovanou obrazovkou + 3D modely aplikací (stejná stavebnice jako zbraně a stroje). python3 mobil.py <repo>/tools/web/app (potřebuje /tmp/npc3d)
import sys; sys.path.insert(0,'/tmp/npc3d')
from items3d import *
A={}
def app(id,rot=(20,208,0)): s=It('app_'+id,disp=D(ITEM,gui=rs(rot,1))); s.maxs=3; A[id]=s; return s
WH=Mat('#f2f5fa','cloth',.6); SK=Mat('#e6aa80','skin',.7); HAIR=Mat('#5a3420','cloth',1); GR=Mat('#3f8f3a','cloth',1.1)
def dots(ps): 
    def f(t,w,h,_):
        for x,y,c in ps: put(t,x,y,c)
    return f
def rect(t,x,y,w,h,c):
    for j in range(h):
        for i in range(w): put(t,x+i,y+j,c)
FACE=lambda t,w,h,_:[rect(t,1,6,2,2,'#ffffff'),rect(t,2,6,1,2,'#3a5bd0'),rect(t,w-3,6,2,2,'#ffffff'),rect(t,w-3,6,1,2,'#3a5bd0'),rect(t,w//2-1,8,2,2,'#c98a62'),rect(t,w//2-2,11,4,1,'#8a3a2a'),put(t,w//2-3,10,'#8a3a2a'),put(t,w//2+2,10,'#8a3a2a')]
def bubble(s,x,y,z,w,h,d,m,tail): s.box(x,y+1.6,z,w,h-3.2,d,m); s.box(x+1.6,y,z+.02,w-3.2,h,d-.04,m); [s.box(x+(2.5+k if tail<0 else w-6.5-k),y-1.6*(k+1),z+.3+.02*k,4-k*1.2,1.7,d-.6,m) for k in range(3)]
# zprávy: dvě bubliny
s=app('zpravy'); bubble(s,-6,12,-1,24,16,6,M('#2fbf5a',.9),1); [s.box(-2+k*6,18,-2.4,4,4,2,WH) for k in range(3)]
bubble(s,-18,4,-9,20,13,5,WH,-1); s.box(-15,12.4,-9.9,14,1.8,1.2,G('#3aa0ff')); s.box(-15,8.6,-9.9,9,1.8,1.2,G('#3aa0ff')); s.oct(-3,3,4.2,RED,'z',cx=17,cy=28,m2=RED); s.box(16.2,26,-3.8,1.7,4,1,WH)
# foťák
s=app('fotak'); s.c(4,30,17,9,BLK); s.c(18,30.4,4,9.4,STEEL); s.c(3,30.4,2.4,9.4,STEEL); s.c(22,12,4.6,8,STEEL); s.box(-4,23,-4.8,8,2.8,1,G('#fff6c8')); s.oct(-9.5,5,8,IRON,'z',cy=12.4); s.oct(-13,3.7,7,BLK,'z',cy=12.4,m2=STEEL); s.oct(-13.4,1,5.2,G('#2b6fe0'),'z',cy=12.4,m2=G('#1d4fb0')); s.box(-3.4,13,-13.8,3.2,3.2,.8,G('#dff2ff')); s.box(1.6,9.4,-13.7,1.6,1.6,.8,G('#9fd0ff'))
s.oct(22,2.6,2.6,RED,cx=11); s.oct(22,2,3,STEEL,cx=-11); s.box(10,16,-5.1,3,2,1,G('#ff5a3a')); s.sym(15,10,-1.5,1.6,6,3,GOLD); s.sym(15.4,15,-.8,1.4,10,1.8,LEA,('z',-22,(15.4,16,0)))
# selfie: hlava s mobilem na tyči
s=app('selfie',(14,212,0)); s.c(8,14,14,14,SK,north=FACE); s.c(18.6,14.8,4.4,14.8,HAIR); s.box(-7.4,12,2,14.8,8,5.6,HAIR); s.box(-7.4,17,-7.5,5,2.4,3,HAIR); s.c(0,20,8,9,M('#e0603a',.9)); s.box(-13.4,2,-3,4,5,5,SK); s.box(-12.4,5,-1.6,1.8,17,1.8,STEEL,('z',12,(-11.5,5,0)))
s.box(-21,20,-3,9,15,2.4,BLK); s.box(-20.2,21.2,-1,7.4,12.6,.8,G('#5fc3ff')); s.box(-20,21.4,-3.6,2,2,1,G('#ffe27a')); s.box(-19.6,31,-3.7,3,3,1,STEEL)
# galerie: rám s krajinou a polaroid
s=app('galerie'); s.c(3,32,26,2.4,WOOD:=Mat('#8a5a30','wood')); s.c(3,34,3,4.4,GOLD); s.c(27,34,3,4.4,GOLD); s.sym(14,3,-2.2,3,27,4.4,GOLD); s.box(-14,6,-1.7,28,21,.8,G('#6cc4ff')); s.box(5,19,-2.3,6,6,.9,G('#ffe24a')); s.box(-14,6,-2.7,28,4,1.4,GR); s.box(-12,9.5,-2.4,12,4,1.2,M('#6a8fa8')); s.box(-9.5,13,-2.4,7,4,1.19,M('#6a8fa8')); s.box(-7.5,16.6,-2.4,3,3,1.18,WH); s.box(4,9.5,-2.6,8,2.6,1.2,GR); s.box(6.4,10,-3.1,2,4,1,WOOD); s.box(4.6,13,-3.3,5.6,4.6,1.6,GR)
s.box(-20,-1,-8,14,17,1.2,WH,('z',14,(-13,8,-7))); s.box(-18.6,3.4,-8.5,11.2,11,1,G('#ff8a5a'),('z',14,(-13,8,-7))); s.box(-15,3.5,-8.9,4,6,1,Mat('#3a2440'),('z',14,(-13,8,-7)))
# emoty: smějící se kostka s brýlemi
YE=Mat('#ffc928','cloth',.8); s=app('emoty',(16,206,0)); s.c(3,24,24,20,YE); s.c(4,25,22,18,YE); s.c(2,22,26,18,YE)
s.sym(1.4,15,-11.6,8.6,6.4,2,BLK); s.c(19.4,22,2,2,BLK); [s.box(x,16,-11.9,2.6,4.4,.8,G('#6fd6ff')) for x in(-9,3.4)]; [s.box(x,17.4,-12,1.6,3,.8,G('#e8fbff')) for x in(-5.6,6.8)]; s.box(-11.4,-0+19.4,-12.2,0.01+22.8,1.99,1.6,BLK); s.box(-8,6.4,-11,16,6.6,1.6,Mat('#6a1f1a')); s.box(-8,11,-11.6,16,2.4,1.6,WH); s.box(-4,6.4,-11.7,8,2.6,1.4,Mat('#ff6f7f')); s.sym(8,9.6,-10.7,2.4,3,1.2,Mat('#ff9a3a')); s.sym(12.4,18.6,-9,1.2,2.4,14,BLK)
# hry: automat
s=app('hry',(18,212,0)); PU=M('#6a35d0',1); s.c(0,20,14,16,PU); s.c(14,20,3,19,BLK); s.box(-10,17,-1,20,17,9,PU); s.sym(9,0,-9,2,36,17.6,M('#ffb02e',1)); s.box(-9,31,-8,18,5,14,PU); s.box(-8,31.8,-8.8,16,3.4,1.4,G('#ff5ac0')); s.box(-8,17.6,-2.2,16,13,1.6,G('#0c1c34'))
for x,y in((-6,19.4),(-3.6,19.4),(-1.2,19.4),(-1.2,21.8),(-1.2,24.2),(1.2,24.2)): s.box(x,y,-2.9,2.2,2.2,1,G('#5cff7a'))
s.box(4.4,26,-2.9,2.2,2.2,1,G('#ff4a5a')); s.box(4.4,17,-6.6,1.2,5,1.2,STEEL); s.box(3.4,21,-7.6,3.2,3.2,3.2,RED); [s.box(-6.6+k*3.6,16.8,-7,2.4,1.4,2.4,G(c)) for k,c in enumerate(('#4ad66a','#4aa8ff'))]; s.box(-4,4,-8.8,8,7,1.2,BLK); s.box(-2.4,8,-9.2,1.4,2,.8,G('#ffd84a')); s.box(1,8,-9.2,1.4,2,.8,G('#ffd84a'))
# svítilna
s=app('svitilna',(18,236,-24)); H='z'; s.oct(-2,20,3.6,BLK,H,cy=12); [s.oct(z,1.4,4.1,IRON,H,cy=12) for z in(2,6,10)]; s.oct(16,2.6,4.2,GOLD,H,cy=12); s.oct(-6,4.2,5,GOLD,H,cy=12); s.oct(-13,7.2,7,M('#d8432e',1),H,cy=12); s.oct(-14.2,1.6,7.5,STEEL,H,cy=12); s.oct(-14.7,.8,5.8,G('#fff4b0'),H,cy=12); s.box(-1.6,15.2,-1,3.2,1.6,4,G('#5cff7a'))
for k,(r,a) in enumerate(((6.2,110),(7.8,80),(9.4,55),(11,35))): s.oct(-19-k*4,4,r,G('#ffe98a',a),H,cy=12)
# informace: budík
s=app('info',(12,204,0)); RE=M('#19a0a0',1); s.oct(-4,8,14,RE,'z',cy=15); s.oct(-4.8,1.4,11.6,WH,'z',cy=15)
for x,y,w,h in((-1,23.4,2,2.4),(-1,4.2,2,2.4),(-10.8,14,2.4,2),(8.4,14,2.4,2)): s.box(x,y,-5.3,w,h,1,BLK)
s.box(-.9,14.4,-5.9,1.8,8,1,BLK); s.box(-7,14.1,-6.1,7.6,1.8,1,RED,('z',18,(0,15,0))); s.box(-1.5,13.5,-6.5,3,3,1.4,GOLD); s.sym(5,27.6,-3,8,4.6,6,GOLD,('z',-28,(9,28,0))); s.c(29,2,4,2,STEEL); s.c(32.4,6,2,3.4,STEEL); s.sym(7,-1,-2,3,5,4,STEEL,('z',26,(8,3,0)))
# kontakt: postava
s=app('clovek',(12,206,0)); s.c(14,14,14,14,SK,north=FACE); s.c(24.6,14.8,4.4,14.8,HAIR); s.box(-7.4,18,2,14.8,8,5.6,HAIR); s.c(0,16,14,8,M('#e8792e',.9)); s.sym(8,0,-3.6,6,13.6,7.2,M('#e8792e',.9)); s.c(12.6,8,1.6,8.6,WH); s.box(-5.6,5,-4.8,4.6,4.6,1,G('#3aa0ff')); s.box(1.2,7.4,-4.6,4,1.4,.8,WH)
for q in A.values(): q.write(sub='app',items=True)

# ---------- samotný telefon (jemnější mřížka, animovaná plocha) ----------
from PIL import Image as PI
def smooth(a,b,k): return hx(a)*(1-k)+hx(b)*k
def screen(k=0):
    W_,H_=28,50; t=np.zeros((H_,W_,4)); t[...,3]=255
    for y in range(H_):
        for x in range(W_): t[y,x,:3]=smooth('#1b1450','#c0407a',min(1,y/40)) if y<34 else smooth('#c0407a','#ff9a4a',(y-34)/16)
    for x,y in((3,9),(9,6),(15,10),(24,7),(20,13),(6,15)): t[y,x,:3]=255 if (x+k)%4 else 150
    for x in range(W_):                                                                        # planeta Mars na tapetě
        for y in range(H_):
            r=math.hypot(x-21,y-15)
            if r<5.2: t[y,x,:3]=smooth('#ffb27a','#a8381c',min(1,max(0,(x-17+y-11)/11)))
    rect(t,0,0,28,3,'#0c0a24'); rect(t,2,1,5,1,'#ffffff'); rect(t,20,1,1,1,'#ffffff'); rect(t,22,1,4,1,'#5cff7a')
    rect(t,3,7,2,5,'#ffffff'); rect(t,6,7,2,5,'#ffffff'); rect(t,11,7,2,5,'#ffffff'); rect(t,14,7,2,5,'#ffffff'); (k%8<4) and [put(t,9,y,'#ffffff') for y in(8,10)]
    C=[('#7cff9a','#1fae4a'),('#8ad8ff','#2a6fe0'),('#ffb0e0','#d63a9a'),('#ffe08a','#f08a2a'),('#fff08a','#e0a01f'),('#d0a0ff','#6a2fd6'),('#c8d4ea','#4a5a7a'),('#a0fff0','#1f9a9a')]
    for i,(a,b) in enumerate(C):
        x=2+i%4*6+(i%4>1); y=22+i//4*9; 
        for j in range(6): rect(t,x,y+j,5,1,smooth(a,b,j/5))
        rect(t,x+2,y+2,1,2,'#ffffff')
        for p in((x,y),(x+4,y),(x,y+5),(x+4,y+5)): t[p[1],p[0],:3]=t[max(0,p[1]-1),p[0],:3]*.6+t[p[1],p[0],:3]*.4
    if k>=10: rect(t,2,3 if k in(10,15) else 4,24,8,'#f4f6fb'); o=3 if k in(10,15) else 4; rect(t,4,o+2,4,4,'#1fae4a'); rect(t,10,o+2,12,1,'#30343f'); rect(t,10,o+4,8,1,'#8a90a0')
    rect(t,2,41,24,7,smooth('#c0407a','#ffffff',.35)); [rect(t,4+i*7,42,5,5,c) for i,c in enumerate(('#2fbf5a','#3aa0ff','#ff5a4a'))]; rect(t,10,49,8,1,'#ffffff'); return t
P=It('mobil',K=.25,disp=D(ITEM,gui=rs((14,205,-14),1),fp=rs((6,190,2),.6,(-1.4,4.7,.6)),tp=rs((62,180,0),.5,(0,3,1.2)),ground=rs((0,0,0),.55,(0,3,0)))); s=P
TI=M('#5b6478',1); s.c(6,33,52,5,TI); s.c(4.6,30,54.8,4.96,TI); s.c(3.4,26,57.2,4.92,TI); s.c(5.4,30.6,53.2,5.6,BLK); SCR=G('#1b1450'); s.box(-14,7,-3.3,28,50,.6,SCR); s.c(54.6,7,1.6,7.2,BLK)
s.box(16.3,40,-1.2,1,8,2.4,STEEL); s.box(16.3,30,-1.2,1,6,2.4,STEEL); s.box(-17.3,36,-1.2,1,10,2.4,GOLD)
s.box(-13.6,8,2.5,27.2,48,.7,M('#b8432a',.9)); s.box(0,38,3,14,18,1.6,M('#2a3040',1))
for y in(51.6,42.6): s.oct(4,1.6,3.6,STEEL,'z',cx=5,cy=y); s.oct(5.2,.7,2.6,G('#2b5fd0'),'z',cx=5,cy=y,m2=G('#16306a')); s.box(5.2,y+.4,5.8,1.4,1.4,.4,G('#dff2ff'))
s.box(10.4,50.4,4.4,2.4,2.4,.6,G('#fff2b0')); s.box(10.6,43,4.4,2,2,.5,BLK); s.oct(3,.5,4.4,GOLD,'z',cx=-3,cy=24); s.box(-5,22,3.4,4,4,.5,G('#ffb03a'),('z',45,(-3,24,0)))
def anim(i,b,sd,k,t): return screen(k) if b[6] is SCR and sd=='north' else t
P.write(items=True,frames=16,fx=anim,ft=6)
if __name__=='__main__':
    from view2 import *; import glob
    OUT=sys.argv[1]; os.makedirs(OUT,exist_ok=True)
    for n in A:                                                    # modely aplikací se vykreslí do obrázků na karty a do záhlaví oken, v balíčku samy nejsou
        a,b=(np.array(gui('squarestar:item/app/app_'+n,144,(v,)*3).convert('RGB'),float) for v in(0,255)); al=1-(b-a).mean(2)/255; c=np.where(al[...,None]>.01,a/np.maximum(al,.01)[...,None],0)
        m=Image.fromarray(np.clip(np.dstack([c,al*255]),0,255).astype(np.uint8),'RGBA'); m.crop(m.getbbox()).save(f'{OUT}/{n}.png')
    fp('squarestar:item/i3d/mobil',W=560,H=315).save('/tmp/npc3d/app_fp.png'); sheet(['mobil'],'/tmp/npc3d/mobil.png',cols=1,S=300)
    for f in glob.glob(f'{RP}/*/item/app/*')+glob.glob(f'{RP}/items/app_*.json'): os.remove(f)
