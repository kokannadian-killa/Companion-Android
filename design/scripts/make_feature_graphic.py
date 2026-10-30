# NOTE: the feature graphic is now built by make_store_assets.py (repo-relative); this older script needs the
# out-of-repo base-matte.png and is kept only for history.
# Play Store feature graphic (1024x500) and a theme/splash preview, from the avatar matte.
# No text on the feature graphic: the store name isn't final, and Play overlays its own title.
import math
from PIL import Image, ImageDraw, ImageFilter
D='/workspace/companion/art-out/design'
OUT='/workspace/companion/wt-theme/design'
matte=Image.open(f'{D}/raw/base-matte.png').convert('RGBA')  # 864x1152, upper body
W,H=1024,500
def grad(w,h,c0,c1,diag=True):
    g=Image.new('RGB',(w,h)); px=g.load()
    for y in range(h):
        for x in range(w):
            t=(x/w*0.7+y/h*0.3) if diag else y/h
            px[x,y]=tuple(int(c0[i]+(c1[i]-c0[i])*t) for i in range(3))
    return g
bg=grad(W,H,(196,170,255),(150,226,206)).convert('RGBA')
d=ImageDraw.Draw(bg)
# soft rings and dots motif on the left
for (x,y,r,a) in [(170,250,190,40),(170,250,130,55),(900,90,70,45)]:
    ring=Image.new('RGBA',(W,H),(0,0,0,0)); ImageDraw.Draw(ring).ellipse((x-r,y-r,x+r,y+r),outline=(255,255,255,a),width=10); bg.alpha_composite(ring)
def star(dr,x,y,r,col):
    dr.polygon([(x,y-r),(x+r*.28,y-r*.28),(x+r,y),(x+r*.28,y+r*.28),(x,y+r),(x-r*.28,y+r*.28),(x-r,y),(x-r*.28,y-r*.28)],fill=col)
for (x,y,r,c) in [(330,110,22,(255,214,120)),(250,390,16,(255,170,165)),(420,300,12,(255,255,255)),(120,120,14,(255,255,255)),(960,420,18,(255,214,120)),(560,70,10,(255,255,255))]:
    star(d,x,y,r,c+(255,))
# thought dots (her "thinking" motif)
for (x,y,r) in [(470,215,12),(505,170,17),(555,115,24)]:
    d.ellipse((x-r,y-r,x+r,y+r),fill=(255,255,255,235),outline=(120,90,200,255),width=4)
# character: scale so head+shoulders fill the right side, bottom-flush
fig=matte.crop((40,0,824,1000))
s=560/fig.height; fig=fig.resize((int(fig.width*s),560),Image.LANCZOS)
sh=Image.new('RGBA',bg.size,(0,0,0,0)); a=fig.split()[3].point(lambda v:int(v*0.25)); blk=Image.new('RGBA',fig.size,(60,30,110,255)); blk.putalpha(a)
sh.paste(blk,(620-fig.width//2+10,H-fig.height+50+10),blk); bg.alpha_composite(sh.filter(ImageFilter.GaussianBlur(10)))
bg.alpha_composite(fig,(620-fig.width//2+130,H-fig.height+60))
bg.convert('RGB').save(f'{OUT}/play_feature_graphic_1024x500.png',optimize=True)
print('feature', bg.size)
