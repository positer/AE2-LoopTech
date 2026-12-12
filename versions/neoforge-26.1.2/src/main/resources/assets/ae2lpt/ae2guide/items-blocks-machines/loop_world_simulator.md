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

# Loop World Simulator

<BlockImage id="ae2lpt:loop_world_simulator" scale="5" />
<RecipeFor id="ae2lpt:loop_world_simulator" />

Put ingredients in the grid and fluid in the left tank. Products appear at the right.

Use **Active output** to enable or disable pushing products to adjacent machines, and **Output faces** to choose where products may leave. Redstone control can pause processing. Double-right-click a tank with an empty cursor to clear it.

The simulator can run offline and joins ME without a channel. With Direct ME Network Access enabled, the simulator sends products to ME after trying adjacent outputs.

### Set a restock target

1. Turn on **Direct ME Network Access** in the left toolbar. Place items in an input slot, or right-click the machine with a filled container to add fluid.
2. Hold **Shift** and right-click a filled item input slot or the input tank on the left. The simulator saves the resource and current quantity as that slot's restock target. It replenishes consumed resources from ME storage. To request crafting for a shortage when a pattern is available, install one **Crafting Card** in the upgrade slots on the right.
3. When the slot is empty, its ghost icon and number show the configured resource and target quantity. **Shift-right-click** the empty slot or tank to clear the target.

With Direct ME Network Access online, inputs determine batch size. Output slots and stack limits do not cap the batch. One batch can produce multiple pairs of Quantum Entangled Singularities, each pair with its own frequency. Rejected products fill the output slots. Any excess is saved and retried before another batch starts.
