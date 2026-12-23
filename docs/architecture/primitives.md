# GTOUtils 原语边界

GTOUtils 只提供与具体玩法无关的世界运行时基础设施。调用方应先判断问题属于哪个原语，再使用该原语的唯一入口。业务模组不得复制这些原语的局部实现。

## 架构关系

```text
Level
├── Spatial lookup and index
├── Schedule lanes and tasks
└── Scope ownership and reactive state
        └── runs on a Schedule lane
```

`Level` 是运行时宿主和释放边界，不与另外三个原语处于同一抽象层。空间、调度和作用域的数据都必须挂在具体世界或具体车道上，不能以维度为键建立静态全局表。

## Spatial

Spatial 负责“在哪里找到候选对象”，包括一次性扫描和持续索引两条路线。

### 一次性扫描

- 按方块状态在范围中查找格子：使用 `SectionScanner`。
- 把扫描接到 Minecraft 世界：使用 `LevelSectionScanner`。
- 需要保留原版 `betweenClosed` 或 `withinManhattan` 的结果顺序时，使用扫描器提供的对应入口。
- 结果集合由调用方提供，查询本身不得为每个候选对象建立临时集合。
- 只有在区段调色板无法排除目标时才逐格读取。

禁止在重复调用的热路径中直接使用 `BlockPos.betweenClosed` 扫完整范围，除非范围是固定且经过基准证明比区段扫描更合适。

### 持续索引

- 按方块位置保存自定义对象：使用 `BlockIndex`。
- 按方块实体类型查询：使用 `BlockEntityIndex`。
- 按能力查询且能力不能由类型直接决定：使用 `ProbedBlockEntityIndex`。
- 按维度保存索引实例：使用 `LevelBlockIndex` 或 `LevelStore`。
- 方块实体自动登记只能经过 `BlockEntityTracking`，不得由每个方块实体自行注册。

索引只能在模组加载阶段创建。索引查询只能在拥有该维度的车道上执行。区块卸载、方块实体替换和清空必须由 GTOUtils 的 mixin 入口统一处理。

### 几何和结果顺序

- 范围表达使用 `BlockRange`。
- 原版顺序转换使用 `BlockOrder`。
- 稀疏整数坐标结构使用 `BlockOctree`。

这些类只描述几何和数据结构，不负责维度生命周期，也不应直接持有 `Level`。

## Schedule

Schedule 负责“什么时候执行工作”。所有延迟、周期、去重和批量任务统一经过 `SchedulerRegistry` 取得车道。

- `TickScheduler` 是时间算法本体，可独立测试。
- `SchedulerRegistry` 是 Minecraft 生命周期接入和车道注册入口。
- `Task` 表示可取消的排队任务。
- `Cadence` 描述周期和相位。
- `CoalescedTask` 负责同轮去重和窗口节流。
- `TickBatch` 负责按维度合并批量工作。
- `AsyncScheduler` 只负责跟随主车道投递异步工作，不能承载作用域。
- `WaitList` 用于长期等待某个同步事件，不能用每次订阅 `Signal` 代替。

业务代码不得自建静态 tick 队列、线程池或以维度为键的任务表。

任务所有者是方块实体、实体或作用域时，必须把所有者传给调度器，使对象移除或作用域结束时任务自动停止。

## Scope

Scope 负责“谁拥有资源、何时生效、依赖改变时如何撤销和重建”。它不是普通的回调集合，也不是业务状态容器。

- `Scope` 是作用域和反应式派生的公共入口。
- `OwnedScope` 表示调用方可以显式结束的根作用域。
- `ScopeSlot` 表示可替换的单个实例作用域。
- `ScopeKind` 表示按拥有者分片的同类作用域。
- `ScopeKey` 表示作用域内带类型的服务。
- `Signal`、`Cell`、`Poll`、`KeyedSignal` 是依赖追踪原语。
- `ScopePool` 表示挂在作用域上的共享资源池。

有生命周期的任务、监听器、资源借用和网络连接必须挂在作用域上。作用域只能建立和使用在所属主车道；异步车道不能创建作用域。回调拿到的作用域不能被当成可结束的 `OwnedScope`。

状态使用规则：

- 单值状态使用 `Cell`。
- 无事件来源的周期检查使用 `Poll`。
- 按键分片的变化使用 `KeyedSignal`。
- 条件期间登记副作用使用 `effectWhile`。
- 值变化时先撤旧再施新使用 `effect`。
- 不要在派生函数中登记新的副作用。

## Level

Level 负责“状态归属在哪里，以及世界卸载时如何释放”。

- 世界级对象使用 `LevelStore`。
- 读取已加载区块使用 `LoadedChunks`，不得触发区块加载。
- 需要维度级共享假玩家时使用 `SharedFakePlayer`。
- mixin 只负责把 Minecraft 生命周期接入 GTOUtils，不承载玩法逻辑。

禁止建立 `Map<Level, ...>`、`WeakHashMap<Level, ...>` 或其他以维度为键的静态缓存。世界卸载时应由 `LevelStore` 的释放回调负责清理。

## 依赖方向

允许的依赖方向如下：

```text
Level       <- Spatial
Level       <- Schedule
Schedule    <- Scope
Scope       <- business code
Spatial     <- business code
Level       <- business code
```

对应的 Java 包为：`level` 承载世界状态，`spatial` 承载空间算法，`schedule` 承载车道和任务，`scope` 承载所有权与反应式状态。`schedule.SchedulerRuntime` 和 `scope.ScopeRuntime` 只用于两个基础包之间的内部协议，业务模组不得调用。

算法类不得依赖具体玩法模组。业务模组可以同时使用多个原语，但应由业务层组合，而不是让 Spatial 直接调用某个玩法的调度器或让 Schedule 直接知道某种方块实体。

## 命名规范

- 原语包名使用单数概念：`level`、`spatial`、`schedule`、`scope`。
- 算法本体使用描述职责的单数名：`TickScheduler`、`SectionScanner`、`BlockOctree`。
- Minecraft 适配器使用 `Level`、`Client` 或 `Server` 前缀或后缀明确宿主：`LevelSectionScanner`、`LoadedChunks`、`ClientSchedulerEvents`。
- 持有索引的类统一以 `Index` 结尾；生命周期适配器统一以 `Tracking`、`Visibility` 或 `Store` 结尾。
- 作用域相关类型统一以 `Scope`、`Signal`、`Cell`、`Poll`、`Pool` 等语义后缀命名，不把作用域类型藏在调度器命名下。
- 同一层级的类不得混用“工厂复数名、算法单数名、实现细节名”表达同一职责。公共入口、算法本体和 Minecraft 适配器要有稳定且对称的命名。

命名调整优先通过一次性迁移完成，不保留两套有逻辑的公共实现。必要的兼容入口只能是无逻辑转发，并应在下一次主版本迁移时移除。
