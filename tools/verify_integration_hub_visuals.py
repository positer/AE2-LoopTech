"""Exhaust every hub direction/connection/formed combination using the actual generated JSON."""
import itertools,json
from pathlib import Path
from PIL import Image,ImageChops
import generate_integration_hub_visuals as g
def match(expr,state):
    return all((all(match(x,state) for x in v) if k=='AND' else any(match(x,state) for x in v) if k=='OR' else state[k]==v) for k,v in expr.items())
def run(v):
    root=g.ROOT/f'versions/neoforge-{v}/src/main/resources/assets/ae2lpt'
    block=root/'models/block/integration_hub'
    tex=root/'textures/block/integration_hub'
    def read(p):return json.loads(p.read_text(encoding='utf8'))
    forms=0;votes=0
    for kind in g.KINDS:
        parts=read(root/'blockstates'/(g.PREFIX+kind+'.json'))['multipart']
        for values in itertools.product(('false','true'),repeat=8):
            state=dict(zip((*g.FACES,'formed','controller_online'),values)); slots={}
            for item in parts:
                if not match(item.get('when',{}),state):continue
                mods=item['apply'] if isinstance(item['apply'],list) else [item['apply']]
                chosen=mods[0];name=chosen['model'].split('/')[-1]
                if name.startswith('particle_'):continue
                if name.startswith('native_mesh_'):
                    assert kind=='frame' and state['formed']==state['controller_online']=='true'
                    assert (block/(name+'.json')).exists()
                    continue
                style,zone=name.rsplit('_',1)
                if style.startswith('frame_'):
                    assert kind=='frame'
                    style=style[6:].split('_bound_')[0]
                face=next(f for f,(xyz,_) in g.FACES.items() if xyz=={key:value for key,value in chosen.items() if key in ('x','y')})
                key=(face,zone)
                assert key not in slots,(state,key)
                slots[key]=style
                for m in mods:
                    assert (block/(m['model'].split('/')[-1]+'.json')).exists()
                if style.startswith('stream_'):
                    assert kind=='glass' and face not in ('down','up') and state['formed']=='true' and zone=='c'
            for face,(_,dirs) in g.FACES.items():
                for z,(_,edge) in g.ZONES.items():
                    if kind=='frame' and state['formed']=='true':
                        raw={d:state[d]=='true' for d in g.FACES}
                        if g.valid_shape_bits(tuple(raw.values())):
                            expect=g.formed_frame_palette(raw,face,z)
                        else:
                            expect='frame_controller_gray' if not raw[face] else None
                        if expect is None: assert (face,z) not in slots,(state,face,z);continue
                        normalized=expect[6:].split('_bound_')[0]
                        assert slots[face,z]==normalized,(state,face,z,slots[face,z],normalized)
                        votes+=1;continue
                    if state[face]=='true': assert (face,z) not in slots;continue
                    required_border=any(state[dirs[i]]=='false' for i in edge)
                    if kind=='frame' and len(edge)==2 and all(state[dirs[i]]=='true' for i in edge) and all(state[dirs[i^1]]=='false' for i in edge):
                        required_border=True
                    style=slots[face,z]
                    if required_border:assert style==('spectral' if state['formed']=='true' else 'silver')
                    else:assert style not in ('spectral','silver')
                    votes+=1
            forms+=1
    assert all((tex/f'stream_{k}.png').exists() for k in range(g.VARIANTS))
    strips=[Image.open(tex/f'stream_{k}.png').convert('RGBA') for k in range(g.VARIANTS)]
    assert all(im.size==(32,32*128) for im in strips)
    assert len(set(im.tobytes() for im in strips))==len(strips)
    return dict(minecraft=v,blockstates=forms,visible_surface_regions=votes,stream_variants=len(strips),visual_acceptance='not determined by this test')
if __name__=='__main__': print(json.dumps([run(v) for v in g.VERSIONS],indent=2))
