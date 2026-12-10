# 植物魔法模块的归属

植物魔法源码在 `Botania/` 子仓（Botania-gto）。主仓的 `gradle/scripts/botania-module.gradle.kts` 把 `Botania/src` 建成独立 source set：

- 编译：`compileBotaniaJava` 只用主工程的依赖 jar（GregTech Modern、DataSyncLib、GTOUtils、GTORenders 等），不依赖主工程输出；主工程的 `compileJava` 反过来依赖它，两边没有循环编译。
- 打包与运行：`buildBotaniaMod` 打出 `build/botania/botania-mod.jar`，`installBotaniaMod` 把它放进 `run/*/mods`。游戏里植物魔法始终是独立模组，`vazkii.botania.Botania` 的 `@Mod` 入口拿到自己的事件总线，自己完成注册、客户端接线与数据生成监听；主模组不再调用它的注册入口。

## 注册归属

- 注册、客户端接线、数据校验都在 `BotaniaRegistration`，由 `Botania` 的 `@Mod` 构造调用；新增内容写进这条调用链。
- 不要在主模组添加植物魔法专用入口，也不要用主模组的事件总线注册植物魔法内容。
- 神话植物学、额外植物学的方块与物品用植物魔法自己的 `BotaniaRegistrate` 注册；主仓只保留神话植物学机器的注册（`GTORegistration.MYTHICBOTANY`），机器创造标签在 `MythicBotanyMachines` 里指向植物魔法的标签。

## 语言与数据生成

- 名字写在 `Botania/src/main/resources/assets/<botania|mythicbotany|extrabotany>/lang/{en_us,zh_cn,zh_tw}.json`；英文与简体必须有，繁体缺条目只告警。
- `BotaniaLang` 只登记键，`BotaniaDatagen` 在本模组的数据生成里核对；`BotaniaRegistrate` 关闭注册器的数据生成，避免与手写语言文件写同一路径。
- 校验在本模组自己的 `runData`（`--mod botania`）里运行；主仓的 `runData` 只生成主模组的数据。
- 不要把植物魔法的键加回 `com.gtocore.data.lang.LangHandler`。

## 客户端资源

- 自定义模型加载器由 `BotaniaClientSetup` 注册在植物魔法自己的总线上，模型 JSON 的 `loader` 必须写 `botania:<名称>`（例如 `botania:floating_flower`）。注册到主模组总线会变成 `gtocore:<名称>`，模型会报找不到加载器。

## 共享标签文件

主仓数据生成会把两边的内容写进同一个 `minecraft` / `forge` 标签文件，两个模组的同名文件只会生效一份；`botania-module` 打包时排掉这些同名文件，以主仓生成的完整版本为准。新增这类标签时同步补进排除列表。

## 独立构建

`Botania/build.gradle` 单独构建需要 GTCEU（`com.gregtechceu.gtceu:gtceu-1.20.1-forge-1.20.1:<gtceu_version>`，版本写在 `Botania/gradle.properties`），不再需要主仓的 GTOLib/GTOCore 产物。
