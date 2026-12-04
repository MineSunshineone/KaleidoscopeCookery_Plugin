# 寒带疾行：26.3 可选客户端预测

目前是候选实现，未作为默认插件或通用客户端依赖交付。插件继续在饮用者连接的实体类型标签同步里附加 `ict_kaleidoscope:tundra_prediction/v1`。它开启本地玩家的地面预测。若原始细雪标签没有 Player，插件同时追加 Player（留给纯原版客户端做本地碰撞），并以 `ict_kaleidoscope:tundra_prediction/synthetic_snow_v1` 明确标明该成员是插件临时追加的。两枚标记都不加入服务端注册表、不入存档。原始数据包实际允许 Player 时不标成临时成员；恢复按最新原始快照，不清真正的数据包成员。

Fabric 客户端按原 Mod 的**受判定实体是否具有效果**判断细雪。自己的效果由连接标记决定；远端效果由服务端按原生追踪关系下发 `ict_kaleidoscope:tundra_prediction/tracked_v1`，只发开启／清除和已生效实体刚进入追踪时的状态，包内带实体 ID 和 UUID。客户端只接受当前游戏连接和当前世界中对应的真实实体，移除、跨世界或换连不继承。纯原版客户端忽略这个未知的客户端包。没有客户端回包、命令、常驻属性或逐刻位置修正。

对于无效果的远端 Player，Fabric 只绕过插件临时附加的类型成员，仍执行皮革靴判断并尊重真正的数据包成员。已同步的本地／远端生效实体都在 `Entity.getBlockSpeedFactor` 入口读取真实支撑块：七种原 Mod 冷地使用 `1.1f + max(1 - friction, 0) * .5f`，其余分支保留游戏原值。不修改速度属性、空气阻力、Y 轴或移动包，双端共享其 Java 公式。

## 下界热带炽足

同一 Fabric 组件可在安装对应下界插件的服务端接收 `ict_kaleidoscope:tropical_prediction/tracked_v1`，与厨房寒带状态独立。两种追踪消息都按网络序传实体 `int32`、UUID 两个 `int64`、状态 `uint8`（只接受 `0` 或 `1`）；零长度代表该通道状态清除。没有客户端回包。客户端本地状态按连接和自身 UUID 保留，远端按当前世界与已生成的实体匹配。

热带只在 `minecraft:the_nether` 的 `LivingEntity.getBlockSpeedFactor` 入口使用实际支撑块与已同步移动效率；这样不会再套一次 `LivingEntity` 的原生插值。主世界仍走普通原版计算。附属总仓 `coverage/CE_NETHER_TROPICAL_PREDICTION_20261204.md` 记录真烈焰汤下的实际前进、双真人追踪、效率 `0.5`、往返原维度和真奶清除。未装组件的原版客户端不使用该地形预测。

## 中式美食岩浆畅游

新版中式插件通过同一追踪格式、独立通道 `ict_kaleidoscope:lava_swim_prediction/tracked_v1` 下发状态。客户端只在生效实体脚下确为原生岩浆时改流体输入和深度，在实际摄影机浸入岩浆时改 `FogRenderer` 的雾色与距离；没有把岩浆方块换成水，也没有向服务器提交客户端效果状态。未生效实体、水池和干地保留原版规则。

`coverage/CE_CHINESE_LAVA_SWIM_PREDICTION_20261204.md` 记录真冒菜与真奶、液下真实水平移动／上浮、实际渲染参数、远端追踪及共享下界回归。这些实测不等于源 Mod 全轨迹逐帧相同；未装组件的客户端不获得上述运动预测和雾。

## 酒馆微醺

安装对应酒馆插件时，`ict_kaleidoscope:tipsy_prediction/tracked_v1` 只让受到效果的本地玩家获得镜头滚转。按原 Forge `CameraAnglesEvent`，在相机已经对准实体、视图矩阵与剔除体尚未生成时加入 `sin(t/19)×0.6 + cos(t/13)×0.3 + sin(t/9)×0.1` 度，`t` 为本地角色年龄加渲染插值。角色的朝向、位置和输入不变。纯原版客户端不处理该消息；这不是 `reverse_gravity` 倒置视角、水上行走或瞬发的 `upside_down` 实体命名。

附属总仓 `coverage/CE_TAVERN_TIPSY_CAMERA_20261204.md` 记录真实鸡尾酒、双人隔离、牛奶、生效重连和真实到期。

## 世界名酒船长的馈赠

酒馆服务端只向已加入的连接发出空的 `ict_kaleidoscope:captain_collision_v1` 能力邀请，组件最多对当前监听器应答一次；应答不能施加效果。服务端继续为非玩家计算水面，也为确认装有组件且效果真实生效的玩家计算。客户端收到 `ict_kaleidoscope:captain_prediction/tracked_v1` 后，在原生碰撞结束、移动结果提交前按 12 个原版偏移采样水流体标签和自身高度。潜行和向上移动保留原结果。没有组件的玩家只保留服务端效果时钟，不改变其本地水面预测。

附属总仓 `coverage/CE_CAPTAIN_PLAYER_COLLISION_20261204.md` 记录品质 3 真饮、静水活动与纯原版连接对照；新版玩家流水／含水与到期见附属总仓 `coverage/CE_CAPTAIN_TERRAIN_LIFECYCLE_20261204.md`。

## 产物与验证

服务器仍构建 `shadowJar`，组件由独立的 `tundraPredictionClientJar` 生成，只包含 Fabric 元数据、十个客户端 Mixin、受控载荷解码器和预测类；不把客户端类放进插件，也不内嵌 Minecraft、Fabric Loader、Mixin 或 Fabric API。`tundraClientClasspathFile` 是 Java 25 使用的 26.3 客户端依赖类路径文本（使用构建系统的路径分隔符），`tundraClientMixinJar` 是编译使用的 Mixin JAR。若无需组件，不配置这两个参数即可正常构建插件。

```powershell
.\gradlew.bat --offline shadowJar tundraPredictionClientJar verifyTundraPredictionWire verifyTundraSnowProjection `
  "-PbinaryEffectsServerDir=<本地26.3测试端>" `
  "-PtundraClientClasspathFile=<本地26.3类路径文本>" `
  "-PtundraClientMixinJar=<本地Mixin JAR>"
```

两项合约与两个 JAR 已构建。附属总仓的 `coverage/CE_TUNDRA_FABRIC_TRACKED_20261204.md` 记录双 Fabric 的实际冷启动、分人真茶／真奶、追踪范围往返和细雪落点。该测试使用独立世界及一份仅更换厨房相关类的 JAR，未替换常驻测试服上的厨房 JAR。其后的 `coverage/CE_TUNDRA_MIXED_MOTION_20261204.md` 补验了同一候选的混连：纯原版本人的细雪落点通过，但远端逐人表现和冰面加速仍依赖组件；Fabric 的蓝冰、石头和蓝冰→石头冲跳已通过。真实数据包重载（当前端不注册命令）以及源 Mod 多人场景实机复演仍未签收。


### 酒饮世界反重力（部分实机验收）

酒馆服务端先用 `ict_kaleidoscope:liquor_motion_v1` 在当前连接协商。服务端只给确认支持且效果生效的玩家启用反重力原生物理，再通过 `ict_kaleidoscope:reverse_gravity_prediction/gated_v1` 投影状态，组件按监听器、实体编号与 UUID 校验。旧的无协商投影不再使用。镜头滚转检查本地玩家，镜头位移检查实际相机跟随的玩家；反重力的 `+540.35394°` 可与微醺相加，镜头与视锥使用同一偏移。角色移动在原生玩家 tick、跳跃、输入和悬浮路径处理；模型以每次提取的实体状态为准，退出效果后不遗留翻转。互动眼位与相机位置分别挂接，不重复加同一偏移。

附属总仓 `coverage/CE_WORLD_LIQUOR_REVERSE_GRAVITY_LIVE_20261204.md` 已记录真实饮用、顶面移动、远端模型、自然到期与真奶。更新的 `coverage/CE_WORLD_LIQUOR_PAIRED_MOTION_20261204.md` 确认了普通原版的状态分岔已消除：原版客户端只保留饮用、时钟及牛奶，不接受倒置物理／眼位／模型。协商后的本地多段跳用服务端 `multi_jump_prediction/self_v1` 的有效品质，按源 `LocalPlayer.aiStep` 入口计算，不与服务端已有普通跳跃回退叠加。普通／反向多段跳、实际创造飞行和带双效果重连均已在联机验证；跨世界、死亡与特殊介质不在本次验收内。
