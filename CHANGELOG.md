# Changelog

## 0.1.12

### English

- Replaced dedicated nine-level compression orders and paper-named `pack` / `unpack` shortcuts with universal high-precision bulk crafting and disassembly (`BulkQuantity`, `BulkPlanner`, `BulkOrder`, and `BulkStorage`) on both generations: orders now resolve arbitrary runtime AE2 crafting patterns, non-nine ratios, partial stock, multiple catalysts, whole-batch surplus, and reverse recipes across online Infinite Loop Storage Cells and Crafting Rippers in a single tick. Reused AE2's native crafting-amount screen (`BulkAmountMenuMixin` and `BulkAmountScreenMixin`) with two-step confirmation for quantities above `2,147,483,647` (supporting suffixes such as `3E` and `1250P`), while automatically yielding whenever another mod takes over the amount screen. Native AE2 pattern component/NBT constraints, fuzzy matching, durability callbacks, and container returns are preserved across the Crafting Ripper, Loop Factory, and broadcaster paths; the Loop Factory Pattern Provider recipe now uses a `1k` Loop Storage Core (the Loop Pattern Provider Provider recipe is unchanged).
- Hardened outbound compatibility boundaries and closed remaining first-party compatibility-matrix gaps without interfering with conflicts between external mods: removed third-party recipe-format rewrites and external self-drop overrides, registered all optional third-party mixins with `OptionalCompatMixinPlugin` and `require = 0` (including 1.21.1 `ae2lightoptimizer.hub-tianshu.mixins.json`, the `"cn.furina."` namespace, and the 26.1.2 client JEI `TransformCategoryDisplayMixin` guard) for zero mixin warnings in minimal AE2-only setups.
- Fixed Mekanism add-on broadcasting (`mekenergistics` 3.1.0 and 4.0 Beta, `mekanismae`, and vanilla Mekanism with ME upgrades): updated mode filtering to prefer `isInterfaceOnly()` on 4.x while allowing `COMBINED` and default `NONE` modes, and added exception-safe rollback so failed temporary pattern indexing never leaves residual patterns inside bound machines.
- Fixed compatibility edge cases across add-on integrations: prevented Supercomputing Crafting Optimizer Interface channel-capacity doubling from leaking outside active calculations alongside Lightning Tech (`ae2lt`), added `HubTimeWheelHandoverDispatchMixin` and `require = 0` compatibility for `ae2lt` 2.1.x and 2.2.0-alpha dispatch, scoped GuideME line-wrapping and invalid-item preview protection strictly to LoopTech pages and screens, updated 1.21.1 `AE2VE 1.1.10` stripping-hub dismantle handling (clearing active power while preserving paid stripping progress across `1.1.1`, `1.1.8`, and `1.1.10`), expanded dual-generation `NeoECO` multiblock calculator hooks with an `MBCalculator` base fallback, switched 1.21.1 `AE2MM` processor dispatch and `HubLdlibBlockUiLeaseMixin` to single-point `@WrapOperation` with clean `ThreadLocal` teardown (`HubUselessFurnace` now calls `remove()`), and guarded `ae2_gvt` fusion frame painting against controller overwrites.
- Added a comprehensive reloadable server configuration file `ae2lpt-server.toml` (nine sections, 45 options) whose defaults preserve all standard behavior: configures Loop Storage Cell capacities and type limits, dynamic Loop Component recipe generation and wildcard exclusions, Loop Integration Hub size bounds and global/per-mod blueprint-free multiblock switches, Loop Tick Accelerator limits and entropy rate, Entropy Recovery Generator output and Loop Card scaling, Recurrence Entropy Recrystallizer yields and entropy costs, Crafting Ripper native tool budgets and optional soft time slices, Supercomputing Optimizer channel bonuses, controller channel budgets, and Mysterious Cube Loop Crystal drop toggles and counts. Reloading updates channel routing and Integration Hub structure formation automatically.
- Extended `ae2lpt-world-simulator.toml` with per-round AE energy cost (`energy_per_cycle_ae`, default `0`, drawn from the connected ME grid when positive) and granular `[crystal_growth]` settings (independent output multiplier, `degrade_chance` defaulting to `0.0`, `STEP_DOWN` or `CONSUME` degradation mode, and `protect_flawless` protection). Also fixed `WorldSimulatorBlockEntity` stalling after power loss and restoration by querying the connected grid energy service directly instead of waiting on delayed `isActive()` transitions.
- Replaced the full-file override of `data/ae2/loot_table/blocks/mysterious_cube.json` with a NeoForge Global Loot Modifier on both generations, eliminating datapack collisions with other mods and modpacks while blocking Silk Touch and explosion farming of Loop Crystals (only normal non-Silk-Touch player mining grants configured drops).
- Adjusted the default Recurrence Entropy Recrystallizer yield for Netherite Scrap to Ancient Debris from `4` to `1` per `10 mB` of entropy (catalyst remains retained; tunable via `[recrystallizer].ancient_debris_output_count` in `ae2lpt-server.toml`).
- Added the `#ae2lpt:loop_ticker_blacklist` block and block-entity tags (empty by default), letting modpack authors block specific machines, budding blocks, reactors, or crops from both the Loop Tick Accelerator block and cable part without code.
- Raised the Crafting Ripper's per-tick native callback continuation budget from a hard-coded `1024` operations to configurable `native_tool_ops_per_tick = 65536` (with optional soft tick time cap `native_tool_max_tick_millis = 0` disabled by default), so large dynamic or enchanted crafting orders finish cleanly in a single tick without splitting at `1025` operations.
- Improved Loop Factory editor usability and localization: added `Ctrl+S` save shortcut and category-based status coloring (`FactoryMessages.isError`) in `FactoryEditorScreen`, completed 14 missing bilingual factory/SFM compilation and interaction localization keys on both generations, and synchronized the bilingual GuideME documentation and `README.md`.

### 简体中文

- 在双代移除专用的九重压缩订单及命名纸 `pack` / `unpack` 快捷入口，改为通用高精度大宗合成与拆解（`BulkQuantity`、`BulkPlanner`、`BulkOrder` 与 `BulkStorage`）：基于运行时已编码的原生 AE2 合成样板、任意投入产出倍率、部分库存、多催化剂、整批余量与反向配方，在单刻内跨同网无限循环存储磁盘与合成撕裂者完成结算。复用 AE2 原生数量输入界面（`BulkAmountMenuMixin` 与 `BulkAmountScreenMixin`），对超过 `2,147,483,647` 的订单支持整数及 `3E`、`1250P` 等后缀表达式二次确认，并在其他模组接管数量界面时自动退位。合成撕裂者、循环工厂与样板广播均完整保留原生 AE2 样板的组件/NBT 条件、模糊匹配、耐久回调与容器返还；循环工厂样板供应器配方改用 `1k` 循环存储核心（循环样板供应器供应器配方不变）。
- 收口对外兼容性边界并补齐剩余本体兼容性矩阵缺口，不干预外部模组自身或彼此之间的冲突：移除越界的第三方配方格式改写与外部自掉落覆写；将全部可选第三方 Mixin 纳入 `OptionalCompatMixinPlugin` 并补齐 `require = 0`（含 1.21.1 `ae2lightoptimizer.hub-tianshu.mixins.json`、`"cn.furina."` 命名空间与 26.1.2 客户端 JEI `TransformCategoryDisplayMixin` 守卫），实现无附属最小环境零 Mixin 警告。
- 修复 Mekanism 附属广播兼容（`mekenergistics` 3.1.0 与 4.0 Beta、`mekanismae` 及装 ME 升级卡的原版 Mekanism）：4.x 优先使用 `isInterfaceOnly()` 过滤模式，放行 `COMBINED` 且不再误排除默认 `NONE` 模式，并为临时样板借用补齐异常回滚清理，避免索引写入失败在成员机器中残留样板。
- 修复多项附属联动边界：杜绝超算合成优化接口与闪电科技（`ae2lt`）同装时频道容量翻倍状态越界泄漏（计算退出后立即恢复基准上限）；新增 `HubTimeWheelHandoverDispatchMixin` 并补 `require = 0` 兼顾 `ae2lt` 2.1.x 与 2.2.0-alpha 物理派发；将 GuideME 换行修正与无效物品预览保护限定于本模组页面和界面；更新 1.21.1 `AE2VE 1.1.10` 剥离枢纽拆壳适配（兼容 `1.1.1`、`1.1.8`、`1.1.10`，拆壳清零当前功率并保留已支付进度）；扩展双代 `NeoECO` 多方块计算器注入并补充 `MBCalculator` 基类兜底；1.21.1 `AE2MM` 处理器派单与双代 `HubLdlibBlockUiLeaseMixin` 改为单点 `@WrapOperation` 配合完整 `ThreadLocal` 清理（`HubUselessFurnace` 改为 `remove()`）；守护 `ae2_gvt` 聚变框架绘制避免覆盖控制器。
- 新增可热重载的核心服务端配置文件 `ae2lpt-server.toml`（9 节共 45 项，全部默认值保持既有设计不变）：覆盖循环存储磁盘容量倍率与种类上限、动态循环组件配方总开关与通配排除、循环集成中枢尺寸上限与全局/分模组免蓝图强成开关、循环进刻器倍率/上限/步数与产熵、回归熵能回收发电机倍率与循环卡比例、回归熵重结晶器产出与耗熵、合成撕裂者原生工具每刻预算与软时间片、超算优化器频道加成、控制器频道数以及陨石神秘方块循环水晶掉落开关与数量范围；配置重载时自动重算频道路径与集成中枢结构。
- 扩展 `ae2lpt-world-simulator.toml`：新增每轮耗电 `energy_per_cycle_ae`（默认 `0`，正值时从已连接 ME 网络扣电）与 `[crystal_growth]` 细化配置（独立产出倍率、默认 `0.0` 的 `degrade_chance`、支持 `STEP_DOWN` 与 `CONSUME` 退化模式以及 `protect_flawless` 无瑕保护）。同时修复 `WorldSimulatorBlockEntity` 在断电后恢复供电时因 `isActive()` 延迟导致的停工问题，改为直接查询在线网格能源服务。
- 移除对 `data/ae2/loot_table/blocks/mysterious_cube.json` 的整文件覆写，在双代改用 NeoForge 全局战利品修改器（Global Loot Modifier），消除与其他模组或整合包的数据包碰撞，并阻断精准采集与爆炸途径白嫖循环水晶（仅普通非精准玩家破坏按配置掉落）。
- 将回归熵重结晶器的下界合金碎片转远古残骸默认产量由每 `10 mB` 熵产出 `4` 块调整为 `1` 块（催化剂继续保留，可在 `ae2lpt-server.toml` 的 `[recrystallizer].ancient_debris_output_count` 中自由调整）。
- 新增方块与方块实体双标签 `#ae2lpt:loop_ticker_blacklist`（内置默认空），整合包作者无需写代码即可禁止指定机器、母岩、反应堆或作物被循环进刻器方块及线缆部件加速。
- 将合成撕裂者原生回调单配方续传每刻上限由硬编码 `1024` 次提升为可配置的 `native_tool_ops_per_tick = 65536`（可选配合 `native_tool_max_tick_millis` 软时间片，默认 `0` 不截断），解决动态或附魔大单在 `1025` 次处跨 tick 拆分的问题。
- 提升循环工厂编辑器易用性与本地化完整度：`FactoryEditorScreen` 新增 `Ctrl+S` 快捷保存并按消息类别着色反馈（`FactoryMessages.isError`），双代补齐 14 条遗漏本地化的工厂/SFM 编译与交互错误提示，并同步更新中英文 GuideME 页面与 `README.md`。

## 0.1.11

### English

- Added AE2MM (`Applied:MoreMachines`, `ae2mm` 1.7) compatibility on Minecraft 1.21.1: `ae2mm:ae_reactors_fuelrod` accepts Loop Processors, the Loop Integration Hub forces all five multiblocks without external blueprints (AE Universal Factory, AE Reactor when `bigreactors` is loaded, AE Energy Hub, AE Immersive Tower, and AE Mystic Projection Platform when `occultism` is loaded) with exclusive upgrade/display assignment and chunk leases clamped strictly to the hub footprint, and the Loop Pattern Provider Provider binds all four pattern-slot controllers directly while hiding paired pattern assemblies when **Hide members** is enabled (both inside the hub and for native multiblocks).
- Fixed Mekanism add-on broadcasting across both generations (`mekenergistics`, vanilla Mekanism with ME upgrades, and `mekanismae`): patterns placed once in a Loop Pattern Provider Provider channel now dispatch in parallel to empty-slot members via scoped temporary borrowing (excluding `OUTPUT_INTERFACE` mode machines) without requiring duplicate patterns inside bound machines.
- Hardened Loop Integration Hub topology on both generations: filtered cross-block delegated `IActionHost` nodes in `HubNetwork.member()` and switched `Pool.refresh()` to two-phase edge deduplication (`claimed` plus existing-connection checks), preventing duplicate `GridHelper.createConnection` crashes (such as AE2MM Energy Hub upgrade screens).
- Optimized Loop Pattern Provider Provider and Loop Integration Hub hot paths across the full compatibility matrix: added O(1) direct bound-member resolution (`resolveBoundProviders`) avoiding full-grid scans during `pushPattern`, `isBusy`, `updatePatterns`, and heartbeat checks; cached reflective lookups (`ClassValue`, dimension keys, block IDs, and AE2MM upgrade helpers); deferred dispatch-cursor `saveChanges()` once per server tick; skipped redundant direct pushes to empty Mekanism add-on caches; reused cached `AEProcessingPattern` references inside AE2MM dispatch scopes; added per-tick sorted assembler snapshots and equal-speed-band round-robin dispatch in `HubCrafting`; avoided full-grid scans in `Ae2mmApi.resolveActiveHost()`, replaced `hub.members().contains(...)` scans with O(1) checks in `HubOmniSequence` and `HubDataEnergistics`, and prevented stale `displaysToHub` references and phantom `ENERGY_HUB` mounts on failed claims in `HubAe2mmStructures`.
- Updated `README.md` with CurseForge description corrections and complete bilingual documentation covering Loop Pattern Provider Provider, Loop Integration Hub, Loop Wireless Bridge Core, AE2 Crystal Science, Lithium/Radium compatibility, `0.1.10-fix1` factory fixes, and corrected Omnidirectional Connector wireless-factory mounting faces.

### 简体中文

- Minecraft 1.21.1 新增 AE2MM（`Applied:MoreMachines`，`ae2mm` 1.7）兼容：`ae2mm:ae_reactors_fuelrod` 自动接受循环处理器；循环集成中枢免蓝图强制成型全部五座多方块（AE 通用工厂、装有 `bigreactors` 时的 AE 反应堆、AE 能源中枢、AE 沉浸塔、装有 `occultism` 时的 AE 神秘投影平台），升级与显示屏独占分配且自加载票据严格收敛至中枢占地；循环样板供应器供应器直接绑定四类置样板槽控制器，并在开启 **隐藏成员** 时一并隐藏其归属的样板总成（同时覆盖中枢内与原生多方块）。
- 修复双代 Mekanism 附属广播兼容（`mekenergistics`、装 ME 升级卡的原版 Mekanism、`mekanismae`）：只需在循环样板供应器供应器频道内统一放置样板即可通过作用域临时借用向空槽成员并行分发任务（自动排除 `OUTPUT_INTERFACE` 模式机器），无须往被接管机器内重复放置相同样板。
- 加固双代循环集成中枢拓扑：`HubNetwork.member()` 过滤跨方块委托的 `IActionHost` 节点，`Pool.refresh()` 改为两阶段建边去重（`claimed` 集合加既有连接检测），杜绝重复 `GridHelper.createConnection` 引发的崩溃（例如 AE2MM 能源中枢副屏）。
- 优化全兼容性矩阵下的循环样板供应器供应器与循环集成中枢热路径：新增 O(1) 绑定成员直查（`resolveBoundProviders`），避免 `pushPattern`、`isBusy`、`updatePatterns` 与心跳检查触发全网扫描；补齐反射、维度键、方块 ID 与 AE2MM 升级校验方法缓存；将派单游标 `saveChanges()` 合并为每 tick 一次；空槽 Mekanism 附属跳过必然失败的直推直入借用路径；AE2MM 派单作用域直接复用已解码的 `AEProcessingPattern`；`HubCrafting` 新增同 tick 排序装配机快照与同速区间轮询；消除 `Ae2mmApi.resolveActiveHost()` 全网遍历，将 `HubOmniSequence` 与 `HubDataEnergistics` 的 `hub.members().contains(...)` 改为 O(1) 检查，并修复 `HubAe2mmStructures` 卸块引用残留与能源中枢认领失败幽灵挂载。
- 对照 CurseForge 描述纠错并补全双语 `README.md`，补齐循环样板供应器供应器、循环集成中枢、循环无线桥接核心、AE2 水晶科技、Lithium/Radium 自动兼容、`0.1.10-fix1` 工厂修复以及全向连接器无线工厂贴面说明。

## 0.1.10-fix1

### English

- Fixed Loop Factory language edge cases: `break` inside a function declared within a loop is now scoped to loops inside that function (a function-top-level `break` stops the program like `done`) instead of jumping through the enclosing loop layout and repeating calls until the recursion limit. Tabs in comments and blank lines are ignored; indentation and code still require spaces.
- Fixed factory MUST debt overlap for concrete selectors with exclusions (`iron_ingot!gold_ingot` no longer overlaps `gold_ingot`), so ordinary `put` statements are not misclassified as debt repayment or blocked. On 1.21.1, compound machine tags such as `A&B` now expose deduplicated counts and generic transfer targets in parity with 26.1.2. When a factory network splits, a promoted owner detaches from the previous owner's shared `FactoryTags` object so disconnected networks cannot leak bindings into each other.
- Hardened factory job lifecycle and recovery: failed jobs, recipe programs that end before returning all expected outputs, and cleanly stopped jobs now leave the provider job list and move their buffered inputs/outputs and native rollback records into the durable recovery queue, freeing provider slots while `executionError` keeps reporting the failure. Item, fluid and FE native rollback records are decoded and replayed to the network's crafting-aware ME storage instead of remaining as unreplayable strings; non-AE capability records stay explicitly pending. Saved jobs now persist the real recipe output count for exact compile-time validation, while legacy saves are validated against the decoded recipe on the first attached tick and failed cleanly if invalid.
- Removed remaining factory ambiguities and blind spots: `&` remains supported for compound expressions such as `A&B`, but single binding names and quoted SFM labels containing `&` are rejected; unspecified-face capability contents now merge all available faces per resource, summing within a face and taking the maximum across faces to avoid double-counting aliased handlers.
- Fixed pattern distribution in the Loop Pattern Provider Provider: a broadcaster configured with `LOCK_UNTIL_RESULT` no longer locks itself forever after its first successful push (its members still settle their own locks, and redstone lock modes still apply). A throwing third-party provider is skipped during round-robin dispatch and busy checks instead of aborting distribution to its siblings. Channel names collapse repeated whitespace before the 48-code-point limit is applied.
- Added regression coverage for all fixes above; the full suite passes on both generations (1.21.1 451 tests, 26.1.2 441 tests, zero failures/errors/skipped).

### 简体中文

- 修复循环工厂语言边界：在循环内声明的函数中出现 `break` 时，现只作用于该函数自身内部的循环（函数顶层 `break` 等同 `done` 停止程序），不再错误跳入外层循环布局并重复调用直至递归上限。注释与空白行中的 Tab 被忽略；缩进与代码仍只允许空格。
- 修复工厂 MUST 欠额对带排除的具体选择器误重叠（`iron_ingot!gold_ingot` 不再与 `gold_ingot` 重叠），普通 `put` 不再被误判为偿还欠额而阻塞。1.21.1 的复合机器标签（如 `A&B`）现与 26.1.2 对齐，提供去重计数与通用转运目标并集。工厂网络分裂后，被提升的新 owner 会脱离旧 owner 的共享 `FactoryTags` 对象，断开网络之间不再串扰标签绑定。
- 加固工厂任务生命周期与恢复：运行报错、未返还全部预期产出即结束的配方程序以及正常停止的任务都会移出供应器任务列表，并把缓存的输入/输出及原生回滚记录送入持久恢复队列，释放槽位并由 `executionError` 持续报告失败原因。物品、流体与 FE 的原生回滚记录会被解码并重新写入网络的带合成结算 ME 存储，不再永久困在不可回放字符串中；非 AE 专属能力记录仍显式保留待处理。保存任务现记录真实配方输出数量用于精确编译期校验；旧存档在关卡附加后的首次 tick 按解码配方重新校验，非法则以明确错误失败并回收。
- 消除剩余工厂歧义与盲区：`&` 仍支持 `A&B` 等复合表达式，但单绑定名和含 `&` 的 SFM 引号标签会被拒绝；未指定面能力的内容现合并全部可用面，面内按资源求和、跨面取最大值，避免别名处理器重复计数。
- 修复循环样板供应器供应器的样板分发：配置 `LOCK_UNTIL_RESULT` 的广播器不再在首次成功推送后永久自锁（各成员仍独立结算自身锁定，红石锁模式继续生效）。抛异常的第三方供应器在轮询分发与忙碌检查中只被跳过，不再中断对同频道其他成员的分发。频道名先折叠连续空白，再应用 48 码点上限。
- 为上述全部修复补充回归测试；双代全量测试通过（1.21.1 451 项、26.1.2 441 项，0 失败/错误/跳过）。

## 0.1.10

### English

- Added the Loop Pattern Provider Provider (`ae2lpt:loop_pattern_provider_provider`), a new ME machine that uses one network channel and 0 AE/t at idle while hosting multiple pattern channels without using extra ME channels. Each block stores its own channels, members and patterns. Create channels with **+**, rename them in place (Unicode-safe names up to 48 code points; leaving the name blank or choosing **Default** restores the numbered name), and manage members even while offline. The first member sets the provider type; advanced processing, Loop Factory and virtual patterns must use separate channels. Existing patterns constrain membership, conflicting channels pause dispatch, and removing members preserves patterns. The three-state model shows offline, online and broadcasting (held for 40 ticks after a successful pattern push).
- Pattern channels discover and add compatible providers, with unbound providers listed first and search by connected machine name, item ID or coordinates plus a target-machine name preview. Supported targets include native AE2 providers, compatibility-matrix add-on providers, multiblock assembly matrices, Mekanism ME Integration and Mek Energistics; embedded MEK providers must match the machine model, and Mek Energistics also requires the same pattern to be registered on the machine. Successive tasks are dispatched round-robin among available members. The Pattern Access Terminal reads and writes each channel separately and uses the native machine group when all members are online and point to the same known machine; otherwise the channel is identified by block position and channel name, preferring a custom name. **Hide members** removes members from other broadcasters, the terminal and supported upload lists, and ExtendedAE Plus auto-upload respects that filter. Clicking a member row opens that machine's native UI directly while the existing **[Remove]** badge keeps its unbind action.
- Added the machine's recipe, block/item models, screen assets, bilingual labels and English/Chinese GuideME page, including in-place channel renaming with automatic focus, **Save Name / Restore Default / Cancel** controls, Enter to save and Esc to exit editing. Polished and fixed the broadcaster GUI for both Minecraft generations: corrected the member-picker return button width, aligned the channel-header gear buttons as 14×14 controls, aligned the **Broadcast Channels** caption, and improved contrast for the disabled **Incompatible** badge and the **[Remove]** badge.
- Added Just Dire Things goo-spreading support to the Loop World Crafting Simulator. Goo blocks act as retained catalysts; the matching-tier food is fuel consumed once per settlement round, not once per converted block. Higher-tier goo can run lower-tier recipes, and each plan converts as many batches as the stored materials allow. Ore-forming blocks yield four raw items (for example, one Iron Block becomes four Raw Ferricore), while other outputs convert 1:1. With Just Dyna Things installed, FE-powered goo skips food and consumes 10 mB of Poincaré Recurrence Entropy per converted block.
- Added the four fluid-block goo-spread recipes to the Loop World Crafting Simulator: unrefined T2/T3/T4 fuel sources convert 1,000 mB per batch into the matching refined fuel, and unstable portal fluid converts 1,000 mB per batch into portal fluid. The tier-qualified goo catalyst is retained and the matching food is consumed as fuel once per settlement round. Existing fluid-drop recipe conversion remains supported.
- Added crystal growth recipes to the Loop World Crafting Simulator for the budding blocks supplied by installed compatibility-matrix mods. Each family plan consumes a fixed 1,000 mB of water as fuel per round regardless of batch count. Each budding block is a retained per-batch catalyst that supports one batch per round and keeps its current grade. Batches yield the base drops of breaking the matching mature crystal cluster without Silk Touch or Fortune, never the cluster block itself: vanilla quartz and ExtendedAE entro each yield 4 certus quartz/entro crystals, ExtendedAE Plus lattra and Lightning Tech overload and Neo ECO energized each yield 4 crystals, Neo ECO Prototype grette yields 2 (guaranteed from its 2–4 drop), Data Energistics yields 1 data dust, Gravity Tech yields 1 paradox crystal, and OmniSequence yields 3 star marrow crystals.
- Added concrete solidification recipes for all 16 concrete colors to the Loop World Crafting Simulator. Each color is an independent plan: the matching concrete powder is consumed as a raw material at the batch multiplier, while 1,000 mB of water is consumed as fuel once per settlement round. Each settlement produces the same count of matching concrete and returns exactly the same 1,000 mB of water once, so water is never multiplied by batches or created beyond the returned input.
- Added the `ae2lpt:lava_renewal` recipe to the Loop World Crafting Simulator: one Pointed Dripstone and one Cauldron are shared catalysts that are never consumed, while 1,000 mB of lava is consumed as a raw material per batch to produce 1,250 mB of lava per batch. The recipe has no item output.
- Changed the Poincaré Recurrence Entropy immersion recipe: one AE2 Matter Ball (`ae2:matter_ball`) now produces four Singularities (`ae2:singularity`) both in world interaction (immersed in an entropy source block) and in the World Crafting Simulator (one matter ball plus 1,000 mB of entropy), replacing the old Singularity-for-64-Singularities recipe. Singularities no longer react with entropy sources. English and Chinese descriptions, JEI/EMI and GuideME pages were updated.
- Refactored Loop World Crafting Simulator inputs into three explicit roles shared by item slots and the fluid tank: raw materials are consumed at the batch multiplier (per-batch amount × resolved batches); fuel is consumed once at a fixed amount per settlement round regardless of batch count; catalysts are required but never consumed, either shared per plan or counted per batch like budding blocks. Goo food, concrete and crystal-growth water, TNT/Tiny TNT in AE2 explosion transforms and Gravity Tech explosions, and Overload TNT in its Mysterious Cell recipe are fuel. All existing recipes were migrated to this model.
- Recipe discovery in the Loop World Crafting Simulator now follows the live recipe manager, so datapack or modpack-injected, replaced or removed goo recipes update after a recipe reload, including inputs, tags, outputs and tier requirements; common injected raw-ore outputs are inferred from registered raw items. Tier requirement 0 or negative is allowed for any goo. Each processing cycle also allocates every non-conflicting recipe in parallel using remaining stock, retained catalysts and visible output capacity, and splits contested input fluids fairly between viable recipes under Direct ME Network Access.
- Direct ME Network Access now delivers each due plan's products straight into ME storage in the same tick as ingredient restocking and processing; accepted products bypass the visible output slots and pending queue, so a 1-tick cycle with four Speed Cards keeps producing without output stalls. Rejected overflow enters the pending queue, which retries ME first, then allowed active-output faces, then visible slots, and pauses the next batch until cleared. A failed special-result preparation rolls back only that plan. Direct output uses AE2's crafting-aware storage inventory, so waiting crafting CPU pattern tasks settle from simulator products.
- Verified and covered the simulator's accelerated tick path: with Direct ME and preset stock, four Speed Cards (1-tick cycle) complete preset pull → process → output once per normal tick and once per each extra Loop Tick Accelerator tick. With fewer Speed Cards, normal and accelerated calls accumulate work until a cycle completes and settle pull → process → output in that call without losing progress.
- Added an input-rules button to the Loop World Crafting Simulator's left toolbar and added the same rules to the input tank tooltip, in English and Chinese, explaining raw materials (batch multiplier), fuel (fixed once per settlement round) and catalysts (never consumed).
- JEI and EMI now display each recipe's declared fluid output amount instead of a hard-coded 1,000 mB, so the lava-renewal output is shown as 1,250 mB while existing recipes keep their declared amounts.
- Restored the missing Inscriber and Explosion Transformation JEI recipe categories on 26.1.2, including their recipes, catalysts and English/Chinese labels.
- Recipe discovery now safely skips recipe holders whose recipe type is not registered in the vanilla recipe-type registry, preventing a server tick crash when a larger modpack exposes such recipes.
- Fixed compatibility with Lithium and Radium fluid-flow optimizations on both Minecraft generations by disabling only the `mixin.block.fluid.flow` option through mod metadata, including the legacy per-mod table required by older Radium on 1.21.1. This prevents the startup fluid-mixin collision while preserving upward entropy flow and all other optimizations; no dependency on Lithium or Radium was added.
- Completed and synchronized the English and Simplified Chinese GuideME documentation for the Loop World Crafting Simulator (new recipes, three input roles, concrete, crystal drops, goo spreading and fluid conversion, lava renewal, direct ME output, acceleration behavior, upgrades and recipe viewer) and for opening channel-member native UIs. Updated the compatibility matrix and related documentation for Just Dire Things and the new crystal-growth coverage.

### 简体中文

- 新增机器 `ae2lpt:loop_pattern_provider_provider`（循环样板供应器供应器）：占用 1 个 ME 网络频道，待机功耗 0 AE/t，内部可承载多个样板频道而不额外占用 ME 频道。每台机器独立保存自己的频道、成员与样板。点击 **+** 新建频道，可在管理频道页面原位重命名（按 Unicode 码点安全截断，最长 48 码点；留空或点击**恢复默认**可还原编号名），并可在离线状态下管理成员。首名成员决定供应器类型；高级加工、循环工厂与虚相样板必须分频道使用。已有样板会约束可加入成员，冲突频道暂停派单，移除成员不会丢失样板。三态模型分别显示离线、在线与广播中（成功推送样板后保持广播状态 40 tick）。
- 样板频道可发现并添加兼容的供应器：未接入的供应器排在前面，支持按所连机器名、物品 ID 或坐标搜索，并显示目标机器名预览。支持的目标包括原版 AE2 供应器、兼容性矩阵中的附属供应器、多方块装配矩阵、Mekanism ME Integration 与 Mek Energistics；嵌入式 MEK 供应器必须与机器型号匹配，Mek Energistics 还要求机器注册有相同样板。连续任务会轮询分派给可用成员。样板访问终端按频道分别读写，并在全部成员在线且指向同一已知机器时使用原生机器分组；否则以本机位置与频道名标识频道，优先显示自定义名称。**隐藏成员**会把成员从其他广播器、终端和受支持的自动上传列表中隐藏，ExtendedAE Plus 自动上传遵循该过滤。点击成员行可直接打开对应机器的原生界面，右侧现有 **[移除]** 徽章继续执行解绑。
- 新增该机器的配方、方块/物品模型、界面资源、双语标签与中英文 GuideME 页面，包括带自动聚焦的原位频道重命名及**保存名称 / 恢复默认 / 取消**控件，支持 Enter 保存、Esc 退出编辑。双代界面润色与修复：修正成员选择页返回按钮宽度溢出，将频道标题栏齿轮统一为 14×14 对齐按钮，校正 **广播频道** 标题位置，并提升禁用态 **不兼容** 与 **[移除]** 徽章的对比度。
- 循环世界合成模拟器新增 Just Dire Things 凝胶蔓延兼容。凝胶方块为保留型催化剂；对应等级食物是燃料，每轮结算只消耗 1 个，不随转化方块或批次数倍增。高等级凝胶可执行低等级配方，每个计划按库存尽可能结算多批。成矿方块每批产出 4 个粗材料（例如 1 个铁块转为 4 个粗核源铁），其余输出按 1:1 转化。安装 Just Dyna Things 时，FE 凝胶不消耗食物，改为每转化一个方块消耗 10 mB 庞加莱回归熵。
- 循环世界合成模拟器新增 4 条凝胶蔓延流体源块配方：未精炼 T2/T3/T4 燃料源每批将 1,000 mB 转化为对应精炼燃料，不稳定传送门流体每批将 1,000 mB 转化为传送门流体。达标等级的凝胶催化剂保留，对应等级食物作为燃料每轮结算只消耗 1 个。原有流体滴落配方转化保持可用。
- 为兼容性矩阵模组提供的母岩新增水晶生长配方。每个家族计划每轮固定消耗 1,000 mB 水作为燃料，不随批次数倍增。每件母岩是保留型每批催化剂，本轮支撑 1 批并保持当前等级。每批产出对应成熟水晶簇被普通破坏后的基础掉落物（不附精准采集或时运，不产出晶簇方块本身）：原版赛特斯与 ExtendedAE 恩特罗各产出 4 个对应水晶，ExtendedAE Plus 莱卓罗、闪电科技过载与 Neo ECO 盈能各产出 4 个对应水晶，Neo ECO Prototype 格里特产出 2 个（原 2–4 个，取保底），数据能源产出 1 个数据尘，引力科技产出 1 个悖论水晶，万象构序产出 3 个星髓水晶。
- 为全部 16 种混凝土颜色新增混凝土固化配方。每种颜色是独立计划：同色混凝土粉末作为原材料按批整倍率消耗，1,000 mB 水作为燃料每轮结算只消耗一次；每轮产出等量同色混凝土，并只返还同样的 1,000 mB 水一次，水不会随批次数倍增，也不会额外生水。
- 新增 `ae2lpt:lava_renewal` 岩浆再生配方：1 个滴水石锥与 1 个炼药锅为共享型不消耗催化剂；每批消耗 1,000 mB 岩浆作为原材料，产出 1,250 mB 岩浆。配方没有物品产出。
- 庞加莱回归熵浸入配方改为：1 个 AE2 物质球（`ae2:matter_ball`）在世界上投入回归熵源方块、或在循环世界合成模拟器中配合 1,000 mB 回归熵，均产出 4 个奇点（`ae2:singularity`），取代旧「奇点换 64 奇点」配方；奇点不再与回归熵源发生反应。英中描述、JEI/EMI 与 GuideME 已同步更新。
- 循环世界合成模拟器投入模型重构为物品槽与流体槽共用的三类显式角色：原材料按批整倍率消耗（每批用量 × 本轮批次数）；燃料每个计划每次结算只消耗一次固定量，不随批次数倍增；催化剂只要求存在、永不消耗，分为共享型与每批型（如母岩）。凝胶食物、混凝土与水晶生长用水、AE2 爆炸转化与引力科技爆炸中的 TNT/迷你 TNT、过载 TNT 神秘元件配方中的过载 TNT 均为燃料。全部既有配方已迁移。
- 循环世界合成模拟器的配方发现改为跟随实时配方管理器：数据包或整合包注入、替换、删除的凝胶配方在重载后更新输入、标签、输出与等级要求，常见注入粗矿输出按已注册粗矿物品自动推断；等级需求为 0 或负数时任意凝胶可执行。每个处理周期会按剩余库存、保留型催化剂与可见输出容量并行分配所有互不冲突的配方；开启直接与 ME 网络交互时，多个可用配方争用的输入流体按批量公平分配。
- 开启直接与 ME 网络交互时，每个到期计划在补料与加工的同一次 tick 内把产物直接送入 ME 存储，成功入库的产物不经过可见输出槽和待输出队列，四张加速卡的 1 tick 周期也能连续产出而不被输出阻塞。ME 拒收的余量进入待输出队列，按「ME → 允许的主动输出面 → 可见槽/罐」重试，清空前暂停下一批。特殊产物准备失败只回滚该计划。直连输出使用 AE2 带合成结算能力的存储清单，等待中的合成 CPU 样板任务可由此完成。
- 已实机验证并纳入契约测试模拟器的加速 tick 路径：开启直接 ME 与预设缓存时，四张加速卡（周期 1 tick）在每个正常 tick 和每次循环进刻器追加 tick 都各完成一次完整的预设拉取 → 处理 → 输出；使用较少加速卡时，正常调用与追加调用累积同一进度，达到周期的那次调用内完成拉取 → 处理 → 输出且不丢进度。
- 在循环世界合成模拟器左侧工具栏新增投入规则按钮，并在输入流体槽悬浮提示追加同一组规则（中英双语），写明原材料（按批整倍率）、燃料（每轮结算固定一次）与催化剂（永不消耗）。
- JEI 与 EMI 改为显示配方声明的实际流体输出量，不再写死 1,000 mB：岩浆再生产出显示为 1,250 mB，既有配方保持各自声明量。
- 26.1.2 补回缺失的压印器（Inscriber）与爆炸转化（Explosion Transformation）JEI 配方分类及对应配方、催化剂与英中标签。
- 配方发现会安全跳过配方类型未注册在原版配方类型注册表中的配方持有者，避免整合包暴露此类配方时发生服务端 tick 崩溃。
- 修复与 Lithium、Radium 流体流优化的兼容性：两代均通过模组元数据仅关闭 `mixin.block.fluid.flow` 选项，1.21.1 同时写入旧版 Radium 所需的逐模组配置表。这避免了启动时流体 Mixin 冲突，同时保留回归熵向上流动及其他全部优化；未新增对 Lithium 或 Radium 的依赖。
- 补全并同步循环世界合成模拟器的中英文 GuideME 指南（新配方、三类投入、混凝土、水晶掉落、凝胶蔓延与流体转化、岩浆再生、直连 ME 输出、加速行为、升级与配方查看）以及频道成员行打开原生界面的说明；同步更新兼容性矩阵及 Just Dire Things、新水晶家族相关的文档。

## 0.1.9

### English

- Added a visual block editor for Loop Factory patterns on Minecraft 1.21.1 and 26.1.2. Switch between the Blocks and Code tabs above the pattern editor, or right-click the gear to edit branches, loops, functions and nested conditions in the full workspace.
- In the block editor, click a block to select it and click again to return to the overview. Double-click a block or white field to edit its parameters. Hold a block and drag it onto another block to swap them, or onto a gold seam to insert it; loops move with their bodies and Esc cancels a drag. Compatible condition operands can be swapped, JEI and EMI entries can be dropped onto a single resource field, and indexed resource families cycle their icons while pausing on hover.
- Fixed Loop Factory code editor condition and trailing-comment parsing, separating `# ` comments from `#namespace:tag` resource tags. Multi-line selections keep their direction across Tab and Shift+Tab indentation, and saving code with an unrecognized resource ID reports the line number while keeping the saved program.
- Fixed the Loop Matter Condenser screen title so it displays the full machine name and preserves custom names.
- Expanded non-portable Infinite Loop Storage Cells to store exact quantities beyond `long`, up to 64 decimal digits per resource, with tooltips showing exact balances for up to four overflowed entries. On 1.21.1 with AE2 Gravity Tech installed, the same cell bridges to TwinStar big-number storage. Added dedicated nine-level bulk compression and decompression orders on the Loop Integrated CPU using paper named `pack` or `unpack` alongside an adjacent ME Drive and Crafting Ripper.
- Optimized bulk insertion performance for Loop Storage Cells on Minecraft 1.21.1 and 26.1.2. Non-portable cells mounted in a drive or compatible host defer component persistence until host save or slot access, infinite cells use a fast `long` path within standard bounds, and repeated nested-cell checks are skipped on hot writes.
- On Minecraft 1.21.1 with AE2VE (Virtual Executor) 1.1.1 installed, a formed Loop Integration Hub can house the Stellar Executor (1–8 ME Pattern Assemblies and up to 2 Dimensional Modules or Confluence Cores, with at most 1 Confluence Core per executor), Mundane Stripping Hub (1–2 ME Stripping Hatches and up to 1 of each stripping module), Starweb Controller, and Celestial Starweb Controller (paired with a same-owner Starweb Controller, sharing up to 8 ME Pattern Assemblies and Dimensional Modules). Sockets are assigned exclusively inside the hub, active or unloaded external bindings are preserved, and chunk self-loading stays within the hub footprint. Updated the bilingual GuideME pages and compatibility matrix.
- Purified Loop Crystals now render directly from the installed AE2 Crystal Science texture with the synchronized silver highlight at client resource load time, without bundling a copy of that texture.

### 简体中文

- Minecraft 1.21.1 与 26.1.2 为循环工厂样板编辑器新增可视化积木界面。可在顶部切换「积木」和「代码」页签，右键齿轮进入完整工作区编辑分支、循环、函数与嵌套条件。
- 在积木页中，单击积木选中，再次单击回到总览；双击积木或白色参数槽进行编辑；长按积木拖到另一块中央可互换，拖到金色接缝可插入，循环会连同循环体一起移动，按 Esc 取消拖动。条件中的同类操作数支持互换，可从 JEI 或 EMI 拖入条目替换单个资源槽，可索引的资源族会轮换显示图标并在悬停时暂停。
- 修复循环工厂代码编辑器的条件与行尾注释解析，明确区分 `# ` 注释与 `#namespace:tag` 资源标签。多行选区在使用 Tab 与 Shift+Tab 缩进时保留方向；保存包含未识别资源 ID 的程序时会保留已保存代码并提示核对对应行号。
- 修复循环物质聚合器界面标题，恢复显示完整机器名称并保留自定义名称。
- 非便携无限循环存储磁盘支持超过 `long` 的精确库存，每种资源最高保存 64 位十进制数，悬浮提示列出最多四种超限资源的精确数量；1.21.1 同装引力科技时接入 TwinStar 大数库存。循环集成 CPU 新增九重整链专用压缩与解压订单，搭配相邻 ME 驱动器首槽无限盘与合成撕裂者，手持改名纸 `pack` 或 `unpack` 即可一次结算原料、产物与回归熵。
- 优化 Minecraft 1.21.1 与 26.1.2 循环存储磁盘的批量写入性能：位于驱动器等宿主内的非便携磁盘改为按宿主保存或读取时机延迟落盘，无限盘在常规 `long` 数量区间走零 `BigInteger` 快路径，并减少热路径上的重复嵌套盘检查。
- 在 Minecraft 1.21.1 同装虚相科技（AE2VE 1.1.1）时，循环集成中枢免蓝图支持虚相视界中枢（1–8 个虚相 ME 样板总成、最多 2 个升维核心/虚质汇流核心且每台最多 1 个虚质汇流核心）、凡尘剥离枢纽（1–2 个 ME 凡尘回流总成及四种剥离模块各最多 1 个）、星网主控与穹宇星网主控（需与同一所有者的星网主控配对，共用最多 8 个虚相 ME 样板总成与升维核心）。实体槽位在中枢内按最近位置独占分配，不抢占外部活跃或未加载结构的绑定，自加载范围收敛至中枢自身所在区块，并同步更新中英文 GuideME 指南与兼容性模组矩阵。
- 纯净循环水晶改为在客户端资源加载时直接引用已安装的 AE2 Crystal Science 贴图并叠加同步灰白扫光，不再随包附带第三方贴图副本。

## 0.1.8

### English

- Added the Recurrence Entropy Recrystallizer. Each Netherite Scrap acts as a reusable catalyst for four Ancient Debris at a cost of 10 mB of Poincaré Recurrence Entropy. A full stack of 64 scraps produces 256 Ancient Debris for 640 mB.
- The recrystallizer also consumes 1 mB of entropy and one block per random ore. Stone and Cobblestone yield regular ores. Deepslate and Cobbled Deepslate yield deepslate ores. Both pools include diamond, emerald, iron, copper, redstone and lapis lazuli. JEI shows all three recipe groups.
- The recrystallizer has nine item outputs, separate fluid tanks and six-sided automation. It joins ME without a channel. Shift-right-click an input to set a restock target. A Crafting Card can request missing supplies. With zero to four Acceleration Cards, a cycle takes 20, 10, 5, 3 or 1 tick.
- With Direct ME Network Access online, the Loop World Crafting Simulator and recrystallizer can output more stacks and resource types per batch than their output slots hold. Each pair of Quantum Entangled Singularities gets a distinct frequency. Both machines save excess products and retry delivery before starting another batch.
- All ten Entropy Recovery Generator tiers accept one Loop Card. Each cycle returns the 2 mB of entropy it uses and generates one eighth of the power for the same number of Acceleration Cards. With ME access enabled, recovered entropy goes back to the network. The generator can reuse any rejected amount.
- With ME access enabled, generators offer their entire energy buffer for output. Generators, simulators and recrystallizers continue exporting stored products while redstone pauses production.
- Added AE2's native content and upgrade previews to all regular and portable Loop Storage Cells, including infinite tiers. The previews follow AE2's tooltip settings.
- Updated the mod icon to use the Loop Crystal.

### 简体中文

- 新增回归熵重结晶器。每个下界合金碎片可作为催化剂反复使用，每次消耗 10 mB 庞加莱回归熵，产出 4 块远古残骸。放入 64 个碎片，一批可消耗 640 mB 回归熵，产出 256 块远古残骸。
- 回归熵重结晶器还可消耗 1 mB 回归熵和一块基材，随机生成一块矿石。石头和圆石产出普通矿石，深板岩和深板岩圆石产出深层矿石。两组均包含钻石、绿宝石、铁、铜、红石和青金石。JEI 可查看全部三组配方。
- 回归熵重结晶器提供九格物品输出、独立的流体输入输出槽和六面自动化，接入 ME 不占频道。按住 Shift 右键点击输入槽可设置补货目标，安装合成卡可请求合成缺料。安装零至四张加速卡时，每轮分别需要 20、10、5、3、1 tick。
- 开启网络交互且 ME 在线时，循环世界合成模拟器和回归熵重结晶器的单批产物组数和种类可超过界面槽位限制。量子缠绕奇点每对同频、各对频率不同。两台机器会保存超出输出槽容量的余量，在下一批加工前重试输出。
- 十档回归熵能回收发电机均可安装一张循环卡。每次发电消耗 2 mB 回归熵并等量返还，发电量为相同加速卡数量下的 1/8。开启网络交互后，返还的回归熵优先送回 ME，未接收的部分可在本机循环使用。
- 开启网络交互后，发电机会尝试送出全部缓存电力。红石暂停生产时，发电机、模拟器和重结晶器仍会继续输出积压的产物。
- 全系列普通和便携循环存储磁盘接入 AE2 原生内容物及升级卡预览，包含无限档。预览遵循 AE2 的悬浮提示设置。
- 模组图标改用循环水晶。

## 0.1.7

### English

- Added Poincaré Recurrence Entropy. The fluid flows upward at twice the speed of water and gives immersed creatures Levitation for five seconds. Its pulsing greyscale palette appears in the world, inverted bucket, recipe viewer and fluid slots.
- Loop Tick Accelerators produce 1 mB of entropy per extra tick and pause acceleration when the ME network cannot accept it. Crafting Rippers produce 1 mB per recipe operation and hold one batch when their output is blocked. Immersing a Singularity in an entropy source consumes both and produces 64 Singularities, including in the World Crafting Simulator. (Changed in 0.1.10: immersing one Matter Ball now consumes the matter ball and entropy source and produces four Singularities.)
- Added Entropy Recovery Generators from 1k to 256M. Each tier uses its matching Loop Storage Core and consumes 2 mB per tick for four times its nominal tier in FE. Up to four Acceleration Cards double the output per card. Each generator has an 8,000 mB tank, a tool charging slot and an FE buffer sized for 8,000 ticks of its production rate. Six faces accept fluid and allow FE extraction. Right-click with a filled container to add fuel.
- Generators and World Crafting Simulators join ME without a channel. Active output uses enabled faces first. A generator with ME access enabled draws fuel from storage, sends power as AE, offers overflow as Applied Flux FE and keeps the remainder in its buffer. Hover over the fluid and FE gauges for exact amounts.
- World Crafting Simulators support fluid containers and remembered item or fluid stock targets. Shift-right-click a filled input to remember its contents or an empty input to clear its target. Empty configured slots show the resource and target amount. A Crafting Card enables crafting requests. With four Acceleration Cards and available stock and output space, ME refill, crafting and output can complete in one tick.
- Loop Factory code now supports `touch` and `hit` for right- and left-click interactions. Use `using … in …` to take an item from a named container, and optionally add `holding` with one or more keys joined by `&`. The bilingual GuideME explains the syntax.
- Added the Loop Circuit Board and Loop Processor. The Inscriber uses an Engineering Press above a Loop Crystal and a Logic Press below to make the board. Press the board with Redstone Dust and Printed Silicon to make the processor. The Supercomputing Crafting Optimizer Interface and Loop Factory Pattern Provider use Loop Processors. Compatible add-on machines gain corresponding production routes, including the ExtendedAE Circuit Cutter and Lightning Tech Overload Processing.
- Updated Loop Crystal items, fragments, powder, purified crystals, circuit boards and processors with animated 16×16 silver highlights. The Loop Crystal tooltip has new text.
- Added the Loop ME Controller with a 1.6 million AE buffer, Wi-Fi configuration and optional refill from stored FE. Each controller contributes 192 base channels. Any Loop ME Controller face and its selected omnidirectional link can carry the cluster's combined capacity. It follows AE2 formation rules outside a Loop Integration Hub and participates in forced formation inside the hub. Its loop symbol lights when powered.
- Added Gravity Tech to the compatibility matrix. On 1.21.1, the World Crafting Simulator supports Gravity Tech explosion and black hole conversion recipes.

### 简体中文

- 新增庞加莱回归熵。流体以水的两倍流速向上流动，给浸入的生物施加五秒漂浮。世界流体、倒置桶、配方浏览器和流体槽同步显示灰阶呼吸动画。
- 进刻器每追加一刻产出 1 mB 回归熵，ME 网络收不下时暂停加速。合成撕裂者每执行一份配方产出 1 mB，受阻时缓存单次产量。用一格回归熵源浸入一个奇点会消耗两者，并产出 64 个奇点。循环世界合成模拟器也支持这条配方。（0.1.10 已改为：浸入 1 个物质球会消耗物质球与回归熵源并产出 4 个奇点。）
- 新增 1k 至 256M 回归熵能回收发电机，配方使用对应档位的循环存储核心。每刻消耗 2 mB，产出档位数值四倍的 FE。最多四张加速卡，每张令产出翻倍。内置 8,000 mB 流体罐、工具充能槽和可容纳 8,000 刻产量的 FE 缓存。六面可被动灌装和抽电，也可手持流体容器右键灌装。
- 发电机与循环世界合成模拟器均可无频道接入 ME。主动输出优先走已启用的面。发电机开启 ME 交互后从网络取用燃料，优先转成 AE 为网络供电，溢出再尝试以 Applied Flux 的 FE Key 入库，余量留在本机。悬停流体槽或 FE 条可查看准确储量。
- 循环世界合成模拟器支持流体容器和物品、流体预设补货。Shift + 右键有内容的输入槽可设置预设，空槽执行同一操作可清除。空的预设槽显示原料虚影和数量。装有合成卡时可发起缺料合成。插满四张加速卡且库存和输出空间充足时，可同刻完成 ME 补货、合成和输出。
- 循环工厂代码支持 `touch` 右键与 `hit` 左键。可用 `using … in …` 取用指定容器的物品，并用可选的 `holding` 按住按键。多个按键用 `&` 连接。双语 GuideME 已更新语法。
- 新增循环电路板和循环处理器。工程模板与逻辑模板夹循环水晶压出循环电路板，循环电路板再与红石粉和压印硅片压成循环处理器。超算合成优化接口和循环工厂样板供应器改用循环处理器。ExtendedAE 电路切片机、闪电科技过载处理等附属机器增加对应生产路线。
- 循环水晶、碎片、粉末、纯净循环水晶、循环电路板和循环处理器采用动态灰白扫光，每帧 16×16。循环水晶新增悬停提示。
- 新增循环 ME 控制器，内置 160 万 AE 缓存，支持左栏 Wi-Fi 频道配置与可选 FE 补电。每个控制器贡献 192 个基础频道，循环 ME 控制器各面和所选全向频道均可承载所在集群的合计容量。中枢外遵循 AE2 原版成型规则，中枢内参与强制成型。通电后循环核心亮起。
- 兼容性矩阵加入引力科技。1.21.1 的循环世界合成模拟器支持引力科技爆炸与黑洞转化配方。

## 0.1.6

### English

- On Minecraft 1.21.1 and 26.1.2, each dimension of a Loop Integration Hub can be 3 to 13 blocks. Use frames on all edges and corners, and fill the faces with structural glass or supported members.
- Face members join the shared ME network and participate in multiblock formation alongside interior members. Right-click an exposed member to open its native panel.
- On Minecraft 1.21.1, the hub can form compact AE2 Gravity Tech Twin-Star Hubs, Fusion Generators and Space Elevators. Twin-Star Hubs require a Structure Port. Fusion Generators require their own Structure Port and six Gravity Constrainers. This integration was verified with Gravity Tech 21.0.0.4-beta on NeoForge 21.1.251.
- Each local or master Gravity Tech Quantum Controller contributes 192 base channels to the shared hub pool. Paired slaves relay channels from the same pool within their transfer limit.

### 简体中文

- Minecraft 1.21.1 与 26.1.2 的循环集成中枢支持长、宽、高各取 3 至 13 格。所有棱和角使用中枢框架，各面其余位置可放结构玻璃或受支持的成员。
- 面上的成员接入共享 ME 网络，与内部成员共同参与多方块强制成型。右键面上的成员可直接打开其原生面板。
- Minecraft 1.21.1 的集成中枢支持引力科技双星中枢、聚变发电机和太空电梯紧凑成型。双星中枢需要结构端口，聚变发电机需要独立结构端口和六个引力约束器。已用引力科技 21.0.0.4-beta 和 NeoForge 21.1.251 验证。
- 每块处于本地或主机模式的引力量子控制器为中枢贡献 192 个基础频道。同频从机在自身传输上限内中继共享频道。

## 0.1.5

### English

- Added the Loop Integration Hub for Minecraft 1.21.1 and 26.1.2. Build a 3×3×3 to 13×13×13 cube with Hub Frames on the edges, Hub Structural Glass on the faces, and ME members or Hub Placeholders filling the interior.
- A formed hub uses one ME channel. Built-in controllers share one channel pool across the shell; a standard ME Controller contributes 192 channels before network modifiers. Cable and receiver limits still apply.
- Compatible ME members keep their own inventories, upgrades and native menus. The member list shows 10 entries per page and skips straight to the native menu when only one member can be opened. Breaking the shell takes the hub offline without emptying its members.
- The hub combines standard AE2 crafting CPU parts and shares crafting patterns from compatible providers with internal assemblers. Processing patterns and dedicated add-on pattern slots are not pooled. Fixed cases where unformed add-on CPU or matrix parts could block an otherwise valid machine.
- Added the Loop Wireless Bridge Core. It shares named groups with Omnidirectional Connectors, transmits ME channels to matching endpoints, and keeps the member list in sync as endpoints join or leave.
- The formed hub uses a synchronized RGB outer border, data flow on the side glass and native interior lighting. The controller circuit pattern pulses only when the hub is the active network controller. Updated the bilingual in-game guide.
- Fixed the empty fluid-tank overlay in the Loop World Crafting Simulator and updated support for Lightning Tech transformation recipes. LoopTech items now appear in their own creative tab rather than the vanilla Functional Blocks tab.
- Add-on compatibility varies by version. On 1.21.1, enable AELIS automatic planning before using OmniSequence's crafting planner. On 26.1.2, the tested Neo ECO and Lightning Tech versions cannot load together; ExtendedAE Plus 1.6.3 has an upstream compatibility issue with the tested ExtendedAE versions.

### 简体中文

- Minecraft 1.21.1 与 26.1.2 新增循环集成中枢。用框架搭棱和顶角、结构玻璃填面，内部用 ME 成员或占位符填实，支持边长 3–13 格的立方体。
- 成型中枢占用 1 个 ME 频道。内置控制器汇总为壳面共享的频道池；每个普通 ME 控制器在网络修正前贡献 192 个频道。线缆和接收端仍有各自的限制。
- 兼容成员保留独立库存、升级和原生界面。成员列表每页 10 条；仅有一个可打开成员时直接进入其原生界面。拆壳只让中枢下线，不清空成员库存。
- 中枢整合原生 AE2 合成 CPU 部件，并把兼容供应器的合成样板分派给内部装配室。加工样板和附属机器的专属样板槽不参与聚合。修复了未成型的附属 CPU 或矩阵部件可能阻塞其他有效机器的问题。
- 新增循环无线桥接核心，与全向连接器共享命名组，向匹配端点传输 ME 频道，端点加入或移除时同步成员列表。
- 成型后外圈同步渐变、侧面玻璃显示数据流，内部使用原生方块光照。只有中枢实际担任在线主控时，控制器网纹才会脉动。同步更新中英文游戏内指南。
- 修复循环世界合成模拟器空流体槽的错误覆盖层，更新闪电科技转化配方适配。循环科技物品不再混入原版「功能方块」创造标签页。
- 附属兼容性因版本而异。1.21.1 使用万象构序的合成规划器前需启用 AELIS 自动规划。26.1.2 下，已测试的 Neo ECO 与闪电科技版本不能同时加载；ExtendedAE Plus 1.6.3 与已测试的 ExtendedAE 版本存在上游兼容问题。

## 0.1.4

### English

- Added the Loop World Crafting Simulator for Minecraft 1.21.1 and 26.1.2. It runs without power and does not join an ME network. It has nine item input slots, one item output, and two 8,000 mB tanks.
- Any face accepts ingredients and allows extraction of finished products. The Active Output switch sends items and fluids to adjacent devices through the enabled faces; it does not pull ingredients. Double-right-click a fluid tank with an empty cursor to empty that tank.
- Supports AE2 explosion and immersion recipes, including the Infinite Loop Storage Cell. With the relevant add-ons installed, the simulator also supports Just Dire Things fluid conversions, AE2 Lightning Tech strike recipes, and the Overload TNT Mysterious Cell interaction.
- Four upgrade slots accept Acceleration Cards (20, 10, 5, 3, or 1 tick per cycle) and Capacity Cards (double each slot and tank per card). Imported recipes appear in JEI and EMI. Server owners can filter recipes by ID, namespace or recipe type.
- Added an AE2-style vertical progress meter, an in-game GuideME page, and a gray-white case with a plain top. The front indicator lights only while crafting.
- Fixed the Crafting Ripper failing to open with ExtendedAE Plus installed on Minecraft 1.21.1 and 26.1.2.
- On Minecraft 26.1.2, the Loop Factory editor accepts item and fluid IDs dragged from compatible EMI builds.

### 简体中文

- Minecraft 1.21.1 与 26.1.2 新增循环世界合成模拟器。不接入 ME 网络，无需供电。机器有九个物品输入格、一个物品输出格和两个 8,000 mB 流体槽。
- 六面都允许被动输入原料、抽取产物。开启主动输出后，机器从启用的面向相邻设备推送物品和流体，不会主动拉取原料。鼠标光标未携带物品时右键双击流体槽，可清空该槽。
- 支持 AE2 爆炸与浸入配方，包括无限循环存储磁盘。安装相应附属后，还支持 Just Dire Things 流体转换、AE2 闪电科技雷劈配方，以及过载 TNT 的神秘元件反应。
- 四个升级槽支持加速卡和容量卡。加速卡可将周期从 20 tick 缩至 10、5、3、1 tick；每张容量卡让各槽容量翻倍。可在 JEI 和 EMI 查看导入配方。服务端可按 ID、命名空间或配方类型筛选。
- 新增 AE2 风格的竖向进度条、GuideME 游戏内机器说明和灰白素顶机壳。正面状态灯仅在加工时亮起。
- 修复 Minecraft 1.21.1 与 26.1.2 安装 ExtendedAE Plus 后合成撕裂者无法打开的问题。
- Minecraft 26.1.2 的循环工厂编辑器可从兼容的 EMI 版本拖入物品和流体 ID。

## 0.1.3

### English

- Fixed Applied Flux Induction Cards in both Loop Tick Accelerator forms on Minecraft 1.21.1 and 26.1.2. With a card installed, the accelerator draws power from the ME network and sends FE once per server tick to the adjacent machine. The machine must accept FE on the face touching the block’s green face or the cable part’s mounting face. The conversion uses AE2’s energy rate. The ME supply and the receiver’s FE interface determine how much energy is delivered.
- Loop Tick Accelerator blocks and cable parts can now accelerate other accelerators. Rates add when several accelerators aim at the same target. In a chain, each activation applies the downstream accelerator’s configured rate. A chain stops following a path when it reaches an accelerator already on that path. Each initial activation is limited to 8,192 target steps to protect server performance.

### 简体中文

- 修复 Minecraft 1.21.1 和 26.1.2 中两种循环进刻器的 Applied Flux 感应卡。装卡后，进刻器每个服务端刻从 ME 网络取电，按 AE2 的能量换算率向相邻机器输出 FE。接收面须贴着方块的绿色面或线缆部件的安装面。实际输出量取决于 ME 的可用电量和目标机器的 FE 接收能力。
- 循环进刻器方块和线缆部件现在可以加速其他进刻器。多台对准同一目标时，追加次数相加。串联时，下游进刻器每次被激活都按自身设置的倍率执行。同一路径再次遇到已经过的进刻器时，该路径停止。每次初始激活最多执行 8,192 个目标步骤，以保护服务端性能。

## 0.1.2

### English

- Added the Loop Integrated CPU for Minecraft 1.21.1 and 26.1.2. It uses gray-white AE2 crafting unit textures and a 20-slot layout with two banks. Use the top-right tab to open the native crafting status.
- Item cells provide the same crafting storage as the matching AE2 storage unit. A 1k item cell provides 1,024 bytes. Fluid cells add one co-processor per 256 rated bytes. Loop cells and Quantum Omni cells contribute to both totals. A 1M Loop cell contributes four times as much as a 256k cell to each total. An Infinite Loop Storage Cell provides unlimited crafting storage and co-processor capacity.
- Craft the Loop Integrated CPU with iron ingots in the corners, Loop Crystals at top center and both sides of the middle row, an AE2 Crafting Unit in the center, and an ME Drive at bottom center.
- With Applied Flux installed, both Loop Tick Accelerator forms accept one Induction Card. The block's green face and the cable part's mounting face can receive Forge Energy to power the ME network, up to 2,147,483,647 FE per tick per port.

### 简体中文

- Minecraft 1.21.1 与 26.1.2 新增循环集成 CPU。它采用灰白色 AE2 合成单元材质，界面分两组共 20 个磁盘槽。点击右上角标签可打开原生合成状态。
- 物品盘提供与同档 AE2 合成存储单元等额的容量，1k 物品盘提供 1,024 字节。流体盘每 256 标称字节提供一个协处理器。循环盘和 Quantum Omni 量子盘同时贡献两项数值。1M 循环盘的两项贡献均为 256k 循环盘的四倍。一张无限循环存储磁盘可提供无限合成存储和协处理能力。
- 合成循环集成 CPU 时，四角放铁锭，上中、左中、右中放循环水晶，正中放 AE2 合成单元，下中放 ME 磁盘驱动器。
- 安装 Applied Flux 后，两种循环进刻器各可装一张感应卡。方块从绿色面输入 FE，线缆部件从安装面输入 FE，为 ME 网络供电。每个端口每刻上限为 2,147,483,647 FE。

## 0.1.1

### English

- Minecraft 26.1.2: Fixed a client crash when resizing a window with Just Enough Items and Just Enough Filters visible in the Handheld Loop Factory Encoder or another inventory screen. Invalid item previews are skipped; normal previews are unchanged.
- Minecraft 1.21.1: Version alignment only. This release has no gameplay changes on 1.21.1.

### 简体中文

- Minecraft 26.1.2：修复同时启用 JEI 和 Just Enough Filters 时，在手持循环工厂编码器等容器界面调整窗口大小可能导致客户端崩溃的问题。现在会跳过尺寸无效的物品预览，正常预览不受影响。
- Minecraft 1.21.1：仅同步版本号，本版无玩法变更。

## 0.1.0

### English

- Renamed the mod to AE2 LoopTech. Existing worlds can load the old block, item and encoded-recipe IDs.
- Reworked the Loop Tick Accelerator into a full block with a green face that can point in all six directions. The cable part now opens its settings and accelerates the adjacent block it faces. Multiple accelerators aimed at one target add their rates.
- Craft the block accelerator with a clock in the center and a Loop Crystal in each corner. Craft either form alone to switch between the block and cable part.
- Powered controllerless ME networks can run LoopTech machines within AE2's channel limits. The Loop Matter Condenser processes matching items every server tick.
- With AE2 Crystal Science, grow Loop Crystal Seeds into Purified Loop Crystals. Both crystal forms work in Loop Crystal recipes, including mixed crystal blocks. JEI shows seed growth and the supported crystal processing recipes.
- Added missing bilingual G-key guide entries and JEI views for portable cell disassembly. Added the missing Inscriber and explosion transformation views on Minecraft 1.21.1.
- Redrew the handheld factory encoder as a 16×16 sprite with beveled corners. The Omnidirectional Connector has a shorter name, and the creative tab shows the full mod name in the selected language.

### 简体中文

- 模组更名为「应用能源：循环科技」。旧存档中的方块、物品及已编码配方仍可通过旧 ID 读取。
- 循环进刻器方块为完整立方体，绿色加速面支持六向旋转。线缆部件可以打开设置，并加速朝向的相邻方块。多台进刻器对准同一目标时，追加次数相加。
- 方块进刻器的合成配方为中心放时钟、四角放循环水晶。将进刻器单独放入合成格，可在方块和线缆部件之间互换。
- 有电的无控制器 ME 网络也能运行循环科技设备，设备遵循 AE2 的频道上限。循环物质聚合器每个服务端刻处理符合筛选条件的物品。
- 安装水晶科技后，循环水晶种子可长成高纯循环水晶。普通和高纯循环水晶可混用于消耗循环水晶的配方，包括合成水晶块。JEI 显示种子生长与受支持的水晶加工配方。
- 补齐中英文 G 键指南入口及便携循环磁盘拆解的 JEI 页面。Minecraft 1.21.1 补充压印和爆炸转化的 JEI 页面。
- 手持工厂样板编码终端改为带倒角的 16×16 贴图。全向连接器使用简洁名称，创造模式标签按游戏语言显示完整模组名。

## 0.0.8

### English

- The loop card no longer locks the ripper's pattern directory: manual and third-party uploads, including ECO and EAEP, keep working with the card installed, while patterns already in the directory are never overwritten.
- Added a deployment section to the in-game guide describing the wireless factory network structure, its placement rules and the channel and tagging boundaries.
- Reworked the Loop Factory network terminal model: hand-drawn side and back textures, with the bottom reusing the top.

### 简体中文

- 循环卡不再锁定撕裂者的样板目录：装卡状态下手动与第三方上传（含 ECO、EAEP）照常写入，目录里已有的样板不会被覆盖。
- 游戏内指导书新增部署章节，说明无线工厂网络结构、放置规则以及频道与打标签的边界。
- 重做循环工厂网络终端模型：侧面与背面使用手绘贴图，底面复用顶面。
## 0.0.7

### English

- Added the Loop Factory wireless structure: an omnidirectional connector whose base face rests on a Loop Factory network terminal's top face, or on a factory pattern provider's subnet face, joins the selected channel to that machine. The channel carries only the machine's main AE network, and a provider's subnet never joins it. The structure alone also extends the factory network to the connector's chunk, so machines there can be discovered and tagged without selecting a channel.
- Factory terminals and factory pattern providers never join a network wirelessly: they must be cabled, and a connector mounted on one never wires its base face into that machine. Every other block in the chunk stays discoverable and taggable, and nothing is scanned, joined or moved before a tag binds a machine.
- Added a white ring particle that orbits inside the connector's own block while the structure is formed, aligned with the base face normal and completing a full circle.
- Factory tags are now one store per factory network: a tag marked on one terminal is the same tag on every other terminal of that network, and saving a pattern no longer unbinds the tags another pattern of the same provider declares.
- Reworked the Loop Factory network terminal model: the front and top keep their textures, the sides use a striped texture, the back has its own texture, and the bottom reuses the top.
- Removed a stray README file from the shipped item texture folder that made Minecraft report an invalid datapack path.

### 简体中文

- 新增循环工厂无线结构：全向连接器基座面贴在循环工厂网络终端顶面，或贴在工厂样板供应器的子网（朝向）面时，把所选频道与该机器相连。频道只承载机器的主网，供应器子网永远不接入；同时结构本身把工厂网络扩展到连接器所在区块，不选频道也能被该网络发现并打标签。
- 工厂终端与工厂样板供应器永远不通过无线接入：必须接线，压在其上的连接器也不会把基座面接进该机器。区块内其余方块保持可发现、可打标签；打标签之前不扫描、不入网、不搬运任何物品。
- 结构成型时，连接器在自身单方块内显示白色环绕粒子，环绕平面与基座法线对齐并完整绕行一周。
- 工厂标签改为每个工厂网络一份：在一个终端标记的 tag，同网络其他终端看到同一份绑定；保存一个样板不再解绑同一供应器里其他样板声明的同名 tag。
- 重做循环工厂网络终端模型：正面与顶面保留原贴图，侧面使用条纹贴图，背面使用独立贴图，底面复用顶面。
- 删除物品贴图目录里误入的 README 文件，Minecraft 不再报告无效数据包路径。

## 0.0.6

### English

- Added private and public omnidirectional connector channels: creation picks the visibility, public channels are visible to every player, private channels only to their creator, and channels saved before this release load as public.
- Added AE2's native lock toggle to the connector screen; the channel list, its paging, the selected-channel line and the join action only ever use channels the current player can see, and the server re-checks every selection.
- Changed the Crafting Ripper to draw no idle power and charge no AE for a whole-chain rip; it is treated as infinite parallel crafting, so a chain commits in one tick regardless of the CPU's co-processors.
- Made the ripper's pattern slots safe for pattern upload and migration by other AE2 addons: a slot index past a shrunk tail row grows the library back instead of failing, unsupported patterns are returned instead of stored, and accepted patterns are advertised in the same server tick.
- Added an optional Thunderbolt bridge so the supercomputer's single channel doubling also reaches AE2 Lightning Tech overloaded and advanced overloaded controllers; the bridge applies nothing when that mod is absent.
- Changed the Crafting Ripper recipe to use a 256M Loop Storage Core instead of the 4M core.
- Restored ordered recipes for four Loop Factory machines — network terminal, pattern provider, pattern encoding panel and handheld encoder — with exactly the same materials.
- Fixed the connector language file that failed strict JSON parsing and was skipped at runtime, which had replaced every connector string with its raw translation key.
- Fixed the ripper's pattern import button reporting an available network when the connected ME network had no power.

### 简体中文

- 全向连接器新增私有／公开频道：创建时选择可见性，公开频道对所有玩家可见，私有频道仅创建者可见；本版之前保存的频道按公开加载。
- 连接器界面新增 AE2 原生锁形开关；频道列表、翻页、当前频道行与加入动作只使用当前玩家可见的频道，服务端对每次选择二次校验。
- 合成撕裂者取消自身待机耗电，也不再收取整链合成费用；它被视为无限并行合成，整条链不受 CPU 协处理器数量限制，在一个 tick 内提交。
- 撕裂者样板槽位对其它 AE2 附属的样板上传与迁移安全：收缩后的尾部槽位索引会重新生长而非失败，不支持的样板原样返回而非写入，接收的样板在同一次服务端处理中即可见。
- 新增可选的闪电科技桥接：超算的单次频道翻倍同样作用于 AE2 闪电科技的过载与高级过载控制器；该模组不存在时不应用任何桥接。
- 合成撕裂者配方由 4M 循环存储核心改为 256M 循环存储核心。
- 四个循环工厂机器配方（网络终端、样板供应器、样板编码面板、手持编码器）恢复为有序配方，材料与数量完全不变。
- 修正连接器语言文件严格 JSON 解析失败、运行时被跳过的问题：此前界面上所有连接器文案都退化成原始翻译键。
- 修正撕裂者在所连 ME 网络无电时，样板导入按钮仍显示网络可用的问题。

## 0.0.5

### English

- Added the Loop Factory language's lexical `channel` scopes, including function inheritance and channel-local GET quotas.
- Added terminal execution refresh on installed-code changes, pattern replacement/removal, and redstone rising edges, while preserving ordinary reload continuation.
- Added persistent recovery for buffered resources when an execution is refreshed or cancelled.
- Added recipe-aware `P1`/`P2` and `O1`/`O2` references for factory patterns, with normal AE2 recipe target previews retained when factory code is absent or invalid.
- Added complete syntax highlighting for factory and supported SFM code, including strings, resources, functions, operators, faces, recipe references, and `//` end-of-line comments; quoted slash text and existing comment forms remain supported.
- Added code-area ID insertion from the carried GUI item: ordinary items use their own ID, and containers can insert their own ID or their visible contents.
- Added optional JEI and EMI item/fluid drag insertion into the code editor.
- Improved caret, selection, wrapping, and scrolling behavior so the visible editor range matches the actual source range.
- Improved unloaded-chunk handling with resumable waits and explicit capability errors.
- Improved large logistics with compressed batches, checked signed-64-bit quantities, independent job backpressure, and recoverable partial transfers.
- Improved crafting services with persistent cyclic schedules, recipe-aware acyclic planning, container returns, byproducts, and safe fallback when a plan cannot be proven.
- Added the complete Loop Storage Cell and portable-cell families with AE2-compatible upgrades and optional Create/Mekanism recipe integrations.
- Fixed the omnidirectional connector being placed back after a single break when its linked channel isolates it from a powered network hub: the break now leaves air, and the virtual edge is removed as before.

### 简体中文

- 新增循环工厂语言的词法 `channel` 作用域，支持函数继承和通道内 GET 额度隔离。
- 新增已安装代码变化、样板替换/移除以及红石上升沿触发的终端执行刷新，并保留普通重载后的执行续点。
- 新增执行刷新或取消时的实际缓存资源持久化回收。
- 为工厂样板新增配方感知的 `P1`/`P2` 与 `O1`/`O2` 引用；工厂代码缺失或非法时仍保留普通 AE2 配方目标预览。
- 补全工厂语言和已支持 SFM 语法的代码高亮，覆盖字符串、注释、资源、函数、运算符、方向、配方引用和 `//` 行尾注释；双引号中的斜线文本及原有注释形式继续保留。
- 新增从 GUI 鼠标拿起物品向代码区填入 ID：普通物品填入本体 ID，容器可填入本体 ID 或其中可见内容。
- 新增可选 JEI 与 EMI 物品/流体拖入代码区功能。
- 修正光标、选区、自动折行和滚动，使编辑器显示范围与实际源码范围一致。
- 改进未加载区块处理，支持可恢复等待并报告明确的能力错误。
- 改进大宗物流，使用压缩批次、带检查的有符号 64 位数量、独立任务背压和可恢复的部分转运。
- 改进合成服务，支持持久化循环调度、配方感知无环规划、容器返还、副产物，以及无法证明计划时安全交回 AE2。
- 完善循环存储磁盘和便携磁盘系列，兼容 AE2 升级卡，并提供可选 Create/Mekanism 配方联动。
- 修正全向连接器在已连接频道、且拆除会使其脱离带电网络枢纽时被挡回原位的问题：现在一次破坏即留下空气，虚拟边照常移除。

## 0.0.4

### English

- Fixed automatic-catalog planning that repeatedly compressed and decompressed material without net growth. Existing compressed stock and legitimate upstream crafting routes remain usable.
- Kept supercomputing acceleration compatible with automatic recipe discovery: unused reverse recipes no longer force ordinary crafting plans to require a ring terminal; ownership follows the recipes selected for the order.
- Added the Crafting Ripper with a four-row AE2 Pattern Provider interface for crafting-table, smithing and stonecutting patterns, native provider controls and priority configuration.
- The ripper's main area contains only its 36 pattern slots; the compact native interface keeps the player inventory and upgrade controls visible at normal GUI scales.
- Fixed compressed schedules that consumed an intermediate cycle seed before running its upstream growth recipes, causing false missing-material results for complete layered jobs.
- Added whole-chain recipe preflight and one-tick execution using checked 64-bit quantities, compressed ring-terminal schedules, exact remainders and the ring terminal's seed-reserve policy. The ripper uses 5 AE/t and an additional 50 AE for each committed whole-chain rip.
- Added the Loop Card, crafted shapelessly from an Advanced Card and a Loop Crystal. Its native acceleration-card body is preserved with a circular repeat emblem.
- Installing a Loop Card in the ripper advertises automatically discovered, encodable recipes and greys out all pattern slots. Existing patterns remain removable; removing the card restores normal pattern use.
- Fixed automatic discovery skipping special and custom crafting recipes, including storage upgrades, dyeing, fireworks, books, banners and maps. Network component variants now refresh automatically; 26.1.2 also supports empty optional smithing slots and correct shapeless alternatives.
- Added native continuations for map expansion and stochastic quartz-knife durability effects. Real output identities remain private to the original CPU job, with persistent progress and one 50 AE payment; these operations are exempt from instant execution.
- Recipe discovery follows the live server recipe manager across modpack namespaces, data-pack replacements, tag changes and removal. Precise selection preserves complete components, nested NBT and numeric tag types; alternatives must assemble the exact requested result.
- Classified quartz-knife durability effects from the actual selected knife, so a substitute with random durability effects cannot enter deterministic batch execution. Preserved map transformation markers across CPU persistence and prevented completed map identities from being reused as fuzzy input aliases.
- Installing a Loop Card in a portable Loop Storage Cell enables charging its AE battery from stored FE using AE2's configured conversion and charge limits.
- Portable cells with both stored FE and positive AE charge expose their energy through NeoForge's native item energy API. Portable inventory caches refresh after external energy changes to keep stored quantities consistent.

### 简体中文

- 修复自动配方目录中反复压缩、解压材料却没有净增长而耗尽规划预算的问题；已有压缩材料与合法的上游合成路线仍可使用。
- 保持超算材料解算与自动配方发现兼容：未选中的逆向配方不再让普通合成计划强制要求环终端，按订单实际采用的配方确定服务归属。
- 新增合成撕裂者，使用四排 AE2 样板供应器界面，接受工作台、锻造台和切石机样板，并复用供应器原生控件与优先级设置。
- 撕裂者主体仅显示 36 个样板槽，紧凑界面在常用 GUI 缩放下完整保留玩家背包和升级控件。
- 修复多层合成任务中，下游配方先消耗循环种子、上游增殖配方后执行导致的材料充足却误报缺料问题。
- 新增整条合成链配方预检与一个 tick 内执行，使用带溢出检查的 64 位数量，兼容环解算终端压缩调度，精确结算返还物并遵循环终端种子保留策略。撕裂者消耗 5 AE/t，每次整链撕裂提交执行时额外消耗 50 AE。
- 新增循环卡，由高级卡与循环水晶无序合成；保留原版加速卡卡体，仅将图案替换为循环箭头。
- 为撕裂者安装循环卡后，自动发布可编码的真实配方并将全部样板槽变灰。原样板可取出，移除循环卡后恢复正常样板使用。
- 修复自动发现跳过特殊及自定义工作台配方的问题，覆盖存储升级、染色、烟火、书籍、旗帜和地图；网络组件变体自动刷新，26.1.2 同时补齐可空锻造槽与无序合成替代输入。
- 地图扩大及石英刀随机耐久效果使用原生逐步续作，真实产物身份仅关联原 CPU 任务，进度和一次 50 AE 收费共同保存；这类操作不受瞬间执行限制。
- 配方发现跟随服务端实际配方管理器，响应整合包命名空间、数据包替换、标签变更及配方删除。精准选料保留完整组件、深层 NBT 和数值标签类型，替代材料必须合成完全一致的目标产物。
- 按实际选中的石英刀识别耐久效果，避免带有随机耐久效果的替代刀具进入确定性批量执行；CPU 保存恢复保留地图变换标记，并防止已完成地图通过模糊输入别名被重复加工。
- 为便携循环存储磁盘安装循环卡后，可按 AE2 的转换比例与充能速率，将已存储的 FE 转换成自身 AE 电量。
- 同时存有 FE 与非零 AE 电量的便携磁盘通过 NeoForge 原生物品能量接口提供随身电容器能力；外部能量变化后刷新便携库存缓存，保持数量一致。

## 0.0.3

### English

- Added the complete Loop Storage Cell family: one housing, ten storage cores, ten finite universal cells, and one infinite cell.
- Added 1k through 256k cells with AE2-equivalent capacities and 63-type limits; 1M through 256M cells use a shared DISK-style total equal to 63 times the original single-type ceiling, and the infinite cell uses an unlimited aggregate pool. M and infinite cells do not show a separate type count.
- Added dynamic compatibility with every key type registered in AE2, including items, fluids, FE, mana, source, soul, and other addon keys. Optional storage addons are detected through AE2 only and are not dependencies.
- Added multi-cell spillover so a full cell routes the same key into the next compatible Loop Storage Cell instead of blocking that key on one disk.
- Added eleven portable cells covering every finite tier and the infinite tier. They reuse AE2's portable terminal, battery, charge rate, idle drain, powered insert or extract, and four upgrade slots with the same card set as AE2 portable cells: fuzzy, inverter, equal distribution, void, and energy card x2. Card hints, insertion validation, and card effects match AE2 portable behavior. Creative mode exposes empty and fully charged variants.
- Added all ordered and shapeless acquisition routes plus eleven disassembly declarations, and the exact explosion transform of 64 256M cores plus one housing for the infinite cell.
- Preserved the ten supplied core textures byte-for-byte and generated only the requested deterministic shell and cell recolors; portable layers follow each generation's native AE2 color contract.
- Kept mounted cell contents durable across grid refreshes and remounts, and kept AE2 as the only mod prerequisite in both maintained generations.
- Integrated the infinite explosion transform into AE2's native world-interaction recipe category and aggregated the 64 256M cores into one slot.

### 简体中文

- 新增完整循环存储磁盘系列：一个磁盘外壳、十个存储核心、十个有限通用磁盘和一个无限磁盘。
- 1k 至 256k 磁盘采用与 AE2 对应磁盘相同的容量和 63 种类型限制；1M 至 256M 磁盘使用总量为原单类上限 63 倍的深度磁盘式共享池，无限磁盘使用无限聚合池。M 级与无限级不单独显示种类数量。
- 自动兼容所有注册到 AE2 的存储键类型，包括物品、流体、FE、魔力、魔源、灵魂涌动及其他附属键；可选存储附属仅通过 AE2 动态识别，不作为依赖。
- 新增多磁盘溢写：同一种键在磁盘满后继续进入下一块兼容循环存储磁盘，不再被单块磁盘限制。
- 新增十一档便携磁盘，覆盖全部有限档与无限档。它们复用 AE2 的便携终端、电池、充能速率、待机耗电、通电存取，以及 AE2 便携元件相同的四格升级卡槽：模糊、反转、均衡分配、虚空、能量卡 x2。卡牌提示、准入判断与卡牌效果与 AE2 便携元件一致。创造模式提供空电与满电两种物品。
- 新增全部有序和无序获取配方、十一份拆解声明，以及精确消耗 64 个 256M 核心加一个外壳的无限磁盘爆炸转换配方。
- 十张用户提供的核心材质逐字节原样复制，只对明确要求的外壳和磁盘部分执行确定性换色。
- 便携磁盘各层遵循对应世代的 AE2 原生取色约定；磁盘内容在网格刷新与重新挂载后保持稳定。
- 两个维护版本均只将 AE2 作为模组前置。
- 将无限磁盘爆炸转换整合进 AE2 原生世界交互合成分类，并将 64 个 256M 核心聚合为一格显示。

## 0.0.2

### English

- Added the AE2LO bilingual identity: Applied Energistics 2 Lightweight Optimization / 应用能源 2 轻量优化.
- Added Loop Crystal, Loop Crystal Fragment, Loop Crystal Block, and Loop Crystal Powder, including models, bilingual names, recipes, tags, and creative-tab registration.
- Added an extra Loop Crystal drop to AE2's Mysterious Cube.
- Added Loop Crystal decomposition, recombination, shaped growth, and powder/block conversion recipes.
- Fixed cyclic planning for two-node self-growth rings, multi-recipe rings, and nested-ring schedules; added 16-node pressure coverage.
- Added independent optional Create Milling and Mekanism Crushing integrations using the common `c:gems/loop_crystal` tag. Neither external mod is required.
- Added isolated NeoForge 1.21.1 and 26.1.2 release artifacts and PCL deployment verification.

### 简体中文

- 统一 AE2LO 双语名称：Applied Energistics 2 Lightweight Optimization / 应用能源 2 轻量优化。
- 新增循环水晶、循环水晶碎片、循环水晶块和循环水晶粉，包含模型、双语名称、配方、通用标签与创造模式分类注册。
- 破坏 AE2 神秘方块时额外掉落一个循环水晶。
- 新增循环水晶分解、复合、有序增长以及水晶粉/水晶块转换配方。
- 修复双节点自增长环、多配方环和嵌套环的解算与调度，并加入 16 节点压力测试。
- 新增独立可选的机械动力磨粉和 Mekanism 粉碎兼容，统一使用 `c:gems/loop_crystal` 标签；两者均不是前置依赖。
- 新增 NeoForge 1.21.1 与 26.1.2 隔离发布产物及 PCL 部署校验。

## 0.0.1

### English

- Added the Recipe Ring Solver Terminal for cyclic AE2 crafting graphs, seed protection, compressed execution, and safe fallback.
- Added the Supercomputing Crafting Optimizer Interface for acyclic AE2 crafting plans, shared dependency optimization, and compressed dispatch.
- Added independent module ownership, version-local NeoForge adapters, Mixin takeover checks, bilingual GuideME pages, and isolated PCL instances.

### 简体中文

- 新增配方环解算终端，用于 AE2 循环合成图、种子保护、压缩执行与安全回退。
- 新增超算合成优化接口，用于 AE2 无环合成计划、共享依赖优化与压缩派发。
- 新增模块独立归属、版本专用 NeoForge 适配层、Mixin 接管校验、双语 GuideME 页面和隔离 PCL 实例。
