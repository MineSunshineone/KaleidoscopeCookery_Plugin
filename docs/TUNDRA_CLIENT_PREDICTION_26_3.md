# 寒带疾行：26.3 可选客户端预测

目前是候选实现，未作为默认插件或通用客户端依赖交付。插件继续在饮用者连接的实体类型标签同步里附加 `ict_kaleidoscope:tundra_prediction/v1`。它开启本地玩家的地面预测。若原始细雪标签没有 Player，插件同时追加 Player（留给纯原版客户端做本地碰撞），并以 `ict_kaleidoscope:tundra_prediction/synthetic_snow_v1` 明确标明该成员是插件临时追加的。两枚标记都不加入服务端注册表、不入存档。原始数据包实际允许 Player 时不标成临时成员；恢复按最新原始快照，不清真正的数据包成员。

Fabric 客户端按原 Mod 的**受判定实体是否具有效果**判断细雪。自己的效果由连接标记决定；远端效果由服务端按原生追踪关系下发 `ict_kaleidoscope:tundra_prediction/tracked_v1`，只发开启／清除和已生效实体刚进入追踪时的状态，包内带实体 ID 和 UUID。客户端只接受当前游戏连接和当前世界中对应的真实实体，移除、跨世界或换连不继承。纯原版客户端忽略这个未知的客户端包。没有客户端回包、命令、常驻属性或逐刻位置修正。

对于无效果的远端 Player，Fabric 只绕过插件临时附加的类型成员，仍执行皮革靴判断并尊重真正的数据包成员。已同步的本地／远端生效实体都在 `Entity.getBlockSpeedFactor` 入口读取真实支撑块：七种原 Mod 冷地使用 `1.1f + max(1 - friction, 0) * .5f`，其余分支保留游戏原值。不修改速度属性、空气阻力、Y 轴或移动包，双端共享其 Java 公式。

## 产物与验证

服务器仍构建 `shadowJar`，组件由独立的 `tundraPredictionClientJar` 生成，只包含 Fabric 元数据、四个客户端 Mixin、受控载荷解码器和预测类；不把客户端类放进插件，也不内嵌 Minecraft、Fabric Loader、Mixin 或 Fabric API。`tundraClientClasspathFile` 是 Java 25 使用的 26.3 客户端依赖类路径文本（使用构建系统的路径分隔符），`tundraClientMixinJar` 是编译使用的 Mixin JAR。若无需组件，不配置这两个参数即可正常构建插件。

```powershell
.\gradlew.bat --offline shadowJar tundraPredictionClientJar verifyTundraPredictionWire verifyTundraSnowProjection `
  "-PbinaryEffectsServerDir=<本地26.3测试端>" `
  "-PtundraClientClasspathFile=<本地26.3类路径文本>" `
  "-PtundraClientMixinJar=<本地Mixin JAR>"
```

两项合约与两个 JAR 已构建。附属总仓的 `coverage/CE_TUNDRA_FABRIC_TRACKED_20261204.md` 记录双 Fabric 的实际冷启动、分人真茶／真奶、追踪范围往返和细雪落点。该测试使用独立世界及一份仅更换厨房相关类的 JAR，未替换常驻测试服上的厨房 JAR。其后的 `coverage/CE_TUNDRA_MIXED_MOTION_20261204.md` 补验了同一候选的混连：纯原版本人的细雪落点通过，但远端逐人表现和冰面加速仍依赖组件；Fabric 的蓝冰、石头和蓝冰→石头冲跳已通过。真实数据包重载（当前端不注册命令）以及源 Mod 多人场景实机复演仍未签收。
