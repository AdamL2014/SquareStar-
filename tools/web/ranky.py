"""Odznaky ranků (20 px vysoké, ve hře 10): štítek s ikonou, čisté písmo, úrovně II a III. -> resource pack + web/src/js/ranks.js
Spuštění: python3 tools/web/ranky.py"""
import base64,io,json,os,re
from PIL import Image
P='/tmp/rpnew/assets/squarestar'; ROOT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../')
G={}
def g(k,s): G[k]=s.split('/')
g('A','.####./##..##/##..##/##..##/######/######/##..##/##..##/##..##'); g('B','#####./##..##/##..##/#####./#####./##..##/##..##/##..##/#####.'); g('C','.####./##..##/##..../##..../##..../##..../##..../##..##/.####.')
g('D','#####./##..##/##..##/##..##/##..##/##..##/##..##/##..##/#####.'); g('E','######/##..../##..../#####./#####./##..../##..../##..../######'); g('F','######/##..../##..../#####./#####./##..../##..../##..../##....')
g('G','.####./##..##/##..../##..../##.###/##.###/##..##/##..##/.####.'); g('H','##..##/##..##/##..##/######/######/##..##/##..##/##..##/##..##'); g('I','##/##/##/##/##/##/##/##/##')
g('K','##..##/##..##/##.##./####../####../####../##.##./##..##/##..##'); g('L','##.../##.../##.../##.../##.../##.../##.../##.../#####'); g('M','##...##/###.###/#######/#######/##.#.##/##...##/##...##/##...##/##...##')
g('N','##..##/###.##/###.##/######/######/##.###/##.###/##..##/##..##'); g('O','.####./##..##/##..##/##..##/##..##/##..##/##..##/##..##/.####.'); g('P','#####./##..##/##..##/##..##/#####./#####./##..../##..../##....')
g('R','#####./##..##/##..##/##..##/#####./####../##.##./##..##/##..##'); g('S','.####./##..##/##..../###.../.####./...###/....##/##..##/.####.'); g('T','######/######/..##../..##../..##../..##../..##../..##../..##..')
g('U','##..##/##..##/##..##/##..##/##..##/##..##/##..##/##..##/.####.'); g('V','##..##/##..##/##..##/##..##/##..##/##..##/##..##/.####./..##..'); g('W','##...##/##...##/##...##/##...##/##.#.##/#######/#######/###.###/##...##')
g('Y','##..##/##..##/##..##/.####./.####./..##../..##../..##../..##..'); g('-','..../..../..../..../####/####/..../..../....'); g('Á','..###./.##.../.####./##..##/##..##/######/##..##/##..##/##..##'); g('Č','.#..#./..##../.####./##..##/##..../##..../##..../##..##/.####.')
hx=lambda h:tuple(int(h[i:i+2],16) for i in(1,3,5))
mix=lambda a,b,t:tuple(round(x*(1-t)+y*t) for x,y in zip(a,b))
W_,K=(255,255,255),(20,12,16)
PAL={'w':'#ffffff','l':'#cfd6e4','k':'#1a1218','y':'#ffd84a','o':'#f0991c','n':'#b5650f','r':'#ff4a3d','R':'#b01822','g':'#6dea5a','G':'#1f8a36','b':'#59c8ff','B':'#1f62c9','p':'#ff7ac0','P':'#b52a86','v':'#c08aff','V':'#6a31c0','s':'#e2a47c','S':'#a8694a','h':'#5a3522','t':'#25e0d8'}
# ikony 14×14
IC=dict(
crown=['......yy......','......yy......','.y....yy....y.','.yy..yyyy..yy.','.yyy.yyyy.yyy.','.yyyyyyyyyyyy.','.yyyyyyyyyyyy.','.yywyyyyyywyy.','.oyyyyrryyyyo.','.obyyyrryyybo.','.oooooooooooo.','..............','.nnnnnnnnnnnn.','.nnnnnnnnnnnn.'],
crown2=['......ww......','......ww......','.w....ww....w.','.ww..wwww..ww.','.www.wwww.www.','.wwwwwwwwwwww.','.wwwwwwwwwwww.','.wwwwwwwwwwww.','.lwwwwbbwwwwl.','.lbwwwbbwwwbl.','.llllllllllll.','..............','.llllllllllll.','.llllllllllll.'],
shieldstar=['.wwwwwwwwwwww.','.wrrrrrrrrrrw.','.wrrrryyrrrrw.','.wrrrryyrrrrw.','.wryyyyyyyyrw.','.wrryyyyyyrrw.','.wrryyyyyyrrw.','.wrryyrryyrrw.','.wrryrrrryrrw.','..wrrrrrrrrw..','..wRrrrrrrRw..','...wRRRRRRw...','....wwRRww....','......ww......'],
shieldok=['.wwwwwwwwwwww.','.wBBBBBBBBBBw.','.wBBBBBBBBBBw.','.wBBBBBBBByyw.','.wBBBBBBByyyw.','.wByBBBByyyBw.','.wyyyBByyyBBw.','.wByyyyyyBBBw.','.wBByyyyBBBBw.','..wBByyBBBBw..','..wBBBBBBBBw..','...wBBBBBBw...','....wwBBww....','......ww......'],
heart=['..............','..rrr....rrr..','.rrrrr..rrrrr.','.rwwrrrrrrrrr.','.rwrrrwwrrrrr.','.rrrrrwwrrrrr.','.rrrwwwwwwrrr.','.rrrwwwwwwrrr.','..rrrrwwrrrr..','...rrrwwrrr...','....rrrrrr....','.....RrrR.....','......RR......','..............'],
hammer=['..............','...llllllll...','..lwwwwwwwwl..','..lwwwwwwwwll.','..lllllllllll.','..llllllllll..','.....noon.....','.....noon.....','.....noon.....','.....noon.....','.....noon.....','.....noon.....','.....nnnn.....','..............'],
code=['..............','........ww....','........ww....','...gg..ww.gg..','..gg...ww..gg.','.gg....ww...gg','gg....ww.....g','gg....ww.....g','.gg...ww....gg','..gg.ww....gg.','...ggww...gg..','....ww........','....ww........','..............'],
play=['..............','..............','.wwwwwwwwwwww.','wwwwwwwwwwwwww','wwwwrrwwwwwwww','wwwwrrrrwwwwww','wwwwrrrrrrwwww','wwwwrrrrrrwwww','wwwwrrrrwwwwww','wwwwrrwwwwwwww','wwwwwwwwwwwwww','.wwwwwwwwwwww.','..............','..............'],
cam=['..............','....rr........','..............','.wwwwwwwww....','.wwwwwwwww..w.','.wwbbbwwww.ww.','.wwbkbwwwwwww.','.wwbbbwwwwwww.','.wwwwwwwww.ww.','.wwwwwwwww..w.','.lllllllll....','....l.l.......','...l...l......','..............'],
chat=['..............','.wwwwwwwwwwww.','.wwwwwwwwwwww.','.wwVVwwwVVwww.','.wwVVwwwVVwww.','.wwVVwwwVVwww.','.wwVVwwwVVwww.','.wwwwwwwwwwww.','.wwwwwwwwwww..','.wwwwwwwwww...','....www.......','....ww........','....w.........','..............'],
kay=['..............','..ggg...ggg...','..ggg..gggg...','..ggg.gggg....','..ggggggg.....','..gggggg......','..ggggg.......','..gggggg......','..ggggggg.....','..ggg.gggg....','..ggg..gggg...','..ggg...ggg...','..............','..............'],
note=['.......tww....','.......twwr...','.......twwwr..','.......twwwww.','.......twwrww.','.......tww.rr.','.......twwr...','...ttttwwwr...','..twwwwwwwr...','.twwwrrwwwr...','.twwr.twwr....','.twwwwwwwr....','..twwwwrr.....','....rrr.......'],
photo=['..............','..wwwwwwwwww..','.wwwwwwwwwwww.','.ww......wwww.','.ww......wwww.','.ww..ww....ww.','.ww.wwww...ww.','.ww.wwww...ww.','.ww..ww....ww.','.ww........ww.','.ww........ww.','.wwwwwwwwwwww.','..wwwwwwwwww..','..............'],
photoh=['..............','..wwwwwwwwww..','.wwwwwwwwwwww.','.ww........ww.','.ww.rr..rr.ww.','.wwrrrrrrrrww.','.wwrrrrrrrrww.','.ww.rrrrrr.ww.','.ww..rrrr..ww.','.ww...rr...ww.','.ww........ww.','.wwwwwwwwwwww.','..wwwwwwwwww..','..............'],
phone=['..............','...wwwwwwww...','..wwwwwwwwww..','.wwwGGwwwwwww.','.wwGGGwwwwwww.','.wwGGwwwwwwww.','.wwGGGwwwwwww.','.wwwGGGwwGwww.','.wwwwGGGGGGww.','.wwwwwGGGGwww.','..wwwwwwwwww..','.wwwwwwwwww...','.www..........','..............'],
drift=['..............','.ww......vv...','.wwww....vvv..','.wbwww...vvvv.','.wbbwwww..vvvv','.wbbbbwww..vvv','.wbbbbbbww..vv','.wbbbbbbww..vv','.wbbbbwww..vvv','.wbbwwww..vvvv','.wbwww...vvvv.','.wwww....vvv..','.ww......vv...','..............'],
star=['......yy......','......yy......','.....yyyy.....','.....ywyy.....','yyyyyywyyyyyyy','yyyywwwyyyyyyo','.yyyyyyyyyyyo.','..yyyyyyyyyo..','...yyyyyyyo...','...yyyyyyyo...','..yyyyooyyyo..','..yyyo..oyyo..','.yyo......oyo.','.yo........oo.'],
gem=['..............','...wbbbbbbb...','..wwbbbbbbBb..','.wwbbbbbbbBBb.','wwwwwwbbbBBBBB','.bbbwbbbbbBBB.','.bbbbwbbbbBBB.','..bbbwbbbBBB..','...bbbwbbBB...','....bbwbBB....','.....bbBB.....','......bB......','..............','..............'],
emer=['..............','.....wggg.....','....wwgggg....','...wwggggGG...','...wgggggGG...','...wggwggGG...','...wggwggGG...','...gggwggGG...','...ggggggGG...','...ggggggGG...','....ggggGG....','.....gGGG.....','..............','..............'],
link=['..............','..............','..............','..yyyyy.......','.yy...yywwww..','.y.....ww..ww.','.y...wwyy...w.','.y...w..y...w.','.yy..w.yy...w.','..yyyyyw....w.','.....ww...ww..','......wwwww...','..............','..............'],
head=['..............','..hhhhhhhhhh..','..hhhhhhhhhh..','..hhhhhhhhhh..','..hssssssssh..','..ssssssssss..','..swBssssBws..','..swBssssBws..','..ssssSSssss..','..sshhhhhhss..','..sshSSSShss..','..sshhhhhhss..','..............','..............'])
IC['headf']=['..............','..oooooooooo..','.oooooooooooo.','.oooooooooooo.','.ooosssssooos.'.replace('s.','o.'),'.oosssssssooo.','.ooswgssgwsoo.','.ooswgssgwsoo.','.oossssssssoo.','.oosssrrsssoo.','.ooossssssooo.','.ooo......ooo.','..oo......oo..','..............']
R=dict(owner=('OWNER','#e8402c','#8a1414','crown'),coowner=('CO-OWNER','#e88a1c','#8f3f0c','crown2'),admin=('ADMIN','#e02f4e','#7c1230','shieldstar'),moderator=('MODERATOR','#e2a51e','#8a5206','shieldok'),helper=('HELPER','#3fb84a','#14612c','heart'),builder=('BUILDER','#ee7c22','#8a350c','hammer'),developer=('DEVELOPER','#1f9f74','#0a4a3c','code'),
 youtuber=('YOUTUBER','#ea2a2a','#8a0f1c','play'),streamer=('STREAMER','#b13ae0','#541a80','cam'),twitch=('TWITCH','#8b55f0','#432094','chat'),kick=('KICK','#2c7a2a','#10300f','kay'),tiktoker=('TIKTOKER','#38323f','#141118','note'),instagram=('INSTAGRAMER','#e8407e','#7a2ab0','photo'),instagramerka=('INSTAGRAMERKA','#ff79b4','#b83280','photoh'),whatsapper=('WHATSAPPER','#25b45a','#0c6034','phone'),
 vidrifter=('VIDRIFTER','#2a86e8','#4a22a8','drift'),legenda=('LEGENDA','#d8409c','#6a1a66','star'),mvp=('MVP','#2ba6d8','#124a88','gem'),vip=('VIP','#2fae5a','#0f5a38','emer'),partner=('PARTNER','#c9962a','#6d440c','link'),hrac=('HRÁČ','#8a8f9c','#4a4e5a','head'))
FEM=dict(owner='OWNERKA',coowner='CO-OWNERKA',admin='ADMINKA',moderator='MODERÁTORKA',helper='HELPERKA',builder='BUILDERKA',developer='DEVELOPERKA',youtuber='YOUTUBERKA',streamer='STREAMERKA',twitch='TWITCHERKA',kick='KICKERKA',tiktoker='TIKTOKERKA',whatsapper='WHATSAPPERKA',vidrifter='VIDRIFTERKA',partner='PARTNERKA',hrac='HRÁČKA')
ORD='owner admin moderator helper builder youtuber streamer vidrifter legenda mvp vip hrac tiktoker developer partner kick twitch instagram instagramerka whatsapper coowner'.split()   # pořadí enumu Ranks.Rank
def badge(name,a,b,ic):
    a,b=hx(a),hx(b); gl=[G[c] for c in name]; tw=sum(len(x[0]) for x in gl)+len(gl)-1; w=20+5+tw+8; im=Image.new('RGBA',(w,20)); px=im.load()
    # štítek za ikonou (y 3–17), pravý konec zkosený
    for y in range(3,18):
        cut=min(y-3,17-y,0) if False else max(0,2-min(y-3,17-y))
        for x in range(10,w-cut):
            edge=y in(3,17) or x>=w-cut-1 or (cut and x>=w-cut-1)
            if edge: c=K
            else:
                t=(y-4)/12; c=mix(a,b,t*.85); 
                if y==4: c=mix(a,W_,.55)
                elif y==16: c=mix(b,K,.45)
                elif y<=9: c=mix(c,W_,.07)
            px[x,y]=c+(255,)
    # čtverec s ikonou přes celou výšku
    for y in range(20):
        for x in range(20):
            if (x in(0,19) and y in(0,19)): continue
            e=x in(0,19) or y in(0,19)
            c=K if e else mix(a,W_,.5) if y==1 or x==1 else mix(b,K,.4) if y==18 or x==18 else mix(mix(b,K,.12),a,.22*(1-y/19))
            px[x,y]=c+(255,)
    I=IC[ic]; assert len(I)==14 and all(len(r)==14 for r in I),(ic,[len(r) for r in I])
    for y,r in enumerate(I):
        for x,ch in enumerate(r):
            if ch!='.' and y<13 and px[x+3,y+4][:3]!=0 and (I[y+1][x]=='.'): px[x+3,y+4]=mix(b,K,.7)+(255,)
    for y,r in enumerate(I):
        for x,ch in enumerate(r):
            if ch!='.': px[x+3,y+3]=hx(PAL[ch])+(255,)
    x=25; sh=mix(b,K,.6)+(255,)
    for q in gl:
        for y,r in enumerate(q):
            for i,ch in enumerate(r):
                if ch=='#':
                    if px[x+i,y+7][:3] not in(W_,): px[x+i,y+7]=sh
        for y,r in enumerate(q):
            for i,ch in enumerate(r):
                if ch=='#': px[x+i,y+6]=(W_ if y<6 else mix(W_,a,.16))+(255,)
        x+=len(q[0])+1
    return im
def tier(n):
    a,b,l=((214,222,236),(120,132,156),(255,255,255)) if n==2 else ((255,206,64),(196,112,16),(255,244,190)); w=9+n*3+(n-1); w=6+n*2+(n-1)*2+4; im=Image.new('RGBA',(w,20)); px=im.load()
    for y in range(3,18):
        cut=max(0,2-min(y-3,17-y))
        for x in range(cut,w-cut):
            e=y in(3,17) or x in(cut,w-cut-1); px[x,y]=(K if e else l if y==4 else mix(a,b,(y-4)/12))+(255,)
    for k in range(n):
        for y in range(6,15):
            for i in(0,1): px[5+k*4+i,y]=(58,30,12,255) if n==3 else (34,38,54,255)
    return im
out={}
for k,v in R.items(): im=badge(*v); im.save(f'{P}/textures/font/rank_{k}.png'); im.save(f'/tmp/rkout/{k}.png'); out[k]=im
for k,n in FEM.items(): im=badge(n,*R[k][1:3],'headf' if k=='hrac' else R[k][3]); im.save(f'{P}/textures/font/rank_{k}_f.png'); out[k+'_f']=im
for n in(2,3): im=tier(n); im.save(f'{P}/textures/font/rank_tier{n}.png'); out[f'tier{n}']=im
fj=f'{P}/font/ranks.json'; j=json.load(open(fj)); j['providers']=[q for q in j['providers'] if 'rank_tier' not in q.get('file','') and not q.get('file','').endswith('_f.png')]
used={c for q in j['providers'] for s in q.get('chars',[]) for c in s}; assert not {'\ue0f2','\ue0f3',*(chr(0xe3a0+i) for i in range(len(ORD)))}&used
assert all(any(q.get('file','').endswith(f'rank_{k}.png') and q.get('chars')==[chr(0xe000+i)] for q in j['providers']) for i,k in enumerate(ORD)),'pořadí ranků nesedí'
for k in FEM: j['providers'].append(dict(type='bitmap',file=f'squarestar:font/rank_{k}_f.png',ascent=8,height=10,chars=[chr(0xe3a0+ORD.index(k))]))
for n in(2,3): j['providers'].append(dict(type='bitmap',file=f'squarestar:font/rank_tier{n}.png',ascent=8,height=10,chars=[chr(0xe0f0+n)]))
json.dump(j,open(fj,'w'))
def uri(im): b=io.BytesIO(); im.save(b,'PNG',optimize=True); return 'data:image/png;base64,'+base64.b64encode(b.getvalue()).decode()
f=ROOT+'web/src/js/ranks.js'; s=open(f).read(); i=s.index('export const RANK_IMG = {'); e=s.index('};',i)+2; open(f,'w').write(s[:i]+'export const RANK_IMG = '+json.dumps({k:uri(v) for k,v in out.items()})+';'+s[e:])
S=Image.new('RGB',(1570,11*50+10),(60,60,70))
for i,(k,im) in enumerate(list(out.items())): m=im.resize((im.width*2,40),0); S.paste(m,(10+390*(i//11),5+50*(i%11)),m); S.paste(im,(300+390*(i//11),15+50*(i%11)),im)
S.save('/tmp/rk.png')
