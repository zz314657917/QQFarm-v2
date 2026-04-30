---
sprint: 4
status: draft
qa_mode: plugin
last_verified: 2026-04-30
---

# Sprint 04 Contract

## Sprint 目标
- 把 `QQFarm-v2` 从“功能可跑”推进到“真实服不容易因 IO、全量扫描或 reload 异常卡住”的稳定状态。
- 本轮只治理性能与运行时稳定性，不恢复新玩法，不扩大到 `pet / breeder`。

## 范围
- 存储 IO 边界：
  - 梳理当前所有会触发 YAML/MySQL 读写的路径，区分必须同步返回的单玩家操作和可异步/可缓存的批量读取。
  - 排行榜、批量读取、离线索引刷新不得在 GUI 点击链路中直接执行全量仓储扫描。
  - Bukkit API 调用必须回到主线程；纯仓储 IO、排序和索引构建可以放到后台线程。
- 排行榜治理：
  - 将排行榜刷新从 GUI 打开/翻页路径中拆出，改为后台定时刷新或显式失效刷新。
  - 明确 YAML 与 MySQL 两种存储下的刷新策略、缓存 TTL、失败保留旧快照策略。
  - 保留现有 `RankingPage` 对 GUI 的分页接口，避免重新暴露整榜复制入口。
- 离线玩家查找：
  - 不再在普通命令路径中直接枚举 `Bukkit.getOfflinePlayers()`。
  - 建立轻量 `name -> uuid/name` 索引，数据来源优先使用在线玩家、已加载农场数据和已知仓储记录。
  - 好友/管理员目标查找在索引未命中时给出清晰失败消息，而不是主线程扫全服历史玩家。
- reload 失败体验：
  - `/farm reload` 或管理员 reload 失败后，不继续暴露旧 runtime 对象。
  - 命令层需要能在 runtime 未安装时返回明确提示，避免玩家侧 GUI/命令看到内部异常文本。
- 本机路径配置化：
  - `build.gradle.kts` 中本机绝对路径改为 `gradle.properties`、环境变量或 lazy provider。
  - 缺少本机测试服路径或本机依赖 jar 时，普通 `test/build` 不失败；只在执行对应本地部署/运行任务时报清晰错误。

## 非范围
- 不恢复 `pet / breeder`。
- 不做跨服排行榜、赛季榜、历史榜、Web 面板或外部 Redis/消息队列。
- 不引入大型异步框架；优先使用 Bukkit scheduler、JDK executor 或项目现有轻量机制。
- 不做旧 Java 数据迁移。
- 不把所有玩家单次状态读写强行异步化到需要改完整 API 形态；本轮重点是批量/排行榜/索引路径。

## 输入 / 输出接口或命令面
- `/farm rank`
  - 打开、翻页、切换分类时只读取缓存快照或分页结果。
  - 快照暂不可用时显示明确提示，不阻塞主线程等待全量仓储读取。
- `/farm friend add <player>`、`/farm friend accept <player>`、管理员肥料/VIP 等目标玩家命令：
  - 使用玩家索引解析目标名。
  - 未命中时提示目标不存在或尚未建立农场数据。
- `/farm reload`
  - 配置或初始化失败时提示 reload 失败原因。
  - 失败后 runtime 处于未安装/不可用状态，普通命令和 GUI 返回统一不可用提示。
- Gradle 本地任务：
  - 本机部署/运行任务在路径缺失时报任务级错误。
  - `test` / `build` 不依赖用户机器上的 `F:/minecraft/...` 或 `F:/mcplugins/...` 绝对路径。

## 业务规则
- 排行榜快照允许短时间延迟，默认延迟窗口由配置或常量控制，目标是减少主线程全量读。
- 状态变更后可以标记排行榜 dirty，但不要求每次变更立刻同步重算整榜。
- 后台刷新失败时保留上一份成功快照，并记录日志；没有任何成功快照时 GUI 显示暂不可用。
- 玩家索引必须大小写不敏感，并保留原始显示名。
- reload 失败不应吞异常；日志保留完整堆栈，玩家/管理员消息保留可读原因。

## 受影响模块
- `src/main/kotlin/com/qqfarm/v2/application/FarmApplicationService.kt`
- `src/main/kotlin/com/qqfarm/v2/application/TaskAndRankModels.kt`
- `src/main/kotlin/com/qqfarm/v2/application/port/FarmRepository.kt`
- `src/main/kotlin/com/qqfarm/v2/bukkit/command/FarmCommands.kt`
- `src/main/kotlin/com/qqfarm/v2/bukkit/gui/FarmGuiService.kt`
- `src/main/kotlin/com/qqfarm/v2/QQFarmPlugin.kt`
- `src/main/kotlin/com/qqfarm/v2/QQFarmRuntime.kt`
- `src/main/kotlin/com/qqfarm/v2/infrastructure/storage/*`
- `src/main/resources/messages.yml`
- `build.gradle.kts`
- `gradle.properties` 或仓库文档中的本地路径说明
- `src/test/kotlin/com/qqfarm/v2/*`
- `knowledge/tasks/current-task.md`

## 验收标准
- 自动化测试覆盖：
  - 排行榜打开/翻页不触发重复全量 `loadAll()`，刷新失败时保留旧快照或返回暂不可用状态。
  - 状态变更只标记 dirty，不在主线程同步重算整榜。
  - 玩家名索引大小写不敏感，未命中时不会调用 `Bukkit.getOfflinePlayers()` 枚举全量历史玩家。
  - reload 失败后 runtime 不可用，并能输出统一错误键。
  - 本机路径缺失时 `test/build` 仍通过。
- 构建验证：
  - `gradlew.bat --project-dir F:/mcplugins/QQFarm-v2 test`
  - `gradlew.bat --project-dir F:/mcplugins/QQFarm-v2 build`
- 插件运行验证至少覆盖：
  - `/farm rank` 打开、翻页、切换分类。
  - 一个离线目标名命令未命中路径。
  - 一次故意配置错误的 reload 失败提示。

## 验证方式
- 先补单元测试锁定缓存、索引、reload 失败态和 Gradle provider 行为，再改实现。
- 如涉及 Bukkit scheduler 或真实 GUI 行为，补最小 BlackBox/test-cell 手测记录。
- 每次引入后台线程或 scheduler 后，检查插件 disable/reload 时是否关闭任务，避免线程泄漏。

## 约束与假设
- 当前 `QQFarmRuntime.reset()` 已经改为清空 nullable runtime 引用，本 Sprint 以此为基础继续完善命令层提示。
- 当前 `RankingPage` 已存在，本 Sprint 不应回退到 GUI 直接拿整榜。
- 真实存储异步化需要保护 Bukkit 主线程边界；禁止在后台线程调用 `Player`、`Inventory`、`Bukkit.getOnlinePlayers()` 等 Bukkit API。
- 本轮完成后再评估是否进入 `pet / breeder`，不要把玩法恢复和性能治理混在同一个实现批次。
