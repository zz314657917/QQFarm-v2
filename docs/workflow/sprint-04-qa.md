---
sprint: 4
status: pending
qa_mode: plugin
last_verified: 2026-04-30
---

# Sprint 04 QA

- 待 Sprint 04 contract 通过 review 且实现完成后执行。
- 默认验证路径：
  - `gradlew.bat --project-dir F:/mcplugins/QQFarm-v2 test`
  - `gradlew.bat --project-dir F:/mcplugins/QQFarm-v2 build`
  - 打开 `/farm rank`，翻页并切换分类。
  - 验证目标玩家名未命中时不会卡顿，且提示清晰。
  - 故意制造配置错误并执行 reload，确认 runtime 不复用旧对象且提示可读。
