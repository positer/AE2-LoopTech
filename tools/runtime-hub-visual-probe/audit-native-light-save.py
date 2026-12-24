"""Read-only Anvil BlockLight nibble audit. A saved cache is not a live native-engine pass."""
from pathlib import Path
import sys, functools, json, hashlib, gzip, zlib, runpy, collections
NBT=runpy.run_path(str(Path(__file__).with_name('audit-native-cpu-save.py')))['Nbt']
def main(source):
    root=source.resolve(strict=True)
    if not (root/'ae2lpt-frozen.jar.sha256').is_file():raise ValueError('Not an isolated frozen fixture')
    save=root/'game'/'saves'/'AE2HubVisual'
    # 26.x moved the common overworld storage under dimensions/minecraft/overworld.
    regions=[p for p in (save/'region',save/'dimensions/minecraft/overworld/region') if p.is_dir()]
    if len(regions)!=1:raise ValueError('ambiguous or absent overworld')
    region=regions[0]; digests={}
    @functools.lru_cache(None)
    def file(rx,rz):
        p=region/f'r.{rx}.{rz}.mca';raw=p.read_bytes();digests[p.name]=hashlib.sha256(raw).hexdigest();return raw
    @functools.lru_cache(None)
    def chunk(cx,cz):
        raw=file(cx>>5,cz>>5); idx=((cx&31)+32*(cz&31))*4;start=int.from_bytes(raw[idx:idx+3],'big')*4096
        if not start:raise ValueError(f'Not saved {(cx,cz)}')
        length=int.from_bytes(raw[start:start+4],'big');typ=raw[start+4];data=raw[start+5:start+4+length]
        if typ not in (1,2,3) or len(data)!=length-1:raise ValueError(f'unsupported or incomplete native chunk: {typ}')
        nbt=NBT(({1:gzip.decompress,2:zlib.decompress,3:lambda x:x}[typ])(data)).root()
        if (nbt.get('xPos'),nbt.get('zPos'))!=(cx,cz):raise ValueError('wrong native chunk')
        return {s['Y']:s for s in nbt['sections']}
    def get(x,y,z):
        sections=chunk(x>>4,z>>4)
        # Empty or absent native data layer is distinguishable from an explicit stored zero.
        d=sections.get(y>>4,{}).get('BlockLight')
        if d is None:return 'absent'
        if len(d)!=2048:raise ValueError('not a native full nibble layer')
        i=((y&15)<<8)|((z&15)<<4)|(x&15)
        return str((d[i>>1]>>((i&1)*4))&15)
    def hist(base,edge):
        a,b,c=base
        return dict(collections.Counter(get(a+x,b+y,c+z) for x in range(1,edge-1) for y in range(1,edge-1) for z in range(1,edge-1)))
    print(json.dumps({'scope':'Closed QA world raw native Anvil cache only. Absent section is distinct; neither result is proof of live light.','source':root.name,
                      'main64':hist((526,254,526),6),'max1331':hist((568,245,526),13),'native_ore':get(548,255,527),'sha256_of_regions':digests},indent=2))
if __name__=='__main__':main(Path(sys.argv[1]))
