# Integration hub: native light QA

Launch one client at a time, with an explicit immutable frozen mod JAR:

```powershell
.\tools\runtime-hub-visual-probe\run.ps1 -Generation 1.21.1 -EvidenceDir "<new-path>" -FrozenProductionJar "<frozen.jar>" -RunFunctionalChecks -OnlyProbes HubLightVisualScene
```

Use the separately pinned 26.1.2 installer/artifact for the second run. This mode creates only a fresh, isolated disposal world. The QA Forge mod is not packaged into the release JAR.

- A native 6³ completed-over-time multiblock spans four horizontal chunks and two vertical sections, with native AE2 members and native LoopTech placeholders. No structure state is forcibly painted and no night-vision enhancement is applied. Each sample records all 64 native `LightLayer.BLOCK` results independently on the integrated server and real client, plus all six exterior shell face extrema and the original glass's opacity. The same lifecycle simultaneously checks all 1331 positions in a maximum-edge 13³ hub.
- Both non-controller formation and actual powered controller activation require 64×15 in the main fixture; its separate fully filled 13³ control requires 1331×15. Native engine live chunk unload is checked without forcing a load; on return, all light and controller conditions must be reestablished.
- The separate 3³ reference tube is deliberately isolated and uses the real compatibility hook in the fixture only, to admit a full vanilla lit redstone-ore block. It measures native 9→15→9, without pretending the test ore is a real ME member. The primary 6³ entirely uses genuine production members.
- The test performs a genuine chunk unload/reload in one running session, not a full game-process restart. Normal block lighting is not a promise of brightness on geometrically occluded surfaces.
- `hub-interior-light.json.passed` and evidence freshness matter; Gradle's success alone proves the launcher exited, not that fixture assertions passed.
For the selected controller-grey build, the last two PNGs additionally capture the online and non-controller grey frame in actual daylight at that same angle. The sampled AE2 colour is (154,159,180) / #9A9FB4; this is a single verified palette entry, not a redistributed AE2 texture. Glass and placeholder retain their earlier native frame assets.

## Independent full world restart

A successful first process exits in a deliberately asymmetric world: an intact no-controller 6-cube has 64 real level-15 cells, a dismantled 13-cube has 1,331 level-0 cells, and the dismantled 3-cube's original ore emits exactly 9.
Once the first JVM has terminated, run with the same production and addon hashes from a different sibling evidence directory. The wrapper refuses incomplete scenes, links, changed dependencies, and in-place edits. The second process reads the existing level before writing anything, checks both the real integrated server and the client, then breaks and restores only one corner in the disposable copy. No ordinary saves are accepted.
```powershell
.\tools\runtime-hub-visual-probe\run.ps1 -Generation 26.1.2 -EvidenceDir "<new-qa-sibling>" -FrozenProductionJar "<same-frozen-jar>" -OnlyProbes HubColdLightScene -RunFunctionalChecks -ResumeLightFrom "<finished-initial-qa-sibling>"
```
Expected evidence: `restart-provenance.json` and `hub-light-restart.json`. The initial run's `hub-interior-light.json` alone is not a restart pass.

## Depth-only colour recheck (U)

Use the same command with `-OnlyProbes HubGreyQuickScene` and the immutable U JAR. It opens only the native single-player 6³ scene, fixes the same camera and midday shown by the P snapshots, and captures two images before exiting. It is not a substitute for the native light test and needs no optional mod. When combining with an already queued real `HubEaepUploadProbe` run, opt in with environment variable `AE2LPT_QA_COLOR_AFTER=1`; the separate colour pass runs at the end, and doesn't change the functional proof.

Only `frame_controller_gray.png` changes in the deeper colour variant: the verified controller gray (154,159,180), minus (15,15,15) in the source PNG. The measured live colour under the same scene's light is reported separately. No original texture is redistributed and the established subtle grain and frame geometry remain.

## Outside-only RGB (X)

Run either the isolated `HubRingQuickScene` selected with `-OnlyProbes HubRingQuickScene -RunFunctionalChecks`, or the combined native member UI flow `-OnlyProbes HubUiProbe -RunFunctionalChecks -RingAfterUi`. Both require a true version-matched frozen game JAR. They capture two powered phases and one formed/no-controller view, and validate real ambient geometry by adding a foreign frame on the back of the cube, breaking the shell, and rebuilding it again. The back-of-cube contact remains a separate test piece and can appear as a small gray block behind the frame from the oblique camera.

Production uses the same six visual state properties as earlier releases. Formed frame blocks pin them to their own validated cuboid; unformed frame blocks retain ordinary same-kind neighbor connections. All 20 valid masks resolve to either a cube corner or an edge and encode directions to glass independently from the directions of true frame rails. A legacy invalid formed mask remains opaque until it is reconciled, avoiding a startup flash. Two independent tests cover actual cooked multipart definitions: `tools/verify_hub_face_rings.py` checks both outlines across sizes 3–13 and six faces, and `tools/verify_integration_hub_visuals.py` checks all block-state visibility partitions. The runtime evidence checker `tools/runtime-hub-visual-probe/audit_hub_ring_frames.py` projects the centers of 32 samples around each ring directly into the original image, verifies that the outside changes color while the whole inner ring and all four corners remain fixed, and also checks powered/offline states.
