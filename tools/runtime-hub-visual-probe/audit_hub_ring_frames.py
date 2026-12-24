"""Measure the unchanged inside trim and changing outside trim in real same-camera screenshots.

World coordinates are projected onto the true north face, at the centers of its trim texels.
This deliberately avoids resampled/composited screenshot data and digits on the glazing.
"""
from collections import Counter
import json
from math import cos, sin, tan, radians
from pathlib import Path
import sys
from PIL import Image

def compare(folder):
    d=Path(folder)
    flags=json.loads((d/'hub-rgb-ring.json').read_text(encoding='utf8'))
    assert flags['passed'],flags
    shots=['06-ring-online-phase-a','07-ring-online-phase-b','08-ring-formed-no-controller']
    assert flags[shots[0]]['controller_online'] and flags[shots[1]]['controller_online'] and not flags[shots[2]]['controller_online']
    cameras=[x.split('camera=')[1] for x in (d/'light-scene.log').read_text(encoding='utf8').splitlines() if 'actual framebuffer' in x]
    assert len(cameras)==3 and len(set(cameras))==1,cameras
    imgs=[Image.open(d/'screenshots'/(p+'.png')).convert('RGB') for p in shots]
    W,H=imgs[0].size
    assert all(im.size==(1280,800) for im in imgs)
    yaw,pitch=map(radians,(11,7))
    eye=list(map(float,cameras[0].strip('()').split(',')));eye[1]+=1.7775000333786
    forward=(-sin(yaw)*cos(pitch),-sin(pitch),cos(yaw)*cos(pitch))
    right=(-cos(yaw),0,-sin(yaw));up=(-sin(yaw)*sin(pitch),cos(pitch),cos(yaw)*sin(pitch))
    def project(x,y):
        vec=(x-eye[0],y-eye[1],526-eye[2]); scale=(H/2/tan(radians(21)))/sum(a*b for a,b in zip(vec,forward))
        return (round(W/2+sum(a*b for a,b in zip(vec,right))*scale),round(H/2-sum(a*b for a,b in zip(vec,up))*scale))
    def quad(x,X,y,Y):
        points=[(x,y),(x,Y),(X,y),(X,Y)]
        for t in (.08,.20,.34,.48,.62,.81,.92):
            points += [(x+(X-x)*t,y),(x+(X-x)*t,Y),(x,y+(Y-y)*t),(X,y+(Y-y)*t)]
        return [project(x,y) for x,y in points]
    e=1/32
    outer=quad(526+e,532-e,254+e,260-e)
    inner=quad(527-e,531+e,255-e,259+e)
    px=lambda im,points:[im.getpixel(p) for p in points]
    def diff(a,b):return max(abs(x-y) for x,y in zip(a,b))
    a,b,c=imgs
    edges=[diff(l,r) for l,r in zip(px(a,outer),px(b,outer))]
    i_diff=[diff(l,r) for l,r in zip(px(a,inner),px(b,inner))]
    noctl_delta=max(diff(l,r) for l,r in zip(px(a,inner),px(c,inner)))
    i_sat=[max(p)-min(p) for p in px(a,inner)]
    assert sum(x>=12 for x in edges)>=28,edges
    assert max(i_diff)<=1,(i_diff,inner)
    assert max(i_sat)<=8,(i_sat,inner)
    result=dict(camera=cameras[0],samples_per_ring=len(inner),outer_changed_count=sum(x>=12 for x in edges),
           outer_channel_delta_bounds=[min(edges),max(edges)],inner_max_delta=max(i_diff),inner_max_rgb_spread=max(i_sat),
           neutral_inner_mode=Counter(px(a,inner)).most_common(1)[0][0],
           offline_screenshot_visual_settled=(noctl_delta<=1),outer_phase_a=Counter(px(a,outer)).most_common(1)[0][0],
           outer_phase_b=Counter(px(b,outer)).most_common(1)[0][0],
           real_touch_break_reform={k:v for k,v in flags.items() if v is True and k!='passed'})
    (d/'native-ring-pixel-audit.json').write_text(json.dumps(result,indent=2),encoding='utf8')
    print(d.name,json.dumps(result))
for s in sys.argv[1:]:
    compare(s)