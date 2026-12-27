"""nebe s mraky za stupni vítězů -> web/src/img/sky.webp (spuštění: python3 tools/web/nebe.py)"""
import numpy as np, os
from PIL import Image
W,H=1920,1000; rng=np.random.default_rng(11); N=512; P=rng.random((N,N)).astype(np.float32)
def noise(x,y):
    xi=np.floor(x).astype(int); yi=np.floor(y).astype(int); fx=x-xi; fy=y-yi; fx=fx*fx*fx*(fx*(fx*6-15)+10); fy=fy*fy*fy*(fy*(fy*6-15)+10); g=lambda a,b:P[b%N,a%N]
    return (g(xi,yi)*(1-fx)+g(xi+1,yi)*fx)*(1-fy)+(g(xi,yi+1)*(1-fx)+g(xi+1,yi+1)*fx)*fy
def fbm(x,y,o=7):
    v=0; a=.5
    for i in range(o): v=v+a*noise(x+i*37.1,y+i*17.7); x,y=(x*1.6+y*1.2)*1.02,(-x*1.2+y*1.6)*1.02; a*=.5
    return v
Y,X=np.mgrid[0:H,0:W].astype(np.float32); f=1.05; sx=(X-W/2)/(H/2)/f; sy=-(Y-H/2)/(H/2)/f; p=np.radians(27)
dy=sy*np.cos(p)+np.sin(p); dz=np.cos(p)-sy*np.sin(p); L=np.sqrt(sx**2+dy**2+dz**2); el=dy/L; e=np.maximum(dy,.02)+.16
u=sx/e*1.9; v=dz/e*1.9
def dens(u,v): w=fbm(u*.55+9,v*.55+4,4); return fbm(u+w*1.1,v*1.25+w*.7)
d=dens(u,v); d2=dens(u-.16,v-.05)                               # posun ke slunci (vlevo) = nasvícení okrajů
sm=lambda a,b,x:(lambda t:t*t*(3-2*t))(np.clip((x-a)/(b-a),0,1))
c=sm(.50,.70,d+.03); lit=np.clip(.62+(d-d2)*3.6,0,1); thick=sm(.55,.82,d)
col=lambda h:np.array([int(h[i:i+2],16) for i in(1,3,5)],np.float32)/255
E=np.clip(el,0,1)[...,None]; mix=lambda a,b,t:a*(1-t)+b*t
sky=mix(col('#dccfd2'),col('#8fa8cc'),sm(.0,.28,E)); sky=mix(sky,col('#5079b0'),sm(.2,.55,E)); sky=mix(sky,col('#34588f'),sm(.5,.95,E))
warm=np.exp(-(((sx+1.5)/1.1)**2+((sy+.55)/.8)**2))[...,None]; sky=mix(sky,col('#f6ddd0'),warm*.75)
cl=mix(col('#8d8ea6'),col('#fbeee6'),lit[...,None]); cl=mix(cl,col('#a59cab'),(thick*(1-lit)*.7)[...,None]); fade=sm(.02,.22,el)[...,None]
o=mix(sky,mix(sky,cl,.93),c[...,None]*fade); o=np.clip(o+rng.normal(0,.004,o.shape),0,1)
im=Image.fromarray((o*255).astype(np.uint8)); out=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../web/src/img/sky.webp'); im.save(out,quality=78,method=6); im.save('/tmp/sky/sky.png'); print(os.path.getsize(out))
