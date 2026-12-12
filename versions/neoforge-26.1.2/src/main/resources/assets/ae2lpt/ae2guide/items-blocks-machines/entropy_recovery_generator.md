---
navigation:
  parent: ae2lpt:ae2lpt-index.md
  title: Entropy Recovery Generator
  icon: ae2lpt:1k_entropy_recovery_generator
  position: 101
categories:
- ae2lpt-factory-machines
item_ids:
- ae2lpt:1k_entropy_recovery_generator
- ae2lpt:4k_entropy_recovery_generator
- ae2lpt:16k_entropy_recovery_generator
- ae2lpt:64k_entropy_recovery_generator
- ae2lpt:256k_entropy_recovery_generator
- ae2lpt:1m_entropy_recovery_generator
- ae2lpt:4m_entropy_recovery_generator
- ae2lpt:16m_entropy_recovery_generator
- ae2lpt:64m_entropy_recovery_generator
- ae2lpt:256m_entropy_recovery_generator
---

# Entropy Recovery Generator

<BlockImage id="ae2lpt:1k_entropy_recovery_generator" scale="5" />
<RecipeFor id="ae2lpt:1k_entropy_recovery_generator" />

Right-click with a container of Poincaré Recurrence Entropy to fill the 8,000 mB tank. Every face also accepts fluid and supports passive FE extraction.

Generators come in five k tiers and five M tiers, from 1k to 256M. Use the matching Loop Storage Core in the center of the crafting grid and the previous generator tier when upgrading. Each tick consumes 2 mB and generates four times the core's nominal size. Up to four Acceleration Cards each double production. Put a chargeable tool in the charging slot. The screen shows current FE/t. The leftmost vertical gauge shows the FE buffer fill. Hover over it for the exact reserve and capacity, which holds 8,000 ticks of rated production.

Use the left toolbar to configure redstone, active output and faces. Enable Direct ME Network Access to draw fuel from ME and offer power to adjacent outputs first. The generator converts the remaining power to AE to supply the ME network first. It stores any overflow as Applied Flux FE when available and keeps any unaccepted FE in its own buffer.

One Loop Card fits in the four upgrade slots. Each cycle requires 2 mB of Poincaré Recurrence Entropy and returns 2 mB at one eighth of the power output with the same number of Acceleration Cards. With Direct ME Network Access enabled, the generator sends the refund to ME. Any unaccepted entropy stays in the fuel tank for reuse. Network access also keeps exporting buffered energy and refunds while redstone pauses production.
