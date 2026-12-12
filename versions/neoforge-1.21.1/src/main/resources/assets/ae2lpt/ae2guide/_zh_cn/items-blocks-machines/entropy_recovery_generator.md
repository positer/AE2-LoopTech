---
navigation:
  parent: ae2lpt:ae2lpt-index.md
  title: 回归熵能回收发电机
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

# 回归熵能回收发电机

<BlockImage id="ae2lpt:1k_entropy_recovery_generator" scale="5" />
<RecipeFor id="ae2lpt:1k_entropy_recovery_generator" />

用装有庞加莱回归熵的容器右键灌装。燃料罐容纳 8,000 mB，六面可被动灌入流体和抽取 FE。

发电机提供 1k、4k、16k、64k、256k 及 1M、4M、16M、64M、256M 十档。配方中心使用同档循环存储核心，升级时还需上一档发电机。每 tick 消耗 2 mB，按循环存储核心标称档位的四倍发电。四张加速卡最多放大至 16 倍。把需充电的工具放在唯一的充能槽内。面板显示实时发电量，最左侧竖条显示 FE 缓存占比。悬停竖条可查看储量和上限，上限相当于 8,000 tick 的额定产量。

用左侧按钮配置红石、主动输出和输出面。开启直接与 ME 网络交互后，机器可自动从 ME 存储取用回归熵，并在相邻面主动输出后将剩余电力优先转为 AE，为 ME 网络供电。AE 无法接收的部分可作为 Applied Flux 的 FE Key 入库，其余电力保留在机器缓存中。

每台发电机可在四个升级槽中装一张循环卡。每次发电仍需 2 mB 庞加莱回归熵，完成后返还 2 mB，发电量降为相同加速卡数量下的 1/8。开启网络交互时，返还的熵优先送回 ME，网络未接收的部分留在燃料罐中供下一次使用。开启网络交互后，即使红石暂停发电，也会继续输出已有的电力和返还的熵。
