---
navigation:
  parent: ae2lpt:ae2lpt-index.md
  title: Loop Pattern Provider Provider
  icon: ae2lpt:loop_pattern_provider_provider
  position: 62
categories:
- ae2lpt-crafting
item_ids:
- ae2lpt:loop_pattern_provider_provider
---

# Loop Pattern Provider Provider

<BlockImage id="ae2lpt:loop_pattern_provider_provider" scale="6" />

<RecipeFor id="ae2lpt:loop_pattern_provider_provider" />

One block requires one powered ME network channel and draws 0 AE/t at idle. Its pattern channels use no additional ME channels. Each block stores its own members and patterns.

## Channels and machines

Click **+** at the top to add a channel. Each library grows independently in rows of nine with a trailing empty row. Use **+** on its header to find providers. Unbound providers appear first. Search by connected machine name, item ID or coordinates.

The first member sets the provider type. Keep advanced processing, Loop Factory and virtual patterns in separate channels. Existing patterns also constrain membership. Conflicting channels pause dispatch. Use the header gear to manage members, even offline. Clicking a member row opens that machine's native UI directly; the **[Remove]** badge on the right keeps its unbind action. In the manage channel screen, click **Rename** to edit the channel name (leave blank or click **Default** to restore the numbered default). Removing a member preserves patterns. Empty the library and remove all members to switch types.

## Terminal and uploads

The Pattern Access Terminal reads and writes each channel separately. When all members are online and point to the same known machine, the channel uses its native machine group. Otherwise the block position and channel name identify it (using the custom channel name when set, or the numbered default). **Hide members** removes members from other broadcasters, the terminal and supported upload lists. You can still open each machine directly.

Successive tasks rotate among available members. Embedded MEK providers must match the machine model. For Mekanism addon machines (`mekenergistics` / `mekanismae`), place patterns only inside the broadcaster channel; bound machines do not need duplicate patterns. On 1.21.1, AE2MM Universal Factory, Reactor, Immersive Tower, and Mystic Projection controllers can also be bound directly, hiding their paired pattern assemblies when **Hide members** is enabled.

## Status States

- **Offline** (light level 0): disconnected from an active ME network; the core
  remains dim gray.
- **Online** (light level 7): connected and powered; the cyan side displays and
  white-gray Loop crystal core illuminate.
- **Broadcasting** (light level 12): held for 40 ticks after a pattern push
  succeeds, intensifying the crystal core and wave rings.
