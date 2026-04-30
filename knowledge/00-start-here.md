---
title: Start Here
type: index
repo: QQFarm-v2
last_verified: 2026-04-30
---

# 一句话说明
`QQFarm-v2` 是独立新仓库，承载旧 `QQFarm` 的 TabooLib v2 breaking rewrite。当前主线已经从早期“种植经济可玩”推进到 `Sprint 04` 的性能与稳定性治理，代码实现和基础构建验证已完成，下一步是按 workflow 做 QA。

# 推荐阅读顺序
1. `knowledge/03-build-and-verify.md`
2. `knowledge/05-current-focus.md`
3. `knowledge/tasks/current-task.md`
4. `docs/workflow/status.md`
5. `docs/workflow/sprint-04-contract.md`
6. `docs/workflow/sprint-04-qa.md`

# 当前关键目录
- `src/main/kotlin/com/qqfarm/v2`
- `src/main/resources`
- `src/main/resources/gui`
- `src/test/kotlin/com/qqfarm/v2`
- `docs/workflow`
- `knowledge`

# 当前关键文件
- `build.gradle.kts`
- `settings.gradle.kts`
- `gradlew.bat`
- `src/main/kotlin/com/qqfarm/v2/QQFarmPlugin.kt`
- `src/main/kotlin/com/qqfarm/v2/application/FarmApplicationService.kt`
- `src/main/kotlin/com/qqfarm/v2/bukkit/gui/RankingPage.kt`
- `docs/workflow/status.md`

# 当前入口结论
- 当前 workflow 阶段是 `build`，当前 Sprint 是 `Sprint 04`，待执行动作是 `execute-qa`。
- 这轮主线不是继续加 `pet / breeder`，而是先把排行读取、reload 失败边界、配置边界和线程安全风险收口。
- `knowledge/tasks/current-task.md` 是当前最完整的事实快照；`knowledge/05-current-focus.md` 只保留稳定方向和接手重点。
