"""Živé moby: geometrie kostí + textury přímo ze hry (atlas), výstup = modely do packu + zoo.txt pro Rig.java"""
import json,os,sys,math; sys.path.insert(0,'/tmp/npc3d')
A='/tmp/rpnew/assets/'; RP=A+'squarestar'
S={}   # druh -> [kosti]; kost: (název, rodič, pivot v prostoru modelu (x vpravo, y nahoru, čelo -z), [kostky], tint)
def B(u,v,x,y,z,w,h,d,inf=0,mir=0,rot=0,cut=None,face=None): return dict(u=u,v=v,b=(x,y,z,w,h,d),inf=inf,mir=mir,rot=rot,cut=cut,face=face)
def bone(sp,n,par,piv,boxes,tint=0): S.setdefault(sp,dict(tex=None,size=(64,64),bones=[],glow=None))['bones'].append((n,par,piv,boxes,tint))
def at(p,*bs):   # kostky v souřadnicích hry (y dolů) relativně k pivotu p
    return [dict(b,b=(b['b'][0]+p[0],b['b'][1]+p[1],b['b'][2]+p[2])+b['b'][3:],o=p) for b in bs]
def eyes(p,uvs):  # víčka: ploška z kůže nad okem; (u,v zdroj, x,y,z, w,h)
    return at(p,*[dict(B(u,v,x,y,z,w,h,.06),face='lid') for u,v,x,y,z,w,h in uvs])
def biped(sp,tex,size,arm,thin,lids,hat=True):
    S.setdefault(sp,dict(tex=tex,size=size,bones=[],glow=None)); q=1 if thin else 2
    bone(sp,'body','',(0,12,0),at((0,0,0),B(16,16,-4,0,-2,8,12,4)))
    h=at((0,0,0),B(0,0,-4,-8,-4,8,8,8)) + (at((0,0,0),B(32,0,-4,-8,-4,8,8,8,.5)) if hat else [])
    bone(sp,'head','body',(0,24,0),h)
    if lids: bone(sp,'headb','body',(0,24,0),h+eyes((0,0,0),lids))
    for s,x,m in(('R',-5,0),('L',5,1)):
        bx=(-1,-2,-1,2,12,2) if thin else ((-3 if not m else -1),-2,-2,4,12,4)
        bone(sp,'arm'+s,'body',(-x,22,0),at((x,2,0),B(40,16,*bx,mir=m,cut=(0,6))))
        bone(sp,'fore'+s,'arm'+s,(-x+(0 if thin else (1 if not m else -1)),18,0),at((x,2,0),B(40,16,*bx,mir=m,cut=(6,12),inf=-.02)))
    for s,x,m in(('R',-1.9,0),('L',1.9,1)):
        if thin: x=-2 if not m else 2
        bone(sp,'leg'+s,'',(-x,12,0),at((x,12,0),B(0,16,-q,0,-q,2*q,12,2*q,mir=m,cut=(0,6))))
        bone(sp,'shin'+s,'leg'+s,(-x,6,0),at((x,12,0),B(0,16,-q,0,-q,2*q,12,2*q,mir=m,cut=(6,12),inf=-.02)))
Z=[(9,11,-3,-4,-4.1,2,1),(13,11,1,-4,-4.1,2,1)]
biped('zombie','zombie/zombie',(64,64),4,False,Z); biped('husk','zombie/husk',(64,64),4,False,[(9,10,-3,-4,-4.1,2,1),(13,10,1,-4,-4.1,2,1)])
biped('skeleton','skeleton/skeleton',(64,32),2,True,None)
def quad(sp,tex,size,L,head,body,legs,lids,extra=None,split=True):
    S[sp]=dict(tex=tex,size=size,bones=[],glow=None)
    hp,hb=head; bp,bb=body; lu,lw,fx,fz,hx_,hz=legs
    bone(sp,'body','',(0,24-bp[1],bp[2]),at(bp,*bb)); H=at(hp,*hb); bone(sp,'head','body',(0,24-hp[1],hp[2]),H); bone(sp,'headb','body',(0,24-hp[1],hp[2]),H+eyes(hp,lids))
    for n,x,z in(('FR',-fx,fz),('FL',fx,fz),('BR',-hx_,hz),('BL',hx_,hz)):
        m=int(x>0); bx=(-lw/2,0,-lw/2,lw,L,lw); p=(x,24-L,z)
        if split:
            bone(sp,'leg'+n,'',(-x,L,z),at(p,B(*lu,*bx,mir=m,cut=(0,L/2)))); bone(sp,'shin'+n,'leg'+n,(-x,L/2,z),at(p,B(*lu,*bx,mir=m,cut=(L/2,L),inf=-.02)))
        else: bone(sp,'leg'+n,'',(-x,L,z),at(p,B(*lu,*bx,mir=m)))
CL=[(6,8,-4,-1,-6.1,2,1),(12,8,2,-1,-6.1,2,1)]; CH=[B(0,0,-4,-4,-6,8,8,6)]; CB=[B(18,4,-6,-10,-7,12,18,10,rot=1),B(52,0,-2,2,-8,4,6,1,rot=1)]
for n,t,hd,bd in(('cow','temperate_cow',CH+[B(1,33,-3,1,-7,6,3,1),B(22,0,-5,-5,-5,1,3,1),B(22,0,4,-5,-5,1,3,1)],CB),
  ('cow_warm','warm_cow',CH+[B(1,33,-3,1,-7,6,3,1),B(27,0,-8,-3,-5,4,2,2),B(39,0,-8,-5,-5,2,2,2),B(27,0,4,-3,-5,4,2,2),B(39,0,6,-5,-5,2,2,2)],CB),
  ('cow_cold','cold_cow',CH+[B(9,33,-3,1,-7,6,3,1)],CB+[B(20,32,-6,-10,-7,12,18,10,inf=.5,rot=1)])):
    quad(n,'cow/'+t,(64,64),12,((0,4,-8),hd),((0,5,2),bd),((0,16),4,4,-5,4,7),CL)
    bone(n,'tail','body',(0,21,9.6),at((0,3,9.6),B(0,20,-.5,0,0,1,9,1),B(0,28,-1,8.5,-.5,2,3,2)))
for b in S['cow_cold']['bones']:
    if b[0] in('head','headb'): b[3].extend(at((-4.5,1.5,-11.5),B(0,40,-1.5,-4.5,-.5,2,6,2,rot=1))+at((5.5,1.5,-13),B(0,32,-1.5,-3,-.5,2,6,2,rot=1)))
P0=[B(28,8,-5,-10,-7,10,16,8,rot=1)]
for n,t,ex in(('pig','temperate_pig',[]),('pig_warm','warm_pig',[]),('pig_cold','cold_pig',[B(28,32,-5,-10,-7,10,16,8,inf=.5,rot=1)])):
    quad(n,'pig/'+t,(64,64),6,((0,12,-6),[B(0,0,-4,-4,-8,8,8,8),B(16,16,-2,0,-9,4,3,1)]),((0,11,2),P0+ex),((0,16),4,3,-5,3,7),[(8,10,-4,-1,-8.1,2,1),(14,10,2,-1,-8.1,2,1)],split=False)
    bone(n,'tail','body',(0,13,8.8),at((0,11,8.8),B(9,2,-.5,-1,0,1,1,2),B(9,2,-.5,-2,1.6,1,2,1)))
    for s,x in(('R',-1),('L',1)): bone(n,'ear'+s,'head',(-x*3.4,16,-9.5),at((x*3.4,8,-9.5),B(9,1,-1.5 ,-.6,-.5,3,3,1)))
quad('sheep','sheep/sheep',(64,32),12,((0,6,-8),[B(0,0,-3,-4,-6,6,6,8)]),((0,5,2),[B(28,8,-4,-10,-7,8,16,6,rot=1)]),((0,16),4,3,-5,3,7),[(8,9,-3,-2,-6.1,2,1),(12,9,1,-2,-6.1,2,1)])
W='sheep_wool'; S[W]=dict(tex='sheep/sheep_wool',size=(64,32),bones=[],glow=None)
bone(W,'body','',(0,19,2),at((0,5,2),B(28,8,-4,-10,-7,8,16,6,inf=1.75,rot=1)),1); bone(W,'head','body',(0,18,-8),at((0,6,-8),B(0,0,-3,-4,-4,6,6,6,inf=.6)),1)
for n,x,z in(('FR',-3,-5),('FL',3,-5),('BR',-3,7),('BL',3,7)): bone(W,'leg'+n,'',(-x,12,z),at((x,12,z),B(0,16,-2,0,-2,4,6,4,inf=.5,mir=int(x>0))),1)
bone(W,'tail','body',(0,20,11.6),at((0,4,11.6),B(30,16,-1.5,0,0,3,5,2)),1)
for n,t in(('chicken','temperate_chicken'),('chicken_warm','warm_chicken'),('chicken_cold','cold_chicken')):
    cc=n.endswith('cold'); S[n]=dict(tex='chicken/'+t,size=(64,32),bones=[],glow=None); H=at((0,15,-4),B(0,0,-2,-6,-2,4,6,3),B(14,0,-2,-4,-4,4,2,2),*([B(44,0,-3,-7,-2.015,6,3,4)] if cc else []))
    bone(n,'body','',(0,8,0),at((0,16,0),B(0,9,-3,-4,-3,6,8,6,rot=1),*([B(38,9,0,3,-1,0,3,5,rot=1)] if cc else []))); bone(n,'head','body',(0,9,-4),H); bone(n,'headb','body',(0,9,-4),H+eyes((0,15,-4),[(4,3,-2,-5,-2.1,1,1),(4,3,1,-5,-2.1,1,1)]))
    bone(n,'wattle','head',(0,11,-6),at((0,15,-4),B(14,4,-1,-2,-3,2,2,2)))
    for s,x in(('R',-1),('L',1)):
        bone(n,'wing'+s,'body',(-x*3,11,0),at((x*4,13,0),B(24,13,0 if x<0 else -1,0,-3,1,4,6,mir=int(x>0)))); bone(n,'leg'+s,'',(1.5 if x<0 else -1.5,5,1),at((-2 if x<0 else 1,19,1),dict(B(0,0,-1,0,-3,3,5,3),face='chleg')))
S['creeper']=dict(tex='creeper/creeper',size=(64,32),bones=[],glow=None); H=at((0,6,0),B(0,0,-4,-8,-4,8,8,8))
bone('creeper','body','',(0,6,0),at((0,6,0),B(16,16,-4,0,-2,8,12,4))); bone('creeper','head','body',(0,18,0),H); bone('creeper','headb','body',(0,18,0),H+eyes((0,6,0),[(9,9,-3,-6,-4.1,2,2),(13,9,1,-6,-4.1,2,2)]))
for n,x,z in(('FR',-2,-4),('FL',2,-4),('BR',-2,4),('BL',2,4)): bone('creeper','leg'+n,'',(-x,6,z),at((x,18,z),B(0,16,-2,0,-2,4,6,4,mir=int(x>0))))
for sp,t in(('spider','spider/spider'),('cave_spider','spider/cave_spider')):
    S[sp]=dict(tex=t,size=(64,32),bones=[],glow='spider_eyes')
    bone(sp,'body','',(0,9,0),at((0,15,0),B(0,0,-3,-3,-3,6,6,6))); bone(sp,'abdomen','body',(0,9,3),at((0,15,9),B(0,12,-5,-4,-6,10,8,12)))
    bone(sp,'head','body',(0,9,-3),at((0,15,-3),B(32,4,-4,-4,-8,8,8,8),dict(B(32,4,-4,-4,-8.04,8,8,8),face='eyes')))
    for i,z in enumerate((-1,0,1,2)):
        for s,x in(('R',-4),('L',4)):
            r=s=='R'
            bone(sp,f'l{s}{i}','body',(-x,9,z),at((x,15,z),B(18,0,-15 if r else -1,-1,-1,16,2,2,mir=int(not r),cut=('x',8,16) if r else ('x',0,8))))
            bone(sp,f'k{s}{i}',f'l{s}{i}',(-x+(7 if r else -7),9,z),at((x,15,z),B(18,0,-15 if r else -1,-1,-1,16,2,2,mir=int(not r),cut=('x',0,8) if r else ('x',8,16),inf=-.02)))
def elements(sp,bn):
    n,par,pv,boxes,tint=bn; W,H=S[sp]['size']; out=[]
    for b in boxes:
        u,v=b['u'],b['v']; x,y,z,w,h,d=b['b']; i=b['inf']; R=lambda a,c,e,f:[a,c,e,f]
        if b['face']=='lid':
            f=(8-(x+w)-pv[0],8+24-(y+h)-pv[1],8+z-pv[2]); t=(8-x-pv[0],8+24-y-pv[1],8+z+d-pv[2])
            out.append(dict(**{'from':[round(q,3) for q in f],'to':[round(q,3) for q in t]},faces={'north':dict(uv=[u*16/W,v*16/H,(u+w)*16/W,(v+1)*16/H],texture='#t',tintindex=0)})); continue
        if b['face']=='chleg':   # nožka = tyčka + tlapka viditelná z obou stran
            c=8-(x+1.5)-pv[0]; by=8+24-(y+5)-pv[1]; z0=8+z-pv[2]; U=lambda q:[round(q[0]*16/W,4),round(q[1]*16/H,4),round(q[2]*16/W,4),round(q[3]*16/H,4)]
            st=dict(uv=U((36,3,37,8)),texture='#t',tintindex=0); out.append(dict(**{'from':[c-.5,by,z0+2],'to':[c+.5,by+5,z0+3]},faces={k:st for k in('north','south','east','west')}))
            ft=lambda f:dict(uv=U((35,0,32,3) if f else (32,0,35,3)),texture='#t',tintindex=0); out.append(dict(**{'from':[c-1.5,by+.02,z0],'to':[c+1.5,by+.12,z0+3]},faces={'up':ft(0),'down':ft(1)})); continue
        iw,ih,idd=int(w),int(h),int(d); fc={}
        F={'right':R(u,v+idd,u+idd,v+idd+ih),'front':R(u+idd,v+idd,u+idd+iw,v+idd+ih),'left':R(u+idd+iw,v+idd,u+2*idd+iw,v+idd+ih),'back':R(u+2*idd+iw,v+idd,u+2*idd+2*iw,v+idd+ih),'top':R(u+idd,v,u+idd+iw,v+idd),'bot':R(u+idd+iw,v,u+idd+2*iw,v+idd)}
        if b['mir']:
            F['right'],F['left']=F['left'],F['right']; F={k:[q[2],q[1],q[0],q[3]] for k,q in F.items()}
        c=b['cut']
        if c and c[0]=='x':
            a0,a1=c[1],c[2]; m=b['mir']
            for k in('front','top','bot'): q=F[k]; s=(q[2]-q[0])/w; F[k]=[q[0]+s*a0,q[1],q[0]+s*a1,q[3]]
            q=F['back']; s=(q[2]-q[0])/w; F['back']=[q[0]+s*(w-a1),q[1],q[0]+s*(w-a0),q[3]]
            x+=a0; w=a1-a0
        elif c:
            a0,a1=c
            for k in('right','front','left','back'): F[k]=[F[k][0],v+idd+a0,F[k][2],v+idd+a1]
            y+=a0; h=a1-a0
        x-=i; y-=i; z-=i; w+=2*i; h+=2*i; d+=2*i
        fx=lambda q:[q[2],q[1],q[0],q[3]]; f2=lambda q:[q[2],q[3],q[0],q[1]]
        if b['rot']:   # otočení těla o 90° (rotX) kolem pivotu
            o=b['o']; ry,rz=y-o[1],z-o[2]; y,z,h,d=o[1]-(rz+d),o[2]+ry,d,h
            fc={'down':(f2(F['front']),0),'up':(F['back'],0),'north':(F['top'],0),'south':(fx(F['bot']),0),'east':(F['right'],90),'west':(F['left'],270)}
        else: fc={'north':(F['front'],0),'south':(F['back'],0),'east':(F['right'],0),'west':(F['left'],0),'up':(f2(F['top']),0),'down':(fx(F['bot']),0)}
        eye=b['face']=='eyes'
        if eye: fc={'north':fc['north']}
        f=(8-(x+w)-pv[0],8+24-(y+h)-pv[1],8+z-pv[2]); t=(8-x-pv[0],8+24-y-pv[1],8+z+d-pv[2])
        for q in f+t: assert -16<=q<=32,(sp,n,f,t)
        e={'from':[round(q,3) for q in f],'to':[round(q,3) for q in t],'faces':{}}
        if eye: e['light_emission']=15; e['shade']=False; e['to'][2]=e['from'][2]+.01
        for k,(q,r) in fc.items():
            e['faces'][k]=dict(uv=[round(q[0]*16/W,4),round(q[1]*16/H,4),round(q[2]*16/W,4),round(q[3]*16/H,4)],texture='#e' if eye else '#t',tintindex=0)
            if r: e['faces'][k]['rotation']=r
        out.append(e)
        if sp=='skeleton' and bn[0]=='body':   # žebra jsou průhledná – ať je zevnitř vidět druhá strana
            op={'north':('south',2,0),'south':('north',2,1),'east':('west',0,1),'west':('east',0,0)}
            for k,(o,ax,hi) in op.items():
                q=e['faces'][k]; a,b2=list(e['from']),list(e['to']); v0=(b2 if hi else a)[ax]; a[ax]=round(v0-.01*(hi*2-1)-.005,3); b2[ax]=round(a[ax]+.01,3); uu=q['uv']
                out.append({'from':a,'to':b2,'faces':{o:dict(uv=[uu[2],uu[1],uu[0],uu[3]],texture='#t',tintindex=0)}})
    return out
def write():
    os.makedirs(f'{RP}/models/item/zoo',exist_ok=True); lines=[]; tex=set()
    for sp,d in S.items():
        for bn in d['bones']:
            nm=f'{sp}_{bn[0].lower()}'; tx={'t':'minecraft:entity/'+d['tex'],'particle':'minecraft:entity/'+d['tex']}; tex.add('minecraft:entity/'+d['tex'])
            if d['glow']: tx['e']='minecraft:entity/'+d['glow']; tex.add(tx['e'])
            json.dump({'textures':tx,'elements':elements(sp,bn)},open(f'{RP}/models/item/zoo/{nm}.json','w'))
            json.dump({'model':{'type':'minecraft:model','model':f'squarestar:item/zoo/{nm}','tints':[{'type':'minecraft:custom_model_data','index':0,'default':16777215}]}},open(f'{RP}/items/zoo_{nm}.json','w'))
            lines.append(f"{sp} {bn[0]} {bn[1] or '-'} {bn[2][0]} {bn[2][1]} {bn[2][2]} {bn[4]}")
    p=A+'minecraft/atlases/blocks.json'; a=json.load(open(p)); have={s.get('resource') for s in a['sources']}
    a['sources']+=[{'type':'single','resource':t} for t in sorted(tex) if t not in have]; json.dump(a,open(p,'w'),indent=1)
    open('/home/claude/squarestar-/src/main/resources/zoo.txt','w').write('\n'.join(lines)+'\n'); print(len(lines),'kostí',len(tex),'textur')
if __name__=='__main__': write()
