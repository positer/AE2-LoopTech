---
navigation:
  parent: ae2lpt:ae2lpt-index.md
  title: Recurrence Entropy Recrystallizer
  icon: ae2lpt:recurrence_entropy_recrystallizer
  position: 101
categories:
- ae2lpt-factory-machines
item_ids:
- ae2lpt:recurrence_entropy_recrystallizer
---

# Recurrence Entropy Recrystallizer

<BlockImage id="ae2lpt:recurrence_entropy_recrystallizer" scale="5" />
<RecipeFor id="ae2lpt:recurrence_entropy_recrystallizer" />

JEI lists the catalyst recipe and both ore groups. While running, the input floats in the chamber and white particles move inward.

Without direct ME access, the Recurrence Entropy Recrystallizer processes the largest batch that fits the current input, Poincaré Recurrence Entropy and nine output slots.

- Each Netherite Scrap in the input acts as a catalyst. Spend 10 mB per scrap to produce four Ancient Debris. A full stack of 64 scraps produces 256 Ancient Debris for 640 mB and keeps all 64 scraps.
- Each block of material consumes 1 mB and produces one randomly selected ore block. Cobblestone and Stone yield normal ores. Deepslate and Cobbled Deepslate yield deepslate ores. Both can produce diamond, emerald, iron, copper, redstone or lapis ore. Offline, the machine rolls among products it has room to store.

Shift-right-click either input to remember the resource and amount. Repeat with the same contents, or click an empty input, to clear its target. Direct ME Network Access keeps the targets stocked. A Crafting Card lets the machine request missing craftable resources through an active ME crafting CPU.

The machine runs offline and joins ME without a channel. All six faces accept passive input and allow passive extraction from the outputs. Active Output pushes to enabled faces first and Direct ME Network Access sends remaining products to ME. Both recipes produce items. Redstone Control can pause the machine.

Four upgrade slots accept Acceleration Cards or one Crafting Card. With zero to four Acceleration Cards the cycle takes 20, 10, 5, 3 or 1 tick. When a cycle finishes, the machine starts output that same tick.

With Direct ME Network Access online, inputs determine batch size. Output slots and stack limits do not cap the batch. All six ores can roll even when the nine output slots are full. Rejected products fill the output slots. Any excess is saved and retried before another batch starts.
