# AE2 LoopTech (AE2LpT) · 应用能源：循环科技

![AE2LPT · 循环水晶](versions/neoforge-1.21.1/src/main/resources/ae2lightoptimizer.png)

## English

AE2 LoopTech adds programmable factories, cross-dimensional ME connections, shared storage cells and cyclic crafting to Applied Energistics 2. Start with a powered ME network and attach a terminal to request crafting or inspect storage. A small network can run on an Energy Acceptor and cables. Machines that need a channel still follow AE2’s allocation rules.

On 1.21.1 with OmniSequence and Applied Enhancements installed, enable `crafting.aelis.enable_automatic_planner` and restart before using OmniSequence's crafting planner.

Build a Loop Integration Hub with each dimension between 3 and 13 blocks. Use frames on every edge and corner, and place glass or supported members on the faces. Face members participate in multiblock formation with the interior members. Right-click an exposed member to open its native panel.

With AE2 Gravity Tech on 1.21.1, a formed Loop Integration Hub can house a Twin-Star Hub, Fusion Generator or Space Elevator. Give the Twin-Star Hub a Structure Port and install its normal crafting and computing units to use those services. Give the Fusion Generator a separate Structure Port and six Gravity Constrainers. Energy Ports are optional. A Quantum Controller in the hub supplies 192 base channels in local or master mode. A paired slave relays channels from the same pool.

With AE2VE (Virtual Executor) on 1.21.1, a formed Loop Integration Hub can also house the Stellar Executor (1–8 ME Pattern Assemblies, up to 2 Dimensional Modules / Confluence Cores with at most 1 Confluence Core per executor), Mundane Stripping Hub (1–2 ME Stripping Hatches and up to 1 of each stripping module), Starweb Controller, and Celestial Starweb Controller (paired with a same-owner Starweb Controller, sharing up to 8 ME Pattern Assemblies and Dimensional Modules). Sockets are assigned exclusively within the hub, active or unloaded external bindings are preserved, and chunk self-loading stays within the hub's footprint.

### Loop Crystals and materials

Loop Crystal items, fragments, powder, purified crystals, circuit boards and processors use an animated silver highlight. Purified crystals reference the texture supplied by the installed AE2 Crystal Science mod, and LoopTech adds the synchronized silver sweep at client resource load time; no copy of that texture is bundled.

- Combine four Loop Crystal Fragments in any arrangement to make one Loop Crystal. Break down one crystal to recover four fragments. A second recipe alternates four Certus Quartz Crystals in the corners and four Loop Crystal Fragments on the edges of a crafting grid, with the center empty, to make four Loop Crystals.
- Arrange four Loop Crystals in a 2×2 square to make a Loop Crystal Block. Process a crystal in an Inscriber to make Loop Crystal Powder. Create milling and Mekanism crushing also produce the powder when available.

- Make a Loop Circuit Board in the Inscriber with an Engineering Press above a Loop Crystal and a Logic Press below. Both presses stay in the machine. Press the board with Redstone Dust in the middle and Printed Silicon below to make a Loop Processor. Four Loop Processors surround the Crafting Accelerator in the Supercomputing Crafting Optimizer Interface recipe. The Loop Factory Pattern Provider also uses Loop Processors.

See the [compatibility matrix](docs/compatibility-matrix.md) for supported addon recipes and combinations.

### Shared and portable storage

Insert a Loop Storage Cell in an ME Drive or compatible ME Chest. A cell shares its byte budget among registered AE2 resources. Items and fluids can coexist, as can FE, mana, source or other resources supplied by compatible addons. Each resource uses its registered amount-per-byte scale.

Hover over a regular or portable Loop Storage Cell of any tier to see stored resources and amounts in AE2’s native preview. AE2’s client settings control the content limit and whether resources and upgrades are shown.

| Tiers | Capacity rule |
| --- | --- |
| 1k, 4k, 16k, 64k, 256k | The same nominal byte capacity as the matching AE2 item cell, with up to 63 distinct types across all resources |
| 1M, 4M, 16M, 64M, 256M | A pooled capacity of 66,060,288 to 16,911,433,728 bytes, with all registered resources sharing the pool |
| Infinite | Unlimited shared capacity and types |

A finite cell can be made from its matching Loop Storage Core and a Loop Storage Cell Housing. To make an Infinite Loop Storage Cell, drop 64 **256M Loop Storage Cores** and one **Loop Storage Cell Housing** together and expose them to a TNT explosion.

The housing uses glass in the four corners, iron ingots at middle left and right, and Loop Crystal Powder at top and bottom center. Leave its center empty. To make the 1k core, keep iron at the corners, put Certus Quartz in the center and put fragments at all four edge centers. For 4k through 256k, put three cores of the previous tier at top center, middle left and middle right, with powder at bottom center. For 1M through 256M, use netherite corners, a Singularity at the center, a Loop Crystal at bottom center, and three previous-tier cores in the remaining edge positions.

For portable access, combine an ME Chest and an Energy Cell with the matching Loop Storage Cell. Finite tiers also accept the matching core and housing in place of the assembled cell. The portable cell opens its own ME storage screen and uses a rechargeable AE battery. Energy Cards expand the battery. Sneak-use an empty portable cell to disassemble it and recover the parts and remaining charge. Where FE storage is available, install a Loop Card to use stored FE to recharge the portable cell. A Loop Card is a shapeless combination of an Advanced Card and a Loop Crystal.

### Loop Integrated CPU

The AE2 LoopTech creative tab groups ME and hub equipment, crafting, factory tools, machines and upgrades, storage, and materials in that order. The Loop Integrated CPU is in the crafting group. Portable cell tiers show their empty and fully charged variants together.

Use the 20 storage-cell slots to configure a native AE2 crafting CPU. Item cells add the same number of bytes as the matching AE2 crafting storage block. For example, a 1k item cell adds 1,024 bytes, equal to one 1k Crafting Storage. Fluid cells add one co-processor per 256 rated bytes. A 256k fluid cell adds 1,024 co-processors. Loop cells and Quantum Omni cells contribute to both totals using their rated tier. An Infinite Loop Storage Cell gives the CPU unlimited crafting storage and co-processor capacity. A disk's contents and partition do not change its contribution. Right-click to manage the cells. On an active CPU, use the top-right tab or sneak-right-click to open the native crafting status.

**Nine-level bulk orders.** Put an Infinite Loop Storage Cell in the idle integrated CPU and another in slot 1 of an adjacent ME Drive. Place one Crafting Ripper next to the CPU on the same powered network. Encode exact 9-to-1 crafting patterns in slots 1–9 from base to tier 9, and the reverse 1-to-9 patterns in slots 10–18 from tier 9 down. Right-click the CPU with paper named `unpack 1E` or `pack 1E`. The number counts tier-9 items in either direction. This dedicated order uses the drive's first cell for inputs, outputs and entropy. Use a plain unpartitioned cell without a void card. Ordinary AE2 requests remain limited to long quantities. Back up your world before downgrading, as older builds cannot read the excess.

In a crafting table, put iron ingots in the corners, Loop Crystals at top center, middle left and middle right, an AE2 Crafting Unit at the center and an ME Drive at bottom center.

### Crafting orders

- **Supercomputing Crafting Optimizer Interface.** Connect it to the grid that serves your crafting CPU. The interface uses one channel and 8 AE/t for its active crafting service. It plans acyclic orders in dependency order and accounts for shared ingredients, byproducts and container returns. The grid gets one capacity bonus even with multiple interfaces. Under default rules, the controllerless limit and ordinary cable capacity rise from 8 to 16, and dense cable and controller-face capacity rise from 32 to 64. The network still needs power.
- **Recipe Ring Solver Terminal.** Connect it to the crafting grid to handle supported cyclic recipes, such as duplicating a smithing template. Keep an initial template in stock and request the desired gain through the ME Crafting Terminal. The solver reserves the seed and external ingredients, then tracks batches and results on the originating CPU. It uses one channel and 2 AE/t and works through the normal crafting request screen.
- **Crafting Ripper.** Open it and insert crafting-table, smithing or stonecutting patterns. Its four-row window scrolls as the inventory grows. Request an item through the ME Crafting Terminal. The Ripper checks the whole chain and real inputs, then executes supported chains in one tick with container returns intact. It occupies a channel and charges no separate AE for the chain. For example, encode planks from logs and sticks from planks, then request sticks using logs already in storage.
- **Automatic patterns and imports.** Install a Loop Card in the Ripper to advertise supported recipes automatically. A manual pattern controls the exact output it encodes, including item components. If that route lacks materials, the manual selection remains in force. The down-arrow button moves supported encoded patterns from ME storage and installed slots on the same network. Leave the screen open until the import finishes. Already moved patterns stay in the Ripper if the operation stops.

### Loop machines

- **Loop Tick Accelerator.** Aim the block’s green top at the target. It can face any of the six directions. Craft the block alone to turn it into a cable part, or craft the part alone to get the block back. A mounted part targets the block directly in front of its mounted face. Right-click with an empty hand to open the rate controls. An online accelerator adds 1–4 calls per tick by default. Each Acceleration Card doubles the upper limit, up to 64 with four cards. Multiple block or part accelerators add their selected rates. Two units set to 2 and 3 add five calls to an eligible target each tick alongside its normal ticking. Actual throughput also depends on the target’s inputs, power and internal limits.
- **Loop Matter Condenser.** Use a Cell Workbench to partition a Loop Storage Cell with the items you want to process. Place the cell in the condenser’s template slot, connect an active ME channel and choose the native matter-ball, singularity or trash mode. It takes matching items from ME storage every server tick and returns products to the network. An Inverter Card on the template cell excludes marked items and a Fuzzy Card enables fuzzy matching. If the network cannot take a product, the condenser retains its matter credit for later. You can also use the native manual inputs.

Both Loop Tick Accelerator forms can accelerate other accelerators. Direct inputs to a shared target add; along a chain, each extra activation runs that accelerator at its selected rate. A link that returns to an accelerator already in its current chain stops there. Each originating activation allows at most 8,192 scheduled target steps to protect the server from runaway tick cascades. This guard does not limit Induction Card FE output.

If Applied Flux is installed, each accelerator accepts one Induction Card in its dedicated upgrade slot. The accelerator draws power from the ME network and pushes Forge Energy to the adjacent machine, using only the machine face touching the green block face or the cable part's mounting face. It does not expose an FE port. Each server tick it attempts the full amount supported by the target's FE interface, with no additional limit from the card. Actual output depends on available ME power and what the machine accepts.

### Loop World Crafting Simulator

Its white frame matches the Supercomputing Crafting Optimizer Interface. Put world-interaction materials in the 3×3 input grid. Each tank starts at 8,000 mB. Every 20 ticks the simulator processes as many copies of the matching recipe as its input and output slots can handle. With four Acceleration Cards, available ME stock can be pulled, processed, and exported in one server tick. The simulator runs without its own power supply and joins ME without using a channel. All six sides allow passive ingredient insertion and product extraction. Active Output uses the selected faces first. Enable Direct ME Network Access to send the remainder to ME. Shift-right-click a filled input slot or tank to remember its resource and amount. Shift-right-click that input while empty to clear the target. Connected machines pull missing stock. Install a Crafting Card to request crafting for shortages when a pattern is available. The four slots on the right accept Acceleration Cards, Capacity Cards and up to one Crafting Card. Acceleration Cards reduce the cycle to 10, 5, 3 and 1 ticks. Each Capacity Card doubles the capacity of every item slot and fluid tank. Browse the imported recipes in JEI or EMI. The left toolbar's input-rules button and the input tank tooltip explain the three input roles (raw materials are consumed at the batch multiplier, fuel once per settlement, catalysts never consumed). Extra Loop Tick Accelerator ticks run the same pull–process–output path: a 1-tick cycle produces once per accelerated tick, and slower cycles settle as soon as accumulated normal and extra calls reach their cycle. Direct ME output passes through AE2's crafting-aware storage inventory, so waiting crafting CPU pattern tasks settle from those products. A lava renewal recipe uses one Pointed Dripstone and one Cauldron as retained catalysts, consuming 1,000 mB of lava as a raw material per batch to produce 1,250 mB of lava; JEI/EMI display the actual 1,250 mB fluid output.

Use TNT or Tiny TNT for ordinary explosions. Fluix Crystal recipes move 1,000 mB of water per operation into the output tank along with their item result. With Just Dire Things installed, fluid-drop recipes convert each 1,000 mB of source fluid into the recipe's target fluid. Goo-spread recipes also work under the simulator's three input roles: raw materials scale with the batch count, fuel is consumed once at a fixed amount per settlement, and catalysts are never consumed. A goo block is a catalyst; the matching tier food is fuel consumed once (one item) per settlement, not once per converted block. Each plan converts as many matching blocks as the stored raw materials allow, yields four raw items from an ore-forming block (for example, one Iron Block becomes four Raw Ferricore), and lets higher-tier goo run lower-tier recipes. FE-powered Just Dyna Things goo skips food and consumes 10 mB of Poincaré Recurrence Entropy per converted block as a raw fluid material. Goo-spread fluid-block recipes are supported as fluid conversions: unrefined T2/T3/T4 fuel and unstable portal fluid sources convert 1,000 mB per batch into the matching refined fuel or portal fluid while retaining the goo catalyst and consuming one tier food as fuel once per settlement; separate fluid-drop recipes consume their catalyst item as a raw material per batch and convert each 1,000 mB of source fluid to target fluid. With AE2 Lightning Tech installed, a Lightning Rod enables strike recipes. Overload TNT uses its own Mysterious Cell recipe. Concrete solidification uses 1,000 mB water as fuel once per settlement and returns exactly the same 1,000 mB once, so water is never multiplied or created beyond the returned input. TNT in explosion transformations and Overload TNT in its Mysterious Cell recipe are also fuel (one item per settlement). Crystal growth recipes consume a fixed 1,000 mB of water as fuel per processing round of each family plan regardless of how many output batches that round resolves (each budding block in stock supports one batch per round and is retained for later rounds; ExtendedAE entro yields 4 entro crystals per batch) and keep each budding block at its current grade; every batch yields the base drops obtained by breaking the matching mature crystal cluster (without Silk Touch or Fortune) rather than the cluster block itself, covering the budding blocks supplied by the installed compatibility-matrix mods. Added or replaced goo recipes follow the live server recipe list after a reload, including their own tier requirements and tags. Each cycle runs every non-conflicting recipe in parallel using the remaining stock, retained catalysts and visible output capacity; with Direct ME Network Access, a shared input fluid is split fairly between viable recipes, and each due plan delivers its products straight into the ME network in the same tick as ingredient restocking and processing, without waiting behind the visible output slot or pending queue even at the one-tick cycle. Concrete powder of any of the 16 colors solidifies in one batch with 1,000 mB of water into an equal amount of matching concrete while returning 1,000 mB of water.

In a crafting table, put iron ingots in the corners, a Loop Crystal at top center, a Formation Plane and Annihilation Plane on the middle sides, a 4k Loop Storage Core in the center, and a Cell Workbench at bottom center. Server owners can select imported recipes in the [simulator configuration](docs/world-simulator.md).

### Recurrence Entropy Recrystallizer

Craft it around a Molecular Assembler with a Formation Core on the left and an Annihilation Core on the right. Add iron ingots at the corners and Loop Processors above and below. It batches Netherite Scrap into Ancient Debris while keeping the scrap as a catalyst, or consumes Stone, Cobblestone, Deepslate or Cobbled Deepslate to produce matching ore blocks. JEI lists the three processing entries. Both processes consume Poincaré Recurrence Entropy. The recrystallizer joins ME without a channel and supports the simulator's active outputs, restock targets and acceleration.

With Direct ME Network Access online, the simulator and recrystallizer can send an entire batch to ME even when it contains more stacks or distinct resources than the output slots can hold. Each pair of Quantum Entangled Singularities gets its own frequency. Unaccepted products fill the visible slots first. Any excess is saved and retried before the next batch.

### Poincaré Recurrence Entropy

A Loop Tick Accelerator deposits 1 mB per extra tick. A Crafting Ripper deposits 1 mB per recipe operation. Give the ME network fluid storage to keep both running. A source block flows upward and imbues immersed mobs with five seconds of Levitation. Immerse one Matter Ball in a source to consume the matter ball and source block and make four Singularities. The World Crafting Simulator also supports this recipe: one Matter Ball plus 1,000 mB of recurrence entropy produces four Singularities.

Entropy Recovery Generators come in ten tiers from 1k to 256M. They consume 2 mB per tick and generate four times the matching Loop Storage Core's nominal tier size in FE. Each of four Acceleration Cards doubles output. The 8,000 mB tank accepts fluid containers held in hand or passive input on all six faces. Those faces also allow passive extraction from the FE buffer. The leftmost vertical gauge shows the energy reserve. Hover over it for the exact reserve and capacity, which is 8,000 times the configured FE/t. Turn on Direct ME Network Access to draw fuel from ME and send remaining power to ME after face output. The generator first converts that power to AE for the ME network, stores overflow as Applied Flux FE when available, and holds the unaccepted balance in its FE buffer.

A single Loop Card occupies one of the four slots. Each cycle returns the 2 mB it uses and produces one eighth of the FE for the same Acceleration Card count. With Direct ME Network Access, the generator sends recovered entropy back to ME. It can reuse any unaccepted amount locally. The generator, World Simulator and Recurrence Entropy Recrystallizer continue exporting buffered products during a redstone pause when network access is enabled.

### Programmable Loop Factory

Native factory code can right-click with `touch` or left-click with `hit`, using an item borrowed from a tagged container and a combination of held keys.

A Blank Pattern and one Loop Crystal Powder make a Loop Factory Pattern. One Quartz Fiber, four iron ingots and two powder make eight Interface Cables. Both recipes are shapeless.

1. **Choose a controller for your program.** Use a Loop Factory Network Terminal for recipe-free logistics. For an on-demand processing recipe, connect a Loop Factory Pattern Provider to the main ME network with its arrows pointing toward an independent factory subnet. AE power crosses the provider boundary. Each side keeps its own storage and channels. Loop Factory Interface Cables connect the factory machines without consuming a device channel.
2. **Encode your pattern.** Use the Loop Factory Pattern Encoding Panel to switch between the recipe and code pages, or use the Handheld Loop Factory Encoder to edit code. The handheld binds to a factory network when used on its cable, controller or terminal. Use it on a provider to bind the subnet on the arrow side. Sneak-use the encoder to clear its binding, or sneak-use the pattern itself to clear its recipe and code.
3. **Tag the machines.** Declare names with `import`, then hold Tab and scroll with the bound encoder to choose a tag. Use the encoder on a machine to bind it. Ctrl-use also marks connected machines of the same block type. A tag can address multiple machines, and a transfer’s quantity applies across the entire group.
4. **Save and run.** Put a recipe-free pattern in the Network Terminal, or put a recipe-bound pattern in the Pattern Provider. The panel can upload the physical pattern to a provider on the main network. Fix any editor error before replacing a saved program. A changed terminal program or a redstone rising edge restarts terminal execution. Waits and unfinished transfers can resume when chunks reload.

**Editing with blocks.** Use the blocks and code tabs above the pattern editor. On a narrow title bar, hover over the icons to read their names. Click a block to select it and click again to return to the overview. Double-click a block or a white field to edit. Hold a block, then drag it onto another block to swap them, or onto a gold seam to insert it. A loop carries its contents. Press Esc to cancel a drag. You can also swap compatible operands in a condition. Drop a JEI item onto one resource field to replace just that item. Indexed tags cycle through their members and pause on hover.

Right-click the gear to edit branches, loops, functions and nested conditions. The colored side rails and closing pieces mark the scope of each block. For an existing program, you can also change parameters on the compact page. Switching views keeps your draft. Save the pattern before closing the editor.

Select several lines and use Tab or Shift+Tab to indent or outdent them. In native code, write a space after `#` for a trailing comment, as in `wait 1 tick # pause`. Keep the tag name next to the hash in `#minecraft:planks`. A syntax error leaves the previous pattern intact. An ID warning means the new code was saved. Check the ID on the indicated line against the installed resources.

This recipe-free example transfers up to 64 iron ingots from machines tagged `Input` to machines tagged `Output`. Give each tag at least one reachable inventory before running it.

```text
import Input,Output
get 64 minecraft:iron_ingot from Input
put 64 minecraft:iron_ingot into Output
done
```

- `get` declares a source and its quota. `put` performs the transfer. `storage` selects the accessible ME storage. Add `on up`, `on down`, `on north`, `on south`, `on east` or `on west` to target a particular face. Omit the quantity to move all matching resources within the source quota.
- `must` waits for the full required quantity across partial transfers. An ordinary transfer moves what it can and continues. Use `wait 20 tick` to delay a program and `redstone Tag 20 tick` to pulse a tagged group. The indentation language also supports conditions, loops, functions and `channel` blocks. Each block has its own source declarations and quotas. Groups that address the same machine still share its physical inventory.
- In a recipe-bound provider job, `source` holds the CPU’s allocated inputs. Send those inputs to the machine, wait for the actual processing output and return it with `put ... into source`. Use `P1` and `O1` for the first recipe ingredient and product, or `P` and `O` for the complete input and output sets. Blocking mode starts the next batch once the current program and its material settlement finish.
- Programs can route items, fluids, FE and supported machine resources. Select by exact resource ID, tags such as `#minecraft:planks`, or wildcards. The editor supports syntax highlighting and `//` line comments in both its indentation and SFM modes. Supported JEI or EMI entries can be dragged into the code. With Applied Flux, an induction card provides up to 1,000,000 FE in the provider’s source.

For on-demand smelting, encode one cobblestone into one stone as a processing recipe, tag a fueled furnace as `Furnace`, and put this pattern in the factory provider. A crafting request sends the input and waits for the resulting stone.

```text
import Furnace
get P1 from source
put P1 into Furnace on up
get must 1 O1 from Furnace on down
put O1 into source
done
```

In SFM mode, the following recipe-free program checks the tagged containers once per second and moves one iron ingot when available.

```text
NAME "Iron transfer"
EVERY 20 TICKS DO
    INPUT 1 minecraft:iron_ingot FROM Input
    OUTPUT 1 minecraft:iron_ingot TO Output
END
```

### Loop ME Controller

Craft the controller with iron ingots in the corners, an Omnidirectional Connector above an ME Controller, one Loop Processor on each side, and an Energy Cell below. Its built-in buffer holds 1.6 million AE, matching a Dense Energy Cell.

Use the Wi-Fi button on the native network status screen to choose or create an omnidirectional channel. Each native ME Controller or Loop ME Controller contributes 192 channels at the default setting. Each Loop ME Controller face and its selected link can carry the combined controller cluster capacity. A directly connected dense junction can distribute that capacity over ordinary downstream cables. The loop symbol uses the controller's emissive layer when powered. The controller follows AE2 formation rules outside a Loop Integration Hub. Inside the hub it joins the forced controller formation.

With a Forge Energy storage key registered, the lightning button enables refill from stored FE. The controller converts FE into AE in its built-in buffer, which supplies the ME network. Storage must be accessible for the refill to draw from it.

### Omnidirectional connections

1. Shapelessly combine a Wireless Access Point, a Loop Crystal and a Quantum Entangled Singularity to make four Omnidirectional Connectors.
2. Place a connector at each endpoint and attach the desired ME network. Right-click, enter a name and create or join a channel. The lock switch chooses visibility. Public channels are open to everyone, and private channels are available to their creator.
3. Select the same channel at another loaded endpoint, including one in another dimension of the same world. The connectors join the loaded ME grids and follow normal channel routing and controller rules. They consume no idle AE and require no device channel. An unloaded endpoint drops out until it loads again. Disconnecting one connector leaves the channel available to the others.
4. For wireless factory access, place a connector directly above a Loop Factory Network Terminal or above a Pattern Provider whose subnet arrows point up. The selected wireless channel links to the machine’s main grid. The provider’s subnet keeps its independent channels and storage. An AE2 wrench picks up a connector with its channel binding for reuse within the same world.

## 中文

**应用能源：循环科技（AE2LpT）** 为应用能源 2 加入可编程工厂、跨维度 ME 连接、共享存储磁盘和循环合成。先给 ME 网络供电，再接入终端查看库存或提交合成。小型网络可以用能源接收器和线缆直接组网，需要频道的设备遵循 AE2 的频道分配。

循环集成中枢可以把 ME 机器和支持的附属功能部件接入同一个网络。长、宽、高各可取 3 至 13 格，棱和角使用框架，面上可放结构玻璃或成员。面上成员和内部成员共同参与强制成型，右键面上的成员可打开其原生面板。外壳内的空格用循环集成中枢占位符补齐。万象构序的构序阵列、物质构筑井、万物演算核心、星体计算引擎和静态视界奇点的搭建条件见 游戏内 AE2 指南的「循环科技 → 循环集成中枢」。

1.21.1 同装万象构序与 Applied Enhancements 时，使用万象构序规划器前需启用 `crafting.aelis.enable_automatic_planner` 并重启游戏。

在 1.21.1 同装引力科技时，循环集成中枢可容纳双星中枢、聚变发电机和太空电梯。双星中枢至少需要一个结构端口，启用合成和计算还需装入各自原生单元。聚变发电机至少需要一个独立的结构端口和六个引力约束器，能量端口按需放置。中枢内的量子控制器在本地或主机模式提供 192 个基础频道，同频从机使用同一频道池。

在 1.21.1 同装 AE2VE（虚相科技）时，循环集成中枢还可容纳虚相视界中枢（1–8 个虚相 ME 样板总成，最多 2 个升维核心/虚质汇流核心且每台中枢最多 1 个虚质汇流核心）、凡尘剥离枢纽（1–2 个 ME 凡尘回流总成及四种剥离模块各最多 1 个）、星网主控和穹宇星网主控（需与同一所有者的星网主控配对，共用最多 8 个虚相 ME 样板总成与升维核心）。实体槽位在中枢内按最近位置独占分配，不抢占外部活跃或未加载结构的绑定，自加载范围收敛至中枢自身所在区块。

### 循环水晶与材料

循环水晶、碎片、粉末、纯净水晶、循环电路板和循环处理器采用灰白切面与动态扫光。

- 四个循环水晶碎片无序合成一个循环水晶，一个水晶可拆回四个碎片。另一种工作台配方在四角放赛特斯石英水晶，四边中点放循环水晶碎片，中央留空，一次合成四个循环水晶。
- 四个循环水晶排成 2×2 可合成循环水晶块。用压印器处理一个循环水晶可得到一份循环水晶粉末。机械动力的研磨和通用机械的粉碎也可制作粉末。

- 在压印器上槽放工程压印模板、中槽放循环水晶、下槽放逻辑压印模板，得到循环电路板。两张模板都会保留。再将循环电路板放上槽、红石粉放中槽、压印硅片放下槽，得到循环处理器。超算合成优化接口配方中的四个边位和循环工厂样板供应器改用循环处理器。

附属配方与版本组合见[兼容性模组矩阵](docs/compatibility-matrix.md)。

### 共享存储与便携磁盘

将循环存储磁盘放进 ME 驱动器或支持它的 ME 箱子。单个磁盘的字节预算由 AE2 已注册资源共用，可以同时存物品、流体，以及由附属提供的 FE、魔力、源质等资源。各资源按自己的每字节容量换算。

悬停任意档位的普通或便携循环存储磁盘，即可在 AE2 原生预览中查看资源图标和数量。内容物、升级卡的显示开关和预览条数上限沿用 AE2 客户端设置。

| 档位 | 容量规则 |
| --- | --- |
| 1k、4k、16k、64k、256k | 字节容量与同档 AE2 物品磁盘相同，所有资源合计最多 63 种 |
| 1M、4M、16M、64M、256M | 所有已注册资源共用一个容量池，容量从 66,060,288 字节到 16,911,433,728 字节 |
| 无限 | 共用容量和类型数均无限 |

有限档可用对应循环存储核心与循环存储磁盘外壳合成。制作无限循环存储磁盘时，将 64 个 **256M 循环存储核心**和一个**循环存储磁盘外壳**一起丢在地上，用 TNT 爆炸完成转化。

外壳配方四角放玻璃，中间左右放铁锭，上下居中放循环水晶粉末，中央留空。1k 核心四角放铁锭，中央放赛特斯石英，四个边中点放碎片。4k 到 256k 核心保留铁锭四角和赛特斯石英中央，在上中、中左、中右放三颗上一档核心，下中放循环水晶粉末。1M 到 256M 改用下界合金锭四角、奇点居中、循环水晶放下中，其余三个边中点仍放上一档核心。

便携版用 ME 箱子、能源元件和对应的循环存储磁盘合成。有限档也可以用同档核心和外壳代替成品磁盘。便携磁盘有独立的 ME 界面和可充电的 AE 电池，能量卡可以扩容。潜行使用空盘可拆回部件并回收剩余电量。具有 FE 存储支持时，可以插入循环卡，让盘内 FE 为便携磁盘充电。循环卡由高级卡和循环水晶无序合成。

### 循环集成 CPU

「应用能源：循环科技」创造模式标签页依次排列 ME 与中枢、合成与规划、工厂与样板、机器与升级、存储、材料。循环集成 CPU 位于合成与规划组。每档便携盘的空电与满电条目相邻。

右键打开两组共 20 个磁盘槽。物品磁盘按同档原版合成存储单元的字节数计入，例如 1k 物品盘与 1k 合成存储单元都提供 1,024 字节。流体磁盘每 256 字节提供一个协处理器，所以 256k 流体盘提供 1,024 个。循环磁盘和 Quantum Omni 量子盘按标称档位同时贡献两项数值。无限循环存储磁盘为 CPU 提供无限合成存储和协处理能力。磁盘内的资源和分区不影响贡献。在线时可点击右上角标签或潜行右键打开 AE2 原生合成状态。

**九重整链订单。** 给空闲的循环集成 CPU 装一张无限循环盘，紧贴 CPU 放一台 ME 驱动器和一台合成撕裂者，确保同网在线。驱动器第一槽再放一张无限循环盘，建议不分区、不装销毁卡。撕裂者第 1–9 槽按从普通到九重的顺序放 9 合 1 工作台样板，第 10–18 槽从九重往普通放 1 拆 9 样板。使用精确物品，不允许替代和返还物。用铁砧把纸改名为 `unpack 1E`（解到普通）或 `pack 1E`（压到九重），主手持纸右键 CPU。两个方向的数量都按九重成品计，E 表示乘以 10¹⁸。

原料、产物和回归熵在驱动器第一槽一次结算。专用订单支持超过 long 的总量，普通 AE2 终端仍按 long 显示和下单。非便携无限盘每种资源最多保存 64 位十进制数，悬浮提示最多列出四种超限资源的精确值。1.21.1 同装引力科技时接入 TwinStar 大数库存。旧版无法读取额外数量，降级前请备份存档并先将库存降至 long 范围。

工作台四角放铁锭，上中、左中、右中放循环水晶，正中放 AE2 合成单元，下中放 ME 磁盘驱动器。

### 自动合成订单

- **超算合成优化接口。** 接入合成 CPU 所在网络。在线合成服务占一个频道，消耗 8 AE/t，按依赖顺序规划无环订单，并计入共用原料、副产物和返还容器。默认模式下，无控制器网络的总频道数和普通线缆容量由 8 增至 16，致密线缆和控制器单面由 32 增至 64。每个网络获得一次加成，设备仍需正常供电。
- **配方环解算终端。** 用于复制锻造模板等循环配方。先在网络内备好一份起始模板，再通过 ME 合成终端下单。环解算保留种子并预留外部原料，在发起订单的 CPU 上跟踪批次和交付。它占一个频道，消耗 2 AE/t，通过普通 ME 合成终端提交订单即可。
- **合成撕裂者。** 打开机器，放入工作台、锻造台或切石机样板。四行可见窗口可滚动，样板库存随使用增长。通过 ME 合成终端下单后，撕裂者检查整条链和实际投入，在一个服务端 tick 内完成受支持的配方链，保留返还物。机器占一个频道，执行整链不额外收费。例如编码原木转木板和木板转木棍，再用网络库存里的原木下单合成木棍。
- **自动样板与导入。** 在撕裂者内装入循环卡即可自动发布受支持的配方。手动样板优先用于它编码的精确产物，匹配时包含物品组件，缺料时仍保留该选方。样板区旁的向下箭头会从 ME 存储和同网设备槽位搬入受支持的已编码样板。导入期间保持界面开启，已搬入的样板会留在机器里。

### 循环机器

- **循环进刻器。** 将方块的绿色顶面对准目标，支持六向旋转。把方块单独放入合成格可换成线缆部件，把部件单独合成可换回方块。线缆部件加速安装面正前方的相邻方块。空手右键打开倍率界面。在线时默认每 tick 追加 1–4 次调用，每张加速卡让倍率上限翻倍，四张最高 64。多台方块或部件对准同一目标时，追加次数相加。例如分别设置为 2 和 3，每 tick 共追加 5 次，目标本身照常运行。实际产量还受机器的原料、电力和内部限制影响。
- **循环物质聚合器。** 先在元件工作台为循环磁盘标记要处理的物品，再把磁盘放入模板槽。给机器接上可用的 ME 频道，选择物质球、奇点或销毁模式。聚合器逐 tick 从网络抽取匹配物品，并将产物送回网络。在模板磁盘上装反相卡可排除标记物品，装模糊卡可使用模糊匹配。网络暂时装不下产物时会保留物质余额，等有空间后再结算。也可以使用机器的原生手动输入。

方块和线缆部件都可加速其他进刻器。多台对准同一目标时，追加次数相加；串联时，每次额外激活仍按下游进刻器设置的倍率执行。链条遇到当前路径中已激活的进刻器会截断该回环。为防止极端布线拖垮服务器，每次初始激活最多执行 8,192 个目标步骤；这不限制感应卡的 FE 输出。

装有 Applied Flux 时，两种进刻器各有一个专用感应卡槽。装卡后，进刻器从 ME 网络取电，并主动向绿色面或部件安装面所朝向的相邻机器输出 FE，只使用机器与进刻器相接的一面。进刻器不对外暴露 FE 端口。每个服务器 tick 都按目标 FE 接口所支持的最大量尝试输出，感应卡不额外限流；实际输出取决于 ME 网络可供电量和目标机器接收量。

### 循环世界合成模拟器

机身白框与超算合成优化接口采用同一套配色。把世界交互配方的原料放入九宫格。输入和输出流体槽初始各容纳 8,000 mB。机器默认每 20 tick 结算一次，按原料和输出剩余空间做尽可能多份。 插满四张加速卡时，可在同一 tick 完成 ME 库存补货、合成和输出。模拟器无需独立供电，接入 ME 时不占频道。六面均可被动插入物品和流体原料、抽取两类产物。主动输出优先向已启用的相邻面推送。开启「直接与 ME 网络交互」后，剩余产物送往网络。Shift + 右键输入物品槽或流体槽以记录当前资源和数量，空槽时执行同一操作可清除预设。机器从 ME 库存补货。装有合成卡后，缺料时才会使用可用样板请求合成。右侧四个升级槽可放加速卡、容量卡和最多一张合成卡。加速卡依次把周期缩短到 10、5、3、1 tick。每张容量卡让每个物品槽和流体槽的容量翻倍。JEI 和 EMI 可查看导入的配方。左侧工具栏的投入规则按钮与输入流体槽悬浮提示写明三类投入规则：原材料按批整倍率消耗、燃料每轮结算只消耗一次固定量、催化剂永不消耗。循环进刻器的每次追加 tick 都运行同一套预设拉取→处理→输出路径：周期 1 tick 时每次被加速 tick 各产出一次，较慢周期则在正常与追加调用累计达到周期时结算。直连 ME 的产物写入 AE2 带合成结算能力的存储清单，等待中的合成 CPU 样板任务可由此完成。新增岩浆再生配方：1 个滴水石锥与 1 个炼药锅作为保留催化剂，每批消耗 1,000 mB 岩浆作为原材料并产出 1,250 mB 岩浆；JEI/EMI 显示实际的 1,250 mB 流体输出。

普通爆炸使用 TNT 或迷你 TNT。每份福鲁伊克斯水晶浸入配方将 1,000 mB 水等量转移至输出槽。安装 Just Dire Things 后，可以按其丢入流体配方将每份 1,000 mB 源流体转换为目标流体；凝胶蔓延配方也按模拟器三类投入结算：原材料按批整倍率消耗，燃料每次结算只扣一次固定量，催化剂不消耗。凝胶方块是催化剂；对应等级食物是燃料，每轮结算固定消耗 1 个，不随转化批次数倍增。每个计划按库存尽可能多份转化，每个成矿方块产出 4 个粗材料（例如 1 个铁块转为 4 个粗核源铁），高等级凝胶可执行低等级配方。Just Dyna Things 的 FE 凝胶不消耗食物，改为把回归熵作为原材料流体，每处理一个方块消耗 10 mB 庞加莱回归熵。凝胶蔓延流体源块配方也按流体转化兼容：未精炼 T2/T3/T4 燃料与不稳定传送门流体源每批将 1,000 mB 源液转为 1,000 mB 对应精炼燃料或传送门流体，保留凝胶催化剂，对应等级食物作为燃料每轮固定消耗 1 个；独立的流体滴落配方把配方中的催化剂物品作为原材料按批消耗，并用源流体转换目标流体。安装应用能源闪电科技后，放入避雷针即可运行雷劈配方，过载 TNT 则有专属的神秘元件配方。混凝土固化每轮把 1,000 mB 水作为燃料固定消耗一次并只返还同样的 1,000 mB 一次，不随批次数倍增也不会多出水；爆炸转化的 TNT/迷你 TNT 与过载 TNT 神秘元件配方中的过载 TNT 也是燃料，每次结算只消耗 1 个。水晶生长配方每个家族计划每轮把 1,000 mB 水作为燃料固定消耗一次，不论该轮结算多少批处理都只扣一次（库存中每件母岩每轮支撑一批并保留到下轮继续使用；ExtendedAE 恩特罗每批产出 4 个恩特罗水晶）；母岩不消耗、不退化并保持当前等级，每批产出对应成熟水晶簇被普通破坏后的基础掉落物（不附精准采集/时运，不产出晶簇方块本身），支持已安装的兼容性矩阵模组提供的各种母岩。重载后新增或替换的凝胶配方会按服务端实时配方列表生效，并保留各自的等级要求与标签。每个周期会并行结算所有互不冲突的配方，共享剩余库存、保留型催化剂与可见输出容量；开启直接与 ME 网络交互时，多个可用配方共享的输入流体按批量公平分配，每个到期计划在原料补货与加工的同一 tick 内把产物直接送入 ME 网络，不排队等待可见输出槽，每 tick 一轮的极限加速也能连续产出。16 种颜色的混凝土粉末均可在一次处理中与 1,000 mB 水转化为等量同色混凝土，并返回 1,000 mB 水。

工作台四角放铁锭，上中放循环水晶，中排从左到右放放置面板、4k 循环存储核心、破坏面板，下中放元件工作台。服务端可用[模拟器配置](docs/world-simulator.md)筛选导入的配方。

### 回归熵重结晶器

工作台中央放分子装配室，左放合成核心，右放破坏核心，四角放铁锭，上下放循环处理器。以碎片为催化剂，每块下界合金碎片消耗 10 mB 庞加莱回归熵并产生 4 块远古残骸。圆石或石头产普通矿石，深板岩或深板岩圆石产深层矿石。每块消耗自身和 1 mB 回归熵，随机产出一块对应矿石。JEI 可查看三组配方。每轮尽量处理最大批量，支持无频道 ME 接入、主动输出、输入预设补货和加速。

世界合成模拟器和回归熵重结晶器开启网络交互且 ME 在线时，同批输出的组数和种类可以超过界面槽数。每对量子缠绕奇点独立分配频率。未送出的产物优先保存在输出槽，溢出部分随机器保存，在下一批加工前重试。

### 庞加莱回归熵

进刻器每追加 1 tick 向 ME 存储写入 1 mB 回归熵。合成撕裂者每执行 1 次配方产出 1 mB，网络容量不足时保留本次产出的余量，等待入库。回归熵向上流动，浸入其中的生物获得 5 秒漂浮效果。将一个物质球浸入一格回归熵源会消耗物质球和该格回归熵源，并获得 4 个奇点。模拟器同样支持该配方：1 个物质球加 1,000 mB 回归熵可合成 4 个奇点。

回归熵能回收发电机有 1k、4k、16k、64k、256k 及 1M、4M、16M、64M、256M 十档，每 tick 消耗 2 mB，用对应档循环存储核心合成，产出为该核心标称档位的四倍。最多装四张加速卡，每张使产出翻倍。可手持装有回归熵的容器直接右键灌入 8,000 mB 燃料罐。六面均可被动插入流体和抽取 FE。面板显示实时 FE/t。最左侧的竖条与流体槽等高，悬停可查看储量和上限，上限为额定每 tick 发电量的 8,000 倍。开启直接入网后可自动抽取燃料，并在相邻面主动输出后优先将余电转为 AE 给 ME 网络供电。超出 AE 接收能力的部分作为 Applied Flux 的 FE Key 入库，其余留在本机缓存。

四个升级槽中可装一张循环卡。每次发电需要 2 mB 庞加莱回归熵，完成后返还 2 mB，发电量降至相同加速卡数量下的 1/8。开启网络交互后，返还的熵送回 ME，未接收的部分可在本机继续循环。世界合成模拟器、回归熵重结晶器和发电机开启网络交互后，即使红石暂停生产，也会继续向外输出积压的产物。

### 可编程循环工厂

循环工厂代码可用 `touch` 右键或用 `hit` 左键指定方块，支持从容器标签取用物品和同时按住多个键。

空白样板和一份循环水晶粉末无序合成一张循环工厂样板。一份石英纤维、四个铁锭和两份粉末无序合成八根循环工厂接口线缆。

1. **选择运行设备。** 无配方物流程序用循环工厂网络终端。按需生产用循环工厂样板供应器，箭头指向独立的工厂子网，其余面接 ME 主网。两侧共享 AE 供电，各自分配频道和存储。循环工厂接口线缆可连接子网机器，自身不占设备频道。
2. **写入样板。** 循环工厂样板编码面板可以在配方页和代码页间切换，手持循环工厂编码器可编辑代码。对工厂线缆、控制器或终端使用手持编码器可绑定网络，对供应器使用则绑定箭头一侧的子网。潜行使用手持编码器解除绑定，潜行使用样板清除该样板的配方和代码。
3. **给机器打标签。** 在代码中用 `import` 声明标签。手持已绑定的编码器，按住 Tab 滚动选择标签，再对机器使用。按住 Ctrl 使用可同时标记相连的同类机器。一个标签可以指向多台机器，一条语句的搬运数量由整组机器共用。
4. **保存并执行。** 将无配方样板安装到网络终端，或将含配方样板装入样板供应器。也可从编码面板把实体样板上传给主网供应器。终端已安装代码发生变化，或工厂接收到红石上升沿时，程序会从头运行。等待和未完成的搬运可在区块重载后继续。

**用积木编辑。** 在样板编辑器顶部切换「积木」和「代码」。标题较长时，悬停在图标上可查看页签名称。点击左栏语句或把它拖到金色接缝处即可添加。单击积木选中，再次单击回到总览。双击积木或白槽编辑参数。长按积木后拖到另一块中央可互换，拖到金色接缝可插入，按 Esc 取消拖动。循环会带着整个循环体移动。条件中的同类操作数也可互换。把 JEI 物品拖进一个资源槽，只替换该槽的内容。可索引的物品族会轮换显示成员，悬停时暂停。

右键齿轮可编辑分支、循环、函数和嵌套条件。沿侧梁找到底部回钩，就能看清每段程序在哪里结束。已有的复杂程序也能在快捷页直接改参数。切页会保留草稿，关闭前请保存样板。

选中多行后按 Tab 增加缩进，按 Shift+Tab 减少缩进。原生代码中，行尾注释在 `#` 后留一个空格，例如 `wait 1 tick # 等一刻`。资源标签要紧接井号，例如 `#minecraft:planks`。语法错误会保留样板上的原程序。看到「已保存」和 ID 核对提示时，新程序已经写入，请按提示行号检查拼写和当前环境的资源。

下面的无配方程序把最多 64 个铁锭从「输入」搬至「输出」。运行前给两个标签分别绑定可访问的容器。

```text
import 输入,输出
get 64 minecraft:iron_ingot from 输入
put 64 minecraft:iron_ingot into 输出
done
```

- `get` 声明来源及数量，`put` 执行搬运，`storage` 表示可访问的 ME 存储。可以用 `on up`、`on down`、`on north`、`on south`、`on east` 或 `on west` 指定机器面。省略数量时，可搬走来源额度内的所有匹配资源。
- `must` 会累计已搬的数量，凑足后才继续。普通搬运会转移当前可转移的数量，然后继续执行。用 `wait 20 tick` 暂停，用 `redstone 标签 20 tick` 向标签下的机器发送脉冲。缩进语言支持条件、循环、函数和 `channel` 作用域。每个作用域有自己的来源和额度，指向同一台机器的标签依然共用实物库存。
- 在供应器的配方任务中，`source` 持有 CPU 分配的投入。将投入送入机器，等待实际产物，再用 `put ... into source` 交回。用 `P1`、`O1` 选择第一项投入或产物，用 `P`、`O` 选择整组。阻塞模式在当前批次的程序结束并完成物料结算后接收下一批。
- 程序可搬运物品、流体、FE 和受支持的机器资源，可按准确 ID、`#minecraft:planks` 一类标签或通配符选择。原生编辑器支持缩进和 SFM 两种语法的高亮和 `//` 行注释。受支持的 JEI 或 EMI 条目可拖入代码。搭配 Applied Flux 时，感应卡可在供应器的来源中提供最多 1,000,000 FE。

要做按需熔炼，可编码一份圆石换一份石头的处理配方，将备好燃料的熔炉标记为 `Furnace`，再把下列样板装入工厂供应器。收到订单后，程序送入圆石，等熔炉产出石头再交回。

```text
import Furnace
get P1 from source
put P1 into Furnace on up
get must 1 O1 from Furnace on down
put O1 into source
done
```

切换到 SFM 模式后，下面的无配方程序每秒检查一次标签对应的容器，有铁锭时搬一个。

```text
NAME "铁锭搬运"
EVERY 20 TICKS DO
    INPUT 1 minecraft:iron_ingot FROM Input
    OUTPUT 1 minecraft:iron_ingot TO Output
END
```

### 循环 ME 控制器

工作台四角放铁锭，顶部放全向连接器，中心放原版 ME 控制器，中间左右各放一个循环处理器，底部放普通能源元件。内置缓存与致密能源元件同为 160 万 AE。

原版网络状态面板左侧的 Wi‑Fi 按钮打开全向频道配置。默认每个控制器贡献 192 频道，循环 ME 控制器的每个面和所选全向频道均可承载所在控制器阵列的合计容量。相邻致密节点可将这些频道分配到各条下游线缆。通电后，普通面、连柱与交叉形态的循环核心均使用原版控制器灯层。中枢外遵循 AE2 的控制器成型逻辑，中枢内参与强制成型。

FE 存储键存在时，左栏闪电按钮可开启补电。控制器从可访问的 ME 存储提取 FE，转成 AE 存入内置缓存并为网络供电。

### 全向连接器

1. 用无线访问点、循环水晶和缠绕态奇点无序合成四个全向连接器。
2. 在各端点放置连接器并接入要互联的 ME 网络。右键打开频道界面，输入名称并创建或加入频道。锁形开关选择可见性，公开频道供所有玩家加入，私有频道供创建者加入。
3. 在另一端选择同名频道。端点可以跨同一存档的不同维度，双方均加载时加入同一个 ME 网络，按原生规则分配频道和处理控制器冲突。连接器自身零待机耗电，也不占用设备频道。卸载的端点会暂时离开，区块重新加载后恢复。解绑一端时，频道仍供其他端点使用。
4. 为循环工厂建立无线连接时，将连接器贴在循环工厂网络终端正上方，或贴在子网箭头朝上的工厂样板供应器正上方。所选频道接入机器的主网，供应器子网仍独立分配频道和存储。用 AE2 扳手拆下连接器后，同一存档内重新放置可沿用频道绑定。


### 美术来源 / Art attribution

循环集成 CPU、循环电路板与循环处理器的重着色贴图，以及移位槽框底图改编自 Applied Energistics 2（© Ridanisaurus Rid、AlgorithmX2 等），适用 CC BY-NC-SA 3.0。 [AE2 美术许可](https://github.com/AppliedEnergistics/Applied-Energistics-2#license) · [CC BY-NC-SA 3.0](https://creativecommons.org/licenses/by-nc-sa/3.0/)

回归熵能回收发电机的灰白机壳、档位指示和呼吸核心由 Applied Generators 的奇点发电机贴图改绘，原作由 sapporo1101 以 MIT 许可发布。 [Applied Generators 源码与许可](https://github.com/sapporo1101/AppliedGenerators/blob/96781e06fdd242d390f89de916bc29cb1d596f5f/LICENSE)
