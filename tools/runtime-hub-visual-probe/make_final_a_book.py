"""Lossless side-by-side native framebuffers of the chosen A, against the two actual loaders."""
from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED
from PIL import Image
import hashlib,json,sys
from reportlab.pdfgen import canvas
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.cidfonts import UnicodeCIDFont
from reportlab.lib.colors import HexColor
a,b,d=map(Path,sys.argv[1:4]);d.mkdir(parents=True,exist_ok=True)
scenes=[
 ('01-unformed','未成型：浅灰细边与纯白框架'),('02-formed','已成型：全结构同步彩边与侧窗 01'),('07a-day-unformed-bevel-closeup','未成型近景：白色陶瓷与克制倒角'),
 ('10a-day-online-native-mesh','主控已上线：AE2 原版网纹，只作浅灰呼吸'),('09-night-online','夜间主控：原生成员采用普通照明'),('10-night-online-pulse','同机位第二时相：观察原生网纹的呼吸'),
 ('10b-night-controller-conflict','外部主控冲突：中枢仍成型，控制器纹路熄灭'),('10c-night-conflict-recovered','撤去冲突：原版网纹恢复'),
 ('12-day-frame-bevel-closeup','正面近景：框架单独持有一圈边界，四个角都连续'),('13-night-disassembled','拆壳：彩边、数据流和网纹停止'),('04-member-list','原生 UI：从真实中枢面右键打开的成员列表')]
pdf=d/'AE2LpT-0.1.5-选定A-两代最终实机.pdf';c=canvas.Canvas(str(pdf),pagesize=(1080,456),pageCompression=1);font='STSong-Light';pdfmetrics.registerFont(UnicodeCIDFont(font));rows={}
for i,(tag,title) in enumerate(scenes):
 c.setFillColor(HexColor('#12202A'));c.rect(0,0,1080,456,stroke=0,fill=1);c.setFillColor(HexColor('#AED4D5'));c.setFont('Helvetica',10);c.drawString(24,431,'AE2 LOOPTECH  /  INTEGRATION HUB  /  SELECTED DESIGN A');c.setFillColor(HexColor('#FFFFFF'));c.setFont(font,18);c.drawString(24,403,title);c.setFont('Helvetica',10);c.drawRightString(1056,431,f'{i+1:02}   /   {len(scenes):02}')
 for col,(stage,version) in enumerate(((a,'1.21.1'),(b,'26.1.2'))):
  f=stage/'screenshots'/(tag+'.png');assert Image.open(f).size==(1280,800);x=24+524*col;c.setFont('Helvetica-Bold',10);c.drawString(x,377,'MINECRAFT  '+version+'   /   NEOFORGE');c.drawImage(str(f),x,40,508,317.5,mask='auto');rows[version+'/'+tag]=hashlib.sha256(f.read_bytes()).hexdigest()
 c.setFont(font,9);c.setFillColor(HexColor('#AABFC5'));c.drawString(24,15,'原始游戏画面，无后期补画或调色。两代使用相同布置与机位，实际渲染、天空及动画时间可有差异。');c.showPage()
c.save()
with ZipFile(d/'AE2LpT-0.1.5-选定A-原图与实测记录.zip','w',ZIP_DEFLATED) as z:
 for ver,folder in (('1.21.1',a),('26.1.2',b)):
  for f in sorted((folder/'screenshots').glob('*.png')):z.write(f,ver+'/screenshots/'+f.name)
  for n in ('scene.log','ae2lpt-frozen.jar.sha256','ae2hubprobe.jar.sha256'):z.write(folder/n,ver+'/'+n)
 z.writestr('sha256.json',json.dumps(rows,indent=2))
