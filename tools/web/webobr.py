#!/usr/bin/env python3
"""Obrázky pro web: karty her (ze serveru) a hýbající se bossové (z herních koster). python3 webobr.py <resource pack>"""
import sys,os
from PIL import Image
RP=sys.argv[1]; W=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../web/src/img/'); K=RP+'/assets/squarestar/textures/font/karty/'
G='annirun beat bedwars bridge buildbattle dropper duels eggwars hideseek luckytower marscity murder onlyup parkour pvp pvp10v10 pvp1v1 pvp5v5 rover ski skywars speedrun spleef sumo tntrun uhcrun zombies'.split()
M='klasik boxing sumo kombo lektvary uhc op luk sekera palcat bot kit poradi lehky stredni tezky expert'.split()
for n in G: Image.open(K+n+'.png').convert('RGB').crop((2,2,202,94)).save(W+f'g-{n}.webp',lossless=True,method=6)
for n in M: Image.open(K+'v_'+n+'.png').convert('RGB').crop((2,2,202,94)).save(W+f'm-{n}.webp',lossless=True,method=6)
sys.argv=['x']; sys.path.insert(0,os.path.join(os.path.dirname(os.path.abspath(__file__)),'../npc3d')); sys.path.insert(0,'/tmp/npc3d')
import numpy as np, bossove as b
def frame(mob,an,t,w,h,S,yaw):
    k=np.array(b.cellv(mob,an,t,w,h,S,yaw=yaw,bg=((0,0,0),(0,0,0))).convert('RGB'),float); l=np.array(b.cellv(mob,an,t,w,h,S,yaw=yaw,bg=((255,)*3,(255,)*3)).convert('RGB'),float)
    a=np.clip(1-(l-k).mean(2)/255,0,1); c=np.where(a[...,None]>.02,k/np.maximum(a[...,None],.02),0); return Image.fromarray(np.dstack([np.clip(c,0,255),a*255]).astype('uint8'),'RGBA')
for mob,at,w,h,S,yaw in (('kral','sek',300,300,2.35,28),('strazce','sek',300,300,2.35,30),('obr','sek',300,300,2.35,30),('ledovak','sek',300,300,2.9,30)):
    for an,out in (('klid','klid'),(at,'utok')):
        if (mob,an) not in b.ANIM: an=[a for m,a in b.ANIM if m==mob and a not in('klid','chuze','smrt')][0]
        n=b.ANIM[(mob,an)][0]; N=16; fr=[frame(mob,an,n*i/N,w,h,S,yaw) for i in range(N)]
        fr[0].save(W+f'b-{mob}-{out}.webp',save_all=True,append_images=fr[1:],duration=int(n*50/N),loop=0,quality=78,method=6); print(mob,an,n,os.path.getsize(W+f'b-{mob}-{out}.webp')//1024,'kB')
    frame(mob,'klid',0,w,h,S,yaw).save(W+f'b-{mob}.webp',quality=82,method=6)
