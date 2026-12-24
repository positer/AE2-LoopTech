# Integration Hub native CPU compatibility

This is the contract for the optional 1.21.1 CPU adapters. It does not install or bundle a third-party mod.

| Component | Tested release | Source |
|---|---|---|
| AE2 Lightning Tech | 2.1.3, NeoForge 1.21.1 | [Published Modrinth release](https://modrinth.com/mod/ae2-lightning-tech/version/GGx4RqQt) |
| Thunderbolt Core | 2.0.3, NeoForge 1.21.1 | [Published Modrinth release](https://modrinth.com/mod/thunderbolt-core/version/i3H7uX2O) |
| Split CPU | 1.2.6, NeoForge 1.21.1 | [Upstream release](https://github.com/furina1013-love/ae2_split_cpu/releases/tag/v1.2.6) |

The pinned stable Lightning Tech 1.21.1 binary contains the native Tianshu/TimeWheel classes. Its [1.0.1 alpha for Minecraft 26.1.2](https://modrinth.com/mod/ae2-lightning-tech/version/3kMh6U7h) does not. Split CPU 1.2.6 upstream lists 1.21.1/1.20.1 artifacts only. An unavailable feature is not simulated on the other generation.

## Ownership and loss prevention

- A hub Tianshu needs one actual controller, one actual port, and one actual tier core. All counted units physically exist. The native peripheral limit is checked before scanning.
- 在已经成型的中枢内部放置天枢控制器、天枢端口和任意一种主核心，各一块。基础、量子、过载、多维度主核心是四选一。只放控制器，或放入多块主核心，天枢会保持未成型。补齐端口并保留一个主核心后，中枢会自动触发天枢原生扫描；供电后控制器与端口共用一个 TimeWheel 池。
- The geometry bridge supplies a native scan result. The existing controller and port, native TimeWheel pool, UUID-backed save data, and the original crafting link and storage remain authoritative. There is no second scheduler.
- Ordinary idle CPU storage and co-processors can contribute to the native pool through a mutually exclusive CPU lease. An active or saved job, an active Split CPU subtask attached to an otherwise idle master, or a different native owner is not moved. A hub is not allowed to merge TimeWheel and AdvancedAE's unrelated native job formats.
- While an ordinary hub CPU unloads, native NBT captures the child jobs first. The Split CPU add-on still unpublishes its stale children, but its cancellation/refund operation is bypassed for that one checkpointed teardown. Otherwise a returned reservation could be spent again when the original child resumes. A physical break retains the upstream cancellation/refund path.
- In Split CPU 1.2.6, the upstream reader incorrectly asks for a list of lists while the writer puts native child compounds in the list. The hub fixes the element type only during its own recovery and delegates job loading and registration to the upstream code. It verifies native UUIDs and reserves, including actual inventory quantities. An upstream child that just completed or canceled may briefly have only an inventory to return; the hub verifies that remaining inventory without inventing a job ID. When the original native jobs cannot be verified, the checkpoint stays intact and the CPU remains offline rather than starting an empty replacement.

## Local test gates

Run the isolated real-client fixtures with `tools/runtime-hub-visual-probe/run.ps1 -Generation 1.21.1 -RunFunctionalChecks -FastCpuProbe` and the selected `HubTianshuProbe` and/or `HubSplitProbe` along with the corresponding official optional JARs. Provide a new evidence directory and a frozen production JAR. The launcher records artifact digests; it does not touch a player save. Check each probe JSON independently of Gradle's exit code: successful launch does not guarantee a passed assertion.

- **Tianshu:** establish a pure native pool, then add physical vanilla members and verify they augment the same pool; require two native active jobs, native saved-state records, offline shell teardown, another BE/pool instance after reload with the same machine UUID, and exactly two consumed logs/eight delivered planks.
- **天枢补件复测**：以 `AE2LPT_QA_TIANSHU_PLACEMENT=1` 单独运行 `HubTianshuProbe`，使用 1.21.1 的闪电科技 2.1.4-beta3 和 Thunderbolt 2.0.3。复现 4×4 中枢的缺端口与多主核心布局，核对补件后的自动成型、主核心档位与活跃原生池。该模式验证放置与成型。
- **Split CPU:** a nonadjacent real Split Component shares the ordinary CPU master; two requests create two native child jobs through the upstream mod; the master must not be available for takeover; the same two native job IDs, bytes and co-processor reservations must survive a reload and exactly twelve consumed logs must produce forty-eight planks, with no further output after the queue drains.
- **Full process restart:** `-CheckpointCpu` saves the live tasks and closes the real JVM (TimeWheel additionally verifies physical chunk eviction; the active ordinary Split group uses Minecraft's fixture-only tick freeze); `-ResumeQaFrom <prior evidence directory>` starts a fresh client from a verified copy using the same frozen mod set. The Tianshu restart fixture also uses a native assembler that is not adjacent to the provider. Checkpoint success alone is not a resume pass.

For a read-only independent check of on-disk native checkpoint counts and reservation bytes/threads, run python tools/runtime-hub-visual-probe/audit-native-cpu-save.py <evidence-directory>.


