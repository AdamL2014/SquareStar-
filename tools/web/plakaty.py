"""Plakáty do kina (128×192) z traileru, loga a QR kódu -> resource pack + web. Spuštění: python3 tools/web/plakaty.py <trailer.mp4>"""
import json,os,subprocess,sys
from PIL import Image,ImageDraw,ImageFont,ImageEnhance,ImageFilter
import qrcode
P='/tmp/rpnew/assets/squarestar'; ROOT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../'); V=sys.argv[1]
W,H=256,384; B='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'; SE='/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf'
def fr(t):
    subprocess.run(['ffmpeg','-v','error','-y','-ss',str(t),'-i',V,'-frames:v','1','/tmp/pl.png'],check=True); return Image.open('/tmp/pl.png').convert('RGB')
def grad(im,y0,y1,c,a0,a1):
    o=Image.new('L',(1,H)); [o.putpixel((0,y),int(a0+(a1-a0)*max(0,min(1,(y-y0)/(y1-y0))))) for y in range(H)]; im.paste(Image.new('RGB',(W,H),c),(0,0),o.resize((W,H)))
def ct(d,y,s,f,c,sz): F=ImageFont.truetype(f,sz); d.text((W/2,y),s,font=F,fill=c,anchor='mm')
def frame(im,c): d=ImageDraw.Draw(im); [d.rectangle([i,i,W-1-i,H-1-i],outline=c if i<5 else (12,8,10)) for i in range(8)]; return im
a=fr(10); k=a.crop((330,150,1100,920)); im=Image.new('RGB',(W,H),(6,6,14)); im.paste(ImageEnhance.Brightness(k.resize((300,300))).enhance(1.25),(-22,-4)); grad(im,190,290,(8,6,10),0,255); d=ImageDraw.Draw(im)
ct(d,292,'PĚT NOCÍ',SE,(240,222,184),34); ct(d,326,'V DŘEVĚNCE',SE,(240,222,184),29); ct(d,356,'ADRREX STUDIO',B,(196,40,34),13); A=frame(im,(168,120,46))
im=Image.new('RGB',(W,H),(14,12,34)); grad(im,0,H,(70,24,110),0,255); d=ImageDraw.Draw(im); d.polygon([(100,34),(100,92),(152,63)],fill=(86,206,255)); d.polygon([(128,34),(140,34),(176,63),(140,92),(128,92),(158,63)],fill=(196,120,255))
ct(d,124,'VidRift',B,(255,255,255),40); ct(d,152,'česká videa zdarma',B,(214,200,255),15)
q=qrcode.QRCode(border=2,box_size=1); q.add_data('https://vidriftvideo.netlify.app'); q.make(fit=True); m=q.make_image().convert('RGB'); n=172//m.size[0]*m.size[0]; m=m.resize((n,n),0); im.paste(m,((W-n)//2,264-n//2)); ct(d,364,'naskenuj mobilem',B,(255,255,255),13); Bp=frame(im,(120,90,210))
im=Image.open(ROOT+'web/src/img/bg-mars.webp').convert('RGB'); w,h=im.size; t=int(h*W/H); im=im.crop(((w-t)//2,0,(w-t)//2+t,h)).resize((W,H)); grad(im,0,130,(30,12,20),200,0); grad(im,230,H,(24,10,14),0,235)
L=Image.open(ROOT+'web/src/img/squarestar-logo.png').convert('RGBA'); L=L.resize((224,224*L.size[1]//L.size[0])); im.paste(L,(16,36),L); N=Image.open(ROOT+'web/src/img/npc-rocket.webp').convert('RGBA'); N=N.resize((210,210*N.size[1]//N.size[0])); im.paste(N,(23,96),N); grad(im,250,325,(24,10,14),0,235); d=ImageDraw.Draw(im); ct(d,336,'MINECRAFT NA MARSU',B,(255,214,106),17); ct(d,359,'squarestar.minekeep.gg',B,(255,255,255),14); C=frame(im,(222,104,44))
os.makedirs(P+'/textures/item/poster',exist_ok=True); sh=Image.new('RGB',(W*3+40,H))
for i,(n,im) in enumerate((('drevenka',A),('vidrift',Bp),('squarestar',C))):
    im.save(f'{P}/textures/item/poster/{n}.png'); sh.paste(im,(i*(W+20),0)); im.save(f'{ROOT}web/src/img/plakat-{n}.webp',quality=88)
    json.dump({"textures":{"0":f"squarestar:item/poster/{n}","particle":f"squarestar:item/poster/{n}"},"elements":[{"from":[0,0,7.8],"to":[16,16,8],"faces":{f:{"uv":[0,0,16,16],"texture":"#0"} for f in("north","south")}}]},open(f'{P}/models/item/poster_{n}.json','w'))
    json.dump({"model":{"type":"minecraft:model","model":f"squarestar:item/poster_{n}"}},open(f'{P}/items/poster_{n}.json','w'))
sh.save('/tmp/plakaty.png')
