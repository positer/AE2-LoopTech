# Changelog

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
- Loop Tick Accelerators produce 1 mB of entropy per extra tick and pause acceleration when the ME network cannot accept it. Crafting Rippers produce 1 mB per recipe operation and hold one batch when their output is blocked. Immersing a Singularity in an entropy source consumes both and produces 64 Singularities, including in the World Crafting Simulator.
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
- 进刻器每追加一刻产出 1 mB 回归熵，ME 网络收不下时暂停加速。合成撕裂者每执行一份配方产出 1 mB，受阻时缓存单次产量。用一格回归熵源浸入一个奇点会消耗两者，并产出 64 个奇点。循环世界合成模拟器也支持这条配方。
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