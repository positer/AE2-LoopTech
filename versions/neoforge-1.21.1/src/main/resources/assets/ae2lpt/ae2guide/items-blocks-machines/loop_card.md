---
navigation:
  parent: ae2lpt:ae2lpt-index.md
  title: Loop Card
  icon: ae2lpt:loop_card
  position: 120
categories:
- ae2lpt-storage-materials
item_ids:
- ae2lpt:loop_card
---

# Loop Card

<ItemImage id="ae2lpt:loop_card" scale="4" />

<RecipeFor id="ae2lpt:loop_card" />

Craft one Advanced Card and one Loop Crystal together in any arrangement.
The Loop Card fits a [Crafting Ripper](crafting_ripper.md), an [Entropy Recovery Generator](entropy_recovery_generator.md), or any
[Portable Loop Storage Cell](loop_storage_cells.md). Only one is needed per device.

## Crafting Ripper

The card publishes automatically discovered, encodable crafting, smithing and
stonecutting recipes. Manual patterns remain editable in the scrollable inventory.
Installed patterns exclusively select recipes for their exact outputs, including
components; automatic alternatives for those outputs are excluded even when
manual ingredients are missing. Other outputs retain all encodable automatic recipes.

## Portable charging

Install the card in a portable cell's existing upgrade slots. Stored FE is then
converted into its AE battery using AE2's configured unit conversion and native
charge limit. It can recharge an empty AE battery. No stored FE is created, and
charging stops when the battery is full or the card is removed.

An AE2 energy-storage addon must provide the FE storage key. AE2LpT does not add
a new required mod. For example, store FE in a portable cell, install a Loop Card
and carry it: the card consumes the stored FE as the terminal battery recharges.

## Portable capacitor

A portable cell with **stored FE and positive AE charge** also exposes its FE
through NeoForge's item energy capability. Other mods that query or extract from
this standard capability can use it as a carried energy source. This does not
require a Loop Card; the card supplies automatic AE recharging.

At zero AE charge the capacitor is unavailable until the cell is recharged.
Legacy integer energy queries saturate at their API maximum while the real stored
amount remains 64-bit; the newer energy interface reports long amounts directly.

## Entropy recycling

One Loop Card fits in the four upgrade slots. Each cycle requires 2 mB of Poincaré Recurrence Entropy and returns 2 mB at one eighth of the power output with the same number of Acceleration Cards. With Direct ME Network Access enabled, the generator sends the refund to ME. Any unaccepted entropy stays in the fuel tank for reuse.
