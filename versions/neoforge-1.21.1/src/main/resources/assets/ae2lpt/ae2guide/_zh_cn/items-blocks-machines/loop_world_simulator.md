---
navigation:
  parent: ae2lpt:ae2lpt-index.md
  title: 循环世界合成模拟器
  icon: ae2lpt:loop_world_simulator
  position: 100
categories:
- ae2lpt-factory-machines
item_ids:
- ae2lpt:loop_world_simulator
---

# 循环世界合成模拟器

<BlockImage id="ae2lpt:loop_world_simulator" scale="5" />
<RecipeFor id="ae2lpt:loop_world_simulator" />

将原料放入九宫格，流体放入左侧储罐。产物出现在右侧。

用**主动输出**开启或关闭向相邻设备推送产物，用**允许输出面**选择哪些面允许输出。红石控制可暂停加工。光标为空时双击鼠标右键可清空储罐。

本机可独立运行，接入 ME 时不占用频道。

开启直接与 ME 网络交互后，产物先送向相邻面，再送入 ME。

### 设置预设缓存

1. 打开左侧的**直接与 ME 网络交互**，向输入槽放入物品，或用装有流体的容器右键机器灌入流体。
2. 按住 **Shift**，右键有内容的物品输入槽或左侧输入流体槽。机器将当前资源和数量保存为该槽的预设缓存。原料被消耗后，机器从 ME 补足预设数量，库存不足时，装有**合成卡**且网络有对应配方才会发起合成。右侧四个升级槽中最多装一张合成卡。
3. 槽位空时，虚影及数字分别表示已设定的资源和预设数量。对空槽再次按 **Shift + 右键**即可解除预设。

开启网络交互且 ME 在线时，批量由输入决定，输出格数和堆叠上限不限制同批输出。例如一次可产出多对量子缠绕奇点，每对同频、各对频率不同。未接收的产物先放入输出槽，超出的部分保留并重试，腾出空间后再开下一批。
