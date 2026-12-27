"""Díly pro otevírání beden: víko na 4 okvětní lístky, klíče, paprsek, záře, vlna. -> resource pack. Spuštění: python3 tools/web/bedna.py"""
import json,math,os
from PIL import Image
P='/tmp/rpnew/assets/squarestar/'; T=P+'textures/item/bedna/'; os.makedirs(T,exist_ok=True)
C=dict(common=((90,226,214),(28,120,140)),rare=((206,130,255),(104,44,170)),legendary=((255,214,84),(196,120,20)))
def save(n,m): json.dump(m,open(f'{P}models/item/{n}.json','w'),separators=(',',':')); json.dump({"model":{"type":"minecraft:model","model":f"squarestar:item/{n}"}},open(f'{P}items/{n}.json','w'))
SD=('north','south','east','west','up','down')
def faceuv(f,a,b,x,y): # část plochy (podíl 0..1) malého kvádru x..y v původním a..b, v orientaci dané stěny
    g=lambda i,v:(v-a[i])/(b[i]-a[i]); X0,X1,Y0,Y1,Z0,Z1=g(0,x[0]),g(0,y[0]),g(1,x[1]),g(1,y[1]),g(2,x[2]),g(2,y[2])
    return dict(north=(1-X1,1-Y1,1-X0,1-Y0),south=(X0,1-Y1,X1,1-Y0),west=(Z0,1-Y1,Z1,1-Y0),east=(1-Z1,1-Y1,1-Z0,1-Y0),up=(X0,Z0,X1,Z1),down=(X0,1-Z1,X1,1-Z0))[f]
for k,(hi,lo) in C.items():
    L=json.load(open(f'{P}models/item/crate_lid_{k}.json'))
    for q,(sx,sz) in enumerate(((0,0),(1,0),(1,1),(0,1))):
        E=[]
        for e in L['elements']:
            a,b=e['from'],e['to']; x=[8 if sx else a[0],a[1],8 if sz else a[2]]; y=[b[0] if sx else 8,b[1],b[2] if sz else 8]; F={}
            for f,v in e['faces'].items():
                u=v['uv']; r=faceuv(f,a,b,x,y); F[f]={"texture":v['texture'],"uv":[round(u[0]+(u[2]-u[0])*r[0],3),round(u[1]+(u[3]-u[1])*r[1],3),round(u[0]+(u[2]-u[0])*r[2],3),round(u[1]+(u[3]-u[1])*r[3],3)]}
            E.append({"from":x,"to":y,"faces":F})
        save(f'crate_petal_{k}_{q}',{"textures":L['textures'],"elements":E})
    # klíč: hrot +z (hra otočí o 180°, takže míří do zámku)
    im=Image.new('RGB',(16,16)); pal=[hi,tuple((x+y)//2 for x,y in zip(hi,lo)),lo,(255,255,255),(70,72,86),(120,124,142)]
    for i,c in enumerate(pal):
        for x in range(4):
            for y in range(4): im.putpixel((i%4*4+x,i//4*4+y),tuple(min(255,int(v*(1.12 if x+y<2 else .88 if x+y>4 else 1))) for v in c))
    im.save(f'{T}klic_{k}.png'); E=[]
    def box(a,b,c,em=0): u=[c%4*4,c//4*4,c%4*4+4,c//4*4+4]; E.append({"from":a,"to":b,**({"light_emission":em} if em else {}),"faces":{f:{"uv":u,"texture":"#t"} for f in SD}})
    box([7.2,7.2,4],[8.8,8.8,15],0); box([7,6.9,5],[9,9.1,6],2); box([7,6.9,9.4],[9,9.1,10],2)
    box([5,4.6,2.6],[11,5.8,4.2],1); box([5,10.2,2.6],[11,11.4,4.2],1); box([4.2,5.4,2.6],[5.6,10.6,4.2],1); box([10.4,5.4,2.6],[11.8,10.6,4.2],1); box([6.7,6.7,2.2],[9.3,9.3,4.6],3,15)
    box([7.5,4.6,12],[8.5,7.3,13.2],0); box([7.5,5.2,13.8],[8.5,7.3,15],0); box([7.4,5.8,10.6],[8.6,7.3,11.4],1)
    if k=='legendary': box([4.6,11.2,3],[5.8,12.8,3.8],0); box([7.4,11.2,3],[8.6,13.6,3.8],0); box([10.2,11.2,3],[11.4,12.8,3.8],0)
    save(f'crate_key_{k}',{"textures":{"t":f"squarestar:item/bedna/klic_{k}","particle":f"squarestar:item/bedna/klic_{k}"},"elements":E})
    # paprsek: průhledný sloup, nahoře mizí
    im=Image.new('RGBA',(32,64))
    for x in range(32):
        for y in range(64): s=max(0,1-abs(x-15.5)/15.5); a=(y/63)**1.5*(s**1.3); core=max(0,s*1.6-.6); im.putpixel((x,y),tuple(int(c+(255-c)*core) for c in hi)+(int(235*a),))
    im=im.resize((64,64),0); im.save(f'{T}paprsek_{k}.png')
    pl=lambda r:{"from":[2,0,8],"to":[14,32,8],"rotation":{"origin":[8,0,8],"axis":"y","angle":r},"shade":False,"light_emission":15,"faces":{f:{"uv":[0,0,16,16],"texture":"#t"} for f in('north','south')}}
    E=[pl(r) for r in(-45,0,45)]; e=pl(0); e.update({"from":[8,0,2],"to":[8,32,14]}); e.pop('rotation'); e['faces']={f:{"uv":[0,0,16,16],"texture":"#t"} for f in('east','west')}; E.append(e)
    save(f'crate_ray_{k}',{"textures":{"t":f"squarestar:item/bedna/paprsek_{k}","particle":f"squarestar:item/bedna/paprsek_{k}"},"elements":E})
    # záře uvnitř bedny
    im=Image.new('RGB',(16,16))
    for x in range(16):
        for y in range(16): d=min(1,math.hypot(x-7.5,y-7.5)/9); im.putpixel((x,y),tuple(int(255*(1-d)+c*d) for c in hi))
    im.save(f'{T}zare_{k}.png'); save(f'crate_glow_{k}',{"textures":{"t":f"squarestar:item/bedna/zare_{k}","particle":f"squarestar:item/bedna/zare_{k}"},"elements":[{"from":[2.6,9.9,2.6],"to":[13.4,10.4,13.4],"shade":False,"light_emission":15,"faces":{f:{"uv":[0,0,16,16] if f=='up' else [0,0,16,1],"texture":"#t"} for f in SD}}]})
    # tlaková vlna na zemi
    im=Image.new('RGBA',(64,64))
    for x in range(64):
        for y in range(64): d=math.hypot(x-31.5,y-31.5)/31.5; a=max(0,1-abs(d-.86)/.12) if d<1 else 0; b=.28*max(0,(d-.4)/.46) if .4<d<.86 else 0; im.putpixel((x,y),hi+(int(255*max(a,b)),))
    im.save(f'{T}vlna_{k}.png'); save(f'crate_wave_{k}',{"textures":{"t":f"squarestar:item/bedna/vlna_{k}","particle":f"squarestar:item/bedna/vlna_{k}"},"elements":[{"from":[0,8,0],"to":[16,8,16],"shade":False,"light_emission":15,"faces":{f:{"uv":[0,0,16,16],"texture":"#t"} for f in('up','down')}}]})
    # rám okna: kov s nýty, barevná hrana, tmavé pozadí (48 × 25,6 px modelu)
    im=Image.new('RGB',(64,64),(26,17,21)); 
    for x in range(32):
        for y in range(32): im.putpixel((x,y),(30,19,24) if (x//4+y//4)%2 else (26,16,20)); im.putpixel((32+x,y),tuple(int(c*(1.25-y/40)) for c in(92,64,52))); im.putpixel((x,32+y),tuple(int(c*(1.15-y/60)) for c in hi)); im.putpixel((32+x,32+y),tuple(int(c*(1.2-y/50)) for c in(58,42,44)))
    im.save(f'{T}panel_{k}.png'); E=[]
    def bx(a,b,q,em=0): u=[q%2*8+.3,q//2*8+.3,q%2*8+7.7,q//2*8+7.7]; E.append({"from":a,"to":b,"shade":True,**({"light_emission":em} if em else {}),"faces":{f:{"uv":u,"texture":"#t"} for f in SD}})
    W,H=22,11.6; X0,X1,Y0,Y1=8-W,8+W,8-H,8+H
    bx([X0,Y0,8.6],[X1,Y1,9],0)
    for y0 in(Y0-.2,Y1-1): bx([X0,y0,7.6],[X1,y0+1.2,8.8],1)
    for x0 in(X0-.2,X1-1): bx([x0,Y0,7.6],[x0+1.2,Y1,8.8],1)
    for y0 in(Y0+1.1,Y1-1.35): bx([X0+1.1,y0,8.1],[X1-1.1,y0+.25,8.65],2,15)
    for x0 in(X0+1.1,X1-1.35): bx([x0,Y0+1.1,8.1],[x0+.25,Y1-1.1,8.65],2,15)
    for x0 in(X0-.7,X1-1.9):
        for y0 in(Y0-.7,Y1-1.9): bx([x0,y0,7.1],[x0+2.6,y0+2.6,9],3); bx([x0+.8,y0+.8,6.8],[x0+1.8,y0+1.8,7.2],2,12)
    bx([1,Y1-2.2,7.0],[15,Y1+1.6,8.7],3); bx([1.4,Y1-1.8,6.8],[14.6,Y1+1.2,7.05],0)
    save(f'crate_panel_{k}',{"textures":{"t":f"squarestar:item/bedna/panel_{k}","particle":f"squarestar:item/bedna/panel_{k}"},"elements":E})
print('hotovo')
