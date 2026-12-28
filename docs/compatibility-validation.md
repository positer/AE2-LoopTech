# 循环科技双代兼容性验收

`0.1.12` 正式版基于 `0.1.11-matrix.11` 兼容性矩阵基线并叠加 8 项整合包平衡/配置/数据包修复与双代四阶段（42/42）及工厂易用性真机验收。

循环科技 `0.1.11-matrix.11` 已完成剩余本体兼容性缺口修复（不干预任何外部模组自身冲突）、双代 **959** 项单测、最小无附属零 Mixin 警告、`ae2lt-2.2.0-alpha.3` 兼容对照、双代 `core11` 重启契约、四组专项回归、41 对（82 组）隔离矩阵及四个 PCL 实例部署回读。以下按时间倒序记录。

## matrix.11 本体兼容性修复与验收（2026-12-28）

本轮严格遵循**绝不干预外部模组之间或外部模组自身冲突**的边界，仅修复本模组（`ae2lpt`）自身的对外兼容性缺口与边界问题：

1. **可选 Mixin 配置与守卫补齐**：`1.21.1` `ae2lightoptimizer.hub-tianshu.mixins.json` 补齐 `OptionalCompatMixinPlugin` 且 `defaultRequire: 0`；`OptionalCompatMixinPlugin` 补充 `"cn.furina."` 命名空间；`tianshu` 子包 4 个 Mixin 及双代 7 个可选第三方 `@Pseudo` Mixin（每代 17 处注入点）全部补齐 `require = 0`（核心 AE2/Minecraft Mixin 保持 `require = 1`）。
2. **双代 `ae2lt` 2.1.x / 2.2.0-alpha 时间轮物理派发兼容**：`1.21.1` `HubTimeWheelProviderDispatchMixin` 补 `require = 0`（消除 `ae2lt-2.2.0-alpha.3` 移除 `tryPushPattern` 崩溃）；双代新增 `HubTimeWheelHandoverDispatchMixin`（静态 `@WrapOperation` 拦截 `ProviderHandover.push -> NeoEcoIntegration.push`）。
3. **双代 `NeoECO` 计算器方法名与基类兜底**：双代 `HubNeoEcoCalculatorMixin` 目标扩展为 4 个计算器类，且 `26.1.2` 方法名修正为 `updateMultiblockAfterNeighborChange`；双代新增 `HubNeoEcoBaseCalculatorMixin`（混入 `MBCalculator`）兜底旧版与第三方扩展子类。
4. **消除跨注入 `ThreadLocal` 与 `@Local/@Coerce` 隐患**：`Ae2mmBroadcastMysticMixin` 改用单点 `@WrapOperation`；`Ae2mmHubFactoryProcessorMixin` / `Ae2mmHubReactorProcessorMixin` 改用单点 `@WrapOperation` 配合 `Ae2mmBroadcastBridge.borrowedPatternForProcessor(this, key)` 按 `processor()` 身份匹配（首轮尝试 `@Local(argsOnly = true, ordinal = 0) @Coerce Object` 因 MixinExtras `0.5.3` 按精确类型匹配被跳过而导致 `121-core11` AE2MM 超时，改回 `processor()` 身份匹配后双厂并行与重启一次通过）；双代 `HubLdlibBlockUiLeaseMixin` 改用 `@WrapOperation` + `try/finally`；双代 `HubUselessFurnace` 改用 `IN_NATIVE_CHECK.remove()`。
5. **`26.1.2` 客户端 JEI 守卫与 `ae2_gvt 21.0.0.7` 防误绘**：`26.1.2` `TransformCategoryDisplayMixin` 移至 `client` 区、加 `@Pseudo` 与 `require = 0`，并由 `OptionalCompatMixinPlugin` 在早返回前核验 `mezz.jei.api.IModPlugin` 及两目标字段；`1.21.1` `HubGravityFusionPaintMixin` 新增 `FusionStructure.resetOldFrames` 守卫（`corner.equals(controller)` 时跳过）。
6. **单测与产物（`0.1.11-matrix.11`）**：双代新增 `OptionalCompatMixinContractTest.java`。`1.21.1` **489/489** 通过（`2,632,507 B`，SHA-256 `f0d05108276004de8563db360291e9203bf9e10acf54fa6b57d038a7fc0b57d4`）；`26.1.2` **470/470** 通过（`2,368,385 B`，SHA-256 `d7b8e9610b46564cbeed8711f7f784b59792ba6d68ae4cdde3f3e9a6ab08218e`）；合计 **959/959** 全绿。
7. **实机验收结果**：
   - `121-minimal11` / `261-minimal11`：启/重载/存盘全过，Mixin 加载警告均为 **0**（`261-minimal11` 仅 1 条离线 `Yggdrasil`）；
   - `121-ae2lt22`（`ae2lt-2.2.0-alpha.3` + `thunderbolt-2.1.0-alpha.3`）：对照与含本体均正常启停，`local=0`，`HubTimeWheel` / `InvalidInjectionException` 为 **0**，`extra_vs_control={}`；
   - 双代 `core11` + 重启契约：`121-core11`（9 成员 / 146/500 派发 / tick 1418→1538 / `AE2MM both factories shared work A=true B=true` / 拆壳重建全过）与 `261-core11`（5 成员 / 146/500 派发 / tick 368→488）均通过，0 本地报错；
   - 四组专项回归（含重启）：`121-upgraded11`（`PAYMENT_CHECK` 3/1 与 `matrix.10` 一致，`local=0`，重启仅 `ae2ve` 预期 `Preserved stripping run`）、`261-upgraded11`（`neoecoae 26.3.3` + `ldlib2 26.1.2.53`，`local=0`，首跑仅 1 条离线 `Yggdrasil`）、`121-mek4check11`（`21.1.265` + `MekEnergistics 4.0.0-beta1`，0 报错）、`121-ae2mm11`（`21.1.265` + `ExtremeReactors2 2.4.28` + `Occultism 1.228.0`，`extra=0`）；
   - 全量 41 对隔离矩阵（`pairs11.json`）：40 对正常启/重载/存盘退出，1 对 `crystal-negative` 按预期缺 `ae2wtlib/api/gui/Icon` 拒载，全部 41 对 `local=0`（4 组差集各 1 条均为离线 `Yggdrasil`）；
   - 四个 PCL 实例部署与回读：更新 `tools/compatibility-lock.json`（仅 `ae2lpt`），4 实例均通过 `verify_compatibility_matrix.py --pcl`；4 份无探针隔离客户端副本全部进世界正常关闭保存（`nonExt=0`，`26.1.2` 原生端跳过 `TransformCategoryDisplayMixin`，满配端仅 5 条已知外部 `ae2lt` `LargeFactoryDisplayRecipes` 浏览器 WARN）；2,154 个非目标文件大小与修改时间 **0 漂移**；残留 Java 进程为 0。

---

循环科技 matrix.10 修复临时样板残留和频道翻倍越界，双代 951 项单测通过，41 对兼容组合及四实例已核验。 40 对正常，一对缺库。26.1.2 大型工厂预览跳过 135 → 140 条，新增 5 条在服务端均存在。以下为历史记录。

本页对应本地候选 `0.1.11-matrix.9`（正式发布版号仍保持 `0.1.11`）。功能入口见[玩法矩阵](compatibility-matrix.md)和[撕裂者样板与大宗订单](crafting-ripper-patterns.md)。[模组清单](../tools/compatibility-lock.json)按文件名、模组 ID 与 SHA-256 分开锁定两代。附属是测试覆盖范围，不是安装本体所需的全部依赖。

## 对外兼容性边界与 matrix.9 改动

`matrix.9` 确立了**不干预外部模组自身或外部模组彼此之间冲突**的边界：

1. **移除越界外部干预代码**：删除了 `matrix.8` 中代改第三方配方格式（`AddonRecipeFormats.java` 及 `AddonRecipeFormatsTest.java`）和跳过第三方未注册方块战利品表（`OptionalSelfDropMixin.java`）的代码。保留本模组自身派生循环配方扩展（`LoopComponentRecipes.java`）、可选兼容 Mixin 插件与对其他接管者的退位逻辑。
2. **修复两处本模组对外适配缺口**：
   - `AE2VE 1.1.10` 中枢剥离拆解适配：`VirtualApi.java` 新增 `StripReset` 解析，同时兼容 `1.1.1`（`int progress`）、`1.1.8`（`runLedger` + `long actualPower`）与 `1.1.10`（`runLedger` + `StrippingRunLedger$Payment.NONE`）。
   - `Mek Energistics 4.0.0-beta1` 与 `3.1.0` 广播器适配：双代 `ExternalProviderBridge.java` 修复 `isExcludedMekMode`（4.x 优先 `isInterfaceOnly()`，3.x 回退 `isOutputInterface()`，不再误排除内置 ME 机器默认的 `NONE` 模式，且放行 `COMBINED`），并新增 `borrowMekSupportCollections` 同步借用与异常安全清理 `patternLookup` / `patternDefinitions` 集合。
3. **单测与产物（v4）**：`1.21.1` 481/481 通过（`ae2lpt-neoforge-mc1.21.1-0.1.11-matrix.9.jar`，`2,631,714 B`，SHA-256 `660e833181e124fd68f16aee6548738978f15c6ecda41a7771f1bd9eab646d05`）；`26.1.2` 461/461 通过（`ae2lpt-neoforge-mc26.1.2-0.1.11-matrix.9.jar`，`2,365,315 B`，SHA-256 `360c79a3de0c4c0bbb59716a7f5e9375ab0e411602f7252bb123f2a6e3f4b50e`）。

## 环境与结论

| Minecraft | NeoForge | AE2 | 满配 JAR 数 | 原生练习 JAR 数 | 独立组合 | 无本体对照 |
| --- | --- | --- | ---: | ---: | ---: | ---: |
| 1.21.1 | 21.1.251 | 19.2.20 | 31 | 4 | 28 | 14 |
| 26.1.2 | 26.1.2.126 | 26.1.16-beta | 17 | 4 | 13 | 4 |

两代共 59 组。57 组完成启动、重载与存盘。1.21.1 的 `crystal-negative` 有无本体均按预期缺少无线终端库的 `ae2wtlib/api/gui/Icon`。因此不能只看进程退出码。对照组只移除循环科技，保留相同的其他 JAR。AdvancedAE 自带的库不再额外安装一份。

- `matrix.6` 完成隔离矩阵、两代大宗、原生样板、工厂、化学品、退位和四个数量界面组合。该版曾在区块卸载时丢失刚补的外壳，不能用于部署。
- `matrix.7` 的 JAR 逐项对比只有广播器方块、方块实体和版本元数据三个条目不同。两代重新构建，1.21.1 通过 475 项，26.1.2 通过 458 项。两代满配重新做分发、断电重连、强制成型、保存与重启。两个已知坏档另做补壳回归。隔离及其他未改动路径保留上一轮实测版本，未把它们记作新包复跑。
- 本轮没有替换正式发布的版本号。大宗界面优先在原生练习实例中验收。满配存在其他接管 AE2 数量菜单的附属，预期本模组退位。练习实例额外带 AllTheCompressed。只用 AE2、GuideME 和循环科技也能做原版配方。

## 通用性与异常操作复测

候选 8 双代各通过 484、467 项测试。满配分发、中枢断电和补壳重启均以 8 复验。前述 59 组来自候选 6，其余模组摘要已逐项与候选 8 的锁定组比对。

- 遍历 742 份生产 Java 源文件后删掉了按配方名激活的两处格式适配。1.21.1 读取数据重组器注册编解码器字段，26.1.2 只在旧反应室类型缺失且新类型存在时转换。工程元件按原料结构扩展，保留本体及 AE2 基础配方、组件约束、条件与未知数据。两代各抽取 194、56 份相关配方。扩展后 202、61 条 JSON 逐条相等，二次加载结果稳定。
- 1.21.1 仅在物品与方块均未注册、同一模组资源包中有同名同产物配方、明确要求物品存在及未安装依赖时跳过自掉落。实包 335 项，数量来自资源。保留真实的无条件错误和数据包覆盖。
- 未安装压缩模组的新配方组使用羽毛、荧光墨囊、蜜脾，依次 7 换 4、5 换 3。两代均跨盘、跨撕裂者同刻结算并完整还原。爆裂紫颂果 6 换 5，缺 1 个时报告 1，补齐后申请 2,147,483,648 实收 2,147,483,650。额外用未知命名空间的配方，实际消耗循环处理器替代工程处理器。每代四单均核对缓存、回归熵和重启余额。
- 原生数量框实机用按钮和回车确认。修改数量解除确认，超范围等号订单与超长数字给出检查提示，切回 19 恢复原生下一页。按实际 Mixin 目标统一退位，实测闪电科技和独立第三方注入。
- 整批计算只处理能验证每个输入、成品与余物的稳定原生样板。AE2 石英刀的随机磨损需要真实回调，保留其配方类型和刀具标签适配。地图、烟火等动态数据同样需原生语义。不能由此推断任意脚本或随机配方都可安全倍乘。

## matrix.9 全量实机验收结果（2026-12-28）

全部实测产物与日志位于本地验证工作区 `archive/20261228-133346-ae2lpt-compat-matrix-full/`，均未将探针装入 PCL：

| 验收项目 | 范围与结论 | 报错与差集 |
| --- | --- | --- |
| 双代 `core9` + 重启 | 1.21.1（847 节点 / 9 成员 / 146/500 派发 / tick 1418→1538）与 26.1.2（567 节点 / 5 成员 / 146/500 派发 / tick 366→486）均通过 `verify_broadcast_restart.py` 契约 | `ae2lpt`/Mixin 报错 **0**（1.21.1 为 335 外部掉落表 + 1 `DISTXFORM` + 1 `ae2cs` 配方；26.1.2 为 2 外部 `neoecoae` 配方） |
| 全量 59 组隔离矩阵 | 1.21.1 共 42 组（28 组合 + 14 对照），26.1.2 共 17 组（13 组合 + 4 对照）：57 组正常启/重载/存盘退出，2 组 `crystal-negative` 按预期缺 `ae2wtlib/api/gui/Icon` 拒载 | 全部 59 组 `ae2lpt`/Mixin 报错 **0**；去线程号差集仅 3 行随机崩溃报告 UUID/时间戳与 1 行离线 `Yggdrasil` 超时 |
| `AE2MM 1.7 + Mekanism 10.7.19.85` JEI 客户端对照 | 无 `ae2lpt` 对照组与含 `ae2lpt` 组均进世界并正常保存，**均复现** `mekanism:nutritional_liquifier has no property fluid_logged`（`FactoryStructure.java:274`） | 证属外部模组自身冲突；含本体组 `ae2lpt` 报错 **0** |
| `NeoForge 21.1.265 + Mek Energistics 4.0.0-beta1` | 对照、主探针与重启全过；`NONE`/`OUTPUT_INTERFACE` 正确过滤，`PATTERN_PROVIDER`/`COMBINED` 发现与双机并行派发零残留（`patterns=0 lookup=0 defs=0`），`MekanismAE` 并行通过 | 对照/探针/重启均为 **0** 报错，`extra_vs_ctrl=0` |
| `121-upgraded9`（含 `AE2VE 1.1.10`） | 含 `ae2ve 1.1.10`、`Mekanism 10.7.20.86`、`neoecoae 21.3.2`、`ExtendedAE 2.2.44`、`ae2cs 1.3.0-beta`、`ae2_gvt 21.0.0.7-beta` 等（锁定 `ae2lt 2.1.5 + thunderbolt 2.0.4` 避开上游 `createSession` 冲突）；`VE_AUDIT` 初跑 3 次与重启 1 次全过 | 去线程号差集 `extra_vs_ctrl=0` |
| `261-upgraded9`（含 `Neo ECO 26.3.3`） | 含 `neoecoae 26.3.3`、`ldlib2 26.1.2.53`、`ExtendedAE 1.1.3`、`AppliedFlux 1.1.2`、`jei 29.54.0.123`、`mezz_config 0.7.6`（保留 `ae2lt 2.2.0-alpha+26.1.2`） | 去线程号差集 `extra_vs_ctrl=0` |
| `AE2MM` 可选多方块（NeoForge `21.1.265`） | `ExtremeReactors2 2.4.28` + `ZeroCore2 2.4.21` + `Occultism 1.228.0` + `Modonomicon 1.124.1` + `Curios 9.6.1` + `SmartBrainLib 1.16.11`；AE 反应堆与神秘投影平台中枢成型、广播器发现、拆补与重启全过 | 对照 4 / 探针 2 / 重启 2，`extra_vs_ctrl=0` |
| 双代 `novel9` + 重启 | 修正 26.1.2 探针 `saveChanges`→`changed` 后双代均完成 4 笔未知命名空间非 9 倍比例订单及缺料/溢出拒单并重启回读 | 双代均为 **0** 报错 |
| 双代 `known9` / `foreign9` / `ui9` | 闪电科技退位（`known9`）、第三方 Mixin 退位（`foreign9`）及双代客户端原生数量输入回车/按钮/溢出/修改（`ui9`）全过 | `ae2lpt`/Mixin 报错 **0** |
| 4 个 PCL 实例部署与回读 | 原子替换 `matrix.8`→`matrix.9` 并通过 `verify_compatibility_matrix.py --pcl`；4 份无探针隔离客户端副本均完成登录→进世界→加载进度→正常关闭保存；**2,154** 个非目标文件大小与修改时间未变 | 4 份客户端 `ae2lpt` 报错均为 **0** |

## 如何复测

以下 PowerShell 命令从模组仓库根目录运行，使用 Python 3.11 或更高版本。PCL 实例各自保留独立的模组目录，脚本会核对 Minecraft、NeoForge 参数和实例隔离设置。

```powershell
$versions = '../../Minecraft/PCL/.minecraft/versions'
foreach ($mc in '1.21.1','26.1.2') {
    python -B tools/verify_compatibility_matrix.py $mc "$versions/AE2 LoopTech-$mc/mods" --pcl
    python -B tools/verify_compatibility_matrix.py $mc "$versions/AE2 LoopTech-Native-$mc/mods" --pcl --profile native-order
}
$dest = Join-Path $env:TEMP ("ae2lpt-" + [guid]::NewGuid())
python -B tools/verify_compatibility_matrix.py 1.21.1 "$versions/AE2 LoopTech-1.21.1/mods" --profile mek-both --stage $dest
python -B tools/verify_compatibility_matrix.py 1.21.1 "$versions/AE2 LoopTech-1.21.1/mods" --profile mek-both --control --stage "$dest-control"
```

`--stage` 仅创建测试模组目录，要求目标尚不存在，不能嵌套在源目录内。它不运行游戏。缺包、多包、别名重复、错误哈希、异常文件名或已有目标均应失败。每组运行时单独设置游戏目录和存档。无本体对照另开新世界，避免在玩家存档中移除内容模组。

满配探针及原始日志仅在本地验证工作区保存，未装入 PCL。审查已有记录可执行下列命令。验收工具同时读取两个进程的日志和装包清单，核对同一世界时刻、实际区块身份、存盘完成与重新成型。常规构建不依赖历史归档。

```powershell
$run = '../Minecraft Forge Workspace/archive/20261228-133346-ae2lpt-compat-matrix-full'
python -B tools/test_verify_broadcast_restart.py
python -B tools/verify_broadcast_restart.py "$run/evidence" core9
```

## 全流程验收表

| 玩法和风险 | 操作与通过条件 | 本轮证据或边界 |
| --- | --- | --- |
| 安装、依赖与配方重载 | 在独立目录加载最小组合、单附属与关键合装，重载后关服，核对实际文件。用缺依赖、去本体和多包作反例 | `groups6`、`lock6`。安装成功不代表每条配方都能工作 |
| 开局与合成表 | 循环水晶、压印器、外壳、核心、便携与无限盘。检查循环工厂样板供应器底部中央的 1k 核心，拒绝 4k 和 4M。循环样板供应器供应器配方保持原状 | 双代配方测试与原生、Applied Flux 客户端。开局操作见 1.21.1 实机教程 |
| 样板供应器供应器 | 扫描设备、识别样板族、绑定同族、空槽借用、成员隐藏与恢复、真实 CPU 下单、回库、断电再上电、重启后检查成员及临时样板 | 满配 847 / 567 个节点，标准频道 9 / 5 名成员。1.21.1 的 ME 电炉、普通机器 ME 升级、Mekanism ME Integration 电炉和两座 AE2MM 工厂都观测到两台分工。库存圆石 256→240、石头 0→16。26.1.2 实收 16 块木板 |
| 强制成型与拆补 | 7×7×7 混合装配器外壳，故意拆角后存盘，再补壳。检查断电时指示灯、邻厂、部件归属和重启 | 两代各 500 次饱和投递，实际各接收 146 次。该数值反映瞬时接收能力。1.21.1 覆盖虚相、引力、Neo ECO、独立量子控制器，AE2MM 双厂、能源中枢与沉浸塔。26.1.2 覆盖 Neo ECO。拆壳释放、补壳重新认领 |
| 卸载、保存与重启 | 不能在网络拆除回调里重新加载刚卸载的区块。已缺块的存档应拒绝成型，补框后重新成型，关服重载仍完整 | `trace6b-ve` 复现旧记录覆盖。修复后 `rescue7-ve`、`rescue7-next` 各 8 轮缺框保存与补壳，停服与重启各加载一次。两代 `core7` 在第 1418 / 366 刻存下并从同刻继续 |
| 通用超大订单 | 打乱样板，跨撕裂者、跨盘与非首槽，先测缺料和循环，再测整批取整、余料、替代和多个配方拼批。检查 AE2 当刻库存、无限盘精确余额及熵 | 无压缩模组的 `mixed6` 两代各 7 单。原版栅栏、火把、木板与箱子，另有测试专用 5→3、7→2 双向配方。70E 燧石→12E 紫水晶碎片→70E 燧石。测试配方不会随本体发放 |
| 压力与失败保护 | 选目标产物下单，检查撕裂者执行、扣料、收货和提交的游戏刻。试验错误目标、缺步骤、过量、满盘、过期快照和重放 | `bulk6` 每代 101 笔合成、101 笔拆解，含重启。404 单同刻，4 个完整游戏刻超过 50 毫秒。原生长整数窗口封顶后请看无限盘精确提示 |
| 界面与退位 | 数量改动重置确认、普通数量走原生、溢出禁止提交。已知附属和额外构造的第三方数量钩子均应让位，旧纸张不触发 | `nativeui6`、`fluxui6`、`yield6`、`thirdparty6`。终端显示「大宗合成」「确认下单」 |
| NBT、磨损和返还 | 精确拒绝错名，开启原生替代后混批，改变成品组件则拒绝。核对实际写盘、刀具剩余耐久、不消耗原著和随机附魔 | 每代 42 项含 5 项拒绝，37 笔有产出，36 笔在执行当刻到账。随机耐久 1024 次同刻，1025 次分两刻。规划阶段、菜单刷新和真实加工时间另计 |
| 工厂样板与供应器 | 原生编码、逐槽匹配、重开、P/O 选择、实际键保存、阻塞、失败退料。CPU→供应器→子网→熔炉→主网 | 两代实炉各完成 3 块石头，603 刻。1.21.1 数据能源按 ID 取两种标记输入，26.1.2 严格匹配保留另外 2 个。失败退回原物 3/3 |
| 化学品与流体 | 验证模拟不扣、化学品类型隔离、多面同罐去重、实取、写回和重启 | 仅 1.21.1。60 亿氢取出 3,000,000,001，余 2,999,999,999，氧 121、水 18,000、铁 64。原生罐 123−56=67，重开仍可见 |
| UI、物流与消耗 | 无线互联、工作台与压印、世界合成、回归熵发电、进刻、聚合器、工厂积木和代码 | 1.21.1 实机教程中逐项演示。另一代不据此判作逐屏实测 |
| 长期维护 | 大存档迁移、两名玩家同时编辑、权限变化、区块往返、跨维度断线、资源包、KubeJS 改配方、整服长时间压力 | 纳入后续验收设计。本轮没有覆盖所有组合、多人竞争与长期运行。Big Reactors（2.4.28）与 Occultism（1.228.0）已在 NeoForge 21.1.265 隔离环境专项实测 AE 反应堆与神秘投影平台中枢成型、广播器发现及拆补重启通过 |

## 升级时的取舍

本轮按两个目标版本核查公开文件和本地元数据，再用实际游戏记录判断组合。升级候选和 PCL 锁定组分开维护。下列版本只代表核验时的状态。

- 1.21.1 升级组另验 [AE2VE 1.1.8](https://www.curseforge.com/minecraft/mc-mods/ae2ve-virtual-executor/files/10631784)、[AE2VE 1.1.10](https://www.curseforge.com/minecraft/mc-mods/ae2ve-virtual-executor/files/10657046)（已在 `121-upgraded9` 实测 `Payment.NONE` 适配与 `VE_AUDIT` 3/1）、[水晶科技 1.3.0 beta](https://www.curseforge.com/minecraft/mc-mods/ae2-crystal-science/files/10621770) 和 [引力科技 21.0.0.7 beta](https://www.curseforge.com/minecraft/mc-mods/ae2-gravity-tech/files/10618715)。
- [Mek Energistics](https://www.curseforge.com/minecraft/mc-mods/mek-energistics) 3.1.0、[Applied Mekanistics](https://www.curseforge.com/minecraft/mc-mods/applied-mekanistics) 1.6.3 与 [Mekanism ME Integration](https://www.curseforge.com/minecraft/mc-mods/mekanism-me-integration) 0.3.0 在 1.21.1（21.1.251）锁定验证；**4.0.0-beta1** 已于独立的 NeoForge [21.1.265](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.265/) 隔离环境完成实机对照、探针（含 `COMBINED` 模式、集合零残留、`NONE`/`OUTPUT_INTERFACE` 过滤）与重启全过（0 报错）。
- 26.1.2 升级组已实测 [Neo ECO 26.3.3](https://www.curseforge.com/minecraft/mc-mods/neo-eco-ae-extension/files/10649958) + `LDLib2 26.1.2.53` + `ExtendedAE 1.1.3` + `AppliedFlux 1.1.2` + `JEI 29.54.0.123` + `mezz_config 0.7.6`（去线程号差集为 0）。
- 26.1.2 的 ExtendedAE Plus 1.6.3 在测试的两版 ExtendedAE 上均缺 `availableCrafters`。两代 Neo ECO 与新版闪电科技预览组合缺 `createSession`，移除循环科技也能复现。1.21.1 新 Neo ECO 搭旧闪电科技还会触发最低版本限制。
- 1.21.1 部分升级组合的 `ae2cs:aggregator/pigmee_fumo` 引用了缺失物品。数据能源内嵌客户端渲染代码在专服留下 `ModelBakery` 诊断。3.1.0 `mekenergistics` 上游包留有 335 项未注册方块战利品表。26.1.2 `neoecoae` 留有 2 项缺 `advanced_ae:reaction` 的配方日志。以上均属外部模组问题，本模组不干预。

### 1.21.1 满配客户端的工厂预览（已证实为外部模组冲突）

AE2MM 1.7 与 Mekanism 10.7.19.85 同装时，AE2MM 自带的 `ae2mm/structures/ae_factory.json` 在营养液化器上指定了游戏中不存在的 `fluid_logged` 属性。JEI 注册工厂配方时在 `FactoryStructure.java:274` 抛出异常。`matrix.9` 已通过**移除 `ae2lpt` 的纯净客户端对照组**（`121-jei-control`）与含 `ae2lpt` 组（`121-jei-with-ae2lpt`）双双复现该异常，且后者 `ae2lpt` 报错为 0。属外部模组自身冲突，本模组不跳过配方、不替换方块、不修改第三方 JAR。
