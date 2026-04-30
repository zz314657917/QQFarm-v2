---
title: Current Focus
type: status
repo: QQFarm-v2
last_verified: 2026-04-30
---

# 当前默认关注点
- 当前主线已经从 `Sprint 03` 的 `VIP / 任务 / 排行` 功能实现，推进到 `Sprint 04` 的性能与稳定性治理；当前代码实现和基础构建验证已完成，下一步是 QA。
- 这一轮优先收口运行时稳定性，而不是扩到 `pet / breeder`；`pet / breeder` 仍然顺延到后续 Sprint。
- 排行榜现在应该被理解为“后台异步刷新快照 + GUI 只读分页消费”，不是每次打开 GUI 都扫全量数据。
- runtime reload 的正确语义是“失败后显式退回 not installed 并阻断旧对象”，不要再把 reload 视为弱失败可继续运行。

# 当前仓库事实
- `docs/workflow/status.md` 当前是 `phase: build`、`current_sprint: 4`、`pending_action: execute-qa`
- 本轮核心代码已把排行全量读取、离线玩家查找、存储事务恢复、配置边界规整和线程安全风险做了第一轮收口
- `build.gradle.kts` 已支持可选 `lmCoreV2Jar` / `LMCORE_V2_JAR`，日常 `test/build` 不再强依赖本机 LmCore jar
- 最近一条功能变更是商店种子支持中键按空地数购买，消息文案和测试已同步补齐

# 接手时先看什么
- 要看当前事实快照，先读 `knowledge/tasks/current-task.md`
- 要看构建、部署和最近已确认验证，先读 `knowledge/03-build-and-verify.md`
- 要继续 QA，直接按 `docs/workflow/sprint-04-qa.md`

# 当前高价值验证点
- `/farm rank` 的打开、翻页、切分类是否稳定且页面内容正确
- 目标玩家未命中时命令路径是否仍然清晰，不再退化到重扫描离线玩家
- 故意配错配置后 `/farm admin reload` 的失败提示是否符合预期

# 记录原则
- `knowledge/tasks/current-task.md` 记录当前轮最完整快照
- 这里仅保留稳定方向、默认心智模型和接手重点
- 新的稳定验证结论优先写回 `knowledge/03-build-and-verify.md`，而不是继续堆到 current task
