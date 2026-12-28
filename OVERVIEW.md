# AE2-LoopFactory (AE2LF) Project Overview

## 2026-12-28 追加：0.1.12 正式发布（通用大宗合成/拆解、全矩阵对外兼容收口、核心服务端配置、整合包平衡与数据包修复、工厂易用性验收、PCL 四实例同步、GitHub Release）

本节取代紧随其后的 `matrix.10` / `matrix.9` / `0.1.11-matrix.8 本地候选` 说明；相关源码与修复均已进入 `0.1.12` 正式版。

- **版本与产物**：`versions.json` 与双代 `gradle.properties` 升版至 `0.1.12`；`CHANGELOG.md` 顶部新增 `## 0.1.12` 中英双语段（零时间词契约通过）；`README.md` 顶部基线与 `tools/compatibility-lock.json` 同步至 `0.1.12`。
  - `ae2lpt-neoforge-mc1.21.1-0.1.12.jar`：`2,684,739 B` | SHA-256 `6EC73C73EA6D5664E9A66E7DA5F09910D0E11A7CB707C6D5247E975FCE818887` | 924 classes | `mods.toml=0.1.12` | 无测试探针 | 无旧神秘方块战利品覆写 | 含 GLM 索引与修改器、双空 `#ae2lpt:loop_ticker_blacklist` 标签、Lithium + Radium 元数据。
  - `ae2lpt-neoforge-mc26.1.2-0.1.12.jar`：`2,419,079 B` | SHA-256 `6DC392E46D092C3B73F05D5098D482FD729DB1FD3F68C913e7302812BDE4B37A` | 796 classes | `mods.toml=0.1.12` | 无测试探针 | 无旧神秘方块战利品覆写 | 含 `priority: 0` GLM 修改器、双空 `#ae2lpt:loop_ticker_blacklist` 标签、Lithium 元数据。
- **单测与静态门禁**：`1.21.1` **502/502**、`26.1.2` **483/483**（合计 **985/985**，0 failures / 0 errors / 0 skipped，`ChangelogContractTest` 双代 `PASS`）；`check_integration_hub_assets.py`、`verify_omni_resources.py` 与双代 `verify_loop_machine_assets.py` 均 `EXIT=0`。
- **实机与兼容性验收**：继承 `0.1.11-matrix.11` 全兼容性矩阵（双代最小无附属零警告、41 对隔离矩阵、`ae2lt-2.2.0-alpha.3`、`AE2VE 1.1.10`、`Mek Energistics 4.0.0-beta1`、`AE2MM` 可选多方块），并叠加本轮 8 项整合包平衡/配置/数据包修复与双代四阶段（`42/42`）及工厂易用性真机验收（见枢纽归档 `../Minecraft Forge Workspace/archive/20261228-192102-ae2lpt-pack-fixes-and-audit/`）。
- **PCL 部署与发布**：4 个 `AE2 LoopTech-*` PCL 实例已原子部署 `0.1.12` 并通过 `verify_compatibility_matrix.py --pcl`（`ImmortalStorage-*` 与所有存档/其他模组零漂移），Git tag `v0.1.12` 与发布留痕见枢纽归档 `../Minecraft Forge Workspace/archive/20261228-221759-ae2lpt-release-0.1.12/` 及本仓 `archive/entries/2026-12-28-release-0.1.12.md`。

matrix.10 新增 MekSupportTransactionTest、LoopGuidePage，移除 OptimizerFlowContext。旧 AddonRecipeFormats 与 OptionalSelfDropMixin 已于 matrix.9 删除。

## 2026-12-28 循环科技 0.1.11-matrix.8 本地候选

正式版基线仍为 0.1.11。候选版的使用范围与对照结果见[兼容性验收](docs/compatibility-validation.md)，操作见[原生样板和通用大宗](docs/crafting-ripper-patterns.md)。以下列出相对于正式版的新增与变更模块。

| 位置 | 用途 |
| --- | --- |
| `shared/src/main/java/…/crafting/BulkQuantity.java`、`BulkPlanner.java` | 安全解析终端数量，用大整数计算配方图、库存、余料、拼批和回溯，不持有游戏类 |
| `shared/…/compat/AddonRecipeFormats.java` 与 `shared/src/test/…` | 区分可选附属配方格式，测试数量边界、非压缩配方与资源守恒 |
| 两代各自的 `mixin/BulkAmountScreenMixin`、`BulkAmountMenuMixin`、`BulkNumberAccessor` 和 `menu/BulkMenu` | 复用 AE2 原生数量输入和菜单。确认绑定目标，支持撤销和让位。已移除旧的 `CompressionOrder` |
| 两代 `block/BulkOrder`、`BulkRipperPatterns` 和 `storage/BulkStorage` | 定位同网 CPU、撕裂者与无限盘。按解码样板验证输入、成品、余物，校验库存快照后提交变更并更新缓存 |
| 两代 `integration/RipperKnifePlanner`、`CraftingRipperPatterns`、`RipperNativeCrafting` | 解算工具寿命、替代输入、原物归还与实际交付，保留原生样板的组件条件 |
| 两代 `factory/FactoryPatternDetails`、`FactoryJob`、`FactoryResourceSelector`、`FactoryProviderLogic` | 让工厂与广播的匹配继承原生样板，按实际资源键送入、保存和退回。1.21.1 的 `FactoryProcessingModes` 及同名 Mixin 适配可选按 ID 匹配 |
| 两代 `block/LoopPatternProviderProviderBlock` 及方块实体、`hub/HubStructures` | 在当前区块仍持有原方块实体时更新外观。加载时登记框架，完整性检查决定是否接管与强制成型 |
| 1.21.1 的 `hub/addon/virtual`、`mixin/OptionalSelfDropMixin` | 适配虚相执行器新版运行记录与同位替换，依据同资源包配方条件和注册结果核对可选机器自掉落表 |
| 双代资源、`tools/verify_loop_machine_assets.py`、`tools/runtime-ripper-probe` | 工厂供应器配方使用 1k 核心，检查贴图、语言与配方，提供带组件的原生样板测试件 |
| `tools/compatibility-lock.json`、`verify_compatibility_matrix.py` | 记录每代版本和 JAR 摘要，校验 PCL 隔离设置、创建独立模组集合和去本体对照 |
| `tools/verify_broadcast_restart.py`、`test_verify_broadcast_restart.py` | 比对分发、断电、补壳、存盘与重启日志，以及破坏证据时必须失败的反例 |

工作区归档 `../Minecraft Forge Workspace/archive/20261226-101900-ae2lpt-matrix/` 保存首轮实测、原件和教程。后续 `../Minecraft Forge Workspace/archive/20261228-103708-ae2lpt-usability/` 保存配方对比、异常操作、跨包新配方、版本快照和 PCL 证据。两处均不参与构建。

## 2026-12-25 追加：0.1.11 正式发布（AE2MM 兼容、Mek 附属免重复放样板、双代集成中枢与供应器供应器全兼容性矩阵性能/Debug 验收、PCL 同步、GitHub Release）

本节取代紧随其后的「本地开发，未改版本号/未发布」说明；前一节全部源码功能与修复均包含在 `0.1.11` 正式版本中。

- **版本与产物**：`versions.json` 与双代 `gradle.properties` 升版至 `0.1.11`；`CHANGELOG.md` 顶部新增 `## 0.1.11` 中英双语段（零时间词契约通过）；`README.md` 顶部基线同步至 `0.1.11`。
  - `ae2lpt-neoforge-mc1.21.1-0.1.11.jar`：`2,565,184 B` | SHA-256 `8ACDE19BA11726A4DA28473E1F7C8E55C54CE1D0DAD71353713249AE5E2A612F` | 874 classes | `mods.toml=0.1.11` | 含双 Lithium/Radium 表 | 零外部/探针类。
  - `ae2lpt-neoforge-mc26.1.2-0.1.11.jar`：`2,306,942 B` | SHA-256 `2DB300575197974F0FFB1FC17F3D02509EF0ADB1064AF0D40729F48B517E7992` | 749 classes | `mods.toml=0.1.11` | 含 Lithium 表 | 零外部/探针类。
- **全兼容性矩阵性能与 Debug 优化**：
  - 双代 `ExternalProviderBridge.java` 补齐 `DIMENSION_KEYS`/`ADV_ACTIVE_SIDES`/`AE2VE_*`/`MEK_MODE_IS_OUTPUT` 缓存，新增 O(1) 绑定成员直查 `resolveBoundProviders`（不强载区块、不构造本地化 `displayName`，未命中或非 `BlockEntity`/`IPartHost` 自动兜底 `discoverProviders`），并新增 `isMekSupportEmpty` 跳过空槽 Mekanism 附属的无效直推。
  - 双代 `LoopPatternProviderProviderLogic.java` 懒初始化 `hiddenKeys`，热路径（`pushPattern`、`isBusy`、`computeOnlineFingerprint`、`updatePatterns`）全面切换 O(1) 绑定直查，派单游标 `saveChanges()` 合并为 `onServerTick` 每 tick 一次。
  - 1.21.1 `Ae2mmBroadcastBridge.java` + `BroadcastTerminalChannel.java` 新增轻量 `inspectFast`、直接复用 `AEProcessingPattern` 避免重复反序列化，并补全原生（中枢外）AE2MM 通用工厂与反应堆样板总成隐藏（`matchesHiddenNativeController`）。
  - 26.1.2 `HubNetwork.java` 同步 1.21.1 跨方块委托节点过滤与 `Pool.refresh()` 两阶段建边去重。
  - 双代 `HubCrafting.java` 使用 `ClassValue<Boolean>` 缓存 `EXTENDED_ASSEMBLER`，新增中枢级同 tick 排序装配机快照（`tickPlans`）与同速区间轮询游标（`dispatchCursors`），于 `removed()` 清理。
  - 1.21.1 `HubAe2mmStructures.java` + `Ae2mmApi.java` 修复 `displaysToHub` 卸块引用残留与能源中枢认领失败幽灵挂载，`resolveActiveHost()` 改用 `getMachineClasses()` 避免全网遍历，并预缓存升级规则与升级卡类型。
  - 1.21.1 `HubOmniSequence.java` + `HubDataEnergistics.java` 将 3 处 `hub.members().contains(pos)` 替换为 O(1) `hub.contains(pos) && !(level.getBlockState(pos).getBlock() instanceof HubBlock)`；双代 `HubCpu.java` 改用普通循环替代 `stream().allMatch(...)`；双代 `HubControllerAdapters.java` 新增 `BLOCK_IDS` 缓存。
  - 双代新增 `BroadcasterAndHubPerfContractTest.java`。
- **静态资产与全量测试门禁**：
  - 1.21.1 离线构建 **460/460**（0 failures/errors/skipped）；26.1.2 离线构建 **444/444**（0 failures/errors/skipped）。
  - `tools/check_integration_hub_assets.py`、`tools/verify_omni_resources.py`、双代 `tools/verify_loop_machine_assets.py` 与 `README.md` 0.1.11 审计全部退出码 0。
- **双代全兼容性矩阵隔离专服实机验收与压测**（验证 JAR 与最终 `build/libs` SHA-256 逐字节一致，双代 `latest.log` 中 `ae2lpt/ae2mm ERROR/EX hits = 0`）：
  - Run A（1.21.1 3 模组极简对照）：`EXIT=0`、`CRASHES=0`、`BAD_COUNT=0`、耗时 `34.2s`。
  - Run B（1.21.1 32 模组全矩阵，847 节点 ME 网）：`EXIT=0`、`CRASHES=0`、`BAD_COUNT=0`、`PROBE_ALL_PASS`、耗时 `115.2s`；发现 `26` 个端、11 组供应器家族全正确，Hub 1/2A/2B/3/4（含隔离 `ae2_gvt:quantum_controller`）全成型；`PERF_M2_STD_ISBUSY 500x`: `28.221 ms`（**`56.44 µs/次`**，9 成员）；`PERF_M2_AE2MM_ISBUSY 500x`: `58.063 ms`（**`116.13 µs/次`**）；`PERF_M3_HUB_DISPATCH 500x`: `154.208 ms`（**`308.42 µs/次`**，接收 146）；Mek 3 系零样板缓存并行分发、AE2MM 双工厂并行分发/跳过次控制器/`hideMembers` 隐藏与恢复/能源中枢与沉浸塔成型/拆壳重建全部通过。
  - Run C（26.1.2 17 模组全矩阵，567 节点 ME 网）：`EXIT=0`、`CRASHES=0`、`PROBE_ALL_PASS`、耗时 `30.4s`（`BAD_COUNT=4` 全为 Windows 下 Netty `kqueue`/`epoll` 探测噪声）；发现 `10` 个端、7 组家族全正确，Hub 1/2 全成型；`PERF_M2_STD_ISBUSY 500x`: `18.724 ms`（**`37.45 µs/次`**，5 成员）；`PERF_M3_HUB_DISPATCH 500x`: `88.740 ms`（**`177.48 µs/次`**，接收 146）；`hideMembers`、真实 AE2 CPU 完成 16 个橡木木板订单、Hub 1 解构重建全部通过。
- **发布与归档**：Git tag `v0.1.11`，双代 PCL 同步与 GitHub Release `v0.1.11` 留痕见枢纽工作区 `archive/20261225-184855-ae2lpt-0111-full-verify-release/` 及本仓 `archive/entries/2026-12-25-release-0.1.11.md`。

## 2026-12-25 追加：AE2MM（1.7）兼容性矩阵新增与 Mekanism 附属广播器免重复放样板修复（本地开发，未改版本号/未发布）

- **配方兼容（共享）**：`shared/.../compat/LoopComponentRecipes.java` 的 `ADDONS` 新增 `"ae2mm"`，`ae2mm:ae_reactors_fuelrod` 的 `ae2:engineering_processor` 自动改写为 `#ae2lpt:engineering_processors`（双代 `LoopComponentRecipesTest` 新增回归测试）。
- **Mek 附属广播器免重复放样板（双代）**：`BroadcastFamily.REGISTERED.allowsBorrow()` 改为 `true`（`!= UNKNOWN`）；双代 `ExternalProviderBridge.java` 移除 `REGISTERED` 本地 `getAvailablePatterns()` 门控，新增 `isMekOutputInterface`（过滤 `OUTPUT_INTERFACE`）与 `tryBorrowMekSupport`（先初始化懒缓存，再向 `AbstractMeAeSupport.patterns` 临时借用样板并在 `finally` 精确移除）；双代 `LoopPatternProviderProviderLogic.java` 移除针对 `REGISTERED` 的样板跳过与本地样板哈希，按 `machineKey()` 分组；双代 `en_us.json` / `zh_cn.json` 更新 `gui.ae2lpt.broadcaster.family.registered`。
- **AE2MM 1.7 集成中枢强制成型（仅 1.21.1）**：
  - 新增 `versions/neoforge-1.21.1/.../hub/addon/ae2mm/`：`Ae2mmLayout.java`（纯 Java 5 座多方块确定性布局，双控优先、奇数余单控、升级独占分配、上限 22/2/5/3）、`Ae2mmApi.java`（全反射无编译期依赖，含沿父类链查找的 `field`/`method` 修复）、`HubAe2mmStructures.java`（监听器、托管表、`onDisplaySelectionChanged` 选页即时成型、强载区块收敛）。
  - 新增 `versions/neoforge-1.21.1/.../mixin/ae2mm/` 共 15 个 `@Pseudo @Mixin(..., remap = false)` 可选 Mixin（均无匿名内部类、第三方参数 `@Coerce Object`、`require = 0`），登记至 `ae2lightoptimizer.mixins.json`，并由 `OptionalCompatMixinPlugin` 的 `"com.appliedmoremachines."` 保护。
  - `HubContent.java` 注册 `HubAe2mmStructures.register()`。
- **AE2MM 广播器桥接与终端隐藏（仅 1.21.1）**：
  - 新增 `versions/neoforge-1.21.1/.../block/Ae2mmBroadcastBridge.java`（主控发现、副控跳过、按 `Role` 区分沉浸塔/神秘投影平台、`ThreadLocal` 派单作用域、`borrowedMysticSelectionForProcessor`、`isHiddenAssembly`）。
  - `BroadcastFamily.provider()` 映射 `FactoryControllerBlockEntity`/`ReactorControllerBlockEntity`/`FactoryCraftingProvider`/`ReactorCraftingProvider` → `DEDICATED`；`BroadcastTerminalChannel.visible()` 追加 `Ae2mmBroadcastBridge.isHiddenAssembly(...)`。
- **实机验证发现并修复 `HubNetwork.java`（仅 1.21.1）**：AE2MM 能源中枢副屏 `ENERGY_HUB_UPGRADE` 的 `IActionHost.getActionableNode()` 委托返回主控节点，导致 `HubNetwork.member()` 把两格解析到同一 `IGridNode` 并重复 `GridHelper.createConnection` 引发 `IllegalStateException` 崩服。已改为过滤跨方块委托的 `BlockEntity` 节点，并在 `Pool.refresh()` 中两阶段处理（`claimed` 集合 + 既有连接检测）去重建边，保留 `joined.put` 先于 `createConnection` 与 `(dirty || boundChanged)` 契约。
- **文档与双代 GuideME**：更新 `docs/compatibility-matrix.md`、`README.md`（中英）、1.21.1 `loop_integration_hub.md`（中英）、双代 `loop_pattern_provider_provider.md`（中英）。
- **验证**：离线全量构建 1.21.1 **457/457**（`2,550,247 B`，SHA-256 `D3F12E8E216E8367ABA09AC93EDC42D04997F1875697BDA74F047900A014132C`）、26.1.2 **442/442**（`2,293,689 B`，SHA-256 `AAB0E94EA9CCA724E2BA0D422E074645A06B483C1B8379F1D2C7BA85A96E6720`），`tools/check_integration_hub_assets.py` 通过。1.21.1 隔离专服对照运行 A（`EXIT=0`，`BAD_COUNT=0`）与联合运行 B（`PROBE_ALL_PASS`，`EXIT=0`，`CRASHES=0`，零 `Unrecognized AE2MM`/`MixinApplyError`/`NoClassDefFoundError`/`IllegalStateException`）：B1（空槽 `mekenergistics:me_energized_smelter`）、B2（装 ME 升级卡的空槽原版 `mekanism:energized_smelter`）、B3（空槽 `mekanismae:me_energized_smelter`）、B4（2 座中枢强成 AE2MM 通用工厂 + 并行派单/拒非法样板/隐藏/拆壳重建）、B5（能源中枢 + 沉浸塔选页即时成型 + 双向引用 + 区块收敛 + 隐藏 + 缺失 `bigreactors`/`occultism` 门控）、B6（`LoopIntegratedCpu` → AE2MM 通用工厂完成回库）全部通过。未修改版本号、未提交/推送/发布、未覆盖正式 PCL 实例。证据见枢纽工作区 `archive/20261225-170904-ae2lpt-ae2mm-compat-mek-broadcaster-fix/`。

## 2026-12-24 追加：0.1.10-fix1 正式发布（部署 PCL、git push、GitHub Release、Changelog 补充 fix）

- 版本：`versions.json` 与双代 `gradle.properties` 的 `mod_version` 均为 `0.1.10-fix1`；JAR 更名 `ae2lpt-neoforge-mc1.21.1-0.1.10-fix1.jar` / `ae2lpt-neoforge-mc26.1.2-0.1.10-fix1.jar`。
- Changelog：在 `## 0.1.10` 之前新增 `## 0.1.10-fix1` 中英双语 fix 段（5 条修复条目 + 测试验证条目），汇总此前全部本地修复：工厂 `break` 作用域/注释 Tab/具体 MUST 重叠、1.21.1 复合标签对齐与网络分裂标签所有权、任务退休与持久恢复、nativeRecovery 物品/流体/FE 回放、输出数量精确校验、`&` 绑定名策略、OmniPort 跨面别名安全合并；循环样板供应器供应器 `LOCK_UNTIL_RESULT` 自锁、坏成员异常容错、频道名连续空白折叠。原 0.1.10 条目保持原样。
- 最终构建测试：1.21.1 **451/451**、26.1.2 **441/441**（0 failures/errors/skipped）；JAR 内 `mods.toml` version=0.1.10-fix1。PCL 原子部署 `deploy.py install/verify` 全 PASS（`VERIFY_ALL_PASS=true`）：旧正式 0.1.10 从活跃 mods 移至各实例 `mods/_superseded/20261224-121330-ae2lpt-0110-fix1-release-pcl-git-github/` 并保留归档 `before/pcl/` 备份；JDT 1.5.6/1.6.11 哈希保留；其他 mods/saves/实例根未变；活跃 ae2lpt 仅 fix1 单包（25/16 JAR）。
- 最终发布产物：1.21.1 `2,470,230 B` SHA-256 `DE6580A607B6894519A28E07E8BD24D85890A2FA6CE9B6E33A7D5D04514B2A02`；26.1.2 `2,289,631 B` SHA-256 `A51D07985FB214EFCE6B8724823F962D9615DEB3939CEA3097AF80B0B7A14EEF`。
- 之前两节（工厂缺陷排查、风险清零与广播分发加固）中的「未提交/未推送/未部署 PCL/版本仍 0.1.10」结论自本节起被取代；其源码修复结论保持有效并全部进入 fix1。
- 发布记录与证据见根工作区 `archive/20261224-121330-ae2lpt-0110-fix1-release-pcl-git-github/`。

## 2026-12-24 追加：工厂全部遗留风险清零 + 循环样板供应器供应器分发加固（本地修复，未发布）

本节取代 `2026-12-24 追加：工厂代码缺陷排查与修复` 末尾「尚未修复、需留意的边界」与广播分发排查中发现的潜在风险；早先已修复的 break/Tab/复合标签/MUST 重叠/标签所有权结论保持有效。

- **工厂任务生命周期（风险①）**：`FactoryJob` 新增 `Saved.outputs`（可选 Codec 字段 `outputs`，旧 9 参构造兼容）、`terminalProblem()`（运行期错误，或已停止但未返还全部预期产出且输出缓存为空）、`readyForCleanup()`（已干净停止、输出/预期/原生恢复均结清）与 `takeRecovery()`（把 input/output 剩余缓存和 nativeRecovery 记录迁出）。`FactoryProviderLogic.tick` 不再只移除 `finished()`：任务出错、提前 `done` 漏产或正常停止时统一移出 jobs，把缓存交给 `FactoryBlockEntity.recover(Cargo)` 进入持久 `FactoryRecovery` 队列，释放槽位、解除阻塞；错误保存在 `lastError` 并由 `executionError()` 持续报告直到新任务被接受或内容清空。终端 `tickTerminal` 采用同样清理。配方 CPU 的缺失产出判罚不由本层伪造，物理缓存仍归还 ME。
- **原生恢复记录自动归还（风险②）**：双代 `FactoryNativeTransfers.decodeRecovery` 从 1.21.1 旧 `nativeRecovery` JSON 重建物品/流体（ItemStack/FluidStack CODEC，经 `ItemResource`/`FluidResource` 或 `key(Resource)`）与 FE（appflux 在场时 FluxKey）`GenericStack`；`FactoryRecovery.tick` 在持有 ServerLevel 时先把可解码记录移入 `resources`、持久保存并逐 tick 尝试写入带合成结算能力的 ME 存储，不再永远停在 `nativeRecovery` 提示。仍无法映射为 AE 键的第三方专属能力（如非 AE 化学品/灵魂记录）原样保留为显式待处理，不会被静默丢弃。
- **恢复时输出数严格校验（风险③）**：新保存任务记录真实 `pattern.getOutputs().size()`，恢复时用 `(materialCount, outputCount)` 精确编译；旧存档缺 `outputs` 字段时临时回退，并在关卡/注册表附加后的首次 `tick` 解码绑定配方、按真实输出数量重新编译校验，非法则 `FactoryMachine.fail(...)` 转为可回收错误态，不再把越界 O/On 放到运行时。`FactoryMachine.fail` 为新增显式失败入口。
- **标签 `&` 歧义（风险④）**：`FactoryTags.validName` 保留对复合表达式 `A&B` 的字符允许（ConditionExpr 往返仍通过）；新增 `validBindingName` 禁止单个绑定名含 `&`，`FactoryTags.restore` 使用它拒绝歧义存储键。`SfmCompiler`：条件标签按 `FactoryTags.expression` 拆分并逐部声明/校验（A&B 聚合表达式正常），引号标签含 `&` 明确报错；路由 `FROM/TO` 绑定标签改走 `bindingTag` 拒绝聚合符。共享测试新增 `rejectsAmpersandInsideASingleTagName`。
- **未指定面库存计数（风险⑤）**：双代 `FactoryNativeTransfers.OmniPort.contents()` 不再只读首个可用面，而是遍历全部可解析面：每个面内部按资源求和，再跨面按资源取最大值，既覆盖仅侧向暴露的库存又不会把同一底层处理器的多个别名视图重复相加；`insert/extract` 仍逐面尝试到足额。语义为别名安全的跨面并集下界（极端多面各自暴露同资源独立容量时取最大单面量而非总和）。
- **广播分发调试（接续本轮）**：双代 `LoopPatternProviderProviderLogic.getCraftingLockedReason()` 将 `LOCK_UNTIL_RESULT` 在本代理上视为 `NONE`，因为广播器没有自己的实物结果返还通路；否则菜单设置该锁模式后首次成功派发即永久 busy，后续样板全部停发（LOCK_WHILE_LOW/HIGH 仍生效，成员/机器自身的结果锁不变）。`ExternalProviderBridge.dispatch` 包一层捕获 `RuntimeException|LinkageError` 返回 false 的容错（内部 `dispatchChecked`），坏附属供应器只失去本轮机会，不再中断同频道其他成员轮询；`LoopPatternProviderProviderLogic.isBusy` 对成员 `isBusy()` 异常同样跳过。`PatternBroadcastChannels.normalizeChannelName` 修正连续空白重复占位：折叠为单空格后才计入 48 码点上限，末尾不残留占位；共享测试新增 `collapsesRepeatedWhitespaceBeforeTruncatingChannelNames`。
- **验证**：最终离线全量构建通过：1.21.1 **451/451**、26.1.2 **441/441**（0 failures/errors/skipped；相较上一轮工厂修复的447/437各 +4：BroadcastDispatchLockContractTest 1、PatternBroadcastChannelsTest 连续空白 1、FactoryTagsTest & 1、FactoryRiskClosureContractTest 1）。ConditionExprTest 9/9 通过（26.1.2）。均为单元/契约与源码断言；未运行游戏实机或真实回滚故障注入。
- 本地构建 JAR（仅 `build/libs`，**未部署 PCL、未提交/打标/推送、未改已发布 v0.1.10 Release**）：1.21.1 `2,470,226 B` SHA-256 `5D6EF4DFA366F87323298AFEFE7B81A6583E0320234838AEA98AE7E6A7DDF23C`；26.1.2 `2,289,623 B` SHA-256 `9B3D7D0B8BEE468C983E561A5F0C9125504F30308C5904F7E782C197E03E653B`。PCL 仍为正式 0.1.10（D9FA9139…/0950951F…）。

## 2026-12-24 追加：工厂代码缺陷排查与修复（函数内 break、注释 Tab、复合标签计数/路由、MUST 排除重叠、分裂网络标签所有权）

- **1.21.1 复合机器标签 parity（已复现并对齐 26.1.2）**：1.21.1 `FactoryJob.count` 未解析 `A&B`，`targets` 仅查 `tags.positions(tag)`，导致 `has A&B ...` 为 0、经 `storage`/`source` 等通用路径的 `get/put` 找不到成员，且裸 `has resource` 对同一机器挂在多个标签下会重复计数。按指南预期「聚合按位置并集去重、成员只计一次」，将 26.1.2 的 `countMachineTags`、复合 count 分派及 `targets` 复合并集合入 1.21.1 `FactoryJob`；新增 `FactoryJobCompoundTagsContractTest` 锁定。
- **函数声明在外层循环内时的 break（已复现并修复，双代共享）**：`FactoryCompiler.func` 编译函数体时沿用外层 `loopBreaks`，函数体内顶层 `break` 被错误 patch 成「跳出声明所在外层循环」；在循环外调用该函数会跳入无关代码并重复调用直至 `Function recursion exceeds 64 frames`。现进入 `func` 体前清空并保存外层 `loopBreaks`、结束后恢复：函数体内只有自身循环能消费 `break`；无循环时退回文档规定的根级 `break`≡`done`。
- **注释/空行中的 Tab（已复现并修复，双代共享）**：`FactoryCompiler` 构造时对原始行任何 Tab 报 “Use spaces, not tabs, for indentation”，导致纯注释、空行、行尾注释的 Tab 也被拒绝。改为对已掩码注释的行仅检查非空代码行的缩进/代码区域；缩进与代码中的 Tab 仍报错，注释与空行中的 Tab 忽略。
- **MUST 欠额与排除选择器误重叠（已用单测复现并修复，双代共享）**：`FactorySelector.mayOverlap` 原先遍历所有叶子（含 `!` 右侧排除项），使具体选择器 `minecraft:iron_ingot!minecraft:gold_ingot` 与 `minecraft:gold_ingot` 被误判重叠，进而让普通 `put gold` 被 `FactoryJob.requiredTransfer/transfer` 当成偿还 iron MUST 而阻塞或等待。现对无通配/标签/配方参数/全集的具体选择器按有限候选 ID 精确求交（含类型约束）；含通配、标签、Pn/On、P/O 时保留保守回退。新增 `FactorySelectorTest` 回归用例。
- **网络分裂后共享标签对象串扰（代码审读确认风险并修复，双代）**：非 owner 的 `tags` 直接指向 owner 的 `FactoryTags` 实例；当网络分裂使原成员成为新 owner 时，原实现因 `networkOwner.tags == tags` 提前返回，两个已断开的网络仍引用同一可变对象，后续绑定互相污染。`FactoryBlockEntity` 新增瞬时 `tagsOwner` 追踪，不持久化；成为 owner 且检测到 tags 借用自旧 owner 时先复制为新 `FactoryTags` 并继承当前绑定；`shareTags` 按 owner 身份合并/绑定；`loadTag` 重置 `tagsOwner=null`。新增双代 `FactoryTagsOwnershipContractTest`。
- 验证：最终离线全量构建通过，**1.21.1 447/447、26.1.2 437/437**（0 failures/errors/skipped；基线 442/433 增加 FactoryDebugRegressionTest×2、FactorySelectorTest 新用例×1、1.21.1 FactoryJobCompoundTagsContractTest×1、双代 FactoryTagsOwnershipContractTest×1）。修复前定向探针确认：break 探针报 `Line 8: Function recursion exceeds 64 frames`，Tab 探针报 `Line 4: Use spaces, not tabs, for indentation`，mayOverlap 排除用例失败；修复后定向与全量均通过。
- 本地构建产物（**仅本地 build/libs，未部署 PCL、未提交/打标/推送、未更新已发布 v0.1.10 Release 附件**）：1.21.1 `2,466,043 B` SHA-256 `9C736BB3DC67A2D59F25CA44A1A6715D0A6A89CB6A5D73AF4827033A58FCE258`；26.1.2 `2,285,366 B` SHA-256 `40507BEAF996A21D383EE789F780636726E9C6C371CE4942250C546253299829`。PCL 仍为正式发布的 0.1.10（D9FA9139…/0950951F…）。
- 尚未修复、需留意的边界（代码审读，非本次实机复现）：① 配方供应器任务运行期报错且带缓存资源时，或代码提前 `done` 未返还全部 `expected` 产出时，`FactoryJob.finished()` 永久为 false；`FactoryProviderLogic.tick` 只移除 finished 任务，阻塞模式会一直忙、非阻塞模式最多累积 16 个任务后忙，且未返还产出无明确错误提示。② 1.21.1 `FactoryNativeTransfers.move` 在原版 capability 模拟/回滚被第三方破坏时把损失记入 `nativeRecovery` 字符串；两代 `FactoryRecovery` 注释明确当前无重放解码器，该任务不会 finished，拆机后仅保留提示，无法自动归还（26.1.2 用事务回滚，正常路径不产生）。③ `FactoryJob` NBT 恢复时仅以 `parameters.size()` 重新编译（输出数用默认最大整数），被篡改的 O 号要到运行时至多报错而非加载时拒绝。④ `FactoryTags.validName` 允许 `&`，但路由/count 将 `&` 当聚合符，SFM 引号标签含 `&` 无法寻址。⑤ 未指定面的 `OmniPort.contents()` 只读第一个可用面，与跨面逐面转运的库存视图可能不一致。

## 2026-12-24 追加：0.1.10 正式发布（完整 Changelog、Git 推送、Git tag 与 GitHub Release）

- CHANGELOG.md 的 0.1.10 重排为完整、去重的中英双语正式条目（英文 19 条 / 简体中文 19 条）：补齐循环样板供应器供应器整机、频道/重命名、终端与上传、轮询派发、成员原生 UI 与 GUI 修复，以及 Issue #2 Lithium/Radium 兼容修复；拆分原先混合的模拟器配方/机制/UI/JEI/文档长条目，统一英中顺序。发布说明与该段逐字一致（`evidence/CHANGELOG-0.1.10-final.md`、`evidence/GitHub-release-notes.md`）。
- Git：工作区全部非忽略发布文件（268 个文件：188 新增、80 修改）提交在 `origin/main` 的 0.1.9 提交 `361fc57` 之上，commit `ef4a82fcd0f5b27a76c6e5a14e7548c89c5d67ed`（`Release AE2 LoopTech 0.1.10`）；附注标签 `v0.1.10`（tag 对象 `5a70cc48564e026ff42d70a412eda832e6da03c1`，指向 `ef4a82f`）。已推送 `origin main`（`361fc57..ef4a82f`）与 `origin v0.1.10`，远端引用回读一致。旧的本地分支位置保留于 `backup/pre-release-0.1.10-9f57792`；本地 `main` 与 `origin/main` 对齐，工作树干净。
- GitHub Release：`https://github.com/positer/AE2-LoopTech/releases/tag/v0.1.10`，标题 `AE2 LoopTech 0.1.10`，非草稿、非预发布，正式发布；附件 `ae2lpt-neoforge-mc1.21.1-0.1.10.jar`（2,464,532 B，SHA-256 `D9FA9139FA69BA69ED16DB11DAA38F772DEE2DC1DD09D8CB8CF65879BC3408B7`）与 `ae2lpt-neoforge-mc26.1.2-0.1.10.jar`（2,284,296 B，SHA-256 `0950951F47309DF3EAD9C4FD07691C2C4E63B2C589698D71C7E290DDA3A9C421`），从 GitHub 重新下载附件核对哈希与本地构建/PCL 已部署包一致。
- 发布前最终全量构建/测试：1.21.1 **442/442**、26.1.2 **433/433**（0 失败/错误/跳过），产物 `mods.toml` version=0.1.10；PCL 双代 `deploy.py verify` 全 PASS（`VERIFY_ALL_PASS=true`，JDT 保留，其他 mods/saves/实例根未变）。
- 本次发布仅重写 CHANGELOG 文档，不改产品代码或 JAR；发布后对 OVERVIEW/taste 的发布留痕另作 docs 提交推送，`v0.1.10` 标签与 Release 附件仍指向/对应发布提交 `ef4a82f`。

## 2026-12-24 追加：世界模拟器岩浆再生配方（1,000 mB 岩浆 + 滴水石锥/炼药锅催化剂 → 1,250 mB 岩浆）与 JEI/EMI 实际流体输出量

- 新增共享常量 `WorldSimulatorExtraRecipes.LAVA_RENEWAL_TYPE`/`LAVA_RENEWAL_ID` = `ae2lpt:lava_renewal`、`LAVA_RENEWAL_INPUT_MB=1000`、`LAVA_RENEWAL_OUTPUT_MB=1250`。双代 `WorldRecipeCatalog.discover` 在读取数据包配方前注册 `ae2lpt:lava_renewal`（优先级 `RECIPE_PRIORITY=-1`，受 `WorldSimulatorContent.permits(id, type)` 过滤）：输入九宫格 `Items.POINTED_DRIPSTONE`×1 与 `Items.CAULDRON`×1 为共享催化剂（`Requirement.catalyst`，不消耗、1 件可服务整轮全部批次）；流体输入 `FluidInput.raw(fluid -> 'minecraft:lava'.equals(key), 1000)` 为原材料（按批整倍率消耗）；流体输出 `FluidOutput.perBatch(Fluids.LAVA, 1250)` 按批产出；`ItemStack.EMPTY` 无物品产出。
- JEI/EMI 输出量：`WorldRecipeCatalog.Display` 新增 `fluidOutputAmount` 字段，`displays()` 记录 `entry.fluidOutput == null ? 0 : entry.fluidOutput.amount()`（不再让展示层猜固定 1,000 mB）。双代 `WorldSimulatorJeiPlugin` 输出槽用 `Math.max(1, recipe.fluidOutputAmount())` 作为 `setFluidRenderer` 与 `addFluidStack` 用量；`WorldSimulatorEmiPlugin` 用同一数值构造 `EmiStack.of(fluid, fluidOutputAmount)`。既有配方液体输出仍显示 1,000 mB（混凝土返水），新配方岩浆显示 **1,250 mB**。输入岩浆 1,000 mB 与保留催化剂继续由共享 `Display` 自动显示。
- 文档与双语同步：`docs/world-simulator.md` 新增「岩浆再生（滴水石锥 + 炼药锅）」章节并更新三类投入归属表；双代中英文四份 `loop_world_simulator.md` 新增 `### Lava renewal with dripstone and cauldron`/`### 滴水石锥与炼药锅岩浆再生` 章节；`README.md` 英中、`CHANGELOG.md` 0.1.10 英中同步；无新增语言键、未改 UI 布局。
- 契约测试：双代 `WorldRecipeCatalogAdditionsContractTest` 各新增 `lavaRenewalUsesRawLavaWithDripstoneAndCauldronCatalystsFor1250Output`（断言共享常量 1000/1250/ID/TYPE、catalog 中两件催化剂 `Requirement.catalyst`、岩浆 `FluidInput.raw` 1000、`FluidOutput.perBatch(Fluids.LAVA, ... )`、无物品产出、Display `fluidOutputAmount`、JEI/EMI 使用 `recipe.fluidOutputAmount()` 且不再含 1000 输出硬编码）；`GuideMeDocumentationContractTest` 增补中英配方/输入输出/实际 1,250 mB 输出必需文字。最终全量测试：1.21.1 **442/442**、26.1.2 **433/433**（原 441/432，各 +1；0 failures/errors/skipped）。
- 实机探针 `LavaRenewalProbe`（测试专用 `ae2lpt_world_probe`，源码/JAR 在归档 `probe/{1.21.1,26.1.2}`）：完整 PCL 最终模组集与最终 0.1.10，双代 `passed=true`——① 4,000 mB 岩浆 + 1 滴水石锥 + 1 炼药锅：结算 4 批，输入岩浆扣至 0，输出罐 **5,000 mB 岩浆**，两件催化剂各保留 1 个，物品输出槽空；② 1,000 mB 岩浆 + 两催化剂：结算 1 批，输出 **1,250 mB 岩浆**，输入归零、催化剂保留、物品输出空；③ 缺炼药锅或只放炼药锅（缺滴水石锥）均不加工，岩浆与催化剂保留、无产出；④ 仅 500 mB 岩浆（不足 1,000 mB）不加工，岩浆 500 mB 与两催化剂保留、无产出；⑤ JEI/EMI 共用视图 `ae2lpt:lava_renewal`：inputItems=[`minecraft:pointed_dripstone`, `minecraft:cauldron`] 各 count=1 且 `retained=true`，inputFluids=[`minecraft:lava`] `fluidInputAmount=1000`，outputItem 为空，outputFluids=[`minecraft:lava`] **`fluidOutputAmount=1250`**，显示条目总数 1.21.1 **113**（原112+1）/ 26.1.2 **98**（原97+1）。
- 最终 JAR 已原子部署 PCL 双代，`deploy.py verify` 全 PASS：1.21.1 `2,464,532 B` SHA-256 `D9FA9139FA69BA69ED16DB11DAA38F772DEE2DC1DD09D8CB8CF65879BC3408B7`；26.1.2 `2,284,296 B` SHA-256 `0950951F47309DF3EAD9C4FD07691C2C4E63B2C589698D71C7E290DDA3A9C421`。上轮 0.1.10（25ABB417…/AC276679…）备份于 `before/pcl` 与各实例 `mods/_superseded/20261224-010100-ae2lpt-0110-lava-recipe-output-amount/`；JDT 1.5.6/1.6.11 保留哈希一致，其他 mods/saves/实例根不变。版本保持 0.1.10；未 git 提交/打标/推送。
## 2026-12-24 追加：进刻器加速下的取料-处理-输出压缩校验、样板任务结算与 UI 三类投入规则指示

- 验证结论（架构已满足，本轮不改变加速/结算业务逻辑，只补充不变量注释、契约测试与实机证据）：① **极限加速卡（4 张加速卡，周期 1 tick）+ 进刻器**：实机真实 `LoopTickerBlockEntity`（速率 4）对准模拟器，模拟器开启直接 ME 并配置 3 槽预设缓存（1 凝胶/1 糖/1 铁块），ME 内有库存与流体存储；连续 3 个服务端 tick 实测每 tick 新增 20 个粗核源铁（1 次正常 tick 调用 + 4 次进刻器追加 tick 调用 = 5 批 ×4），同时每 tick 扣 3 铁块/3 糖、凝胶仅首次拉取 1 个并保留为催化剂、进刻器按追加调用向 ME 存入 12 mB 回归熵、可见输出槽全程为空。说明每次被加速 tick 都在该次调用内完成预设缓存拉取→处理→输出，而不是只按服务端 tick 产出。② **非极限加速卡（2 张，周期 5 tick）+ 进刻器（4 次追加）**：每个服务端 tick 共 5 次 tick 调用（1 正常 + 4 追加），与 5 tick 周期恰好匹配；连续 3 个服务端 tick 实测每 tick 新增 4 个粗核源铁（恰好一批），铁块/糖每 tick 各扣 1、凝胶保留且不需要重复拉取、同样每 tick 存入 12 mB 熵、可见输出槽为空，无跨 tick 进度丢失或输出延迟。③ **网络输出结算样板任务**：以真实 AE2 控制器+驱动（1k 物品元）+致密能源元件+1k 合成存储 CPU+朝模拟器的样板供应器搭建独立网络，编码处理样板（1 凝胶+1 糖+1 铁块 → 4 粗核源铁）；提交 8 个粗核源铁任务（2 次样板，计划 48 bytes、0 缺失），模拟器开启直接 ME 并以 4 加速卡运行，5 tick 内合成 CPU 完成（`cpuBusy=false`、`stillRequesting=false`），ME 存储得到 8 个粗核源铁，模拟器输入槽保留 2 个凝胶，可见输出槽为空。根因确认：`tick` 直接写入 `grid.getStorageService().getInventory()`（AE2 在其上挂载 `CraftingServiceStorage`），`deliver → storage.insert` 会优先结算等待中的合成 CPU 样板任务。
- 代码：双代 `WorldSimulatorBlockEntity.tick` 补充不变量注释，说明每个正常/进刻器追加 tick 都运行完整拉取→处理→交付路径，且直连 ME 使用挂载 `CraftingServiceStorage` 的存储服务清单，故同 tick 产物可结算样板任务；未修改既有行为。`WorldSimulatorScreen` 为世界模拟器（非重结晶器）左侧工具栏新增独立图标（`Icon.TAB_PROCESSING`，不与 GuideME `?` 重复）的**投入规则**按钮，悬停显示标题与三条规则；输入流体槽悬浮提示也追加同一组规则。重结晶器界面不显示该按钮/规则。
- UI 语言键（双代 `en_us.json`/`zh_cn.json` 各新增 4 键，键集合仍逐键一致）：`gui.ae2lpt.world_simulator.roles`（“Input rules (items & fluid tank)”/“投入规则（物品与流体槽）”）、`.roles.raw`（原材料按批整倍率：每批用量×批次数）、`.roles.fuel`（燃料每轮结算只消耗一次固定量、不随批次数倍增）、`.roles.catalyst`（催化剂只要求存在、永不消耗：共享催化剂或每批母岩）。1.21.1 `ae2lpt` 英中各 742→746 键，26.1.2 英中各 699→703 键；`ae2lpt_hub` 保持各 11 键。
- GuideME 与文档同步：双代中英文四份 `loop_world_simulator.md` 在三类投入章补上 UI 规则入口（左侧工具栏投入规则按钮/输入罐悬浮）及加速压缩与样板任务结算说明；`docs/world-simulator.md` 左侧工具栏表加入投入规则行，新增「加速与样板任务结算」段；`README.md` 英中模拟器段落、`CHANGELOG.md` 0.1.10 英中新增对应条目。
- 契约测试：双代 `WorldRecipeCatalogAdditionsContractTest` 各新增 2 项——`acceleratedTicksCompressPullProcessOutputAndUseCraftingAwareStorage`（断言 `CYCLE_LENGTH {20,10,5,3,1}`、`getStorageService().getInventory()` 存储来源、tick 中 refill→process→flush 顺序、`deliver` 写入 `storage.insert`/流体总量、进刻器调用链）与 `uiExposesRawMaterialFuelAndCatalystRulesBilingually`（断言投入规则按钮、`roleTooltip` 键引用、输入罐提示、英中 4 文字精确内容）；`GuideMeDocumentationContractTest` 增补双语必需文字（Input rules (?) / 投入规则（?）、crafting-aware ME storage inventory / 带合成结算能力的 ME 存储、2 Speed Cards = 5 ticks / 2 张加速卡为 5 tick）。最终全量测试：1.21.1 **441/441**、26.1.2 **432/432**（原 439/430，各 +2；0 failures/errors/skipped）。
- 实机探针 `AccelerationCraftingProbe`（测试专用 `ae2lpt_world_probe`，源码/JAR 在归档 `probe/{1.21.1,26.1.2}`，不发布/PCL 不含）使用完整 PCL 最终模组集与最终 0.1.10：双代 `passed=true`，A/B/C 三场景结果一致（见上）；证据 `evidence/accel-1.21.1-final/` 与 `evidence/accel-26.1.2-final/ae2lpt-accel-craft-probe-report.json` 及日志。
- 最终 JAR 已原子部署 PCL 双代，`deploy.py verify` 全 PASS：1.21.1 `2,463,576 B` SHA-256 `25ABB417B14DF8609D2FD9285A1E9BD682961E70CF6A393D7A88A30DB3B76EAD`；26.1.2 `2,283,329 B` SHA-256 `AC2766794886FF428D6FF7D202883B70C66A91A9A3BAE25C9417062601D75735`。上轮包（7E996C36…/CE5FF7B8…）备份于 `before/pcl` 与各实例 `mods/_superseded/20261224-002317-ae2lpt-0110-simulator-acceleration-crafting-ui/`；JDT 1.5.6/1.6.11 保留哈希，其他 mods/saves/实例根不变。版本保持 0.1.10；未 git 提交/打标/推送。
## 2026-12-23 追加：世界合成模拟器投入模型重构为「原材料 / 燃料 / 催化剂」（含燃料迁移与食物/水语义修正）

- 领域模型：新增共享 `shared/.../world/ConsumptionRole.java` 枚举，三个命名角色同时作用于物品槽与流体槽：`RAW_MATERIAL`（原材料，按批整倍率消耗：每批用量 × 本轮批次数）、`FUEL`（燃料，按批单次固定消耗：每个计划每次结算只扣一次固定量，不随批次数倍增）、`CATALYST`（催化剂，只要求存在、永不消耗）。`consumedAmount(amount, batches)` 集中计算三类消耗，附共享 `ConsumptionRoleTest`。
- `BatchAllocation` 重构为角色分配：`Demand(slots, raw, fuel, catalyst, catalystPerBatch)`（保留旧构造兼容）；流网络中燃料只计一次、`catalyst`（共享）整个计划计一次、`catalystPerBatch` 按批次数计，实际 `consumed[]` 只扣 raw×batches + fuel 一次，催化剂不扣。`BatchAllocationTest` 新增燃料固定一次/共享催化剂/每批催化剂测试。
- `WorldRecipeCatalog` 记录重构：`Requirement(matches, ConsumptionRole role, count, catalystPerBatch)`（`raw`/`fuel`/`catalyst`/`catalystPerBatch` 静态工厂）；`FluidInput(matches, amount, role)`（同样支持 raw/fuel/catalyst）；`FluidOutput(fluid/returnInput, amount, OutputTiming PER_BATCH|PER_SETTLEMENT)`；`Plan(recipe, items, fluidOutput)` 存本轮总流体产出。移除旧 `fluidPerCycle`、`returnFluid`、`retainedPerBatch` 标志。`Entry.plan` 先按原材料流体、原材料物品、每批催化剂、输出容量求最大批次数，校验燃料/催化剂存在，再按角色结算：原材料与每批催化剂×批次数、燃料与共享催化剂一次；`WorldSimulatorBlockEntity.findPlans/fairFluidCaps/finish` 改用 `fluidInput().consumedFor(batches/count)` 与 `fluidOutput()` 总量，移除输出端硬编码 1000 倍率；`fairFluidCaps` 跳过催化剂流体，燃料按 maxBatches=1/成本=固定用量参与公平预算，原材料按每批成本与批量。
- 现有配方逐项迁移：AE2 爆炸转化/引力科技爆炸的所有原料（含多配方重复原料）→原材料，爆炸物标签 TNT/迷你 TNT→燃料（每轮 1 个）；过载 TNT 神秘元件配方触发物→原材料，**过载 TNT→燃料**（每轮 1 个）；混凝土 16 色粉末→原材料（按批），**混凝土固化水→燃料 1,000 mB 每轮一次**，返回水→`FluidOutput.returnInputPerSettlement(1,000)`（每轮只返还一次、不增水、不随批次数倍增）；水晶母岩→每批催化剂（保留、每件每轮一批），水晶水→燃料 1,000 mB 每轮一次；普通凝胶方块/FE 凝胶→共享催化剂，**普通凝胶食物→燃料 1 个每轮一次**（不再按转化方块数每批消耗），FE 凝胶回归熵→原材料流体 10 mB/批；凝胶流体源块→源液原材料 1,000 mB/批→目标液 per-batch 1,000 mB，食物燃料每轮 1 个；JDT fluiddrop 的消耗性催化剂物品→原材料 1 个/批，源/目标液→原材料/按批产出各 1,000 mB；回归熵配方物质球与熵→原材料（1 / 1,000 mB 每批）→4 奇点/批；AE2 转化（非爆炸/非流体不入库）常规材料→原材料，流体浸入水→原材料 1,000 mB/批并 per-batch 返还 1,000 mB；闪电科技：中心/物品输入→原材料、`consume=false` 与避雷针→共享催化剂；引力科技：中心/原料/爆炸物见上，黑洞/白洞物品→共享催化剂；过载配方触发物/过载 TNT见上。
- 文档与双语同步：`docs/world-simulator.md` 新增三类投入定义/消耗公式/配方归属总表，并改写凝胶、水晶、混凝土、并行账本；`README.md` 英中、双代中英文四份 GuideME `loop_world_simulator.md` 新增 `Three input roles: raw materials, fuel and catalysts`/`三类投入：原材料、燃料与催化剂` 章节并同步各配方；`docs/compatibility-matrix.md` 与 `CHANGELOG.md` 0.1.10 英中更新。未新增/修改语言键或 UI 资源。
- 契约测试：`WorldRecipeCatalogAdditionsContractTest` 迁移全部旧断言并新增 `recipesAreMigratedToRawMaterialFuelAndCatalystRoles`（检查三类定义、无旧 flags、爆炸 TNT/过载 TNT 燃料、凝胶食物燃料、水晶/混凝土水燃料、混凝土按轮返还、流体滴落/转化角色、block entity 结算）；`WorldRecipeCatalogLightningContractTest` 迁移避雷针催化剂与闪电原料；`GuideMeDocumentationContractTest` 增补双语法/食物/TNT/过载 TNT/不增水必需文字。最终全量：1.21.1 **439/439**、26.1.2 **430/430**（原 436/427，各 +3：ConsumptionRoleTest、BatchAllocationTest 燃料测试、AdditionsContractTest 角色迁移测试；0 failures/errors/skipped）。
- 实机探针 `ConsumptionRolesProbe`（测试专用 `ae2lpt_world_probe`，源码/JAR 在归档 `probe/{1.21.1,26.1.2}`）：完整 PCL 最终模组集下双代均 `passed=true`，六类实机用例——① 固体凝胶蔓延：4 铁块 + 1 糖 + 1 一级凝胶 → 16 粗核源铁，糖只扣 1 个（4 批也只扣 1）、铁块扣 4、凝胶保留；② 混凝土：4 白色粉末 + 1,000 mB 水 → 4 白色混凝土，输入水扣至 0，输出罐只返还 1,000 mB 水（不是 4,000、不多出水）；③ 恩特罗水晶：4 母岩 + 1,000 mB 水 → 16 恩特罗水晶，母岩保留 4、水只扣 1,000 mB；④ 流体滴落：4 多态催化剂 + 4,000 mB 水 → 4,000 mB 多态流体，催化剂与水各按 4 批扣完；⑤ 凝胶流体转化：4,000 mB 未精炼 T2 源液 + 1 个下界疣 + 1 个二级凝胶 → 4,000 mB 精炼 T2 液体，源液扣 4,000 mB、下界疣只扣 1 个、凝胶保留；⑥ 爆炸转化：4 份 AE2CS 共振水晶尘原料 + 1 个 TNT → 4 个共振水晶尘，全部原料与 TNT 扣完（TNT 只扣 1 个而非 4 个）。
- 全目录反射角色审计（双代最终实机）：1.21.1 共 112 条——物品原材料合计 697、燃料 48（食物 34 条、TNT/迷你 TNT 爆炸物 13 条、过载 TNT 1 条）、共享催化剂 51、每批催化剂 9；流体角色条目：燃料 25（16 混凝土+9 水晶族）、原材料 30、催化剂 0；流体产出：按轮结算 16（混凝土返水）、按批 29；JEI/EMI 显示 112 条。26.1.2 共 97 条——物品原材料 547、燃料 41（食物 34、爆炸物 6、过载 TNT 1）、共享催化剂 50、每批催化剂 4；流体燃料 20（16+4 水晶族）、原材料 28、催化剂 0；流体产出按轮 16、按批 27；JEI/EMI 显示 97 条。14 条（1.21.1）/7 条（26.1.2）非凝胶燃料条目全部逐谓词匹配为爆炸物 TNT 或过载 TNT，34 条普通凝胶条目全部以食物为燃料；`ae2lt:overload_tnt_mysterious_cell` 在双代均为过载 TNT 燃料。FE 凝胶（Just Dyna Things）未安装于本机 PCL，`entropyGooEntries=0`，其角色由静态契约/源码检查（原材料流体 10 mB/批，无食物）覆盖。
- 最终 JAR 已原子部署 PCL 双代，`deploy.py verify` 全 PASS：1.21.1 `2,462,370 B` SHA-256 `7E996C36BA4231A9D807840A4524C6BAF1CA70BC64CBCDF142087D00D51266D3`；26.1.2 `2,282,097 B` SHA-256 `CE5FF7B8780BF0DAE97119E24472C4780DB46DD4E7DBAA8919EEBB3EEFA1D93B`。旧包（86083023…/558F2DC7…）备份 `before/pcl` 与各实例 `mods/_superseded/20261223-234506-ae2lpt-0110-simulator-consumption-roles/`；JDT 1.5.6/1.6.11 保留哈希一致；其他 mods/saves/实例根未变。版本保持 0.1.10；未 git 提交/打标/推送。
## 2026-12-23 追加：恩特罗水晶母岩产出修正为 4/批、母岩生长改为每轮固定 1,000 mB 水（多批不倍增）

- 恩特罗产量：`shared/.../WorldSimulatorExtraRecipes.java` 的 `extendedae_entro` 从 `extendedae:entro_crystal` ×1 改为 **×4**（每批 4 个恩特罗水晶）；`WorldSimulatorExtraRecipesTest` 预期数量同步改为 4。
- 固定水耗：双代 `WorldRecipeCatalog.crystalGrowth` 的 `Entry` 构造从 9 参改为 10 参并设 `fluidPerCycle=true`（`..., new ItemStack(product, family.outputCount()), null, WorldSimulatorExtraRecipes.WATER_PER_CRYSTAL_GROWTH, true)`）。`Entry.plan` 对 `fluidPerCycle` 只要求输入罐 ≥1,000 mB 且不按 `incoming/1000` 限制批次数；`finish` 对整轮只扣一次 1,000 mB 水；`findPlans`/`fairFluidCaps` 已按固定每轮单位处理。
- 关键配套（防止单母岩无限批）：原 `BatchAllocation` 的 retained 需求不随 batches 增长，固定水后一个恩特罗母岩会按输出上限跑 16 批产出 64 个水晶。为正确表达「一批消耗一个母岩催化位但母岩不消耗」，新增 `BatchAllocation.Demand.retainedPerBatch`（保留 3 参兼容构造）、`WorldRecipeCatalog.Requirement.retainedPerBatch`（保留 2/3 参兼容构造），`Entry.plan` 以三分量累计并对水晶催化剂使用 `new Requirement(..., false, 1, true)`。效果：库存每件母岩支撑本轮 1 批，母岩不消耗可下轮复用；有 4 件母岩+1,000 mB 水同轮运行 4 批，有 1 件母岩+1,000 mB 水只跑 1 批；凝胶等既有 retained 催化语义不变。`BatchAllocationTest` 新增纯算法测试 `retainedPerBatchCatalystCapsBatchesWithoutBeingConsumed`。
- 文档与双语同步：`docs/world-simulator.md` 水晶生长段/表/并行说明更新（恩特罗 ×4、每家族计划每轮固定 1,000 mB 水、每件母岩支撑一批保留、不同家族各需 1,000 mB 预算）；`README.md` 英中水晶段落、双代中英文四份 GuideME `loop_world_simulator.md` 水晶小节与表项、`CHANGELOG.md` 0.1.10 英中水晶条目均同步；JEI/EMI 共用视图自动显示恩特罗 ×4、水 1,000 mB。
- 契约测试：双代 `WorldRecipeCatalogAdditionsContractTest` 断言水晶条目 `WATER_PER_CRYSTAL_GROWTH, true`、催化需求 `retainedPerBatch=true`、共享规则 `extendedae_entro` 4 个；`GuideMeDocumentationContractTest` 断言指南含固定水/恩特罗×4 说明。总测试数 1.21.1 **436/436**、26.1.2 **427/427**（各 +1 共享 BatchAllocation 测试）。
- 实机探针（测试专用 `ae2lpt_world_probe`，源码/JAR 在归档 `probe/{1.21.1,26.1.2}`）：完整 PCL 最终模组集双代 `passed=true`：① 1 个 `extendedae:entro_budding_fully` + 1,000 mB 水 → 恰好 4 个 `extendedae:entro_crystal`（不是 1 也不是 64），母岩保留、水耗尽；② 4 个恩特罗母岩 + 仅 1,000 mB 水 → 4 批共 16 个恩特罗水晶，母岩保留 4 个、水只扣 1,000 mB；③ 4 个 `ae2:flawless_budding_quartz` + 仅 1,000 mB 水 → 4 批共 16 个赛特斯石英水晶，水只扣 1,000 mB（证明固定水规则适用于所有水晶族）；④ 500 mB 水 → 不加工、母岩/水保留；⑤ JEI/EMI 共享视图 `ae2lpt:crystal_growth/extendedae_entro`：inputItems 为 4 种恩特罗母岩（count=1、retained=true）、inputFluids=[`minecraft:water`] 1,000 mB、output=`extendedae:entro_crystal`×4；`ae2_quartz` output=`ae2:certus_quartz_crystal`×4；总显示数 112/97。
- 最终 JAR 已部署 PCL 双代，`deploy.py verify` 全 PASS：1.21.1 `2,453,777 B` SHA-256 `86083023B9C6FB3021E35FA28C1D29DA329477306F93559292B8DBF9548EDD39`；26.1.2 `2,273,533 B` SHA-256 `558F2DC70B60E75961D80CBA8E8E4770876156E26EA0E7CF93768E57AA138CA8`。旧上版 0.1.10 备份 `before/pcl` 与 `mods/_superseded/20261223-231000-ae2lpt-0110-entro-count-crystal-fixed-water/`；中间构建（8216627A…/D69A99FA…，固定水但未限制母岩批次数）备份 `evidence/intermediate-pcl/` 并已替换；JDT 1.5.6/1.6.11 保留哈希，其他 mods/saves/实例根未变。版本保持 0.1.10；未 git 提交/打标/推送。
## 2026-12-23 追加：回归熵浸入配方改为物质球 ×1 + 回归熵 1,000 mB → 奇点 ×4（世界与模拟器同步）

- 世界交互：双代 `entropy/EntropyContent.java` 的 `entityTick` 仅接受 `AEItems.MATTER_BALL.asItem()`（原 `AEItems.SINGULARITY.asItem()`）；物质球浸入庞加莱回归熵源时仍消耗该物品与一格熵源，但产出从 `AEItems.SINGULARITY.stack(64)` 改为 `AEItems.SINGULARITY.stack(4)`。旧奇点物品不再触发该世界配方（留在熵源中，熵源不消耗，无产出）。
- 模拟器：双代 `world/WorldRecipeCatalog.discover` 的 `ae2lpt:singularity_recurrence` 条目（优先级 0）要求仍为消耗源流体 1,000 mB，但输入物品改为 `item(AEItems.MATTER_BALL.asItem(), true)`，输出改为 `AEItems.SINGULARITY.stack(4)`；旧「1 奇点 + 回归熵 → 64 奇点」条目已不存在。
- JEI/EMI：两代共用 `WorldSimulatorRecipeViews.get()` → `WorldRecipeCatalog.displays`，配方展示自动更新为「1 个 `ae2:matter_ball` + 1,000 mB `ae2lpt:poincare_recurrence_entropy` → 4 个 `ae2:singularity`」，无需单独硬编码显示。
- 文档与双语同步：`docs/world-simulator.md` 表格行改为物质球/4 奇点；`README.md` 英文与简体中文回归熵段落改为世界与模拟器新配方；双代中英文四份 GuideME `loop_world_simulator.md` 新增 `### Recurrence entropy immersion` / `### 回归熵浸入` 专节；`CHANGELOG.md` 0.1.10 英中新增条目并在旧 0.1.7 的两条历史描述后标注「0.1.10 已改为…」；未新增语言键、未改工具提示/UI。
- 测试：双代 `WorldRecipeCatalogAdditionsContractTest` 各新增 1 项（模拟器条目与 `EntropyContent.entityTick` 必须使用物质球输入与 4 奇点输出、不得保留奇点输入或 64 输出）；`GuideMeDocumentationContractTest` 扩展中英文必需主题/ID 与旧文案清除断言。最终全量测试 1.21.1 **435/435**、26.1.2 **426/426**。
- 实机探针（测试专用 `ae2lpt_world_probe`，源码/JAR 存归档 `../Minecraft Forge Workspace/archive/20261223-224732-ae2lpt-0110-matter-ball-singularity-recipe/probe/{1.21.1,26.1.2}`）：完整 PCL 最终模组集下双代 `passed=true`——① 世界中 1 个物质球投入源态熵源：物质球与熵源方块消耗、恰好生成 1 个掉落实体且为 4 个奇点；同时旧奇点物品不触发：奇点物品与熵源保留、无任何掉落生成；② 模拟器 1 物质球 + 1,000 mB 回归熵 → 输出槽 4 奇点、输入物品与流体耗尽；旧奇点输入 + 1,000 mB 熵不产出，输入保留；③ JEI/EMI 共用视图 `ae2lpt:singularity_recurrence`：inputItems=[`ae2:matter_ball`]×1 非保留、inputFluids=[`ae2lpt:poincare_recurrence_entropy`] 1,000 mB、outputItem=`ae2:singularity`×4（总显示数 1.21.1 112 / 26.1.2 97，均包含此配方）。
- 最终 JAR 已原子部署 PCL 双代，`deploy.py verify` 全 PASS（`VERIFY_ALL_PASS=true`）：1.21.1 `2,453,139 B` SHA-256 `62241FAE0B34C0D95E4DDEE8A21CB740F82C375FB1310F01CAD04892B0C64F9B`；26.1.2 `2,272,904 B` SHA-256 `E90C44696503BD1F1A141ACDD08A43615F1A4462AC4C87855131F6319D21F91B`。旧包备份 `before/pcl` 与 `mods/_superseded/20261223-224732-ae2lpt-0110-matter-ball-singularity-recipe/`；JDT 1.5.6/1.6.11 保留且哈希一致，其他 mods/saves/实例根未变。
- 版本保持 `0.1.10`；未 git 提交/打标/推送。
## 2026-12-23 追加：JEI / GuideME 完整性、双语审计与 26.1.2 JEI 补全

- 部署与审计：本轮最终 `0.1.10` 构建先原子部署到 PCL 双代，再以完整 PCL 当前模组集 + 测试专用 `ae2lpt_world_probe`（`JeiGuideAuditProbe`）在真实客户端采集运行态数据；探针源码/JAR/报告/日志存归档 `../Minecraft Forge Workspace/archive/20261223-221612-ae2lpt-0110-jei-guideme-bilingual-audit/`。
- JEI/EMI 世界模拟器视图（实际调用 `WorldSimulatorRecipeViews.get()`）双代完整：1.21.1 112 条显示，含 16 条 `ae2lpt:concrete_solidification/*`、9 条 `ae2lpt:crystal_growth/*`、8 条凝胶流体变体（`refined_t2` goo_t2/t3/t4、`refined_t3` goo_t3/t4、`refined_t4` goo_t4、`portal` goo_t3/t4）、6 条 `fluiddrop` 及固体凝胶/爆炸/AE2 转化等；26.1.2 97 条显示，含 16 条混凝土、4 条已装水晶族、8 条凝胶流体、6 条 fluiddrop 及固体凝胶等。JEI/EMI 共用该 View，因此两代都能显示新增配方与流体输入/输出。
- 发现并修复的 JEI 缺口：`versions/neoforge-26.1.2/.../client/LoopRecipeJeiPlugin.java` 之前只注册了便携循环磁盘拆解（`cell_disassembly`），漏掉了 1.21.1 已提供的**压印器（Inscriber）**与**爆炸转化（Explosion Transformation）**两个分类、配方与催化剂；26.1.2 英中语言文件也缺少 `jei.ae2lpt.inscriber`/`jei.ae2lpt.explosion`。已补全插件（从 AE2 客户端全量 recipe map 按 `AERecipeTypes.INSCRIBER` 与 `AERecipeTypes.TRANSFORM` 的 `isExplosion()` 收集 `ae2lpt` 配方；物品/流体以外无新增数据需求），并给 `assets/ae2lpt/lang/en_us.json`、`zh_cn.json` 补齐 `Inscriber`/`压印器` 与 `Explosion Transformation`/`爆炸转化`。运行态证实 AE2 map 中有 `ae2lpt:loop_circuit_board`、`loop_processor`、`loop_crystal_powder` 3 条压印配方和 `ae2lpt:infinite_loop_storage_cell` 1 条爆炸配方；1.21.1 原有 3 条压印 + 1 条爆炸 + 11 条拆解未变。
- GuideME 完整性：双代均有 18 个正式指南文件（运行时另载入可选资源包 `purified_loop_crystals.md`，共 19 页）且 `_zh_cn` 与英文目录一一对应。运行态在 `en_us` 与 `zh_cn` 两种语言下均加载 19 页；`ae2lpt:items-blocks-machines/loop_world_simulator.md` 均 `pageExists=true`、`parsed=true`、`compiled=ok`。
- 发现并补齐的 GuideME 内容：原 `loop_world_simulator.md` 仅约 30 行，仍写旧版「产物先送相邻面再送 ME」，未包含混凝土固化、水晶母岩掉落物、JDT 凝胶蔓延与流体转化、并行公平预算、直接 ME 同 tick 输出、容量/加速卡表、配方浏览器说明；已在 1.21.1 与 26.1.2 的英文与 `_zh_cn` 页面同步重写为完整双语指南。另在两代两语言的 `loop_pattern_provider_provider.md` 补上「点击成员条目主体直接打开原生机器界面，右侧 `[移除]` 徽章仍解绑」说明（此前只写齿轮管理）。
- 双语完整性：`ae2lpt` / `ae2lpt_hub` 两份语言文件键集合逐键一致、无空值；1.21.1 `ae2lpt` 742/742、hub 11/11；26.1.2 补键后 `ae2lpt` 699/699、hub 11/11。GuideME 所有页面中英标题结构一致（`loop_factory` 唯一英文行是 SFM 代码语法，属代码示例非译文遗漏）。新增契约测试 `GuideMeDocumentationContractTest` 每代 +3 项（世界模拟器中英文必需主题与旧文案回归、语言键齐/JEI 四键存在、循环 JEI 三分类注册）。
- 最终双代全量测试 **434/434**、**425/425**；最终 JAR 已部署 PCL：1.21.1 `2,452,743 B` SHA-256 `0B6F51EC0DC4C0B105772AB51B48601CDC2779CC870490ABF96ACDDB63FF168F`；26.1.2 `2,272,511 B` SHA-256 `E984A60F1CCDDC9A5F22BE6A67006EB726795A416E5A808688327B3F84D7BF30`。`deploy.py verify` 全 PASS；JDT 1.5.6/1.6.11 保留且哈希一致，旧包备份 `before/pcl` 与各实例 `mods/_superseded/20261223-221612-ae2lpt-0110-jei-guideme-bilingual-audit/`，其余 mods/saves/实例根未变。
- 文档同步：`CHANGELOG.md` 增补 26.1.2 JEI 分类与双语指南条目；本 OVERVIEW/taste 与根工作区文档追加；`docs/world-simulator.md`、`docs/compatibility-matrix.md` 本轮审计后无需改动（内容已准确）。版本保持 `0.1.10`；未 git 提交/打标/推送。
## 2026-12-23 追加：JDT 凝胶流体转化兼容与双代实机验证

- 问题根因：JDT 的 4 条 `goospread` 流体源块配方（`unrefined_t2/t3/t4_fluid_block`→`refined_t2/t3/t4_fluid_block`、`unstable_portal_fluid_block`→`portal_fluid_block`）输入/输出是 `LiquidBlock`，没有物品形态（`asItem()==AIR`，JAR 中亦无 item model）；旧 `gooSpread` 先按物品解析，`optionalItem`/`gooInputRequirement` 返回 null 后整条配方被跳过，导致模拟器只有 `fluiddroprecipe` 流体滴落转化而没有凝胶蔓延的 4 条流体转化。
- 双代 `WorldRecipeCatalog.gooSpread`：解析输入/输出方块状态后，若输入与输出 `FluidState.isSource()` 均为真，则转交新增 `gooFluidSpread(id, tier, sourceFluid, targetFluid)`：为所有达标等级的普通 JDT 催化剂生成 `/<原配方 ID>/goo_t<等级>` 条目，保留凝胶催化剂（不消耗）、每次消耗 1 个对应等级食物标签、`fluidInput` 匹配源流体、`fluidOutput=目标流体`（默认 1,000 mB/份）、`result=ItemStack.EMPTY`，优先级 -1。普通逐份流体会被 `Entry.plan` 按 1,000 mB 源液→1,000 mB 目标液批量结算，输出可进输出罐或直送 ME；JEI/EMI 已有 fluidInputs/fluidOutputs 通道自动显示 1,000 mB 输入/输出。
- 保留原有 `justdirethings:fluiddroprecipe` 路径并实机验证：水 1,000 mB + `justdirethings:polymorphic_catalyst`×1 → `justdirethings:polymorphic_fluid_source` 1,000 mB（催化剂消耗、无残留物品输出）。
- FE 凝胶边界：Just Dyna Things 的 FE 凝胶派生的流体→流体条目需要同时在唯一输入流体罐中放源液与 10 mB 回归熵，当前模拟器无法表示，故 `gooFluidSpread` 只生成普通 JDT 凝胶条目；FE 方块转化保持原有规则，文档/矩阵已明确。
- 实机探针（测试专用 `ae2lpt_world_probe` → `WorldGooFluidProbe`，源码/JAR 在归档 `probe/{1.21.1,26.1.2}`，不发布）：使用最终 PCL 完整模组集与已部署新 0.1.10 在真实客户端集成超平坦世界运行。1.21.1（JDT 1.5.6）与 26.1.2（JDT 1.6.11）均 `passed=true`：`refined_t2`（tier2 凝胶保留 + 下界疣消耗，`unrefined_t2_fluid_source` 1,000 mB→`refined_t2_fluid_source` 1,000 mB）、`refined_t3`（tier3 + 紫颂果，unrefined_t3→refined_t3）、`refined_t4`（tier4 + 幽匿块，unrefined_t4→refined_t4）、`portal`（tier3 + 末影珍珠，`unstable_portal_fluid_source`→`portal_fluid_source`）；输出槽物品为空、输入罐耗尽、输出罐恰好目标液 1,000 mB。另测 tier1 凝胶 + 糖 + unrefined_t2 源液不转化（2 tick 保持原液/食物/催化剂），以及水→多态流体 `fluiddrop` 回归通过。
- 最终双代测试 **431/431**、**422/422**；最终 JAR：1.21.1 `2,444,832 B` SHA-256 `CDEAD50F897D873D5606FB7285B306F543ADA6F9AD700DC6381CE0C466EF2780`；26.1.2 `2,262,283 B` SHA-256 `B60227CA71946000B23046DF3E960B9D45ABBAD96B146328A007DA9CD1C8B461`。已原子部署 PCL 双代，`deploy.py verify` 全 PASS（旧构建备份于 `before/pcl/` 与 `mods/_superseded/20261223-215844-ae2lpt-0110-goo-fluid-conversion/`；JDT 1.5.6/1.6.11 保留且哈希校验通过；其余 mods/saves/实例根未变）。
- 文档已同步：`docs/world-simulator.md` 增补凝胶流体源块转化规则与 FE 边界；`docs/compatibility-matrix.md` 记录 4 条流体转化已实机验证；`README.md`/`CHANGELOG.md` 增补说明；版本保持 0.1.10；未执行 git 提交/打标/推送。归档 `../Minecraft Forge Workspace/archive/20261223-215844-ae2lpt-0110-goo-fluid-conversion/`。
## 2026-12-23 追加：母岩产出改为成熟簇掉落物、JDT 部署 PCL 与全模组实机验证

- 共享 `WorldSimulatorExtraRecipes.CrystalFamily` 改为 `(key, outputItemId, outputCount, namespace, blockPattern)`，移除统一的 `CLUSTER_OUTPUT_COUNT=4`；`WorldRecipeCatalog.crystalGrowth` 双代改为 `new ItemStack(product, family.outputCount())`。成熟水晶簇无精准采集/时运普通破坏的基础掉落映射（按已装模组 JAR 的 `loot_table/blocks/*cluster*.json` 核对）：`ae2_quartz`→`ae2:certus_quartz_crystal`×4；`extendedae_entro`→`extendedae:entro_crystal`×1；`extendedae_plus_lattra`→`extendedae_plus:lattra_crystal`×4；`ae2lt_overload`→`ae2lt:overload_crystal`×4；`neoecoae_energized`→`neoecoae:energized_crystal`×4；`neoecoprototype_grette`→`neoecoprototype:grette_crystal`×2（原战利品表 2–4 随机，模拟器取保底 2）；`molecularmanipulator_star_marrow`→`molecularmanipulator:star_marrow_crystal`×3；`ae2_gvt_paradox`→`ae2_gvt:paradox_crystal`×1；`data_energistics_data`→`data_energistics:data_dust`×1。产出不再是 `*_cluster` 方块。
- 全模组实机探针暴露并修复产品健壮性 bug：`WorldRecipeCatalog.discover` 对 `BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType())` 返回 null 的其他模组自定义配方直接 `type.toString()` 导致服务端 tick NPE；双代均在 `permits` 前加 `if (type == null) continue;` 并补契约断言。中间构建（351065AC… / 26A9ADAB…）在 1.21.1 全模组探针崩溃后已归档并由最终构建替换。
- JDT 部署：PCL 两代 `mods/` 新增官方 `justdirethings-1.5.6.jar`（1.21.1，2,852,641 B，SHA-256 `501E6F23...`；1.5.7 官方 CDN 目前 403/404，不可下载）与 `justdirethings-1.6.11.jar`（26.1.2，2,893,945 B，SHA-256 `27D26ABC...`）；两者只硬依赖 NeoForge/Minecraft。PCL 最终 0.1.10 JAR 已更新为含掉落物与 null 防护的构建，旧 0.1.10 备份在 `mods/_superseded/20261223-212853-ae2lpt-0110-crystal-drops-jdt-pcl/` 与归档 `before/pcl/`，中间构建在 `evidence/intermediate-pcl/`；`deploy.py verify` 全部 PASS。
- 实机探针（测试专用 `ae2lpt_world_probe`，独立存档，不写入产品/PCL）使用部署后的完整 PCL 模组集 + 新 0.1.10 跑真实客户端集成服务器：1.21.1 探针 `passed=true`，JDT 1.5.6 实际加载（`jdtLoaded=true`、5 个 JDT 配方类型注册），9 族母岩全部产出对应掉落物且数量一致、催化剂保留、1,000 mB 水耗尽；26.1.2 `passed=true`，JDT 1.6.11 实际加载（4 个 JDT 配方类型注册），4 个已装母岩族全部正确。探针报告/日志见 `../Minecraft Forge Workspace/archive/20261223-212853-ae2lpt-0110-crystal-drops-jdt-pcl/evidence/`。
- 最终双代全量测试 **431/431**、**422/422**。最终 JAR：1.21.1 `2,444,287 B` / SHA-256 `3D6FCDD346D4D2319FEC8D1B49DABC301CEB28B9F0962AD6876F6CBFA446E15E`；26.1.2 `2,261,734 B` / SHA-256 `37C1CE5326114B96600B9F499A070CDC19AE2EBEC5221EA9155E9286DA53EBF1`。
- 文档已同步：`docs/world-simulator.md` 水晶表改为成熟簇/基础掉落/数量；`docs/compatibility-matrix.md` JDT 行与说明记录已部署版本与核对来源；`README.md`、`CHANGELOG.md` 更新掉落物与空配方类型防护；版本保持 0.1.10；未提交/打标/推送。
## 2026-12-23 实机探针验收（双代 0.1.10）：新功能与 GitHub issue #2

- 测试专用探针（不随产品发布）`../Minecraft Forge Workspace/archive/20261223-210104-ae2lpt-0110-runtime-probe-issue2/probe/{1.21.1,26.1.2}` 在真实客户端集成服务器验证：16 色混凝土固化全过（64 粉末+1,000 mB 水→64 混凝土+1,000 mB 水，500 mB 水拒绝）；真实 AE2 网格下开启网络交互、四张加速卡 1 tick 周期连续 4 tick，每 tick 从 ME 补入白/黑粉末各 8 并在同一 tick 直送两色混凝土各 +8 到 ME，可见输出槽始终为空，1.21.1/26.1.2 双代 `passed=true`。最小夹具只有物品元件，返还水进入输出罐（无流体存储），见归档报告边界。
- GitHub issue #2（Lithium/Radium 流体 Mixin 冲突）以当前 PCL 部署的 0.1.10 JAR（双代哈希一致）在 7 组最小优化器栈实机回归：1.21.1 Lithium+ModernFix+FerriteCore+Alternate Current、Radium、Lithium+C2ME、对照；26.1.2 Lithium、Lithium+C2ME、对照；全部 `ENTROPY_COMPAT_WORLD_PASS ticks=160`，规则关闭日志明确、无 Mixin FAILED/crash-reports、正常保存退出。
- 本轮未改产品源码/版本/PCL；详细探针、日志、哈希与复现命令见 `../Minecraft Forge Workspace/archive/20261223-210104-ae2lpt-0110-runtime-probe-issue2/README.md`。

## 2026-12-23 追加：混凝土固化、同 tick 直送 ME、JDT 兼容矩阵与 PCL 0.1.10 部署

- 共享规则 `WorldSimulatorExtraRecipes` 新增 `CONCRETE_SOLIDIFICATION_TYPE="ae2lpt:concrete_solidification"`、`CONCRETE_WATER_MB=1000`、16 色 `CONCRETE_COLORS` 与 `concretePowderItem/concreteItem/concreteRecipeId`；单测新增 16 色 1:1 映射、水池 8×1000 mB 分配断言。
- 双代 `world/WorldRecipeCatalog.java`：`Entry` 新增 `boolean fluidPerCycle` 字段（9/8 参构造重载默认 false）；`plan` 对固定每轮流体要求 `incoming >= fluidInputAmount` 且不按份数倍增，输出固定 `fluidInputAmount` 并在非直连校验输出罐容量；新增 `concreteSolidification(entries)` 生成 16 色配方（`List.of(item(powder, true))`，`returnFluid=true`，`fluidInputAmount=1000, fluidPerCycle=true`，优先级 -1，配置过滤类型 `ae2lpt:concrete_solidification`）；`concreteSolidification(entries)` 在 `crystalGrowth(entries)` 后调用。
- 双代 `world/WorldSimulatorBlockEntity.java`：`process(ServerLevel, MEStorage)`/`finish(Plan, MEStorage)` 直送；新增 `deliver(MEStorage, AEKey, long)` 先把结算产物直接 `storage.insert` 到 ME，未被接收的余量才进 `pendingOutputs`；`finish` 对 `prepareResult` 先在临时 list 生成全部产物（失败不写/不排队）再交付；固定每轮流体按一次扣除/一次返还（`fluidPerCycle()`），普通逐份流体仍按份数；`findPlans` 扣固定量一次并累计 `plannedOutFluid` 固定一次；`fairFluidCaps` 对固定量配方按 1 个预算单位；`flushOutputs` 待输出改为 ME 优先、再允许面主动输出、最后可见槽/罐。
- `docs/compatibility-matrix.md` 新增 Just Dire Things（JDT，`justdirethings`）行：1.21.1 1.5.7 / 26.1.2 1.6.11 源码与生成配方核对凝胶蔓延适配、FE 替代、实时注入自动对齐；`docs/world-simulator.md` 新增 `## 混凝土固化`，并更新直送 ME/同 tick/极限加速与并行输出规则；`README.md`、`CHANGELOG.md`、`taste.md` 同步。
- 测试：共享规则 8 项、世界契约 5 项、广播契约 4 项；1.21.1 **431/431**，JAR 2,444,197 B SHA-256 `2DD36950BBC9810938950EC9114F1BA86A588A1E69937D4B47243E4CA5226459`；26.1.2 **422/422**，JAR 2,261,649 B SHA-256 `30B01CB4ABB145A2E8BEE5EA59073A5849B0E31D9DED997852A6FCF8E2594C6A`。
- PCL 部署：已通过新归档 `../Minecraft Forge Workspace/archive/20261223-203455-ae2lpt-0110-concrete-parallel-me-pcl-deploy/deploy.py` 原子替换两套实例的旧 0.1.9 为 0.1.10；1.21.1 `ae2lpt-neoforge-mc1.21.1-0.1.10.jar` / 26.1.2 `ae2lpt-neoforge-mc26.1.2-0.1.10.jar` 哈希一致，旧包备份于归档 `before/pcl/` 与各 `mods/_superseded/20261223-203455-.../`；`VERIFY_ALL_PASS=true`，其余模组、saves、实例根文件不变；未启动游戏实机。

## 2026-12-23 追加：整合包注入凝胶配方自动对齐与不冲突配方并行

- 自动对齐：`world/WorldRecipeCatalog.java` 的 `Cached` 增加 `recipeManager` 身份字段，`entries(server)` 在配方管理器实例变化（数据包/KubeJS 重载）或配置修订变化时重新 `discover(recipeManager.getRecipes(), ...)`；`gooSpread` 取消 `tier < 1` 丢弃，读取实时 `tierRequirement`（≤0 任意凝胶），按实时 `BlockTagIngredient`/输入方块与输出方块重建变体，输出通过 `WorldSimulatorExtraRecipes.gooOutput(outputBlockId, itemId -> optionalItem(itemId) != null)` 解析：8 种 JDT 粗矿静态表优先，未命中时按 `raw_x_ore` / `x_ore` / `raw_x_block` 等命名推断已注册的 `namespace:raw_x`，存在即 4 个粗材料，否则 1:1 输出目标方块。
- 新增共享纯算法 `WorldSimulatorExtraRecipes.fairFluidBudgets(int total, List<Integer> costs, List<Integer> maxBatches)`：按批量水位最大最小公平拆分共享输入流体，带整数配额与零配额处理；`WorldSimulatorBlockEntity.fairFluidCaps` 仅直连 ME 模式对多个候选流体配方调用它，并把 0 mB 预算候选本轮跳过。
- 双代 `WorldSimulatorBlockEntity` 改为 `List<WorldRecipeCatalog.Plan> plans = List.of()`；`findPlans(entries, stock)` 在单周期内按排序遍历全部条目，复制输入物品/流体与可见输出槽/罐状态，每接受一个计划扣减消耗性物品、输入流体并累计非直连可见输出槽/罐容量；保留型催化剂不扣减可跨配方共用；`process` 循环 `finish(batch)`；`sameRecipes` 保留同一组配方时的工作进度；`finish` 的 `prepareResult` 异常只回滚本计划 `pendingOutputs` 新增部分。`tick` 的 `ACTIVE` 状态改看 `!plans.isEmpty()`。
- 测试：共享规则 `WorldSimulatorExtraRecipesTest` 增 `injectedGooOutputsDynamicallyResolveRegisteredRawDrops`、`fairFluidBudgetsSplitSharedWaterWithoutStarvingLaterRecipes` 及 `tier 0/-5` 凝胶等级断言（共 7 项）；双代 `WorldRecipeCatalogAdditionsContractTest` 增 `simulatorAllocatesNonConflictingPlansInOneCycleAndRespectsVisibleOutputs`，并补实时管理器缓存/动态输出/公平预算契约（共 4 项）。
- 文档：`docs/world-simulator.md` 增配方注入自动对齐、等级 0/负值、动态粗矿推断、`## 不冲突配方并行` 全节；`docs/compatibility-matrix.md`、`README.md`、`CHANGELOG.md` 同步。版本保持 `0.1.10` 未发布，未改 UI 资源、未提交/打标/部署 PCL。
- 验证：双代 `build` 成功，1.21.1 **429/429**（JAR 2,442,767 B，SHA-256 `7894873AD83E96ACCD6A96E6363F33310FCC7789B23405E45ACD1BF5FDAA706B`），26.1.2 **420/420**（JAR 2,260,222 B，SHA-256 `515902DC39A58D1B6F59BC5601B3FBBD4CDA595691889EA1F48324788C073D1F`）。仍无 JDT/Dyna 实机运行。

## 2026-12-23 世界模拟器 JDT 凝胶/水晶生长与频道成员 UI（0.1.10 未发布）

- 共享 `shared/src/main/java/com/example/ae2lightoptimizer/world/WorldSimulatorExtraRecipes.java` 承载纯规则：JDT 8 种粗矿→4 个粗材料、其余凝胶蔓延产出 1:1 目标方块；普通 JDT 凝胶等级 1–4 与 `goo_revive_tier_N` 食物标签；Just Dyna Things 四种充能凝胶与 `energized_goo` 的 FE→10 mB 回归熵规则（等级 1–5）；9 族兼容矩阵母岩→终态晶簇方块映射（已由 2026-12-23 后续追加取代：产物改为成熟簇基础掉落物，不再产出簇方块）；新增条目优先级 `-1`。单测 `shared/src/test/java/com/example/ae2lightoptimizer/world/WorldSimulatorExtraRecipesTest.java`。
- 双代 `world/WorldRecipeCatalog.java`：`Entry` 与 `Display` 新增 `fluidInputAmount`（默认 1,000 mB；FE 凝胶 10 mB；水晶 1,000 mB）；读取 `justdirethings:goospreadrecipe` / `justdirethings:goospreadrecipe_tag`（配方注册类型 ID）并按 `#c:budding_blocks` 生成 `ae2lpt:crystal_growth/<family>`。`world/WorldSimulatorBlockEntity.java` 的 `finish` 按该字段扣除输入流体；`client/WorldSimulatorJeiPlugin.java`、`client/WorldSimulatorEmiPlugin.java` 仅将实际用量传给配方显示。契约 `WorldRecipeCatalogAdditionsContractTest.java`。
- 双代频道成员管理页：`menu/LoopPatternProviderProviderMenu.java` 新增 `broadcastOpenMember` 客户端动作（`OpenMemberRequest`；26.1.2 使用 `ClientActionKey`），服务端校验 `managingMembers` 与 `pickerChannelId` 后调用 `block/LoopPatternProviderProviderLogic.java#openMemberUi`；`block/ExternalProviderBridge.java` 放宽 `resolveBlockEntity` 包内可见。`client/PatternBroadcastMemberScreen.java` 将成员行主体点击路由到 `openMemberUi`，可见 `[移除]` 徽章区域继续 `setMember(..., true)`，未改布局、控件或语言文件。`hub/ui/HubMemberMenus.java` 公开原生菜单打开方法并接受通用 `BlockEntity` 锚点；`hub/ui/HubMemberLease.java` 将租约锚点泛化为可指向广播供应器的 `BlockEntity`，非中枢锚点按 8 格距离及方块实体身份校验并在失效时关闭容器。契约 `BroadcastMemberUiContractTest.java`。
- `versions.json` 与双代 `gradle.properties` 固定 `mod_version=0.1.10`（未提交、未打标、未发布、未部署 PCL）。`docs/world-simulator.md`、`docs/compatibility-matrix.md`、`README.md`、`CHANGELOG.md`、`taste.md` 同步更新。双代全量构建与单测通过（1.21.1 426/426、26.1.2 417/417）；完整证据见 `../Minecraft Forge Workspace/archive/20261223-192841-ae2lpt-0110-jdt-crystal-member-ui/README.md`。

## 2026-12-22 循环样板供应器供应器与虚相科技兼容性矩阵

- **新增机器 `ae2lpt:loop_pattern_provider_provider`（循环样板供应器供应器 / Loop Pattern Provider Provider）**：采用 AE2 瓷灰机身 + 赛特斯青蓝外围 + AE2LPT 灰白核心三态模型（`offline`/`online`/`broadcasting`），整机占 1 个 ME 网络频道、待机功耗 0 AE/t，内部多频道不额外占 ME 频道。
- 共享层 `shared/.../crafting/`：`PatternBroadcastChannels.java`（多频道视图行展平、滚动钳制、成员排序未接入优先、轮询派发与 `MAX_CHANNEL_NAME_LENGTH=48` 的 Unicode 安全频道名规范化）、`BroadcastFamily.java`（按供应器与样板能力族匹配，同类约束防混绑）、`BroadcastDispatchContext.java`。
- 双代服务端与适配：`block/LoopPatternProviderProviderBlock.java`、`LoopPatternProviderProviderBlockEntity.java`、`LoopPatternProviderProviderLogic.java`（独立频道样板库、服务端成员/类型/名称校验与持久化、机器级「隐藏成员」开关）、`ExternalProviderBridge.java`（发现原版 AE2、兼容性矩阵附属、多方块装配矩阵以及 `Mekanism ME Integration` / `Mek Energistics`）、`BroadcastTerminalChannel.java`（AE2 终端按机器位置与频道统一暴露读写；全员在线且同机型时暴露为原生机器分组，否则优先展示自定义频道名）。
- 双代 Mixin：`mixin/BroadcastPatternProviderMixin.java` 与 `mixin/BroadcastUploadMixin.java`（ExtendedAE Plus 自动上传及隐藏成员过滤）。
- 双代 UI 与手册：`menu/LoopPatternProviderProviderMenu.java`（复用既有 `@GuiSync(100..112)`，新增 `broadcastRenameChannel` C2S 动作不占新同步槽位）、`client/LoopPatternProviderProviderScreen.java`、`client/PatternBroadcastMemberScreen.java`（新增成员预览与管理模式、原位编辑频道名称/保存/恢复默认/取消、修复返回按钮宽度溢出）、双语 `lang/*.json`、`assets/ae2/screens/ae2lpt_loop_pattern_provider_provider.json` 与双语 GuideME 页面。
- **虚相科技（`ae2ve`）加入兼容性矩阵**：`shared/.../compat/LoopComponentRecipes.java` 新增 `"ae2ve"`，`LoopComponentRecipesTest.java` 与 `docs/compatibility-matrix.md` 同步。
- 双代构建与测试通过（`1.21.1`: 413/413、`26.1.2`: 404/404、`check_integration_hub_assets.py` 全绿），并已原子部署至 `AE2 LoopTech-1.21.1` 与 `AE2 LoopTech-26.1.2` PCL 实例；完整记录见 `../Minecraft Forge Workspace/archive/20261222-150317-ae2lpt-pattern-provider-provider/README.md`。

双代 `storage/CellExcess.java` 注册无限盘超额数量组件。`LoopStorageCellInventory.java` 管理可见数量、精确余额、分区和延迟持久化。`LoopStorageCellHandler.java` 补充精确提示。1.21.1 的 `storage/TwinStarCells.java` 将同一盘映射到引力科技的大数库存接口。早期存储验证见 `../Minecraft Forge Workspace/archive/20261215-000918-ae2lpt-long/`。

当前大宗入口由双代 `mixin/BulkAmountScreenMixin.java`、`BulkNumberAccessor.java` 与 `BulkAmountMenuMixin.java` 接入原生数量菜单。`menu/BulkMenu.java` 声明动作，`OptionalCompatMixinPlugin.java` 检查竞争入口。`block/BulkOrder.java` 选择同网空闲 CPU、驱动器和撕裂者。`block/BulkRipperPatterns.java` 解析和核验实际 AE2 样板。`shared/src/main/java/com/example/ae2lightoptimizer/crafting/` 的 `BulkQuantity.java` 解析数量，`BulkPlanner.java` 用精确整数规划材料、整批产量和返还。双代 `storage/BulkStorage.java` 预检材料、容量、分区和过期快照，并在服务端同刻结算。原有纸张入口与固定层数执行器已移除。

## 循环工厂的积木编辑器

两个版本分别维护在 `versions/neoforge-1.21.1/` 和 `versions/neoforge-26.1.2/` 里。以下路径相对于各自 `src/main/java/com/example/ae2lightoptimizer/`。

- `client/FactoryEditorScreen.java` 接入原生样板面板的代码页、积木页和齿轮入口。`client/PrototypeBlocks.java` 负责快捷模板、通用语句、行内输入、拖动落点与撤销。`client/FactoryVisualScreen.java` 处理完整工作区、结构编辑、条件编辑和保存回读。
- `client/visual/VisualUiTheme.java` 统一材质、图符与不同槽形。`client/FactoryEditorJeiPlugin.java` 向 JEI 提供面板尺寸快照和可接收物品的槽。`factory/FactoryEditorMenu.java` 同步配方上下文和保存结果。
- 两代的 `client/visual/BlockGesture.java` 统一处理按下、位移、松开与取消。`VisualDocument.reorder` 按源代码行移动语句或整段子树，检查重新解析的结构并保存一次撤销快照。`VisualExpression` 与 `ConditionEditor` 分别负责各代条件操作数互换。`BlockGestureTest` 覆盖手势边界，`VisualReorderTest` 覆盖换位、插入、注释、跨行 SFM 和条件类型。
- `mixin/LoopCondenserScreenMixin.java` 仅对循环物质聚合器覆盖 AE2 原生模板的 `dialog_title`，沿用机器的默认名或自定义名。由 `ae2lightoptimizer.mixins.json` 的客户端列表加载。
- 两代的 `client/visual/` 均由 `VisualAst`、`VisualParser`、`VisualDocument`、`VisualEmitter` 维护语法树、解析、编辑与输出。1.21.1 用 `VisualExpression`、`VisualExpressionLayout` 排列条件，用 `client/VisualItemIndex`、`VisualFamilies`、`VisualSelector`、`VisualDropRules` 处理资源族和投放。26.1.2 用 `ConditionExpr`、`ConditionEditor`、`VisualGeometry` 处理表达式和几何，用 `VisualResourceIndex` 查询物品。
- 界面锚点位于 `src/main/resources/assets/ae2/screens/ae2lightoptimizer_factory_editor.json`，文案在 `assets/ae2lpt/lang/{zh_cn,en_us}.json`。`src/test/java/com/example/ae2lightoptimizer/client/visual/` 与 `src/test/resources/` 保存模型、布局和逻辑用例。
- 仓库根 `tools/runtime-factory-probe/<版本>/` 的 `VisualEditorAudit` 驱动客户端，`IdInsertionJeiObserver` 和 `ViewerIdInput` 读取真实 JEI 投放位置。探针独立打包。

双代循环工厂编辑器使用共享 `factory/FactorySourceComments.java` 识别原生注释与资源标签，`FactoryCompletion.java` 计算选区和光标，`FactoryProgram.saveStatus` 在保存时检查单一资源 ID。两代 `mixin/MultilineSelectionAccess.java` 读取原生选区锚点，`FactoryEditorScreen.java` 恢复选择方向。共享 `FactoryEditorRegressionTest.java` 覆盖语法和编辑边界，`tools/runtime-factory-probe/<版本>/` 下的 `BackgroundAudit.java` 验证客户端按键和服务端样板回读。

循环集成中枢以独立的 X、Y、Z 边长记录长方体。`HubStructures` 从框架棱定位边界，面上的受支持成员与内部成员使用同一索引，`HubNetwork` 只为框架和玻璃创建壳面节点。`hub/light/` 从每个区块的底角框架同步照明范围，CPU 和附属适配按三轴边界并纳入各自的面成员。

0.1.6 的引力科技兼容位于 `versions/neoforge-1.21.1`。其中 `hub/addon/gravity/HubGravityStructures.java` 管理实体成员和独立端口归属，`LuminaStructures.java` 调用 Lumina 引擎验证紧凑实例。 `mixin/gravity/` 接入按控制器坐标的成型查询、重试、聚变外观更新和量子控制器频道余量。 `hub/network/` 与 `HubChannelNodeMixin` 负责贡献、冲突判定及原生频道中继。

虚相科技（AE2VE 1.1.1）中枢兼容位于 `versions/neoforge-1.21.1`。其中 `hub/addon/virtual/VirtualLayout.java` 实现无外部依赖的四大多方块槽位独占分配，`VirtualApi.java` 一次性解析并校验可选反射符号（不含已退役的 `machine_chamber`），`HubVirtualStructures.java` 维护中枢壳体租约、反向查询与自加载占地。`mixin/virtual/` 下 8 个 `@Pseudo` 可选 Mixin（由 `OptionalCompatMixinPlugin` 按 `dev.ae2virtualexecutor.` 命名空间门控）接管蓝图校验、自动建造拦截、端口归属、剥离模块/回流总成查询与客户端同步。

中枢适配层待修问题见 [AE2LpT 自身派工单](../Minecraft%20Forge%20Workspace/tasks/ae2lpt-0.1.5-internal-blockers.md)。

剩余真实阻断及实机结案条件见 [兼容性派工单](../Minecraft%20Forge%20Workspace/tasks/ae2lpt-0.1.5-upstream-blockers.md)。

双代 HubWirelessBridgeCoreProbe 按有效容量显示和原生数值断言验收。1.21.1 额外验证物理 AE2 网络及万象构序与 AELIS 的触发条件。[复核矩阵](../Minecraft%20Forge%20Workspace/archive/20261202-170912-ae2lpt-compat-gate-triage/MATRIX.md)

双代全功能矩阵的运行报告、证据和复跑编排记录在同级枢纽的 [兼容性归档](../Minecraft%20Forge%20Workspace/archive/20261202-160231-ae2lpt-full-matrix-rerun/README.md)。生产 PCL 制品由归档中的哈希清单标识。

1.21.1 的 HubOmniExtras 按中枢成员索引适配星仪的原生环扫描、归属与视界奇点的静态原生检查。HubOmniSequence 将构序阵列的原生样板槽定位到 14 个实体水晶。三项的缺件和拆壳恢复见 [实机矩阵](../Minecraft%20Forge%20Workspace/archive/20261202-110503-ae2lpt-remaining-compat/MATRIX.md)。

1.21.1 的 HubOmniSequence 负责万象构序功能件准入、物质构筑井原生服务定位与万物演算核心的成型输入。数据能源的 HubDataEnergistics 按实际 CPU 核心提供原生重复层计数。双代 HubEcoFunctionalProbe 通过实际机器节点提交并结算请求。[红灯复测矩阵](../Minecraft%20Forge%20Workspace/archive/20261202-104453-ae2lpt-compat-red-fixes/MATRIX.md)

两代 HubMenu 对完整成员列表分组、分页并验证绑定票据。OptionalCompatMixinPlugin 检查可选目标与私有字段 ABI。万象构序的兼容基准与成型寻址诊断见 [双代实机记录](../Minecraft%20Forge%20Workspace/archive/20261202-021328-ae2lpt-hub-ui-coexist/README.md)。

`tools/runtime-hub-visual-probe/` 提供双代按功能运行的 PCL 隔离探针。真实闪电过载控制器饱和测量、Applied Flux 与循环盘混合读写、Neo ECO 原生集群订单及数据能源交换库读写均由对应探针记录。矩阵及阶段结果见 [功能兼容验收](../Minecraft%20Forge%20Workspace/archive/20261202-013508-ae2lpt-functional-compat/README.md)。

AE2 LoopTech（应用能源：循环科技，AE2LT）的双语项目主页位于 `README.md`。`versions.json` 记录公开简称、原注册域和两个构建目标。两代制品使用 `ae2lt-neoforge-mc` 前缀。

`docs/loop-machine-performance.md` 说明聚合器白名单与全量扫描成本、超算无环调度、循环种子调度及环搜索的基准和边界。`docs/loop-machines.md` 收录两种机器的工作台布局与形态互换。

两代 `integration/LoopTickerTarget.java` 执行朝向目标的追加 tick。部件通过 AE2 网格调度，方块通过现有服务器 tick 服务调用。六向方块模型、物品模型和工作台贴图由 `tools/verify_loop_machine_assets.py` 对照同代 AE2 校验。

## 0.1.8 回归熵重结晶器

- 两代 `world/RecurrenceEntropyRecrystallization.java` 定义催化残骸与消耗基材的矿石配方，按实际可用容量结算物品数量。`WorldSimulatorBlockEntity.java` 共用原生物品和流体能力、零频道节点、缓存补货、合成卡请求、每刻搬运与存档格式。
- `WorldSimulatorMenu.java` 与 `client/WorldSimulatorScreen.java` 共用菜单交互和左侧栏。回归熵重结晶器的独立菜单样式位于 `assets/ae2/screens/ae2lpt_recurrence_entropy_recrystallizer.json`。
- `client/RecurrenceEntropyRecrystallizerSprites.java` 从已安装的 AE2 读取分子装配室材质，保留固定白框并生成有明暗差的停机灰白与运行呼吸材质。`RecurrenceEntropyRecrystallizerRenderer` 和 `RecurrenceEntropyRecrystallizerParticle` 分别绘制悬浮输入和向中央收束的白色粒子。`RecurrenceEntropyRecrystallizerJeiPlugin` 使用运行配方枚举生成三组 JEI 展示。模型和世界方块状态位于 `assets/ae2lpt/`。双语 GuideME 位于 `items-blocks-machines/recurrence_entropy_recrystallizer.md`。

## 0.1.7 循环水晶材质

- 双代 `assets/ae2lpt/textures/item/` 提供循环水晶、碎片、粉末、电路板、处理器的八帧贴图与动画时序。水晶科技启用时，纯净循环水晶由该兼容包的 `assets/ae2lpt/textures/item/` 提供自有贴图。
- 每帧 16×16，按每帧两刻的往返序列播放。循环电路板与处理器保留原轮廓，扫光方向与水晶一致。

## 0.1.7 循环 ME 控制器

- 两代 `controller/` 继承原版控制器的状态、连接与存储供电，管理全向频道接入、集群输出容量和 FE 补电。
- `omni/` 以统一端点协议在控制器上复用原生全向配置页。控制器状态菜单及其左栏按钮由 `mixin/LoopControllerStatus*` 接入。
- `LoopControllerSprite` 在资源加载时将模拟器的循环图案绘到已安装的 AE2 控制器基础纹理和灯光帧上。方块状态保留 AE2 连柱、交叉、离线和冲突形态。

## 0.1.7 循环电路板与循环处理器

- 两代的 `item/ModItems.java` 注册循环元件，`assets/ae2lpt/` 提供模型、灰白物品贴图、本地化名称和双语 GuideME 条目。
- 两代的 `data/ae2lpt/recipe/` 使用 AE2 原生压印配方并接入超算和循环工厂。工程和循环元件的兼容标签位于 `data/ae2lpt/tags/item/`。
- `shared/src/main/java/com/example/ae2lightoptimizer/compat/LoopComponentRecipes.java` 扩展已启用附属的配方数据。1.21.1 从 RecipeManager 重载接入，26.1.2 使用 NeoForge 的配方 JSON 事件。模组、功能和版本组合见[兼容性模组矩阵](docs/compatibility-matrix.md)。

## 0.1.7 循环工厂点击指令

- `shared/…/factory/FactoryInteraction.java` 描述原生脚本中的 `touch`、`hit`、目标面、容器供货和组合键。编译器校验标签和配方代词，解释器每次执行一条点击指令后交还当前 tick。
- 两代 `factory/FactoryBlockInteraction.java` 通过模拟玩家执行原版点击，使用 NeoForge 物品接口借还物品。两代 `item/LoopCrystalItem.java` 提供循环水晶提示，两种语言的 GuideME 说明点击语法。

## 0.1.7 世界合成模拟器每刻搬运

- 两代 `world/WorldSimulatorBlockEntity.java` 每刻从 ME 库存补货、处理已有积压、执行到期配方并主动输出新产物。相邻 NeoForge 能力按方向缓存，正常变更合并为一次库存通知。连续合成恢复相同库存时复用配方分配结果。

## 0.1.7 回归熵

- 两代 `WorldSimulatorScreen` 和 `EntropyGeneratorScreen` 绘制流体余量、预设虚影及 FE 缓存提示。`WorldSimulatorMenu` 将预设资源和数量同步给客户端，`WorldSimulatorBlock` 接受持容器右键灌装。`WorldSimulatorContent` 注册合成卡兼容，方块实体按升级状态请求缺料合成。
- 两代 `assets/ae2lpt/ae2guide/` 中的中英文模拟器页面说明 Shift + 右键补货预设。发电机配方、模型与材质覆盖 1k 至 256M，回归熵桶贴图与世界流体共用呼吸帧时序。

- 两代 `entropy/EntropyContent.java` 和 `EntropyFluid.java` 注册回归熵、流动状态、桶装物及实体交互。`mixin/EntropyFlowMixin.java` 将流动方向反转，26.1.2 的 `EntropySpreadContextMixin.java` 同步修正坡度搜索的方向。客户端分别注册 NeoForge 流体材质。
- 两代 `entropy/EntropyGeneratorBlock.java`、`EntropyGeneratorEntity.java`、`EntropyGenerators.java` 和 `EntropyGeneratorMenu.java` 分别定义灌装入口、发电与储能、档位注册、菜单同步。网络输出优先转为 AE 供能，溢出部分尝试以 Applied Flux 的 FE Key 入库。`client/EntropyGeneratorScreen.java` 复用模拟器的流体罐和六面面板。配方、掉落、朝向、动画及中英文显示名位于各代资源目录。
- `integration/LoopTickerTarget.java` 在追加 tick 入口向网格提交回归熵。 `integration/CraftingRipperExecutor.java` 将实际合成次数传至 `block/CraftingRipperLogic.java`，由后者保存待入库余量。
- `world/WorldRecipeCatalog.java` 对回归熵奇点配方消耗输入源对应的流体量。引力科技爆炸和天体转化使用服务端已加载的配方编码。水晶簇生长保持世界生长逻辑。

## 2026-11-27 循环世界合成模拟器 0.1.4

- 两代 `world/WorldSimulatorBlock.java`、`WorldSimulatorBlockEntity.java`、`WorldSimulatorMenu.java` 与 `client/WorldSimulatorScreen.java` 分别管理方块朝向、库存与结算、菜单同步及界面。两代使用各自的 NeoForge 传输 API。0.1.7 采用 AE2 零频道网格节点并保留离线运行。自动物流先向配置的相邻面推送，再向 ME 送出余量。输入物品与流体可以保存独立补货目标和 AE2 合成请求。界面继承 AE2 分子装配室样式并接入实际流体材质、左侧输出设置和右侧四升级槽。
- `WorldRecipeCatalog.java` 从服务端已加载配方适配 AE2 转化、JDT 流体转换及闪电科技雷劈。它也负责过载 TNT 的专用结果初始化。`WorldSimulatorContent.java` 注册服务端黑白名单、自动导入和两种端口能力。
- `client/WorldSimulatorRecipeViews.java`、`WorldSimulatorJeiPlugin.java`、`WorldSimulatorEmiPlugin.java` 共用服务端配方适配器，通过 JEI 与 EMI 展示导入配方。
- `shared/…/world/BatchAllocation.java` 计算可结算份数和各输入格的实际扣量，支持交叉匹配的原料以及保留的避雷针。资源入口是 `loop_world_simulator`，玩法与配置见 `docs/world-simulator.md`。
- `tools/runtime-ripper-probe/<generation>/…/WorldSimulatorFixture.java` 以已加载的原生配方和真实方块测试五类合成。复现入口为 `verify-background.ps1 -Chain world_simulator`。

## 2026-11-26 循环进刻器 0.1.3

- 两代 `integration/LoopTickerPower.java` 从 ME 网络为相邻机器供电。共享 `LoopTickerEnergyTransfer.java` 负责整 FE 换算、实际扣款、退款和逐刻去重。
- 两代 `integration/LoopTickerTarget.java` 识别进刻器方块与线缆部件。共享 `LoopTickerCascade.java` 负责链式调度、按路径截断环路和限制单次激活的工作量。
- 两代 `IntegratedCpuFixture.java` 使用带感应卡的原生 ME 节点、定向 NeoForge FE 接收夹具和原版熔炉，测量输出方向、叠加效率、拔卡和循环布线。玩法说明见 `docs/loop-machines.md`。

## 2026-11-26 循环集成 CPU 和进刻器 FE 输入

- 两代 `block/LoopIntegratedCpuBlock.java` 沿用原生合成单元结构和交互，其中普通右键打开 20 槽磁盘菜单。对应方块实体保存磁盘并汇总标称容量，`mixin/IntegratedCpuCalculatorMixin.java` 、`IntegratedCpuClusterMixin.java` 和 `IntegratedCpuDiscoveryMixin.java` 分别接入成形、动态容量和原生 CPU 发现。
- `menu/LoopIntegratedCpuMenu.java`、`client/LoopIntegratedCpuScreen.java` 使用原生限制槽和界面基类。两组槽位和背景对应 ExtendedAE 驱动器。资源入口为 `assets/ae2/screens/ae2lpt_loop_integrated_cpu.json`。
- `client/LoopIntegratedCpuModel.java` 和 `assets/ae2lpt/textures/block/loop_integrated_cpu/` 提供在线、离线、结构不成形与连接材质。配方和掉落分别由同名工作台配方和战利品表定义。
- `integration/LoopTickerPower.java` 注册方块和部件的 FE 能力，使用原生能量适配器和 AE2 换算。原有升级库存增加一个感应卡专用位置。
- `tools/runtime-ripper-probe/<generation>/…/IntegratedCpuFixture.java` 检查真实网格、原生合成、两种进刻器供电并请求界面帧。复现入口为 `verify-background.ps1 -Chain integrated_cpu`。

## 2026-11-17 循环机器独立验收树

- `docs/loop-machines.md`：聚合器的网络与离线流程、磁盘分区、回网背压，进刻器的倍率、卡槽、追加 tick 与共存边界；包含两代复现命令。
- 两代 `block/LoopCondenserBlockEntity.java`：原生聚合器加单频道节点的创建、保存和销毁；`integration/CondenserLoopService.java`：每 5 tick 的过滤、物料折算和按实际接收数量结算；`mixin/LoopCondenserMenuMixin.java`：仅循环聚合器原生模板槽接受循环磁盘；`CondenserStorageSlotAccessor.java`：原生模板槽与余额写入桥。
- 两代 `block/LoopTickerBlock.java`、`LoopTickerBlockEntity.java`：朝向与原生总线碰撞形状、节点和升级库存、倍率持久化、保护追加 tick；`menu/LoopTickerMenu.java` 与 `client/LoopTickerScreen.java`：原生四卡槽、升级面板、数值输入与滑条。
- 两代 `client/LoopRateSlider.java`：横向复用 AE2 原生滑块与轨道，并反向映射鼠标事件；紧凑界面只在输入框显示一份倍率数字。
- 两代 `storage/LoopStorageCellItem.java`：工作台标记与两个持久化原生升级槽；`Ae2LightOptimizer.java`：注册机器与磁盘升级卡、原生输入能力和拆卸代表物品。
- 两代 `mixin/OmniNodeEnergyMixin.java`、`OmniConnectionEnergyMixin.java`、`OmniAdHocEnergyMixin.java`：在已有零能耗路由桥中额外去除聚合器自身的能耗计数，保留原生频道分配与普通下游开销。
- `tools/runtime-ripper-probe/<generation>/.../MachineAudit.java`：独立物理网络与精确库存/余额断言、原生熔炉/作物/水晶、真实 JDT 与 Torcherino 共存；`MachineAuditClient.java`：实际界面数值与滑条响应及原生 C2S 消息；`RuntimeRipperProbe.java`、`ClientBootstrap.java`、`verify-background.ps1`：`machine_audit` 场景、帧捕获与退出/制品门禁。
- `tools/verify_loop_machine_assets.py`：使用对应 AE2 JAR 检查核心灰白、156 个外框像素、蓝转绿像素及世界/物品几何；可按显式灰度调色板重建聚合器贴图。
- `.gitattributes`：原生复制的磁盘模型 JSON 固定 LF，避免 Windows 新 worktree 破坏字节一致性门禁。
- 证据位于显式同级枢纽 `../Minecraft Forge Workspace/archive/20261117-220000-ae2lf-machine-audit-worktree/`，不写入其他人的开发运行目录。

## 2026-11-16 工厂终端与手持终端贴图

- 两代 `textures/block/loop_factory_terminal_side.png`：16px 侧面检修板与三道散热栅；新增 `loop_factory_terminal_back.png`：16px 背部接口。`models/block/loop_factory_network_terminal.json` 分别将东西面、南面引用这两张图，正面与顶底引用保持。
- 两代 `textures/item/handheld_loop_factory_encoder.png`：32px 透明底金属手持终端。四份 `design/loop_factory/{generation}/{loop_factory_network_terminal,handheld_loop_factory_encoder}.bbmodel` 与产品引用／内嵌图一致。
- `tools/align_ae2_visuals.py`：`terminal_housing()` 与 `handheld_encoder()` 为像素生成来源，`--only-terminal` 定向生成两类终端；`tools/blockbench/ae2lf_assets.js` 从同一来源读取手持图，不再另画旧手机。
- `tools/verify_ae2_visual_style.py --terminal-only`：检查分面、受保护图、保存状态、编辑源、跨代一致和重复生成。留痕位于枢纽 `archive/20261116-203649-ae2lf-terminal-housing/`。

## 2026-11-16 发布 0.0.7：循环工厂无线结构（工厂网络成员 + 主网传输）

- 两代 `omni/OmniFactoryWireless.java`：结构判定（正下方是终端，或 `getFront()==UP` 的工厂样板供应器）。
- 两代 `omni/OmniFactoryNetworks.java`：频道 id → 工厂网络成员（机器实体 + 维度/区块），供 `FactoryServer.contains/members` 查询；成员持实体而非 `IGrid` 快照，避免 AE 合并后实例失效；同一机器可作为多个工厂网络成员，成员按频道独立增删。
- 两代 `omni/OmniConnectorBlockEntity.java`：`refreshFactoryLink()` 同时做「工厂网络成员登记（`factoryGrid()`，供应器为子网）」与「AE 传输（只接机器主节点）」；`getGridConnectableSides` 排除底面，避免下方机器通过相邻关系短接。
- 两代 `factory/FactoryServer.java`：`contains`/`members` 接受成员区块内的位置；`factory/FactoryBlockEntity.onReady()` 就绪时通知上方连接器；`omni/OmniContent.java` 每秒复核结构。
- 两代 `omni/OmniConnectorBlock.java` + `client/OmniOrbitParticle.java` + `particles/omni_orbit.json`：`wireless` 方块状态与单方块内环绕粒子。
- 删除 `versions/neoforge-26.1.2/.../textures/item/README.txt`，消除 `Invalid path in datapack` 告警。
- 探针：两代 `FactoryWirelessProbe` 与 `factory_wireless` 链（25 条断言，含「一个机器同时属于两个工厂网络」场景），`verify-background.ps1` 同步链白名单、链名、截图豁免与断言。
- 验收：单测 281／279；两代 `factory_wireless` 各 25 条断言通过；制品 806,437 B `ce27e119…7482e5`／824,871 B `ee072dd1…f5b291bb`；已推送 `v0.0.7` 并更新 GitHub Release，未部署 PCL。归档见枢纽 `../Minecraft Forge Workspace/archive/20261116-134500-ae2lf-factory-network-multi/`。
## 2026-11-15 发布 0.0.6

- 版本 0.0.6 已构建并打标签 `v0.0.6`：两代制品 1.21.1 794,553 B `84af9216…36ab`、26.1.2 813,220 B `a47d131e…72c7`；单测 281／279 全通过；1.21.1 `-Chain template` 原生链通过（零合成费、一次 tick 整链、材料精确）。
- 发布内容：连接器私有／公开频道与原生锁形开关、撕裂者零待机耗电／零整链费用／无限并行、第三方样板槽位兼容、超算翻倍接入闪电科技、撕裂者 256M 配方、四个工厂机器配方恢复有序，以及连接器语言文件与导入按钮的两处修复。
- 发布留痕归属枢纽 `../Minecraft Forge Workspace/archive/20261115-191500-ae2lf-omni-access-ripper-ae2lt/`；`main` 与 `v0.0.6` 已推送到 `origin`，并创建 GitHub Release `AE2LF 0.0.6`（两代 JAR 为发布附件）。
- 部署：0.0.6 已装入 PCL `AE2-lightoptimizer-26.1.2`（原 0.0.5 备份），实机启动到主菜单并正常关闭；1.21.1 实例仍是上一版。全量检查：1.21.1 `omni_access`／`ae2lt_capacity`／`template` 与 26.1.2 `template` 全通过，单测 281／279。

## 2026-11-15 频道私有/公开、撕裂者零自身耗电与闪电科技兼容

- `shared/.../network/OmniLinkDirectory.java`：`Link` 增加 `owner`（UUID 字符串）与 `visibility`（`PUBLIC`/`PRIVATE`），名称索引按可见性分命名空间，新增 `visibleTo`/`canSee`/`sortedVisible`；旧存档字段缺失时按公开加载。
- 两代 `omni/OmniLinkSavedData.java`：编解码新增可选 `owner`/`visibility` 字段；`create(name, visibility, owner)` 重载。两代 `omni/OmniConnectorMenu.java`：`createPrivate`/`selectedPrivate` 同步字段、`omniCreatePrivate` 客户端动作、可见性过滤与服务端二次校验。
- 两代 `client/OmniConnectorScreen.java` 与 `assets/ae2/screens/ae2lightoptimizer_omni_connector.json`：原生 `ToggleButton`（LOCKED/UNLOCKED）可见性开关、行文本私有标记、名称框宽度让位；双语语言文件新增 `omni.private`、`omni.visibility`、`omni.visibility.hint` 并缩短 `omni.links`。
- 两代 `block/CraftingRipperBlockEntity.java`：节点待机功耗 5.0 → 0；同日后继改动又取消了每次整链 50 AE 的费用（见下条）。两代 `block/RipperPatternInventory.java`：`insertItem` 对超出收缩后尾部的槽位重新生长库存，写入后批量触发一次变更；不接受的样板原样返回。
- 两代 `compat/OptimizerFlowContext.java`、`compat/OptionalCompatMixinPlugin.java`、`mixin/compat/ThunderboltBorrowedCapacityMixin.java`、`mixin/compat/ThunderboltSupplyMixin.java`、`resources/ae2lightoptimizer.compat.mixins.json`、`META-INF/neoforge.mods.toml`：可选的 Thunderbolt 最大流桥接，缺该模组时按类资源缺失整份不应用。
- `tools/runtime-ripper-probe/1.21.1/.../OmniAccessProbe.java`、`OmniAccessClient.java`、`Ae2LtCapacityProbe.java`：新链 `omni_access`（可见性、菜单拒绝、撕裂者零耗电与第三方槽位写入、双语界面截图）与 `ae2lt_capacity`（过载控制器 128→256→128）；`verify-background.ps1` 扩展链白名单、截图门禁、链名映射与耗电断言；`tools/verify_omni_saved_data.py` 支持 `omni_access` 的所有者／可见性磁盘回读。
- 追加（同日）：合成撕裂者配方 `C` 键由 4M 循环存储核心改为 256M 循环存储核心，生成器与配方契约测试同步；指南页耗电文案改为零待机耗电。
- 追加（同日）：四个循环工厂机器配方（网络终端、样板供应器、编码面板、手持编码器）由无序改为有序，材料不变；新增 `shared/.../crafting/LoopFactoryRecipeShapeTest.java` 锁定形状与结构性约束。
- 追加（同日）：取消合成撕裂者每次整链 50 AE 的费用（`CraftingRipperExecutor` 与 `RipperNativeCrafting` 不再扣电，`RIP_ENERGY` 删除）；`ExecutingCraftingJobMixin.ae2lightoptimizer$limitOperations` 对撕裂者任务返回整批剩余量，撕裂者视为无限并行合成；探针与门禁的费用／待机断言同步为 0。
- 版本 0.0.5 → 0.0.6（两代 `gradle.properties`），`CHANGELOG.md` 增加 0.0.6 双语文案；`docs/omni-connector.md`、`docs/crafting-ripper-patterns.md`、`docs/optimizer-channel-capacity.md` 同步合同与边界。
- 验收：1.21.1／26.1.2 各 278／276 项单测零失败；1.21.1 `-Chain omni_access` 与 `-Chain ae2lt_capacity`（thunderbolt 2.0.3 + ae2lt 2.1.3）原生通过，制品 794,886 B `144cfc3e…`／813,566 B `1be91d8b…`。证据归属枢纽 `../Minecraft Forge Workspace/archive/20261115-191500-ae2lf-omni-access-ripper-ae2lt/`；26.1.2 未跑原生客户端，未部署 PCL。
## 2026-11-12 全向连接器一次性破坏版 PCL 部署

- 已安装代码：`80db0cf93ad7bf1cc29ee1591172a2068be16ee2`／`v0.0.5-omni-one-hit.20261112`，两代对应实例均回读一致（1.21.1 785,621 B `BA29A0D7…`，26.1.2 804,271 B `5A85A33D…`）。
- 旧包保存在各实例 `_superseded/20261112-130407-ae2lf-pcl-omni-one-hit-deploy/`，以 `.jar.bak` 结尾；每个实例仍只有一个活动 AE2LF JAR。
- 部署与独立回读证据位于 `../Minecraft Forge Workspace/archive/20261112-130407-ae2lf-pcl-omni-one-hit-deploy/`，含 720／1007 个原文件清单、1,571 个存档文件保持字节与时间戳、安装与备份哈希。
- 本次只更新部署文档，没有重新构建、没有启动游戏，也没有改动配置与依赖。

## 2026-11-12 全向连接器一次性破坏

- 两代 `omni/OmniConnectorBlock.java`：`updateBlockStateFromBlockEntity` 增加“方块已不在该坐标时返回当前状态”的守卫，避免拆除过程中 AE2 的 `markForUpdate` 把空气写回连接器；其余行为与资源不变。
- 两代 `tools/runtime-ripper-probe/.../OmniProbe.java`：新增 `case 9/10` 单端带电频道一次性破坏场景（真实 `player.gameMode.destroyBlock`），原 `case 9..11` 顺延为 `11..13`；`tools/runtime-ripper-probe/verify-background.ps1` 的 `-Chain omni` 必需项加入四条新检查。
- 验收：1.21.1／26.1.2 各 274／272 项单测零失败；`-Chain omni` 原生链两代通过，且用“回退两行守卫”的制品做过反向对照（`linked_connector_breaks_in_one_hit` 失败）。制品 785,621 B `BA29A0D7…`（1.21.1）与 804,271 B `5A85A33D…`（26.1.2）。
- 证据归属枢纽 `../Minecraft Forge Workspace/archive/20261112-123226-ae2lf-omni-one-hit-break/`；未部署 PCL。

## 2026-11-11 低色差线缆版 PCL 部署

- 已安装代码：`655a4287baf850eaf428b22a29a4945b4fcbce7c`／`v0.0.5-cable-restore.20261111`，两代对应实例均回读一致。
- `../Minecraft Forge Workspace/archive/20261111-205934-ae2lf-pcl-cable-deploy/` 保存最终制品约束、全部原文件清单、旧包备份位置及独立安装回验。
- 本次只修改部署文档，没有重新构建或启动游戏。

## 2026-11-11 工厂网络线缆材质还原

- `design/loop_factory/references/loop_factory_cable_original.png`：0.0.5 发布提交 `1ea5964` 的原始低色差贴图，双代共用的唯一还原来源。
- 两代 `textures/block/loop_factory_cable.png` 与 `design/loop_factory/<版本>/loop_factory_interface_cable.bbmodel`：运行图和编辑源内嵌图同步；完整立方体、UV、物品模型与 blockstate 不变。
- `tools/align_ae2_visuals.py --only-cable`：只恢复线缆；完整生成与 `tools/blockbench/ae2lf_assets.js` 导出也使用原始图，避免高对比网格重新覆盖。
- `tools/runtime-factory-probe/verify-background.ps1 -CableOnly`：仅运行原生物品／世界两场景，支持不可覆盖的只读回验。两代 274／272 单测、视觉和包内差异检查通过；产品 JAR 仅一张贴图发生变化。

## 2026-11-11 全向连接器 PCL 部署

- 最终两代制品已安装至对应 PCL 专用实例，代码提交 `be4d0fd451a890e68806617a6d447ba5b54ae29c`。
- 部署证据位于 `../Minecraft Forge Workspace/archive/20261111-163146-ae2lf-pcl-omni-deploy/`，含完整原文件清单、旧包位置、安装哈希与独立只读回验；每个实例仍只有一个活动 AE2LF JAR。
- 本次仅更新部署文档，未重建或改写代码；未启动游戏。

## 2026-11-11 全向连接器

- 最终验收：274／272 项单测、双代原生连接与粒子检查、各 178 项 UI 场景、20 张人工视觉复核及制品冻结后的只读回验通过；开发 mods 恢复初始十文件哈希清单。最终轮次为 `pulse-r2`。
- `docs/omni-connector.md`：行为边界、逐文件职责、原生校验含义与操作说明。
- `shared/.../network/OmniLinkDirectory.java`：命名频道的稳定标识、规范化与分页排序缓存；`OmniWhitePalette.java`：保留透明度及明暗的全白色板。
- 两代 `omni/`：方块与实体、全服存档频道目录、每个频道唯一的原生虚拟枢纽、原生菜单与内容注册。生命周期移除虚拟边，不新增区块票据。
- 两代 `client/OmniPulseParticle.java`、`particles/omni_pulse.json`：原生白色精灵与单块范围慢速外扩；服务端派生 `online` 状态控制启停。
- 两代 `client/OmniConnectorScreen.java` 与 `OmniWhiteSprite.java`：原生 AE2 配置页与依赖材质运行时白光适配；`mixin/Omni*EnergyMixin.java`：仅免除连接器节点与虚拟连接的频道能耗。
- 两代新增 blockstate、原生父模型引用、atlas 源、三材料无序配方、掉落表、双语名称与 GuideME 页面；`tools/generate_omni_connector_resources.py` 可重新生成资源，`verify_omni_resources.py` 只读对照原生状态与模型。
- `tools/runtime-ripper-probe/{generation}/.../Omni*`：独立的原生网络、实际机器中继、卸载重连、配方拆放与双语 UI 校验助手，随 `-Chain omni` 运行，不打入产品。
- 验收证据归属枢纽 `../Minecraft Forge Workspace/archive/20261110-205415-ae2lf-omni-connector/`；最终状态以该目录完成记录为准。

## 2026-11-10 编码面板 UI 专项

- 两代 `assets/ae2/screens/ae2lightoptimizer_factory_panel_recipe.json`：直接继承原版共用“样板编码”标题；保留现有加工限定与附加代码页签。
- 两代 `ae2lightoptimizer_factory_editor.json` 与 `client/FactoryEditorScreen.java`：原生标题／背包锚点、加工返回图标及贴框水平页签；共用编辑器输入行为不变。
- `tools/runtime-factory-probe/verify-background.ps1 -PanelUiOnly`：只运行相关配方／代码／上传与双语原版对照，保留完整覆盖、加载身份和正常退出门禁。
- `BackgroundAudit.java`：本专项记录实际窗口和槽位坐标，并通过原生页签回调返回配方页。
- 证据：`../Minecraft Forge Workspace/archive/20261110-100300-ae2lf-panel-ui/`，含修改前截图、原版对照和像素检查脚本。
- 验收：262／260 项单测、两代各 44 项中英文客户端场景、四组原版坐标与标题像素对照及独立回读通过；开发目录助手已恢复。


## 2026-11-10 AE2 原生视觉资源

- `docs/ae2-visual-style.md`：固定 AE2 参考版本、资源来源、方块／面板保护边界与界面约定。
- `tools/align_ae2_visuals.py`：读取各版本自身 AE2 依赖，生成三类机器外框、终端和完整立方体线缆材质，同步三类 Blockbench 源文件；插件导出后自动收口。
- `tools/verify_ae2_visual_style.py`：按显式 Git 基线检查存储／面板受保护素材、核心像素、完整线缆模型、依赖贴图与重复生成一致性。
- `design/loop_factory/<generation>/`：线缆保持完整立方体，终端区分正面／外壳，面板源文件包含原生外壳、后部连接结构及三层遮罩。
- 两代 `client/FactoryUploadScreen.java`：居中的原生 AE2 背景与按钮列表；`FactoryEditorScreen.java` 和 screen JSON：原生页签与为字数计数器预留宽度的状态栏。
- `tools/runtime-factory-probe/verify-background.ps1`：新增 `-StyleOnly` 聚焦真实 UI／物品／方块／面板场景，`-EvidenceRoot` 允许直接写入枢纽留痕；原有模式与验收要求继续保留。
- 本轮证据位于 `../Minecraft Forge Workspace/archive/20261110-090500-ae2lf-visual-style/`。开发制品与公开的 `0.0.5` 发布分开记录。
- 最终验证：两代 262／260 项单测及各 172 项客户端专项通过，独立回读通过；测试助手恢复原状，未部署或发布。


## 2026-09-12 editor scroll coordinate correction

Both `FactoryEditorHighlightMixin.java` adapters now draw in the native parent's content coordinates and inherit its viewport scissor. Previously they subtracted scroll twice and established another clip inside an already translated pose, producing blank space below prematurely hidden text. Visibility checks retain the exact native scroll value; the caret uses the native cursor-line index.

`tools/runtime-factory-probe/<generation>/.../EditorScrollAudit.java` adds ten native scenarios for top/down/end/up movement, fractional wheel scrolling, click positioning, selection, wrapped content, shorter text and empty text. `archive/2026-09-12-editor-scroll/` preserves the old JARs, native parent-source excerpts, before/fix source snapshots, the identical pre/post render checks, screenshots and deployment evidence. The old production JARs reproduce seven failed scroll scenarios in each generation.

Both corrected native runs pass all 20 scroll scenarios, the existing 22 syntax screenshot checks and channel/MUST/function logistics regressions. Full build/test gates pass with 262/260 tests. The accepted JARs (`3d5ae037...` / `64dabb18...`) are installed in both PCL instances with previous JAR backups; 665/905 save files and all other existing instance files retain bytes and timestamps. All ten original development run/mods files were restored. [Final report](archive/2026-09-12-editor-scroll/REPORT.md).

## 2026-09-13 README current-capability rewrite

`README.md` now presents the current AE2LF feature set in complete English followed by complete Simplified Chinese. It identifies 0.0.5 as the public release and covers Loop Factory execution refresh, redstone edges, lexical channels, comments/highlighting, recipe previews, ID insertion, unloaded chunks, crafting services, Loop Storage, and compatibility limits. Its bulk-logistics section describes compressed batches, checked signed-64-bit accounting, independent job backpressure/recovery, and the bounded 4,096-round / 2,304-batch regression evidence without making universal throughput claims. The documentation-only change is recorded in [archive/2026-09-13-readme-rewrite/REPORT.md](archive/2026-09-13-readme-rewrite/REPORT.md).

## 2026-09-12 complete editor highlighting and slash comments

`shared/.../factory/FactorySyntaxHighlighter.java` lexes whole source into UTF-16 spans, including both supported languages, Unicode names, resource tags, logical/comparison operators, aggregate and indexed recipe references, strings, and comments. Its range intersection preserves token context across native soft-wrapped visual lines. Both adapters' `FactoryEditorHighlightMixin.java` cache spans only after a text change and restrict the render override to `FactoryEditorScreen`.

`FactorySourceComments.java` masks unquoted `//` comments without changing offsets or line numbers. `FactoryCompiler.java` uses the masked text for indentation parsing; `SfmSyntax.java` uses it for dialect recognition and tokenization. Original program source remains editable and persisted. `FactoryCompletion.java` discovers Unicode declarations and ignores trailing slash comments. `FactorySyntaxHighlighterTest.java` adds 11 classification/wrapping/maximum-source tests; `FactorySlashCommentTest.java` adds 8 compiler, quotation, line-number and coloring regressions. Both full suites pass (262/260).

`tools/runtime-factory-probe/<generation>/.../SyntaxHighlightAudit.java` supplies native widget fixtures, verifies render-cache refresh and captures 11 unmodified framebuffer pages per generation. `ChannelFunctionAudit.java` exercises commented function calls and SFM transfers with real containers. `docs/loop-factory-highlighting.md` contains bilingual syntax and comment examples. `archive/2026-09-12-complete-highlighting/` retains builds, focused test XML, frozen accepted JARs, artifact verification, native and pixel-check scripts, runtime-mod backups and exact-hash PCL deployment tooling.

Final native runs pass on both generations, including all 22 original screenshot checks and the added SFM comment transfer ending at A/B/Dst = 0/0/15. Both PCL instances now contain the accepted JARs (`91db1f1f...` / `937e6830...`); all 1,570 save files and other instance bytes/timestamps remain unchanged. Ten original development run/mods files were restored after normal client exit. See [the dated report](archive/2026-09-12-complete-highlighting/REPORT.md) for exact hashes, scopes and evidence locations.

## 2026-09-12 channel highlighting and function isolation

`FactoryCompiler.RESERVED` now includes `channel`, so the native editor's shared highlighter classifies it correctly and tag/function names cannot shadow it. CALL instructions retain their lexical channel in their previously unused target field. `FactoryMachine.effectiveChannel` derives inherited function routing from the existing return-address stack; no instruction indexes or persisted snapshot fields change. Both adapters' `FactoryJob.transfer(GET, ..., channel)` also retain the requested channel.

`FactoryChannelIsolationTest.java` adds six regressions that failed on the previous code and pass after the correction. Native `ChannelFunctionAudit.java` in each isolated helper verifies real container balances, nested function MUST resume, the direct channel-aware GET API and independent jobs. The legacy helper now includes the channel scene in its native tick lifecycle; screenshot capture waits for the editor to render. Final targeted native runs and screenshot checks pass on both generations, alongside 243/241 full unit tests. `docs/loop-factory-channels.md` defines the routing and shared-inventory boundaries. `archive/2026-09-12-channel-isolation/` retains red results, failed helper attempts, explicit final native verification, production-byte audits, runtime-mod restoration, and the PCL deployment/backup evidence.

## 2026-09-12 PCL test deployment

Following the completed native campaign, the user requested local installation for manual testing. Both accepted 0.0.5 JARs are now installed in the existing `AE2-lightoptimizer-1.21.1` and `AE2-lightoptimizer-26.1.2` PCL instances. Only each production JAR changed; all 1,570 save files and every other existing file retain their bytes and timestamps. No client was launched as part of deployment.

`archive/2026-09-12-pcl-final-deployment/` contains `deploy.py` (exact artifact and target guards, previous-JAR backups, complete before/after inventories), `deployment.json` (installed hashes and preservation counts), `<generation>-before.json` / `-after.json` (every instance file), `backups/<generation>/` (the two previous production JARs), and `REPORT.md` (deployment scope and manual test handoff). This follow-up supersedes the earlier campaign's no-install status; its original completion evidence remains immutable.

## 2026-09-12 expanded logistics and native pattern preview

The current development update repairs channel-local unquantified MUST accounting, old inflated pending-count migration, native recipe target previews independent of factory-code validity, resource-only machine removal recovery and native chunk tick eligibility. It adds GUI-carried item/container ID insertion plus optional JEI/legacy EMI dragging. Final acceptance is complete for the frozen current JARs: 179/182 full native scenes, five input profiles (127 cases / 266 frames), separate-JVM restart, legacy Mekanism 2,304 batches, and all 18 final7 Ripper chains. Strict collectors pass 77 factory checks, 5/5 input profiles and 18/18 Ripper runs; unit tests pass 237/235. All ten original run/mods files are restored exactly. Scope, immutable failures and evidence live in `archive/2026-09-12-expanded-background-qa/REPORT.md`; this does not publish or install a new release.

New and changed source/tool responsibilities:

- Both adapters' `client/FactoryEditorScreen.java`: GUI-carried-only left/right ID insertion, exact native caret/selection replacement, atomic 4096-selector/65536-source limits, and shared viewer drop bounds.
- Both adapters' `client/ContainerResourceIds.java`: read-only copies queried through native fluid/energy/item capabilities and AE cell inventories; deduplicated actual content IDs, canonical FE selector, and guarded legacy chemical lookup.
- Both adapters' `client/FactoryEditorJeiPlugin.java` and legacy `client/FactoryEditorEmiPlugin.java`: independent optional public viewer plugins for typed item/fluid dragging into the code area. Viewer APIs are compile-only and never bundled.
- `tools/runtime-factory-probe/<generation>/.../{ItemIdInsertionAudit,NativeIdInput,ViewerIdInput,IdInsertionJeiObserver}.java`: actual native menu/inventory synchronization, synthetic native GUI callbacks, real viewer sidebar drags, client/server resource snapshots, and framebuffer captures.
- `tools/runtime-factory-probe/verify-id-insertion-background.ps1` and `verify-id-insertion.py`: exact viewer isolation/restoration and independently reconstructed per-case text/caret/resource/save/framebuffer gates.
- `tools/runtime-factory-probe/verify-background.ps1 -ValidateExisting`: reuse every normal postcondition against immutable completed native evidence, verify current artifacts, and write a separate revalidation manifest; launch failures remain archived separately.
- Both adapters' `FactoryServer.java`: tick factory hosts only when the existing native chunk holder is eligible to tick, without loading chunks or renewing tickets; this prevents waiting jobs from keeping their own FULL chunks loaded through save notifications.
- Shared `FactoryMachine.java`: pass the executing instruction's channel into required-transfer accounting.
- Both adapters' `FactoryJob.java`: channel-filtered outstanding MUST quotas and migration of persisted inflated pending remainders without replay.
- Shared `FactoryChannelMustTest.java`: six compiler/VM/routing and migration behavioral regressions.
- Both adapters' `FactoryPatternItem.java`: delegate output preview and native tooltip to the embedded ordinary AE encoded pattern, with a non-nested native recipe boundary.
- Both adapters' `FactoryRecovery.java`: versioned resource-only machine cargo, segmented generic-resource quantities, pending opaque native recovery records, and accepted-amount accounting during ME reinsertion.
- Both adapters' `FactoryBlock.java`, `FactoryBlockEntity.java`, `FactoryProviderLogic.java`: native removal/placement lifecycle, exactly-once physical buffer ownership, memory-card copy exclusion, separately saved return queue and native pattern/upgrade drops.
- Legacy `mixin/MinecraftShutdownMixin.java` and its common Mixin registration: intercept only `MinecraftServer.stopServer`'s unique native chunk tick call, apply a one-millisecond unload budget and attempt up to 32 native task polls. Normal gameplay, original completion conditions, queued work and final saving remain native. Three retained shutdown failures precede a successful native 3,000-core run with the transformed server method independently observed.
- `tools/runtime-factory-probe/<generation>/.../HugeQuantityAudit.java`: 21 real item/water/FE transfers, signed-long boundaries, missing-stock and saturated-destination continuation, 33 job codecs and 108 binary cell NBT round trips.
- `tools/runtime-factory-probe/<generation>/.../RecoveryAudit.java`: actual world/wrench removal and native item placement, resource conservation above `Long.MAX_VALUE` in separate segments, MUST cancellation, induction resources and 64 maximum-length queued programs.
- `tools/runtime-factory-probe/<generation>/.../ChunkLifecycleAudit.java`: real remote/whole-owner/partial-cargo unload and reload, native ticket-level diagnostics, new block-entity identity, persisted remainders and exact resource accounting. Its 33 chunks lie between x=2404 and x=2916, beyond earlier fixture ticket influence; native FULL inaccessibility alone never counts as completed unloading.
- `tools/runtime-factory-probe/<generation>/.../PatternPreviewAudit.java`, `.../mixin/PatternPreviewInputMixin.java`, `ae2lf_preview_probe.mixins.json`: isolated QA screens, scoped test modifier input, and native render/tooltip comparisons. None belong to production JARs.
- `tools/runtime-factory-probe/verify-preview-pixels.py`: compare regions of original normal/Shift/cleared framebuffer images without modifying source screenshots.
- `tools/runtime-factory-probe/verify-runtime-identity.py`: complete class/resource inventory and byte equality between the frozen production JAR and ModDev's actual main source set.
- `tools/runtime-factory-probe/verify-background.ps1`, `verify-restart.ps1`, `verify-focused-background.ps1`: requested load scale, exactly-once scene coverage, strict independent report/normal-exit gates and version-isolated optional machine fixtures.
- `tools/runtime-ripper-probe/verify-background.ps1`: nine separate hidden native chain gates, exact tested production-version metadata, native CPU/fee evidence and restoration of the incoming mod manifest.
- Legacy Ripper `ShutdownReadiness.java`: read-only native holder/queue readiness snapshots before ticket removal, after ticket removal and after a real flush save. Readiness is useful diagnostics but did not itself repair the retained shutdown loop; the production fix is independently required by the legacy runtime gate.
- `archive/2026-09-12-expanded-background-qa/run-final-matrix.ps1`: generation-specific full/restart/legacy-MEK and nine-chain Ripper sequencing, immutable per-gate logs and immediate failure propagation.
- `archive/2026-09-12-expanded-background-qa/campaign/run-final-ui-matrix.ps1`: fresh final source/helper hash freeze, full3, separate-JVM finalui restart, legacy Mek final3, and nine final7 Ripper chains per generation.
- `archive/2026-09-12-expanded-background-qa/campaign/resume-modern-final-ui-matrix.ps1`: narrowly resume remaining modern gates only after the completed full3 evidence passes the full independent revalidation; preserve the original PowerShell Channel-variable failure and reject changed artifacts or existing future output.
- `archive/2026-09-12-expanded-background-qa/new-id-insertion/verify-final-id-input.py`, `campaign/verify-final-factory.py`, and `collect-final-ripper.py`: exact named-run input/factory/Ripper collectors with no automatic latest-run fallback; final reports retain raw failures and version/feature boundaries.
- `archive/2026-09-12-expanded-background-qa/restore-campaign-mods.ps1`: verifies native clients have exited, rejects unknown files and links, checks original backups and known changed helpers, archives those helpers and restores exact initial file names, bytes and hashes. `final-run-mods-restoration.json` records all ten files.
- The campaign archive also contains initial manifests, current artifact audits, bounded JFR data from the final full3 native processes, payload-limit analysis, independently reviewed screenshots, root-cause notes for failed fixtures, and machine-readable run inventories. `completion.json` binds the final strict reports to the two production JAR hashes.

English name: AE2-LoopFactory (AE2LF).
中文名称：应用能源 2 循环工厂（AE2LF）。

Current release: **[0.1.0](https://github.com/positer/AE2-LoopTech/releases/tag/v0.1.0)**.

## 2026-09-12 complete recipe sets P and O

- `shared/src/main/java/com/example/ae2lightoptimizer/factory/FactorySelector.java`: new reserved operands `P` (every material the invocation allocated) and `O` (every product the recipe declares). A new `RecipeSet` resolver carries them; `validateParameters` rejects them without a recipe, and `membersMayOverlap` stays conservative.
- `versions/neoforge-*/.../factory/FactoryResourceSelector.java` and `FactoryJob.java`: the provider job resolves `P` from its allocated `parameters` and `O` from the decoded recipe outputs, caches both sets per job, and feeds them to every GET, PUT, HAS, exclusion, `must` and native-capability selector. `resourceType` and `matchesKey` are shared so a set lookup compares canonical identity.
- `FactoryCompiler` and `FactoryTags`: `P` and `O` are reserved words; `func P`, `import O` and `name O` are rejected, and `[PO][0-9]*` cannot be a tag or function name.
- Guide trees (both languages, both generations) document the two new operand rows, the complete-set semantics, and the recipe-free error.
- Real in-game fixture `recipe-set6-1.21.1-20260912` / `recipe-set6-26.1.2-20260912`: a real provider pattern with a two-material recipe moved the whole input set in one tick (`ticksToMoveCompleteInputSet=1`, machine contents `[1,1]`), rejected the same code on a recipe-free pattern with `P and O require a recipe-bound pattern`, and returned exactly one product through `while F has O < 1` / `get O` / `put O into source` with no machine residue. Unit gate: `FactoryRecipeSetTest` plus the existing suite, 231 tests on 1.21.1.
- `tools/runtime-factory-probe/*/ComplexFlowAudit.java`: the complex-flow fixture now ends with twelve blocking and twelve parallel dispatch rounds that share one provider, each writing its own ledger row (ticks, primary delta, peak provider jobs, blocking-gate hold ticks, codec restores, duplicate and lost returns) and requiring exact output, exact input consumption and zero provider/CPU/furnace residue at the end.

## 2026-09-12 full retest, soul capability and shutdown repair

- Fresh hidden-window full audits on the current 0.0.5 sources: 1.21.1 `full-final-1.21.1-20260912` 172 rows / 0 failed / 0 visible windows / normal shutdown, 26.1.2 `full-final-26.1.2-20260912` 174 rows / 0 failed / 0 visible windows / normal shutdown. Unit gates: 1.21.1 225 tests, 26.1.2 223 tests, zero failures. Per-item results: `archive/2026-09-12-full-retest/REPORT.md`.
- `versions/neoforge-1.21.1/src/main/java/com/example/ae2lightoptimizer/factory/FactoryNativeTransfers.java`: adds a reflective Industrial Foregoing Souls port (`industrialforegoingsouls::soul`) guarded by mod presence, plus `soulCapabilityPresent()`. Souls stay a NeoForge block capability, so they move machine-to-machine; the provider AE cache still holds AE keys only.
- `tools/runtime-factory-probe/1.21.1/.../ClientBootstrap.java`: the exit path halts the integrated server directly and waits across normal ticks instead of calling `Minecraft.disconnect`, which stopped firing client ticks and hung the 1.21.1 harness after every full audit since the channel build. A ten-minute watchdog records `shutdown-timeout.txt` rather than hanging. All three 1.21.1 shutdowns after the change are normal.
- `tools/runtime-factory-probe/*/CompatibilityAudit.java`: enumerates `AEKeyTypes.getAll()` and samples every type it can construct, samples registered item/fluid tags per loaded mod namespace, and runs a real tag-selector transfer. Unknown key types are reported as unsampled.
- Addon fixture `addon-compat10-1.21.1-20260912` (Ars Nouveau + Ars Énergistique, Industrial Foregoing + Souls, Patchouli, Curios, GeckoLib): FE, `ars_nouveau:source`, items, fluids and 102 mod-tag members all pass the cell, VM, provider subnet cache and main-network return path; a real code round moves 128 souls through the capability system.
- Mana remains blocked upstream: appbot 1.6.0-alpha.3 throws `NullPointerException: capability` in AE2's `RegisterPartCapabilitiesEvent` and aborts the mod load (`addon-compat3-1.21.1-20260912`). The in-game `channel` fixture still reports `missing-owner` on 26.1.2 while unit and editor coverage stay green; both are open items.
- `tools/runtime-factory-probe/verify-background.ps1`: new `-AddonCompat`, `-Channel` and `-ChannelOnly` switches with staged addon dependencies and bounded-shutdown acceptance.

## 2026-09-09 render and pattern-terminal repair

- `versions/neoforge-*/src/main/java/com/example/ae2lightoptimizer/factory/FactoryBlock.java`: terminal orientation now keeps AE2's six-direction property for legacy saves, forces new terminal placements horizontal, and leaves legacy vertical states non-inverted. Provider and cable behavior are unchanged.
- `versions/neoforge-*/src/main/resources/assets/ae2lightoptimizer/models/part/loop_factory_panel_{off,on}.json`: the panel preserves AE2's 100-pixel native mask union as the colored face footprint and overlays the 32-pixel Recipe Ring Solver core on the last rendered layer with alpha 96/160/255.
- `versions/neoforge-*/src/main/resources/assets/ae2lightoptimizer/models/item/loop_factory_pattern_encoding_panel.json`: the item model is exactly AE2's native pattern-terminal `display_base` structure and substitutes only `front_bright` / `front_medium` / `front_dark` with the three core masks. The 26.1.2 descriptor keeps the native five `fluix` tints; custom item-base, empty, and GUI-light overrides are absent.
- `versions/neoforge-*/src/main/java/com/example/ae2lightoptimizer/client/FactoryEditorScreen.java`: consumes the configured inventory key while editing; Escape remains the only close key.
- `versions/neoforge-*/src/main/java/com/example/ae2lightoptimizer/factory/FactoryPanelRecipeMenu.java` plus the custom screen JSON: forces processing mode, removes the crafting/smithing/stonecutting pages from view and places a native 22×22 horizontal `TabButton` at the original crafting tab position.
- `tools/generate_factory_panel_masks.py`: extracts only the Recipe Ring Solver core shape, emits three transparent tint masks, writes the native panel/item models and 26.1.2 item descriptor, validates dimensions/alpha/counts, updates both editable Blockbench projects, and writes `archive/2026-09-09-render-fix/panel-mask-report.json`.
- `tools/blockbench/ae2lf_assets.js`: Blockbench exporter now embeds/exports only the three panel masks and writes the native panel/item models plus the 26.1.2 part and item descriptors.
- `tools/runtime-factory-probe/*/BackgroundAudit.java`: adds a real client `QUICK_MOVE` insertion row for the unmodified AE2 pattern terminal and a legacy `facing=up` block-entity row. `-UiOnly` now excludes the heavy model/stress/native-flow scenes; `-PanelVisualOnly` also captures the panel item model.
- `tools/runtime-factory-probe/*/ClientBootstrap.java`: shutdown now waits across ticks for the integrated server to stop instead of throwing on the first asynchronous disconnect.
- `tools/provision_pcl_instances.ps1`: accepts existing `.bak` backups and compares only active `.jar` files during the managed whitelist check.
- `shared/.../factory/FactoryCompletion.java` and `FactorySyntaxHighlighter.java`: shared Tab / Shift+Tab indentation, indentation-preserving newline, and token classification for the editor. Predictive completion is intentionally absent.

`shared/.../factory/FactorySelector.java` parses a selector into a left-to-right expression tree over operands. `&` merges, `!` subtracts, parentheses regroup, `*` and `?` are wildcards, and `#namespace:path` resolves through a generation-supplied `TagLookup` that reads the item tag registry. The same tree serves GET, PUT, HAS, must quantities and exclusion lists, keeps `Pn`/`On` recipe validation, and is highlighted as operators. Evidence: `archive/2026-09-11-ampersand-union/REPORT.md`.

Both `loop_factory.md` guide trees now document the language as tables: selector operands, logical operators, statements, recipe references, and a separate boolean/comparison operator section in the control-flow chapter. Guide-only real-client runs capture 60 frames per language per generation, and the 26.1.2 runner walks the laid-out document to reject text outside the 404 px viewport (164 paragraphs, 622 `en_us` / 582 `zh_cn` text runs, one mandatory example paragraph).

`FactorySelector.TagLookup` is resolved per key type by `FactoryResourceSelector.RESOURCE_TAGS`, so `#tag` operands follow the item and fluid tag registries and pick up mod/datapack tags live. `FactoryExpression` accepts `has resource in Tag` and a bare `has resource`, `FactoryTags.expression` splits `A&B` machine groups for `get`/`put`/`redstone`/`has`, and `FactoryCompiler` patches `break` to the instruction after the innermost loop. Unit tests: 221 (1.21.1) and 219 (26.1.2).
- `versions/neoforge-*/.../mixin/FactoryEditorHighlightMixin.java`: renders the highlighted editor text inside the native `MultiLineEditBox` text pass; `MultiLineEditBoxAccess` exposes cursor/text-field operations without duplicating the editor.
- `versions/neoforge-*/.../client/FactoryEncoderClient.java` and `FactoryEncoderView`: project every visible machine's tag list to the HUD for through-block labels, with Shift+right-click single removal and Ctrl+Shift+right-click connected same-type removal.

Actual verification is recorded in `archive/2026-09-09-render-fix/REPORT.md`: 98 focused UI/encoder rows per generation, full runs of 172 rows (1.21.1) and 174 rows (26.1.2), unit tests 210/208, syntax highlighting and through-block tag captures, and byte-identical PCL deployment of the two 0.0.5 JARs.

Factory control nodes now set no channel flags and zero idle power. Ownership election preserves an earlier redstone edge, and `FactoryJob`, provider dispatch, induction return and provider upload do not gate on `getMainNode().isActive()`; a cable + terminal network therefore operates without an AE energy source.

`FactoryServer.signal` reads redstone for a terminal across its whole factory grid, so a signal fed into the interface cable admits a round the same way a signal on the terminal body does; other factory hosts keep their previous block-level semantics and provider dispatch is unchanged. `FactoryBlockEntity.editingFactory()` returns the terminal itself, so saving code binds the pattern without depending on the ownership election. Evidence: `archive/2026-09-11-minimal-redstone/REPORT.md`.

A player-world investigation (`archive/2026-09-11-minimal-redstone/USER-WORLD-FINDING.md`) proved the terminal button path works and isolated the remaining "nothing happens" case to selectors: `minecraft:item` is a registry ID that matches nothing, while `minecraft::item` is the item resource type. Both language guides now list that check under troubleshooting.

## Goal and status

Provide a clean, dual-generation workspace for `AE2-LoopFactory`, an AE2 addon whose universal Loop Storage cells share capacity across every dynamically registered AE2 key type and whose network blocks solve crafting cycles, accelerate eligible global crafting calculations and execute validated crafting chains. The workspace is isolated from ImmortalStorage and hard-separates incompatible Minecraft generations.

The canonical upstream is the standalone GitHub repository `https://github.com/positer/AE2-LoopTech`. Its Git root, history, branches, tags, and remote are independent from ImmortalStorage; no repository nesting, subtree, submodule, or shared worktree is used.

Release 0.0.4 adds the Crafting Ripper and Loop Card in both maintained generations. The complete stationary and portable storage families, dynamic storage-key compatibility, recipes and existing solver services are retained. Minecraft 1.20.1 is intentionally not maintained.

Optional compatibility data is additive: a NeoForge `mod_loaded(create)` conditional Create Milling recipe and a `mod_loaded(mekanism)` conditional Mekanism Crushing recipe both use the common `c:gems/loop_crystal` item tag. Each is ignored independently when its platform is absent; neither external mod is a dependency or class reference.

Loop Storage Cells have only AE2 as a mod prerequisite. Version adapters enumerate `AEKeyTypes.getAll()` and use each key type's native `getAmountPerByte()`; optional storage addons are therefore compatibility inputs, never compile-time or metadata dependencies.

## Runtime flow

### Crafting Ripper and Loop Card

1. `CraftingRipperBlockEntity` reuses AE2's provider host contract and exposes a channel-requiring managed grid node with 5 AE/t drain.
2. `CraftingRipperLogic` 使用稀疏动态 `RipperPatternInventory`，末尾保留完整空行并兼容原 `patterns` 存档。循环卡不限制编辑；完整目标产物键匹配的手动样板独占该产物的配方选择，其他产物继续使用自动目录。
3. `CraftingRipperMenu` and `CraftingRipperScreen` subclass the pinned AE2 provider implementations. 界面尺寸为 194×210，使用 AE2 原生滚动条显示四行窗口，实际库存按需扩容；保留原生背包与升级控制面板。 Native return slots are disabled on both menu sides and hidden from the screen. 原生升级槽可安装一张循环卡，插卡后样板槽仍可正常编辑。
4. `CraftingRipperPatterns` validates real recipe identity, selected input matching, assembled results and remainders. Automatic mode enumerates encodable concrete recipes; dynamic recipes without an enumerable representative are not advertised as fabricated static outputs.
   `CraftingRipperCatalog` resolves real recipe inputs, native display/placement data and observed network component keys, with per-recipe coverage diagnostics. The server recipe manager and reload events control namespace-independent recipe additions, replacements, removals and tag changes. `CatalogCraftingPattern` preserves and validates all nine component candidate lists in the pinned 26.1.2 adapter; `CatalogSmithingPattern` provides a validated persistent definition for genuinely absent optional smithing slots.
5. `CraftingRipperExecutor` preflights the entire selected CPU job before initial stock extraction, then validates again against private CPU stock before its single 50 AE commit. `InstantCraftingBatch` performs checked, compressed resource transitions; ring schedules and seed reserves retain their existing ownership.
6. Completed products remain in the CPU for delivery and native finalization. Requester backpressure must never repeat material consumption or the 50 AE charge; reload/cancellation must preserve stock and completion state.
   `RipperNativeCrafting` handles map expansion and AE2 quartz-cutting recipes requiring native random durability handling one operation per tick. Its CPU-job-local state persists real-output identity credits, remaining operations and the single 50 AE payment for the committed job. It never changes global key equality or writes a planned placeholder as a physical result.
   `RipperMapSerialization` preserves vanilla's network-only map postprocessing marker beside normal native codecs for task definitions, final targets and private identity credits. Logical output credits can satisfy only the exact declared subsequent input, preventing fuzzy matching from consuming already completed maps. Quartz-cutting tool classification examines selected component keys before reading random remainders.
7. Portable `inventoryTick` invokes `PortableLoopEnergy` to convert stored FE into AE charge only with a Loop Card, using AE2's conversion and native charge limits.
8. `PortableLoopEnergy` registers version-local item energy capabilities: 1.21.1 uses the saturating legacy integer API, 26.1.2 uses transactional transfers and native long amount queries. Stored FE is available as a capacitor only while both FE and AE charge are positive.
9. Portable inventory operations compare the current `STORAGE_CELL_INV` component to their cached snapshot and refresh after external FE changes, preventing stale terminal contents from restoring consumed energy.

### Crafting takeover

1. Mod initialization forces AE2's `CraftingCalculation` target to load so required Mixin injections are validated immediately.
2. `CraftingCalculationMixin` intercepts the network-wide `runCraftAttempt` entry.
3. `Ae2GlobalCraftingOptimizer` queries AE2's active-machine index for the two service block entities.
4. `CraftingTakeoverPolicy` exits before graph discovery when no service is online.
5. The version adapter collects every reachable producer without fixed resource, node, or edge admission limits; the shared planner condenses SCCs and classifies the plan.
6. The policy accepts acyclic plans only for an active optimizer interface and cyclic plans only for an active ring terminal.
7. Accepted plans write compressed stock, missing, emitted, and pattern-count entries into AE2's native child simulation state.
8. The returned AE2 plan carries an owner-tagged compressed schedule: cyclic schedules belong to the ring terminal and acyclic schedules belong to the optimizer interface.
9. At CPU submission the schedule becomes a persistent execution cursor. AE2 dispatch sees only the current batch, and the cursor advances by the exact successful push count.
10. A ring-owned job routes matching final output into its crafting CPU inventory until its schedule is complete, locking seed/carrier stock away from other network jobs.
11. Completion releases only the amount above the persisted final-output seed reserve, including backlog left before a non-power-of-two final batch, and finishes only after all dispatched outputs return.
12. Returned net output reduces AE2's outstanding request even when a standalone terminal job has no requester and `CraftingLink.insert` routes zero directly; unrouted output and the retained seed remain in CPU inventory until native `finishJob` returns them to network storage.
13. Optimizer-owned and unmarked jobs never enter the cyclic output branch; parallel CPU jobs keep independent owner, schedule, cursor, and reserve state.
14. Plans without an attached schedule retain AE2's original task-map execution unchanged.

The no-service gate precedes pattern traversal and stock access. The graph-ownership gate precedes simulation-mode mutation, child state creation, extraction, missing/emitted writes, pattern counts, and callback cancellation.

### Loop Storage

1. Each version registers one housing, ten immutable supplied cores, ten finite cells, and one infinite cell. Common setup adds one `LoopStorageCellHandler` to AE2; a `Dist.CLIENT` entry point registers the eleven native drive models without loading client classes on a dedicated server.
2. When AE2 opens a cell, the handler constructs a version-local `LoopStorageCellInventory` over `AEComponents.STORAGE_CELL_INV`. Stored entries remain AE2 `GenericStack` values, so the item carries its inventory through normal AE2 component persistence.
3. Insertions accept an `AEKey` only when its type is currently present in `AEKeyTypes.getAll()` and reports a positive native `getAmountPerByte()`. No Botania, Ars Nouveau, FE, Soul Energy, or other optional-addon class is imported or declared as a dependency.
4. The adapter passes each key, key-type token, amount, and native amount-per-byte value into the loader-independent `LoopStorageAccounting` model. Accounting groups entries by key type and accumulates quotient/remainder pairs before rounding, so several partial entries share their key type's trailing byte without overflow or per-entry overcounting.
5. Every distinct `AEKey` consumes one type slot only on k tiers. The 1k through 256k tiers retain their AE2-equivalent byte capacities, per-type overheads, and 63-type limit. Each 1M through 256M tier keeps its original single-type ceiling as metadata and exposes one shared aggregate budget exactly 63 times that ceiling, with zero per-type overhead and no type counter. The infinite tier uses the same aggregate model but removes both limits explicitly instead of multiplying into `long` overflow.
6. Finite insertion uses a monotonic binary search for the largest amount whose recomputed grouped usage fits. Non-empty nested storage cells are rejected, simulated operations do not persist, and mutating operations notify the AE2 save provider or persist directly when no host exists.
7. AE2 cell state is derived from both remaining capacity and the ability to add a new type: k tiers may report `TYPES_FULL`, while M and infinite tiers report only aggregate empty/not-empty/full state and omit separate type statistics. Both adapters read idle drain from the single shared `LoopStorageTier.idleDrain()` table.
8. `PortableLoopStorageCellItem` subclasses AE2's `AbstractPortableCell`, so AE2 owns terminal opening, battery persistence, four upgrade slots, energy-card multiplication, charging, idle power, and powered insert/extract. Both adapters register the AE2 portable card set (fuzzy, inverter, equal distribution, void, energy card x2) for every portable tier through `Upgrades.add`, and the loop inventory applies partition filtering, inverter mode, void overflow, equal distribution, and the energy-card charge multiplier. The item implements only the shared tier provider; the same universal handler and inventory back both stationary and portable forms.
9. Creative registration emits an empty and a fully charged stack for every portable tier. Ten finite tiers have both requested shapeless construction routes; infinite has only the stationary-cell route because no infinite core is registered. Eleven `ae2:storage_cell_disassembly` declarations activate AE2's empty-cell disassembly and remaining-power return path.
10. The 1.21.1 client adapter makes AE2 portable-cell RGB tint results explicitly opaque; this preserves the supplied/generated pixel layers under NeoForge's ARGB item-color contract.
11. Both adapters persist every successful mount/content change back into the item-stack `STORAGE_CELL_INV` component before notifying the cell host, so drives rebuilding a cell inventory from that component always read the live amount.
8. `isPreferredStorageFor` performs a one-unit simulated insertion against the current cell. A full or incompatible cell declines while the next compatible cell with capacity accepts, preserving same-key spillover for AE2 and key-type-aware addon insertion paths.
9. The infinite-cell recipe remains data-driven: an `ae2:transform` with the `explosion` circumstance consumes exactly 64 256M cores and one housing. No custom explosion event handler or optional mod runtime is involved.

## Root structure

- `README.md`: public project description, capability boundaries, version matrix, scale evidence, and build entry points.
- `CHANGELOG.md`: user-facing release history and compatibility notes; automated contracts prohibit all date and time information.
- `OVERVIEW.md`: architecture, ownership, and maintained file-tree guide.
- `taste.md`: persistent implementation, performance, integration, and design conventions.
- `AGENTS.md`: session protocol and isolation rules.
- `versions.json`: machine-readable supported-version manifest.
- `build-1.21.1.ps1`, `build-26.1.2.ps1`: isolated build launchers with separate Gradle homes.
- `tools/provision_pcl_instances.ps1`: non-destructive, whitelist-only managed-file refresh for two independent PCL test instances, with save manifests checked before and after deployment.
- `tools/test_pcl_provision_preserves_runtime_state.ps1`: temporary-instance regression proving saves, configs, screenshots, resource packs, logs, and options survive deployment byte-for-byte.
- `tools/runtime-ripper-probe/`: separate, test-only real-client acceptance harness; none of its classes or metadata enter production JARs.
  - `launch-pcl-probe.ps1`: launches the matching installed PCL client with a fixed offline test identity and a new uniquely named test world, recording installed hashes and launch arguments.
  - `install-built-probe.ps1`: backs up both installed addon JARs and verifies the replacement production/helper hashes.
  - `probe.init.gradle`: compiles and packages helper sources outside the production source sets.
  - `1.21.1/` and `26.1.2/`: independent helper adapters. `RuntimeRipperProbe` builds a real ME network and submits native crafting jobs; `Core256MFixture` checks the exact 3000-core recipe and stock balance; `ClientBootstrap` creates the new world and captures the native framebuffer; `ProbeState` coordinates screenshots. `PlannerDiagnostic` and observer mixins record the actual planner request/result, bridge decision, native CPU tick and executor call without changing them. Each adapter's resources register only the helper mod and observers.
    - `ExactComponentFixture`: two real 3000-item orders, missing precise input rejection, nested NBT values beyond double precision, and full component/material equality in manual and automatic modes.
    - `PackRecipeReloadFixture`: actual server data-pack reload, recipe addition/replacement/removal, changed tags and typed component predicates; validates the provider's naturally refreshed published patterns.
    - `NativeCatalogFixture`, `NativeContinuationAssertions`: three real map expansions, strict private-state round-trip and native CPU binary save/read after the first commit, followed by resumed completion with one total fee.
    - `ToolComponentFixture`, `ToolRemainderObserver`: ordinary versus actual Unbreaking tools, native remainder callback observations and exact returned-tool balances without replacing the random generator.
    - `CatalogAuditFixture`, `CatalogPatternPersistenceFixture` and `OptionalSmithingFixture`: live recipe witnesses, actual published candidates, card lifecycle and adapter-specific encoded pattern persistence and optional smithing slots.
  - `ReplayPlannerCapture.java`: replays the captured real recipe graph with only the supercomputing service enabled and checks the exact materials for an acyclic order; this checks planning, not native CPU execution.
  - `README.md`: reproducible launch commands, fixture boundaries, energy measurement and acceptance criteria.
- `tools/generate_loop_storage_assets.ps1`, `tools/StrictPngRecolor.java`: hash-locked core copying, exact LUT recoloring, native AE2 drive-model copying, and cross-generation item/model generation.
- `tools/generate_loop_storage_recipes.ps1`: deterministic generation of 53 acquisition recipes plus eleven AE2 portable disassembly declarations per adapter.
- `.gitignore`: local Gradle, generated build/run, IDE, and inspection exclusions.
- `archive/`: dated decisions, implementation records, and validation evidence.

## Shared algorithms

`shared/src/main/java/com/example/ae2lightoptimizer/solver/` owns loader-independent cycle solving:

- `RecipeRingSolver`: closed-form single-recipe solver plus relevance-filtered, dominance-pruned bounded search for nested rings.
- `RingRecipe`: validated integer input/output transition.
- `RingSolveRequest`, `RingSolveBudget`: target, stock, recipes, and explicit test/search limits.
- `RecipeApplication`: run-length-compressed application step.
- `RingSolveStatus`, `RingSolveResult`: solved, no-growth, and budget-exhausted results with metrics.

`shared/src/main/java/com/example/ae2lightoptimizer/crafting/` owns compressed global planning:

- `CraftingTakeoverPolicy`: authoritative two-service by two-graph-kind ownership matrix.
- `GlobalCraftingPlanner`: reverse relevance traversal, Tarjan SCC detection, checked integer balance solving, stock-aware multi-producer allocation, and compressed executable scheduling.
- `GlobalPattern`, `GlobalPlanRequest`, `GlobalPlanningBudget`: loader-free reachable graph and planning input.
- `GlobalCraftingPlan`, `GlobalPlanStatus`, `PatternBatch`: compressed counts, executable schedule, extraction/emission/missing maps, reserve data, and work metrics.
- `GlobalGraphScaleEnvelope`, `GlobalGraphScaleEstimator`, `GlobalGraphScaleAssessment`: allocation-free physical-cost diagnostics; they never gate live takeover.
- `SinglePatternBatchPlanner`, `SinglePatternBatchPlan`, `BatchOptimizationMode`: checked constant-size plans for large single-pattern work.
- `CompressedBatchCursor`: constant-state dispatch progress over `long` batch sizes, including exact save/load restoration.
- `RingOutputLock`: constant-state decision for withholding cyclic final output until dispatch completion and releasing only net growth above the seed reserve.
- `RingCompletionGate`: completes a ring job only after schedule completion, zero remaining request, and zero in-flight final output; unrelated waiting keys cannot hold the CPU open.
- `RingMaterialReservePolicy`, `RingMaterialReservePlan`: checked 16-cycle execution-seed metadata; global planning charges current-order external inputs without subtracting that metadata.

`shared/src/main/java/com/example/ae2lightoptimizer/storage/` owns loader-independent universal-cell contracts:

- `LoopStorageTier`: stable tier IDs, finite byte capacities, k-tier per-type overhead and limits, explicit infinity, and the shared idle-drain table.
- `LoopStorageKeyUsage`: one version-adapter entry containing opaque key and key-type tokens plus checked amount and native amount-per-byte data.
- `LoopStorageAccounting`: checked per-key-type quotient/remainder accumulation, byte/type fitting, and exact `NOT_EMPTY`/`TYPES_FULL` boundary predicates.
- `LoopStorageUsage`: validated aggregate type, content-byte, overhead-byte, total-byte, and partial-tail state.

`shared/src/test/` contains:

- `CraftingTakeoverPolicyTest`: all eight service-state and graph-kind combinations.
- `GlobalCraftingPlannerTest`: DAG, producer-route, peta-material, productive/dead SCC, and tera irreducible-cycle stress cases.
- `GlobalGraphScaleEstimatorTest`: T-distinct/P-quantity physical-envelope diagnostics.
- `SinglePatternBatchPlannerTest`, `RingMaterialReservePolicyTest`, `RecipeRingSolverTest`: batch, reserve, and standalone solver contracts.
- `storage/LoopStorageTierTest`, `LoopStorageKeyUsageTest`, `LoopStorageAccountingTest`: tier metadata, invalid input, overflow, mixed-key-type conversion, shared-tail, type-limit, status-boundary, and idle-drain contracts.
- `storage/LoopStorageAssetContractTest`: ten core SHA-256 locks, exact per-pixel LUT recolor comparisons, dimensions/alpha/geometry preservation, and byte-identical AE2 drive models.

## Version projects

`versions/neoforge-1.21.1/` targets Minecraft 1.21.1, NeoForge 21.1.235, AE2 19.2.17, and Java 21. `versions/neoforge-26.1.2/` targets Minecraft 26.1.2, NeoForge 26.1.2.94, AE2 26.1.10-beta, and Java 25.

Each standalone project owns:

- Gradle wrapper, `settings.gradle`, `build.gradle`, and `gradle.properties`: pinned version-local build configuration.
- `Ae2LightOptimizer.java`: NeoForge entry point, registrations, fail-fast AE2 target loading, and common-side storage-cell handler installation.
- `block/ModBlocks.java`, `ModBlockEntities.java`: block and block-entity registration.
- `block/RecipeRingSolverTerminalBlock.java` and `...BlockEntity.java`: 2 AE/t channel-required cyclic service, persistence, and active-state synchronization.
- `block/SupercomputingCraftingOptimizerInterfaceBlock.java` and `...BlockEntity.java`: 8 AE/t channel-required acyclic service, persistence, and active-state synchronization.
- `block/CraftingRipperBlock.java`, `CraftingRipperBlockEntity.java`, `CraftingRipperLogic.java`: network machine, provider host, card/pattern persistence and recipe advertisement.
- `menu/CraftingRipperMenu.java`, `client/CraftingRipperScreen.java`: 四行可滚动原生供应器界面与带确认的服务端窗口同步。
- `integration/CraftingRipperPatterns.java`, `CraftingRipperExecutor.java`: recipe catalogue, live legality checks and private whole-chain CPU replay/commit.
- `integration/CraftingRipperCatalog.java`: native recipe witnesses, component candidates, namespace-independent automatic discovery and coverage diagnostics.
- `integration/CatalogCraftingPattern.java`, `CatalogSmithingPattern.java` (26.1.2): validated persistent catalog definitions for all nine component choice lists and empty optional smithing slots.
- `integration/RipperNativeCrafting.java`, `RipperMapSerialization.java`: original-CPU native continuation, physical output identities, one-time energy payment, strict logical-credit inputs and validated transient map-marker persistence.
- `storage/PortableLoopEnergy.java`: generation-specific FE capability and stored-FE-to-AE charging; the portable inventory refresh boundary remains in `LoopStorageCellInventory`.
- `mixin/CraftingTaskProgressAccessor.java`: required access to AE2 task counters for exact whole-chain completion and progress accounting.
- `assets/ae2/screens/ae2lightoptimizer_crafting_ripper.json`: 原生 ScreenStyle 布局，提供 36 个窗口槽与右侧滚动条。
- `item/ModItems.java`: service-block items, Loop Crystal materials, housing, ten cores, eleven cell items, and creative-tab placement without menus.
- `storage/LoopStorageCellItem.java`, `LoopStorageCellHandler.java`, `LoopStorageCellInventory.java`: version-native item tooltip, AE2 handler registration, dynamic-key inventory, persistence, nested-cell guard, and shared-capacity enforcement.
- `client/Ae2LightOptimizerClient.java`: `Dist.CLIENT`-isolated registration of eleven drive models; 1.21.1 also binds AE2 cell-state tinting and explicitly registers opaque fluix variants for the factory panel PartItem, while 26.1.2 uses its native item descriptor tint.
- `client/jei/InfiniteLoopStorageJeiPlugin.java` (26.1.2): optional JEI presentation adapter that replaces only the infinite transform's expanded 65-slot display with a 64-count core stack, one housing, and one output while leaving AE2's real explosion recipe unchanged. AE2 19.2.17 has no corresponding JEI transform category.
- `integration/Ae2GlobalCraftingOptimizer.java`: reachable AE2 pattern conversion, substitute selection, byproduct/container modeling, inventory/emitter snapshots, policy gating, and native plan construction.
- `integration/CraftingExecutionSchedule`, `ScheduledCraftingPlan`, `ScheduledCraftingJob`, and version-local codec: owner-tagged ordered batches, persisted final-output reserve, and generation-specific persistence.
- `mixin/CraftingCalculationMixin.java`: required global interception, delayed handled-path simulation state, and handled-only cancellation.
- `mixin/CraftingPlanMixin`, `ExecutingCraftingJobMixin`, `ExecutingCraftingJobPersistenceMixin`, `CraftingCpuLogicMixin`, and `ElapsedTimeTrackerAccessor`: schedule transport, per-job cursor state, save/load, current-batch dispatch, cyclic output locking/release, native progress accounting, and successful-push advancement.
- `resources/ae2lightoptimizer.mixins.json`, `META-INF/neoforge.mods.toml`: Mixin declaration and loader metadata.
- `src/test/.../RecipeRingSolverTerminalContractTest.java`: ring block, reserve service, and cyclic ownership contracts.
- `src/test/.../SupercomputingOptimizerContractTest.java`: optimizer, Mixin, zero-side-effect ordering, graph planner, resource, and registration contracts.
- `src/test/.../GuideMeDocumentationContractTest.java`: bilingual mirror, item indexing, AE2 navigation, previews, cross-links, and no-standalone-guide contracts.
- `src/test/.../storage/LoopStorageCellContractTest.java`: registrations, handler/model wiring, dynamic key discovery, idle drain, recipes, metadata dependency boundaries, languages, and resource packaging.
- `src/test/.../storage/LoopStorageCellInventoryTest.java` (1.21.1): direct item/fluid shared-capacity, insert/extract, simulation, type-limit, status, persistence, and nested-cell inventory behavior against the pinned AE2 API.

The 1.21.1 adapter uses `CompoundTag` plus `HolderLookup.Provider`. The 26.1.2 adapter uses `ValueInput`/`ValueOutput`, ID-aware registration helpers, the `clientData` run type, and generation-specific client item descriptors. Minecraft/NeoForge/AE2 API source is never placed in `shared/`.

## Resources

Each version contains block states keyed by `connected=false/true`, offline and connected block models, item models, bilingual names, self-drop loot, a pickaxe tag, and distinct opaque 16x16 PNG texture pairs for:

- `recipe_ring_solver_terminal`
- `supercomputing_crafting_optimizer_interface`
- `crafting_ripper`

两代 NeoForge 的 `META-INF/neoforge.mods.toml` 均用 `logoFile` 指向包根目录的 `ae2lightoptimizer.png`。64×64 简介图取自 `assets/ae2lpt/textures/item/loop_crystal.png` 的第 4 帧，逐像素放大 3 倍，居中置于青色方框内，图标不含文字。

Each version contains 76 recipe JSON files: three machine recipes, the Loop Card recipe, eight Loop Crystal recipes, and 64 Loop Storage recipes/declarations. The Loop Storage set contains the original 32 stationary recipes, two shapeless portable recipes for each of ten finite tiers, one cell-based infinite portable recipe, and eleven native disassembly declarations. The infinite portable tier intentionally has no housing-plus-core recipe because no infinite core exists. The 1.21.1 adapter uses object-form ingredients and `ae2:chest`, while 26.1.2 uses string-form ingredients and `ae2:me_chest`; structured tests lock both layouts and ingredient IDs.

Each version carries 36 Loop Storage texture files and 33 item models: the original ten byte-identical user cores, housing and stationary cells, plus three portable housing palettes and eleven portable side layers. Finite portable side layers are copied byte-for-byte from the matching native AE2 tier; portable housings use the approved k/M/infinite shell LUTs, and only the infinite side uses the approved light-purple core LUT. Native portable LED and screen layers remain external AE2 references. Dimensions, alpha, silhouette, coordinates, and unmapped pixels are unchanged. Eleven stationary drive models remain byte-identical native AE2 models. Minecraft 26.1.2 additionally carries 33 generation-native `assets/.../items/` descriptors.

The two solver service blocks remain UI-free. The Crafting Ripper subclasses the pinned AE2 provider menu/screen and extends its layout to four pattern rows. Each adapter contributes the same GuideME tree to AE2's existing guide:

The optimizer face is an opaque 16x16 hash-grid core with identical offline/connected geometry. Connected rails and intersections use cyan-white illumination with eight amber endpoints; the offline state uses the same pixels in a dim palette. The generator enforces exact 90-degree rotational invariance. Ring-terminal textures remain unchanged.

```text
assets/ae2lightoptimizer/ae2guide/
|-- items-blocks-machines/
|   |-- recipe_ring_solver_terminal.md
|   |-- supercomputing_crafting_optimizer_interface.md
|   `-- loop_storage_cells.md
`-- _zh_cn/items-blocks-machines/
    |-- recipe_ring_solver_terminal.md
    |-- supercomputing_crafting_optimizer_interface.md
    `-- loop_storage_cells.md
```

English pages are canonical and Chinese pages mirror the same path under `_zh_cn`. `item_ids` enables AE2's native hold-`G` link. No standalone guide registration exists.

## Tools and generated state

- `tools/audit_runtime_resources.py`: resolves addon model textures against both the local resource tree and the pinned AE2 JAR, avoiding false missing-texture reports for intentional dependency references.
- `tools/verify_crafting_ripper_runtime.ps1`: isolated full builds and data-runtime startup, followed by freshness-checked transformed-bytecode validation for chain preflight, execution, paid persistence and native provider locks.
- `tools/generate_crafting_ripper_resources.py`: generation-native machine and advanced-card recipes, models, blockstates, tags and names.
- `tools/generate_crafting_ripper_textures.ps1`: native machine-frame extension with online/offline nine-cell cores and acceleration-card shell preservation.
- `shared/src/main/.../crafting/InstantCraftingBatch.java`: API-free checked batch execution and maximum legal compressed repetition count.
- `shared/src/main/.../storage/PortableEnergyMath.java`: API-free immutable FE debit and conversion arithmetic used by both adapters.
- `shared/src/test/.../crafting/CraftingRipperResourceTest.java`: exact shaped/shapeless inputs, native-card shell/alpha preservation and two-state grid geometry.

- `tools/generate_block_textures.ps1` 生成两类机器的离线和联网材质，并校验优化器的四向旋转对称性。加 `-IconOnly` 时只从两版各自的循环水晶原图组装模组图标。
- `tools/generate_loop_storage_assets.ps1`: verifies the ten supplied core hashes, copies those PNG bytes unchanged into both adapters, performs only the requested strict RGB LUT substitutions against pinned AE2 cell PNGs, writes item resources, and copies the matching native AE2 drive models unchanged.
- `tools/StrictPngRecolor.java`: decodes a source PNG from the pinned AE2 JAR, preserves alpha and coordinates, applies only an explicit source-RGB-to-target-RGB table, and rejects any required opaque source color that lacks a mapping.
- `tools/generate_loop_storage_recipes.ps1`: emits each generation's native ingredient shape, 53 acquisition recipes, eleven portable disassembly declarations, and the data-driven 64-core explosion transform.
- `tools/verify_global_takeover.ps1`: starts both real data environments, disassembles five transformed AE2 classes, and proves calculation, compressed dispatch, cyclic output locking, and elapsed-time takeover.
- `tools/provision_pcl_instances.ps1`: stages local launch metadata safely and refreshes only version metadata plus the exact AE2/GuideME/JEI/addon whitelist. Existing instance directories and unmanaged runtime state are never removed; save files are hash-guarded before and after refresh.
- `tools/test_pcl_provision_preserves_runtime_state.ps1`: creates two disposable fixtures under a strictly named system-temp directory and verifies representative runtime files retain path, size, timestamp, and SHA-256 after a managed refresh.
- `.gradle-user-home/<version>/`: ignored version-specific Gradle dependencies and daemons.
- `versions/*/build/`: compiled classes, reports, and JARs.
- `versions/*/run/`: NeoForge runtime state.
- `versions/*/src/generated/`: data-generator output when present.

Generated directories are local build state, not source ownership boundaries.

## PCL instance isolation

The optional PCL tool targets two addon-only instances when explicitly invoked:

- `<PCL_ROOT>\.minecraft\versions\AE2-lightoptimizer-1.21.1`
- `<PCL_ROOT>\.minecraft\versions\AE2-lightoptimizer-26.1.2`

Its contract requires `VersionArgumentIndieV2:True`, exactly six managed mod JARs (AE2, GuideME, JEI, AE2LF, Applied Flux, and Glodium), no ImmortalStorage artifact, no filesystem link, and no copied mutable directories. Applied Flux and Glodium exist only in the test-instance whitelist to verify third-party FE key discovery; they are not release dependencies. PCL creates future instance state under the matching target directory. Existing ImmortalStorage PCL instances remain separate and unchanged. Both instances now contain the matching 0.0.4 release artifact. After twelve passing runtime scenarios, the final installation audit removed the two temporary helpers and verified all 335 original non-production files unchanged.

## Isolation contract

Neither version references the ImmortalStorage workspace, packages, artifacts, generated sources, caches, or run directories. No compiled class is shared between generations. Only API-free source under `shared/` is compiled into both builds; compatibility work is duplicated explicitly in each adapter.

## Current 0.0.4 verification

Release 0.0.4 validation: both complete `build`; 1.21.1 passes 138 tests and 26.1.2 passes 136, with zero failures/errors/skips. Final JARs contain 116 and 122 AE2LF classes respectively and 76 recipes each, with no nested JAR, unrelated mod class or runtime-probe class. Both real installed PCL clients have been launched in new, isolated test worlds. A full automatic-catalog order for 3,000 256M cores passes with both the supercomputing interface and ring terminal online: 13 recipes, 188,681,000 applications, 38 compressed batches, exactly 769,888,153 required CPU bytes, one native CPU tick, one executor call and 50 AE total surcharge. Exact materials, preserved crystal seed, zero intermediate stock and empty reusable CPU all pass. The native UI shows four pattern rows and a single upgrade slot, with no return slots; optional JEI navigation uses the full sidebar bounds.

The real catalog is also captured and replayed with the ring terminal offline to verify acyclic supercomputing ownership and exact materials independently. This replay does not submit a native CPU job. Requester backpressure and third-party portable equipment are outside the gameplay fixture. The 1.21.1 client intermittently stalled in native chunk-unload futures after a completed pre-save; its thread dump and verified test-process stop are retained. The 26.1.2 acceptance saved and exited normally. The preceding acceptance campaign's reports and failed-first-attempt evidence remain under `archive/2026-09-06-runtime-ripper-acceptance/`; final release-artifact evidence is in the catalog campaign below.

The subsequent catalog and precise-component acceptance is archived under `archive/2026-09-06-loop-card-catalog/`. Both installed clients pass manual and Loop Card orders of 3000 exact book copies, rejecting wrong deep/partial custom data before material mutation; each completed order uses one native CPU call/tick and 50 AE. Both pass three real recipe/tag data-pack reloads, and ordinary versus actual Unbreaking tool execution with observed native remainder callbacks and exact inventory. Native map continuations produce three distinct scale-1 maps after a strict complete CPU binary write/read following the first operation, retaining one total 50 AE fee. This persistence test keeps the world live. Artifact and original-file auditing confirms 116/122 production classes, 76 recipes each and all 335 original non-production PCL files unchanged; temporary helpers are outside both the production JARs and the original-file baseline.

All twelve final-hash runtime scenarios pass, including the final 3000-core and finite-catalog replays. The completed final installation audit removed exactly the two temporary helper JARs after every accepted client saved and exited. Each instance now contains six production/dependency JARs with installed/build hashes equal, and the same 335 original non-production files unchanged. Test worlds and both failed early-window catalog launch attempts remain archived; the successful 1.21.1 final directory is `catalog-verified-19-retry2`.

See the [build isolation audit](archive/2026-09-06-loop-card-catalog/precise-final-build-audit.md), [completed installation audit](archive/2026-09-06-loop-card-catalog/final-install-audit.md) and [runtime acceptance summary](archive/2026-09-06-loop-card-catalog/SUMMARY.md) for artifact hashes, individual scenarios and verification boundaries.

## Historical 0.0.3 verification baseline

The following measurements are the independent 0.0.3 release snapshot. Its test counts, artifact hashes and installation statements describe that older release; the current 0.0.4 results and installed state are recorded above.

- NeoForge 1.21.1 passes 102 tests and NeoForge 26.1.2 passes 101 tests, with zero failures, errors, or skips.
- Both real AE2/GuideME/Mixin data environments start successfully.
- Calculation, plan, executing-job, CPU-logic, and elapsed-time classes pass transformed-bytecode takeover verification in both generations.
- Each adapter packages exactly 64 Loop Storage recipe JSON files and 74 AE2LF recipe JSON files in total, two localized Loop Storage GuideME pages, 33 Loop Storage items, 36 Loop Storage textures, 33 item models, and eleven native drive models.
- The ten core textures in each adapter match the user-supplied SHA-256 values byte-for-byte. Every finite/infinite cell recolor passes exact pixel comparison, and every drive model matches the pinned AE2 source bytes.
- Both packaged `neoforge.mods.toml` files decode as strict UTF-8, report version 0.0.3, and declare no optional storage addon as a dependency. Both Gradle adapters set `processResources.filteringCharset` to UTF-8 and expand only `META-INF/neoforge.mods.toml`; JSON, GuideME Markdown, PNG, and all other resources remain unfiltered.
- Final release JAR SHA-256: 1.21.1 `8DC0C2854ADCE448B34BB99F77F3B30FB666F5876896C3DBCADE3BD94C531A8A`; 26.1.2 `6A9FC6A0A58F1B34DB3A3E54932DC4582F32F39049E5A814F88AAB4852061A93`.
- At the 0.0.3 deployment, both PCL test instances contained exactly the expected six JARs with the matching 0.0.3 hash, no stale 0.0.2 addon, no filesystem reparse point, and independent mode enabled. The deployment preservation regression and the real-instance save-manifest checks passed.
- The 1,000-template execution model delivers exactly 1,000 net templates and returns one locked seed; a 500-round three-node SCC delivers the same net growth without skipping an unavailable node.
- Parallel ring and optimizer jobs retain separate cursor state, and optimizer-owned final outputs bypass the ring-only recycling branch.
- The two global adapters are byte-identical; the two Mixin sources are byte-identical.
- Both JARs contain `CraftingTakeoverPolicy`, `Ae2GlobalCraftingOptimizer`, and `CraftingCalculationMixin`.
- Peta SCC stress represents `1.5 x 10^15` applications in 94 balance iterations and 96 compressed batches.
- P-total-material stress covers 64 component types and 128 producer routes.
- T-distinct diagnostics report the unavoidable `Omega(V + E)` traversal and minimum reference cost without imposing a live threshold.

This historical baseline did not include persistent in-game network submission or visual hold-`G` acceptance. Current network-submission evidence is listed in the 0.0.4 section; it does not extend to untested GuideME interactions.

## Branding update — 2026-09-08

Public name: AE2-LoopFactory; abbreviation: AE2LF; repository: https://github.com/positer/AE2-LoopFactory. Both version adapters update mod display metadata, creative-tab translations and GuideME references. Internal IDs, package paths, artifact names and existing PCL instance paths remain stable. No project directories were moved. Historical release tags and assets remain intact.

## 0.0.5 development structure

- docs/loop-factory-0.0.5-design.md: user requirements, completed interaction decisions, bufferless routing correction, selectors, recipe parameters and SFM compatibility requirements.
- shared/src/main/java/com/example/ae2lightoptimizer/factory/: native compiler, durable VM, exact Boolean expressions, A!(B,C)/Pn selectors, source-declaration budgets, tag reconciliation, Unicode chunking and supported SFM scheduling/compiler.
- shared/src/test/java/com/example/ae2lightoptimizer/factory/: semantic compiler, continuation, source routing, selector, tag and SFM parser regressions.
- Each version's factory package: component-backed native pattern wrapper, AE network/subnet hosts, provider job persistence, direct resource routing and editor menu foundations.
- Each version's FactoryPattern* mixins: native AE2 recipe encoding preserves factory code/binding, native recipe ghosts load from the wrapped recipe, and only native encoding menus accept factory patterns in their input slots.
- archive/2026-09-08-loop-factory-0.0.5/: acceptance checklist, API inspections and build evidence. Work is incomplete; no release/installation has occurred.
- tools/runtime-factory-probe/: independent generation-specific test mods, fresh-world bootstrap, real barrel routing and native AE2 CPU/vanilla furnace fixtures. Helpers remain outside production source sets.
- Each version's FactoryEditorScreen and factory editor screen style: native AE2 frame/slot/save action with multiline code editing. Live GUI checks are separate from build validation.
- FactorySignalMixin and factory host persistence: tagged incoming redstone, pulse deadlines and terminal execution queues. Complete restart and destruction recovery remain separate acceptance gates.

### Factory source map

Shared source stays independent of Minecraft classes:

| File | Responsibility |
| --- | --- |
| FactoryProgram.java | Immutable instructions, functions, imports and compiler diagnostics |
| FactoryCompiler.java | Native indented syntax and recipe/material-index validation |
| FactoryExpression.java | Checked signed-64-bit counts, comparisons and truth conversion |
| FactorySelector.java | Typed resource selectors, wildcards, exclusions and Pn references |
| FactoryMachine.java | Resumable instruction pointer, waits, call stack, finite budgets and safe suspension |
| FactoryRoutes.java | Virtual source declarations and remaining committed-transfer budgets |
| FactoryTags.java | Named position sets; preserve bindings for unchanged imports |
| SfmSyntax.java / SfmCompiler.java | SFM reader and scheduler lowering for supported triggers, routes and conditions; advanced clauses remain unsupported |

Each independent version adapter owns the following files in its factory package:

| File | Responsibility |
| --- | --- |
| FactoryContent.java | Deferred block, item, entity and menu registration |
| FactoryBlock.java | Provider/terminal/cable block interaction and native redstone notification |
| FactoryBlockEntity.java | Distinct main/subnet nodes, energy forwarding, tag owner, pulses, terminal queue and persistence |
| FactoryServer.java | Loaded-host lifecycle, logical owner selection and dimension-local network membership |
| FactoryPatternData.java | Component codec, defensive native recipe copy and value identity |
| FactoryPatternDetails.java | Native AE2 pattern interface with factory code/binding identity |
| FactoryPatternItem.java | Native pattern preview/decode and shift-clear |
| FactoryProviderLogic.java | Pattern acceptance, native CPU dispatch, bounded job queue and persisted snapshots |
| FactoryBuffer.java | Exact-key provider job source/return storage |
| FactoryJob.java | Concrete job continuation, allocated Pn keys, resource routing and main-grid output |
| FactoryResourceSelector.java | Native AE key adaptation for shared selectors |
| FactoryTransfers.java | Simulate-before-extract direct transfer and residual recovery |
| FactoryEditorHost.java | Common code-editor host contract |
| FactoryEditorMenu.java | Server-authoritative pattern slot, draft/save action and GUI synchronisation |

The client package's FactoryEditorScreen.java and assets/ae2/screens/ae2lightoptimizer_factory_editor.json provide the actual code editor. FactoryPatternEncodingAccess, FactoryPatternEncodingMixin, FactoryPatternLoadMixin and FactoryPatternSlotMixin integrate native recipe menus; FactorySignalMixin contributes tagged incoming redstone. These UI/recipe interactions have separate runtime gates.

tools/runtime-factory-probe contains probe.init.gradle (separate helper compilation), verify-restart.ps1 (two-process acceptance driver), README.md (reproduction and boundaries), and independent per-generation ClientBootstrap.java (owned world lifecycle), FactoryProbe.java (barrel topology/routing), NativeCraftingFixture.java (real CPU/furnace and restart assertions) and RestartState.java (test-only lifecycle flags).

The two verified-restart summaries now confirm an unfinished native CPU job across normal save/exit and new-process load. This covers provider source, Pn, program continuation and final delivery; terminal-only queues and destruction recovery remain unverified.

Final manual UI evidence: both clients accept keyboard code edits and native save actions; the final modern client saves all dimensions and exits normally. Debug helpers are removed from development run/mods after testing; their sources and archived evidence remain available.

## Blockbench asset sources and full-round blocking

- `tools/blockbench/ae2lf_assets.js`: local Blockbench desktop plugin; exact source-palette conversion, phone/panel pixel drawing, native Java model and BB project export for both adapters.
- `design/loop_factory/README.md`: reproduction, source attribution and implementation boundaries.
- `design/loop_factory/references/`: pinned AE2 generation source textures and SFM classic source textures.
- `design/loop_factory/1.21.1/` and `26.1.2/`: six self-contained editable `.bbmodel` projects each, named for their content type.
- `design/loop_factory/blockbench-export.json`: recorded Blockbench version and exported model inventory; `SFM-LICENSE.txt`: upstream source license.
- Each adapter's `assets/ae2lightoptimizer/{textures,models,blockstates,items}`: exported production resources; modern item definitions remain generation-local. The phone is the handheld encoder, and the panel uses AE2's native `display_base` housing with only the three core masks substituted.
- FactoryJob persists code continuation and physical resource obligations. FactoryProviderLogic keeps blocking active until the job is fully finished, including its code tail and resource settlement; primary return alone no longer admits the next task.

The earlier final-assets inventory-admission checks are superseded by the user-confirmed primary-return contract. Current verification is recorded in archive/2026-09-08-primary-return-gate/. Actual framebuffer images verify the final grayscale provider, blue-code terminal and light-grey cable; normal shutdown and helper cleanup are recorded in the dated archive.

2026-09-08 primary-return gate verification: both final clients passed the real two-batch CPU fixture, byproduct/partial-return checks and production CODEC continuation checks, then shut down normally. See archive/2026-09-08-primary-return-gate/REPORT.md.


## Invisible native audit and provider direction correction

- tools/runtime-factory-probe/background-agent/HiddenWindowAgent.java and MANIFEST.MF: test-only invisible GLFW creation and show/focus suppression, with a separate ASM dependency; never bundled in production.
- build-background-agent.ps1: reproducibly compiles that helper for the Java 21/25 launchers. verify-background.ps1: unique evidence directories, generation-specific test dependencies and hidden launch properties, with optional supplier visual-only refresh.
- Each generation's BackgroundAudit.java: native menu actions, inventory/block synchronization, registry item rendering, placed-block and six-facing supplier screenshots. CompatibilityAudit.java: real registered keys/cells and FactoryJob source/subnet/main storage paths. report-background.py: reads actual reports and unmodified PNGs to build the searchable gallery.
- design/loop_factory provider projects and tools/blockbench/ae2lf_assets.js: up-facing base model, exactly four lateral arrows, independent neutral native rear texture; the six blockstates match pinned AE2 direction rotations.
- archive/2026-09-08-background-full-audit/: REPORT.md and COVERAGE.md explain pass/gap boundaries; summary.json includes every case group, loaded storage types, current unit-test totals and production hashes; index.html exposes 174 selected native screenshots. Earlier failed fixture runs remain as evidence, superseded by final-* and provider-final-*.

Both completed main runs contain 100 passing steps and normal shutdown evidence. Temporary probe/AppliedFlux/Glodium JARs were removed from both development mod folders after testing; PCL files were only read as matching dependency sources. Full 0.0.5 feature acceptance remains incomplete.


## Factory encoder and panel additions (2026-09-08)

The following files exist in each version adapter under `src/main/java/com/example/ae2lightoptimizer/`:

| File | Role |
| --- | --- |
| `factory/FactoryEncoderItem.java` | Air/block interactions, persistent binding, server tag selection and bounded same-machine fill |
| `factory/FactoryEncoderHost.java` | Native item menu host; stores the physical pattern in the encoder container component |
| `factory/FactoryEncoderView.java` | Server-filtered tag/position snapshot, selected tag and dimension identity |
| `factory/FactoryEncoderAction.java` | Registered client-to-server selection/marking requests with held-item, reach and membership validation |
| `factory/FactoryEncodingPanel.java` | Native multipart recipe terminal subclass, shared encoded slot and durable code draft |
| `factory/FactoryPanelRecipeMenu.java` | Native recipe menu with an action to switch to the code page |
| `client/FactoryEncoderClient.java` | Tab-scroll, Ctrl-use dispatch and native world outline rendering |
| `client/FactoryPanelRecipeScreen.java` | Native recipe screen with a distinct code-page control |
| `client/FactoryIconButton.java` | Native AE2 icon button with matching localized tooltip and narration label |
| `client/FactoryUploadScreen.java` | Localized, paginated provider chooser using server-provided identities |
| `client/FactoryMessages.java` | Client-language rendering of synchronized statuses and common compiler diagnostics |

`FactoryEditorMenu` now validates recipe material indices when saving, exposes page changes and validates physical uploads. `FactoryServer` resolves UUIDs and main-grid provider choices. `FactoryBlockEntity` persists user factory names. `FactoryContent` registers both items and menus. All six items have generation-specific recipes; language files and GuideME pages remain split by language.

`tools/runtime-factory-probe/BackgroundAudit` adds real recipe/code transitions, upload, encoder container round-trip, validated selection/fill packets, native outline frames, multipart dye changes and client language reloads. Captures wait for loading overlays to disappear. That extension is recorded in `archive/2026-09-08-factory-encoder-panel/`; the later full-stress work below supersedes its induction, scheduling and uniqueness/recovery gaps.

Final encoder/panel evidence (2026-09-08): REPORT.md documents coverage and gaps; summary.json records 122 passed steps per generation and artifact hashes; index.html links 208 raw screenshots. retired-test-mods/ holds the six temporary helper/dependency JARs removed after normal client shutdown.


## 2026-09-08 pressure-test implementation

`archive/2026-09-08-full-stress/` contains the current pressure regression report, raw-frame index, aggregate JSON and captured wildcard hang thread. Earlier intermediate evidence remains immutable. The runtime helper README describes each assertion and its limits.

| Source | Structure and purpose |
| --- | --- |
| `shared/.../factory/SfmCompiler.java` | Lowers supported SFM timers, pulse triggers, routes, FORGET and conditions into durable VM instructions. |
| `shared/.../factory/FactoryCodeChunks.java` | Splits long code without splitting UTF-16 surrogate pairs. |
| `shared/.../factory/FactoryStressTest.java` | 100,000 tick/restore and route redeclaration pressure, long wildcard and Unicode boundaries. |
| `shared/.../factory/SfmExecutionTest.java` | Timer, pulse, recipe completion, exclusion, quoted labels and Boolean semantics. |
| Each adapter's `factory/UniqueNetworkServices.java` | Elects one physical service per kind/grid, disconnects duplicate nodes, and restores topology after changes. |
| Each adapter's `factory/FactoryInduction.java` | Optional registry-discovered card support, bounded FE input cache and return on card removal. |
| Each adapter's `mixin/FactoryInductionTickerMixin.java` | Optional AppliedFlux hook prevents native distribution from bypassing the factory program. |
| Each adapter's `factory/FactoryCodeText.java` / `FactoryEditorMenu` | Native large-code S2C payload and ordered bounded C2S chunks. |
| Each adapter's `factory/FactoryPatternData.java` | Backward-readable string-or-chunk-list codec avoids NBT single-string limits. |
| Each adapter's `FactoryBlockEntity` / `FactoryProviderLogic` | Persist terminal scheduler and provider caches; expose native item/pattern destruction drops. |
| Each adapter's `client/FactoryMessages.java` and language JSON | Client-local diagnostics, including SFM and selector limits, without concatenated translations. |
| Each adapter's `loot_table/blocks/loop_factory_*.json` | Self-drop declarations for the provider, terminal and full cable block. |
| `tools/runtime-factory-probe/<generation>/.../{StressAudit,TopologyAudit,TerminalAudit,InductionAudit,RestartExtras}.java` | Isolated real-world feature pressure and disk restart fixtures, never production dependencies. |
| `tools/runtime-factory-probe/report-stress.py` | Asserts independent evidence success and builds searchable raw screenshot gallery. |

The two full-stress restart pairs now also establish terminal wait continuation, SFM timer and held-pulse state, and induction FE preservation in separate JVMs. Native item/pattern destruction recovery is tested. Advanced SFM clauses, arbitrary unloaded-addon handlers and long-duration chunk/non-item destruction cases remain outside the verified scope.


2026-09-09 extension: FactorySourceView in each adapter keeps per-key availability ceilings for a PUT without buffering items; FactoryJob target records retain physical endpoint identity and sorted machine positions. FactoryFunctionPlacementTest exercises program-scoped forward/nested definitions, and MultiTagAudit supplies seven real group machines plus overlap/replacement/redstone/128-cycle checks. RestartExtras now retains three real machines under one source tag. Latest runtime evidence is pending; see the full-stress progress record.


2026-09-09 loop timing update: recipe programs must complete one round and reject unconditional loops even with waits; only recipe-free programs may run continuous yielding loops. The finite recipe lifetime budget remains. Ordinary instructions execute in the current tick, with explicit wait/redstone suspension and visible watchdog errors. Native English and Simplified Chinese Loop Factory guides now separately cover setup, editor icons, binding, group quotas, selectors, Pn, functions, blocking and supported SFM clauses.

2026-09-09 循环时序更新：有配方必须完成一轮，即使带等待也禁止无条件循环并保留有限指令预算；只有无配方允许实际经过正时长等待/红石的持续循环。普通指令在当前 tick 执行，等待/红石显式暂停，执行保护以错误呈现。中英文原生工厂指南分别补全搭建、图标、绑定、组额度、选择器、Pn、函数、阻挡模式与 SFM 支持范围。

Ordinary quantities advance after partial or zero transfer; must quantities require full completion. Tasks wait independently. 普通数量完全受阻时跳过，部分成功也可继续；must 要求足量完成，各任务独立等待。


2026-09-09 latest accepted contract (supersedes earlier partial-return/skip wording): ordinary PUT advances even when zero is accepted and after partial success; must quantities accumulate in the owning task until complete. GET must declares the corresponding output obligation. Concurrent tasks retain separate continuations. Blocking now waits for complete code execution and physical resource settlement, not merely primary return.

2026-09-09 最新确认规则（覆盖旧的主产物放行/跳过表述）：普通 put 完全受阻跳过、部分成功可继续，must 数量在本任务中累计足量才继续；get must 声明对应输出义务。并行任务各持有流程。阻挡模式等待代码完整结束及实物结清，不再仅凭主产物返回放行。


Recipe output references: O1, O2, ... select native recipe outputs in order, independently of P1, P2 inputs. They support transfers, HAS, exclusions and must; missing recipes and out-of-range output indexes are errors. 配方输出引用 O1、O2 等按原生配方产物顺序编号，与 P1、P2 输入独立，支持物流、has、反选和 must；无配方与越界输出编号报错。


### New execution and acceptance files

| File | Responsibility |
| --- | --- |
| `shared/src/test/java/com/example/ae2lightoptimizer/factory/FactoryFunctionPlacementTest.java` | Forward and nested program-scoped function definitions, wait restoration and invalid names/end markers. |
| `shared/src/test/java/com/example/ae2lightoptimizer/factory/FactoryContinuousLoopTest.java` | Recipe-free persistent yielding, same-tick ready instructions and recipe unconditional-loop rejection. |
| `shared/src/test/java/com/example/ae2lightoptimizer/factory/FactoryMustTest.java` | Ordinary partial/zero behavior, mandatory remaining quantities, source obligations and independent VM progress. |
| `shared/src/test/java/com/example/ae2lightoptimizer/factory/FactoryOutputReferenceTest.java` | Distinct Pn/On identities, output bounds, exclusions, HAS and SFM extensions. |
| Per-generation `factory/FactorySourceView.java` | Numeric per-source-group PUT availability ceiling; actual resources remain in native storage. |
| Per-generation probe `MultiTagAudit.java` | Seven real machine bindings, group quotas, replacement, redstone, 128 round trips and blocked MUST progress. |
| Per-generation probe `RestartExtras.java` | True process restart for waits, SFM, FE, Unicode, tags and partial MUST completion. |
| `tools/runtime-factory-probe/report-stress.py` | Strict evidence collection, production artifact checks and original-frame gallery. |
| `tools/runtime-factory-probe/finish-stress-report.py` | Bilingual bounded acceptance report from validated evidence only. |

Both native guide trees contain a separate `items-blocks-machines/loop_factory.md` for English and `_zh_cn/items-blocks-machines/loop_factory.md` for Simplified Chinese. They explain the same current behavior, including On, must and full-round blocking; language is selected by the client.

### 2026-09-09 output references and final evidence

- `archive/2026-09-08-full-stress/REPORT.md`: bilingual bounded acceptance results and remaining limitations.
- `archive/2026-09-08-full-stress/summary.json`: strict machine-readable counts, loaded storage types and final artifact hashes.
- `archive/2026-09-08-full-stress/index.html`: searchable gallery of 320 untouched native frames.
- `archive/2026-09-08-full-stress/restart7-artifacts.json`: frozen production JAR and class hashes used by both true restart pairs; prior guide-resource hashes remain in `pre-guide-wrap-artifacts.json`.
- `archive/2026-09-08-full-stress/runtime-inputs/`: six removed development-run helper/addon JARs and SHA-256 manifest. Original PCL dependencies are untouched.
- `archive/2026-09-08-background-full-audit/final-stress7-<generation>/`: 147 passing feature/model/UI rows per generation, independent stress and compatibility reports.
- `archive/2026-09-08-background-full-audit/guide9-<generation>/`: 38 passing guide rows per generation after correcting GuideME opening and old-generation Chinese wrapping; earlier guide7/8 remain historical diagnostics.
- `archive/2026-09-08-loop-factory-0.0.5/full-stress-restart7-<generation>-prepare/resume`: separate JVM persistence fixtures, including On recipe continuation and must 24-before/40-after recovery.

Both runtime generations exited normally and their temporary run/mods inputs were archived. Final unit counts 195 / 193, with no failures/errors/skips. Full SFM, arbitrary addon handlers, long chunk lifecycle, non-item destruction recovery and exact general wildcard-must overlap remain outside a complete acceptance claim.


### 2026-09-09 runnable examples and complex flow implementation

| Path | Structure and purpose |
| --- | --- |
| `tools/runtime-factory-probe/examples/catalog.json` | Eight recipe-mode-labelled runnable programs; shared by documentation and the native fixture. |
| `tools/runtime-factory-probe/sync-guide-examples.py` | Writes localized setup/expected-result descriptions and identical fenced programs to four MDX guide pages. |
| `shared/src/test/.../factory/FactoryGuideExamplesTest.java` | Compiles examples, checks recipe context and exact bilingual code synchronization; rejects HTML comments. |
| `shared/src/main/.../factory/FactoryRoutes.java` | Source declarations and quotas; restore preserves the mandatory flag before the first PUT. |
| `tools/runtime-factory-probe/<generation>/.../ComplexFlowAudit.java` | Six real terminal networks, continuous/multi-job restoration checks and four native CPU furnace orders. |
| `versions/neoforge-26.1.2/src/main/.../mixin/GuideCodeLineWrapMixin.java` | Client-only compatibility correction for GuideME 26.1.10-alpha explicit-newline width accumulation. |
| `tools/runtime-factory-probe/<generation>/.../BackgroundAudit.java` | Original-frame catalogue and compiled guide content checks; modern helper also validates actual rendered text geometry. |
| `tools/runtime-factory-probe/report-flows.py` | Strict results/artifact validation and searchable native screenshot gallery. |
| `archive/2026-09-09-factory-flows/` | This campaign's build logs, artifact snapshots, layout diagnosis and final report/gallery; prior rejected captures remain at their original paths. |

The guide fix changes only modern client layout; factory execution code is unchanged after the completed full flow scenes. Final source/JAR checks and separate-process restart validation are recorded in the campaign report.

2026-09-09 flow campaign completed: each generation passed 148 full native rows, 126 guide rows, four real CPU orders / twelve recipe batches, 32 redstone admissions and 4096 world round trips, plus a fresh separate-JVM restart pair. Unit tests: 197 (1.21.1), 195 (26.1.2), no failures/errors/skips. The [final report](archive/2026-09-09-factory-flows/REPORT.md) and [gallery](archive/2026-09-09-factory-flows/index.html) contain 398 selected original frames; guide scroll frames overlap and are not distinct scenarios. Six temporary helper/addon JARs are archived under `archive/2026-09-09-factory-flows/runtime-inputs/`; original PCL files and release 0.0.4 are unchanged. This supersedes earlier test counts, not the documented unsupported-feature boundaries.


### 2026-09-09 native capability and parallel-order work

- `versions/neoforge-1.21.1/.../factory/FactoryNativeTransfers.java`: physical item, fluid, FE and optional MEK chemical capability transport; no additional AE chemical key registration. Native recovery records are persisted in `FactoryJob.Saved`.
- `tools/runtime-factory-probe/1.21.1/.../NativeCapabilityAudit.java`: real MEK tank/cube must, exclusion, HAS, group transport and codec restoration fixtures.
- `tools/runtime-factory-probe/1.21.1/.../MekanismBulkAudit.java`: three simultaneous CPU orders sharing one nonblocking provider/subnet; per-order admission/completion/active accounting with real enrichment and smelting.
- `tools/runtime-factory-probe/report-mekanism.py`: strict evidence, unit, JAR boundary and separate-process checks before generating campaign acceptance.
- `docs/loop-factory-native-capabilities-1.21.1.md`: bilingual native interface contract and examples.
- `archive/2026-09-09-mekanism-bulk/`: pinned optional test inputs, build provenance and campaign records; pending runs are not acceptance evidence.

Both generations share the latest quantity rule: ordinary zero/partial transfers continue; only must obligations retain the instruction until their amount is fulfilled. Both generations now use native machine capability adapters: legacy simulation/execution on 1.21.1 and transactions plus registered-resource discovery on 26.1.2.

- `versions/neoforge-26.1.2/.../factory/FactoryNativeTransfers.java`: transactional native item/fluid/FE and additional RegisteredResource handler discovery, isolated from the older capability API.
- `tools/runtime-factory-probe/26.1.2/.../NativeTransactionalAudit.java`: persistent world endpoints registered by the helper for explicit native interface/rollback tests; no claim of modern MEK execution.
- `tools/runtime-factory-probe/26.1.2/.../ParallelOrderAudit.java`: three native CPUs submitting iron/gold/copper recipes simultaneously to one nonblocking provider and real vanilla blast furnaces;12invocations per type.
- `docs/loop-factory-native-capabilities-26.1.2.md`: modern adapter and fixture boundaries.


- `shared/src/main/java/com/example/ae2lightoptimizer/factory/FactoryLazyPorts.java`: lazy operation-local capability traversal, shared by both native adapters.
- `shared/src/test/java/com/example/ae2lightoptimizer/factory/FactoryLazyPortsTest.java`: successful unsided lookup, fallback order/reuse, full rejection and fresh-operation tests.
- `FactoryServer.members` in both adapters: single live-grid traversal for one tag, validated against per-position membership across block replacement; no cross-tick membership cache.


Final native factory performance evidence is archived under `archive/2026-09-09-mekanism-bulk/`; the accepted report separates local membership and stress timings from universal TPS claims.


- `shared/src/test/java/com/example/ae2lightoptimizer/factory/FactoryParserBoundaryTest.java`: regression cases for constant-true recipe loops and malformed destinations, with legal alternatives.
- `archive/2026-09-09-debug-boundaries/`: failing reproductions, both unit/build logs, exact artifact manifests and native editor results for the compiler boundary fixes.

- 2026-09-09：FactoryPatternSlotMixin 扩展普通样板编码器槽位兼容循环工厂样板。

- 2026-09-09：PCL 部署使用 ae2lf-neoforge-mc*-0.0.5.jar。


### 2026-09-13 terminal lifecycle and saved-scene diagnosis

- `versions/neoforge-{1.21.1,26.1.2}/src/main/java/com/example/ae2lightoptimizer/factory/FactoryBlockEntity.java`: terminal-only cancellation/restart, installed-program comparison, persistent pending restart and physical-cargo handoff. Provider order lifecycle stays independent.
- `tools/runtime-factory-probe/{1.21.1,26.1.2}/src/main/java/com/example/ae2lfprobe/TerminalRefreshAudit.java`: native terminal/signal/container fixture, 67 named assertions including 32 repeated edges, binary NBT and explicitly seeded cargo; called by `ChannelAudit.java` after existing UI/ledger gates.
- `tools/runtime-factory-probe/26.1.2/src/main/java/com/example/ae2lfprobe/SavedSceneMisrouteAudit.java`: six independent saved-code/overlapping-label/real-furnace-face reproductions in a separate world.
- `docs/loop-factory-channels.md` and both generations' bilingual `ae2guide/.../loop_factory.md`: restart semantics, resource ownership and physical label overlap.
- `archive/2026-09-13-channel-face/`: [dated result and full evidence index](archive/2026-09-13-channel-face/REPORT.md); raw read-only world extraction, region hashes, compiler preflight, native reports/verifiers, build/byte manifests, frozen accepted JARs and guarded PCL deployment/restoration backups. Both deployed generations passed 262/260 unit tests and 67/67 native refresh assertions.

### 2026-09-13 README rewrite

- `README.md`: consolidated bilingual, long-lived project description. It describes product behavior, language, channel isolation, bulk logistics, editor input, recipe services, storage, compatibility boundaries, installation, documentation, and development layout without embedding a release number, local deployment path, or one-off validation result.
- `archive/2026-09-13-readme-rewrite/REPORT.md`: records the stable documentation scope and confirms that this pass changed no code, artifact, PCL, save, dependency, or release metadata. Dated measurements and release details remain in their historical archive reports.
- `archive/2026-09-13-readme-stable/REPORT.md`: final dated handoff record for the version-independent README and its retained evidence boundaries.

### 2026-09-13 public release 0.0.5

- Commit `1ea5964` was pushed to `origin/main` and tag `v0.0.5` was published as a non-draft, non-prerelease GitHub release.
- Release assets are `ae2lf-neoforge-mc1.21.1-0.0.5.jar` (699,793 bytes, SHA-256 `1a07eb16816e15acde1910e75a8da01306ed6dcbc0dff219599d5dccaf6e7401`) and `ae2lf-neoforge-mc26.1.2-0.0.5.jar` (717,249 bytes, SHA-256 `663319c64ec9246743d64711d0d98a33ee018ac21221058badec8dfcf4a1d332`).
- Release notes use the complete English 0.0.5 section followed by the complete Simplified Chinese section from `CHANGELOG.md`; no internal paths, hashes, commands, or deployment details appear in the public notes.
- The release archive is [archive/2026-09-13-release-0.0.5/REPORT.md](archive/2026-09-13-release-0.0.5/REPORT.md). Historical sections retain their original test and deployment claims.

### 2026-11-10 合成撕裂者动态样板结构

- `shared/.../crafting/RipperPatternLayout.java`：行数、末尾空行与窗口索引计算。
- `shared/.../crafting/RipperPatternPolicy.java`：手动样板顺序与完整产物键覆盖筛选。
- 两代 `block/RipperPatternInventory.java`：稀疏库存、稳定索引、批处理回调与原生存档格式。
- 两代 `menu/RipperPatternViewport.java`：每菜单独立的 36 槽窗口；服务端映射真实库存，客户端只保存窗口副本。
- 两代 `mixin/RipperPatternMenuMixin.java`：只为撕裂者替换原生构造时的菜单库存。
- 两代 `menu/RipperPatternTracker.java`、`mixin/RipperPatternTrackerMixin.java`、`mixin/RipperPatternAccessMixin.java`：检测样板管理终端库存尺寸改变，通过原生全量刷新重建镜像与服务端条目标识。
- `tools/runtime-ripper-probe/*/.../DynamicPatternFixture.java`：378 样板存档往返、旧槽位数量兼容、掉落列表守恒、真实 CPU 手动与自动配方选择验收。
- `tools/runtime-ripper-probe/*/.../DynamicPatternClient.java`：真实滚轮处理、插入尾行、Shift 取出与批量放入的客户端消息验收。
- `docs/crafting-ripper-patterns.md`：动态库存与配方优先规则、同步边界及内存卡原生限制。

- 两代 `menu/RipperPatternAccessPacket.java`、`client/RipperPatternAccessClient.java`、`mixin/AEBaseMenuPacketInvoker.java`：撕裂者专属的 128 项分包与 VarInt 槽位传输，复用原生终端显示，不改 AE2 全局协议。

- `shared/src/test/java/com/example/ae2lightoptimizer/crafting/RipperPatternPolicyTest.java`：完整产物键覆盖、失效样板不自动后备，以及跨越原槽位上限的行数计算。
- 两代 `CraftingRipperScreen` 显式采用 `Scrollbar.BIG` 与原生 `patternaccessterminal.png` 轨道；原生验收另记录控件皮肤、实际边界和 GUI 缩放，便于截图逐像素回读。

### 2026-11-10 动态样板验收

两代完整构建通过，分别为 267／265 项单元测试，失败、错误、跳过均为零。最终独立客户端 `ripper-dynamic-1.21.1-r6` 与 `ripper-dynamic-26.1.2-r6` 均通过：378 样板 NBT 往返及掉落列表、原第 35 槽数量兼容、缺料不换方、手动与未覆盖自动配方的真实 CPU 订单、移除手动样板后恢复自动配方、第 40004 槽的客户端镜像、终端容量变化与旧标识拒绝、滚轮快速请求、尾行放取、64 张 Shift 插入。每代两轮百万模板增长仍为一次原生 CPU tick、一次执行调用与 50 AE 附加费用。

原生滚动条复核比较每代 720 个不透明滑块像素，RGB 最大误差为 0，轨道上下端点和中段一致；此前默认滑块的最大误差为 192，被同一比较拒绝。两代正常保存退出，运行时类与资源逐项匹配最终 JAR，初始 10 个运行目录文件全部按哈希恢复。NBT 验收是同进程编解码，未声称跨进程重新开档；终端尾槽放取调用原生服务端菜单，撕裂者窗口放取使用真实客户端库存消息。未部署 PCL、未推送或发布。

留痕位于显式同级路径 `../Minecraft Forge Workspace/archive/20261110-103000-ae2lf-ripper-dynamic/`，最终结果为 `after/verification.json`，独立回读脚本为 `evidence/collect_results.py`。原始失败、中间功能通过与最终原生皮肤验收分开保留。


## 2026-11-10 超算接口频道扩容结构

- `docs/optimizer-channel-capacity.md`：接入即生效的容量规则、原有计算加速条件、模式组合、网络生命周期与验收边界。
- `shared/src/main/java/com/example/ae2lightoptimizer/network/ChannelCapacityPolicy.java`：不依赖游戏 API 的有限容量乘二、零容量与无限值保持、溢出饱和。
- `shared/src/test/java/com/example/ae2lightoptimizer/network/ChannelCapacityPolicyTest.java`：默认／已有倍率、未接入、禁载、无限与溢出边界。
- 两代 `integration/OptimizerChannelCapacity.java`：查询当前路径服务的接入状态，供节点与连接容量读取。
- 两代 `mixin/OptimizerChannelPathingMixin.java`：按原生节点加入／移除维护本网络超算节点集合，并扩大无控制器网络的总频道限制。
- 两代 `mixin/OptimizerChannelNodeMixin.java`：原生节点／线缆容量按当前网络乘二，保持零和无限值。
- 两代 `mixin/OptimizerChannelConnectionMixin.java`：扩大原生连接容量，涵盖控制器各面，继续使用 AE2 的寻路与频道分配。
- 两代 `factory/UniqueNetworkServices.java`：唯一服务选举通过 AE2 节点宿主能力识别原生线缆；保留直接宿主回退以及先断开失选者再接入胜者的顺序。
- 两代游戏指南 `ae2guide/items-blocks-machines/supercomputing_crafting_optimizer_interface.md` 与 `ae2guide/_zh_cn/items-blocks-machines/supercomputing_crafting_optimizer_interface.md`：中英文容量效果、占用、自身功耗与非叠加说明。
- `tools/runtime-ripper-probe/*/.../ChannelCapacityFixture.java`：物理控制器、普通／致密智能线缆、有限能量单元与真实 AE2 托管负载，检查容量边界、六面、拆装、拆分合并、独立网络和持续选举稳定。
- `RuntimeRipperProbe.java`、`DynamicPatternFixture.java`：`channel_capacity` 链保持原生循环 CPU 执行，并核对无环计划的 `OPTIMIZER_INTERFACE` 所有权。
- `tools/runtime-ripper-probe/verify-background.ps1 -Chain channel_capacity`：要求完整覆盖、60 tick 稳定区间、原有计算所有权、制品身份、正常退出和运行目录恢复。

- 根目录 `.gitattributes`：仅固定 GuideME 页面为 LF，避免 Windows 检出改变指南资源行尾及已有文档门禁。

### 频道扩容验收结果

两代完整构建和 270／268 项单测通过，最终原生场景为 `ripper-capacity-1.21.1-r2` 与 `ripper-capacity-26.1.2-r2`。验证原生 32 上限恢复、单面 40 个真实托管负载上线、六面 64 容量、无控制器总计 16 通过与 17 拒绝、已有 X2 倍率与无限模式、60 tick 重复终端稳定、拆装与拆分／合并、旁边独立网络不变。无环 CPU 计划仍由 `OPTIMIZER_INTERFACE` 接管，百万循环订单仍由环终端负责并保持一次 tick 与 50 AE。动态样板与原生滚动条回归通过，两代正常保存退出、运行时类／资源与最终 JAR 逐项一致，初始 10 个运行目录文件恢复。

留痕：`../Minecraft Forge Workspace/archive/20261110-170305-ae2lf-channel-capacity/`。负载为原生 AE2 托管节点，不是同等数量的实体机器；实际区块卸载和跨 JVM 重新开档未单独运行，卸载撤销依赖同一原生移除节点生命周期。未推送、发布或部署 PCL。


## 2026-11-10 19:08 PCL 最新制品部署

用户授权后，将代码提交 `eea25677abbe296132cf65b58a91cca578b710c3` 的两代最终验收 JAR 部署至已有 `AE2-lightoptimizer-1.21.1` 与 `AE2-lightoptimizer-26.1.2` 实例。旧包分别备份在实例 `_superseded/20261110-190859-ae2lf-pcl-deploy/`；安装 SHA-256 与频道扩容原生验收一致。

每代 717／1001 个原文件中，仅 AE2LF JAR 被替换；其他 716／1000 个文件的字节、创建时间和修改时间保持一致，其中存档为 665／905 个文件。依赖、配置和旧备份保持原样；每个实例仅新增一份旧 JAR 备份，未启动游戏。本轮文档提交不改变上述代码制品或其哈希。

留痕位于显式同级路径 `../Minecraft Forge Workspace/archive/20261110-190859-ae2lf-pcl-deploy/`。部署前清单、原子替换兼容性失败原件、完整恢复点核对、最终替换与独立回读分别保留。`evidence/verify-deployment.py` 可使用新输出名再次核对，不重跑已完成的部署脚本。

## 2026-11-10 工厂运行与拆解验证入口

- `shared/.../factory/FactoryMachine.java`：按执行实例惰性解析物流参数；调用栈只有 CALL／RETURN 时生成新快照，等待与持久化格式沿用原契约。
- `shared/.../factory/FactoryRoutes.java`：输出实际提交量为零时沿用原声明；成功提交才更新剩余额度。
- 两代 `factory/FactoryServer.java`：批量查询使用操作内的网络负责人映射，优先供应器、再按坐标排序，不跨查询缓存世界拓扑。
- 两代 `block/RecipeRingSolverTerminalBlockEntity.java`、`block/SupercomputingCraftingOptimizerInterfaceBlockEntity.java`：通过 `AEBaseBlockEntity` 接入原生扳手与权限流程；现有节点存储键保持兼容，读取迁移到原生 `loadTag` 回调。
- 两代 `data/ae2lightoptimizer/recipe/loop_crystal_shaped.json`（1.21.1）／`loop_crystal_from_grid.json`（26.1.2）：循环水晶空中心配方；对应 `LoopCrystalContentContractTest` 检查资源。
- `tools/runtime-factory-probe/{1.21.1,26.1.2}/src/main/java/com/example/ae2lfprobe/MachineWrenchAudit.java`：六类机器的真实 AE2 钩子、工具与副手拒绝、物品放回再拆、稀疏样板与循环卡数量、原生合成输出检查；由 `RecoveryAudit` 场景调用。其长程序夹具先写样板再装载任务，避免编辑回调取消首个测试任务。
- `tools/factory-runtime-benchmark/README.md`：微基准用途与复现命令；`FactoryPerf.java` 构造固定纯 Java 工作负载；`benchmark.py` 提取 Git 基线、编译前后版本并输出分配与耗时 JSON。

归档入口为 `../Minecraft Forge Workspace/archive/20261110-193404-ae2lf-factory-wrench/`；最终制品与 Git 标签以该归档的验收记录为准。

## 2026-11-10 撕裂者导入按钮与验收结构

- 两代 `block/RipperPatternImporter.java`：菜单持有的分批转移任务，枚举 ME 样板物品、原生 `PatternContainer` 和分子装配室的真实样板槽；检查当前网络、权限和库存身份后提取，在目标批处理内放入稳定空槽。源撕裂者按稀疏占用索引遍历，关闭菜单取消未提交工作。
- 两代 `block/RipperPatternInventory.java`：增加占用槽索引快照供导入器使用，避免高索引稀疏库逐个扫描空槽。
- 两代 `menu/CraftingRipperMenu.java`：注册服务器动作，同步网络状态、任务状态和已移动数量；每 tick 推进任务并沿用现有窗口同步。
- 两代 `client/RipperImportButton.java`：原生图标按钮、向下箭头与中英文状态提示；`CraftingRipperScreen` 注册按钮并按服务器状态更新可用性。
- 两代 `assets/ae2/screens/ae2lightoptimizer_crafting_ripper.json`：新增 `importPatterns`，位置为左 170、顶 24，不占用原有槽位；`lang` 与 `ae2guide` 说明真实转移和关闭中止行为。
- `tools/generate_crafting_ripper_resources.py`：同步按钮布局和完整双语指南，GuideME 输出固定 UTF-8／LF。
- 两代测试助手 `RipperImportFixture.java`：搭建真实 ME、隐藏供应器、供应器部件、高索引撕裂者、分子装配室和独立网络，验证三类配方、精确组件、来源守恒、分批上限、取消和继续。
- 两代测试助手 `RipperImportClient.java`：通过生产按钮的鼠标处理发送真实菜单动作，检查实际 GUI 缩放，采集正常、悬停、进度、完成及离线界面。`ClientBootstrap` 将其接在动态样板验收后，启动器要求对应报告和全部截图。

证据入口为 `../Minecraft Forge Workspace/archive/20261110-195356-ae2lf-ripper-import/`。产品 JAR 保留在两代 `build/libs/`；测试助手与截图作为证据保存，不进入产品资源包。

## 2026-11-18 注册域与水晶科技

两代 `compat/CrystalScienceCompat.java` 负责水晶科技可选物品；内置资源包 `resourcepacks/crystal_science/` 负责四阶段原图换色。`LegacyNamespace.java` 登记旧 ID，`LegacyRecipeLookupMixin.java` 兼容已编码配方，`tools/migrate_ae2lpt_pack.py` 转换玩家数据包和资源包。

## 2026-11-18 物品指南与 JEI

两代的 `assets/ae2lpt/ae2guide/` 补齐进刻器、聚合器和循环水晶系列的双语 G 键入口。高纯水晶及种子的指南放在水晶科技专用资源包内，随可选物品一起加载。`CrystalScienceJeiPlugin.java` 把循环水晶种子交给水晶科技的生长分类。`LoopRecipeJeiPlugin.java` 根据已加载的配方展示便携磁盘拆解，1.21.1 还展示压印制粉和爆炸转化。26.1.2 通过配方同步向客户端提供拆解条目。

## 2026-11-18 手持工厂样板编码终端像素调整

手持编码终端贴图重绘为 16×16，外壳四角为两级像素倒角，屏幕四角各收一格。生成器的 `--only-handheld` 同步两代 PNG 与 Blockbench 内嵌图。专项检查 `verify_handheld` 核对贴图、外轮廓和物品模型引用。

## 2026-11-18 PCL 实例与游戏内名称

两套专用实例使用 `AE2 LoopTech-1.21.1` 和 `AE2 LoopTech-26.1.2`。PCL 启动、预置及探针脚本按这两个目录查找。中英文创造模式标签分别使用应用能源：循环科技和 AE2 LoopTech。全向连接器物品与菜单共用简洁的本地化标题。


## 2026-11-24 编码器超尺寸物品渲染保护（已按根因修正范围）

仅 26.1.2 跳过无法创建纹理的超尺寸物品帧；尺寸合法的帧沿用原版渲染。守卫按状态类型与像素尺寸判断、不限制屏幕，
因为空视口来自 JEF 3.2.1 伪造的 `oversizedItemBounds`（`(int) scale` 两轴，scale < 1 即为 0），而不是原版模型包围盒，
可在任何带容器界面的屏幕上出现。1.21.1 没有该离屏纹理路径，不添加同类代码。见
archive/2026-11-24-jef-issue-1-root-cause/REPORT.md；上一轮候选范围见 archive/2026-11-24-jef-resize-compat/REPORT.md（已被取代）。
