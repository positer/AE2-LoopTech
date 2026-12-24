"""The resume harness never opens an existing player's save; test its boundary without Minecraft."""
import json, hashlib,subprocess,sys,tempfile,unittest
from pathlib import Path
class ResumeAudit(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory();self.addCleanup(self.tmp.cleanup)
  self.root=Path(self.tmp.name);self.a=self.root/'A';self.b=self.root/'B'
  for p in (self.a,self.b):
   (p/'game'/'mods').mkdir(parents=True);(p/'game'/'mods'/'addon.jar').write_bytes(b'official')
  w=self.a/'game'/'saves'/'AE2HubVisual';w.mkdir(parents=True)
  (w/'level.dat').write_bytes(b'fixture');(w/'session.lock').write_bytes(b'old lock')
  self.jar=self.root/'prod.jar';self.jar.write_bytes(b'jar')
  (self.a/'game/mods/ae2lpt-frozen.jar').write_bytes(b'jar')
  (self.a/'ae2lpt-frozen.jar.sha256').write_text(hashlib.sha256(b'jar').hexdigest())
  (self.a/'scene.log').write_text('test');(self.a/'split-restart.properties').write_text('stage=1')
  (self.a/'launch.log').write_bytes('BUILD SUCCESSFUL'.encode('utf-16'))
 def run_tool(self,name="HubSplitProbe"):
  return subprocess.run([sys.executable,str(Path(__file__).with_name('qa_resume.py')),str(self.a),str(self.b),str(self.jar),name],capture_output=True)
 def test_valid(self):
  res=self.run_tool();self.assertEqual(res.returncode,0,res.stderr)
  self.assertTrue((self.b/'restart-provenance.json').is_file())
  self.assertFalse((self.b/'game/saves/AE2HubVisual/session.lock').exists())
  self.assertTrue((self.a/'game/saves/AE2HubVisual/session.lock').is_file())
 def test_wrong_addons_denied(self):
  (self.b/'game/mods/addon.jar').write_bytes(b'different')
  self.assertNotEqual(self.run_tool().returncode,0);self.assertFalse((self.b/'game/saves').exists())
 def test_live_run_denied(self):
  (self.a/'launch.log').write_text('Starting integrated server')
  self.assertNotEqual(self.run_tool().returncode,0);self.assertFalse((self.b/'game/saves').exists())
 def test_light_requires_measured_final_world(self):
  (self.a/'hub-interior-light.json').write_text(json.dumps({'passed':True}))
  self.assertNotEqual(self.run_tool('HubColdLightScene').returncode,0);self.assertFalse((self.b/'game/saves').exists())
  (self.a/'hub-interior-light.json').write_text(json.dumps({'passed':True,'persisted_world_for_optional_cold_restart':{'hub_histogram':{'15':64},'max_13_cube_histogram':{'0':1331},'native_ore_light':9}}))
  res=self.run_tool('HubColdLightScene');self.assertEqual(res.returncode,0,res.stderr)
  self.assertTrue((self.b/'restart-provenance.json').is_file())
if __name__=='__main__':unittest.main()
