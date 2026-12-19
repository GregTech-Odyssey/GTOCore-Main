# 植物魔法模块的归属

Gradle 在配置阶段检查 `Botania/src/main/java/vazkii/botania/Botania.java`。切换签出状态后重新加载 Gradle 项目即可，无需修改脚本或设置参数。

- 未签出或只有空目录时，通过 `modImplementation` 从 GTO Maven 引用 `com.gto:botania-forge-<minecraft_version>:<botania_version>`，版本来自根目录 `gradle.properties`。启动游戏或数据生成前自动移除上次源码构建安装的 `run/*/mods/botania-mod.jar`，主仓不再打包或签名这份依赖。
- 需要联调时运行 `git submodule update --init Botania`。签出源码后只使用本地模块，构建失败时不会自动切换回 Maven。Build and Sign 会签出该模块以生成签名产物。
- 切回远端依赖前，先确认子仓改动已保存、需要保留的提交已推送，再运行 `git submodule deinit -- Botania`。该命令会移除子模块工作目录。

## 源码构建

主仓的 `gradle/scripts/botania-module.gradle.kts` 把 `Botania/src` 建成独立 source set。

- 编译：`compileBotaniaJava` 只用主工程的依赖 jar（GregTech Modern、DataSyncLib、GTOUtils、GTORenders 等），不依赖主工程输出；主工程的 `compileJava` 反过来依赖它，两边没有循环编译。
- 打包与运行：`buildBotaniaMod` 打出 `build/botania/botania-forge-<minecraft_version>-<botania_version>-dev.jar`，`installBotaniaMod` 将它复制到 `run/*/mods/botania-mod.jar`。`reobfBotaniaMod` 生成发行包 `build/libs/botania-forge-<minecraft_version>-<botania_version>.jar`。游戏里植物魔法始终是独立模组，`vazkii.botania.Botania` 的 `@Mod` 入口拿到自己的事件总线，自己完成注册、客户端接线与数据生成监听；主模组不再调用它的注册入口。

## 注册归属

- 注册、客户端接线、数据校验都在 `BotaniaRegistration`，由 `Botania` 的 `@Mod` 构造调用；新增内容写进这条调用链。
- 不要在主模组添加植物魔法专用入口，也不要用主模组的事件总线注册植物魔法内容。
- 神话植物学、额外植物学的方块与物品用植物魔法自己的 `BotaniaRegistrate` 注册；主仓只保留神话植物学机器的注册（`GTORegistration.MYTHICBOTANY`），机器创造标签在 `MythicBotanyMachines` 里指向植物魔法的标签。
- 植物魔法的基础工作方块（花药台、白雏菊、符文祭坛、泰拉凝聚板、锻造祭坛、魔力池、精灵门核心）由主仓用 `GTORegistration.BOTANIA` / `GTORegistration.EXTRABOTANY` 注册成魔法站点机器，电压与 `ManaMachine` 的对应站点一致；渲染使用 `BotaniaMachineRenderer`：方块绘制原方块模型，物品通过原版模型管理器获取原物品模型，不叠加机器输出面；碰撞箱按原方块设置；主模组在构造时挂这两个注册器并设置创造标签。魔力池的存储与火花已移除，转换后按站点配方工作。精灵门核心由 `AlfheimPortalMachine` 继承魔法站点，迁移原方块实体的 5×5×5 结构校验、pylons 统计、耗魔、传送和门面渲染，结构成型时暂停配方；客户端通过 `Botania` 的 `AlfheimPortalAccess` 查询门状态。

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
