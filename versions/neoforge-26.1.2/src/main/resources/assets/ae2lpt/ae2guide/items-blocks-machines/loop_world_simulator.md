---
navigation:
  parent: ae2lpt:ae2lpt-index.md
  title: Loop World Crafting Simulator
  icon: ae2lpt:loop_world_simulator
  position: 100
categories:
- ae2lpt-factory-machines
item_ids:
- ae2lpt:loop_world_simulator
---

# Loop World Crafting Simulator

<BlockImage id="ae2lpt:loop_world_simulator" scale="5" />
<RecipeFor id="ae2lpt:loop_world_simulator" />

Put ingredients in the 3x3 grid, fluid in the left input tank, and take products from the right output slot and output tank. The simulator can run without an ME network (Joining ME uses no channel). Install it, place it next to the resources you want to process, and use **Show Recipes** on its JEI/EMI category to inspect every loaded recipe, including exact item/fluid inputs, amounts, retained catalysts and outputs.

## Controls and upgrades

- **Active output** and **Output faces**: enable/disable exporting finished items and fluids to allowed adjacent faces. Each face can be toggled separately in the overlay. Passive extraction from the visible output slot/tank is always available to adjacent pipes.
- **Redstone control**: Always enabled, Enabled with signal, or Disabled with signal. A disabled machine pauses processing and active exports; manual and passive ports remain usable.
- **Direct ME Network Access**: toggle in the left toolbar. When enabled and the ME grid is online, inputs can be restocked from ME (with optional Crafting Card orders) and products can be delivered directly into ME storage.
- **Tanks**: double-right-click a tank with an empty cursor to clear it. Right-click the machine with a filled container to fill the input tank, or an empty container to drain the output tank. JEI/EMI shows the exact per-operation fluid amount, including 1,000 mB for water recipes and 10 mB for FE goo.
- **Upgrades**: four slots accept Speed Cards, Capacity Cards and at most one Crafting Card. Capacity Cards multiply each slot/tank capacity; Speed Cards shorten the cycle. Removing Capacity Cards lowers future insertion limits but existing contents can still be processed or extracted.

| Same-type cards | Speed: cycle per operation | Capacity: slot multiplier | Fluid tank |
| --- | --- | --- | --- |
| 0 | 20 ticks | 1x | 8,000 mB |
| 1 | 10 ticks | 2x | 16,000 mB |
| 2 | 5 ticks | 4x | 32,000 mB |
| 3 | 3 ticks | 8x | 64,000 mB |
| 4 | 1 tick | 16x | 128,000 mB |

## World interaction recipes

The simulator reproduces loaded world interactions from AE2 and compatible mods with items and fluids: TNT/Tiny TNT explosions; AE2 fluix-crystal water immersion (1,000 mB water moves to the output tank); special Loop storage cells; gravity/explosion conversions and black/white hole transformations; Lightning Tech lightning strikes and overload TNT; Just Dire Things goo spreading and fluid drops; crystal growth; and concrete solidification. Installed addons add their recipes automatically when the required blocks, items or fluids exist. Uninstalled addons produce no entries. Datapack or KubeJS injected/replaced/removed goo recipes are re-read from the live recipe manager after reload.

### Three input roles: raw materials, fuel and catalysts

Every recipe resolves the maximum number of batches allowed by its inputs, catalysts and output space. Inputs in both the **item grid and the fluid tank** use the same three roles:

- **Raw materials** are consumed at the batch multiplier: total = per-batch amount × resolved batches. Ordinary recipe ingredients and per-batch fluids such as immersion water, fluid-drop/goo source fluids and FE goo entropy (10 mB per converted block) are raw materials.
- **Fuel** is charged once at a fixed amount per settlement round, regardless of how many batches that plan resolves. Concrete solidification and crystal growth each consume 1,000 mB of water as fuel; normal goo spreading consumes one matching-tier food as fuel; explosion transformations (AE2 transform explosions and Gravity Tech explosions) consume one TNT/Tiny TNT from the explosives tag as fuel; the Overload TNT Mysterious Cell recipe consumes one Overload TNT as fuel. Concrete water is consumed once and returned once per settlement, never multiplied by batches and never created beyond the returned input.
- **Catalysts** must be present but are never consumed. Ordinary goo blocks are shared catalysts: one copy serves every batch in the plan. Each budding block is a per-batch catalyst: one copy supports one batch in the round and is retained for later rounds.

Fuel is never multiplied by the batch count; raw materials and per-batch catalysts are. JEI/EMI displays each input with its per-settlement amount and marks catalysts as retained. The simulator UI shows the same rules: hover the **Input rules (?)** button in the left toolbar or hover the input tank to read raw-material, fuel and catalyst consumption. With Direct ME Network Access enabled, every normal tick and every extra Loop Tick Accelerator tick runs preset pull → process → output within that call. Returned products enter the crafting-aware ME storage inventory, so waiting AE2 crafting CPU pattern tasks settle from those outputs; four Speed Cards give a 1-tick cycle that runs once per accelerated tick, and slower cycles accumulate normal and accelerated calls until a batch is due (for example, 2 Speed Cards = 5 ticks with 1 normal + 4 accelerator calls settle one batch every server tick).
### Recurrence entropy immersion

Drop one AE2 **Matter Ball** (`ae2:matter_ball`) into a source block of Poincaré Recurrence Entropy (`ae2lpt:poincare_recurrence_entropy`). The source block and one matter ball are consumed and **four AE2 Singularities** (`ae2:singularity`) are produced. In the simulator, one **Matter Ball** plus **1,000 mB of Poincaré Recurrence Entropy** produces **four Singularities**; JEI/EMI displays this recipe with the Matter Ball input and four-Singularity output.
### Concrete solidification

All 16 colors of vanilla concrete powder can be converted with water. Each settlement round for one color consumes water as a **fuel of a fixed 1,000 mB of water** (settled once, not multiplied by batches or powder count) and the concrete powder as a raw material at the batch multiplier; it produces the same count of matching concrete and returns exactly the same 1,000 mB of water once per settlement as a fixed fluid output (no extra water is generated). The input tank must contain at least 1,000 mB of water. The returned 1,000 mB goes to the output tank or ME; it does not bypass back into the input tank automatically. For example, 1,000 mB of water and up to a full stack of white concrete powder become 1,000 mB of water and that many white concrete.

Recipes: `ae2lpt:concrete_solidification/<color>` for `white`, `orange`, `magenta`, `light_blue`, `yellow`, `lime`, `pink`, `gray`, `light_gray`, `cyan`, `purple`, `blue`, `brown`, `green`, `red`, `black`. The filter type is `ae2lpt:concrete_solidification`. When several colors or other water recipes compete, each concrete color uses one 1,000 mB budget unit.

### Lava renewal with dripstone and cauldron

Place one **Pointed Dripstone** (`minecraft:pointed_dripstone`) and one **Cauldron** (`minecraft:cauldron`) in the input grid as **catalysts**; neither is consumed and one of each serves every batch in the plan. Feed **1,000 mB of lava** (`minecraft:lava`) as a **raw material** per batch. Each batch produces **1,250 mB of lava** (`minecraft:lava`). The plan processes the maximum batches allowed by the available lava and output capacity: for example, 4,000 mB of lava yields 5,000 mB of lava while both catalysts remain in place. The recipe ID and filter type are `ae2lpt:lava_renewal` (priority -1). JEI/EMI show the 1,000 mB lava input, both retained catalysts and the actual 1,250 mB lava output; the recipe produces no item output.
### Crystal growth

The simulator reads installed budding blocks from `#c:budding_blocks` and keeps each budding block as a per-batch **catalyst** at its current grade: it is not consumed or degraded. Water is **fuel**: **each processing round of a family plan consumes a fixed 1,000 mB of water regardless of how many output batches it resolves** (the input tank only needs at least 1,000 mB; each budding block in stock supports one batch in the round and is retained for later rounds, with total batches also bounded by output capacity or Direct ME). Every batch produces the **base drops from breaking the matching mature crystal cluster** (without Silk Touch or Fortune), never the cluster block itself; ExtendedAE entro yields 4 entro crystals per batch. `ae2lpt:crystal_growth/<family>` recipes appear only for families whose mods are installed, and different families are separate plans that each need their own 1,000 mB round budget.

| Family | Budding block example | Drop | Count |
| --- | --- | --- | --- |
| Applied Energistics 2 quartz | `ae2:flawless_budding_quartz` | `ae2:certus_quartz_crystal` | 4 |
| ExtendedAE entro | `extendedae:entro_budding_fully` | `extendedae:entro_crystal` | 4 |
| ExtendedAE Plus lattra | `extendedae_plus:lattra_budding_fully` | `extendedae_plus:lattra_crystal` | 4 |
| Lightning Tech overload | `ae2lt:flawless_budding_overload_crystal` | `ae2lt:overload_crystal` | 4 |
| Neo ECO energized | `neoecoae:flawless_budding_energized_crystal` | `neoecoae:energized_crystal` | 4 |
| Neo ECO Prototype grette | `neoecoprototype:flawless_budding_grette` | `neoecoprototype:grette_crystal` | 2 (base roll is 2-4; simulator uses guaranteed minimum) |
| OmniSequence star marrow | `molecularmanipulator:flawless_star_marrow_parent_rock` | `molecularmanipulator:star_marrow_crystal` | 3 |
| AE2 Gravity Tech paradox | `ae2_gvt:almost_flawless_budding_paradox` | `ae2_gvt:paradox_crystal` | 1 |
| Data Energistics data crystal | `data_energistics:budding_data_crystal_1` | `data_energistics:data_dust` | 1 |

On 26.1.2 the currently installed mod set supplies the vanilla/AE2, ExtendedAE, Lightning Tech and Neo ECO families; additional families appear automatically when their mods are installed. The filter type is `ae2lpt:crystal_growth`. JEI/EMI shows the retained budding block, 1,000 mB water input and the actual drop output.

### Just Dire Things goo spreading

Normal goo blocks (`justdirethings:gooblock_tier1` through `gooblock_tier4`) are shared **catalysts**: they must be present but are never consumed. **Food is fuel**: each settlement round consumes exactly one food from the matching `#justdirethings:goo_revive_tier_N` tag (sugar/rotten flesh, nether wart/blaze powder, chorus fruit/ender pearl, sculk/sculk catalyst for tiers 1-4), once per settlement regardless of how many batches or blocks the plan converts. A goo can run recipes whose `tierRequirement` is at most its own tier; higher-tier goo runs lower-tier recipes and consumes its own tier's food fuel. A requirement of 0 or less can be run by any ordinary goo. FE goo from Just Dyna Things (charged tiers 1-4 and tier-5 `energized_goo`) is an alternative catalyst family that skips food fuel and instead consumes 10 mB of Poincare Recurrence Entropy as a raw fluid material per converted block (per batch).

- **Block spreading**: 8 ore-forming outputs yield 4 raw items each (for example an iron block becomes 4 Raw Ferricore, gold block becomes 4 Raw Blazegold, coal tiers produce 4 of the matching coal); other output blocks keep their block item 1:1. Known JDT raw-ore outputs are mapped first; injected raw-ore outputs are inferred from registered raw-item names when possible, otherwise kept 1:1. Injected tags and tier requirements are read live.
- **Fluid source spreading**: the four goo recipes `refined_t2/t3/t4_fluid_block-goospread` and `portal_fluid_block-goospread` convert one source fluid block per operation: 1,000 mB of `unrefined_t2/unrefined_t3/unrefined_t4_fluid_source` becomes 1,000 mB of the matching refined fuel, and 1,000 mB of `unstable_portal_fluid_source` becomes 1,000 mB of `portal_fluid_source`. The goo catalyst is retained (never consumed); one matching-tier food is consumed as fuel once per settlement round, while each batch consumes 1,000 mB of source fluid as a raw material and outputs 1,000 mB of target fluid. FE goo fluid-to-fluid conversion is not simulated because the single input tank cannot hold both the source fluid and its 10 mB entropy cost.
- **Fluid drops**: separate `justdirethings:fluiddroprecipe` recipes consume their catalyst item as a raw material (one per batch, multiplied by batches) and convert 1,000 mB of source fluid (raw fluid per batch) to 1,000 mB of target fluid per batch, such as water plus polymorphic catalyst to polymorphic fluid, or polymorphic fluid plus coal tiers/time crystal to other fuels. The catalyst item here is consumed per batch; only non-consumed inputs use the catalyst role.

Recipe IDs keep JDT's loaded ID with a `/goo_t<tier>` or `/entropy_t<tier>` suffix for ordinary or FE catalysts; recipe type IDs are `justdirethings:goospreadrecipe`, `justdirethings:goospreadrecipe_tag` (when present) and `justdirethings:fluiddroprecipe`. The `ae2lpt-world-simulator.toml` server config supports `allow`/`deny` by recipe ID, adapter type or namespace; injected recipes participate with their real loaded IDs.

## Parallel plans and Direct ME output

Each processing cycle allocates plans to all non-conflicting recipes in priority order (built-in adapters use priority -1; existing adapters use 0 or datapack values). One cycle can therefore run several recipes together instead of taking only the first match.

- Raw-material items are deducted at the batch multiplier and fuel items only once per plan settlement; catalysts such as goo blocks, budding blocks and recipe catalysts are never deducted (shared catalysts remain available to later plans, per-batch catalysts cap batches by available copies). Ordinary raw input fluids are deducted per batch; crystal growth and concrete water are fuel charged once at a fixed 1,000 mB per plan (consumed for crystal growth; concrete consumes and returns 1,000 mB once per settlement without multiplying water). When several plans compete for the same input fluid, its budget is split fairly by max-min batch allocation according to each plan's cost and raw/fuel role.
- Offline (or while not delivering directly to ME), plans that share the same visible output item or fluid share that slot/tank capacity; plans producing different outputs do not overfill the visible slots. Rejected/overflow products stay in the pending queue.
- With **Direct ME Network Access** enabled and the ME grid online, every due plan delivers its products directly into ME storage during the same server tick in which ingredients are restocked and processed. Accepted products never wait in the visible output slot or in the pending queue, so even four Speed Cards running a 1-tick cycle produce continuously without output blocking. Only products ME refuses (or a full/unavailable network) fall back to the pending queue; retries try ME first, then allowed active-output faces, then the visible output slot/tank.
- If preparing a special result fails, only that plan is stopped; products already completed by earlier plans remain. With Direct ME online, inputs determine batch size: output slot capacity does not cap the batch. Multiple Quantum Entangled Singularity pairs can be produced in one batch, each with its own frequency. Rejected products fill visible outputs first; any excess is saved with its exact fluid/key and amount and retried before a new batch is processed.

### Set a restock target

1. Enable **Direct ME Network Access** in the left toolbar. Put the desired item in an input slot, or right-click the machine with a filled container to add fluid to the input tank.
2. Hold **Shift** and right-click a filled item input slot or the input tank. The simulator saves that resource and its current quantity as that slot's restock target. Consumed resources are refilled from ME stock; if stock is missing and a Crafting Card is installed (at most one, in the right upgrade slots), it can request autocrafting when a matching pattern is available.
3. An empty configured slot shows a ghost icon and the target amount. **Shift-right-click** the empty slot or tank again to clear its target.

## Recipe browser and troubleshooting

Open JEI or EMI and search for **Loop World Crafting Simulator** (the recipe category uses this machine's name). Every display is generated from the live recipe manager: item outputs and fluid outputs are shown separately, retained catalysts are marked as catalysts, and concrete, crystal growth, goo spreading, goo fluid conversion and fluid drop recipes all appear when their mods/recipes are loaded. If a recipe is missing, check that the required mod is installed and enabled in `allow`/`deny`, and for JDT datapacks reload recipes. Use the `?` button in the machine UI to open this GuideME page.
