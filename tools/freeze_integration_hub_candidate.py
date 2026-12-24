"""Reject a partial Gradle JAR; freeze a hash-addressed candidate before game startup.
Does not publish, and never overwrites evidence."""
from pathlib import Path
import hashlib, json, sys, shutil, zipfile
ROOT=Path(__file__).resolve().parents[1]
v=sys.argv[1]; source=ROOT/'versions'/('neoforge-'+v)
jar=source/'build/libs'/('ae2lpt-neoforge-mc'+v+'-0.1.5.jar')
classes=source/'build/classes/java/main';sha=lambda b:hashlib.sha256(b).hexdigest()
raw=jar.read_bytes();digest=sha(raw)
with zipfile.ZipFile(jar) as z:
    names=set(z.namelist()); cls={n for n in names if n.endswith('.class')}; assert len(cls)>375, (v,len(cls))
    disk={p.relative_to(classes).as_posix():p for p in classes.rglob('*.class')}; assert cls==set(disk),sorted(cls^set(disk))[:10]
    for n in cls: assert sha(z.read(n))==sha(disk[n].read_bytes()),'changed while building: '+n
    for n in ['Ae2LightOptimizer','hub/HubContent','hub/HubBlock','hub/network/HubNetwork','hub/cpu/HubCpu','hub/crafting/HubCrafting','hub/addon/HubAddons','hub/ui/HubUi']:
        assert 'com/example/ae2lightoptimizer/'+n+'.class' in cls,n
    for f in [n for n in names if n.endswith('mixins.json')]:
        m=json.loads(z.read(f));base=m['package'].replace('.','/')+'/'
        for k in ('mixins','client','server'):
            entries=m.get(k,[]); assert len(entries)==len(set(entries)),('duplicate mixin',f,k)
            for c in entries: assert base+c.replace('.','/')+'.class' in cls,c
    # Final selected A: members keep their own game lighting. Do not ship the rejected
    # distributed glow protocol or hidden per-vertex overrides, even as stale Gradle classes.
    removed=('HubCoreLightMixin','HubCoreNeoLightMixin','HubVisualCoreIndex','HubClientSectionRefresh','HubBlockEntity$VisualMember')
    for n in cls:
        simple=n.rsplit('/',1)[-1].removesuffix('.class')
        assert not any(simple==k or simple.startswith(k+'$') for k in removed),('obsolete glow class',n)
    assert b'publishVisualMembers' not in z.read('com/example/ae2lightoptimizer/hub/HubBlockEntity.class')
    atlas=json.loads(z.read('assets/minecraft/atlases/blocks.json'))
    assert any(s.get('type')=='ae2lpt:hub_native_controller_mesh' for s in atlas['sources'])
    assert b'controller_lights' in z.read('com/example/ae2lightoptimizer/client/HubControllerMeshSprite.class')
    assert not any(n.startswith('assets/ae2lpt/textures/block/integration_hub/trace_') for n in names),'obsolete drawn trace'

    assert not any(n.startswith(('com/example/ae2hubprobe','com/example/ae2loprobe')) for n in cls)
    assert 'META-INF/neoforge.mods.toml' in names and b'0.1.5' in z.read('META-INF/neoforge.mods.toml')
dest=Path(sys.argv[2]).resolve()/v/digest
dest.mkdir(parents=True,exist_ok=True); out=dest/jar.name
if out.exists():assert sha(out.read_bytes())==digest
else:out.write_bytes(raw)
(dest/'manifest.json').write_text(json.dumps({'archive':jar.name,'sha256':digest,'class_count':len(cls),'all_local_class_bytes_match':True,'mixin_implementations_present':True},indent=2),encoding='utf8')
print(out)
