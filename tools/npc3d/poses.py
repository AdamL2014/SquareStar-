"""náhled póz: poses.py out.png id,id t t t … (řádek = postava, sloupec = tick; g:50 = pozdrav); yaw přes env YAW"""
import sys,os,json,subprocess; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from lib import *
from multiprocessing import Pool
L=1.6
def qm(x,y,z,w): return np.array([[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],[2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],[2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]])
def cell(a):
    id,P,W,H,S,yaw=a; v=View(W,H,S,yaw=yaw,SS=2)
    for g,q in P.items(): v.model(id,g,qm(*q[3:]),np.array(q[:3])+[0,L,0],(W/2,H-42*S/6.6))
    for g in('ped',) if id=='beggar' else('ped','ring'): v.model(id,g,np.eye(3),np.zeros(3),(W/2,H-42*S/6.6))
    return v.image()
def dump(ids,ts): return json.loads(subprocess.check_output(['bash','/tmp/posedump.sh',','.join(ids)]+ts))
if __name__=='__main__':
    out=sys.argv[1]; ids=sys.argv[2].split(','); ts=sys.argv[3:]; D=dump(ids,ts); S=float(os.environ.get('S','5')); W,H=int(46*S),int(52*S); yaw=float(os.environ.get('YAW','24'))
    with Pool(2) as P: fr=P.map(cell,[(i,D[i][t],W,H,S,yaw) for i in ids for t in ts])
    im=Image.new('RGB',(W*len(ts),H*len(ids))); [im.paste(f,((k%len(ts))*W,(k//len(ts))*H)) for k,f in enumerate(fr)]; im.save(out)
