---
navigation:
  parent: ae2lpt:ae2lpt-index.md
  title: 循环集成中枢
  icon: ae2lpt:loop_integration_hub_frame
  position: 10
categories:
- ae2lpt-hub
item_ids:
- ae2lpt:loop_integration_hub_frame
- ae2lpt:loop_integration_hub_glass
---

# 循环集成中枢

<Row>
  <BlockImage id="ae2lpt:loop_integration_hub_frame" scale="5" />
  <BlockImage id="ae2lpt:loop_integration_hub_glass" scale="5" />
  <BlockImage id="ae2lpt:loop_integration_hub_placeholder" scale="5" />
</Row>

**循环集成中枢** 可将多台单方块 ME 机器与支持中枢适配的附属组件收敛到同一座长方体中，共享 ME 网络。**循环集成中枢框架** 与 **循环集成中枢结构玻璃** 共享本指导入口。

## 合成配方

<RecipeFor id="ae2lpt:loop_integration_hub_frame" />
<RecipeFor id="ae2lpt:loop_integration_hub_glass" />
<RecipeFor id="ae2lpt:loop_integration_hub_placeholder" />

## 多方块搭建

* **尺寸范围**：长、宽、高分别可取 **3 至 13 格**，包含两端。
* **外壳结构**：8 个角与 12 条棱使用 **循环集成中枢框架**，六个面的其余位置可以放 **循环集成中枢结构玻璃**，也可以放中枢支持的 ME 设备或附属成员。
* **内部填充**：内部每一格均须放置单方块 ME 设备、受支持的附属组件或 **循环集成中枢占位符**。内部留空（空气）、普通实心方块或线缆/部件容器都会阻止结构成型。

| 长 × 宽 × 高 | 框架数量 | 面内格数（玻璃或成员） | 内部总格数 |
| --- | --- | --- | --- |
| 3×3×3 | 20 | 6 | 1 |
| 3×5×13 | 68 | 94 | 33 |
| 5×5×5 | 44 | 54 | 27 |
| 13×13×13 | 140 | 726 | 1331 |

## 交互与网络规则

* **打开界面**：空手右键已成型的框架或结构玻璃即可访问中枢。右键面上的设备直接使用该设备的原生面板。若中枢内外去重后**恰好只有 1 个**可打开界面的成员（已合并的原版合成 CPU 集群计为 1 个），会直接打开该成员的原生界面；否则打开分页的中枢成员列表。
* **批量安装升级卡**：手持适用的 AE2 升级卡潜行右键任意成型外壳方块，可按稳定位置顺序依次分配给仍有容量的成员。
* **网络与频道**：成型的中枢本身占 **1** 个频道；内置普通 ME 控制器提供 **6 × 32 = 192** 基础频道总额，外壳框架和玻璃提供中枢的对外接口，面上设备保有自己的原生连接面，多面接线共享同一总额。
* **合成与样板聚合**：面上和内部的原生合成 CPU 组件共同组成一个原生 CPU 集群，支持强制成型的附属多方块也同时使用面上和内部的成员；常规样板供应器将其样板槽对外聚合暴露；具备独立多方块/专属引擎逻辑的附属组件保持各自的原生结构与调度规则。
* **拆壳与重建**：拆除任意外壳方块仅会解除中枢托管，不会复制、搬空或销毁任何内部机器及其库存；重新补齐外壳后仍关联原有的方块实体。
