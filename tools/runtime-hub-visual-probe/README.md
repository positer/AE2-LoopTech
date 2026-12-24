# Integration Hub: native visual and functional fixture

This opt-in test mod is not shipped gameplay code. It records Minecraft framebuffers (Screenshot.grab), not asset-sheet mockups. Run one graphical client at a time. It does not read PCL accounts, enter an existing save, or take desktop focus. run.ps1 requires a new evidence directory; that directory holds the isolated game, world and options.

## Reproduce / compare

Run from the project root on Windows with the normal per-generation JDKs and cached NeoForge dependencies:
~~~powershell
$probe = '.\tools\runtime-hub-visual-probe\run.ps1'
& $probe -Generation '26.1.2' -EvidenceDir 'D:\QA\A-26-01' -FrozenProductionJar 'D:\QA\frozen\ae2lpt-26.jar'
& $probe -Generation '26.1.2' -EvidenceDir 'D:\QA\B-26-01' -FrozenProductionJar 'D:\QA\frozen\ae2lpt-26.jar' -CandidateResourcePack 'D:\QA\candidate-26.zip'
~~~

Use the same physical frozen production JAR and version-specific overlay ZIP. Preserve SHA-256 hashes and earlier runs. The process verifies that NeoForge actually loaded the two physical game/mods/ae2lpt-frozen.jar and game/mods/ae2hubprobe.jar, and that a requested overlay actually supplied a resource used by the hub. No source classes are accepted in lieu of the frozen JAR.

The 5×5×5 scene spans (8,240,8) through (12,244,12). With its far top corner missing it must remain unformed. The probe places the last real block and waits for the formed state on the client. No forced states. Seed 0xAE2A015, clear weather at fixed noon, FOV 40°, yaw 23°, pitch 18°, camera looking at (10.5,242.5,10.5) from 15 blocks away, 1280×800, GUI scale 2, Chinese locale. Player is hidden for material captures. The test actually right-clicks the hub through the local-player path and waits for an authentic member screen. Later harness revisions include an unhovered menu, hovered row and standalone sample plinth. Do not substitute edited/synthetic captures for missing test frames.

Evidence includes screenshots/, scene.log, launch.log, payload hashes and optional addon hashes. A successful Gradle exit is not proof of gameplay. Check each JSON and each image. Absent dependencies or a stopped run are not passes.

## Functional probes

Use -RunFunctionalChecks after the screenshots. -OptionalAddonJar accepts version-correct local addon files; it places them in the isolated instance only. For the 9³ single-face stress case set $env:AE2LPT_QA_DEEP_CHANNELS='1' for the process. Geometry, CPU, crafting, channel saturation/wireless, ExtendedAE Matrix, providers and UI interactions report separately in the evidence directory.

## Asset regressions

~~~powershell
python tools/generate_integration_hub_visuals.py
python tools/verify_integration_hub_visuals.py
~~~

The resource generator writes the two versions independently, using native baked multipart models. Adjacent same-kind materials connect; only the exposed narrow trim uses one animated atlas sprite so each face shares the same RGB phase. Side glass uses five position-seeded binary trails; horizontal top/bottom faces have no data streams. The placeholder uses the native AE2 block/crafting/unit sprite in its central inset. Passing resource checks alone does not prove native rendering.

