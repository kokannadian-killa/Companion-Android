# Builds the 256px circular notification largeIcon from the matted base character.
from PIL import Image, ImageDraw
R='/workspace/companion/wt-notif'
m=Image.open('/workspace/companion/art-out/design/raw/base-matte.png').convert('RGBA')
box=(122,20,742,640)          # head and horns, square
face=m.crop(box).resize((256,256),Image.LANCZOS)
S=1024; bg=Image.new('RGBA',(S,S),(0,0,0,0)); ImageDraw.Draw(bg).ellipse((0,0,S-1,S-1),fill=(233,221,255,255))
bg=bg.resize((256,256),Image.LANCZOS)
out=bg.copy(); out.alpha_composite(face)
mask=Image.new('L',(S,S),0); ImageDraw.Draw(mask).ellipse((0,0,S-1,S-1),fill=255); mask=mask.resize((256,256),Image.LANCZOS)
out.putalpha(Image.fromarray(__import__('numpy').minimum(__import__('numpy').asarray(out.getchannel('A')),__import__('numpy').asarray(mask))))
out.save(f'{R}/actions/src/main/res/drawable-nodpi/ic_notification_large_face.png',optimize=True)
