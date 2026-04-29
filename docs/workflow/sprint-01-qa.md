---
sprint: 1
status: pass
qa_mode: plugin
last_verified: 2026-04-21
---

# Sprint 01 QA

## 验收记录
- 自动化验证：PASS
  - `2026-04-21` 执行 `.\gradlew.bat test`：PASS
  - `2026-04-21` 执行 `.\gradlew.bat build`：PASS
  - 产物：`build/libs/QQFarm-2.0.0-SNAPSHOT.jar`
- 服务端验证：PASS
  - `2026-04-21` 在 `F:/mcplugins/CatServer-1.12.2/build/server-qqfarm-v2` 启动 `CatServer-universal.jar`：PASS
  - `2026-04-21` 日志确认 `[QQFarm] Loading QQFarm v2.0.0-SNAPSHOT` 与 `[QQFarm] Enabling QQFarm v2.0.0-SNAPSHOT`
  - `2026-04-21` 已同步新产物到 `F:/minecraft/server/paper-1.12.2/plugins/QQFarm-2.0.0-SNAPSHOT.jar`
  - `2026-04-21` 已确认插件数据目录生成 `plugins/QQFarm/gui/main.yml`、`shop.yml`、`warehouse.yml`、`seed-bag.yml`
- 服内人工手测：PASS
  - `2026-04-21` 用户确认最近一轮手测无异常
  - 已覆盖本轮新增行为：
    - GUI 布局刷新
    - 商店购买种子提示实际花费
    - 仓库卖出提示收益
    - 主界面一键收获按钮与行为

## 结论
- Sprint 01 contract 验收：PASS
- 当前剩余的 Paper 本地运行时缺口不影响本次 contract 收口
