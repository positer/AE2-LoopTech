"""Clone only a cleanly completed probe's own ephemeral save. Never use a player profile."""
from pathlib import Path
import sys,os,hashlib,json,shutil
def sha(p):
    h=hashlib.sha256()
    with p.open('rb') as f:
        while b:=f.read(1<<20):h.update(b)
    return h.hexdigest()
def main():
    source,dest,frozen=(Path(s).resolve(strict=True) for s in sys.argv[1:4]); name=sys.argv[4]
    names=name.split(',')
    light=names==['HubColdLightScene']
    if not light and (not 1<=len(names)<=2 or len(set(names))!=len(names) or not set(names)<=set(('HubSplitProbe','HubTianshuProbe'))):raise ValueError('CPU checkpoint probes only')
    if source.parent!=dest.parent or source==dest:raise ValueError('both runs must be different siblings within the QA evidence root')
    if not (source/'ae2lpt-frozen.jar.sha256').is_file() or not(source/'scene.log').is_file():raise ValueError('source not a frozen probe output')
    prior_jar=source/'game'/'mods'/'ae2lpt-frozen.jar'
    digest=sha(frozen)
    if digest!=(source/'ae2lpt-frozen.jar.sha256').read_text('ascii').strip().lower() or not prior_jar.is_file() or sha(prior_jar)!=digest:raise ValueError('different production JAR')
    manifests=[('tianshu' if n=='HubTianshuProbe' else 'split')+'-restart.properties' for n in names]
    if light:
        manifests=['hub-interior-light.json']
        first=json.loads((source/manifests[0]).read_text('utf8'))
        final=first.get('persisted_world_for_optional_cold_restart',{})
        if first.get('passed') is not True or final.get('hub_histogram')!={'15':64} or final.get('max_13_cube_histogram')!={'0':1331} or final.get('native_ore_light')!=9:raise ValueError('light scene did not prove persisted final state')
    for manifest in manifests:
        if not (source/manifest).is_file():raise ValueError('no recorded checkpoint for '+manifest)
    if (source/'game'/'mods'/'ae2lpt-frozen.jar').resolve().parent != (source/'game'/'mods').resolve():raise ValueError('unexpected mod path')
    a={x.name:sha(x) for x in (source/'game'/'mods').glob('*.jar') if x.name not in ('ae2lpt-frozen.jar','ae2hubprobe.jar')}
    b={x.name:sha(x) for x in (dest/'game'/'mods').glob('*.jar') if x.name not in ('ae2lpt-frozen.jar','ae2hubprobe.jar')}
    if a!=b:raise ValueError('addon JARs changed across restart')
    old_path=source/'game'/'saves'/'AE2HubVisual';old=old_path.resolve(strict=True)
    if old!=old_path or not (old/'level.dat').is_file():raise ValueError('expected isolated regular world')
    def plain(p):
        if p.is_symlink() or (hasattr(os.path,'isjunction') and os.path.isjunction(p)):raise ValueError('links in source world are not allowed')
    for root,ds,fs in os.walk(old):
        for child in ds+fs:plain(Path(root)/child)
    # The probe has to have exited and closed the world before copying; recent completion
    # is checked by the caller, not inferred from existence of session.lock on disk.
    raw=(source/'launch.log').read_bytes();finished=raw.decode('utf-16' if raw.startswith((b'\xff\xfe',b'\xfe\xff')) else 'utf-8-sig',errors='replace')
    if 'BUILD SUCCESSFUL' not in finished:raise ValueError('previous Java launch has not ended cleanly')
    new=dest/'game'/'saves'/'AE2HubVisual'
    if new.exists():raise FileExistsError(new)
    new.parent.mkdir(parents=True,exist_ok=True)
    shutil.copytree(old,new,ignore=shutil.ignore_patterns('session.lock'))
    if sha(old/'level.dat')!=sha(new/'level.dat'):raise ValueError('level.dat copy mismatch')
    for manifest in manifests:shutil.copyfile(source/manifest,dest/manifest)
    (dest/'restart-provenance.json').write_text(json.dumps({'prior_run':source.name,'probe':name,'previous_production':sha(frozen),'level_dat_digest_before_reopen':sha(new/'level.dat'),'addon_jars':a,'source_untouched':True},indent=2),encoding='utf-8')
if __name__=='__main__':main()
