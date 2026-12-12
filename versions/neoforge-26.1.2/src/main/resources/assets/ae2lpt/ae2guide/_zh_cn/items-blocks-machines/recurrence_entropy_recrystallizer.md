---
navigation:
  parent: ae2lpt:ae2lpt-index.md
  title: 回归熵重结晶器
  icon: ae2lpt:recurrence_entropy_recrystallizer
  position: 101
categories:
- ae2lpt-factory-machines
item_ids:
- ae2lpt:recurrence_entropy_recrystallizer
---

# 回归熵重结晶器

<BlockImage id="ae2lpt:recurrence_entropy_recrystallizer" scale="5" />
<RecipeFor id="ae2lpt:recurrence_entropy_recrystallizer" />

JEI 可查看催化残骸、普通矿石和深层矿石三组配方。机器运行时，输入物品在装配室中央悬浮，白色粒子从内部向它收束。

未连接 ME 或关闭网络交互时，回归熵重结晶器根据当前物品、庞加莱回归熵和九格输出的剩余空间，每轮处理能完成的最大批量。

- 每块下界合金碎片作为催化剂，消耗 10 mB 回归熵并产出 4 块远古残骸。64 块碎片消耗 640 mB，产出 256 块残骸，碎片全部保留。
- 每块基材消耗自身和 1 mB 回归熵，随机产出一块矿石。圆石或石头产普通矿石，深板岩或深板岩圆石产深层矿石。矿种包括钻石、绿宝石、铁、铜、红石和青金石。离线时只抽取输出格能容纳的矿种。

Shift + 右键输入槽可记录资源及数量。对相同内容再次操作，或对空槽操作，可清除预设。开启直接 ME 网络访问后自动补货。安装合成卡后，设备可通过通电的 ME 合成 CPU 请求可合成的缺料。

设备可离线运行，接入 ME 无需频道。六面均支持被动供料和抽取产物。开启主动输出后优先向已启用的面推送，开启直接 ME 网络访问后余量可入库。当前两条配方均产出物品。红石控制可以暂停机器。

四个升级槽支持加速卡，也可装一张合成卡。零到四张加速卡对应 20、10、5、3、1 tick。处理到期当刻即尝试输出。

开启网络交互且 ME 在线时，批量由输入决定，输出格数和堆叠上限不限制同批输出。联网后六种矿石均可抽取，九格已满也能直接入网。未接收的产物先放入输出槽，超出的部分保留并重试，腾出空间后再开下一批。
