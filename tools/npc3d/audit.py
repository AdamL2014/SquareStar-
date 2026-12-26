import json,glob,os,re,collections
A='/tmp/rpnew/assets/'
def rd(p):
    try: return json.load(open(p))
    except FileNotFoundError: return None
def models(n,out):
    if isinstance(n,dict):
        if n.get('type','').endswith('model') and isinstance(n.get('model'),str): out.append(n['model'])
        for v in n.values(): models(v,out)
    elif isinstance(n,list): [models(v,out) for v in n]
    return out
def path(r,k,ext):
    ns,p=r.split(':') if ':' in r else('minecraft',r); return f'{A}{ns}/{k}/{p}{ext}'
def resolve(m,seen=()):
    j=rd(path(m,'models','.json'))
    if j is None: return None
    t={};el=j.get('elements');disp=dict(j.get('display',{}));par=j.get('parent')
    if par and par.startswith(('squarestar:',)) or (par and rd(path(par,'models','.json'))):
        q=resolve(par)
        if q: t.update(q['t']); el=el or q['el']; disp={**q['disp'],**disp}; par=q['par'] or par
    for k,v in j.get('textures',{}).items(): t[k]=v if isinstance(v,str) else v.get('sprite')
    return dict(t=t,el=el,disp=disp,par=par)
if __name__=='__main__':
    grp=collections.defaultdict(list)
    for f in sorted(glob.glob(A+'squarestar/items/**/*.json',recursive=True)+glob.glob(A+'minecraft/items/*.json')):
        n=os.path.relpath(f,A)[:-5].replace('/items/',':'); ms=models(json.load(open(f)),[])
        for m in ms:
            r=resolve(m)
            if r is None:
                if m.startswith('squarestar'): grp['MISSING MODEL'].append((n,m))
                continue
            tx=[v for v in r['t'].values() if v and not v.startswith('#')]
            for v in tx:
                if v.startswith('squarestar:') and not os.path.exists(path(v,'textures','.png')): grp['MISSING TEX'].append((n,v))
            kinds={ 'item' if v.split(':')[-1].startswith('item/') else 'block' if v.split(':')[-1].startswith('block/') else 'other:'+v.split(':')[-1].split('/')[0] for v in tx}
            if len(kinds)>1: grp['MIX ATLAS'].append((n,kinds))
            if any(k.startswith('other') for k in kinds): grp['OTHER ATLAS'].append((n,kinds))
            if not r['el']: grp['FLAT '+str(r['par'])].append(n)
            else: grp['3D'].append((n,len(r['el']),'gui' in r['disp'],'firstperson_righthand' in r['disp']))
    for k,v in grp.items(): print('\n##',k,len(v)); print(v if k!='3D' else [x for x in v if not x[0].split(':')[1].startswith(('npc3d','mob_'))])
