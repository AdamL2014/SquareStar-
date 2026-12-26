import sys; sys.path.insert(0,'/tmp/npc3d')
import chars, importlib
from lib import *
from PIL import ImageDraw,ImageFont
f=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',20)
POSE={'knight':{'armr':(1.15,-.62,0),'arml':(1.15,.62,0)},'vidrift':{'armr':(.25,0,0),'arml':(.25,0,0)},'survival':{'armr':(.45,0,.1),'arml':(-.1,0,-.05)},'rocket':{'armr':(.5,0,0),'arml':(-.08,0,-.05)}}
def sheet(ids,out,yaws=(28,),S=9.2,W=330,H=430):
    chs=[c for c in chars.CH if c.id in ids or not ids]
    im=Image.new('RGB',(W*len(chs),H*len(yaws)))
    for i,c in enumerate(chs):
        c.build()
        for j,y in enumerate(yaws):
            v=View(W,H,S,yaw=y); draw(v,c,POSE.get(c.id,{'armr':(.12,0,.05),'arml':(-.08,0,-.05)}),(W/2,H-40)); im.paste(v.image(),(i*W,j*H))
        ImageDraw.Draw(im).text((i*W+10,8),c.id,fill=(255,220,120),font=f)
    im.save(out)
if __name__=='__main__': sheet(sys.argv[2:],sys.argv[1],(28,205) if '205' in sys.argv[1] else (28,))
