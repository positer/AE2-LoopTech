"""Use raw real-client screenshots and the independently projected trim readback."""
from pathlib import Path
import json,sys
from PIL import Image
from reportlab.lib.colors import HexColor
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.cidfonts import UnicodeCIDFont
from reportlab.pdfgen import canvas
from zipfile import ZipFile,ZIP_DEFLATED

a,b,out=map(Path,sys.argv[1:4]);out.mkdir(parents=True,exist_ok=True)
gens={'1.21.1':a,'26.1.2':b}
first='06-ring-online-phase-a'; second='07-ring-online-phase-b'; off='08-ring-formed-no-controller'
font='STSong-Light';pdfmetrics.registerFont(UnicodeCIDFont(font))
pdf=out/'AE2LpT-0.1.5-外圈RGB内圈静态-双代实拍.pdf'
c=canvas.Canvas(str(pdf),pagesize=(1080,475),pageCompression=1)
for v,d in gens.items():
 r=json.loads((d/'native-ring-pixel-audit.json').read_text('utf8'))
 for shots,title in [(((first,'相同机位：主控在线相位一'),(second,'相同机位：主控在线相位二')),
                      '外圈RGB在变，内圈保持中性灰'),
                     (((first,'主控在线，原版控制器网纹'),(off,'已成型、无主控：网纹关闭')),
                      '原版浅灰网纹与两圈边框各自独立')]:
  if shots[1][0]==off and not r["offline_screenshot_visual_settled"]:
   continue
  c.setFillColor(HexColor('#13232F'));c.rect(0,0,1080,475,fill=1,stroke=0)
  c.setFillColor(HexColor('#C5DADD'));c.setFont('Helvetica',10);c.drawString(24,452,'AE2 LOOPTECH  /  NATIVE RGB PERIMETER  /  '+v)
  c.setFillColor(HexColor('#FFFFFF'));c.setFont(font,18);c.drawString(24,424,title)
  for i,(k,label) in enumerate(shots):
   x=24+524*i;c.setFont(font,12);c.drawString(x,395,label)
   p=d/'screenshots'/(k+'.png');assert Image.open(p).size==(1280,800)
   c.drawImage(str(p),x,58,508,317.5,mask='auto')
  c.setFillColor(HexColor('#ACC4C7'));c.setFont(font,10)
  c.drawString(24,32,f"外圈改变 {r['outer_changed_count']}/{r['samples_per_ring']} 个采样点；内圈包含四角，全组最大单通道差 {r['inner_max_delta']}。")
  c.drawString(24,14,'截图未处理、固定机位与日照；独立实机已核外接散框不串色、拆壳后恢复普通连接、重组重建边界。')
  c.showPage()
c.save()
with ZipFile(out/'AE2LpT-0.1.5-外圈RGB内圈静态-原图记录.zip','w',ZIP_DEFLATED) as z:
 for version,d in gens.items():
  for n in ['native-ring-pixel-audit.json','hub-rgb-ring.json','light-scene.log','ae2lpt-frozen.jar.sha256','ae2hubprobe.jar.sha256']:
   z.write(d/n,version+'/'+n)
  for k in (first,second,off) if json.loads((d/'native-ring-pixel-audit.json').read_text('utf8'))['offline_screenshot_visual_settled'] else (first,second):
   n='screenshots/'+k+'.png';z.write(d/n,version+'/'+n)