---
sprint: 1
status: approved
qa_mode: plugin
last_verified: 2026-04-21
---

# Sprint 01 Contract

## Sprint 目标
- 在 `QQFarm-v2` 独立仓库中完成 v2 第一阶段基础版，并保持本地构建和测试可持续运行。

## 验收标准
- `.\gradlew.bat test` 通过
- `.\gradlew.bat build` 通过
- 产出 `build/libs/QQFarm-2.0.0-SNAPSHOT.jar`
- 1.12.2 测试服内可手测 `/farm` 主循环
