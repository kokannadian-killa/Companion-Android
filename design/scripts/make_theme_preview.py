# Static mock of the splash and chat bubbles in light and dark, for review only (not shipped in the APK).
from PIL import Image, ImageDraw, ImageFont
import os
R=os.path.abspath(os.path.join(os.path.dirname(__file__),'..','..'))
fg=Image.open(f'{R}/app/src/main/res/drawable-nodpi/ic_launcher_face_fg.png').convert('RGBA')
F=ImageFont.truetype('/usr/share/fonts/truetype/sand-box/google/Poppins/Poppins-Regular.ttf',22)
schemes={'light':dict(bg=(255,249,242),icon=(233,221,255),her=(233,221,255),onher=(36,16,79),me=(198,240,226),onme=(0,56,45)),
         'dark':dict(bg=(22,19,27),icon=(82,58,142),her=(82,58,142),onher=(233,221,255),me=(31,84,70),onme=(198,240,226))}
PW,PH=360,720
sheet=Image.new('RGB',(PW*4+50,PH+20),(120,120,120))
x=10
for name,c in schemes.items():
    # splash
    p=Image.new('RGBA',(PW,PH),c['bg']+(255,)); d=ImageDraw.Draw(p)
    cx,cy,r=PW//2,PH//2,110; d.ellipse((cx-r,cy-r,cx+r,cy+r),fill=c['icon'])
    ic=fg.resize((330,330),Image.LANCZOS); m=Image.new('L',ic.size,0); ImageDraw.Draw(m).ellipse((55,55,275,275),fill=255)
    ic.putalpha(Image.composite(ic.split()[3],Image.new('L',ic.size,0),m)); p.alpha_composite(ic,(cx-165,cy-165))
    sheet.paste(p.convert('RGB'),(x,10)); x+=PW+10
    # chat
    p=Image.new('RGB',(PW,PH),c['bg']); d=ImageDraw.Draw(p); y=60
    for who,t in [('her','Want a reminder?'),('me','Yes, 7pm please'),('her','Done! I\'ll ping you at 7.')]:
        tw=d.textlength(t,font=F); bw=tw+28; bx=16 if who=='her' else PW-16-bw
        d.rounded_rectangle((bx,y,bx+bw,y+48),radius=20,fill=c[who]); d.text((bx+14,y+9),t,font=F,fill=c['on'+who]); y+=64
    sheet.paste(p,(x,10)); x+=PW+10
sheet.save(f'{R}/design/previews/theme-preview.png',optimize=True)
