# 附属分口料理

`ict.minesunshineone.cookery.dish` 为附属的单格原版料理提供共享行为，注册入口仍为厨房的 `BlockBehaviors`、`ItemBehaviors`。CE 配置负责模型、朝向、分口状态、品质状态、食物参数、效果列表与掉落；没有餐盘实体数据或逐 tick 任务，显示仍由 CE 提供。

当前接入 Nether 4 种、ChineseFood 8 种、End 8 种。双格龙头料理尚待两格事务实现，未挂上单格行为。三个附属仍单独打包；安装兼容厨房后自动选择 `compat/dish-blocks.yml`，没有厨房时保留普通物品与无自定义行为的静态方块配置。

原版语义：普通右键方块可以放置，手持右键空气继续吃整份；放置不要求潜行。每次吃一口增加 bites，达到 max 仍留下最终模型，下次交互才移除并掉容器。未动过的料理破坏掉本体，动过后掉容器。每口效果与整份物品效果分开配置，品质作用于营养及效果时长。比较器沿用 `(3-bites)*5`，输出夹在原版合法的 0–15。

整份物品使用原生 use_remainder 归还碗、花盆或龙蛋壳。厨房 `DishCarrierListener` 对已经带原生返容器的物品跳过补发，避免精确配方登记的 carrier 与原生组件各给一份；没有原生返容器的旧物品继续走原有配方查表路径。

饱和度刻意保留原版实际调用语义：`FoodBiteBlock` 将 `FoodProperties.saturation()` 乘品质后传入 `FoodData.eat(int,float)`，第二参数在该接口里再次作为倍率乘以本口营养及 2。已核对固定厨房源提交和本地 Minecraft 1.21.1 原始客户端中的 `cpq`/`cpp`/`cpr$a` 字节码，不能把它简化成直接加原食物饱和度点数。整份物品仍按正常食物组件计算，两条路径不合并。

`FlexMatcher.buildDish` 新增稳定的 `kaleidoscopecookery:dish_quality` 标签；摆放写入 quality 0–3，无标签为默认 4。未食用本体掉落通过同一厨房成品构建方法恢复品质和食物组件。旧物品如果只有 lore 没有标签，当前不推断品质，按原版无品质值处理；重命名和 lore 不会被当作可信品质数据。

Folia 交互和放置检查玩家、方块区域归属及保护权限；吃一口发出可取消 `FoodLevelChangeEvent`，空盘回收经过 `BlockBreakEvent`，保护/事件后重新核对状态。放置强制初始 bites，不能通过 item block_state 伪造剩余口数或品质；CE 的标准放置取消/扣物流程保留。

配置重载时为五种品质预建效果函数，交互不重新解析函数。形状借用现有 `TeaTrayShapes` 的重载绑定/停用恢复流程；同一监听器现在覆盖两类源料理，茶盘语义未变。

这批全套隔离资源使用 CE `block.serverside-blocks: 5000`。部署应同时更新厨房兼容 JAR、相应附属 JAR 和已有厨房资源包；不能下调已使用的槽位。实际证据位于附属仓库 `coverage/binary/native-source-dishes.json`。

仍未完成：双格料理、旧 lore 品质迁移、源闲置客户端粒子、barrier 载体客户端碰撞/选框、客户端实景和网络输入验收、跨区/存档/多人负载。不能把此批服务端检查称为全部附属还原。
