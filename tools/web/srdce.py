"""Lišta do survivalu (rám ve stylu lobby s okýnky pro opravdová srdíčka, jídlo a XP), nová srdíčka, jídlo a brnění + šířky písmen pro Hud.java.
Spuštění po lista.py: python3 tools/web/srdce.py"""
import json,math,os,random,io,zipfile
from PIL import Image
P='/tmp/rpnew/assets/'; G=P+'minecraft/textures/gui/sprites/hud/'; F=P+'squarestar/textures/font/hud/'; os.makedirs(G+'heart',exist_ok=True)
src=open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'lista.py')).read(); exec(src[src.index('hx=lambda'):src.index('# ---- sloty')])
R=random.Random(5); WELL=hx('#17121a')
# ---------- srdíčka 9×9 (podklad je plný tmavý čtverec, takže srdíčka vedle sebe tvoří souvislé políčko) ----------
H=['.........','..oo.oo..','.owaoaao.','.oaaaaao.','.oaaaabo.','..oaabo..','...obo...','....o....','.........']
def heart(cols,half=False,line='#2a0709'):
    im=Image.new('RGBA',(9,9)); C=dict(o=hx(line),w=hx(cols[0]),a=hx(cols[1]),b=hx(cols[2]))
    for y,r in enumerate(H):
        for x,c in enumerate(r):
            if c!='.' and not(half and x>4): put(im,x,y,C[c])
    return im
def cont(blink):
    im=Image.new('RGBA',(9,9),WELL+(255,)); L=hx('#fff1e0') if blink else hx('#4a3d49')
    for y,r in enumerate(H):
        for x,c in enumerate(r):
            if c=='o': put(im,x,y,L)
            elif c!='.': put(im,x,y,hx('#2b222d'))
    return im
K=dict(_=('#ffd0c4','#ff3b3b','#b5121f'),poisoned_=('#e6ff9c','#8fc22e','#4d7a12'),withered_=('#8a8a96','#3c3a46','#201e28'),absorbing_=('#fff6c2','#ffc531','#c47a10'),frozen_=('#f0ffff','#7fdcff','#3a92d4'))
for k,c in K.items():
    k='' if k=='_' else k
    for hc in('','hardcore_'):
        for hf in('full','half'):
            for b in('','_blinking'):
                cc=[('#%02x%02x%02x'%mix(hx(v),(255,255,255),.45)) for v in c] if b else c
                heart(cc,hf=='half').save(G+f'heart/{k}{hc}{hf}{b}.png')
for n in('container','container_hardcore'): cont(0).save(G+f'heart/{n}.png'); cont(1).save(G+f'heart/{n}_blinking.png')
cont(0).save(G+'heart/vehicle_container.png')
for hf in('full','half'): heart(('#ffe0c0','#ff8a2a','#b04c10'),hf=='half').save(G+f'heart/vehicle_{hf}.png')
# ---------- jídlo: stehýnko (plní se zprava) ----------
D=['.........','....ooo..','...owaao.','..oaaaao.','..oaaabo.','..oabbo..','.cooo....','.cc......','.........']
def food(cols,half=False,empty=False,bone='#efe6d8'):
    im=Image.new('RGBA',(9,9),WELL+(255,) if empty else (0,0,0,0)); C=dict(o=hx('#2c1206'),w=hx(cols[0]),a=hx(cols[1]),b=hx(cols[2]),c=hx(bone))
    if empty: C=dict(o=hx('#4a3d49'),w=hx('#2b222d'),a=hx('#2b222d'),b=hx('#2b222d'),c=hx('#4a3d49'))
    for y,r in enumerate(D):
        for x,c in enumerate(r):
            if c!='.' and not(half and x<4): put(im,x,y,C[c])
    return im
for s,c in(('',('#ffd9a0','#e08a3c','#9c4f1a')),('_hunger',('#e4e49a','#9aa03c','#5c6618'))):
    food(c).save(G+f'food_full{s}.png'); food(c,True).save(G+f'food_half{s}.png'); food(c,empty=True).save(G+f'food_empty{s}.png')
# ---------- brnění ----------
A=['.........','.oo...oo.','owaoooabo','oaaaaaabo','.oaaaabo.','.oaaaabo.','.oaaaabo.','.ooooooo.','.........']
def arm(half=False,empty=False):
    im=Image.new('RGBA',(9,9)); C=dict(o=hx('#1d1a24'),w=hx('#ffffff'),a=hx('#c9d3e0'),b=hx('#8593a8'))
    for y,r in enumerate(A):
        for x,c in enumerate(r):
            if c=='.': continue
            e=empty or (half and x>4); put(im,x,y,C['o'] if c=='o' else hx('#3a3340') if e else C[c])
    return im
arm().save(G+'armor_full.png'); arm(True).save(G+'armor_half.png'); arm(empty=True).save(G+'armor_empty.png')
# ---------- XP 182×5 ----------
def xp(full):
    im=Image.new('RGBA',(182,5))
    for x in range(182):
        for y in range(5):
            gap=x%6==5
            c=(hx('#c8ff8e') if y==0 else hx('#5fd63a') if y<4 else hx('#2f8a22')) if full else (hx('#0e0a12') if y==0 else hx('#241c28'))
            put(im,x,y,mix(c,(0,0,0),.45 if gap else 0))
    return im
xp(1).save(G+'experience_bar_progress.png'); xp(0).save(G+'experience_bar_background.png')
# ---------- rám 214×28 (řádky -50 … -23 od spodku obrazovky) ----------
W,Hh,TOP=214,28,50; im=Image.new('RGBA',(W,Hh)); Y=lambda r:TOP+r      # r = řádek od spodku (záporný)
C0=107                                                                   # střed obrazovky
def hole(x,r):                                                           # okýnka: srdíčka, jídlo, XP
    return (C0-91<=x<C0-10 or C0+10<=x<C0+91) and -39<=r<=-31 or C0-91<=x<C0+91 and -29<=r<=-25
for x in range(C0-99,C0+99):
    for r in range(-42,-22):
        if hole(x,r): continue
        side=x<C0-91 or x>=C0+91; ed=min(x-(C0-99),C0+98-x)
        if not side and r<-40: continue                                  # nad okýnky jen tenká hrana, aby nezakryla brnění
        if side and ed+min(r+42,-23-r)<2: continue
        e=side and (ed==0 or r in(-42,-23) or ed+min(r+42,-23-r)==2) or not side and r==-23; n=((x//3*7+r//2*13+x//5*r)%9-4)*2
        c=OUT if e else hx('#a39da8') if r==-40 and not side or side and r==-41 else hx('#3a3540') if r==-24 else tuple(v+n for v in mix(hx('#75707a'),hx('#4a4550'),(r+42)/20))
        put(im,x,Y(r),c)
for x in(C0-96,C0+95):
    for r in(-39,-26): put(im,x,Y(r),hx('#c9c2cf')); put(im,x+1,Y(r)+1,OUT)
cx,cy=C0-.5,Y(-35)+.5
for x in range(W):
    for y in range(Hh):
        d=math.hypot(x-cx,y-cy)
        if d<10.6:
            if d>9.4: c=OUT
            elif d>8.3: c=hx('#cfc8d6') if (x-cx)+(y-cy)<0 else hx('#6d6675')
            else: l=((x-cx)*-.6+(y-cy)*-.8)/8.3; c=mix(hx('#d9612a'),hx('#ffae62'),max(0,l)) if l>0 else mix(hx('#d9612a'),hx('#7a2814'),-l)
            put(im,x,y,c)
for x,r,n in((C0-99,-41,9),(C0-97,-42,5),(C0-94,-42,12),(C0+98,-41,8),(C0+96,-42,6),(C0+93,-42,11)): vine(im,x,Y(r),n)
for x in list(range(C0-98,C0-90))+list(range(C0+91,C0+98)):
    if R.random()<.8: put(im,x,Y(-43),V2 if R.random()<.6 else V3)
for x in range(C0-88,C0+89):                                             # tenká réva po hraně a mezi srdíčky a XP
    if abs(x-C0)<12: continue
    if R.random()<.5: put(im,x,Y(-40),V2 if R.random()<.65 else V3)
    if R.random()<.28: put(im,x,Y(-30),V1 if R.random()<.5 else V2)
for a in(200,222,318,340): t=math.radians(a); vine(im,round(cx+9.6*math.cos(t)),round(cy+9.6*math.sin(t)),3+a%3)
put(im,W-1,0,(0,0,0),1); put(im,0,0,(0,0,0),1); im.save(F+'surv.png')
p=P+'squarestar/font/hud.json'; J=json.load(open(p)); J['providers']=[q for q in J['providers'] if 'surv' not in q.get('file','')]+[dict(type='bitmap',file='squarestar:font/hud/surv.png',height=Hh,ascent=TOP-65,chars=['\ue104'])]; json.dump(J,open(p,'w'))
# ---------- šířky písmen výchozího fontu ----------
Z=zipfile.ZipFile('/tmp/client.jar'); wd={' ':4}
def load(n):
    for q in json.loads(Z.read(f'assets/minecraft/font/{n}.json'))['providers']:
        if q['type']=='reference': load(q['id'].split(':')[-1])
        if q['type']=='space':
            for k,v in q['advances'].items(): wd.setdefault(k,v)
        if q['type']!='bitmap': continue
        t=Image.open(io.BytesIO(Z.read('assets/minecraft/textures/'+q['file'].split(':')[-1]))).convert('RGBA').getchannel('A'); rows=q['chars']; w,h=t.width//len(rows[0]),t.height//len(rows); s=q.get('height',8)/h
        for j,r in enumerate(rows):
            for i,ch in enumerate(r):
                if ch in'\0 ' or ch in wd: continue
                b=t.crop((i*w,j*h,i*w+w,j*h+h)).getbbox(); wd[ch]=int(.5+(b[2] if b else 0)*s)+1
# nejdřív naše písmo z resource packu (má přednost před původním, jinak by šířky f, i, k, l, t neseděly)
for q in json.load(open(P+'minecraft/font/default.json'))['providers']:
    if q['type']!='bitmap': continue
    t=Image.open(P+'squarestar/textures/'+q['file'].split(':')[-1]).convert('RGBA').getchannel('A'); rows=q['chars']; w,h=t.width//len(rows[0]),t.height//len(rows); s=q.get('height',8)/h
    for j,r in enumerate(rows):
        for i,ch in enumerate(r):
            b=t.crop((i*w,j*h,i*w+w,j*h+h)).getbbox()
            if ch!='\0' and b: wd.setdefault(ch,int(.5+b[2]*s)+1)
load('default'); by={}
for k,v in wd.items():
    if len(k)==1 and ord(k)<0xD800 and v==int(v) and v>=0: by.setdefault(int(v),[]).append(k)
open('/home/claude/squarestar-/src/main/resources/sirky.txt','w').write('\n'.join(f'{v}\t'+''.join(sorted(c)) for v,c in sorted(by.items())))
print('písmen',len(wd))
# ---------- náhled: co kreslí Minecraft + rám navrch ----------
def view(hp,fd,ar,xpf,lvl,frame=True,ab=0):
    S=Image.new('RGBA',(260,66),hx('#7fa86a')+(255,)); [S.putpixel((x,y),tuple(v+((x//4*5+y//4*3)%5-2)*4 for v in hx('#7fa86a'))+(255,)) for x in range(260) for y in range(66)]; M=130; B=66; o=lambda n:Image.open(G+n+'.png').convert('RGBA')
    S.alpha_composite(o('hotbar'),(M-91,B-22)); S.alpha_composite(o('hotbar_selection'),(M-92+40,B-23)); S.alpha_composite(o('experience_bar_background'),(M-91,B-29)); q=o('experience_bar_progress'); S.alpha_composite(q.crop((0,0,int(182*xpf),5)),(M-91,B-29))
    for i in range(10):
        S.alpha_composite(o('heart/container'),(M-91+8*i,B-39)); 
        if 2*i<hp: S.alpha_composite(o('heart/'+('half' if 2*i+1==hp else 'full')),(M-91+8*i,B-39))
        if ab: S.alpha_composite(o('heart/container'),(M-91+8*i,B-49)) if i<ab//2 else 0; S.alpha_composite(o('heart/absorbing_full'),(M-91+8*i,B-49)) if i<ab//2 else 0
        if ar and not ab: S.alpha_composite(o('armor_'+('full' if 2*i+1<ar else 'half' if 2*i+1==ar else 'empty')),(M-91+8*i,B-49))
        x=M+91-9-8*i; S.alpha_composite(o('food_empty'),(x,B-39)); 
        if 2*i<fd: S.alpha_composite(o('food_'+('half' if 2*i+1==fd else 'full')),(x,B-39))
    if frame:
        S.alpha_composite(Image.open(F+'surv.png'),(M-107,B-50)); L=Image.open(F+'lvl.png')
        for i,c in enumerate(lvl): S.alpha_composite(L.crop((int(c)*6,0,int(c)*6+6,8)),(M-len(lvl)*3+i*6,B-39))
    return S.resize((1040,264),0)
o=Image.new('RGB',(1040,264*3+20)); [o.paste(v.convert('RGB'),(0,i*274)) for i,v in enumerate([view(15,17,11,.62,'12'),view(20,20,0,.2,'7',True,8),view(5,9,20,.9,'34',False)])]; o.save('/tmp/surv.png')
