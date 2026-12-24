"""Build a Chinese verification report from verified, unretouched native Minecraft frames."""
import hashlib
import json
import sys
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile
from PIL import Image
from reportlab.lib.colors import HexColor
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.cidfonts import UnicodeCIDFont
from reportlab.pdfgen import canvas

mounts = dict(zip(('1.21.1', '26.1.2'), map(Path, sys.argv[1:3])))
out = Path(sys.argv[3])
out.mkdir(parents=True, exist_ok=True)
scenes = [
 ('01-night-unformed','未成型','原生方块光：全部 64 格为 0，参考矿灯保留原亮度 9。'),
 ('02-night-formed-no-controller','成型，尚无控制器','6 格边长的 64 格和 13 格边长的 1331 格全为 15。'),
 ('03-night-formed-with-online-controller','成型，控制器已实际上线','全部 64 格为 15；专属网纹与内部照明分别由各自状态控制。'),
 ('04-night-after-real-chunk-reload','区块实际卸载并重新载入','6 格与 13 格边长中枢涉及区块均完成真卸载，再重载仍为 15。'),
 ('05-night-after-breaking-shell','破坏一枚框架后','结构加光移除：普通成员与占位恢复为 0，原生矿灯恢复 9。'),
 ('06-day-grey-frame-online','日景：控制器上线','只改框架底色。沿用原版冷灰 154、159、180，与浅灰网纹形成更强对比。'),
 ('07-day-grey-frame-no-controller','相同日景机位：没有控制器','成型仍有彩边和玻璃 01；框架是同样的中灰，无主控网纹。')]
reports = {}
for ver, folder in mounts.items():
 path = folder/'hub-interior-light.json'
 case = json.loads(path.read_text(encoding='utf-8'))
 if not case.get('passed'):
  raise RuntimeError(f'{ver} did not pass: {path}')
 if not case.get('physically_unloaded_all_four_target_chunks_and_auxiliary'):
  raise RuntimeError(f'{ver} has no real chunk unload proof')
 for tag,_,_ in scenes:
  if not case[tag]['passed']:
   raise RuntimeError(f'{ver}/{tag} failed')
 reports[ver] = case

paper = out/'AE2LpT-0.1.5-内部原生方块光-双代实机.pdf'
c=canvas.Canvas(str(paper),pagesize=(1080,475),pageCompression=1); font='STSong-Light'
pdfmetrics.registerFont(UnicodeCIDFont(font))
manifest={}
for i,(state,title,details) in enumerate(scenes,1):
 c.setFillColor(HexColor('#12202A'));c.rect(0,0,1080,475,stroke=0,fill=1)
 c.setFillColor(HexColor('#AED4D5'));c.setFont('Helvetica',10)
 c.drawString(24,450,'AE2 LOOPTECH  /  INTEGRATION HUB  /  NATIVE BLOCK LIGHT')
 c.drawRightString(1056,450,f'{i:02}   /   {len(scenes):02}')
 c.setFillColor(HexColor('#FFFFFF'));c.setFont(font,19);c.drawString(24,421,title)
 c.setFillColor(HexColor('#DCE8ED'));c.setFont(font,13);c.drawString(24,395,details)
 for col,(ver,folder) in enumerate(mounts.items()):
  f=folder/'screenshots'/(state+'.png'); assert Image.open(f).size==(1280,800)
  x=24+524*col;c.setFont('Helvetica-Bold',10);c.drawString(x,370,'MINECRAFT '+ver+'   /   NEOFORGE')
  c.drawImage(str(f),x,38,508,317.5,mask='auto')
  manifest[ver+'/'+state]=hashlib.sha256(f.read_bytes()).hexdigest()
 c.setFont(font,10);c.setFillColor(HexColor('#AABFC5'))
 c.drawString(24,15,'游戏原始帧，无后期调色、无夜视、相同机位。玻璃遮光值仍是 15，外侧及壳体的方块光仍为 0；表面明暗服从原生遮挡。')
 c.showPage()
c.save()

bundle=out/'AE2LpT-0.1.5-内部原生方块光-原图与逐格记录.zip'
with ZipFile(bundle,'w',ZIP_DEFLATED) as z:
 for ver,folder in mounts.items():
  for tag,_,_ in scenes:
   n='screenshots/'+tag+'.png';z.write(folder/n,ver+'/'+n)
  for n in ['hub-interior-light.json','light-scene.log','scene.log','ae2lpt-frozen.jar.sha256','ae2hubprobe.jar.sha256']:
   z.write(folder/n,ver+'/'+n)
 provenance=out/'native-grey-provenance.json'
 if provenance.is_file(): z.write(provenance,provenance.name)
 z.writestr('screenshots-sha256.json',json.dumps(manifest,indent=2))