# Cute Piggy · 可爱猪 Fabric 版

当前分支适用于 **Minecraft Java 26.1.2 单人世界**。基于[异星之尘的 CutePiggy](https://github.com/AeroliteDust/CutePiggy) 移植，保留独立生物、信任与驯服、骑乘、体型遗传、动画和自然生成。原版猪仍会生成。

| 游戏版本 | 分支 | 游戏 Java | Fabric Loader 最低版本 | 构建所用 Fabric API |
| --- | --- | --- | --- | --- |
| 26.4.1 | [26.4.1-fabric](https://github.com/Candquarzy/CutePiggy/tree/26.4.1-fabric) | 25 | 0.20.1 | 0.170.1+26.4.1 |
| 26.1.2 | [26.1.2-fabric](https://github.com/Candquarzy/CutePiggy/tree/26.1.2-fabric) | 25 | 0.19.2 | 0.146.1+26.1.2 |
| 1.21.1 | [1.21.1-fabric](https://github.com/Candquarzy/CutePiggy/tree/1.21.1-fabric) | 21 | 0.20.1 | 0.116.6+1.21.1 |
| 1.20.1 | [1.20.1-fabric](https://github.com/Candquarzy/CutePiggy/tree/1.20.1-fabric) | 17 | 0.20.1 | 0.92.6+1.20.1 |

## 安装与玩法

在启动器中选择对应的 Fabric 实例，安装匹配的 Fabric API，把 `cute-piggy-0.2.0-fabric+26.1.2.jar` 放进该实例的 `mods` 文件夹并重启。每个实例只放匹配版本的一个 JAR。

模组由客户端加载，单人游戏的内置服务器处理实体和存档。请先备份重要世界，尤其在卸载、切换版本或更改模组组合前。未安装模组时打开世界可能导致自定义实体或物品丢失。此版本面向单人游戏，不支持在原版远程服务器上添加生物。

- 创造模式搜索“可爱猪刷怪蛋”。启用作弊后也可以输入 `/summon cute_piggy:cute_piggy ~ ~ ~`。
- 用猪猪印章右键原版猪可以转换它。流浪商人有机会出售印章。
- 主手空着右键抚摸。副手可持火把、盾牌等普通物品。副手的猪食、鞍、剪刀、拴绳、命名牌和刷怪蛋保留原本的交互优先级。猪需要站稳、没有鞍和拴绳，且没有接到坐下指令。
- 喂胡萝卜可增加 10 点信任，金胡萝卜增加 20 点，金苹果增加 50 点。默认喂食增加信任的间隔为 3 秒，达到 100 点后驯服。
- 驯服后潜行右键可切换坐下和跟随。
- 卸鞍时先下猪，主手拿剪刀，不按潜行键右键猪。潜行右键会向驯服的猪发出指令。

## 配置

装有 Mod Menu 和 Cloth Config 时，在模组列表中选择 Cute Piggy 并点击设置按钮。两者均可选。

- 首次启动自动创建 `config/cute_piggy.properties`。动画与副手抚摸设置由同一实例共用，在界面保存后立即生效。关闭 `interaction.allowOccupiedOffhand` 可恢复原作者的双手空手要求。
- 在主菜单修改的生物设置是尚无配置的世界的默认值。首次进入某世界时，模组会把默认值复制到该世界的 `serverconfig/cute_piggy.properties`。在游戏内修改生物设置只影响当前世界，重新进入后生效。
- 手动编辑配置文件时先退出游戏。原有的实例配置会继续读取。

下列示例关闭睡眠动画，并调整喂食间隔和生成体型的相对权重。

```properties
animation.sleep=false
trust.feedCooldownSeconds=5
weights.spawn=192,7,1
```

动画开关包括 sniff、shake、happy、sleep、dig、sit、wallow、pet 和 hearts。体型为 normal、large、giant，各自支持 healthBonus、speedFactor、extraPork 和 cooldownTicks，例如 `large.extraPork=3`。繁殖权重使用 `weights.normal_large` 等键，按体型从小到大排列，三个整数依次对应常规、大型和超大型。

## 数据包调整自然生成

在世界数据包中覆盖 `data/cute_piggy/neoforge/biome_modifier/piggy_spawns.json`，启用后重新进入世界。以下为原作者的默认值。

```json
{
  "type": "cute_piggy:relative_pig_spawns",
  "normal_percent": 20,
  "cherry_percent": 200,
  "min_group": 1,
  "max_group": 2
}
```

普通群系与樱花树林分别按当地原版猪生成权重的百分比计算，范围为 0 到 1000，设为 0 可关闭该类生成。群体数量限制为 1 到 16，最小值不能超过最大值。没有原版猪的群系不会添加可爱猪。

## 构建

使用 JDK 25 运行 `.\gradlew.bat build` 或 `./gradlew build`。产物位于 `build/libs/`。每个分支独立构建。

## 许可

程序代码遵循 [MIT](LICENSE-CODE.txt)。模型、贴图、动画和图标等[美术资产](LICENSE-ASSETS.txt)由异星之尘保留所有权利。使用或分发这些资产请联系原作者。项目开发使用了 AI 辅助。
