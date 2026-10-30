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

# ---------------- M2 states: THINKING and CELEBRATE (same base, same matte) ----------------
import random
S=FW/W  # base->frame scale
def happy_eyes(img):
    img=img.copy(); d=ImageDraw.Draw(img)
    for (x0,y0,x1,y1) in eyes:
        d.ellipse((x0,y0,x1,y1),fill=skin)
        cy=y0+(y1-y0)*0.70
        d.arc((x0+2,cy-30,x1-2,cy+26),200,340,fill=lash,width=8)
    return img
def look_up(img):
    # shift irises up a little inside each eye: copy eye region and paste offset, clipped to eye ellipse
    img=img.copy()
    for (x0,y0,x1,y1) in eyes:
        reg=img.crop((x0,y0,x1,y1)); sh=Image.new('RGB',reg.size,skin); sh.paste(reg.crop((0,8,reg.width,reg.height)),(6,0))
        sh.paste(reg.crop((0,reg.height-8,reg.width,reg.height)),(6,reg.height-8))
        m=Image.new('L',reg.size,0); ImageDraw.Draw(m).ellipse((4,4,reg.width-4,reg.height-4),fill=255)
        img.paste(sh,(x0,y0),m)
    return img
PAD=40
def frame2(img,dy=0,rot=0,overlay=None):
    rgba=img.copy(); rgba.putalpha(alpha)
    ext=Image.new('RGBA',(W,H+2*PAD),(0,0,0,0)); ext.paste(rgba,(0,PAD))
    bottom=rgba.crop((0,H-2,W,H)).resize((W,PAD+2)); ext.paste(bottom,(0,H+PAD-2))  # stretch hoodie below edge
    if rot: ext=ext.rotate(rot,resample=Image.BICUBIC,center=(W/2,H+PAD))
    out=Image.new('RGBA',ext.size,(0,0,0,0)); out.paste(ext,(0,int(round(dy))),ext)
    out=out.crop((0,PAD,W,H+PAD))
    if overlay: overlay(out)
    return out.resize((FW,FH),Image.LANCZOS)
def dots(n):
    def f(im):
        d=ImageDraw.Draw(im)
        pts=[(655,215,13),(718,150,19),(795,70,27)]
        for (x,y,r) in pts[:n]:
            d.ellipse((x-r,y-r,x+r,y+r),fill=(255,255,255,255),outline=(150,120,220,255),width=6)
    return f
think=[]; TN=12
lu=look_up(base)
for i in range(TN):
    rot=1.6*math.sin(2*math.pi*i/TN)
    n=min(3,i//3+1) if i<9 else 3
    img=blink(base) if i==10 else lu
    think.append(frame2(img,1.5*math.sin(2*math.pi*i/TN),rot,dots(n)))
SPARK=[(150,150,(255,200,90)),(730,250,(255,150,140)),(110,520,(130,220,190)),(780,560,(255,200,90)),(640,90,(180,150,255)),(220,40,(130,220,190))]
def sparkles(t):
    def f(im):
        d=ImageDraw.Draw(im)
        for k,(x,y,c) in enumerate(SPARK):
            s=abs(math.sin(math.pi*(t+k/len(SPARK))))
            r=8+30*s
            if r<12: continue
            col=c+(255,)
            d.polygon([(x,y-r),(x+r*0.28,y-r*0.28),(x+r,y),(x+r*0.28,y+r*0.28),(x,y+r),(x-r*0.28,y+r*0.28),(x-r,y),(x-r*0.28,y-r*0.28)],fill=col,outline=(255,255,255,255))
    return f
cel=[]; CN=10
he=happy_eyes(base)
for i in range(CN):
    t=i/CN
    dy=-26*abs(math.sin(math.pi*2*t))
    img=mouth(he,22 if dy<-8 else 14)
    cel.append(frame2(img,dy,2.0*math.sin(2*math.pi*t),sparkles(t)))
strip(think,f'{out}/avatar_think.png'); strip(cel,f'{out}/avatar_celebrate.png')
meta=json.load(open(f'{out}/avatar_sprites.json'))
meta['think']={'file':'avatar_think.png','frames':TN,'fps':6}
meta['celebrate']={'file':'avatar_celebrate.png','frames':CN,'fps':12}
json.dump(meta,open(f'{out}/avatar_sprites.json','w'),indent=2)
g=[]
for f in think*2+cel*3:
    b=Image.new('RGBA',f.size,(246,240,255,255)); b.alpha_composite(f); g.append(b.convert('RGB').resize((FW//2,FH//2)).convert('P',palette=Image.ADAPTIVE,colors=96))
g[0].save(f'{D}/previews/avatar-states.gif',save_all=True,append_images=g[1:],duration=[166]*(TN*2)+[83]*(CN*3),loop=0,optimize=True)
dbg=Image.new('RGBA',(FW*4,FH),(255,0,255,255))
for i,f in enumerate([think[1],think[8],cel[0],cel[2]]): dbg.alpha_composite(f,(i*FW,0))
dbg.save('/tmp/dbg2.png')

# ---------------- M3 states: CONCERNED, SLEEPY, WAVE ----------------
from PIL import ImageFont
SKIN_M=(255,222,197)
def worried_mouth(img):
    img=img.copy(); d=ImageDraw.Draw(img)
    d.ellipse((396,440,480,472),fill=SKIN_M)
    d.arc((414,452,462,482),205,335,fill=(110,50,50),width=5)
    return img
def eyes_aside(img,dx=-7,dy=5):
    img=img.copy()
    for (x0,y0,x1,y1) in eyes:
        reg=img.crop((x0,y0,x1,y1)); sh=reg.copy(); sh.paste(reg,(dx,dy))
        m=Image.new('L',reg.size,0); ImageDraw.Draw(m).ellipse((6,10,reg.width-6,reg.height-4),fill=255)
        img.paste(sh,(x0,y0),m)
    return img
def sweat(t):
    def f(im):
        d=ImageDraw.Draw(im); x,y=655,235+int(8*t)
        d.polygon([(x,y-48),(x-24,y+3),(x+24,y+3)],fill=(170,215,255,255))
        d.ellipse((x-25,y-20,x+25,y+30),fill=(170,215,255,255),outline=(90,140,210,255),width=4)
        d.line((x-9,y+2,x-9,y+14),fill=(255,255,255,255),width=4)
    return f
con=[]; KN=10
ce=eyes_aside(worried_mouth(base))
for i in range(KN):
    t=i/KN
    img=blink(worried_mouth(base)) if i==6 else ce
    con.append(frame2(img,1.0*math.sin(2*math.pi*t),-2.5+1.2*math.sin(2*math.pi*t),sweat((i%5)/5)))
ZF=ImageFont.truetype('/usr/share/fonts/truetype/sand-box/google/Poppins/Poppins-Bold.ttf',80)
def zzz(t):
    def f(im):
        d=ImageDraw.Draw(im)
        for k,(sz) in enumerate((64,88,116)):
            ph=(t+k/3)%1.0
            x=630+k*60+int(20*ph); y=280-k*85-int(60*ph)
            a=int(255*min(1,2*(1-ph)))
            fnt=ImageFont.truetype('/usr/share/fonts/truetype/sand-box/google/Poppins/Poppins-Bold.ttf',sz)
            d.text((x,y),'z',font=fnt,fill=(150,120,220,a),stroke_width=5,stroke_fill=(255,255,255,a))
    return f
slp=[]; SN=16
closed=blink(base)
for i in range(SN):
    t=i/SN
    slp.append(frame2(closed,4.0*math.sin(2*math.pi*t),-3.5,zzz(t)))
# wave: separate generated forearm, matted and swung from the elbow, composited in front of the base
arm=Image.open(f'{D}/raw/wave-arm-raw.jpg').convert('RGB')
aw,ah=arm.size; apx=arm.load()
am=np.asarray(arm).min(axis=2)>=236
lab2,_=ndimage.label(am)
edge=set(np.unique(np.concatenate([lab2[0],lab2[-1],lab2[:,0],lab2[:,-1]])))-{0}
bgA=np.isin(lab2,list(edge))
aalpha=Image.fromarray(((~bgA)*255).astype('uint8')).filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(1.0))
armA=arm.copy(); armA.putalpha(aalpha)
ys,xs=np.where(~bgA); armA=armA.crop((xs.min(),ys.min(),xs.max()+1,ys.max()+1))
sc=520/armA.height; armA=armA.resize((int(armA.width*sc),520),Image.LANCZOS)
armA.save(f'{D}/raw/wave-arm-matte.png')
# polish (v2): widen the forearm a little and add a soft line-art outline so the hand
# reads as attached and holds up at small sizes
armA=armA.resize((int(armA.width*1.12),armA.height),Image.LANCZOS)
_a=armA.getchannel('A')
_ol=_a.filter(ImageFilter.MaxFilter(7)).filter(ImageFilter.GaussianBlur(1.2))
_o=Image.new('RGBA',armA.size,(96,84,110,0)); _o.putalpha(_ol.point(lambda v:int(v*0.85)))
_o.alpha_composite(armA); armA=_o
ELBOW=(150,1000)  # where the bottom of the sleeve sits in base coordinates
def wave_overlay(ang):
    def f(im):
        pad=Image.new('RGBA',(armA.width*3,armA.height*2),(0,0,0,0))
        px0=pad.width//2-armA.width//2; pad.paste(armA,(px0,0),armA)
        r=pad.rotate(ang,resample=Image.BICUBIC,center=(pad.width//2,armA.height))
        im.alpha_composite(r,(ELBOW[0]-pad.width//2,ELBOW[1]-armA.height))
    return f
wav=[]; WN=12
hb=mouth(base,12)
for i in range(WN):
    t=i/WN
    ang=11*math.sin(2*math.pi*t*2)  # two swings per loop
    wav.append(frame2(hb if i%6<3 else base,2.0*math.sin(2*math.pi*t),1.5*math.sin(2*math.pi*t),wave_overlay(ang+4)))
for fr,name in ((con,'concerned'),(slp,'sleepy'),(wav,'wave')):
    strip(fr,f'{out}/avatar_{name}.png')
meta=json.load(open(f'{out}/avatar_sprites.json'))
meta['concerned']={'file':'avatar_concerned.png','frames':KN,'fps':8}
meta['sleepy']={'file':'avatar_sleepy.png','frames':SN,'fps':6}
meta['wave']={'file':'avatar_wave.png','frames':WN,'fps':10}
json.dump(meta,open(f'{out}/avatar_sprites.json','w'),indent=2)
g=[]
for f in wav*2+con*2+slp*1:
    b=Image.new('RGBA',f.size,(246,240,255,255)); b.alpha_composite(f); g.append(b.convert('RGB').resize((FW//2,FH//2)).convert('P',palette=Image.ADAPTIVE,colors=64))
g[0].save(f'{D}/previews/avatar-states-2.gif',save_all=True,append_images=g[1:],duration=[100]*(WN*2)+[125]*(KN*2)+[166]*SN,loop=0,optimize=True)
dbg=Image.new('RGBA',(FW*4,FH),(255,0,255,255))
for i,f in enumerate([con[0],slp[3],wav[1],wav[4]]): dbg.alpha_composite(f,(i*FW,0))
dbg.save('/tmp/dbg3.png')
