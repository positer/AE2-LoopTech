"""Pair P and U raw screenshots, after checking real same-camera U fixture results."""
from collections import Counter
import json
from pathlib import Path
import sys
from PIL import Image
from reportlab.lib.colors import HexColor
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.cidfonts import UnicodeCIDFont
from reportlab.pdfgen import canvas

root=Path(sys.argv[1])
dest=Path(sys.argv[2])
dest.mkdir(parents=True,exist_ok=True)
versions={'1.21.1':('A-Gray-Light-1.21.1-003','A-DeepGrey-U-1.21.1-001'),
          '26.1.2':('A-Gray-Light-26.1.2-002','A-DeepGrey-U-26.1.2-001')}
photos=(('06-day-grey-frame-online','实际主控在线：保留原网纹'),
        ('07-day-grey-frame-no-controller','实际已成型、不担任主控：只比较冷灰底'))
note={}
canon=(530.9317446874072,256.4655672693539,516.4120351105696)
for v,(p,u) in versions.items():
 old,new=root/p,root/u
 udata=json.loads((new/'hub-grey-comparison.json').read_text(encoding='utf-8'))
 assert udata['passed']
 for d in (old,new):
  for tag,title in photos:
   last=[l for l in (d/'light-scene.log').read_text('utf-8').splitlines() if 'framebuffer '+tag+' ' in l][-1]
   shot=tuple(float(x) for x in last.split('camera=(')[1][:-1].split(','))
   assert shot==canon,(v,d,shot)
 def sample(d):
  tag=photos[1][0]
  im=Image.open(d/'screenshots'/(tag+'.png')).convert('RGB')
  roi=(460,102,790,156)
  mode=Counter(im.crop(roi).getdata()).most_common(1)[0][0]
  return mode
 start,end=sample(old),sample(new)
 assert all(b<a for a,b in zip(start,end)),(v,start,end)
 note[v]={'old_native_RGB':start,'new_native_RGB':end,'camera':canon,'raw_texture_RGB_old':[154,159,180],'raw_texture_RGB_new':[139,144,165]}

pdf=dest/'AE2LpT-0.1.5-深一档灰-双代实拍.pdf'
pdfmetrics.registerFont(UnicodeCIDFont('STSong-Light'))
f=canvas.Canvas(str(pdf),pagesize=(1080,470),pageCompression=1)
for v,(p,u) in versions.items():
 for tag,caption in photos:
  f.setFillColor(HexColor('#14232E'));f.rect(0,0,1080,470,fill=1,stroke=0)
  f.setFont('Helvetica',10);f.setFillColor(HexColor('#B8D7DC'));f.drawString(24,445,'AE2 LOOPTECH / SAME NATIVE CAMERA / '+v)
  f.setFillColor(HexColor('#FFFFFF'));f.setFont('STSong-Light',18);f.drawString(24,417,caption)
  for i,(folder,label) in enumerate(((p,'调整前：原版同款冷灰 #9A9FB4'),(u,'调整后：同色相降一档 #8B90A5'))):
   fn=root/folder/'screenshots'/(tag+'.png')
   assert Image.open(fn).size==(1280,800)
   x=24+524*i
   f.setFont('STSong-Light',12);f.drawString(x,390,label)
   f.drawImage(str(fn),x,56,508,317.5,mask='auto')
  rec=note[v]
  f.setFont('STSong-Light',10);f.setFillColor(HexColor('#CAE0E3'))
  f.drawString(24,34,'同一游戏机位与日照。原始图像未调色；线上网纹、彩边、透明遮光玻璃与占位符不变。')
  f.drawString(24,15,'无主控时顶部固定像素块底色众数：'+str(rec['old_native_RGB'])+' → '+str(rec['new_native_RGB'])+'。')
  f.showPage()
f.save()
(dest/'deeper-grey-native-pixel-comparison.json').write_text(json.dumps(note,indent=2),encoding='utf-8')