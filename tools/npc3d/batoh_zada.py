# Batoh na záda: drží ho neviditelný stojan na hlavě (stojan jede na hráči a klient ho natáčí s tělem bez zpoždění). python3 batoh_zada.py <resource pack>
# -> modely batoh_zada_{0,1,2}[s]: 0 = tričko, 1 = brnění, 2 = elytra, s = hráč se krčí
import json,sys,math
R=sys.argv[1].rstrip('/')+'/assets/squarestar/'; HEAD=1.751; K=.625
for i,d in enumerate((.28,.33,.42)):
    for s,(top,mid,lean,back) in {'':(1.8,1.12,0,0),'s':(1.5,.98,-28.65,.02)}.items():
        n=f'batoh_zada_{i}{s}'; t=[0,round((mid-top-HEAD)/K*16,2),round((d+back)/K*16,2)]; assert abs(t[1])<80
        json.dump({'parent':'squarestar:item/batoh_zada','display':{'head':{'rotation':[lean,180,0],'translation':t,'scale':[round(.82/K,3)]*3}}},open(R+f'models/item/{n}.json','w')); json.dump({'model':{'type':'minecraft:model','model':'squarestar:item/'+n}},open(R+f'items/{n}.json','w'))
