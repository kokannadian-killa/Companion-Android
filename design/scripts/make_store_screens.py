# Play Store screenshot frames (1080x1920) composed from shipped sprite frames and theme colors.
# Captions follow docs/LISTING.md section 1.7.
# Mock UI, not device captures. Captions are placeholder copy and carry no app name.
import math, os
from PIL import Image, ImageDraw, ImageFont, ImageFilter
# Repo root is two levels up from this script, so it renders into whichever checkout or worktree it lives in.
R=os.path.abspath(os.path.join(os.path.dirname(__file__),'..','..')); S=f'{R}/avatar/src/main/assets/sprites'
G='/usr/share/fonts/truetype/sand-box/google/Poppins/'
def F(w,s): return ImageFont.truetype(G+f'Poppins-{w}.ttf',s)
LIGHT=dict(bg=(255,249,242),on=(30,26,36),var=(74,68,83),pri=(107,79,168),onpri=(255,255,255),her=(233,221,255),onher=(36,16,79),me=(198,240,226),onme=(0,56,45),field=(236,228,240),outline=(123,116,133))
DARK=dict(bg=(22,19,27),on=(232,224,236),var=(204,195,214),pri=(208,188,255),onpri=(58,36,117),her=(82,58,142),onher=(233,221,255),me=(31,84,70),onme=(198,240,226),field=(74,68,83),outline=(149,141,160))
W,H=1080,1920
PX,PY,PW,PH=130,430,820,1440   # phone screen box
def frame(name,i): s=Image.open(f'{S}/avatar_{name}.png').convert('RGBA'); return s.crop((i*384,0,(i+1)*384,512))
def backdrop():
    g=Image.new('RGB',(W,H)); px=g.load()
    for y in range(H):
        for x in range(0,W):
            t=x/W*0.4+y/H*0.6
            px[x,y]=(int(196+(150-196)*t),int(170+(226-170)*t),int(255+(206-255)*t))
    g=g.convert('RGBA'); d=ImageDraw.Draw(g)
    for (x,y,r) in [(90,340,26),(990,300,20),(60,1500,22),(1020,1200,28),(980,1780,18)]:
        d.polygon([(x,y-r),(x+r*.28,y-r*.28),(x+r,y),(x+r*.28,y+r*.28),(x,y+r),(x-r*.28,y+r*.28),(x-r,y),(x-r*.28,y-r*.28)],fill=(255,255,255,210))
    return g
def wrap(d,t,f,w):
    out=[];line=''
    for word in t.split():
        test=(line+' '+word).strip()
        if d.textlength(test,font=f)<=w: line=test
        else: out.append(line); line=word
    out.append(line); return out
def caption(img,text):
    d=ImageDraw.Draw(img); f=F('Bold',68); y=110
    for ln in wrap(d,text,f,940):
        d.text(((W-d.textlength(ln,font=f))//2,y),ln,font=f,fill=(255,255,255),stroke_width=3,stroke_fill=(107,79,168)); y+=88
    tag='PLACEHOLDER COPY'; tf=F('Medium',24)
    d.rounded_rectangle((W-40-d.textlength(tag,font=tf)-28,30,W-40,72),radius=21,fill=(255,255,255,200)); d.text((W-40-d.textlength(tag,font=tf)-14,34),tag,font=tf,fill=(107,79,168))
def phone(c):
    scr=Image.new('RGBA',(PW,PH),c['bg']+(255,)); d=ImageDraw.Draw(scr)
    d.text((40,22),'9:41',font=F('Medium',30),fill=c['on'])
    for k in range(3): d.rounded_rectangle((PW-130+k*30,32,PW-110+k*30,52),radius=4,fill=c['on'])
    return scr,d
def place(img,scr):
    sh=Image.new('RGBA',img.size,(0,0,0,0)); ImageDraw.Draw(sh).rounded_rectangle((PX-26,PY-26+18,PX+PW+26,PY+PH+26+18),radius=90,fill=(50,25,90,110))
    img.alpha_composite(sh.filter(ImageFilter.GaussianBlur(24)))
    ImageDraw.Draw(img).rounded_rectangle((PX-22,PY-22,PX+PW+22,PY+PH+22),radius=88,fill=(30,26,40))
    m=Image.new('L',scr.size,0); ImageDraw.Draw(m).rounded_rectangle((0,0,PW,PH),radius=70,fill=255)
    img.paste(scr,(PX,PY),m)
def bubble(d,c,y,who,text):
    f=F('Regular',36); lines=wrap(d,text,f,520); tw=max(d.textlength(l,font=f) for l in lines)
    bw=tw+60; bh=len(lines)*50+36; bx=36 if who=='her' else PW-36-bw
    rad=[True,True,True,True]
    d.rounded_rectangle((bx,y,bx+bw,y+bh),radius=44,fill=c[who])
    corner=(bx,y,bx+44,y+44) if who=='her' else (bx+bw-44,y,bx+bw,y+44)
    d.rounded_rectangle(corner,radius=14,fill=c[who])
    for i,l in enumerate(lines): d.text((bx+30,y+18+i*50),l,font=f,fill=c['on'+who])
    return y+bh+24
def chat_screen(c,pose,fi,msgs,card=None,approval=None):
    scr,d=phone(c)
    av=frame(pose,fi).resize((330,440),Image.LANCZOS); scr.alpha_composite(av,((PW-330)//2,90))
    y=560
    for who,t in msgs: y=bubble(d,c,y,who,t)
    if card:
        d.rounded_rectangle((36,y,PW-36,y+170),radius=36,fill=c['me'] if False else c['her'])
        d.ellipse((66,y+45,146,y+125),fill=c['pri']); d.line([(86,y+86),(100,y+102),(126,y+68)],fill=c['onpri'],width=8,joint='curve')
        d.text((176,y+30),card[0],font=F('SemiBold',38),fill=c['onher']); d.text((176,y+86),card[1],font=F('Regular',32),fill=c['onher'])
        y+=194
    if approval: y=approval_card(d,c,y,*approval)
    d.rounded_rectangle((36,PH-150,PW-170,PH-60),radius=45,fill=c['field']); d.text((76,PH-128),'Say something',font=F('Regular',34),fill=c['outline'])
    d.rounded_rectangle((PW-150,PH-150,PW-36,PH-60),radius=45,fill=c['pri']); d.text((PW-128,PH-128),'Send',font=F('Medium',32),fill=c['onpri'])
    return scr
def approval_card(d,c,y,title,detail,note,deny,allow):
    """In-chat approval card (core ApprovalRequest): title, details, the "Maya wants to: <approvalSummary>" line, Deny-style and Allow buttons."""
    x0,x1=36,PW-36; nf=F('Regular',30); nl=wrap(d,note,nf,x1-x0-72); h=290+len(nl)*42
    d.rounded_rectangle((x0,y,x1,y+h),radius=36,fill=c['her'],outline=c['outline'],width=2)
    # calendar glyph
    gx,gy=72,y+40
    d.rounded_rectangle((gx,gy,gx+76,gy+76),radius=16,fill=c['pri'])
    d.rectangle((gx,gy+22,gx+76,gy+26),fill=c['onpri'])
    for k in range(3):
        for r in range(2): d.rounded_rectangle((gx+12+k*20,gy+36+r*18,gx+24+k*20,gy+46+r*18),radius=3,fill=c['onpri'])
    d.text((176,y+34),title,font=F('SemiBold',40),fill=c['onher'])
    d.text((176,y+92),detail,font=F('Regular',34),fill=c['onher'])
    for i,ln in enumerate(nl): d.text((72,y+150+i*42),ln,font=nf,fill=c['onher'])
    by=y+h-110; bh=80; f=F('Medium',34)
    aw=d.textlength(allow,font=f)+90; dw=d.textlength(deny,font=f)+70
    ax=x1-36-aw; dx=ax-24-dw
    d.rounded_rectangle((dx,by,dx+dw,by+bh),radius=40,outline=c['outline'],width=3)
    d.text((dx+(dw-d.textlength(deny,font=f))/2,by+18),deny,font=f,fill=c['pri'])
    d.rounded_rectangle((ax,by,ax+aw,by+bh),radius=40,fill=c['pri'])
    d.text((ax+(aw-d.textlength(allow,font=f))/2,by+18),allow,font=f,fill=c['onpri'])
    return y+h+24
def onboarding_screen(c):
    scr,d=phone(c); d.text((PW-110,80),'Skip',font=F('Medium',34),fill=c['pri'])
    av=frame('wave',1).resize((480,640),Image.LANCZOS); scr.alpha_composite(av,((PW-480)//2,130))
    y=800
    for ln in wrap(d,'Hi there!',F('SemiBold',62),PW-100): d.text(((PW-d.textlength(ln,font=F('SemiBold',62)))//2,y),ln,font=F('SemiBold',62),fill=c['on']); y+=80
    for ln in wrap(d,"I'm here to chat, keep you company, and help with the little things in your day.",F('Regular',38),PW-120):
        d.text(((PW-d.textlength(ln,font=F('Regular',38)))//2,y),ln,font=F('Regular',38),fill=c['var']); y+=54
    for k in range(4):
        r=12 if k==0 else 9; cx=PW//2-60+k*40; d.ellipse((cx-r,PH-230-r,cx+r,PH-230+r),fill=c['pri'] if k==0 else c['outline'])
    d.rounded_rectangle((60,PH-170,PW-60,PH-60),radius=55,fill=c['pri']); d.text(((PW-d.textlength('Next',font=F('Medium',40)))//2,PH-140),'Next',font=F('Medium',40),fill=c['onpri'])
    return scr
def abilities_screen(c):
    scr,d=phone(c)
    av=frame('celebrate',2).resize((330,440),Image.LANCZOS); scr.alpha_composite(av,((PW-330)//2,90))
    y=560; t="Here's what I can help with"; f=F('SemiBold',50)
    for ln in wrap(d,t,f,PW-80): d.text(((PW-d.textlength(ln,font=f))//2,y),ln,font=f,fill=c['on']); y+=68
    y+=20
    for lab in ['Reminders','Alarms','Timers','Calendar events','Notes','Opening your apps']:
        d.rounded_rectangle((60,y,PW-60,y+96),radius=30,fill=c['her']); d.ellipse((90,y+33,120,y+63),fill=c['pri']); d.text((150,y+24),lab,font=F('Regular',38),fill=c['onher']); y+=116
    return scr
shots=[
 ('01-chat.png','Chat about your day, right on your phone',lambda: chat_screen(LIGHT,'talk',2,[('her','Hey! How was your day?'),('me','Long, but good. Lots of meetings.'),('her','Sounds busy! Want me to keep track of anything for tomorrow?')])),
 ('02-reminder.png','Ask for a reminder in your own words',lambda: chat_screen(LIGHT,'celebrate',2,[('me','Remind me to call Mom at 6pm'),('her',"Done! I'll remind you at 6:00 PM.")],card=('Reminder set','Call Mom · Today, 6:00 PM'))),
 ('03-abilities.png','Reminders, alarms, timers, notes and more',lambda: abilities_screen(LIGHT)),
 ('04-onboarding.png','Say hi to your new little companion',lambda: onboarding_screen(LIGHT)),
 ('05-dark.png','A cozy dark theme for late-night chats',lambda: chat_screen(DARK,'think',8,[('me','Add dentist on Friday at 3pm to my calendar'),('her','Sure, I can add that for you!')],
   approval=('Add calendar event?','Dentist · Fri, 3:00 PM','Maya wants to: add "Dentist" to your calendar at 3:00 PM on Fri, Oct 30','Not now','Allow'))),
]
for fn,cap,mk in shots:
    img=backdrop(); caption(img,cap); place(img,mk()); img.convert('RGB').save(f'{R}/design/store/{fn}',optimize=True)
# contact sheet for review
th=[Image.open(f'{R}/design/store/{fn}').resize((270,480),Image.LANCZOS) for fn,_,_ in shots]
cs=Image.new('RGB',(270*len(th)+10*(len(th)+1),500),(120,120,120))
for i,t in enumerate(th): cs.paste(t,(10+i*280,10))
cs.save(f'{R}/design/previews/store-screens-contact.jpg',quality=88)
