"""Bind Gemini Neon XHigh's two independently designed source packs and FX to the native hub IDs.
Only tessellation, CTM state selection and sprite/lookup-table assembly are adapted. No A art is used.
Usage: python bind_neon_overlay.py "<Neon-B dir>" "<new output dir>"
"""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
from PIL import Image
import json,sys,io,hashlib
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import generate_integration_hub_visuals as g
source,out=map(Path,sys.argv[1:])
out.mkdir(exist_ok=True,parents=True)
def png(im):
 b=io.BytesIO();im.save(b,'PNG',optimize=True);return b.getvalue()
def enc(obj):return json.dumps(obj,separators=(',',':')).encode()
def make(v):
 raw=source/'generated_neon'/'packs'/('ae2lpt_neon_b_mc'+v.replace('.','_')); fx=source/'generated_neon_fx'
 ar='assets/ae2lpt/'; imgs=ar+'textures/block/neon_b/'; mods=ar+'models/block/neon_b/'; model='ae2lpt:block/neon_b/'
 files={'pack.mcmeta':(raw/'pack.mcmeta').read_bytes(),'pack.png':(raw/'pack.png').read_bytes()}
 for f in raw.rglob('lpt_*.png*'):
  files[imgs+f.name]=f.read_bytes()
 def model_for(name,zone,trimmed):
  # A connected interior edge samples within the neighboring region instead of drawing a fake
  # tile rim on a coplanar join. The center, corner, pattern, color and trails are native Neon.
  key=name+'_'+zone+('_outside' if trimmed else '_inside')
  path=mods+key+'.json'
  if path not in files:
   rect=g.ZONES[zone][0];uv=list(rect)
   if not trimmed and zone!='c':
    if uv[0]==0:uv[0],uv[2]=2,3
    if uv[2]==16:uv[0],uv[2]=13,14
    if uv[1]==0:uv[1],uv[3]=2,3
    if uv[3]==16:uv[1],uv[3]=13,14
   obj={'textures':{'body':model+name,'particle':model+name},'elements':[g.face_element(rect,'#body',uv)]}
   if v=='1.21.1':obj['render_type']='minecraft:translucent' if 'glass' in name else 'minecraft:solid'
   files[path]=enc(obj)
  return model+key
 def maskmodel(i):
  name=f'controller_mask_{i:02}';path=mods+name+'.json'
  if path in files:return model+name
  rows=json.loads((fx/'config/clock_colorimetry.json').read_text(encoding='utf-8-sig'))['frames_48']
  rawmask=Image.open(fx/f'textures/controller_trace/controller_trace_mask_{i:02}.png').convert('RGBA')
  groov=Image.open(fx/f'textures/controller_trace/controller_trace_groove_{i:02}.png').convert('RGBA')
  strip=Image.new('RGBA',(16,16*len(rows)))
  for j,row in enumerate(rows):
   # Fixed lighting LUT is the author's disclosed no-dynamic-skylight fallback, physical mesh is emissive.
   tab=row['day']; tint=bytes.fromhex(tab['trace_tint_hex'][1:]); pix=[]
   for a,b in zip(rawmask.getdata(),groov.getdata()):
    if a[3]:pix.append(tuple(round(c*tab['trace_luminance']) for c in tint)+(a[3],))
    elif b[3]:pix.append((150,161,171,round(b[3]*tab['groove_alpha'])))
    else:pix.append((0,0,0,0))
   im=Image.new('RGBA',(16,16));im.putdata(pix);strip.paste(im,(0,j*16))
  files[imgs+name+'.png']=png(strip);files[imgs+name+'.png.mcmeta']=enc({'animation':{'frametime':2,'interpolate':False}})
  elem=g.face_element((0,0,16,16),'#wire');elem['shade']=False;elem['from'][2]=elem['to'][2]=-.015625
  if v=='1.21.1':elem['neoforge_data']={'block_light':15,'sky_light':15,'ambient_occlusion':False}
  else:elem['light_emission']=15
  obj={'ambientocclusion':False,'textures':{'wire':model+name,'particle':model+'lpt_frame_unformed'},'elements':[elem]}
  if v=='1.21.1':obj['render_type']='minecraft:cutout'
  files[path]=enc(obj);return model+name
 for kind,original in [('frame','lpt_frame'),('glass','lpt_glass'),('placeholder','lpt_cpu_placeholder')]:
  ident=g.PREFIX+kind;parts=[]
  pt=original+'_unformed'
  files[mods+'particle_'+kind+'.json']=enc({'textures':{'particle':model+pt},'elements':[]})
  parts.append({'apply':{'model':model+'particle_'+kind}})
  for face,(rot,dirs) in g.FACES.items():
   for zone,(rect,adj) in g.ZONES.items():
    for online in ('false','true'):
     opts=[original+('_formed' if online=='true' else '_unformed')]
     if kind=='glass' and online=='true':
      opts=[original+'_formed_cap'] if face in ('up','down') or zone!='c' else [original+'_formed_side_s'+str((k+2*list(g.FACES).index(face))%8) for k in range(8)]
     for outer in ([False,True] if adj else [False]):
      cond=[{face:'false','formed':online}]
      if adj:cond.append(({'OR':[{dirs[k]:'false'} for k in adj]} if outer else {dirs[k]:'true' for k in adj}))
      refs=[{'model':model_for(n,zone,outer),**rot} for n in opts]
      parts.append({'when':{'AND':cond},'apply':refs if len(refs)>1 else refs[0]})
   if kind=='frame':
    for n in range(16):
     cond={face:'false','formed':'true','controller_online':'true'}
     for bit,d in enumerate([dirs[2],dirs[1],dirs[3],dirs[0]]):cond[d]=str(bool(n&(1<<bit))).lower()
     parts.append({'when':cond,'apply':{'model':maskmodel(n),**rot}})
  files[ar+'blockstates/'+ident+'.json']=enc({'multipart':parts})
  obj={'parent':'minecraft:block/cube_all','textures':{'all':model+pt}}
  if v=='1.21.1' and kind=='glass':obj['render_type']='minecraft:translucent'
  files[ar+'models/block/'+ident+'.json']=enc(obj)
 target=out/('Neon-B-Ceramic-Telemetry-'+v+'.zip')
 with ZipFile(target,'w',ZIP_DEFLATED) as z:
  for n,b in sorted(files.items()):z.writestr(n,b)
 print(v,len(files),hashlib.sha256(target.read_bytes()).hexdigest())
for version in g.VERSIONS:make(version)

