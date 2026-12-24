"""Offline contract audit for the exact Java mods used by hub QA. NOT an in-game test.
Run from the repository root. No download; saved paths may be overridden by editing INPUTS.
"""
import argparse, hashlib, json, pathlib, re, shutil, subprocess, tomllib, zipfile
R=pathlib.Path(__file__).resolve().parents[2]
BASE=R/'versions/neoforge-1.21.1/run/mods/_addon-staging'
INPUTS={
 'matrix121':BASE/'ExtendedAE-1.21-2.2.41-neoforge.jar',
 'matrix26':R/'versions/neoforge-26.1.2/run/mods/ExtendedAE-26.1-1.0.5-neoforge.jar',
 'quantum121':R/'.codex-tmp/hub015-addon/AdvancedAE-1.6.12-1.21.1.jar',
 'quantum26':R/'.codex-tmp/hub015-addon/AdvancedAE-26.1.7.jar',
 'lt121':BASE/'ae2lt-2.1.3.jar','lt26':R/'.codex-tmp/channel015/ae2lt-26-alpha.jar'}
E='com.glodblock.github.extendedae.common.'
Q='net.pedroksl.advanced_ae.common.'
T='com.moakiee.ae2lt.'
def audit():
 out={}
 for kind,p in INPUTS.items():
  row=out[kind]={'jar':p.name,'evidence_level':'published bytecode only'}
  if not p.is_file():row['skipped']='jar absent';continue
  row['sha256']=hashlib.sha256(p.read_bytes()).hexdigest()
  with zipfile.ZipFile(p) as z:
   meta=tomllib.loads(z.read('META-INF/neoforge.mods.toml').decode())
   mod=meta['mods'][0];row['id']=mod['modId'];row['dependencies']={d['modId']:d['versionRange'] for d in meta['dependencies'][mod['modId']] if str(d.get('type')).lower()=='required'}
   classes=set(z.namelist())
  def javap(*names):
   return subprocess.check_output([shutil.which('javap') or 'javap','-p','-c','-v','-classpath',str(p),*names],text=True,encoding='utf-8',errors='replace')
  if kind.startswith('matrix'):
   names=['me.matrix.ClusterAssemblerMatrix','me.matrix.CalculatorAssemblerMatrix','tileentities.matrix.TileAssemblerMatrixPattern','tileentities.matrix.TileAssemblerMatrixCrafter','tileentities.matrix.TileAssemblerMatrixSpeed','me.CraftingThread']
   code=javap(*(E+n for n in names))
   checks={'native_attach_order':bool(re.search(r'TileAssemblerMatrixBase.updateStatus:[^\n]*\n(?:[^\n]*\n){1,5}[^\n]*ClusterAssemblerMatrix.addTileEntity:',code)), 'pattern_inventory':all(k in code for k in ['getPatternInventory','addAdditionalDrops','clearContent','updatePatterns']), 'threads_persisted_with_buffer':all(k in code for k in ['CraftingThread.writeNBT:','CraftingThread.readNBT:','OutputBuffer.save:','OutputBuffer.load:']), 'native_provider':all(k in code for k in ['ClusterAssemblerMatrix.pushCraftingJob:', 'TileAssemblerMatrixCrafter.pushJob:', 'CraftingThread.acceptJob:']), 'clamped_speed':all(re.search(r'bipush\s+'+str(k)+r'\b',code) for k in (20,26,34,40,50,100))}
  elif kind.startswith('quantum'):
   code=javap(Q+'cluster.AdvCraftingCPUCluster',Q+'entities.AdvCraftingBlockEntity')
   checks={'native_UUID_pool':all(k in code for k in ['activeCpus','getRemainingCapacityCPU','getActiveCPUs','java.util.UUID','readFromNBT','writeToNBT']), 'native_break_can_cancel_and_drop':all(k in code for k in ['cancelJobs:','AEKey.addDrops:','spawnDrops:']), 'non_vanilla_cluster':bool(re.search(r'class [^\n]*AdvCraftingCPUCluster implements appeng.me.cluster.IAECluster',code))}
  else:
   path=T.replace('.','/')+'crafting/timewheel/TimeWheelCraftingCpuPool.class'
   row['has_timewheel_pool']=path in classes
   if path in classes:
    code=javap(T+'crafting.timewheel.TimeWheelCraftingCpuPool',T+'blockentity.TianshuSupercomputerControllerBlockEntity')
    checks={'native_state_owner':all(k in code for k in ['persistentStateOwner','TAG_CPU_POOL','claimPersistentState','releasePersistentState','restoreCraftingLinks','addRemovalDrops','resolvePendingLoad','readFromNBT','writeToNBT']), 'native_submit':all(k in code for k in ['submitJob','getVisibleCpus','tickCraftingLogic'])}
   else:checks={'no_TimeWheel_classes_in_this_binary':not any('timewheel/' in n.lower() and n.endswith('.class') for n in classes)}
  row['checks']=checks
 return out
if __name__=='__main__':
 ap=argparse.ArgumentParser();ap.add_argument('--out',type=pathlib.Path);args=ap.parse_args()
 data=audit();body=json.dumps(data,ensure_ascii=False,indent=2);print(body)
 if args.out:args.out.parent.mkdir(parents=True,exist_ok=True);args.out.write_text(body+'\n',encoding='utf-8')
 if any(not all(row.get('checks',{}).values()) for row in data.values()):raise SystemExit(1)
