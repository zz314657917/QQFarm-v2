---
title: Current Task
type: task
status: build
last_verified: 2026-04-30
---

# 背景
- `QQFarm-v2` 已完成上一轮 v2 功能线后，复核发现排行榜全量读取、存储事务、runtime reload 失败态、配置边界和线程安全有稳定性风险。
- 本次按低风险修复处理，没有启动新的 PGE Sprint；主线程 IO 全面异步化仍需要单独 contract 设计。

# 当前目标
- Sprint 04：性能与稳定性治理。当前代码实现和基础构建验证已完成，下一步是按 `docs/workflow/sprint-04-qa.md` 做 QA。

# 本次已完成
- 已把 `docs/workflow/status.md` 推进到 Sprint 04 `build`，下一步是 QA。
- 已新增 `docs/workflow/sprint-04-contract.md`、`docs/workflow/sprint-04-review.md`、`docs/workflow/sprint-04-qa.md`。
- 已更新 `docs/workflow/spec.md`，把 `pet / breeder` 顺延到 Sprint 05，收口优化顺延到 Sprint 06。
- Sprint 04 contract 已通过 review，并已实现核心项：
  - `RankingPage` 改为只读缓存快照，GUI 打开/翻页不再触发仓储全量扫描。
  - 新增 `refreshRankingSnapshot(s)`，插件入口用异步 scheduler 定时刷新排行榜快照，reload/disable 时会取消任务。
  - 排行榜刷新失败会保留上一份成功快照。
  - 新增玩家名索引 `findKnownPlayerByName()`，命令目标查找不再枚举 `Bukkit.getOfflinePlayers()`。
  - `build.gradle.kts` 改为可选 `lmCoreV2Jar` / `LMCORE_V2_JAR`，并新增 compile-only LmCore API stubs，普通 `test/build` 不依赖本机 LmCore jar。
  - reload 失败时命令层在 runtime 未安装情况下有兜底提示。
- `FarmApplicationService` 新增 60 秒排行榜缓存，并在状态持久化/异步保存失败/关闭时失效缓存。
- 新增 `RankingPage`，GUI 排行榜改为分页读取，不再用 `getRanking(category, Int.MAX_VALUE)` 复制整张榜单。
- `loadedStates` / `pendingStateLoads` 改为 `ConcurrentHashMap`，降低 LmCore 异步回调与主线程访问冲突风险。
- `MySqlFarmRepository.save()` 在异常时执行 `rollback()`，并在 `finally` 恢复 `autoCommit = true`。
- `PluginConfigLoader` 对关键数值做边界规整：调度 tick、土地数、仓库容量、肥料参数、升级经验、开地价格等。
- `QQFarmRuntime.reset()` 改为清空 nullable runtime 引用，reload 失败后访问会明确报 `runtime-not-installed`，不再继续暴露旧对象。
- 删除 `FarmEngine.refreshGrowth()` 中不可达的占位条件。

# 已确认事实
- 本次没有解决“所有 YAML/MySQL IO 异步化”；当前只是避免排行榜 GUI 频繁重复扫全量数据。
- 构建脚本中的本机绝对路径、离线玩家枚举优化仍未处理。
- `build.gradle.kts` 仍会输出 Gradle deprecated warning，属于既有警告。

# 待验证点
- 建议在 Paper 1.12.2 / test-cell 中实际打开 `/farm rank`，翻页并切换分类，观察无报错且页面内容正确。
- 建议手动验证 `/farm admin reload` 在配置错误时的提示体验；当前 runtime 会阻断旧对象，但命令层错误提示还可继续优化。

# 当前结论
- 代码层基础修复和 Sprint 04 核心实现已完成，单元测试和构建通过。
- 当前 PGE 阶段是 `build`，下一合法动作是 QA，不是继续加新功能。

# 下一步
- 执行 Sprint 04 QA：`/farm rank` 打开/翻页/切换分类、目标玩家未命中路径、故意配置错误 reload 失败提示。
- QA 通过后再把 workflow 推进到 `done`；失败则写 fix-log 后进入修复。

# 验证记录
- `gradlew.bat --project-dir F:/mcplugins/QQFarm-v2 test --tests com.qqfarm.v2.application.FarmApplicationServiceTest --tests com.qqfarm.v2.config.PluginConfigLoaderTest --tests com.qqfarm.v2.storage.FarmRepositoryContractTest`：PASS
- `gradlew.bat --project-dir F:/mcplugins/QQFarm-v2 test`：PASS
- `gradlew.bat --project-dir F:/mcplugins/QQFarm-v2 build`：PASS
- `jar tf F:/mcplugins/QQFarm-v2/build/libs/QQFarm-2.0.0-SNAPSHOT.jar | Select-String cc/mcstory/lmcore/api`：无输出，确认 compile-only stubs 未打进插件 jar。
