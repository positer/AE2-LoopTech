"""Audit actual baked zone rectangles and animation assignment for all six hub faces."""
from functools import lru_cache
from itertools import combinations
from PIL import Image, ImageChops, ImageDraw
import json
import generate_integration_hub_visuals as g
from verify_integration_hub_visuals import match

VEC={'up':(0,1,0),'down':(0,-1,0),'east':(1,0,0),'west':(-1,0,0),'north':(0,0,-1),'south':(0,0,1)}
def plus(p,d): return tuple(a+b for a,b in zip(p,VEC[d]))
def coordinates(size,face,x,y):
    # Explicit spatial construction: horizontal x goes towards the texture's right,
    # y goes down, while the normal coordinate is fixed to the cube's outward plane.
    rot,dirs=g.FACES[face]
    def set_coordinate(vect,index):
        ax=next(i for i,x in enumerate(vect) if x)
        p[ax]=index if vect[ax]>0 else size-1-index
    p=[0]*3
    set_coordinate(VEC[face],size-1)
    set_coordinate(VEC[dirs[1]],x)
    set_coordinate(VEC[dirs[3]],y)
    return tuple(p)

def audit(v):
    assets=g.ROOT/f'versions/neoforge-{v}/src/main/resources/assets/ae2lpt'
    data={k:json.loads((assets/'blockstates'/(g.PREFIX+k+'.json')).read_text())['multipart'] for k in ('frame','glass')}
    @lru_cache(None)
    def model(n):
        m=json.loads((assets/'models/block/integration_hub'/(n+'.json')).read_text())
        if not m['elements']: return None,None
        uv=m['elements'][0]['faces']['north']['uv']
        if n.startswith('native_mesh_'): return 'wire',uv
        if 'inner_silver' in n:return 'inner',uv
        if 'spectral' in n:return 'rgb',uv
        if 'silver' in n:return 'idle',uv
        return None,None
    @lru_cache(None)
    def tile(k,face,edges,enabled,online):
        rot,dirs=g.FACES[face]
        state={d:str(b).lower() for d,b in zip(g.FACES,edges)}
        state.update(formed=str(enabled).lower(),controller_online=str(online).lower())
        layers={t:Image.new('L',(16,16)) for t in ('rgb','inner','idle','wire')}
        for part in data[k]:
            if not match(part.get('when',{}),state):continue
            val=part['apply'];ref=val[0] if isinstance(val,list) else val
            if {key:ref[key] for key in ('x','y') if key in ref}!=rot:continue
            t,uv=model(ref['model'].split('/')[-1])
            if t is None: continue
            x,y,X,Y=uv
            ImageDraw.Draw(layers[t]).rectangle((x,y,X-1,Y-1),fill=255)
        for a,b in combinations(layers,2):
            assert not ImageChops.multiply(layers[a],layers[b]).getbbox(),(v,face,k,state,a,b)
        return layers
    count=0
    for size in range(3,14):
        def kind(p):
            if not all(0<=i<size for i in p):return None
            count=sum(i in (0,size-1) for i in p)
            return 'frame' if count>=2 else 'glass' if count else 'inside'
        E=size*16
        outer=Image.new('L',(E,E));ImageDraw.Draw(outer).rectangle((0,0,E-1,E-1),outline=255)
        inner=Image.new('L',(E,E));ImageDraw.Draw(inner).rectangle((15,15,E-16,E-16),outline=255)
        vacant=Image.new('L',(E,E))
        for face in g.FACES:
            for formed,online in ((False,False),(True,False),(True,True)):
                field={t:Image.new('L',(E,E)) for t in ('rgb','inner','idle','wire')}
                for y in range(size):
                    for x in range(size):
                        p=coordinates(size,face,x,y)
                        k=kind(p)
                        adj=[kind(plus(p,d)) for d in g.FACES]
                        bits=tuple(n is not None if formed and k=='frame' else (n==k or k=='glass' and n=='frame') for n in adj)
                        for t,im in tile(k,face,bits,formed,online).items():
                            field[t].paste(im,(x*16,y*16))
                expected={'rgb':outer,'inner':inner,'idle':vacant} if formed else {'rgb':vacant,'inner':vacant,'idle':ImageChops.lighter(outer,inner)}
                for t,ref in expected.items():
                    diff=ImageChops.difference(field[t],ref)
                    if diff.getbbox():raise AssertionError((v,size,face,formed,online,t,diff.getbbox()))
                assert bool(field['wire'].getbbox()) == online,(v,size,face,online)
                count+=1
    inside_checked=set()
    for face in g.FACES:
        for y in range(5):
            for x in range(5):
                p=coordinates(5,face,x,y)
                def at(q):
                    if not all(0<=i<5 for i in q):return None
                    count=sum(i in (0,4) for i in q)
                    return 'frame' if count>=2 else 'glass' if count else 'inside'
                if at(p)!='frame':continue
                nbr=[at(plus(p,d)) for d in g.FACES];raw=tuple(n is not None for n in nbr)
                for d,n in zip(g.FACES,nbr):
                    if n!='glass':continue
                    inside_checked.add((d,raw))
                    assert not tile('frame',d,raw,True,True)['rgb'].getbbox(),(v,d,raw,'interior-facing plane emits RGB')
    assert len(inside_checked)==24
    from collections import Counter
    src=assets/'textures/block/integration_hub'
    neutral=Image.open(src/'frame_inner_silver.png').convert('RGBA')
    assert neutral.size==(16,16) and not (src/'frame_inner_silver.png.mcmeta').exists()
    assert Counter(neutral.getdata()) == {(156,156,156,255):256}
    assert Image.open(src/'spectral.png').height>16
    print(v,count,'surfaces: one RGB exterior, one continuous static grey interior; optional wire disjoint;',len(inside_checked),'inward faces also contain no RGB')
if __name__=='__main__':
    for version in g.VERSIONS:audit(version)