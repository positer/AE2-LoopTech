"""Read-only audit: separate frozen client evidence from compilation, skips and visual review.
Usage: python tools/summarize_integration_hub_evidence.py <QA-root> [--json output-file]
Non-zero after --require-all if any required scenario for the selected run is missing/not green.
Does not sign off multiple generations or silently combine different production revisions.
"""
import argparse, hashlib, json, re
from pathlib import Path

GROUPS = ('geometry','native-grid-cpu-pattern','ui-interactions','hub-crafting','channel-saturation',
          'deep-single-face-saturation','no-internal-controller','idle-chunk','power-cut','hub-addon-providers','hub-matrix','hub-quantum','hub-tianshu','hub-split-cpu','hub-eaep-upload','hub-interior-light','hub-light-restart')
def sha(p):
    h=hashlib.sha256()
    with p.open('rb') as f:
        while b:=f.read(1<<20): h.update(b)
    return h.hexdigest()
def read_run(run, groups):
    record={'run':run.name,'production_sha256':None,'probe_sha256':None,'runtime_jar_verified':False,'groups':{}}
    for name,k in [('ae2lpt-frozen','production_sha256'),('ae2hubprobe','probe_sha256')]:
        receipt=run/(name+'.jar.sha256')
        actual=run/'game'/'mods'/(name+'.jar')
        if receipt.is_file():
            m=re.search(r'\b[0-9a-fA-F]{64}\b',receipt.read_text(encoding='utf-8-sig'))
            if m:
                record[k]=m[0].lower()
                record[k+'_match']=actual.is_file() and sha(actual)==record[k]
    record['runtime_jar_verified']=all(record.get(k+'_match',False) for k in ('production_sha256','probe_sha256'))
    for s in groups:
        p=run/(s+'.json'); status='missing'; error=None
        if p.is_file():
            try:
                obj=json.loads(p.read_text(encoding='utf-8-sig'))
                if isinstance(obj,dict):
                    if obj.get('skipped'):status='skipped'
                    elif obj.get('passed') is True:status='checkpoint-only' if obj.get('scope')=='checkpoint' else 'pass'
                    elif obj.get('passed') is False or 'failure' in obj or 'error' in obj:status='fail'
                    else:status='unclassified'
                    error=obj.get('failure') or obj.get('error')
            except (ValueError,OSError) as exc:status='unreadable';error=str(exc)
        record['groups'][s]={'status':status}
        if error is not None:record['groups'][s]['error']=str(error)
        if status not in ('missing','unreadable','unclassified') and isinstance(obj,dict):
            for field in ('scope','placementDistance','completed_cases','phase','ticks'):
                if field in obj:record['groups'][s][field]=obj[field]
    return record
def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument('root',type=Path);ap.add_argument('--run',action='append',help='exact run name; repeatable')
    ap.add_argument('--group',choices=GROUPS,action='append');ap.add_argument('--json',type=Path)
    ap.add_argument('--require-all',action='store_true')
    a=ap.parse_args()
    runs=sorted(p for p in a.root.iterdir() if p.is_dir() and (p/'scene.log').is_file() and (not a.run or p.name in a.run))
    if a.run and set(a.run)-{p.name for p in runs}:ap.error('one or more selected runs missing')
    rows=[read_run(r,a.group or GROUPS) for r in runs]
    doc={'interpretation':'pass is per run, per hash, per scenario. Not a release/visual sign-off. Pending/skipped are never pass. Older failures kept.','runs':rows}
    if a.json:a.json.write_text(json.dumps(doc,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    for r in rows:print(r['run'],str(r['production_sha256'])[:10], '[jar-ok]' if r['runtime_jar_verified'] else '[JAR NOT VERIFIED]', '; '.join(k+':'+v['status'] for k,v in r['groups'].items() if v['status']!='missing'))
    if a.require_all and (not rows or any(not r['runtime_jar_verified'] or any(v['status']!='pass' for v in r['groups'].values()) for r in rows)):raise SystemExit(1)
if __name__=='__main__':main()
