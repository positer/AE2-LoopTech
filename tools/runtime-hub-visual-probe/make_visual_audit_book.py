"""Compose a portable, lossless QA proof book from two native Minecraft screenshot folders.
The original framebuffers are embedded without retouching; scenes cannot silently go missing.
"""
from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED
from reportlab.pdfgen import canvas
from reportlab.lib.colors import HexColor
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.cidfonts import UnicodeCIDFont
from PIL import Image
import sys,hashlib,json
a,b,out=map(Path,sys.argv[1:4]);out.mkdir(parents=True,exist_ok=True)
ids=('01-unformed','02-formed','03-formed-motion','07a-day-unformed-bevel-closeup','07-night-unformed','08-night-formed-no-controller','09-night-online','10-night-online-pulse','10b-night-controller-conflict','10c-night-conflict-recovered','11-night-controller-removed','13-night-disassembled','04-member-list')
labels=('未成型｜日间总览','成型，无控制器｜RGB 外框与 01 数据流','同一构型下一帧｜确认纹理动画','未成型｜白框近景与连续转角','未成型｜夜间基线','成型，无控制器｜真实 CPU 与功能件分级发光','控制器在线｜白色连接纹路','控制器在线｜同机位脉冲第二帧','外部控制器冲突｜成型保留，白纹熄灭','解除冲突｜同一池恢复在线','移除内置控制器｜成型、核心亮，白纹熄灭','拆壳｜分级发光和白纹关闭','真实右键｜原生内部成员列表')
scenes=list(zip(ids,labels))
version=sys.argv[4] if len(sys.argv)>4 else '26.1.2'
for tag,title in [('14-tianshu-unformed-dark','闪电科技天枢｜未成型的真实核心与储存单元'),('15-tianshu-formed-native-emission','闪电科技天枢｜成型，无方块实体的真实核心与储存单元分级发光')]:
 if all((root/'screenshots'/(tag+'.png')).is_file() for root in (a,b)):scenes.append((tag,title))
font='STSong-Light';pdfmetrics.registerFont(UnicodeCIDFont(font))
pdf=out/'AE2LpT-0.1.5-双方案材质实机对照.pdf';c=canvas.Canvas(str(pdf),pagesize=(1080,456),pageCompression=1)
rows=[]
for i,(tag,title) in enumerate(scenes):
 c.setFillColor(HexColor('#10212B'));c.rect(0,0,1080,456,fill=1,stroke=0)
 c.setFillColor(HexColor('#A4CCD1'));c.setFont('Helvetica',10);c.drawString(24,431,'AE2 LOOPTECH   /   HUB MATERIAL STUDY   /   NEOFORGE '+version)
 c.setFillColor(HexColor('#FFFFFF'));c.setFont(font,18);c.drawString(24,403,title)
 c.setFont('Helvetica',10);c.drawRightString(1056,432,f'{i+1:02}  /  {len(scenes):02}')
 for col,(product,ver) in enumerate(((a,'A  /  ASTRA'),(b,'B  /  NEON XHIGH'))):
  path=product/'screenshots'/(tag+'.png')
  if not path.is_file():raise ValueError(f'Missing proof {path}')
  x=24+col*524
  c.setFont('Helvetica-Bold',10);c.drawString(x,377,ver)
  c.drawImage(str(path),x,40,508,317.5,mask='auto')
  assert Image.open(path).size==(1280,800)
  rows.append((ver,tag,hashlib.sha256(path.read_bytes()).hexdigest()))
 c.setFont(font,9);c.setFillColor(HexColor('#ADC5CC'));c.drawString(24,15,'原始 Minecraft 客户端截图，未调色、未补画。左右使用相同世界种子、布置、镜头与原生渲染设置；动画相位独立。')
 c.showPage()
c.save()
zout=out/'AE2LpT-0.1.5-A-B-原始实机图与验证日志.zip'
with ZipFile(zout,'w',ZIP_DEFLATED) as z:
 for folder,root in [('A-Astra',a),('B-Neon',b)]:
  for f in sorted((root/'screenshots').glob('*.png')):z.write(f,folder+'/screenshots/'+f.name)
  for n in ('scene.log','resource-pack-sha256.txt','ae2lpt-frozen.jar.sha256','ae2hubprobe.jar.sha256'):
   if (root/n).exists():z.write(root/n,folder+'/'+n)
 z.writestr('sha256.json',json.dumps(rows,ensure_ascii=False,indent=2))
print(pdf,zout)
