"""3D nápisy do lobby z Adamových obrázků -> resource pack. Spuštění: python3 tools/web/napisy.py minihry=a.png bedny=b.png objevuj=c.png"""
import json,sys,os
from PIL import Image
P='/tmp/rpnew/assets/squarestar'; os.makedirs(P+'/textures/item/napis',exist_ok=True)
for q in sys.argv[1:]:
    n,f=q.split('='); im=Image.open(f).convert('RGBA'); im=im.crop(im.getbbox()); im=im.resize((512,round(512*im.size[1]/im.size[0])),Image.LANCZOS); h=im.size[1]
    im.putalpha(im.getchannel('A').point(lambda a:255 if a>127 else 0)); o=Image.new('RGBA',(512,512)); y=(512-h)//2; o.paste(im,(0,y))
    sd=Image.new('RGBA',(512,512)); sd.paste(Image.new('RGBA',(512,512),(52,14,16,255)),(0,0),o.getchannel('A')); o.save(f'{P}/textures/item/napis/{n}.png'); sd.save(f'{P}/textures/item/napis/{n}_bok.png')
    v0,v1=y/32,(y+h)/32; k=h/512*16; E=[]
    for i in range(6): z=8+i*.4; t='#f' if i==0 else '#s'; E.append({"from":[-8,8-k,z],"to":[24,8+k,z],"faces":{"north":{"uv":[0,v0,16,v1],"texture":t},"south":{"uv":[0,v0,16,v1],"texture":t}}})
    # hra ItemDisplay otáčí o 180°, hráč tedy vidí severní stranu modelu; vrstvy hloubky jdou dozadu (+z)
    json.dump({"textures":{"f":f"squarestar:item/napis/{n}","s":f"squarestar:item/napis/{n}_bok","particle":f"squarestar:item/napis/{n}_bok"},"elements":E},open(f'{P}/models/item/napis_{n}.json','w'))
    json.dump({"model":{"type":"minecraft:model","model":f"squarestar:item/napis_{n}"}},open(f'{P}/items/napis_{n}.json','w')); print(n,'poměr',512/h)
