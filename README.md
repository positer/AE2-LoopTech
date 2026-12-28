# AE2 LoopTech (AE2LpT) · 应用能源：循环科技

![AE2LPT · 循环水晶](versions/neoforge-1.21.1/src/main/resources/ae2lightoptimizer.png)

**Version 0.1.12 • NeoForge for Minecraft 1.21.1 (Java 21) and 26.1.2 (Java 25) • Client & Server**

Applied Energistics 2 (AE2) is required; all other integrations are optional and activate according to the installed Minecraft and mod versions. See the bilingual in-game AE2 GuideME pages, JEI/EMI (where installed), [CHANGELOG.md](CHANGELOG.md), [docs/compatibility-matrix.md](docs/compatibility-matrix.md), and [docs/world-simulator.md](docs/world-simulator.md).

## English

AE2 LoopTech adds programmable factories, cross-dimensional ME connections, shared storage cells, multiblock integration hubs, pattern broadcasting, and cyclic crafting to Applied Energistics 2. Start with a powered ME network and attach a terminal to request crafting or inspect storage. A small network can run on an Energy Acceptor and cables. Machines that need a channel still follow AE2’s allocation rules.

### Loop Crystals and materials

- Combine four Loop Crystal Fragments in any arrangement to make one Loop Crystal. Break down one crystal to recover four fragments. A second recipe alternates four Certus Quartz Crystals in the corners and four Loop Crystal Fragments on the edges of a crafting grid, with the center empty, to make four Loop Crystals.
- Arrange four Loop Crystals in a 2×2 square to make a Loop Crystal Block. Process a crystal in an Inscriber to make Loop Crystal Powder. Create milling and Mekanism crushing also produce the powder when available.

With **AE2 Crystal Science** installed, grow Loop Crystal Seeds in water or in a Crystal Growth Chamber to obtain **Purified Loop Crystals**. Purified Loop Crystals can substitute for ordinary Loop Crystals in recipes. The Crystal Aggregator turns 8 powder, 32 sand, and 51,200 AE into 32 seeds; the Crystal Pulverizer grinds either ordinary or purified Loop Crystals into powder for 8,000 AE.

Loop Crystal items, fragments, powder, purified crystals, circuit boards, and processors use an animated silver highlight. Purified Loop Crystals reference the texture supplied by the installed Crystal Science mod and apply LoopTech's synchronized silver sweep at client resource load time; no copy of that texture is bundled.

- Make a Loop Circuit Board in the Inscriber with an Engineering Press above a Loop Crystal and a Logic Press below. Both presses stay in the machine. Press the board with Redstone Dust in the middle and Printed Silicon below to make a Loop Processor. Four Loop Processors surround the Crafting Accelerator in the Supercomputing Crafting Optimizer Interface recipe. The Loop Factory Pattern Provider, Loop Pattern Provider Provider, Recurrence Entropy Recrystallizer, and Loop ME Controller also use Loop Processors.

See [docs/compatibility-matrix.md](docs/compatibility-matrix.md) for supported addon production and consumption routes.

### Shared and portable storage

Insert a Loop Storage Cell in an ME Drive or compatible ME Chest. A cell shares its byte budget among registered AE2 resources. Items and fluids can coexist, as can FE, mana, source, or other resources supplied by compatible addons. Each resource uses its registered amount-per-byte scale.

| Tiers | Capacity rule |
| --- | --- |
| 1k, 4k, 16k, 64k, 256k | The same nominal byte capacity as the matching AE2 item cell, with up to 63 distinct types across all resources |
| 1M, 4M, 16M, 64M, 256M | A pooled capacity of 66,060,288 to 16,911,433,728 bytes, with all registered resources sharing the pool |
| Infinite | Unlimited shared capacity and types |

A finite cell can be made from its matching Loop Storage Core and a Loop Storage Cell Housing. To make an Infinite Loop Storage Cell, drop 64 **256M Loop Storage Cores** and one **Loop Storage Cell Housing** together and expose them to a TNT explosion.

The housing uses glass in the four corners, iron ingots at middle left and right, and Loop Crystal Powder at top and bottom center. Leave its center empty. To make the 1k core, keep iron at the corners, put Certus Quartz in the center, and put fragments at all four edge centers. For 4k through 256k, put three cores of the previous tier at top center, middle left, and middle right, with powder at bottom center. For 1M through 256M, use netherite corners, a Singularity at the center, a Loop Crystal at bottom center, and three previous-tier cores in the remaining edge positions.

For portable access, combine an ME Chest and an Energy Cell with the matching Loop Storage Cell. Finite tiers also accept the matching core and housing in place of the assembled cell. The portable cell opens its own ME storage screen and uses a rechargeable AE battery. Energy Cards expand the battery. Sneak-use an empty portable cell to disassemble it and recover the parts and remaining charge. Where FE storage is available, install a Loop Card to use stored FE to recharge the portable cell. A Loop Card is a shapeless combination of an Advanced Card and a Loop Crystal.

**Big-number storage and native previews.** All regular and portable Loop Storage Cells support AE2’s native contents and upgrade preview, governed by AE2’s client tooltip settings. M-tier pools do not track a separate type limit. Non-portable Infinite Loop Storage Cells store exact amounts up to 64 decimal digits per resource, with tooltips displaying exact balances for up to four overflowed entries; ordinary AE2 operations remain limited to `long`-sized requests. On 1.21.1 with Gravity Tech installed, the non-portable infinite cell also integrates with TwinStar big-number storage. Back up your world and reduce balances into `long` range before downgrading.

### Crafting orders

- **Supercomputing Crafting Optimizer Interface.** Connect it to the grid that serves your crafting CPU. The interface uses 1 channel and 8 AE/t for its active crafting service. It plans acyclic orders in dependency order and accounts for shared ingredients, byproducts, and container returns. The grid gets one capacity bonus even with multiple interfaces. Under default rules, the controllerless limit and ordinary cable capacity rise from 8 to 16, and dense cable and controller-face capacity rise from 32 to 64. The network still needs power.
- **Recipe Ring Solver Terminal.** Connect it to the crafting grid to handle supported cyclic recipes, such as duplicating a smithing template. Keep an initial template in stock and request the desired gain through the ME Crafting Terminal. The solver reserves the seed and external ingredients, then tracks batches and results on the originating CPU. It uses 1 channel and 2 AE/t and works through the normal crafting request screen.
- **Crafting Ripper.** Open it and insert crafting-table, smithing, or stonecutting patterns. Its four-row window scrolls as the pattern inventory grows, keeping one empty row after the last occupied row. Request an item through the ME Crafting Terminal. The Ripper checks the whole chain and real inputs, then executes supported chains in one server tick with container returns intact, treated as infinite parallel crafting regardless of the CPU’s co-processor count. It occupies 1 channel, draws 0 AE/t at idle, and charges no separate AE for the chain. Each executed recipe operation produces 1 mB of Poincaré Recurrence Entropy (blocked batches are retained until accepted). For example, encode planks from logs and sticks from planks, then request sticks using logs already in storage.
- **Automatic patterns and imports.** Install a Loop Card in the Ripper to advertise supported encodable recipes automatically. A manual pattern controls the exact output it encodes, including item components; if that route lacks materials, the manual selection remains in force without falling back to another automatic recipe. The down-arrow button moves supported encoded patterns from ME storage and installed pattern slots on the same network (including other rippers). Leave the screen open until the import finishes; already moved patterns stay in the Ripper if the operation stops.

### Loop Pattern Provider Provider

Consolidate distributed pattern providers into named broadcasting libraries. The block uses 1 powered ME channel and draws 0 AE/t at idle; internal logical pattern channels consume no extra ME channels. Each block stores its own channels, members, and patterns. Craft it with iron ingots at the four corners, an Omnidirectional Connector at top center, Loop Processors at middle left and right, an AE2 Pattern Provider in the center, and a Loop Crystal at bottom center.

- **Channels and member management.** Click **+** to create a channel, with pattern slots expanding per 9-slot row and leaving a trailing empty row. Rename channels in place (repeated whitespace is collapsed before truncating to 48 Unicode code points; saving blank or clicking **Restore Default** restores the numbered name). Search candidate providers by connected machine name, item ID, or coordinates; unbound providers are listed first with a target-machine preview. The gear button manages members even offline: click a member row to open that machine’s native UI directly, and use **[Remove]** to unbind without deleting library patterns.
- **Provider typing and round-robin dispatch.** The first member establishes the provider type; advanced processing, Loop Factory, and virtual patterns belong in separate channels. Existing patterns constrain which members can join, and conflicting channels pause dispatch. Successive tasks rotate round-robin among online idle members. A broadcaster configured with `LOCK_UNTIL_RESULT` no longer locks itself permanently after its first successful push (each member still settles its own lock, and redstone lock modes still apply). A throwing third-party provider is skipped during dispatch and busy checks without interrupting its siblings.
- **Terminal access and hidden members.** The Pattern Access Terminal reads and writes each channel separately. When all members are online and point to the same known machine, it uses that native machine group; otherwise it identifies the channel by broadcaster coordinates and channel name. **Hide members** filters bound providers from other broadcasters, terminals, and supported automatic upload lists (including ExtendedAE Plus auto-upload).
- **Compatible targets.** Supports native AE2 pattern providers, compatibility-matrix add-on providers, multiblock assembly matrices, and on 1.21.1 AE2VE virtual providers / Stellar Executors / virtual patterns.
  - **Mekanism add-ons (`mekenergistics`, vanilla Mekanism + ME upgrades, `mekanismae`).** Embedded MEK providers are grouped by machine model, and machines in `OUTPUT_INTERFACE` mode are excluded automatically. Place patterns once in the broadcaster channel to dispatch tasks in parallel to empty-slot members; **duplicate patterns inside the bound machines are not required**.
  - **AE2MM (1.21.1, `ae2mm` 1.7).** Directly binds four pattern-slot controllers: AE Universal Factory, AE Reactor, AE Immersive Tower, and AE Mystic Projection Platform. Configure patterns once in the broadcaster to dispatch to empty-slot assemblies. Enabling **Hide members** also hides their paired pattern assemblies.
- **Three-state lighting.** Offline (light level 0), Online (light level 7), and Broadcasting (light level 12, held for 40 ticks after a successful pattern push).

### Loop Integrated CPU

The AE2 LoopTech creative tab groups ME and hub equipment, crafting, factory tools, machines and upgrades, storage, and materials in that order. The Loop Integrated CPU is in the crafting group. Portable cell tiers show their empty and fully charged variants together.

Use the 20 storage-cell slots to configure a native AE2 crafting CPU. Item cells add the same number of bytes as the matching AE2 crafting storage block (for example, a 1k item cell adds 1,024 bytes). Fluid cells add 1 co-processor per 256 rated bytes (a 256k fluid cell adds 1,024 co-processors). Loop Storage Cells and compatible Quantum Omni cells contribute to both totals using their rated tier. An Infinite Loop Storage Cell gives the CPU unlimited crafting storage and co-processor capacity. A cell’s contents and partition do not change its contribution. On an active CPU, use the top-right tab or sneak-right-click to open AE2’s native crafting status.

**Bulk crafting and disassembly.** Install an Infinite Loop Storage Cell in an idle integrated CPU. Store the ingredients in one or more non-portable infinite cells without void cards, in any slots of online ME Drives on that network. Place the encoded AE2 crafting patterns in any slots of the network’s Crafting Rippers. Include the reverse recipes if you want to disassemble a product.

Pick the **desired output** in the AE2 terminal. For quantities above 2,147,483,647, enter an integer or an expression such as `3E` (3 × 10¹⁸), then confirm twice. Whole batches can yield extra items. For example, crafting three oak fences consumes four planks and two sticks. Encode the plank, stick and fence recipes in any order. A job for `3E` fences can start with `1250P` logs. The infinite cells receive any surplus and entropy. Hover over the cell for exact balances beyond the terminal’s display limit. A competing amount-screen mixin takes precedence. See the [test matrix and limits](docs/compatibility-validation.md).

Craft it with iron ingots in the corners, Loop Crystals at top center, middle left, and middle right, an AE2 Crafting Unit at the center, and an ME Drive at bottom center.

### Loop machines

- **Loop Tick Accelerator.** Aim the block’s green top at the target (all six directions supported). Craft the block alone to turn it into a cable part, or craft the part alone to get the block back. A mounted part targets the block directly in front of its mounted face. Right-click with an empty hand to open the rate controls. An online accelerator adds 1–4 extra calls per tick by default; each Acceleration Card doubles the upper limit, up to 64 with four cards. Multiple block or part accelerators add their selected rates alongside the target’s normal ticking. Actual throughput still depends on the target’s inputs, power, and internal limits. Modpack authors can exclude blocks or block entities without code via `#ae2lpt:loop_ticker_blacklist` (empty by default).
- **Chaining, entropy, and Applied Flux.** Accelerators can target other accelerators; a chain stops if it revisits an accelerator already in the current path, and each originating activation is guarded at 8,192 scheduled steps (this does not limit FE output). Each extra tick produces 1 mB of Poincaré Recurrence Entropy; provide ME fluid storage, because **acceleration pauses when entropy cannot be accepted**. With Applied Flux installed, one Induction Card in its dedicated slot pulls AE from the ME network and pushes FE to the adjacent machine through only the face touching the green block face or part mounting face (it exposes no FE port and adds no extra FE cap).
- **Loop Matter Condenser.** Use a Cell Workbench to partition a Loop Storage Cell with the items you want to process. Place the cell in the condenser’s template slot, connect an active ME channel, and choose matter-ball, singularity, or trash mode. It pulls matching items from ME storage every server tick and returns products to the network. An Inverter Card on the template cell excludes marked items and a Fuzzy Card enables fuzzy matching. If the network cannot take a product, the condenser retains its matter credit for later. Native manual inputs remain supported.

### Loop World Crafting Simulator

This standalone machine runs supported world crafting recipes without ME power or membership; it can also join ME without consuming a channel. Its white frame matches the Supercomputing Crafting Optimizer Interface. Put items in the 3×3 input grid and fluids in the left tank (starts at 8,000 mB). Products go to the item output slots and right tank. Click the **?** button on the left toolbar to open the in-game guide; with an empty cursor, right-click a fluid tank twice to clear it.

- **Automation and redstone.** All six sides accept ingredients into inputs and allow extraction from outputs, with inputs and outputs strictly isolated. Without Direct ME Network Access, the machine does not pull inputs itself. Enable **Active Output** and select allowed faces to push items and fluids to accepting neighbors. Redstone modes support always enabled, active with signal, and disabled with signal.
- **Direct ME Network Access and upgrades.** Enable Direct ME Network Access and Shift-right-click a filled input slot or tank to record its resource and amount; Shift-right-click an empty input to clear its preset. Four upgrade slots accept Acceleration Cards, Capacity Cards, and at most one Crafting Card (to request missing craftable supplies). Cycles take 20/10/5/3/1 ticks with 0–4 Acceleration Cards; each Capacity Card doubles slots and tanks (8,000 to 128,000 mB). At a 1-tick cycle, every normal tick and extra Loop Tick Accelerator tick can refill, process, and export in one call (slower cycles settle when accumulated calls reach their period). Direct ME output writes through AE2’s crafting-aware storage inventory so waiting crafting CPU tasks can settle; accepted products bypass visible output slots, while rejected overflow stays in a pending queue (retried ME → active output faces → visible slots) before the next batch runs.
- **Three input roles and parallel plans.** Raw materials scale per batch; fuel is charged once at a fixed amount per plan per settlement round; catalysts are never consumed (shared per plan or counted per batch such as budding blocks). The left-toolbar input-rules button and input tank tooltip explain these roles. Non-conflicting plans run in parallel, and contested input fluids are split fairly with Direct ME access. JEI/EMI browse live recipes and display actual declared fluid outputs (for example, 1,250 mB for lava renewal; 26.1.2 also includes Inscriber and Explosion Transformation JEI categories). Unregistered recipe types exposed by other mods are safely skipped during discovery.

Supported world recipes include:

- **AE2 & entropy:** Fluix immersion (1,000 mB water moves to output per batch), explosions (TNT/Tiny TNT fuel once per settlement), quantum entangled singularities (unique frequency per pair), Infinite Loop Storage Cells, and Poincaré Recurrence Entropy immersion (1 Matter Ball + 1,000 mB entropy → 4 Singularities).
- **Concrete solidification:** All 16 colors, 1:1 concrete powder to concrete, with 1,000 mB water consumed as fuel and returned once per settlement (never multiplied by batch count or creating extra water).
- **Lava renewal:** Retained Pointed Dripstone + Cauldron catalysts; 1,000 mB lava → 1,250 mB lava per batch (no item output).
- **Crystal growth (`#c:budding_blocks`):** Each budding block is retained at its current grade and supports one batch per round; each family plan consumes 1,000 mB water once per round as fuel and yields mature-cluster base drops (without Silk Touch/Fortune, never the cluster block). Covers installed families: AE2 Certus Quartz (4), ExtendedAE Entro (4), ExtendedAE Plus Lattra (4), Lightning Tech Overload (4), Neo ECO Energized (4), Neo ECO Prototype Grette (2), OmniSequence Star Marrow (3), Gravity Tech Paradox (1), and Data Energistics Data Dust (1).
- **Addons:** Lightning Tech strikes (Lightning Rod) and Overload TNT Mysterious Cell (Overload TNT fuel); 1.21.1 Gravity Tech explosions and black/white-hole transformations; Just Dire Things goo spreading (retained goo catalyst, 1 matching-tier food as fuel per round, higher tiers run lower-tier recipes, 8 ore conversions yield 4 raw items and other blocks 1:1) and fluid conversions (T2/T3/T4 unrefined fuel and unstable portal fluid 1,000 mB → 1,000 mB; fluid-drop recipes consume their catalyst item per batch; datapack/KubeJS changes reload live). Just Dyna Things FE goo skips food and consumes 10 mB entropy per converted block (FE goo fluid-to-fluid is not supported because the single input tank cannot hold source fluid and entropy together).

Craft the simulator with iron ingots in the corners, a Loop Crystal at top center, a Formation Plane and Annihilation Plane on the middle sides, a 4k Loop Storage Core in the center, and a Cell Workbench at bottom center. Server owners can filter imported recipes via [docs/world-simulator.md](docs/world-simulator.md).

### Poincaré Recurrence Entropy and recovery

Poincaré Recurrence Entropy flows upward and gives immersed creatures five seconds of Levitation. Immerse one AE2 Matter Ball in an entropy source block to consume both and produce **4 Singularities** (simulator: 1 Matter Ball + 1,000 mB entropy); this replaces the old singularity duplication recipe. Both Minecraft generations ship automatic compatibility metadata for Lithium / Radium (disabling only `mixin.block.fluid.flow`, with no dependency required) so upward entropy flow works alongside their other optimizations.

- **Entropy Recovery Generator.** Ten tiers from 1k to 256M (upgraded with the matching Loop Storage Core and previous tier). Consumes 2 mB/t to produce 4× the core’s nominal tier in FE; up to four Acceleration Cards each double output. Features an 8,000 mB fuel tank, a **tool charging slot**, and an FE buffer holding 8,000 ticks of rated production (hover the leftmost gauge for exact reserve/capacity). All six faces accept fluid and allow passive FE extraction. Redstone and active-output faces configure automation; Direct ME Network Access pulls fuel, feeds enabled neighbors first, converts remaining power to AE for the ME network, offers overflow to Applied Flux FE storage, and keeps unaccepted FE buffered. One Loop Card returns its 2 mB fuel per cycle at 1/8 normal output (back to ME or retained locally for reuse).
- **Recurrence Entropy Recrystallizer.** Craft it around a Molecular Assembler with a Formation Core on the left, an Annihilation Core on the right, iron ingots at the corners, and Loop Processors above and below. Netherite Scrap is a retained catalyst: 10 mB entropy per scrap produces 1 Ancient Debris by default (64 scraps + 640 mB → 64 debris; configurable in `ae2lpt-server.toml`). Stone/Cobblestone yield regular ores and Deepslate/Cobbled Deepslate yield deepslate ores at 1 mB entropy per block (diamond, emerald, iron, copper, redstone, lapis lazuli). Nine output slots, separate fluid tanks, six-sided passive automation, face-selective active outputs, ME restock presets, optional Crafting Card, and 20/10/5/3/1-tick cycles with 0–4 Acceleration Cards. Runs offline or joins ME without a channel.

With Direct ME Network Access enabled, the generator, simulator, and recrystallizer continue exporting buffered products during a redstone pause. Online Direct ME output on the simulator and recrystallizer supports batches larger than visible output slots (each pair of Quantum Entangled Singularities gets its own frequency) and retains any rejected overflow for retry before the next batch.

### Programmable Loop Factory

A Blank Pattern and one Loop Crystal Powder make a Loop Factory Pattern. One Quartz Fiber, four iron ingots, and two powder make eight Interface Cables. Both recipes are shapeless.

1. **Choose a controller for your program.** Use a Loop Factory Network Terminal for recipe-free logistics. For an on-demand processing recipe, connect a Loop Factory Pattern Provider to the main ME network with its arrows pointing toward an independent factory subnet. AE power crosses the provider boundary; each side keeps its own storage and channels. Loop Factory Interface Cables connect the factory machines without consuming a device channel.
2. **Encode your pattern.** Use the Loop Factory Pattern Encoding Panel to switch between the recipe and code pages, or use the Handheld Loop Factory Encoder to edit code. The handheld binds to a factory network when used on its cable, controller, or terminal. Use it on a provider to bind the subnet on the arrow side. Sneak-use the encoder to clear its binding, or sneak-use the pattern itself to clear its recipe and code.
3. **Tag the machines.** Declare names with `import`, then hold Tab and scroll with the bound encoder to choose a tag. Use the encoder on a machine to bind it. Ctrl-use also marks connected machines of the same block type. A tag can address multiple machines, and a transfer’s quantity applies across the entire group.
4. **Save and run.** Put a recipe-free pattern in the Network Terminal, or put a recipe-bound pattern in the Pattern Provider. The panel can upload the physical pattern to a provider on the main network. Fix any editor error before replacing a saved program; an ID warning means the code was saved and the indicated line should be checked. A changed terminal program or a redstone rising edge restarts terminal execution. Waits and unfinished transfers resume when chunks reload.

**Visual Blocks editor and world interaction.** Switch between Blocks and Code above the pattern editor; right-click the gear for the full workspace with branches, loops, functions, and nested conditions. Click a block to select/overview, double-click a block or white field to edit, drag onto another block to swap or onto a gold seam to insert (loops carry their bodies), and press Esc to cancel. Compatible condition operands can be swapped, JEI/EMI entries can be dragged into single resource fields, and indexed tags cycle icons while pausing on hover. In code mode, Tab/Shift+Tab indent or outdent selected lines; unquoted `//` comments and `# ` trailing comments (with a space after `#`, keeping `#minecraft:planks` tags distinct) are supported, and tabs in comments or blank lines are ignored (indentation and code still require spaces). Native code supports `touch` (right-click) and `hit` (left-click) with `using … in …` and optional `holding` keys joined by `&`.

This recipe-free example transfers up to 64 iron ingots from machines tagged `Input` to machines tagged `Output`. Give each tag at least one reachable inventory before running it.

```text
import Input,Output
get 64 minecraft:iron_ingot from Input
put 64 minecraft:iron_ingot into Output
done
```

- `get` declares a source and its quota. `put` performs the transfer. `storage` selects the accessible ME storage. Add `on up`, `on down`, `on north`, `on south`, `on east`, or `on west` to target a particular face; when no face is specified, capability contents merge all available faces (summing within each face and taking the maximum across faces to avoid double-counting aliased handlers). Omit the quantity to move all matching resources within the source quota.
- `must` waits for the full required quantity across partial transfers; an ordinary transfer moves what it can and continues. Use `wait 20 tick` to delay a program and `redstone Tag 20 tick` to pulse a tagged group. The indentation language supports conditions, loops, functions, and `channel` blocks. A `break` inside a function declared within a loop is scoped only to loops inside that function (a function-top-level `break` stops the program like `done`). Compound machine tags such as `A&B` expose deduplicated counts and union routing on both generations, while single binding names and quoted SFM labels containing `&` are rejected.
- In a recipe-bound provider job, `source` holds the CPU’s allocated inputs. Send those inputs to the machine, wait for the actual processing output, and return it with `put ... into source`. Use `P1` and `O1` for the first recipe ingredient and product, or `P` and `O` for the complete input and output sets. Blocking mode starts the next batch once the current program and its material settlement finish.
- **Job recovery and network isolation.** Failed jobs, recipe programs that end before returning all expected outputs, and cleanly stopped jobs leave the provider job list and move buffered inputs/outputs plus native rollback records into the durable recovery queue while `executionError` reports failures. Item, fluid, and FE rollback records decode and replay into crafting-aware ME storage (non-AE capability records remain explicitly pending). When a factory network splits, a promoted owner detaches from the previous owner’s shared `FactoryTags` object so disconnected networks cannot leak bindings.
- Programs can route items, fluids, FE, and supported machine resources by exact ID, tags such as `#minecraft:planks`, or wildcards. Supported JEI/EMI entries can be dragged into code. With Applied Flux, an induction card provides up to 1,000,000 FE in the provider’s `source`.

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

### Loop Integration Hub

1. **Build the shell.** Choose a rectangular cuboid with length, width, and height each 3–13 blocks. Use Hub Frames at all 8 corners and 12 edges; other face cells can be structural glass or eligible ME members. Exposed face members participate in formation and open their native UI directly. Fill every interior block with an eligible ME member or a Hub Placeholder (air, ordinary solid blocks, and cables do not count). A 3×3×3 starter hub needs 20 frames, 6 glass blocks, and 1 interior block.
   - **Recipes:** Frame (`4` per craft): 4 iron ingots around 1 Loop Crystal (`+` shape). Glass (`6` per craft): iron ingots in corners, glass on edges, Loop Crystal in center. Placeholder (`1` per craft): iron ingots in corners, Loop Crystal Fragments on edges, center empty.
2. **Connect the network.** Connect to the shell. The formed hub counts as 1 ME device and uses 1 channel instead of counting its interior members separately. Built-in standard ME Controllers contribute 192 base channels each to one shared pool across the shell; adding outlets does not multiply it, and downstream cables retain their limits.
3. **Set up autocrafting.** Standard AE2 crafting-storage blocks and co-processors inside and on the faces form one native CPU cluster. Compatible pattern providers pool their crafting patterns for internal Molecular Assemblers and prioritize faster assemblers. Processing patterns and independent machines’ dedicated pattern slots are not pooled.
4. **Open, maintain, and visuals.** Empty-hand right-click a formed frame or glass block to browse members, 10 per page (if exactly 1 member has a menu, it opens directly). Sneak-right-click the shell with compatible upgrade cards to install them into eligible members in stable position order. Breaking the shell takes the hub offline without clearing inventories, patterns, or upgrades. The formed shell displays synchronized RGB along its border, flowing data on side glass, and normal lighting inside; the controller pattern pulses only while the hub acts as the active network controller.
5. **Addon multiblocks (blueprint-free formation, primarily 1.21.1).** See [docs/compatibility-matrix.md](docs/compatibility-matrix.md) and in-game GuideME for exact version requirements:
   - **AE2 Gravity Tech (1.21.1):** Twin-Star Hub (Structure Port plus native crafting/computing units), Fusion Generator (separate Structure Port plus six Gravity Constrainers; Energy Ports optional), Space Elevator, and Quantum Controller (192 base channels in local/master mode; paired slaves relay the same pool).
   - **AE2VE (1.21.1, 1.1.1):** Stellar Executor (1–8 ME Pattern Assemblies, up to 2 Dimensional Modules / Confluence Cores with at most 1 Confluence Core per executor), Mundane Stripping Hub (1–2 ME Stripping Hatches and up to 1 of each stripping module), Starweb Controller, and Celestial Starweb Controller (paired with a same-owner Starweb Controller, sharing up to 8 ME Pattern Assemblies and Dimensional Modules). Sockets are assigned exclusively inside the hub, active or unloaded external bindings are preserved, and chunk self-loading stays within the hub’s footprint.
   - **AE2MM (1.21.1, `ae2mm` 1.7):** Forces all five multiblocks without external blueprints: AE Universal Factory (pairs up to 2 controllers and up to 22 pattern assemblies with exclusive upgrade allocation), AE Reactor (requires `bigreactors`; up to 2 controllers and 2 pattern assemblies), AE Energy Hub (selected display as main controller plus 1 upgrade display, checks owner unlock without stealing external bindings), AE Immersive Tower (selected display as main controller plus up to 5 pattern-assembly displays), and AE Mystic Projection Platform (requires `occultism`; selected display as main controller, 1 ritual-supply display, plus up to 3 pattern-assembly displays). Switching tabs on unbound screens inside the hub triggers immediate formation; chunk self-loading stays within the hub’s chunks.
   - **OmniSequence and other addons:** AdvancedAE, ExtendedAE, ExtendedAE Plus, OmniSequence, and others activate supported integrations per installed version. On 1.21.1 with OmniSequence + Applied Enhancements installed, enable `crafting.aelis.enable_automatic_planner` and restart before using the planner.

### Loop ME Controller

Craft the controller with iron ingots in the corners, an Omnidirectional Connector above an ME Controller, one Loop Processor on each side, and an Energy Cell below. Its built-in buffer holds 1.6 million AE, matching a Dense Energy Cell.

Use the Wi-Fi button on the native network status screen to choose or create an omnidirectional channel. Each native ME Controller or Loop ME Controller contributes 192 channels at default settings. Each Loop ME Controller face and its selected link can carry the combined controller cluster capacity; downstream cables retain their native limits. The loop symbol uses the controller’s emissive layer when powered. Outside a Loop Integration Hub it follows AE2’s native controller formation rules; inside the hub it joins forced controller formation.

With a Forge Energy storage key registered, the lightning button enables refill from accessible FE storage, converting FE into AE inside the built-in buffer to supply the ME network.

### Omnidirectional connections

1. Shapelessly combine a Wireless Access Point, a Loop Crystal, and a Quantum Entangled Singularity to make four Omnidirectional Connectors.
2. Place a connector at each endpoint and attach the desired ME network. Right-click, enter a name, and create or join a channel. The lock switch chooses visibility: public channels are open to everyone, and private channels are available only to their creator.
3. Select the same channel at another loaded endpoint, including in another dimension of the same world. The connectors join loaded ME grids under normal channel routing and controller rules. They consume no idle AE and require no device channel. Unloaded endpoints drop out until loaded again; disconnecting one leaves the channel available to others. While online and linked, a connector emits gentle white particles contained inside its block.
4. For wireless factory access, attach the connector **base face** (in any orientation) to the **top face** of a Loop Factory Network Terminal or the **subnet-facing (arrow) face** of a Loop Factory Pattern Provider. The connector’s chunk becomes the wireless factory tagging area (not chunk loading). The factory structure works even without selecting an ME channel; when a channel is selected, it links only to the machine’s main grid while the provider’s subnet keeps its independent channels and storage. An AE2 wrench picks up a connector with its channel binding for reuse within the same world.

### Loop Wireless Bridge Core

A full six-sided block that can also sit inside a Loop Integration Hub as a member. Join the same named wireless channel as an Omnidirectional Connector or another Bridge Core to carry ME channels between matched, loaded endpoints across dimensions (the member list updates as endpoints join or leave, subject to network channel limits). It does not form a wireless factory mounting structure. Supports AE2 Memory Cards (sneak-right-click to copy a channel, right-click to paste). Craft it either shaped (iron ingots in corners, Loop Crystal Fragments on the four edges, Omnidirectional Connector in the center) or shapeless (Loop Integration Hub Placeholder + Omnidirectional Connector).

### Compatibility notes

- **Server configuration:** Reloadable core settings live in `ae2lpt-server.toml` (storage scaling, component recipes, hub dimensions and per-mod blueprint-free switches, tick accelerator, generator, recrystallizer, ripper native tool budgets, optimizer/controller channels, and Mysterious Cube drops) alongside `ae2lpt-world-simulator.toml` (including `energy_per_cycle_ae` and `[crystal_growth]` output/degradation options); all defaults preserve standard behavior. Mysterious Cube drops use a NeoForge Global Loot Modifier instead of overriding `data/ae2/loot_table/blocks/mysterious_cube.json`.
- **Lithium / Radium:** Both Minecraft generations ship optional mod-metadata overrides disabling only `mixin.block.fluid.flow` (including the legacy per-mod table for older Radium on 1.21.1), preventing startup collisions with upward Poincaré Recurrence Entropy flow while keeping all other optimizations enabled and requiring no dependency.
- **Add-on matrix:** Full mod-by-mod support across 1.21.1 and 26.1.2 (including AE2 Crystal Science, ExtendedAE, ExtendedAE Plus, Applied Flux, Neo ECO, Lightning Tech, Neo ECO Prototype, OmniSequence, Data Energistics, AE2 Wireless Terminals, AE2 Split CPU, Gravity Tech, AE2VE, AE2MM, AdvancedAE, and Just Dire Things) is maintained in [docs/compatibility-matrix.md](docs/compatibility-matrix.md).

## 中文

**应用能源：循环科技（AE2LpT）** 为应用能源 2 加入可编程工厂、跨维度 ME 连接、共享存储磁盘、多方块集成中枢、样板广播器与循环合成。先给 ME 网络供电，再接入终端查看库存或提交合成。小型网络可以用能源接收器和线缆直接组网，需要频道的设备遵循 AE2 的频道分配。

**版本：0.1.12 • NeoForge 1.21.1（Java 21）与 26.1.2（Java 25）• 客户端与服务端。** 必装 Applied Energistics 2（AE2）；其他附属均为可选，按已安装的 Minecraft 与模组版本启用。请参阅游戏内双语 AE2 GuideME 指南、JEI/EMI（若已安装）、[CHANGELOG.md](CHANGELOG.md)、[docs/compatibility-matrix.md](docs/compatibility-matrix.md) 与 [docs/world-simulator.md](docs/world-simulator.md)。

### 循环水晶与材料

- 四个循环水晶碎片无序合成一个循环水晶，一个水晶可拆回四个碎片。另一种工作台配方在四角放赛特斯石英水晶，四边中点放循环水晶碎片，中央留空，一次合成四个循环水晶。
- 四个循环水晶排成 2×2 可合成循环水晶块。用压印器处理一个循环水晶可得到一份循环水晶粉末。机械动力的研磨和通用机械的粉碎也可制作粉末。

安装 **AE2 水晶科技（AE2 Crystal Science）** 后，可将循环水晶种子放在水中或晶体生长室里培育为 **高纯循环水晶**，可替代普通循环水晶参与合成。晶体聚合器可用 8 份粉末、32 份沙与 51,200 AE 合成 32 颗种子；晶体粉碎器消耗 8,000 AE 可将普通或高纯循环水晶磨成 1 份粉末。

循环水晶、碎片、粉末、高纯循环水晶、电路板与处理器均采用动态灰白扫光。高纯循环水晶在客户端资源加载时直接引用已安装水晶科技的贴图并叠加同步扫光，不打包第三方贴图副本。

- 在压印器上槽放工程压印模板、中槽放循环水晶、下槽放逻辑压印模板，得到循环电路板（两张模板均保留）。再将循环电路板放上槽、红石粉放中槽、压印硅片放下槽，得到循环处理器。超算合成优化接口、循环工厂样板供应器、循环样板供应器供应器、回归熵重结晶器与循环 ME 控制器均使用循环处理器。

附属生产与消耗路线详见 [docs/compatibility-matrix.md](docs/compatibility-matrix.md)。

### 共享存储与便携磁盘

将循环存储磁盘放进 ME 驱动器或支持它的 ME 箱子。单个磁盘的字节预算由 AE2 已注册资源共用，可以同时存物品、流体，以及由附属提供的 FE、魔力、源质等资源。各资源按自己的每字节容量换算。

| 档位 | 容量规则 |
| --- | --- |
| 1k、4k、16k、64k、256k | 字节容量与同档 AE2 物品磁盘相同，所有资源合计最多 63 种 |
| 1M、4M、16M、64M、256M | 所有已注册资源共用一个容量池，容量从 66,060,288 字节到 16,911,433,728 字节 |
| 无限 | 共用容量和类型数均无限 |

有限档可用对应循环存储核心与循环存储磁盘外壳合成。制作无限循环存储磁盘时，将 64 个 **256M 循环存储核心**和一个**循环存储磁盘外壳**一起丢在地上，用 TNT 爆炸完成转化。

外壳配方四角放玻璃，中间左右放铁锭，上下居中放循环水晶粉末，中央留空。1k 核心四角放铁锭，中央放赛特斯石英，四个边中点放碎片。4k 到 256k 核心保留铁锭四角和赛特斯石英中央，在上中、中左、中右放三颗上一档核心，下中放循环水晶粉末。1M 到 256M 改用下界合金锭四角、奇点居中、循环水晶放下中，其余三个边中点仍放上一档核心。

便携版用 ME 箱子、能源元件和对应的循环存储磁盘合成。有限档也可以用同档核心和外壳代替成品磁盘。便携磁盘有独立的 ME 界面和可充电的 AE 电池，能量卡可以扩容。潜行使用空盘可拆回部件并回收剩余电量。具有 FE 存储支持时，可以插入循环卡，让盘内 FE 为便携磁盘充电。循环卡由高级卡和循环水晶无序合成。

**大数库存与原生预览：** 全档普通及便携循环磁盘均支持 AE2 原生内容物与升级卡预览（遵循 AE2 客户端设置）。M 档共用容量池不单独统计种类限制。非便携无限循环存储磁盘可精确记录每种资源最多 64 位十进制数，悬浮提示最多列出 4 种超限资源的精确数量；常规 AE2 操作仍受 `long` 数量上限约束。1.21.1 同装引力科技时支持 TwinStar 大数库存。降级前务必备份存档并将库存降至 `long` 范围。

### 自动合成订单

- **超算合成优化接口。** 接入合成 CPU 所在网络。在线合成服务占 1 个频道，消耗 8 AE/t，按依赖顺序规划无环订单，并计入共用原料、副产物和返还容器。默认模式下，无控制器网络的总频道数和普通线缆容量由 8 增至 16，致密线缆和控制器单面由 32 增至 64。每个网络获得一次加成，设备仍需正常供电。
- **配方环解算终端。** 用于复制锻造模板等循环配方。先在网络内备好一份起始模板，再通过 ME 合成终端下单。环解算保留种子并预留外部原料，在发起订单的 CPU 上跟踪批次和交付。它占 1 个频道，消耗 2 AE/t，通过普通 ME 合成终端提交订单即可。
- **合成撕裂者。** 打开机器，放入工作台、锻造台或切石机样板。四行可见窗口可滚动，样板库存随使用增长并在末行后保留一整行空槽。通过 ME 合成终端下单后，撕裂者检查整条链和实际投入，在 1 个服务端 tick 内完成受支持的配方链并保留返还物；它视作无限并行，不受 CPU 协处理器数量限制。机器占 1 个频道，待机功耗 0 AE/t，执行整链不额外扣除 AE；每执行 1 份配方产生 1 mB 庞加莱回归熵（受阻批次保留）。例如编码原木转木板和木板转木棍，再用网络库存里的原木下单合成木棍。
- **自动样板与导入。** 在撕裂者内装入循环卡即可自动发布受支持的可编码配方。手动样板优先用于它编码的精确产物（匹配时包含物品组件），缺料时仍保留该选方而不会自动换方。样板区旁的向下箭头会从 ME 存储和同网已安装槽位（含其他撕裂者）搬入受支持的已编码样板；导入期间保持界面开启，已搬入的样板会留在机器里。

### 循环样板供应器供应器

把分散的样板供应器整合为可命名的广播频道库。每台设备占用 1 个 ME 频道，待机 0 AE/t，内部逻辑样板频道不额外占用 ME 频道；各台独立保存频道、成员与样板。工作台合成配方：四角放铁锭、上中放全向连接器、左右放循环处理器、中心放 AE2 样板供应器、下中放循环水晶。

- **频道与成员管理：** 点击顶部 **+** 新建频道，样板槽按 9 格一行自动扩展并预留空行。支持原位重命名（先折叠连续空白，再按 Unicode 码点安全截断，最长 48 码点；留空保存或点击 **恢复默认** 可还原编号名）。添加成员时可按连接机器名、物品 ID 或坐标搜索，未绑定成员优先列出并带目标机器预览。齿轮按钮在离线时也可管理成员：点击成员行直接打开该机器原生 UI，右侧 **[移除]** 仅解除绑定，保留库内样板。
- **类型与轮询分发：** 首个成员决定供应器类型；高级加工、循环工厂和虚相样板须分频道。已有样板约束可加入成员，冲突频道暂停派发。连续任务在在线空闲成员间轮询。配置 `LOCK_UNTIL_RESULT` 的广播器不再在首次成功推送后永久自锁（各成员仍独立结算自身锁定，红石锁模式继续生效）。抛异常的第三方供应器在分发与忙碌检查中只被跳过，不中断同频道其他成员。
- **终端与隐藏成员：** 样板访问终端独立读写各频道；全部成员在线且指向同一已知机器时沿用原生分组，否则以广播器位置和频道名称标识。开启 **隐藏成员** 后，成员将从其他广播器、终端及受支持的自动上传列表（含 ExtendedAE Plus 自动上传）隐藏。
- **兼容目标：** 支持 AE2 原生样板供应器、兼容性矩阵中的附属供应器、多方块装配矩阵，以及 1.21.1 上的 AE2VE 虚相供应器、虚相视界中枢与虚相样板。
  - **Mekanism 附属（`mekenergistics`、原版 Mekanism + ME 升级卡、`mekanismae`）：** 内置 MEK 供应器按机型分组并自动排除 `OUTPUT_INTERFACE` 模式机器；只需在广播器频道内统一放置样板即可向空槽成员并行分发任务，**无须往被接管机器内重复放置相同样板**。
  - **AE2MM（1.21.1，`ae2mm` 1.7）：** 直接兼容四类置样板槽控制器（AE 通用工厂、AE 反应堆、AE 沉浸塔、AE 神秘投影平台），统一在广播器内放样板即可向空槽总成分发；开启 **隐藏成员** 时一并隐藏其归属的样板总成。
- **三态光效：** 离线（光级 0）、在线（光级 7）、广播中（光级 12，每次成功推送样板后保持 40 ticks）。

### 循环集成 CPU

「应用能源：循环科技」创造模式标签页依次排列 ME 与中枢、合成与规划、工厂与样板、机器与升级、存储、材料。循环集成 CPU 位于合成与规划组。每档便携盘的空电与满电条目相邻。

用 20 个磁盘槽配置原生 AE2 合成 CPU：物品磁盘按标称字节增加合成存储（如 1k 物品盘提供 1,024 字节）；流体磁盘每 256 标称字节提供一个协处理器（256k 流体盘提供 1,024 个）；循环磁盘和兼容量子全能磁盘按标称档位同时贡献两项数值。放入一张无限循环存储磁盘即可解除两项容量限制。磁盘内容和分区不影响贡献。在线时可点击右上角标签或潜行右键打开 AE2 原生合成状态。

**大宗合成与拆解**　在空闲的循环集成 CPU 里装一张无限循环存储盘。把原料存入同网 ME 驱动器中的非便携无限盘，任意槽位都行，可以跨盘取料。取下销毁卡，检查分区是否允许存入成品、余物和回归熵。把所需的 AE2 工作台样板放入同网在线的合成撕裂者，顺序不限，也可以分到多台机器。要拆解时请编码对应的反向配方。

在 AE2 终端选**想得到的物品**，填写成品数。超过 2,147,483,647 个时，依次点“大宗合成”和“确认下单”。例如把栅栏、木板、木棍样板混放，用 `1250P` 橡木原木就能下 `3E` 橡木栅栏的订单。产量按配方整批向上取整，多出的成品也会入盘。另一个例子是将 `1E` 个九重压缩圆石全部拆回普通圆石。请选普通圆石，输入 `1E*9^9`。这里的 9 来自这组配方的倍率和层数。`E` 表示 10¹⁸。终端数量达到显示上限后，将鼠标悬停在无限盘上即可核对精确余额。

如有其他模组接管 AE2 数量界面，本模组会让出入口。涉及逐次耐久、随机结果等动态配方，请走常规订单。[兼容性验证与使用边界](docs/compatibility-validation.md) 列出了复测步骤和已知限制。

工作台合成配方：四角放铁锭，上中、左中、右中放循环水晶，正中放 AE2 合成单元，下中放 ME 磁盘驱动器。

### 循环机器

- **循环进刻器。** 将方块的绿色顶面对准目标，支持六向旋转。把方块单独放入合成格可换成线缆部件，把部件单独合成可换回方块。线缆部件加速安装面正前方的相邻方块。空手右键打开倍率界面。在线时默认每 tick 追加 1–4 次调用，每张加速卡让倍率上限翻倍，四张最高 64。多台方块或部件对准同一目标时，追加次数与目标正常运转叠加。实际产量还受原料、电力和内部限制影响。整合包作者可通过 `#ae2lpt:loop_ticker_blacklist` 方块/方块实体标签（默认空）零代码封禁指定目标。
- **连锁、回归熵与感应卡。** 进刻器可加速另一台进刻器，遇到当前路径已访问的设备会停止防环，每次初始激活最多安排 8,192 个目标步骤（不限制感应卡 FE 输出）。每追加 1 tick 向 ME 写入 1 mB 庞加莱回归熵；请提供 ME 流体存储，**熵无法入库时进刻器暂停加速**。装有 Applied Flux 时，专用槽可装 1 张感应卡，从 ME 取电并仅向绿色面或部件安装面所接的相邻面输出 FE（不暴露 FE 端口，也不额外限流）。
- **循环物质聚合器。** 先在元件工作台为循环磁盘标记要处理的物品，再放入模板槽。接入可用的 ME 频道，选择物质球、奇点或销毁模式。聚合器逐 tick 从网络抽取匹配物品并将产物送回网络。模板磁盘装反相卡可排除标记物品，装模糊卡可使用模糊匹配。网络暂时装不下产物时保留物质余额待结算；也支持原生手动输入。

### 循环世界合成模拟器

这台机器可脱离 ME 独立运行且不耗电，接入 ME 也不占频道。机身白框与超算合成优化接口同色。物品放进 3×3 输入格，流体注入左侧输入罐（初始 8,000 mB），产物进入右侧物品输出槽和输出罐。点击左栏 **？** 打开游戏内说明；光标为空时右键双击流体槽即可清空该槽。

- **自动化与红石：** 六面均可被动输入原料、被动输出产物，输入输出严格隔离。未开启直接与 ME 网络交互时，机器不会主动拉取原料。开启 **主动输出** 后选择允许面，即可向接受的相邻设备推送物品和流体。红石支持始终启用、信号启用和信号禁用三态。
- **直接与 ME 网络交互与升级：** 开启后，Shift + 右键有内容的输入槽或储罐保存资源与数量预设，对空槽/罐执行同操作清除；4 个升级槽支持加速卡（0–4 张对应 20/10/5/3/1 tick）、容量卡（每张翻倍，流体罐 8,000 → 128,000 mB）与最多 1 张合成卡（请求可合成缺料）。1 tick 周期可在每个正常 tick 和循环进刻器追加 tick 内同刻完成补料→加工→输出（较慢周期在累计调用达到周期时结算）。产物写入 AE2 带合成结算能力的存储清单以结算合成 CPU 任务；成功入库产物绕过可见槽，拒收余量进入待输出队列并按 ME → 主动输出面 → 可见槽重试，清空前暂停下一批。
- **三类投入与并行计划：** 原材料按批整倍率消耗；燃料每个计划每轮固定消耗一次；催化剂永不消耗（共享型或每批型如母岩）。左栏投入规则按钮与输入罐悬浮提示说明这些规则。互不冲突的计划并行结算，直连 ME 时共享流体公平分配。JEI/EMI 显示实时配方与声明的真实流体输出量（如岩浆再生 1,250 mB；26.1.2 含压印器与爆炸转化分类）。配方发现会自动跳过未注册的 recipe type。

支持的世界配方包括：

- **AE2 与回归熵：** 福鲁伊克斯水浸（1,000 mB 水按批转输出）、爆炸转化（TNT/迷你 TNT 按轮燃料）、量子缠绕奇点（每对独立频率）、无限循环磁盘，以及回归熵浸入（1 物质球 + 1,000 mB 回归熵 → 4 奇点）。
- **混凝土固化：** 全部 16 种颜色，粉末 1:1 固化为混凝土，每轮固定消耗并返还 1,000 mB 水一次（不随批次数倍增，也不会多出水）。
- **岩浆再生：** 保留 **滴水石锥**（`minecraft:pointed_dripstone`）与炼药锅催化剂，每批消耗 1,000 mB 岩浆产出 1,250 mB 岩浆（无物品产出）。
- **水晶母岩生长（`#c:budding_blocks`）：** 每块母岩保留原等级不降级、每轮支撑 1 批；每个家族每轮固定消耗 1,000 mB 水作为燃料，产出成熟晶簇普通破坏后的基础掉落物（不附精准采集/时运，不产出晶簇方块）。按已装模组覆盖 9 族：AE2 赛特斯（4）、ExtendedAE 恩特罗（4）、EAEP 莱卓罗（4）、闪电科技过载（4）、Neo ECO 盈能（4）、Neo ECO Prototype 格里特（2）、万象构序星髓（3）、引力科技悖论（1）、数据能源数据尘（1）。
- **附属配方：** 闪电科技落雷（避雷针）与过载 TNT 神秘元件（过载 TNT 作燃料）；1.21.1 引力科技爆炸与黑/白洞转化；Just Dire Things 凝胶蔓延（保留凝胶催化剂，每轮 1 个对应等级食物作燃料，高阶可执行低阶配方，8 种成矿产出 4 份粗材料、其余 1:1）与流体转化（T2/T3/T4 精炼燃料与传送门流体 1,000 → 1,000 mB；流体滴落投入物按批消耗；数据包/KubeJS 改写重载后实时同步）；Just Dyna Things FE 凝胶不耗食物，改为每转化 1 方块消耗 10 mB 回归熵（不支持 FE 凝胶流体→流体转化）。

工作台合成配方：四角放铁锭，上中放循环水晶，中排从左到右放放置面板、4k 循环存储核心、破坏面板，下中放元件工作台。服主可通过 [docs/world-simulator.md](docs/world-simulator.md) 筛选导入配方。

### 庞加莱回归熵与熵能回收

庞加莱回归熵向上流动，浸入生物获得 5 秒漂浮。将 1 个 AE2 物质球投入回归熵源会消耗两者并产出 **4 个奇点**（模拟器对应 1 物质球 + 1,000 mB 回归熵），取代旧奇点复制配方。两代均已通过模组元数据自动兼容 Lithium / Radium（仅禁用 `mixin.block.fluid.flow`，无需额外依赖），保留回归熵向上流动与其他全部优化。

- **回归熵能回收发电机：** 1k 至 256M 十档（用对应循环存储核心与前档升级），每 tick 消耗 2 mB，产出核心标称档位的 4 倍 FE；最多 4 张加速卡，每张产量翻倍。含 8,000 mB 燃料罐、**工具充能槽**与可储存 8,000 刻额定产量的 FE 缓存（悬停左侧竖条查看精确储量/上限）。六面均支持灌装流体与被动抽电。可配置红石与主动输出面；直接入网可抽燃料、先供主动输出面、余量转 AE 供网、溢出存 Applied Flux FE 库存，其余留存本机缓存。装 1 张循环卡每轮消耗并等量返还 2 mB 回归熵，发电量为同配置的 1/8（优先送回 ME 或留本机循环）。
- **回归熵重结晶器：** 工作台中央放分子装配室、左放合成核心、右放破坏核心、四角放铁锭、上下放循环处理器。下界合金碎片作保留催化剂：每片消耗 10 mB 熵默认产出 1 块远古残骸（64 片 + 640 mB → 64 块，可在 `ae2lpt-server.toml` 中调整）。石头/圆石产普通矿石、深板岩/深板岩圆石产深层矿石，每块消耗 1 mB 熵（矿池含钻石、绿宝石、铁、铜、红石、青金石）。九格输出、独立流体槽、六面被动自动化、指定面主动输出、ME 预设补货、合成卡、0–4 张加速卡对应 20/10/5/3/1 tick；可离线运行或零频道接入 ME。

开启直接与 ME 网络交互后，发电机、模拟器与重结晶器在红石暂停期间仍会继续输出积压产物。在线直连时，模拟器与重结晶器单批产出可超过可见输出槽上限（每对量子缠绕奇点独立分配频率），拒收余量保留并在下一批前重试。

### 可编程循环工厂

空白样板和一份循环水晶粉末无序合成一张循环工厂样板。一份石英纤维、四个铁锭和两份粉末无序合成八根循环工厂接口线缆。

1. **选择运行设备。** 无配方物流程序用循环工厂网络终端。按需生产用循环工厂样板供应器，箭头指向独立的工厂子网，其余面接 ME 主网。两侧共享 AE 供电，各自分配频道和存储。循环工厂接口线缆可连接子网机器，自身不占设备频道。
2. **写入样板。** 循环工厂样板编码面板可以在配方页和代码页间切换，手持循环工厂编码器可编辑代码。对工厂线缆、控制器或终端使用手持编码器可绑定网络，对供应器使用则绑定箭头一侧的子网。潜行使用手持编码器解除绑定，潜行使用样板清除该样板的配方和代码。
3. **给机器打标签。** 在代码中用 `import` 声明标签。手持已绑定的编码器，按住 Tab 滚动选择标签，再对机器使用。按住 Ctrl 使用可同时标记相连的同类机器。一个标签可以指向多台机器，一条语句的搬运数量由整组机器共用。
4. **保存并执行。** 将无配方样板安装到网络终端，或将含配方样板装入样板供应器。也可从编码面板把实体样板上传给主网供应器。语法错误会保留原程序；看到 ID 核对提示时，新程序已经保存，请检查提示行号。终端已安装代码发生变化或接收到红石上升沿时，程序从头运行；等待和未完成搬运可在区块重载后继续。

**可视化积木与世界交互。** 样板编辑器顶部可切换「积木」和「代码」，右键齿轮打开完整工作区编辑分支、循环、函数与嵌套条件。单击积木选中/回总览，双击积木或白色参数槽编辑，长按拖到另一块中央互换、拖到金色接缝插入（循环连体移动），按 Esc 取消。同类条件操作数可互换，JEI/EMI 条目可拖入单个资源槽，可索引资源族图标轮换并在悬停时暂停。代码模式支持 Tab/Shift+Tab 多行缩进、`//` 行注释与 `# ` 行尾注释（井号后留空格，与 `#minecraft:planks` 标签区分）；注释行与空白行允许 Tab（缩进与代码仍须空格）。原生代码支持 `touch`（右键）与 `hit`（左键），可用 `using … in …` 借用物品及 `holding` 按键组合（以 `&` 分隔）。

下面的无配方程序把最多 64 个铁锭从「输入」搬至「输出」。运行前给两个标签分别绑定可访问的容器。

```text
import 输入,输出
get 64 minecraft:iron_ingot from 输入
put 64 minecraft:iron_ingot into 输出
done
```

- `get` 声明来源及数量，`put` 执行搬运，`storage` 表示可访问的 ME 存储。可用 `on up`、`on down`、`on north`、`on south`、`on east` 或 `on west` 指定机器面；未指定面时，能力内容合并全部可用面（面内按资源求和、跨面取最大值，避免别名处理器重复计数）。省略数量可搬走来源额度内的所有匹配资源。
- `must` 会累计已搬数量凑足后继续；普通搬运转移当前可转移数量后即继续。用 `wait 20 tick` 暂停，用 `redstone 标签 20 tick` 向标签下的机器发送脉冲。缩进语言支持条件、循环、函数与 `channel` 作用域。在循环内声明的函数中，`break` 只作用于该函数自身内部的循环（函数顶层 `break` 等同 `done` 停止程序）。复合机器标签如 `A&B` 在双代均支持去重计数与并集路由，但单绑定名和含 `&` 的 SFM 引号标签会被拒绝。
- 在供应器的配方任务中，`source` 持有 CPU 分配的投入。将投入送入机器，等待实际产物，再用 `put ... into source` 交回。用 `P1`、`O1` 选择第一项投入或产物，用 `P`、`O` 选择整组。阻塞模式在当前批次的程序结束并完成物料结算后接收下一批。
- **任务恢复与网络隔离：** 运行报错、未返还全部预期产出即结束的配方程序及正常停止的任务会移出活动任务列表，把缓存物品/流体/FE 与原生回滚记录转入持久恢复队列，同时通过 `executionError` 报告失败。物品、流体与 FE 原生回滚记录会自动解码并回放至带合成结算能力的 ME 存储（非 AE 专属记录显式保留待处理）。工厂网络分裂时，被提升的新 owner 会脱离旧 owner 的共享 `FactoryTags`，防止断开网络间串扰绑定。
- 程序可搬运物品、流体、FE 和受支持的机器资源，可按准确 ID、`#minecraft:planks` 一类标签或通配符选择。受支持的 JEI 或 EMI 条目可拖入代码。搭配 Applied Flux 时，感应卡可在供应器的 `source` 中提供最多 1,000,000 FE。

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

### 循环集成中枢

1. **搭建外壳与填充。** 长、宽、高各取 3–13 格长方体。8 个顶角与 12 条棱用循环集成中枢框架，其余面可放结构玻璃或符合条件的 ME 成员（面上成员参与成型并可直接右键打开原生面板）。内部每格须放入符合条件的 ME 成员或中枢占位符（空气、普通实心方块和线缆不行）。最小 3×3×3 起步需要 20 个框架、6 块玻璃与 1 格内件。
   - **配方：** 框架（每次 4 个）：4 铁锭十字围 1 循环水晶。玻璃（每次 6 个）：四角铁锭、四边玻璃、中心循环水晶。占位符（每次 1 个）：四角铁锭、四边循环水晶碎片、中心留空。
2. **接入网络与频道。** 接到外壳即可。成型中枢作为 1 台 ME 设备占用 1 个频道，内部成员不再各自占频道。内置普通 ME 控制器每台提供 192 基础频道共享池，多面出口不乘算总量，下游线缆仍受原生限制。
3. **自动合成与样板聚合。** 面上和内部的原生合成存储与协处理器合并为一个原生 CPU 集群。兼容供应器向内部分子装配室聚合合成样板并优先较快装配室；加工样板与独立机器专属槽位不聚合。
4. **交互、维护与视觉。** 空手右键成型框架或玻璃打开成员列表（每页 10 条；若恰好只有 1 个可开界面成员则直接打开原生面板）。手持兼容升级卡潜行右键外壳，按稳定位置顺序批量装入合规成员。拆壳仅使中枢下线，不会清空库存、样板或升级。外圈同步 RGB、侧玻璃显示数据流、内部原生光照，仅在线担任主控时控制器网纹脉动。
5. **附属多方块免蓝图强制成型（主要 1.21.1）：** 详见 [docs/compatibility-matrix.md](docs/compatibility-matrix.md) 与游戏内 GuideME：
   - **AE2 Gravity Tech（引力科技，1.21.1）：** 双星中枢（结构端口 + 原生合成/计算单元）、聚变发电机（独立结构端口 + 6 个引力约束器，能量端口可选）、太空电梯及量子控制器（本地/主控 192 基础频道，配对从机共享同池）。
   - **AE2VE（虚相科技，1.21.1，1.1.1）：** 虚相视界中枢（1–8 个虚相 ME 样板总成、最多 2 个升维核心/虚质汇流核心且每台最多 1 个虚质汇流核心）、凡尘剥离枢纽（1–2 个 ME 凡尘回流总成及四种剥离模块各最多 1 个）、星网主控与穹宇星网主控（同所有者配对，共用最多 8 个样板总成与升维核心）。槽位独占分配、保留外部活跃或未加载绑定，自加载范围收敛至中枢占地。
   - **AE2MM（1.21.1，`ae2mm` 1.7）：** 免蓝图强制成型全部五座多方块：AE 通用工厂（每座优先配对 2 控/余 1 单控、最多 22 个样板总成 + 升级独占分配）、AE 反应堆（需 `bigreactors`，最多 2 控/2 样板总成）、AE 能源中枢（选定显示屏作主控 + 1 升级屏，校验解锁且不抢占外部绑定）、AE 沉浸塔（选定显示屏作主控 + 最多 5 样板总成屏）、AE 神秘投影平台（需 `occultism`，选定显示屏作主控 + 1 祭仪耗材屏 + 最多 3 样板总成屏）。中枢内为未绑定显示屏切换页签即时尝试成型，自加载票据收敛至中枢占地。
   - **万象构序及其他附属：** AdvancedAE、ExtendedAE、EAEP、万象构序等按已安装版本启用。1.21.1 同装万象构序与 Applied Enhancements 时，使用规划器前启用 `crafting.aelis.enable_automatic_planner` 并重启。

### 循环 ME 控制器

工作台四角放铁锭，顶部放全向连接器，中心放原版 ME 控制器，左右各放一个循环处理器，底部放能源元件。内置缓存与致密能源元件同为 160 万 AE。

原版网络状态面板左侧的 Wi-Fi 按钮打开全向频道配置。默认每个原生/循环控制器贡献 192 频道，循环控制器各面和所选全向频道可承载集群共享容量，下游线缆仍受原生限制。通电后循环符号使用原版控制器发光层。中枢外遵循 AE2 原生结构成型，中枢内参与强制成型。

FE 存储键存在时，左栏闪电按钮可从可访问的 FE 存储补电，转为 AE 存入内置缓存并为网络供电。

### 全向连接器

1. 用无线访问点、循环水晶和缠绕态奇点无序合成四个全向连接器。
2. 在各端点放置连接器并接入要互联的 ME 网络。右键打开频道界面，输入名称并创建或加入频道。锁形开关选择可见性：公开频道供所有玩家加入，私有频道仅对创建者可用。
3. 在另一端选择同名频道。端点可跨同一存档的不同维度，加载时按原生规则加入同一 ME 网络、分配频道并处理冲突。连接器自身零待机耗电、不占设备频道。卸载的端点暂时离开，重载后恢复；解绑一端不影响其他端点。在线且已绑定频道时，自身单方块内会出现柔和白色粒子。
4. 建立无线工厂结构时，将连接器的 **底面（基座面）**（可朝任意方向）贴在循环工厂网络终端的 **顶面**，或贴在工厂样板供应器的 **子网（朝向/箭头）面**。连接器所在区块即无线工厂打标范围（不会强制加载区块）。即使不选 ME 频道也可形成工厂无线结构；选择频道时仅接入机器主网，供应器子网保持独立频道与存储。用 AE2 扳手拆下连接器后，同一存档内重新放置可沿用频道绑定。

### 循环无线桥接核心

完整六面连接方块，也可作为成员放入循环集成中枢。加入与全向连接器或另一桥接核心相同的命名频道，即可在已加载端点间跨维度传递 ME 频道（成员列表随端点加入或离开同步更新，遵循网络频道上限；不构成无线工厂贴面结构）。支持 AE2 内存卡（潜行右键复制频道、右键粘贴频道）。提供两种合成配方：有序（四角铁锭、四边循环水晶碎片、中心全向连接器）或无序（循环集成中枢占位符 + 全向连接器）。

### 兼容性说明

- **服务端配置：** 可热重载的核心配置位于 `ae2lpt-server.toml`（覆盖存储、组件配方、中枢尺寸及按模组免蓝图开关、进刻器、发电机、重结晶器、撕裂者原生预算、优化器/控制器频道与神秘方块掉落），世界合成模拟器配置位于 `ae2lpt-world-simulator.toml`（含 `energy_per_cycle_ae` 与 `[crystal_growth]` 产出/退化选项）；全部默认值保持既有设计不变。神秘方块循环水晶掉落改用 NeoForge 全局战利品修改器，不再覆写 `data/ae2/loot_table/blocks/mysterious_cube.json`。
- **Lithium / Radium：** 两代均通过模组元数据仅禁用 `mixin.block.fluid.flow`（1.21.1 同时写入旧版 Radium 所需的逐模组表），避免启动时流体 Mixin 冲突，保留回归熵向上流动及其他全部优化且无需依赖。
- **附属矩阵**　查看 [各附属提供的玩法](docs/compatibility-matrix.md) 和 [双代实测组合与排查步骤](docs/compatibility-validation.md)。1.21.1 的联动测试包括 Mekanism、Applied Mekanistics、Mek Energistics、Mekanism ME Integration 和 AE2MM。两代另用 AllTheCompressed 做压力测试。

### 美术来源 / Art attribution

Recolored textures for the Loop Integrated CPU, Loop Circuit Board, Loop Processor, and shifted slot backgrounds are adapted from Applied Energistics 2 (© Ridanisaurus Rid, AlgorithmX2, et al.) under CC BY-NC-SA 3.0. 循环集成 CPU、循环电路板、循环处理器及移位槽框底图改编自 Applied Energistics 2，适用 CC BY-NC-SA 3.0。 [AE2 license](https://github.com/AppliedEnergistics/Applied-Energistics-2#license) · [CC BY-NC-SA 3.0](https://creativecommons.org/licenses/by-nc-sa/3.0/)

The Entropy Recovery Generator shell, tier indicator, and breathing core are adapted from Applied Generators by sapporo1101 (MIT). 回归熵能回收发电机的灰白机壳、档位指示及呼吸核心改绘自 Applied Generators，原作以 MIT 许可发布。 [Applied Generators source and license](https://github.com/sapporo1101/AppliedGenerators/blob/96781e06fdd242d390f89de916bc29cb1d596f5f/LICENSE)
