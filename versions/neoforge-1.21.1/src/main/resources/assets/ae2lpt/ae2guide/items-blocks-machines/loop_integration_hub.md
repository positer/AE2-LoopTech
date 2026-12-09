---
navigation:
  parent: ae2lpt:ae2lpt-index.md
  title: Loop Integration Hub
  icon: ae2lpt:loop_integration_hub_frame
  position: 10
categories:
- ae2lpt-hub
item_ids:
- ae2lpt:loop_integration_hub_frame
- ae2lpt:loop_integration_hub_glass
---

# Loop Integration Hub

<Row>
  <BlockImage id="ae2lpt:loop_integration_hub_frame" scale="5" />
  <BlockImage id="ae2lpt:loop_integration_hub_glass" scale="5" />
  <BlockImage id="ae2lpt:loop_integration_hub_placeholder" scale="5" />
</Row>

The **Loop Integration Hub** consolidates single-block ME machines and supported addon components into a rectangular structure with one shared ME network. Both the **Loop Integration Hub Frame** and **Loop Integration Hub Structural Glass** share this guide entry.

## Recipes

<RecipeFor id="ae2lpt:loop_integration_hub_frame" />
<RecipeFor id="ae2lpt:loop_integration_hub_glass" />
<RecipeFor id="ae2lpt:loop_integration_hub_placeholder" />

## Multiblock Construction

* **Dimensions**: Length, width and height can each be **3 to 13 blocks**, inclusive.
* **Shell**: Build all 12 edges and 8 corners with **Loop Integration Hub Frames**. Fill the rest of each face with **Structural Glass** or a supported member.
* **Interior**: Every interior cell must hold either a single-block ME device / supported addon component or a **Loop Integration Hub Placeholder**. Leaving any air, plain solid blocks, or cables inside prevents the multiblock from forming.

| Length × width × height | Frames | Face cells (glass or members) | Interior cells |
| --- | --- | --- | --- |
| 3×3×3 | 20 | 6 | 1 |
| 3×5×13 | 68 | 94 | 33 |
| 5×5×5 | 44 | 54 | 27 |
| 13×13×13 | 140 | 726 | 1331 |

## Interaction & Behaviour

* **Opening UI**: Right-click any formed frame or structural glass block with an empty hand. If the hub contains **exactly one** distinct openable member (counting each merged vanilla crafting CPU cluster once), its native menu opens directly; otherwise, the paged Integration Hub member list opens. Right-click an exposed member to open its native panel.
* **Upgrades**: Sneak-right-click a formed shell block with compatible AE2 upgrade cards to distribute them across eligible members in stable position order.
* **Network & Channels**: The formed hub itself consumes **1 channel**. Standard internal ME Controllers provide a **6 × 32 = 192** base channel budget shared across all shell faces.
* **Crafting & Patterns**: Vanilla crafting CPU parts on the faces and in the interior form a single native AE2 CPU cluster. Supported add-on multiblocks also use eligible members in both locations. Standard pattern providers expose their pattern slots through the shell. Independent multiblock addon systems keep their native rules inside the hub volume.
* **Disassembly**: Breaking any shell block cleanly unbinds the hub without copying, emptying, or destroying internal machines or their stored inventories. Rebuilding the shell reconnects the original block entities.
