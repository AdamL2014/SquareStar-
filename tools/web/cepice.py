"""Rozhýbe čepice v resource packu stejným trikem jako pety: každá póza má vlastní texturu, která je vidět jen ve svém snímku (animovaná textura).
Funguje u hráče na hlavě bez jediného paketu ze serveru. Spuštění: python3 tools/web/cepice.py  (mění /tmp/rpnew, jde spouštět opakovaně)"""
import json,os,math,copy
from PIL import Image
P='/tmp/rpnew/assets/squarestar'; MD=P+'/models/item/'; BK='/tmp/hatorig/'; os.makedirs(BK,exist_ok=True); os.makedirs(P+'/textures/item/hats',exist_ok=True)
def load(n):
    b=BK+n+'.json'
    if not os.path.exists(b):
        s=open(MD+n+'.json').read(); assert '/hats/' not in s,'originál '+n+' chybí'; open(b,'w').write(s)
    return json.load(open(b))
rotp=lambda x,y,a:(x*math.cos(a)-y*math.sin(a),x*math.sin(a)+y*math.cos(a))
def yrot(e,deg,o=(8,8,8)):                       # otočení kolem svislé osy
    e=copy.deepcopy(e); base=e.get('rotation',{}).get('angle',0) if e.get('rotation',{}).get('axis','y')=='y' else None; assert base is not None
    a=base+deg; e['rotation']={'angle':round(((a+180)%360)-180,3),'axis':'y','origin':list(o)}; return e
def move(e,dx=0,dy=0,dz=0):
    e=copy.deepcopy(e); d=(dx,dy,dz); e['from']=[round(v+q,3) for v,q in zip(e['from'],d)]; e['to']=[round(v+q,3) for v,q in zip(e['to'],d)]
    if 'rotation' in e: e['rotation']['origin']=[round(v+q,3) for v,q in zip(e['rotation']['origin'],d)]
    return e
def rot(e,axis,deg,o):
    e=copy.deepcopy(e); r=e.get('rotation'); assert r is None or r['axis']==axis; e['rotation']={'angle':round((r['angle'] if r else 0)+deg,3),'axis':axis,'origin':o if r is None else r['origin']}; return e
def pal(e,src):                                  # stejná barva jako jiný díl
    e=copy.deepcopy(e); 
    for f in e['faces']: e['faces'][f]=copy.deepcopy(next(iter(src['faces'].values())))
    return e
def build(n,tex,poses,seq,ft):
    """poses = [[prvky pózy]], seq = pořadí póz ve snímcích, ft = ticků na snímek"""
    j=load(n); im=Image.open(f'{P}/textures/item/{tex}.png').convert('RGBA'); w,h=im.size; still=j['still']
    j=j['j']; key=next(k for k,v in j['textures'].items() if k!='particle'); out=[j['elements'][i] for i in still]
    for k,els in enumerate(poses):
        t=Image.new('RGBA',(w,h*2)); t.paste(im,(0,0)); t.save(f'{P}/textures/item/hats/{n}_{k}.png')
        json.dump({'animation':{'width':w,'height':h,'frametime':ft,'frames':[0 if s==k else 1 for s in seq]}},open(f'{P}/textures/item/hats/{n}_{k}.png.mcmeta','w'))
        j['textures'][f'h{k}']=f'squarestar:item/hats/{n}_{k}'
        for e in els:
            e=copy.deepcopy(e)
            for f in e['faces'].values(): f['texture']=f'#h{k}'
            out.append(e)
    j['elements']=out; json.dump(j,open(MD+n+'.json','w')); print(n,len(out),'dílů,',len(poses),'póz')
_l=load
def go(n,mov,fn,N,seq=None,ft=2):
    j=_l(n); E=j['elements']; globals()['load']=lambda _:dict(j=copy.deepcopy(j),still=[i for i in range(len(E)) if i not in mov])
    tex=next(v for k,v in j['textures'].items() if k!='particle').split('item/')[1]; build(n,tex,[fn([E[i] for i in mov],k/N,E) for k in range(N)],seq or list(range(N)),ft)
S=lambda t:math.sin(t*2*math.pi)
go('hat_propeller',[4,5],lambda M,t,E:[yrot(e,t*90,(8,7,8)) for e in M],4,ft=1)
go('hat_halo',list(range(6)),lambda M,t,E:[move(yrot(e,t*90),0,.7*S(t)) for e in M],8,ft=3)
go('hat_ufo',[2,3,4,5,6,7],lambda M,t,E:M[:2]+[yrot(e,t*90) for e in M[2:]],6,ft=2)
def alien(M,t,E):
    a=7*S(t); o=[]
    for e in M:
        q=1 if e['from'][0]>8 else -1
        if 'rotation' in e: o.append(rot(e,'z',a,None))
        else: o.append(move(e,-a*.14,q*-a*.03))
    return o
go('hat_alien',[1,2,3,4,5,6],alien,8,ft=2)
go('hat_saturn',[3,4],lambda M,t,E:[rot(e,'z',6*S(t),None) for e in M],8,ft=3)
def sat(M,t,E): return [move(e,0,0,0) if t<.5 else pal(e,E[4]) for e in M]
go('hat_satellite',[5],sat,2,ft=10)
go('hat_santa',[4],lambda M,t,E:[move(e,.7*S(t),.5*abs(S(t))) for e in M],8,ft=2)
im=Image.open(P+'/textures/item/palette.png').convert('RGB')
def paint(e,want):                               # nejbližší barva z palety
    c=min(((x,y) for y in range(16) for x in range(16)),key=lambda p:sum((a-b)**2 for a,b in zip(im.getpixel(p),want))); e=copy.deepcopy(e); e['light_emission']=15
    for f in e['faces'].values(): f['uv']=[c[0]+.2,c[1]+.2,c[0]+.8,c[1]+.8]
    return e
def fire(M,t,E):
    k=int(t*4); w,h=[1.5,1.1,1.7,1.3][k],[2.6,1.8,3.0,2.1][k]; o=[move(e,0,3.2) for e in M]
    for ww,y0,y1,c in ((w,3.2-h*.6,3.2,(255,140,30)),(w*.55,3.2-h,3.2-h*.6,(255,215,60))):
        b=copy.deepcopy(E[0]); b.pop('rotation',None); b['from']=[8-ww,y0,8-ww]; b['to']=[8+ww,y1,8+ww]; o.append(paint(b,c))
    return o
go('hat_rocket',list(range(8)),fire,4,ft=2)
