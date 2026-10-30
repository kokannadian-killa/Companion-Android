# Static review mock of the four onboarding screens (light theme), built from the shipped sprite frames.
# Approximates the Compose layout for review only; not shipped in the APK.
import os
from PIL import Image, ImageDraw, ImageFont
# Repo root is two levels up from this script, so it renders into whichever checkout or worktree it lives in.
R=os.path.abspath(os.path.join(os.path.dirname(__file__),'..','..')); S=f'{R}/avatar/src/main/assets/sprites'
G='/usr/share/fonts/truetype/sand-box/google/Poppins/'
H1=ImageFont.truetype(G+'Poppins-SemiBold.ttf',26); B=ImageFont.truetype(G+'Poppins-Regular.ttf',17); SM=ImageFont.truetype(G+'Poppins-Medium.ttf',16)
BG=(255,249,242); ON=(30,26,36); VAR=(74,68,83); PRI=(107,79,168); PC=(233,221,255); OPC=(36,16,79); OUT=(123,116,133)
def frame(name,i): s=Image.open(f'{S}/avatar_{name}.png').convert('RGBA'); return s.crop((i*384,0,(i+1)*384,512))
def wrap(d,t,f,w):
    out=[];line=''
    for word in t.split():
        test=(line+' '+word).strip()
        if d.textlength(test,font=f)<=w: line=test
        else: out.append(line); line=word
    out.append(line); return out
pages=[('wave',1,'Hi, I\'m Companion!','I\'m here to chat, keep you company, and help with the little things in your day.',None),
 ('celebrate',2,'Here\'s what I can do','Just ask in your own words.',['Set reminders','Set alarms','Start timers','Open your calendar with the event filled in','Take notes','Open your apps']),
 ('think',8,'Our chats stay on your phone','The chat model runs right here on this device, so your conversations aren\'t sent to a server to get my replies.',None),
 ('idle',0,'A few permissions','You can allow these now or later.',[('Notifications','So reminders and timers reach you.'),('Alarms & reminders','So they go off right on time.'),('Calendar','So I can open your calendar with the event filled in for you to save')])]
W,Hh=360,760; sheet=Image.new('RGB',(W*4+50,Hh+20),(140,140,140))
for n,(sp,fi,title,body,extra) in enumerate(pages):
    p=Image.new('RGBA',(W,Hh),BG+(255,)); d=ImageDraw.Draw(p)
    if n<3: d.text((W-62,18),'Skip',font=SM,fill=PRI)
    big=(n==0); fh=300 if big else 210 if n<3 else 170
    f=frame(sp,fi).resize((int(384*fh/512),fh),Image.LANCZOS); p.alpha_composite(f,((W-f.width)//2,56))
    y=56+fh+10
    for ln in wrap(d,title,H1,W-48): d.text(((W-d.textlength(ln,font=H1))//2,y),ln,font=H1,fill=ON); y+=34
    y+=4
    for ln in wrap(d,body,B,W-48): d.text(((W-d.textlength(ln,font=B))//2,y),ln,font=B,fill=VAR); y+=24
    y+=10
    if n==1:
        for lab in extra: d.ellipse((34,y+6,44,y+16),fill=PRI); d.text((56,y),lab,font=B,fill=ON); y+=28
    if n==3:
        for t,w in extra:
            d.rounded_rectangle((20,y,W-20,y+70),radius=14,fill=PC)
            d.text((34,y+10),t,font=SM,fill=OPC); d.text((34,y+34),w,font=ImageFont.truetype(G+'Poppins-Regular.ttf',13),fill=OPC)
            d.rounded_rectangle((W-104,y+20,W-32,y+52),radius=16,outline=OUT,width=2); d.text((W-88,y+25),'Allow',font=SM,fill=PRI); y+=80
    for k in range(4):
        r=5 if k==n else 4; cx=W//2-30+k*20; d.ellipse((cx-r,Hh-104-r,cx+r,Hh-104+r),fill=PRI if k==n else OUT)
    d.rounded_rectangle((24,Hh-80,W-24,Hh-28),radius=26,fill=PRI)
    lab='Let\'s chat' if n==3 else 'Next'; d.text(((W-d.textlength(lab,font=SM))//2,Hh-66),lab,font=SM,fill=(255,255,255))
    sheet.paste(p.convert('RGB'),(10+n*(W+10),10))
sheet.save(f'{R}/design/previews/onboarding-mock.jpg',quality=86)
