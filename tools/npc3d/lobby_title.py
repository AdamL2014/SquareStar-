# 3D nápis SQUARESTAR do lobby: model ve stylu bloků (front + tmavý okraj); výstup do resource packu
import re,json,sys
src=open('/home/claude/squarestar-/src/main/java/cz/adrrex/squarestar/LobbyFx.java').read()
F={m.group(1):m.group(2).split() for m in re.finditer(r'"(.) ((?:[01]{5} ){6}[01]{5})"',src)}
T="SQUARESTAR"; P={}
for li,ch in enumerate(T):
    for rr in range(7):
        for c in range(5):
            if F[ch][rr][c]=='1': P[(li*6+c,6-rr)]=rr
u=48/61; ox=8-59*u/2; oy=8-7*u/2; E=[]
tex={'gold':'minecraft:block/ochre_froglight_side','top':'minecraft:block/orange_concrete_powder','mid':'minecraft:block/orange_terracotta','low':'minecraft:block/red_sandstone_bottom','rim':'minecraft:block/polished_blackstone','particle':'minecraft:block/orange_concrete_powder'}
row=['gold','top','top','mid','mid','low','low']
def box(cells,z0,z1,t):
    for (x,y) in cells:
        f={'south':{"uv":[0,0,16,16],"texture":'#'+t(x,y)}}
        for d,(a,b) in dict(east=(1,0),west=(-1,0),up=(0,1),down=(0,-1)).items():
            if (x+a,y+b) not in cells: f[d]={"uv":[0,0,16,16],"texture":'#'+t(x,y)}
        E.append({"from":[round(ox+x*u,3),round(oy+y*u,3),z0],"to":[round(ox+(x+1)*u,3),round(oy+(y+1)*u,3),z1],"faces":f})
box(P,8.0,9.3,lambda x,y:row[P[(x,y)]])
box({(x+a,y+b) for x,y in P for a in(-1,0,1) for b in(-1,0,1)},7.2,8.0,lambda x,y:'rim')
b='/tmp/rpnew/assets/squarestar/'; json.dump({"textures":tex,"elements":E},open(b+'models/item/lobby_title.json','w'),separators=(',',':')); json.dump({"model":{"type":"minecraft:model","model":"squarestar:item/lobby_title"}},open(b+'items/lobby_title.json','w'))
print(sorted(F),len(E),min(e['from'][0] for e in E),max(e['to'][0] for e in E))
