---
sprint: 2
status: pass
qa_mode: plugin
last_verified: 2026-04-22
---

# Sprint 02 QA

## 自动化验证记录
- `2026-04-22` 执行 `.\gradlew.bat test`：PASS
- `2026-04-22` 执行 `.\gradlew.bat build`：PASS
- `2026-04-22` 执行
  - `powershell -ExecutionPolicy Bypass -File "F:/mcplugins/QQFarm-v2/scripts/run-sprint-02-blackbox-qa.ps1" -AcquireCell -CleanupCell`
  - 结果：PASS

## BlackBoxPro 本地回归结果
- 使用 `cell-01`
- relay：PASS
- 当前仓库 jar 已部署到 test-cell：PASS
- 测试结束后：
  - `stop` 已执行
  - lease 已释放
- 关键断言：
  - `/farm friend` 能打开好友列表 GUI
  - `/farm friend visit summer` 能打开访问态 GUI
  - 点击成熟地块后，访客聊天提示“你成功偷取了 1 个 小麦。”
  - 访客仓库：`warehouse.wheat = 1`
  - 访客偷菜状态：
    - `dailyStealCount = 1`
    - `ownerCooldowns[ownerUuid]` 已写入
    - `stolenLandKeys` 包含 `ownerUuid:0`
  - owner 农场状态：
    - `lands[0].crop = null`
    - 最新 `farmEvents[0].type = STEAL_SUCCESS`

## QA 过程中修复并复测通过的问题
- 旧 test-cell 存档兼容：
  - `breederState.slots[*].effects` 旧对象结构
  - `stealState.dailyCount` / `stolenLands` 旧字段
- Gson 运行时兼容：
  - CatServer 1.12.2 环境下不可用 `JsonParser.parseString(...)`

## 当前结论
- Sprint 02：PASS
- `friend visit -> steal -> owner event` 的 BlackBox 本地自动化链路：PASS
- 当前仓库已经具备可复跑自动化入口：
  - [scripts/run-sprint-02-blackbox-qa.ps1](/F:/mcplugins/QQFarm-v2/scripts/run-sprint-02-blackbox-qa.ps1)
