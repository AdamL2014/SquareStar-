import sys; sys.path.insert(0,'/tmp/str'); import maps,glob,vox
L=[f.split('/')[-1][:-4] for f in sorted(glob.glob('/tmp/maps/ST_*.txt'))] if len(sys.argv)<2 else sys.argv[1:]
maps.sheet([dict(n=n,W=700,H=560,yaw=28,pitch=32) for n in L],'/tmp/maps/st.png',cols=3)
