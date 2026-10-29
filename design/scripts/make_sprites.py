# Builds idle/talk sprite strips from the single base image (design/raw/base-open-raw.jpg).
import math, json, os
from PIL import Image, ImageDraw, ImageFilter
D='/workspace/companion/art-out/design'
base=Image.open(f'{D}/raw/base-open-raw.jpg').convert('RGB')
W,H=base.size
# --- alpha: flood-fill near-white background from the border
mask=Image.new('L',(W,H),0)
px=base.load()
def bgish(p): return min(p)>=236
from collections import deque
seen=bytearray(W*H); q=deque()
for x in range(W):
    for y in (0,H-1): q.append((x,y))
for y in range(H):
    for x in (0,W-1): q.append((x,y))
mp=mask.load()
while q:
    x,y=q.popleft(); i=y*W+x
    if seen[i]: continue
    seen[i]=1
    if not bgish(px[x,y]): continue
    mp[x,y]=255
    for nx,ny in ((x+1,y),(x-1,y),(x,y+1),(x,y-1)):
        if 0<=nx<W and 0<=ny<H and not seen[ny*W+nx]: q.append((nx,ny))
import numpy as np
from scipy import ndimage
arr=np.asarray(base).min(axis=2)>=240
lab,n=ndimage.label(arr)
bgm=np.asarray(mask)>0
eyes=[(298,322,392,392),(478,322,572,388)]
for i,sl in enumerate(ndimage.find_objects(lab),1):
    comp=lab[sl]==i; area=comp.sum()
    if area<150 or bgm[sl][comp].any(): continue
    y0,y1,x0,x1=sl[0].start,sl[0].stop,sl[1].start,sl[1].stop
    if y0>620: continue  # leave hoodie alone
    if any(x0>=ex0-10 and x1<=ex1+10 and y0>=ey0-10 and y1<=ey1+10 for ex0,ey0,ex1,ey1 in eyes): continue
    bgm[sl]|=comp
mask=Image.fromarray((bgm*255).astype('uint8'))
alpha=Image.eval(mask,lambda v:255-v).filter(ImageFilter.MinFilter(5)).filter(ImageFilter.GaussianBlur(1.0))
skin=px[345,405]; lash=(74,44,40)
def blink(img):
    img=img.copy(); d=ImageDraw.Draw(img)
    for (x0,y0,x1,y1) in ((298,322,392,392),(478,322,572,388)):
        d.ellipse((x0,y0,x1,y1),fill=skin)
        cy=y0+(y1-y0)*0.62
        d.arc((x0-4,cy-22,x1+4,cy+14),20,160,fill=lash,width=6)
    return img
def mouth(img,h):
    if h<=0: return img
    img=img.copy(); d=ImageDraw.Draw(img)
    cx,cy=438,456; w=26+h*0.6
    d.ellipse((cx-w,cy-h*0.35,cx+w,cy+h),fill=(150,58,78),outline=(90,40,45),width=3)
    d.chord((cx-w*0.6,cy+h*0.35,cx+w*0.6,cy+h),0,180,fill=(232,120,128))
    return img
FH=512; FW=round(W*FH/H)
def frame(img,dy=0):
    rgba=img.copy(); rgba.putalpha(alpha)
    out=Image.new('RGBA',(W,H+16),(0,0,0,0)); out.paste(rgba,(0,8+int(round(dy))),rgba)
    return out.crop((0,8,W,H+8)).resize((FW,FH),Image.LANCZOS)
idle=[]; N=12
for i in range(N):
    dy=3.5*math.sin(2*math.pi*i/N)
    img=blink(base) if i in (8,) else base
    idle.append(frame(img,dy))
talk_h=[0,14,26,10,20,30,8,18]
talk=[frame(mouth(base,h),1.5*math.sin(2*math.pi*i/8)) for i,h in enumerate(talk_h)]
def strip(fr,path):
    s=Image.new('RGBA',(FW*len(fr),FH)); [s.paste(f,(i*FW,0)) for i,f in enumerate(fr)]; s.save(path)
out=f'{D}/../sprites'; os.makedirs(out,exist_ok=True)
strip(idle,f'{out}/avatar_idle.png'); strip(talk,f'{out}/avatar_talk.png')
json.dump({'frameWidth':FW,'frameHeight':FH,'idle':{'file':'avatar_idle.png','frames':N,'fps':8},'talk':{'file':'avatar_talk.png','frames':len(talk),'fps':10}},open(f'{out}/avatar_sprites.json','w'),indent=2)
# preview gif: 2 idle loops then 3 talk loops, on light bg
g=[]
for f in idle*2+talk*3:
    b=Image.new('RGBA',f.size,(246,240,255,255)); b.alpha_composite(f); g.append(b.convert('RGB').resize((FW//2,FH//2)).convert('P',palette=Image.ADAPTIVE,colors=96))
durs=[125]*(N*2)+[100]*(len(talk)*3)
os.makedirs(f'{D}/previews',exist_ok=True)
g[0].save(f'{D}/previews/avatar.gif',save_all=True,append_images=g[1:],duration=durs,loop=0,optimize=True)
# debug sheet
dbg=Image.new('RGBA',(FW*4,FH),(255,0,255,255))
for i,f in enumerate([idle[0],idle[8],talk[2],talk[5]]): dbg.alpha_composite(f,(i*FW,0))
dbg.save('/tmp/dbg.png')
print(FW,FH)
m=base.copy(); m.putalpha(alpha); m.save(f'{D}/raw/base-matte.png')
