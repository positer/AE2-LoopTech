"""Build the hub's vanilla connected multipart models/sprites (no per-block render tick).
Requires Python 3.10+ and Pillow. Run at the repository root or from any directory.
The two targets are written independently, with native render/material conventions.
"""
from __future__ import annotations
import colorsys, io, itertools, json, math, random
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
VERSIONS = ('1.21.1', '26.1.2')
PREFIX = 'loop_integration_hub_'
MODEL = 'ae2lpt:block/integration_hub/'
TEX = 'ae2lpt:block/integration_hub/'
KINDS = ('frame', 'glass', 'placeholder')
# Local image edges (left,right,top,bottom) of a north-facing model after native rotation.
FACES = {
    'north': ({}, ('east','west','up','down')),
    'east': ({'y':90}, ('south','north','up','down')),
    'south': ({'y':180}, ('west','east','up','down')),
    'west': ({'y':270}, ('north','south','up','down')),
    'up': ({'x':270}, ('east','west','south','north')),
    'down': ({'x':90}, ('east','west','north','south')),
}
# Disjoint faces: no full cube hidden under a coplanar trim, no translucent double draw.
ZONES = {
    'c':((1,1,15,15),()), 'l':((0,1,1,15),(0,)), 'r':((15,1,16,15),(1,)),
    't':((1,0,15,1),(2,)), 'b':((1,15,15,16),(3,)),
    'lt':((0,0,1,1),(0,2)), 'rt':((15,0,16,1),(1,2)),
    'lb':((0,15,1,16),(0,3)), 'rb':((15,15,16,16),(1,3)),
}
VARIANTS = 5
GLYPHS = ('111101101101111','010110010010111')
CPU = 'ae2:block/crafting/unit'
# Medium shell grey sampled from actual AE2 controller.png in both pinned generations.
# This constant colors our own satin grain; no upstream PNG or arrangement is copied.
CONTROLLER_SHELL_GREY = (154,159,180)
# One fixed 15-channel darker step, retaining the original hue relationships.
FRAME_BODY_GREY = tuple(c - 15 for c in CONTROLLER_SHELL_GREY)
FRAME_EDGE_GREY = (119,126,147)
INNER_RING_GREY = (156,156,156)
def dump(file, obj):
    file.parent.mkdir(parents=True,exist_ok=True)
    file.write_text(json.dumps(obj,ensure_ascii=False,separators=(',',':'))+'\n',encoding='utf8')
def sprite(path, name, frames, ticks=None, interp=False):
    strip = Image.new('RGBA',(frames[0].width,frames[0].height*len(frames)))
    for i,im in enumerate(frames): strip.paste(im,(0,im.height*i))
    path.mkdir(parents=True,exist_ok=True)
    strip.save(path/(name+'.png'),optimize=True)
    if len(frames)>1: dump(path/(name+'.png.mcmeta'),{'animation':{'frametime':ticks,'interpolate':interp}})
def textures(path):
    # Nearly white satin ceramic. Very low contrast fine grain avoids obvious tiled faux rivets.
    rng=random.Random(3373)
    white=Image.new('RGBA',(32,32))
    frame_gray=Image.new('RGBA',(32,32))
    glass=Image.new('RGBA',(32,32),(62,80,91,77))
    for y in range(32):
        for x in range(32):
            grain=rng.choices([-1,0,1],[1,5,1])[0]
            white.putpixel((x,y),(239+grain,241+grain,242+grain,255))
            glass.putpixel((x,y),(62,80,91,77+grain))
            frame_gray.putpixel((x,y),tuple(v+grain for v in FRAME_BODY_GREY)+(255,))
    sprite(path,'ceramic',[white]);sprite(path,'pane',[glass]);sprite(path,'frame_controller_gray',[frame_gray])
    sprite(path,'silver',[Image.new('RGBA',(16,16),(151,160,165,255))])
    sprite(path,'frame_inner_silver',[Image.new('RGBA',(16,16),INNER_RING_GREY+(255,))])
    hues=[]
    for k in range(48):
        rgb=tuple(round(c*255) for c in colorsys.hsv_to_rgb(k/48,.65,.95))
        hues.append(Image.new('RGBA',(16,16),rgb+(255,)))
    # All trims share this one atlas sprite and therefore precisely one phase.
    sprite(path,'spectral',hues,4,True)
    # A: the existing 1/16 edge is two texels wide. Relieve only its inner texel,
    # never add a seam or widen the perimeter; glass and CPU blanks keep their old art.
    for name,base_frames in [('silver',[FRAME_EDGE_GREY+(255,)]),('spectral',[im.getpixel((0,0)) for im in hues])]:
        for zone,(rect,edges) in ZONES.items():
            if not edges:continue
            frames=[]
            for color in base_frames:
                im=Image.new('RGBA',(32,32),color)
                for y in range(32):
                    for x in range(32):
                        dist=[x,31-x,y,31-y]
                        inward=min(dist[i] for i in edges)
                        t=(.26 if name=='silver' else .17) if inward==1 else .03
                        im.putpixel((x,y),tuple(round(c+(245-c)*t) for c in color[:3])+(255,))
                frames.append(im)
            sprite(path,'frame_'+name+'_'+zone,frames,4,True)
    for variant in range(VARIANTS):
        rng=random.Random(0xAE222+variant*101); runs=[]
        for i in range(3):
            runs.append((rng.randint(4,24),i*42+rng.randint(0,25)+variant*17,
                         [rng.randrange(2) for _ in range(rng.randint(1,4))]))
        frames=[]
        for t in range(128):
            frame=glass.copy()
            for xx,phase,digits in runs:
                head=(t-phase)%128-5
                for j,bit in enumerate(digits):
                    top=head-6*j
                    for k,b in enumerate(GLYPHS[bit]):
                        y=top+k//3
                        if b!='1' or y<2 or y>29:continue
                        a=min(1.,(y-1)/4,(30-y)/4)*(1-.15*j)
                        # Constant cold silver/cyan, never cycles the glass body through RGB.
                        bg=glass.getpixel((xx+k%3,y))
                        target=(161,237,230,199)
                        frame.putpixel((xx+k%3,y),tuple(round(v+(w-v)*a) for v,w in zip(bg,target)))
            frames.append(frame)
        sprite(path,f'stream_{variant}',frames,3)
def face_element(rect, material, uv=None):
    x,y,X,Y=rect
    return {'from':[16-X,16-Y,0],'to':[16-x,16-y,0],
            'faces':{'north':{'uv':list(uv or rect),'texture':material,'cullface':'north'}}}
def make_model(v,style,zone):
    rect=ZONES[zone][0]
    base=(style+'_'+zone if style in ('frame_silver','frame_spectral') else {'ceramic':'ceramic','cpu':'ceramic','pane':'pane','silver':'silver','spectral':'spectral'}.get(style,style))
    if '_bound_' in style:
        sty,eff=style.split('_bound_');base=sty+'_'+eff
    tex={'body':TEX+base,'particle':TEX+base}
    els=[face_element(rect,'#body')]
    if style=='cpu':
        tex['chip']=CPU
        els=[face_element(r,'#body') for r in [(1,1,15,4),(1,12,15,15),(1,4,4,12),(12,4,15,12)]]
        els.append(face_element((4,4,12,12),'#chip',(0,0,16,16)))
    obj={'textures':tex,'elements':els}
    if v=='1.21.1':
        obj['render_type']='minecraft:translucent' if base=='pane' or base.startswith('stream') else 'minecraft:solid'
    return obj
def model_ref(style,z,rot):
    return {'model':MODEL+style+'_'+z,**rot}
OPPOSITE = dict(zip(FACES,('south','west','north','east','down','up')))
DIRECTIONS = tuple(FACES)

def formed_frame_palette(raw, face, zone):
    """Per exterior texel: original geometry, certified perimeter, no new blockstate property."""
    edge_frame = any(raw[d] and raw[OPPOSITE[d]] for d in FACES)
    rail = {d:raw[d] and (not edge_frame or raw[OPPOSITE[d]]) for d in FACES}
    glass = {d:edge_frame and raw[d] and not raw[OPPOSITE[d]] for d in FACES}
    if rail[face]: return None
    _,dirs=FACES[face]
    _,adj=ZONES[zone]
    open_edges=[i for i in adj if not rail[dirs[i]]]
    concave=(len(adj)==2 and not open_edges and all(not rail[dirs[i^1]] for i in adj))
    if not open_edges and not concave: return 'frame_controller_gray'
    if raw[face] or concave or any(glass[dirs[i]] for i in open_edges):
        return 'frame_inner_silver'
    effective=''.join('lrtb'[i] for i in open_edges)
    return 'frame_spectral_bound_'+effective

def valid_shape_bits(bits):
    pairs=sum(bits[DIRECTIONS.index(d)] and bits[DIRECTIONS.index(OPPOSITE[d])] for d in ('north','east','up'))
    return (sum(bits)==3 and pairs==0) or (sum(bits)==4 and pairs==1)

def add_formed_frame_models(v,modeldir,parts):
    variants=list(itertools.product((False,True),repeat=6))
    for face,(rot,dirs) in FACES.items():
        for zone,(rr,adj) in ZONES.items():
            selected={}
            for bits in variants:
                raw=dict(zip(DIRECTIONS,bits))
                if valid_shape_bits(bits):
                    style=formed_frame_palette(raw,face,zone)
                else:
                    # A migrated save may supply the former rail-only state until world
                    # reconciliation. Keep an opaque neutral face, never flash an inner rim.
                    style='frame_controller_gray' if not raw[face] else None
                if style is None: continue
                mask={d:str(bit).lower() for d,bit in zip(DIRECTIONS,bits)}
                selected.setdefault(style,[]).append(mask)
                if style=='frame_controller_gray' and valid_shape_bits(bits):
                    selected.setdefault('native_mesh',[]).append(mask)
            for style,masks in selected.items():
                rules=masks[0] if len(masks)==1 else {'OR':masks}
                must={'formed':'true'}
                if style=='native_mesh':
                    must['controller_online']='true'
                    elem=face_element(rr,'#wire');elem['from'][2]=elem['to'][2]=-.015625
                    obj={'textures':{'wire':TEX+'native_controller_mesh','particle':TEX+'frame_controller_gray'},'elements':[elem]}
                    if v=='1.21.1':obj['render_type']='minecraft:cutout'
                else:
                    obj=make_model(v,style,zone)
                dump(modeldir/(style+'_'+zone+'.json'),obj)
                parts.append({'when':{'AND':[must,rules]},'apply':model_ref(style,zone,rot)})

def build(v):
    a=ROOT/f'versions/neoforge-{v}/src/main/resources/assets/ae2lpt'
    modeldir=a/'models/block/integration_hub'
    textures(a/'textures/block/integration_hub')
    for kind in KINDS:
        ident=PREFIX+kind
        body={'glass':'pane','frame':'frame_controller_gray','placeholder':'ceramic'}[kind]
        parts=[{'apply':{'model':MODEL+'particle_'+body}}]
        dump(modeldir/('particle_'+body+'.json'),{'textures':{'particle':TEX+body},'elements':[]})
        for face,(rot,dirs) in FACES.items():
            side=face not in ('up','down')
            for zone,(rect,adj) in ZONES.items():
                # The neighboring normals need not render against another identical block at all.
                face_open={face:'false'}
                if kind=='frame':face_open['formed']='false'
                def part(style, extra):
                    st=[style] if isinstance(style,str) else style
                    refs=[]
                    for s in st:
                        dump(modeldir/(s+'_'+zone+'.json'),make_model(v,s,zone))
                        refs.append(model_ref(s,zone,rot))
                    parts.append({'when':{'AND':[face_open,extra]} if extra else face_open,
                                  'apply':refs[0] if len(refs)==1 else refs})
                if not adj:
                    if kind=='glass' and side:
                        part(body,{'formed':'false'})
                        # Native weighted block model selection is seeded by block position.
                        sh=(list(FACES).index(face)*2)%VARIANTS
                        part([f'stream_{(n+sh)%VARIANTS}' for n in range(VARIANTS)],{'formed':'true'})
                    else:part('cpu' if kind=='placeholder' else body,{})
                    continue
                # If every neighbor along this in-plane edge/corner matches, eliminate the seam.
                joined={dirs[i]:'true' for i in adj}
                if kind=='frame' and len(adj)==2:
                    # Concave window corner in a cubic shell: both arms meet on this corner
                    # block; neither cardinal neighbor is glass, so cardinal CTM alone leaves a
                    # 1/16 notch. The opposite empty directions distinguish the elbow from a tile run.
                    opposite=[dirs[i^1] for i in adj]
                    part(body,{'AND':[joined,{'OR':[{d:'true'} for d in opposite]}]})
                    for enabled,mat in (('false','silver'),):
                        part('frame_'+mat+'_bound_'+zone,{**joined,**{d:'false' for d in opposite},'formed':enabled})
                else:part(body,joined)
                needs_trim=({'OR':[{dirs[i]:'false'} for i in adj]} if len(adj)>1 else {dirs[adj[0]]:'false'})
                for formed,style in ((('false','silver'),) if kind=='frame' else (('false','silver'),('true','spectral'))):
                    if kind=='frame' and len(adj)==2:
                        # In a straight joined run, a corner pixel belongs to only the unjoined
                        # edge. Do not put a little 1px dark notch at every block boundary.
                        for mask in (1,2,3):
                            effective=''.join('lrtb'[edge] for j,edge in enumerate(adj) if mask&(1<<j))
                            rule={dirs[edge]:('false' if mask&(1<<j) else 'true') for j,edge in enumerate(adj)}
                            part('frame_'+style+'_bound_'+effective,{'AND':[{'formed':formed},rule]})
                    else:part(('frame_'+style) if kind=='frame' else style,{'AND':[{'formed':formed},needs_trim]})
        if kind=='frame':add_formed_frame_models(v,modeldir,parts)
        dump(a/'blockstates'/(ident+'.json'),{'multipart':parts})
        # Item draws the complete isolated unformed block, not a disconnected rotation of a face.
        # Standalone item model uses an explicitly generated block preview atlas sprite (except CPU).
        tex={'body':TEX+body,'trim':TEX+'silver','chip':CPU,'particle':TEX+body}
        els=[]
        masks=[((1,1,15,15),'#body',None)] if kind!='placeholder' else [
            (r,'#body',None) for r in [(1,1,15,4),(1,12,15,15),(1,4,4,12),(12,4,15,12)]]
        if kind=='placeholder':masks.append(((4,4,12,12),'#chip',(0,0,16,16)))
        masks += [(r,'#trim',None) for r in [(0,0,16,1),(0,15,16,16),(0,1,1,15),(15,1,16,15)]]
        if kind=='frame':
            masks=[((1,1,15,15),'#body',None)]
            for zz,(rr,ad) in ZONES.items():
                if not ad:continue
                tex['bevel_'+zz]=TEX+'frame_silver_'+zz
                masks.append((rr,'#bevel_'+zz,None))
        for (x,y,X,Y),mat,uv in masks:
            for f, span in [('north',([16-X,16-Y,0],[16-x,16-y,0])),
                            ('south',([x,16-Y,16],[X,16-y,16])),
                            ('east',([16,16-Y,16-X],[16,16-y,16-x])),
                            ('west',([0,16-Y,x],[0,16-y,X])),
                            ('up',([x,16,y],[X,16,Y])),
                            ('down',([x,0,16-Y],[X,0,16-y]))]:
                els.append({'from':span[0],'to':span[1],'faces':{f:{'texture':mat,'uv':list(uv or (x,y,X,Y)),'cullface':f}}})
        item={'parent':'minecraft:block/block','textures':tex,'elements':els}
        if v=='1.21.1' and kind=='glass':item['render_type']='minecraft:translucent'
        dump(a/'models/block'/(ident+'.json'),item)
        dump(a/'models/item'/(ident+'.json'),{'parent':'ae2lpt:block/'+ident})
        if v!='1.21.1':dump(a/'items'/(ident+'.json'),{'model':{'type':'minecraft:model','model':'ae2lpt:item/'+ident}})
if __name__=='__main__':
    for version in VERSIONS:build(version)
