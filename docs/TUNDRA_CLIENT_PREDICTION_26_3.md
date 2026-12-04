# 寒带疾行：26.3 可选客户端预测

目前是候选实现，未作为默认插件或通用客户端依赖交付。插件在同一条真实实体类型标签同步里，按连接附加 `ict_kaleidoscope:tundra_prediction/v1`：生效时是唯一的 Player 实体类型网络 ID，恢复时为空。这个命名空间键保留给插件；它不加入服务端标签注册表，也不进入存档。未装组件的客户端照旧使用细雪碰撞标签，不会使用速度标记。没有客户端回包、命令、常驻属性或逐刻位置修正。

客户端在处理完游戏阶段标签包后记录当前连接的状态；无实体类型更新不改变它，缺键、空列表或非唯一 Player 条目都从该连接移除预测。观察到的状态不能转到另一连接上。只在当前本地活玩家的 `Entity.getBlockSpeedFactor` 入口计算：读取实际支撑位，在七种原 Mod 冷地使用 `1.1f + max(1 - friction, 0) * .5f`，其余分支保留游戏原值。避免把系数改到移速属性、空气阻力、Y 轴或移动包里。服务端和客户端从同一 Java 源构建这个公式。

## 产物与验证

服务器仍构建 `shadowJar`，组件由独立的 `tundraPredictionClientJar` 生成，只包含 Fabric 元数据、两个客户端 Mixin 和预测类；不把客户端类放进插件，也不内嵌 Minecraft、Fabric Loader、Mixin 或 Fabric API。`tundraClientClasspathFile` 是 Java 25 使用的 26.3 客户端依赖类路径文本（使用构建系统的路径分隔符），`tundraClientMixinJar` 是编译使用的 Mixin JAR。若无需组件，不配置这两个参数即可正常构建插件。

```powershell
.\gradlew.bat --offline shadowJar tundraPredictionClientJar verifyTundraPredictionWire verifyTundraSnowProjection `
  "-PbinaryEffectsServerDir=<本地26.3测试端>" `
  "-PtundraClientClasspathFile=<本地26.3类路径文本>" `
  "-PtundraClientMixinJar=<本地Mixin JAR>"
```

本轮两项合约与两个 JAR 都已构建；另把实际产物放入独立 Fabric 26.3 客户端，启动到标题界面并核查实际转换后的两个目标方法。主测试服与原客户端没有重启。**未签收**：候选插件同档冷装、真吃喝触发及 7 种冷地实走、效果中重连／换维度／数据包重载、多客户端以及无组件客户端用候选服务端重验细雪。旧纯插件版本不能让此组件凭空生效；该版本没有版本化标记。
