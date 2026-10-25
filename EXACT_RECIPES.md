# 多原料精确配方

新增 `pot_exact_foods` 与 `stock_exact_foods`，用于迁移原 Mod 的固定原料、固定产量配方。它们与旧 `accurate_foods`（单原料厨具）和 `pot_flex_foods` / `stock_flex_foods` 并存；完整命中精确配方时优先，否则沿用原 flex 匹配。

```yaml
pot_exact_foods:
  example:oil_one:
    ingredients:
      - kaleidoscope_nether:hoglin_hide
    result: kaleidoscopecookery:oil
    count: 4
    carrier: minecraft:air
    stir_fry_count: 5
    cooking_time: 200
  example:oil_two:
    ingredients:
      - kaleidoscope_nether:hoglin_hide
      - kaleidoscope_nether:hoglin_hide
    result: kaleidoscopecookery:oil
    count: 8
    stir_fry_count: 5
    cooking_time: 200

stock_exact_foods:
  example:fish_soup:
    ingredients:
      - minecraft:cod|minecraft:salmon
      - minecraft:potato
    liquid: [minecraft:water]
    result: example:fish_soup
    count: 3
    carrier: minecraft:bowl
    cooking_time: 300
```

- 每一行代表一个原料槽，最多9槽。重复原料写重复行，替代材料用 `|` 分隔；必须完全匹配数量，不接受多余材料。交叉替代组使用完整匹配，不会因贪心分配漏掉有效组合。
- 产物数量使用 `count`，不会按比例或品质再次缩放，也不会给精确配方附加 flex 品质。高汤锅当前最多9份，炒锅最多64份。
- `carrier` 缺省或为 `minecraft:air` 时为空手盛出；高汤锅 `liquid` 使用汤底流体ID，例如 `minecraft:water`，不是桶ID。
- 高汤锅使用 `cooking_time`；炒锅目前仍使用厨房插件的 `stir_fry_count` 完成机制。炒锅的 `cooking_time` 保留为来源信息，尚未接原 Mod 的独立倒计时，不能据此宣称原加工过程已完全还原。
- 配方参与现有不可变注册表快照、配置加载回滚和持久化 `CookingPlan`，不修改旧批次的已保存计划。所有可替代原料都会进入对应厨具白名单。
- 同时匹配的精确配方按ID排序选择。新类型暂不进入旧 flex 配方编辑菜单；可用CE配置和 `FoodRecipeRegistry.exactRecipes(type)` 查询，专用编辑界面仍待补充。

来源对照：[原 Mod 1.21.1 NeoForge 分支](https://github.com/KaleidoscopeMods/KaleidoscopeCookery/tree/4d39e36cfa749939ba5f9d6d3b715ef9a984cb9c)，重点是 `PotRecipe`、`StockpotRecipe`、`BaseRecipe` 的9槽精确匹配和固定结果。该扩展没有用比例缩放代替这些规则。

验证源码按本仓库约定放在外部：`../KaleidoscopeAddons_Plugin/tools/kitchen_checks/`。使用 `gradlew -I ../KaleidoscopeAddons_Plugin/tools/kitchen_checks/kitchen-checks.init.gradle exactRecipeCheck exactProbeJar` 可运行规则检查并生成临时探针；探针不进入厨房正式JAR。
