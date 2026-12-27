# libovolný pohled: python3 eye.py x y z yaw pitch(dolů -) fov out
import sys,re
src=open('/tmp/str/pov.py').read(); src=src[:src.index("for y,o in((0")]
src=src.replace("def view(yaw,out,pitch=3,fov=80):","def view(yaw,out,pitch=3,fov=80,eye=(.5,101.62,.5)):").replace("eye=np.array([.5,101.62,.5]);","eye=np.array(eye);")
exec(src)
from PIL import Image
V=[tuple(map(float,a.split(','))) for a in sys.argv[2:]]; W0,H0=W,H
ims=[]
for i,(x,y,z,yw,pt,fv) in enumerate(V): view(yw+.01,f'/tmp/maps/e{i}.png',pt,fv,(x,y,z)); ims.append(Image.open(f'/tmp/maps/e{i}.png'))
o=Image.new('RGB',(2*W0,((len(ims)+1)//2)*H0)); [o.paste(m,(i%2*W0,i//2*H0)) for i,m in enumerate(ims)]; o.save(sys.argv[1])
