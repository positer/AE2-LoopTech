"""Prove a material-only build changes exactly the expected runtime asset by archive bytes.
A SHA change on its own says nothing about which resource or class changed."""
from pathlib import Path
import argparse,zipfile,hashlib,json
asset='assets/ae2lpt/textures/block/integration_hub/frame_controller_gray.png'
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def members(p):
    with zipfile.ZipFile(p) as z:
        if len(z.namelist())!=len(set(z.namelist())):raise ValueError('duplicate ZIP paths')
        return {n:hashlib.sha256(z.read(n)).hexdigest() for n in z.namelist() if not n.endswith('/')}
def main():
    a=argparse.ArgumentParser();a.add_argument('previous',type=Path);a.add_argument('current',type=Path);a.add_argument('--output',type=Path);args=a.parse_args()
    x,y=members(args.previous),members(args.current);diff=sorted(n for n in x.keys()|y.keys() if x.get(n)!=y.get(n))
    res={'previous':digest(args.previous),'current':digest(args.current),'per_entry_count':len(y),'changed_uncompressed_entries':diff,'old_frame':x.get(asset),'new_frame':y.get(asset),'only_frame_changed':diff==[asset]}
    print(json.dumps(res,indent=2))
    if args.output:
        with args.output.open('x',encoding='utf8') as f:json.dump(res,f,indent=2);f.write('\n')
    if not res['only_frame_changed']:raise SystemExit(1)
if __name__=='__main__':main()
