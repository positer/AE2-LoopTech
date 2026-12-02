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

The **Loop Integration Hub** consolidates single-block ME machines and supported addon components into one shared cube, exposing one combined ME host on any shell face. Both the **Loop Integration Hub Frame** and **Loop Integration Hub Structural Glass** share this guide entry.

## Recipes

<RecipeFor id="ae2lpt:loop_integration_hub_frame" />
<RecipeFor id="ae2lpt:loop_integration_hub_glass" />
<RecipeFor id="ae2lpt:loop_integration_hub_placeholder" />

## Multiblock Construction

* **Dimensions**: Any hollow cube from **3×3×3** up to **13×13×13** (both odd and even side lengths are valid).
* **Shell**: Place **Loop Integration Hub Frames** along all 8 corners and 12 edges, and fill the interior of all 6 faces with **Loop Integration Hub Structural Glass**.
* **Interior**: Every interior cell must hold either a single-block ME device / supported addon component or a **Loop Integration Hub Placeholder**. Leaving any air, plain solid blocks, or cables inside prevents the multiblock from forming.

| Cube Size | Frames (`12n - 16`) | Structural Glass (`6(n - 2)^2`) | Interior (`(n - 2)^3`) |
| --- | --- | --- | --- |
| 3×3×3 | 20 | 6 | 1 |
| 5×5×5 | 44 | 54 | 27 |
| 13×13×13 | 140 | 726 | 1331 |

## Interaction & Behaviour

* **Opening UI**: Right-click any formed frame or structural glass block with an empty hand. If the hub contains **exactly one** distinct openable member (counting each merged vanilla crafting CPU cluster once), its native menu opens directly; otherwise, the paged Integration Hub member list opens.
* **Upgrades**: Sneak-right-click a formed shell block with compatible AE2 upgrade cards to distribute them across eligible internal machines in stable position order.
* **Network & Channels**: The formed hub itself consumes **1 channel**. Standard internal ME Controllers provide a **6 × 32 = 192** base channel budget shared across all shell faces.
* **Crafting & Patterns**: Vanilla `CraftingBlockEntity` units inside form a single native AE2 crafting CPU cluster, and standard pattern providers expose their pattern slots externally through the shell. Independent multiblock addon systems keep their native rules inside the hub volume.
* **Disassembly**: Breaking any shell block cleanly unbinds the hub without copying, emptying, or destroying internal machines or their stored inventories. Rebuilding the shell reconnects the original block entities.
