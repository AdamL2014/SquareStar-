from PIL import Image,ImageDraw,ImageFont
F=lambda s:ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',s)
N=[('lod','Havarovaná loď'),('observator','Hvězdná observatoř'),('mlyn','Strojový mlýn'),('strom','Strom světů'),('leviatan','Kostra leviatana'),('ledova','Ledová pevnost'),('kopule','Potopená kopule'),('houby','Houbová vesnička'),('krater','Laboratoř v kráteru'),('kolos','Kamenný kolos')]
W,H=900,760; im=Image.new('RGB',(2*W+30,5*(H+10)+10),(18,20,34)); 
for i,(f,t) in enumerate(N):
    p=Image.open(f'{f}.png').convert('RGB'); d=ImageDraw.Draw(p); d.ellipse((18,18,98,98),fill=(255,150,40)); d.text((58,58),str(i+1),font=F(44),fill='white',anchor='mm'); d.text((114,58),t,font=F(40),fill='white',anchor='lm',stroke_width=4,stroke_fill=(20,24,40)); im.paste(p,(10+(i%2)*(W+10),10+(i//2)*(H+10)))
im.resize((im.width*3//4,im.height*3//4),Image.LANCZOS).save('/home/claude/10-struktur.png'); print(im.size)
