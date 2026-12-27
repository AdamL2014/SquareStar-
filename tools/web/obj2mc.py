"""Model z Blockbenche (.obj + textura) -> model předmětu do resource packu. Každá plocha = jeden prvek, takže sedí i obrácené krabice (obrys).
Spuštění: python3 tools/web/obj2mc.py model.obj textura.png jmeno"""
import json,sys
from PIL import Image
P='/tmp/rpnew/assets/squarestar'; f,t,name=sys.argv[1:4]; T=Image.open(t).convert('RGBA'); T=T.resize((T.width//2,T.height//2),0) if T.width>2048 else T; W,H=T.size; print('textura',W,H)
V=[];VT=[];VN=[];Q=[]; ob=-1; OX={}
for l in open(f):
    a=l.split()
    if not a: continue
    if a[0]=='o': ob+=1
    if a[0]=='v': V.append(tuple(map(float,a[1:4]))); OX.setdefault(ob,[]).append(V[-1][0])
    if a[0]=='vt': VT.append((float(a[1])*W,(1-float(a[2]))*H))
    if a[0]=='vn': VN.append(tuple(map(float,a[1:4])))
    if a[0]=='f': q=[tuple(int(i)-1 for i in p.split('/')) for p in a[1:]]; Q.append(([V[i[0]] for i in q],[VT[i[1]] for i in q],VN[q[0][2]],ob))
lo=[min(v[i] for v in V) for i in range(3)]; hi=[max(v[i] for v in V) for i in range(3)]; k=47/max(hi[i]-lo[i] for i in range(3)); mid=[(a+b)/2 for a,b in zip(lo,hi)]; c=lambda v:[round((v[i]-mid[i])*k+8,4) for i in range(3)]
F={(0,0,-1):'north',(0,0,1):'south',(1,0,0):'east',(-1,0,0):'west',(0,1,0):'up',(0,-1,0):'down'}
# levý horní roh textury na stěně při pohledu zvenku
UV=dict(north=(lambda p:-p[0],lambda p:-p[1]),south=(lambda p:p[0],lambda p:-p[1]),west=(lambda p:p[2],lambda p:-p[1]),east=(lambda p:-p[2],lambda p:-p[1]),up=(lambda p:p[0],lambda p:p[2]),down=(lambda p:p[0],lambda p:-p[2]))
S=512; sheet=Image.new('RGBA',(S,S)); reg={}; cur=[0,0,0]
def place(r):
    if r in reg: return reg[r]
    im=T.crop(r); w,h=im.size
    if cur[0]+w>S: cur[0]=0; cur[1]+=cur[2]+2; cur[2]=0
    assert cur[1]+h<=S,'textura se nevejde'; sheet.paste(im,(cur[0],cur[1])); reg[r]=(cur[0],cur[1]); cur[0]+=w+2; cur[2]=max(cur[2],h); return reg[r]
E=[]; odd=0
OW=[]
for p,uv,n,o_ in Q:
    OW.append((min(OX[o_])+max(OX[o_]))/2)
    face=F[tuple(int(round(x)) for x in n)]; p=[c(v) for v in p]; fu,fv=UV[face]
    us=[u for u,_ in uv]; vs=[v for _,v in uv]; r=(int(min(us)+.01),int(min(vs)+.01),max(int(min(us)+.01)+1,round(max(us)-.01)),max(int(min(vs)+.01)+1,round(max(vs)-.01))); ox,oy=place(r)
    kx=lambda i:fu(p[i]); ky=lambda i:fv(p[i]); L,R_=min(map(kx,range(4))),max(map(kx,range(4))); U,D=min(map(ky,range(4))),max(map(ky,range(4)))
    at=lambda a,b:next(uv[i] for i in range(4) if abs(kx(i)-a)<1e-6 and abs(ky(i)-b)<1e-6); a,b=at(L,U),at(R_,D); m=at(R_,U)
    if abs(m[1]-a[1])>.5 and abs(m[0]-a[0])<.5: odd+=1     # otočená textura
    q=[(a[0]-r[0]+ox),(a[1]-r[1]+oy),(b[0]-r[0]+ox),(b[1]-r[1]+oy)]
    lo_=[min(v[i] for v in p) for i in range(3)]; hi_=[max(v[i] for v in p) for i in range(3)]
    E.append({"from":lo_,"to":hi_,"shade":face not in('north','south'),"faces":{face:{"uv":[round(x/S*16,4) for x in q],"texture":"#0"}}})
sheet.save(f'{P}/textures/item/{name}.png'); json.dump({"textures":{"0":f"squarestar:item/{name}","particle":f"squarestar:item/{name}"},"elements":E},open(f'{P}/models/item/{name}.json','w'),separators=(',',':'))
json.dump({"model":{"type":"minecraft:model","model":f"squarestar:item/{name}"}},open(f'{P}/items/{name}.json','w'))
if len(sys.argv)>4:   # hranice písmen v ose x (zleva doprava při pohledu zepředu) -> model pro každé písmeno, společný střed
    B=[float(x) for x in sys.argv[4].split(',')]; tot=0
    for i,(a,b) in enumerate(zip(B,B[1:])):
        L_=[e for e,m_ in zip(E,OW) if b<m_<a]; tot+=len(L_)
        json.dump({"textures":{"0":f"squarestar:item/{name}","particle":f"squarestar:item/{name}"},"elements":L_},open(f'{P}/models/item/{name}_{i}.json','w'),separators=(',',':')); json.dump({"model":{"type":"minecraft:model","model":f"squarestar:item/{name}_{i}"}},open(f'{P}/items/{name}_{i}.json','w')); print('písmeno',i,'ploch',len(L_))
    print('rozdělené plochy',tot,'z',len(E))
print('ploch',len(E),'otočených',odd,'rozsah',[min(e['from'][i] for e in E) for i in range(3)],[max(e['to'][i] for e in E) for i in range(3)])
# náhled: jednoduchý render se zahozením odvrácených stran
import numpy as np,math
WW,HH=1300,520; Z=np.full((HH,WW),1e9); I=np.zeros((HH,WW,3),np.uint8)+np.array([52,40,48],np.uint8); A=np.asarray(sheet); ya,pi=math.radians(180-12),math.radians(11)
def cam(v): x,y,z=[v[i]-8 for i in range(3)]; x,z=x*math.cos(ya)+z*math.sin(ya),-x*math.sin(ya)+z*math.cos(ya); y,z=y*math.cos(pi)-z*math.sin(pi),y*math.sin(pi)+z*math.cos(pi); d=90-z; s=2300/d; return WW/2+x*s,HH/2-y*s,d
NV={v:k for k,v in F.items()}; DIM=dict(north=1,south=1,up=1.0,down=.55,east=.75,west=.75)
for e in E:
    f0,g=next(iter(e['faces'].items())); fu,fv=UV[f0]; a,b=e['from'],e['to']; cs=[[ (a,b)[i][0],(a,b)[j][1],(a,b)[l][2]] for i in(0,1) for j in(0,1) for l in(0,1)]; L,R_=min(map(fu,cs)),max(map(fu,cs)); U,D=min(map(fv,cs)),max(map(fv,cs)); g_=lambda x,y:next(q for q in cs if abs(fu(q)-x)<1e-6 and abs(fv(q)-y)<1e-6)
    o,px,py=np.array(g_(L,U)),np.array(g_(R_,U)),np.array(g_(L,D)); s0,s1,s2=cam(o),cam(px),cam(py)
    if (s1[0]-s0[0])*(s2[1]-s0[1])-(s1[1]-s0[1])*(s2[0]-s0[0])<=0: continue
    nu,nv=int(math.dist(s0[:2],s1[:2])*1.6)+2,int(math.dist(s0[:2],s2[:2])*1.6)+2; u=g['uv']
    for i in range(nu):
        for j in range(nv):
            a1,b1=(i+.5)/nu,(j+.5)/nv; tx=A[min(S-1,int((u[1]+(u[3]-u[1])*b1)*S/16)),min(S-1,int((u[0]+(u[2]-u[0])*a1)*S/16))]
            if tx[3]<128: continue
            X,Y_,d=cam(o+(px-o)*a1+(py-o)*b1); X,Y_=int(X),int(Y_)
            if 0<=X<WW and 0<=Y_<HH and d<Z[Y_,X]: Z[Y_,X]=d; I[Y_,X]=tx[:3]*DIM[f0]
Image.fromarray(I).save('/tmp/obj.png'); r=Image.fromarray(np.dstack([I,np.where(Z<1e8,255,0).astype(np.uint8)]),'RGBA'); r.crop(r.getbbox()).resize([v*3//4 for v in r.crop(r.getbbox()).size],Image.LANCZOS).save('/tmp/obj.webp',quality=90)
