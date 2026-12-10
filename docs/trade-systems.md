# 交易与钱包系统：Maple-BankTrade 参考实现与 GTOCore 贸易站

本文分两部分。第一部分梳理同级仓库 `Maple-BankTrade`（下称 MBT，源码根 `src/main/java/com/maple/maple_banktrade`）的交易、钱包、存储与同步；第二部分梳理本仓 GTOCore 的贸易站与交易条目（`com.gtocore.data.transaction`、`TradingStationMachine`）的构建方式，末尾给出两套系统的对照与可借鉴点。

两者解决的是同一类问题：**玩家用某种"货币"换资源，服务端记账、客户端只展示**。MBT 把它抽象成可插拔框架并带真实银行卡与 SavedData 银行；GTOCore 把它做成一台机器 + 一批静态注册的条目 + 主世界钱包 SavedData。对照阅读比各自单独看更有意义。

> 说明：本文只描述读到的实现。MBT 部分基于 `1.21.1` + NeoForge + LDLib2 分支。

## 一、MBT 的模块地图

| 目录 | 职责 |
|---|---|
| `api/trade/base` | 与具体交易类型无关的框架：定义（Definition）、请求/计划/上下文（Request/Plan/Context）、结果（Result）、三段式阶段接口、条目注册表与同步 |
| `api/trade/currency_item` | 一种交易实现：银行卡货币 ↔ 物品（买/卖/整包卖） |
| `api/trade/machine` | 另一种交易实现：机器多资源（物品/流体/能量/货币）批量交换 |
| `api/bank` | 银行与钱包框架：卡基类、卡类型注册、权限、世界数据、货币资源适配、钱包物品、uipro 界面 |
| `bank/cards` | 内置 7 种银行卡 |
| `trade/hooks` | 三类钩子的 54 个具体实现（条件/可见性/成功回调） |
| `common` | 注册入口、内置价目与交易站方块/方块实体 |
| `collaboration/ftbq` | FTB Quests 的任务与奖励类型 |
| `net/neoforged/neoforge/transfer` | 自带的 NeoForge 26.x 风格 transfer API 兼容层（含事务） |

交易层与银行层的依赖方向是单向的：`api/trade/*` 依赖 `api/bank`（拿卡与货币余额），`api/bank` 不认识交易。

## 二、MBT 的交易层

### 2.1 角色划分

| 类型 | 作用 |
|---|---|
| `TradeContext` | 一次交易的服务端上下文：机器库存 handler、玩家、银行卡集合、`ServerLevel` 等 |
| `TradeRequest` | 本次请求：条目 ID、期望次数、买/卖、源槽位 |
| `TradePlan` | `check` 的产物：解析出的条目 + 实际次数 + **按次数放大后的 I/O** |
| `TradeCheckResult` / `TradeExecuteResult` | 阶段结果，带 `denied()`/`success()` 与失败消息列表 |
| `TradeDefinition` | 三段式接口，组合 `TradeChecker` + `TradeExecutor` + `TradeSuccessHandler` |
| `TradeRunner` | 标准链路编排器，对外的 `run()` API 都经它提交 |
| `TradeType` / `TradeStorage` / `TradeEntryStorage` | 交易类型与条目表的两级注册 |
| `TradeInfo` | 条目接口：`id()`、`isValid()`，并 `extends IPersistedSerializable`（可被 LDLib2 序列化） |
| `MachineTradeHooks` | 机器交易的三类钩子基类与默认实现 |

`TradeDefinition` 本身没有逻辑，只是把三个阶段拼成一个类型：

```java
public interface TradeDefinition<CI extends TradeCheckInput<?, ?>, P extends TradePlan,
        EI extends TradeExecuteInput<?, ?, P>, ER extends TradeExecuteResult<?>,
        SI extends TradeSuccessInput<?, ?, P, ER>>
        extends TradeChecker<CI, P>, TradeExecutor<EI, ER>, TradeSuccessHandler<SI> {}
```

### 2.2 三段式执行链路

`TradeRunner.run()` 是标准入口，界面与对外 API 都经它提交：

```java
TradeCheckResult<P> checkResult = definition.check(TradeCheckInput.of(context, request));
if (checkResult.denied()) return TradeExecuteResult.failure(null, checkResult.messages());
TradeExecuteResult<D> executeResult = definition.execute(TradeExecuteInput.from(checkInput, checkResult.plan()));
if (executeResult.success()) definition.afterSuccess(TradeSuccessInput.from(executeInput, executeResult));
return executeResult;
```

```mermaid
sequenceDiagram
    participant C as 调用方（UI / Handler）
    participant R as TradeRunner
    participant D as TradeDefinition
    participant S as TradeStorage
    participant T as Transaction
    C->>R: run(definition, context, request)
    R->>D: check(checkInput)
    D->>S: require(tradeId)
    D-->>R: TradeCheckResult(plan=条目+次数+ScaledIO)
    R->>D: execute(executeInput)
    D->>T: openRoot()
    D->>D: 提取输入 → 插入输出
    alt 全部成功
        D->>T: commit()
        D-->>R: success(detail)
        R->>D: afterSuccess(...)
    else 任一步不足
        D->>T: close()（= rollback）
        D-->>R: failure(messages)
    end
```

关键设计：**`check` 只产出计划，不做任何写入；`execute` 才在事务内变更资源**。`check` 阶段允许"乐观"，`execute` 阶段必须严格按 plan 提交或在失败时整体回滚。

### 2.3 两种实现的对比

| 维度 | `CurrencyItemTrade` | `MachineTrade` |
|---|---|---|
| 资源种类 | 银行卡货币 ↔ 物品 | 物品 / 流体 / 能量 / 货币，可任意组合 |
| `check` 强度 | 只解析价目与数量，**不做余额与背包预检**（注释明说由 execute 事务兜底） | 水桶法估次数 + 至多一次纯读模拟校验，必要时二分回退 |
| 计划内容 | `currencyAmount` + `itemAmount` + 买卖方向 | `ScaledIO`（按次数放大的 8 类 I/O） |
| 事务 | `Transaction.openRoot()` | 同左，但先 `simulateFeasible` 再动手 |
| 失败消息 | 有（`no_card` / `not_enough_currency` / `inventory_full` / `currency_insert` / `item_extract`） | 有（`machine_not_visible` / `machine_check_failed` / `machine_insufficient` / `machine_transfer`） |
| 附加能力 | 按槽位物品反查可卖价目（`findSellableByItem`） | 三类钩子、自动交易（autoTrade 条目） |

### 2.4 `CurrencyItemTrade` 的执行细节

买入：先从卡上 `extractBigInteger`，必须全额拿到；再把物品插进玩家背包 `PlayerInventoryWrapper.of(player).getMainSlots()`，插入数不足即失败。卖出：先把货币 `insertBigInteger` 入卡，再从源槽 `extractBypassFilter` 取出物品。

```java
try (Transaction tx = Transaction.openRoot()) {
    if (plan.buy()) {
        BigInteger extracted = currencyHandler.extractBigInteger(trade.currency(), plan.currencyAmount(), tx);
        if (!extracted.equals(plan.currencyAmount())) return failure(msg("...not_enough_currency"));
        int inserted = mainSlots.insert(ItemResource.of(trade.item()), plan.itemAmount(), tx);
        if (inserted != plan.itemAmount()) return failure(msg("...inventory_full"));
    } else {
        // ...入账后从源槽取物
        tx.addRollback(() -> sourceHandler.setStackInSlot(sourceSlot, before));
    }
    tx.commit();
}
```

卖出分支的回滚用 `setStackInSlot` 写回——这正是 `MachineTradeDefinition` 注释里点名会出问题的写法（写回仍会被槽位 IO 过滤器拦截）。这里能成立的前提是卖出槽没有过滤器；一旦以后给源槽加过滤器，就会变成"货币入账成功、物品没扣"或残留。属于需要在扩展时注意的不一致点。

### 2.5 `MachineTrade` 的执行细节

次数估算分三步，全程只读：

1. **水桶法** `maxCountByResources`：对每条输入/输出/能量/货币约束求 `可用量 / 单次量` 的最小值；没有任何约束时直接返回 0（拒绝无限刷）。
2. **乐观校验**：对 `min(requested, 水桶值)` 做一次 `simulateFeasible` 纯读模拟。
3. **二分回退**：模拟不通过时在 `[1, target-1]` 上二分，收敛到真正可行的次数。

`simulateFeasible` 用内存模型（`ItemModel` / `FluidModel`，逐槽复制 `ItemStack`/`FluidStack`）按 execute 的真实顺序（先扣全部输入、再插全部输出）走一遍，**不写任何真实存储**。文件里保留了这次改动的原因：

> 旧实现用"真实 dry-run"——直接对输入/输出槽执行一遍转移再靠事务回滚还原。1.21.1 兼容层里物品/流体回滚依赖 `setStackInSlot/setFluidInSlot`，而这些写回仍会经过槽位 IO 过滤（例如贸易站输出侧挂的 `NoInsertFilter`），导致回滚被吞、dry-run 插入的产物残留在输出槽里；随后 execute 再真实插入一次，于是出现"原料只扣 1 份、产物却多出 1 层"的重复输出。

成功路径 `tryTransfer` 的顺序固定为：物品输入 → 流体输入 → 能量扣减 → 货币扣减（跨卡分摊）→ 物品输出 → 流体输出 → 能量入账 → 货币入账。物品/流体的每一步都用 `extractBypassFilter` / `insertBypassFilter` 跳过过滤器（尊重槽位锁定），并在事务里登记**反向**操作作为撤销：

```java
t.addRollback(() -> handler.insertBypassFilter(slotIndex, rolled, false));   // 提取的反向
t.addRollback(() -> handler.extractBypassFilter(slotIndex, done, false));    // 插入的反向
```

用反向 bypass 而不是 `setStackInSlot` 还原，是为了绕开输出侧 `NoInsertFilter` 把撤销动作吞掉。

### 2.6 钩子体系

`MachineTradeHooks` 定义三个抽象基类，条目（`MachineTrade`）持有各一个实例，且都是 `@Persisted` 字段，即**条目本身可被 LDLib2 序列化后同步给客户端**：

| 钩子 | 方法 | 语义 |
|---|---|---|
| `StateHook` | `int getState(ctx, trade)` | 位标志。bit0 **必须**表达可见性（`FLAG_VISIBLE=1`），其余位自定义（`FLAG_COMPLETED=2`、`FLAG_IN_COOLDOWN=4` 已预留）。`isVisible()` 就是 `(state & 1) != 0` |
| `CheckHook` | `boolean check(ctx, request, trade)` | 额外检查。可通过 `request.setDesiredCount(int)` **降级**本次次数（限购），`MachineTradeDefinition.check` 在钩子返回后会重新读取 |
| `SuccessHook` | `afterSuccess(ctx, request, plan, result)` | 成功后的副作用（命令、日志、烟花、标签增减、组合） |

实现数量：`trade/hooks/checkHook` 24 个、`stateHook` 24 个、`successHook` 6 个。条件类钩子覆盖 AABB、群系/群系标签、结构/结构标签、维度、高度、月相、时间窗口、天气、玩家状态、经验等级、卡是否存在、货币余额、兄弟条目、限次，以及一整套 `Tagged*`（按标签的完成数/完成比例/分级完成数）。`Composite*` 把多个钩子组合成一个，实现"与"语义。

值得注意的是 `StateHook` 与 `CheckHook` 大量成对出现（`BiomeVisibleHook` 对应 `BiomeCheckHook`）。拆成两个的意图是：**可见性决定条目是否出现在界面里，check 决定当下能否成交**——界面不需要为了隐藏而跑一遍完整检查。

### 2.7 事务兼容层

MBT 把 NeoForge 26.x 的 transfer API 连同事务一起搬进了自己的源码树（`net.neoforged.neoforge.transfer`），因此 `ResourceHandler` / `TransactionContext` 出现在 1.21.1 分支上。`Transaction` 是一个**回调栈**：

- `addRollback(Runnable)`：入栈，回滚时逆序执行；
- `addCommit(Runnable)`：入队，提交时按注册顺序执行；
- `commit()` 清空撤销列表；`rollback()` 清空提交列表；
- `close()` 在未显式提交时等同回滚（`try-with-resources` 的默认语义）。

`SnapshotJournal<T>` 是"先拍照、后撤销"的模板：`updateSnapshots(tx)` 时调用 `createSnapshot()` 并把 `revertToSnapshot`、`onRootCommit` 注册进事务。粒度由子类决定——`BankCurrencyResourceHandler` 的快照是**整张卡全部币种余额**的 `Map`，`PlayerInventoryItemStacksResourceHandler.SlotJournal` 的快照是**单个槽位的 `ItemStack`**。注意 `updateSnapshots` 里有一句 `if (transaction instanceof Transaction tx)`：**不是本兼容层的事务就什么都不做**，传 `null` 或不兼容的上下文时事务保护完全失效（1.21.1 管道适配器就是这么传 `null` 的）。

### 2.8 内置交易类型与条目注册

`TradeTypeRegistration` 的静态字段本身就是注册动作（类加载即完成），共 3 个货币-物品类型与 8 个机器交易类型：

| 类型 ID | 存储器字段 | 用途 |
|---|---|---|
| `stone_and_ores` | `StoneAndOres` | 石料与矿石买卖 |
| `plants_and_food` | `PlantsAndFood` | 植物与食物买卖 |
| `mob_drops` | `MobDrops` | 怪物掉落物买卖 |
| `machine_bench` | `MachineBench` | 电冶：原料 + 能量 → 锭 |
| `machine_washer` | `MachineWasher` | 水洗：物品 + 流体 → 产物 |
| `machine_forge` | `MachineForge` | 锻压 / 精炼 / 成型 |
| `machine_bank` | `MachineBank` | 铸币、采购等货币交易 |
| `machine_power` | `MachinePower` | 流体 / 燃料 → 能量 |
| `machine_item_desk` | `MachineItemDesk` | 物品柜：物品 ↔ 卡内货币，仅手动 |
| `auto_sell_ores_lava` | `AutoSellOresLava` | 自动出售矿石 / 岩浆（`allowAutoTrade`） |
| `auto_sell_mob_drops` | `AutoSellMobDrops` | 自动出售掉落物（`allowAutoTrade`） |

最后两个类型的 `MachineTradeType.of(id, true)` 打开 `allowAutoTrade`，`MachineTradeStorage` 才会接受 `autoTrade=true` 的条目。

三种站各绑定一组类型，**列表顺序即页签顺序**：

| 站 | 绑定的类型 |
|---|---|
| 交易站（24/24 槽） | bench / washer / forge / bank / power |
| 物品卡交易站（18/18 槽） | item_desk |
| 自动交易站（27/9 槽） | auto_sell_ores_lava / auto_sell_mob_drops |

条目同样是代码资产。`MachineTradeRegistration.register()` 在 `ServerStartedEvent` 时把一批 `MachineTrade.builder(id)` 塞进对应存储器（幂等：重复 ID 会被 `AbstractTradeEntryStorage.register` 记 error 并返回已有条目）：

```java
MachineBench.register(MachineTrade.builder(MapleBankTrade.id("smelt_raw_iron"))
        .addItemInput(Items.RAW_IRON, 1)
        .addItemOutput(Items.IRON_INGOT, 1)
        .energyExtract(200)
        .build());
```

货币-物品侧的条目类是 `CurrencyItemTrade`：`id` / `item`（内部固定 `count = 1`，数量另存）/ `itemAmountPerTrade` / `currency`(`CurrencyResource`) / `pricePerTrade`(`BigInteger`) / `mode`（`BUY_ONLY` 或 `BUY_AND_SELL`）。所谓"买卖同价"，卖不卖只由 `mode` 决定；因此卖出检索是"按 `ItemResource` 等值取第一条 `allowsSell()`"（`CurrencyItemTradeStorage.findSellableByItem`）——**同一个类型里，一种物品只能有一条可卖价目**。

## 三、MBT 的钱包与银行卡

### 3.1 数据模型

| 类型 | 位置 | 说明 |
|---|---|---|
| `BankType` | 注册表 | 银行（卡的归属域） |
| `BankCardType` | 注册表 | 卡类型，持有该类型的 `Codec` 用于多态分发 |
| `BankCard`（抽象） | 世界数据 | 卡实例，`@Persisted` 保存 `cardUuid` / `bankTypeId` / `cardTypeId` / `nameIndex` |
| `BankCardPermission` | 枚举 | `OWNER > ADMIN > USABLE > UNUSABLE`，带 `canUse/canManage/isOwner/rank` |
| `CardInfo` / `BankInfo` / `CurrencyType` / `TradableType` / `InfoList` | 静态注册表 | 展示与元数据（名称、图标、币种、可交易标识）。`CurrencyType`、`BankCardFactory` 都是 record + 静态 `LinkedHashMap`，对外提供 `values()` / `requireById` 这类枚举式接口，但没用枚举——因为键是 `ResourceLocation`，要允许其他模组扩展 |
| `BankCardsWorldData` | SavedData | 全服卡集合 + 玩家持卡权限表 |

卡**不是物品**：物品只是一张"凭证"（`BankDataComponent` / `WalletAttachment` / 认证钥匙），余额与权限在 `BankCardsWorldData` 里。这样设计的好处是一张卡可以在多个玩家间授权，卡片物品丢失不等于余额丢失；代价是卡不可能跨存档跟着物品走。

多态 Codec 按 `cardTypeId` 分发：

```java
public static final Codec<BankCard> CODEC = ResourceLocation.CODEC.partialDispatch(
        "cardTypeId", card -> DataResult.success(card.getCardTypeId()), BankCardType::getCodecResult);
```

客户端拿到的是 `toClientTag(permission)`：整张卡的编码 + 一个 `client_permission` 字段，即**权限是下发时附带、不是卡自身字段**，客户端无法通过伪造卡数据提权。

### 3.2 持久化

`BankCardsWorldData` 是标准 `SavedData`，文件 `data/maple_banktrade/bank_cards.dat`，`CODEC` 由 `cards` + `card_permissions` 两个字段组成。写入用严格 Codec，读取用**宽松 Codec**：逐条解码，解码失败的卡/权限记录直接跳过并打日志，不整体回退到空数据。这是有意的容错——某个卡类型被移除后，存档里旧卡不会让整份银行数据读不出来。

### 3.3 内置七种卡

| 卡 | 币种 | 余额类型 | 特点 |
|---|---|---|---|
| `SingleCurrencyBankCard` | 单 | `long` | 溢出检查 `Long.MAX_VALUE - balance < amount` |
| `MultiCurrencyBankCard` | 多 | `long` | 按币种分槽 |
| `LargeSingleCurrencyBankCard` | 单 | `BigInteger` | 无实际上限；转 `long` 时饱和 |
| `LargeMultiCurrencyBankCard` | 多 | `BigInteger` | 同上 |
| `TaggedBankCard` | — | `Map<String,Integer>` 等 | 存标签/进度（`@Persisted` 容器字段） |
| `TradableSingleCurrencyBankCard` | 单 | `long` | 实现 `TradableWalletBankCard`，可在交易站直接扣款 |
| `TradableLargeMultiCurrencyBankCard` | 多 | `BigInteger` | 同上 |

`CurrencyStorageBankCard` 是统一读写接口：`getSupportedCurrencyIds` / `supportsCurrency` / `getCurrencyBalance(BigInteger)` / `getCurrencyBalanceAsLong` / `increaseCurrency` / `decreaseCurrency`。`increase/decrease` 返回 `boolean`，**返回 false 表示本次未生效**，调用方必须按返回值记账。

`BankCardFactory` 以 `nameIndex` 注册创建定义，创建时校验 `bankType`、`cardTypeId`、`nameIndex` 与具体卡类型是否匹配；`createCard` 生成 UUID 并把创建者写成 `OWNER`。

### 3.4 货币资源适配

`BankCurrencyResourceHandler` 把一张卡包装成 `ResourceHandler<CurrencyResource>`，是交易层读写的统一入口：

- 槽位 = 卡支持的币种，构造时排序固定（`Comparator.comparing(id::toString)`），保证服务端/客户端槽位顺序一致；
- 容量返回 `Long.MAX_VALUE`（余额上限由卡自己管）；
- 每次 `insert/extract` 先 `updateSnapshots(transaction)` 再改余额，提交后 `onRootCommit` 若发现余额与快照不同就触发 `onChanged`（用于 `SavedData::setDirty`）；
- 回滚失败（`increase/decrease` 返回 false）直接抛 `IllegalStateException`——**宁可炸也不留半截状态**；
- 大额走 `BigInteger`，超出 `long` 时回退到 `LONG_MAX` 再试一次，两者都失败返回 0。

### 3.5 界面

基于 LDLib2 的 uipro，注册入口集中在 `api/bank/ui/*`：`WalletUIRegistration`（钱包主界面）、`BankCardDetailUIRegistration`（卡详情）、`BankPermissionsCardUIRegistration`（授权卡），币种/信息列表各自有 `CurrencyTypeUI`、`InfoListUI`、`TradableUI`。`WalletAttachment` 只是"用钱包物品/方块打开 `WALLET_UI`"的入口。

交易站那侧的交易页可以确认同步方式：`DataBindingBuilder` 建 S2C 绑定（`boolS2C` / `componentS2C` / `floatValS2C`），C2S 用 `addServerEventListener` 与 `setOnServerClick`，批量次数从 `UIEvent.modifiers` 解析（Shift/ Ctrl / Alt = 4/8/64）。

### 3.6 FTB Quests 联动

`collaboration/ftbq` 只在 `ModList.get().isLoaded("ftbquests")` 时注册（`CommonInit.init`）。它把"银行/卡的进度"接进了任务书：

| 扩展 | 类型 | 行为 |
|---|---|---|
| `BankCurrencyReward` | 奖励 | 领取时给玩家**第一张可用卡** `increaseCurrency(币种, 金额)`，金额用 `BigInteger`；`ignoreRewardBlocking()` 返回 `true`，不阻塞其他奖励 |
| `TaggedIncreaseReward` | 奖励 | 给 `TaggedBankCard` 的指定 `entryId` 加进度，`limit` 控制是否卡上限 |
| `TaggedResetReward` | 奖励 | `taggedCard.resetProgress(entryId)` |
| `TaggedTask` | 布尔任务 | 检测指定 `entryId` 是否完成，或 `useProgress` 下进度是否达到 `requiredProgress` |
| `TaggedProgressTask` | 布尔任务 | 按整张卡的完成情况判定，5 种模式：总数 / 总比例 / 指定 tier 计数 / 指定 tier 比例 / 全部；`autoSubmitOnPlayerTick()` 每 300 tick 自检 |
| `CurrencyTask` | 任务 | 卡内某币种余额达标；`consume=true` 时在 `submitTask` 里实际扣款，扣成功才完成任务 |

用 `TaggedBankCard` 当"进度载体"是个取巧但省事的设计：任务书不需要自己存进度，进度就活在卡对象里，随 `BankCardsWorldData` 一起落盘。

## 四、MBT 的存储与同步

### 4.1 条目存储不是 SavedData

`AbstractTradeEntryStorage` 用普通 `LinkedHashMap<ResourceLocation, E>` 在内存里存条目，**不落盘**：

- 服务端：`entries`；客户端：`clientEntries`（同一套 `find/require/entries()` 按 `ServerLifecycleHooks.getCurrentServer() != null` 分流）；
- 生命周期绑定服务器：`ServerStartedEvent` 时调 `CurrencyItemTradeRegistration.register()` / `MachineTradeRegistration.register()` 重新注册，`ServerStoppingEvent` 时 `clearAllEntries()` 并 `onClear()` 重置派生索引。

即**条目是代码资产，不是存档数据**。改条目只需要改代码 + 重启，老存档不会带着旧条目；代价是保存了进度的限购/解锁状态必须另找地方存（MBT 存在卡的标签/进度里）。

`metaCache`（ID→版本号）和 `getVersion` 已经写了但**没有任何调用者**；`broadcastEntryChange`（增量推送）是 `private` 且**没有调用点**——增量通道等于没接线。

### 4.2 注册时机

| 时机 | 动作 |
|---|---|
| 静态初始化 | `TradeTypeRegistration` 的静态字段直接 `register()`，`TradeRegistry.registerType` 建 storage 并校验 `storage.tradeTypeId()` 与类型 id 一致 |
| `ServerStartedEvent` | 注册内置价目条目（可被 `enableBuiltInTrades()` 关闭） |
| `PlayerLoggedInEvent` | 分帧下发全量条目（每 tick 一个 typeId，用 `TASKS.enqueueTick`） |
| `ServerStoppingEvent` | 清空全部条目与索引 |

### 4.3 同步

只有一条真正生效的通道：**登录时的全量同步**。

```java
for (TradeInfo value : entryStorage.entries().values())
    listTag.add(PersistedParser.serializeNBT(value, provider));
RPCPacketDistributor.rpcToPlayer(serverPlayer, "trade_full_sync", typeId, listTag);
```

RPC 由 LDLib2 的 `@RPCPacket` 注解扫描注册（`TradeRpcHandlers.init()` 是空方法）：

| RPC | 方向 | 行为 |
|---|---|---|
| `trade_full_sync` | S→C | 反序列化全部条目后 `replaceClientCache`，再 post `TradeSyncEvent(typeId)` |
| `trade_sync_entries` | S→C | 逐条 `updateClientEntry` 合并，再 post 事件 |

分帧的做法是每 tick 只发一个 typeId（`TASKS.enqueueTick(level, () -> false, sendTask, 1, 0)`）。条目携带 `Component` 列表与钩子对象，逐类型发送显然是为了避免单个包过大。

两个 handler 发完都会 `NeoForge.EVENT_BUS.post(new TradeSyncEvent(typeId))`，但**本模组内没有找到该事件的监听点**——即事件已经留好扩展位，当前界面刷新靠的是打开界面时的初始数据，而不是这个事件。

### 4.4 交易站方块实体的存储

`BaseTradingStationBlockEntity implements ISyncPersistRPCBlockEntity, MachineTradeUiHost`，库存是**声明式字段**：

```java
@Persisted @DescSynced @DropSaved  ObservableItemResourceHandler  itemInput / itemOutput;
@Persisted @DescSynced @DropSaved  ObservableFluidResourceHandler fluidInput / fluidOutput;
@Persisted @DescSynced @DropSaved  SimpleEnergyHandler            energy;
@Persisted @DescSynced @DropSaved  Set<UUID> cardUuids;      // 插入顺序 = 扣款顺序
@Persisted @DescSynced             boolean autoTradeEnabled;
```

`@Persisted` 负责存盘、`@DescSynced` 负责同步、`@DropSaved` 负责破坏时带进掉落物。原地修改容器不会自动通知，必须 `markDirty(field)`：`wireItem/wireFluid` 在 `setOnChanged` 里调，`energy` 覆写 `onEnergyChanged` 调，`cardUuids` 增删后调。

管道能力由三个 handler 拼出来：

```java
new CombinedResourceHandler(ItemStacksResourceHandler.wrap(itemOutput), new InsertOnly<>(ItemStacksResourceHandler.wrap(itemInput)))
```

`InsertOnly` 继承 `DelegatingResourceHandler` 并拒绝 `extract`——外部管道只能往输入槽塞、从输出槽抽。同时给 1.21.1 的 `IItemHandler`/`IFluidHandler` 各包一层适配器，非 simulate 调用时传 `null` 事务上下文（即上文说的"事务保护失效"路径）。

`TradingStationStorageSpec`（record）确定槽数、堆叠倍率、罐数与容量、能量容量，内置三个站：24/24 槽 + 6/6 罐（64000 mB）+ MAX 能量、18/18 + 2/2（16000）+ 100000、27/9 + 4/2（64000）+ 50000（后者 `allowAutoTrade=true`）。

### 4.5 自动交易

`AUTO_TRADE_INTERVAL_TICKS = 200`（10 秒）只是兜底周期，实际由输入变化驱动：

- `onChanged` → `scheduleAutoTrade()` 置 `autoTradePending`（P0 debounce），下一 tick 由 `serverTick` 冲刷，避免管道连塞时每槽全量扫描；
- `tradeBusy` 互斥，防止"交易改库存 → onChanged → 再触发自动交易"的重入；
- 生效条件 `allowAutoTrade && autoTradeEnabled`，且条目自身 `autoTrade=true`。

自动交易条目用**懒构建索引**查找：`MachineTradeStorage` 维护 `itemAutoIndex` / `fluidAutoIndex`（`ItemResource → 条目`），注册新 auto 条目时置 `autoIndexDirty`，首次查询或变更后重建。约束是 auto 条目必须**恰好一个输入**（`hasValidAutoTradeInputs`），重复索引直接抛 `IllegalStateException`——在注册期就把配置错误暴露出来。

### 4.6 数据流

```mermaid
flowchart LR
    subgraph Server
        REG[TradeTypeRegistration<br/>静态注册] --> ST[(TradeEntryStorage<br/>内存 entries)]
        EV[ServerStartedEvent] --> REG
        ST -->|登录分帧| RPC[trade_full_sync]
        BE[BaseTradingStationBlockEntity] -->|@Persisted| DISK[(区块/方块实体 NBT)]
        BE -->|@DescSynced| CLI
        BANK[(BankCardsWorldData<br/>SavedData .dat)] --> CARD[BankCard 余额]
        BE --> TRADE[TradeRunner]
        CARD --> TRADE
    end
    subgraph Client
        RPC --> CACHE[(clientEntries)]
        CACHE --> UI[uipro 交易页]
        CLI[DescSynced 字段] --> UI
    end
```

### 4.7 交易站界面

`TradingStationUi.create` 的骨架是 `TabView`：第一页是玩家物品栏，之后按 `host.tradeTypeIds()` 一类型一页（顺序即 `TradeTypeRegistration` 里列表的顺序）。下半部是 98×87 的额外面板（自动交易开关放在可滚动区里）+ 玩家背包槽。

三条数据通道分工明确，类注释里写死：

| 通道 | 手段 | 用途 |
|---|---|---|
| S2C | `DataBindingBuilder.*S2C` | 只读展示：标题、能量条、绑定卡名称 |
| C2S 动作 | `addServerEventListener` / `Button.setOnServerClick` | 解绑卡、执行交易（RPC 事件，不需要额外 message） |
| 本地 UI | `Button.setOnClick` | 仅客户端表现，如把已解绑的行隐藏起来 |

批量次数不走参数：客户端把次数（1 / 4 / 8 / 64）直接写进 `UIEvent.modifiers`，服务端读同一字段再乘上去。

自动交易开关是 `Switch`——客户端本地先翻转，服务端在 `MOUSE_DOWN` 里调 `setAutoTradeEnabled`，再由 S2C 绑定把真实状态同步回来。

### 4.8 风险清单

| 问题 | 影响 |
|---|---|
| `broadcastEntryChange` 无调用者 | 运行期新增/改条目不能热同步，只能靠重登全量 |
| `metaCache` / `getVersion` 死代码 | 增量同步的半成品，容易被误认为已支持 |
| 条目只在 `ServerStartedEvent` 注册 | 单人游戏 `ServerStopping` 后重进需重新注册；漏注册就整页空 |
| `close()` 默认回滚 | 忘写 `commit()` 会静默丢弃整笔交易，且没有任何日志 |
| 1.21.1 适配器传 `null` 事务 | 管道侧写入没有回滚保护，与交易层的事务语义不一致 |
| `CurrencyItemTrade` 卖出用 `setStackInSlot` 回滚 | 源槽一旦加过滤器，回滚被吞 |
| `CurrencyItemTrade.check` 无预检 | 失败消息要靠 execute 分支逐条分支返回，容易漏 |
| `Set<UUID> cardUuids` 顺序即扣款顺序 | 依赖 `LinkedHashSet` 的插入序，任何反序列化实现的顺序漂移都会改扣款优先级 |

## 五、GTOCore 的贸易站与交易项目

### 5.1 组成

| 类型 | 职责 |
|---|---|
| `TradingStationMachine` | 机器本体：会员卡槽、输入/输出库存、uipro 界面、交易格 |
| `TradingManager` | 商店数据：`List<TradingShopGroup>` → `List<TradingShop>` → `List<TradeEntry>` 三层 |
| `UnlockManager` | 解锁区数据：`key → List<TradeEntry>`，存"以交易形式表达的操作"（解锁条件等） |
| `TradeEntry`（record） | 条目：图标、解锁标签、次数条件、`onExecute`、输入/输出 `TradeGroup`、静态悬停文本 |
| `TradeGroup` | 五类资源：`items` / `fluids` / `currencies` / `energy`(BigInteger) / `mana`(BigInteger) |
| `TradeData` | 服务端上下文（只读 record）：`level`、`pos`、四个 `IKeyHandler`、`uuid`、`sharedUUIDs`、`teamUUID` |
| `TradingStationTool` | 物品/流体的"能换几次、扣多少、加多少"静态工具 |
| `CoinSeries` / `CoinExchange` | 实体币面额与拆分掉落 |
| `WalletUtils` / `PlayerWallet` / `WalletSavedData`（GTOLib） | 玩家钱包：货币、交易历史、标签，主世界 SavedData |
| `GregMembershipCardItem` | 身份凭证：卡上存 `uuid` 与共享 UUID 列表 |

注册入口是 `GTOTrade.init()`，在 `Data.java` 的数据装载末尾调用一次（`LangHandler` 也调用一次用于语言），内部依次 `recipe()` → `UnlockTrade.init()` → `WelcomeGroup` → `PlayersGroup` → `WelfareGroup` → `EnergyGroup`。

### 5.2 机器

```java
inputItem  = NotifiableInventory.items(this, 32 * tier, IO.IN,  IO.NONE);
outputItem = NotifiableInventory.items(this, 32 * tier, IO.OUT, IO.NONE);
inputFluid = NotifiableInventory.fluids(this, tier * 4, 1000 * (8000 << tier), IO.IN,  IO.NONE);
outputFluid= NotifiableInventory.fluids(this, tier * 4, 1000 * (8000 << tier), IO.OUT, IO.NONE);
```

- 四个库存都 `@SaveToDisk @SyncToClient`；会员卡槽 `cardHandler = KeyInventory.items(1)`，`setFilter` 只允许 `GREG_MEMBERSHIP_CARD`，`setOnChanged` 触发身份重算；
- 身份字段 `uuid` / `sharedUUIDs` / `teamUUID` **只存盘不同步**，界面里的会员信息一律经服务端 supplier 取值；
- 机器 ID 在 `GTOMachines.TRADING_STATION`，`tiersBetween(1, 8)`，即 Tier 1..8 各一台。

### 5.3 数据模型

```
TradingManager
├─ TradingShopGroup[n]       名称 + 两个贴图 + List<TradingShop>
│   └─ TradingShop[m]        名称 + 解锁标签 + 本店支持的货币集合 + 贴图 + List<TradeEntry>
│       └─ TradeEntry[k]
└─ UnlockManager
    └─ String key → List<TradeEntry>   // 解锁项目
```

约定（`GTOTrade` 的类注释里写明）：商店组最多 32 个，每组最多 5 个商店，第 0 组含主页与存储/解锁页签，第 1 组留给玩家交易页。实际就是"组=部门、商店=柜台、条目=商品"。

现存的组：欢迎来到格雷科技（兑币区 + 会员区）、员工交易中心、员工福利兑换中心、能源部（能源出售/购入）。

### 5.4 条目怎么构建

`TradeEntry` 是 record，构造全部走 `TradeEntry.Builder`，链式配置输入/输出：

```java
new TradeEntry.Builder()
    .texture(new StackTexture(stack))
    .unlockCondition(UNLOCK_BASE)
    .inputCurrency(TECH_OPERATOR_COIN, 25)
    .outputItem(itemStack)
    .build();
```

输入输出共 10 个便捷方法（`inputItem/inputFluid/inputCurrency/inputEnergy/inputMana` 与对应 `output*`），各自往 `TradeGroup.Builder` 里累加。`build()` 时顺带生成 `staticTooltip`（描述、价格、产物、抽奖权重），**只在注册期算一次**。

`TradeEntry` 支持的三类行为：

| 能力 | 字段/方法 |
|---|---|
| 价格与产出 | `inputGroup` / `outputGroup` |
| 次数限制 | `conditions`：`List<TradeCondition>`，每项是「算次数的 lambda + 出文案的 lambda」 |
| 成交后副作用 | `onExecute`：`void run(TradeData, TradeEntry, int multiplier)` |

`GTOTrade` 提供 6 种常用成品：`simpleItemTrading`（买/卖）、`freeItemTrading`、`questGatedItemTrading`（FTB 任务门禁）、`SimpleLotteryTrading`（权重抽奖，`onExecute` 里按权重逐次抽再走 `addMultipliedItems`）、`simpleLimitedTimesItemTrading`（周期限购）、`simpleSingleTimesItemTrading`（一次性）。

### 5.5 一次成交的完整链路

```mermaid
flowchart TD
    A[TradeCell 点击] -->|setOnServerClick| B[executeTrade clickData]
    B --> C{locked?}
    C -->|是| Z[直接返回]
    C -->|否| D[倍率: Ctrl×10 / Ctrl+Shift×100]
    D --> E[entry.executeTrade tradeData multiplier]
    E --> F[check: 条件上限 ∩ 资源上限]
    F --> G{> 0?}
    G -->|否| S[播放爆炸音效并返回]
    G -->|是| H[executeInputOutput]
    H --> I[settleEnergy: 先校验后扣/入账, 失败退款]
    I --> J[扣物品 → 加物品 → 扣流体 → 加流体]
    J --> K[扣货币 → 加货币]
    K --> L[扣魔力 → 加魔力]
    L --> M{onExecute?}
    M -->|有| N[执行回调]
    M -->|无| O[播放 allay 音效]
    N --> O
```

要点：

- **次数先夹**：`finalMultiplier = min(check(data), requestedMultiplier)`，玩家点 100 次只够 3 次就按 3 次成交；
- **先校验后动手**：`settleEnergy` 里 `energyFits` 不过就一个字节都不动；入账放不下时 `port.refund()` 退回已扣的电；
- **物品溢出掉落**：`addMultipliedItems` 插不进库存的部分按最大堆叠拆成 `ItemEntity` 丢在机器上方，落实为"产物不会因为输出槽满而消失"；
- **货币允许负债**：`WalletUtils.subtractCurrency` 最终走 `PlayerWallet.adjustCurrency(负数)`，`PlayerWallet` 明确支持负余额。资源上限里的余额检查保证了正常路径不会扣成负数；
- **失败有声音**：不满足条件播爆炸音，成功播 `ALLAY_ITEM_GIVEN`。

### 5.6 次数上限的两层

```java
public int check(TradeData data) {
    int conditionMaxCount = conditionMaxCount(data);   // 所有 TradeCondition 的最小值
    if (conditionMaxCount == 0) return 0;
    return Math.min(conditionMaxCount, resourceMaxCount(data));  // 再与资源上限取小
}
```

`resourceMaxCount` 逐项算并取最小：

| 资源 | 判定 |
|---|---|
| 输入物品 | `checkMaxMultiplier`：库存该物品总量 / 单次需求 |
| 输入流体 | `checkMaxConsumeMultiplier`：库存总量 / 单次需求 |
| 输出流体 | `checkMaxCapacityMultiplier`：剩余空间 / 单次产出 |
| 输入货币 | `WalletUtils.getCurrencyAmount(uuid) / 单价` |
| 能量 | `energyLimit`：只认交易站所在维度那一张电网 |
| 魔力 | `WirelessManaContainer.getOrCreateContainer(teamUUID).getStorage() / 单次量` |

**输出物品容量不参与判定**，因为溢出的部分会按最大堆叠拆成掉落物丢在机器上方。

能量这一段是整套代码里最讲究的地方，注释写明了原因：

> 交易站的电网只认自己所在维度的那一张……整笔结算要把最大流规划、线路令牌与预约都跑一遍，而交易站一次打开要摆出整页交易格（每格 tooltip 都要一次），逐格翻倍试探会把服务端 tick 拖死。

所以先用公开的电网视图 `storageDouble/capacityDouble` 直接除法得到上限，再用一次 `energyFits`（`EnergyPort.checkSettle` + `canDepositLump`）校验；只有校验不过才在 `[0, limit-1]` 上二分。整笔结算只发生一次。

### 5.7 解锁与限购

三套机制并存，都落在**玩家钱包**里：

| 机制 | 存放 | 判定 | 写入 |
|---|---|---|---|
| 商店/条目解锁 | 钱包 `tagTable`：`"Unlock Shop"` / `"Unlock Trade"` → 标签集合 | `WalletUtils.containsTagValueInWallet` | 解锁条目自己的 `onExecute` 调 `addTagToWallet` |
| 周期限购 | 钱包 `txKeyDataMap`：交易主键 → 分钟键→数量 | `getTransactionTotalAmount` / `getTransactionMinuteAmount` | `addScheduledDeletion(record, time, multiplier)` |
| 一次性 | 同上，键为 `"Single Transaction"` | `containsTagValueInWallet` | `addTagToWallet` |
| FTB 任务门禁 | 不存，实时查 FTB Quests 队伍进度 | `QuestTradeIntegration.hasCompletedQuest` | 无需写入 |

解锁条目本身也是 `TradeEntry`：`UnlockTrade.init()` 为 14 个电压各登记一条"用当期外壳换 `UNLOCK_TRADE / VNFR[i]` 标签"的交易，放在 `UnlockManager` 里由解锁页签展示。这是一种很省事的复用——**解锁动作被建模成交易**，于是自动继承了次数限制、事务、音效、界面。

`WalletUtils.addTimingCompressionStrategyTransaction`（把分钟键按 `time` 取整合并，只压缩不删除）与 `ScheduledDeletionStrategy`（`getExpireMinutes() = time`，超期删除）都由钱包的 `checkExpiredCallbacks` 在每次读写时顺手清理。因此「周期限购」实际是滑动窗口（过期的桶被删掉，总量自然回落），而「按周签到」这类用压缩策略的记录只合并不删除。游戏分钟键 = `gameTime / 1200`。

### 5.8 界面同步模型

`TradingStationMachine` 的类注释把约定写得很清楚，一句话概括是**服务端唯一权威**：

- 要显示的文本、状态、金额全部由服务端 supplier 取值（`TextLine.of`、`StatusPanel.addSentence/addLine`、交易格的逐行悬停说明）。客户端上没有钱包、没有队伍、没有背包判定，取不到也不该取；
- 客户端只读同步下来的 `SyncValue` 与两端一致的静态注册数据（组名、图标、条目数）；
- 改数据的点击走 `setOnServerClick`（执行交易）；改控件树结构的点击走 `Button`，两端各执行一次并各自重建同样的结构——因为 LDLib1 的控件更新**按子控件下标路由**，两端树必须一致。

几处具体实现值得记下来：

- **悬停说明按行同步**：`SyncValue.of(this::tooltipLines, ByteBufCodecs.collection(..., COMPONENT_CODEC))`，因为提示接口要求"一个 `Component` 一行"，不能拼成带换行符的一条；
- **重算节流**：`TradeCell` 用 `REFRESH_TICKS = 10` 与两个 revision 计数器（`tradeIdentityRevision` / `tradeExecutionRevision`）控制，仅在整数状态真的变化时重建文案，静态描述直接复用注册期缓存；
- **货币顺序必须固定**：`shop.getCurrencies()` 是 `Set.of(...)`，元素多于两个时 JDK 不可变集合按 per-JVM 随机盐排布，两端顺序不保证相同，所以建页时 `Arrays.sort(currencyIds)`；
- **客户端不猜禁用态**：`locked()` 在客户端恒返回 `true`，能否交易由服务端下发的禁用状态与点击时的服务端判定决定；
- **FTB 任务标题客户端解析**：服务端只下发任务 ID（`gtocore.trade.quest_id`），客户端 `QuestTradeClientIntegration` 用本地任务书与语言还原标题；
- **换组要重开界面**：页签结构随组变化，`selectShopGroup` 改完索引后服务端 `reopenUI`，让两端按最新数据重建整棵树。

### 5.9 新增一个交易条目/商店

```java
// 1) 开店（已存在的组直接拿索引）
int group = TradingManager.INSTANCE.addShopGroup(addTradeLang("新部门", "New Dept"), iconA, iconB);
int shop  = TradingManager.INSTANCE.addShopByGroupIndex(group, addTradeLang("柜台", "Counter"),
        UNLOCK_BASE, Set.of(TECH_OPERATOR_COIN), icon);

// 2) 上架
TradingManager.INSTANCE.addTradeEntryByIndices(group, shop, new TradeEntry.Builder()
        .texture(new StackTexture(item))
        .unlockCondition(GTOValues.VNFR[3])          // 需要先解锁该电压
        .inputCurrency(TECH_OPERATOR_COIN, 64)
        .outputItem(item.copyWithCount(4))
        .condition(limitedTimesCondition("my_record", 20))     // 周期限 20 次
        .onExecute((data, entry, multiplier) -> performAddMultiplier(data, entry, multiplier, "my_record", 360L))
        .build());
```

约束与坑：

- `addShopGroup` 返回的索引就是组的**下标**，后续所有接口都按下标寻址；条目增删会让后面的下标整体位移，因此注册必须一次性完成、不要在运行期插入；
- 组/商店/条目的名字统一走 `TradeLang.addTradeLang(中文, 英文)` 生成翻译键，否则界面是空字符串；
- 限购的 `record` 是玩家钱包里的主键，**改名等于重置所有人的限购**；
- `TradeEntry` 是 `record`，`conditions` 与 `staticTooltip` 在构造时 `ImmutableList.copyOf`，注册后不可变。

### 5.10 `TradingStationTool` 的 I/O 语义

条目只声明"一组输入换一组输出"，真正从库存里凑与放都在这个类的 6 个静态方法里：

| 方法 | 语义 |
|---|---|
| `checkMaxMultiplier(handler, items)` | 对每个物品求 `库存量 / 单组需求`，取最小；空列表返回 `MAX_VALUE` |
| `checkMaxConsumeMultiplier(tank, fluids)` | 同上，按 `AEFluidKey` 取 `count` |
| `checkMaxCapacityMultiplier(tank, fluids)` | 对每个流体求 `剩余空间 / 单组产出`，逐槽 `spaceFor` 用 `Keys.add` 累加（带 long 溢出保护） |
| `deductMultipliedItems` / `deductMultipliedFluids` | 逐项 `extract(key, 单组量 × 次数, false)` |
| `addMultipliedItems` | 逐项 `insert`；插不进去的余量按最大堆叠拆 `ItemEntity`，丢在 `pos` 上方 1 格、无拾取延迟 |
| `addMultipliedFluids` | 逐项 `insert` |

需要注意：`deduct*` **不看 `extract` 的返回值**，`addMultipliedFluids` 也不看 `insert` 的返回值（只有物品版会算剩余量再做掉落）。正常路径靠 `resourceMaxCount` 事先保证够扣，但任何绕过 `check` 的调用都会静默少扣——这也是"要加返回值校验"这条建议的落点。

### 5.11 这套实现的取舍

做得好的地方：

- 条目是纯静态数据，改价改量只改代码，不存在"存档里带着旧价格"的问题；
- 五类资源（物品/流体/货币/能量/魔力）统一进 `TradeGroup`，条目写法高度一致；
- 次数上限用「条件 × 资源」两层正交分离，加限购不改执行代码，加资源不改限购代码；
- 能量走队伍电网且只认本维度，避免跨维度"凭空搬电"；
- 界面严格遵守服务端权威，客户端拿不到也不需要拿钱包数据。

需要留意的点：

| 位置 | 现象 | 建议 |
|---|---|---|
| `TradeData.sharedUUIDs` | 只用于界面展示共享名单，**扣款与解锁只认 `uuid`** | 若本意是"共享钱包可代付"，目前未实现 |
| `executeInputOutput` | 扣货币不看返回值，扣物品/流体也不看 `extract` 的实际数量 | check 与 execute 之间若库存变化（同 tick 内基本不会）会静默少扣；可加返回值校验 |
| `resourceMaxCount` | 不校验输出物品容量，靠掉落兜底 | 想避免"产物喷到地上"需要在条目层自己加条件 |
| `energyLimit` | 二分依赖 `energyFits` 单调 | 若端点结算非单调，二分结果可能偏小 |
| `TradeCell` 缓存 | `teamUUID` 只在换卡或点刷新时重算（`initializationInformation`） | 玩家换队后需要点一次刷新，否则队伍相关的能量/魔力判定仍按旧队伍 |
| `GTOTrade.init()` 被调用两次 | `Data.java` 与 `LangHandler` 各一次 | 目前靠"重复注册覆盖"容忍；新增有副作用的注册逻辑时要注意幂等 |
| `UnlockManager` 用 `O2OOpenCacheHashMap` | `getKeySet()` 直接暴露内部键集 | 外部误改会破坏解锁页顺序 |

## 六、两套系统对照

| 维度 | Maple-BankTrade | GTOCore 贸易站 |
|---|---|---|
| 交易建模 | `TradeDefinition` 三段式 + `TradeType` 可扩展类型 | 单一 `TradeEntry` record + `TradeGroup` 五类资源 |
| 一次交易入口 | `TradeRunner.run(definition, context, request)` | `TradeEntry.executeTrade(data, multiplier)` |
| 次数判定 | 各实现自己算（水桶法/价目表） | 统一「条件上限 ∩ 资源上限」 |
| 条件/限购 | 钩子对象（`StateHook`/`CheckHook`/`SuccessHook`，54 个实现） | `TradeCondition` lambda 列表 + 钱包交易历史 |
| 回滚 | 自带 transfer 事务兼容层（回调栈 + 快照） | 无事务；先校验后动手，能量失败退款，物品溢出掉落 |
| 货币载体 | 银行卡（世界 SavedData 里的对象，物品只是凭证） | 玩家钱包（主世界 `WalletSavedData`），货币是 `String` 键 |
| 货币精度 | `long` 或 `BigInteger` 按卡类型 | `long`（`PlayerWallet` 用 `Object2LongMap`） |
| 余额可负 | 否（`increase/decrease` 拒绝越界） | 是（`adjustCurrency` 允许负数，显式设计） |
| 身份 | 卡 UUID + 玩家权限表（OWNER/ADMIN/USABLE） | 会员卡物品上的 `uuid` + 共享列表 + 队伍 UUID |
| 条目存放 | 内存静态注册表，`ServerStarted` 注册、`ServerStopping` 清空 | 静态注册表，`Data` 装载期 `GTOTrade.init()` 一次 |
| 条目同步 | LDLib2 `@RPCPacket` 登录分帧全量（增量未接线） | 不下发条目；条目在两端代码里相同，界面只同步数值/状态 |
| 机器侧数据 | `@Persisted @DescSynced @DropSaved` + `markDirty` | `@SaveToDisk @SyncToClient` 库存 + uipro `SyncValue` |
| 界面框架 | LDLib2 uipro + `DataBindingBuilder` | GTM uipro（Ore UI）+ `SyncValue`/`RPC` |
| 自动交易 | 有（200 tick 兜底 + 输入驱动 + 懒索引） | 无（点击驱动，Ctrl/Shift 倍率） |
| 权限模型 | 银行卡级（多玩家共享同一张卡） | 会员卡级（单玩家/共享名单，只认主 UUID） |
| 多维度 | 无特殊处理 | 能量只认交易站所在维度的队伍电网 |
| 扩展成本 | 加交易类型要写 Definition + Type + Storage | 加条目只写一个 Builder 链 |

## 七、结论

MBT 是一个"可插拔交易框架 + 完整银行系统"：它把交易拆成 check/execute/afterSuccess 三段，用泛型输入输出把不同交易类型隔开，用 54 个钩子覆盖条件与可见性，用自带的 transfer 事务兼容层解决 1.21.1 上"要么全成要么全不成"的问题。它的复杂度主要来自两处：一是把 NeoForge 26.x 的 transfer API 反向移植到 1.21.1（事务、快照、过滤器语义全都要自己兜），二是银行卡与权限模型（卡是对象不是物品，必须配套 SavedData、权限表、认证与界面）。

GTOCore 的贸易站走的是完全相反的路：**不做通用框架，做一台机器 + 一张静态价目表**。条目是纯数据 record，条件是可组合 lambda，次数上限由"条件"和"资源"两层相乘，执行顺序固定为"能量 → 物品 → 流体 → 货币 → 魔力"，回滚靠"先校验后动手"，界面严格遵守服务端权威。它的优势是新增商品几乎零成本、状态一致性好；代价是没有事务，极端情况下（check 与 execute 之间库存被外部改动）会静默少扣，且共享会员名单目前只展示不生效。

如果要在这套 GTOCore 贸易站上继续加东西，优先级建议是：

1. 给 `executeInputOutput` 的每次 `extract/insert` 加返回值校验，失败时把已做的部分退回去（或明确记录日志），补齐"无事务"的短板；
2. 明确 `sharedUUIDs` 的语义——要么让共享名单能代付/共享解锁，要么从 `TradeData` 里去掉，避免误用；
3. 把限购主键（`record` 字符串）收口成常量，避免改名即重置；
4. 若以后需要"动态价格/玩家间挂单"，参照 MBT 的 `TradeDefinition` 三段式扩展而不是往 `TradeEntry` 里塞分支。
