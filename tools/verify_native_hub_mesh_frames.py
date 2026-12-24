"""Measure unedited fixed-camera screenshots: controller mask, neighbouring
body, and outer RGB separately. Defaults match the 1280x800 Ring QA camera.
Pass --roi and --edge for a changed resolution or viewport."""
import argparse,json
from pathlib import Path
import numpy as np
from PIL import Image

def box(s): return tuple(map(int,s.split(',')))
p=argparse.ArgumentParser(__doc__)
p.add_argument('folder',type=Path)
p.add_argument('--roi',type=box,default=(520,90,760,160))
p.add_argument('--edge',type=box,default=(405,87,535,182))
a=p.parse_args()
groups={g:sorted((a.folder/'screenshots').glob('mesh-controller-'+g+'-*.png'))
        for g in ('powered','unpowered','absent')}
assert list(map(len,groups.values()))==[13,4,4],groups

def arr(f,b): return np.asarray(Image.open(f).convert('RGB').crop(b),dtype=np.float32)
def lum(x):return x @ np.array([.2126,.7152,.0722])
powered=np.stack([lum(arr(f,a.roi)) for f in groups['powered']])
off=np.stack([lum(arr(f,a.roi)) for g in ('unpowered','absent') for f in groups[g]])
mask=(powered.max(axis=0)-off.mean(axis=0))>18
baseline=(abs(powered.max(axis=0)-off.mean(axis=0))<2) & ((powered.max(axis=0)-powered.min(axis=0))<2)
assert mask.mean()>.06 and baseline.mean()>.15,(mask.mean(),baseline.mean())
result={'mask_pixels':int(mask.sum()),'body_pixels':int(baseline.sum()),'roi':a.roi,'edge_roi':a.edge,'frames':{}}
for name,files in groups.items():
    group=[]
    for f in files:
        y=lum(arr(f,a.roi));o=arr(f,a.edge);chroma=o.max(axis=-1)-o.min(axis=-1)
        # The connected one-pixel ring is colorful; sky blue is outside this ROI.
        # Report chroma (not network glow) for an independent region.
        group.append([f.stem,round(float(y[mask].mean()),3),round(float(y[baseline].mean()),3),round(float(np.quantile(chroma,.97)),3)])
    result['frames'][name]=group
v={n:[r[1]-r[2] for r in group] for n,group in result['frames'].items()}
result.update(pulse_span=max(v['powered'])-min(v['powered']),off_residual=max(abs(z) for k in ('unpowered','absent') for z in v[k]))
result['passed']=result['pulse_span']>16 and result['off_residual']<5
(a.folder/'native-mesh-frame-audit.json').write_text(json.dumps(result,indent=2))
print(json.dumps(result))
raise SystemExit(0 if result['passed'] else 1)
