# Builds the launcher icon from the matted base image (face close-up).
from PIL import Image, ImageDraw
D='/workspace/companion/art-out'
m=Image.open(f'{D}/design/raw/base-matte.png').convert('RGBA')
head=m.crop((170,20,700,560))  # horns to chin + a bit of hood, 530x540
def grad(sz,c1,c2):
    g=Image.new('RGBA',(sz,sz)); d=ImageDraw.Draw(g)
    for y in range(sz):
        t=y/(sz-1); d.line([(0,y),(sz,y)],fill=tuple(int(c1[i]+(c2[i]-c1[i])*t) for i in range(3))+(255,))
    return g
C1,C2=(196,170,255),(150,226,206)  # lavender -> mint
# adaptive: 432 canvas, content inside central 288 safe zone (use ~300 so horns may just touch)
fg=Image.new('RGBA',(432,432),(0,0,0,0))
h=head.resize((292,int(292*head.height/head.width)),Image.LANCZOS)
# bottom-fade so the cut at the chin/hood looks intentional
mask=Image.new('L',h.size,255); md=ImageDraw.Draw(mask)
for y in range(h.height-40,h.height): md.line([(0,y),(h.width,y)],fill=int(255*(h.height-y)/40))
a=Image.composite(h.getchannel('A'),Image.new('L',h.size,0),mask); h.putalpha(a)
fg.alpha_composite(h,((432-h.width)//2,(432-h.height)//2+4))
bg=grad(432,C1,C2)
out=f'{D}/icon'; import os; os.makedirs(out,exist_ok=True)
fg.save(f'{out}/ic_launcher_face_fg.png'); bg.convert('RGB').save(f'{out}/ic_launcher_face_bg.png')
# Play store 512: full-bleed square
play=grad(512,C1,C2); hh=head.resize((440,int(400*head.height/head.width)),Image.LANCZOS)
play.alpha_composite(hh,((512-hh.width)//2,512-hh.height))
play.convert('RGB').save(f'{out}/ic_launcher_play_512.png')
# round-mask preview
comp=bg.copy(); comp.alpha_composite(fg)
r=Image.new('L',(432,432),0); ImageDraw.Draw(r).ellipse((36,36,396,396),fill=255)  # 360 visible area approx
prev=Image.new('RGBA',(432,432),(255,255,255,255)); prev.paste(comp,(0,0),r)
prev.save(f'{out}/adaptive-preview.png')
sheet=Image.new('RGB',(432+512+48+96+60,512),'white')
sheet.paste(prev.convert('RGB'),(0,40)); sheet.paste(Image.open(f'{out}/ic_launcher_play_512.png'),(452,0))
sm=prev.convert('RGB'); sheet.paste(sm.resize((96,96)),(984,100)); sheet.paste(sm.resize((48,48)),(1100,124))
sheet.save('/tmp/iconsheet.png')
