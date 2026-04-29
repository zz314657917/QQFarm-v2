---
sprint: 3
status: draft
qa_mode: plugin
last_verified: 2026-04-22
---

# Sprint 03 Contract

## Sprint 目标
- 在不扩展到 `pet / breeder` 的前提下，恢复 `VIP / 任务 / 排行` 这条扩展系统闭环。
- 让现有种植经济与好友偷菜主循环可以为 VIP 加成、每日任务进度和排行展示提供稳定输入。

## 范围
- 实现 `VIP` 的最小闭环：
  - 新增 VIP 配置与玩家状态模型。
  - 提供玩家侧 `VIP` 面板与管理员授予入口。
  - 至少接通现有主循环中的部分加成：商店价格、土地解锁、仓库容量、每日偷菜上限中的 2-4 项，具体以配置驱动。
- 实现 `任务` 的最小闭环：
  - 新增每日任务配置、进度状态与奖励领取。
  - 将任务进度接入当前已有动作：播种、收获、出售、偷菜。
  - 提供玩家侧任务 GUI，展示进度与领取状态。
- 实现 `排行` 的最小闭环：
  - 新增排行查询服务与只读排行 GUI。
  - 至少展示 `level / gold-earned / harvest / vip-level` 四类排行。
  - 支持分页或分类切换中的一种，优先选择最小可行方案。
- 为本轮新增能力补齐 `messages.yml`、配置文件和 `gui/*.yml`。

## 非范围
- 不恢复 `pet`、`breeder` 的完整玩法、GUI 和效果链路。
- 不做 VIP 自助购买商城、VIP 日常礼包、复杂续费策略或跨服 VIP 同步。
- 不做周任务、成就系统、赛季排行、历史榜单或离线排行榜缓存导出。
- 不在本 Sprint 内引入新的第三方依赖或支付链路。

## 输入 / 输出接口或命令面
- `/farm vip`
  - 打开 VIP 面板，展示当前等级、到期信息和本期已接通加成。
- `/farm vip grant <player> <level> [days]`
  - 管理员授予或更新 VIP。
- `/farm task`
  - 打开每日任务 GUI，展示任务进度与奖励领取状态。
- `/farm rank`
  - 打开排行 GUI，查看当前支持的排行分类。
- GUI 输出：
  - `VIP` 面板为只读展示 + 管理授予结果反馈。
  - `任务` 面板允许领取已完成未领取的奖励。
  - `排行` 面板只读，不允许修改玩家状态。

## 业务规则
- VIP 规则：
  - VIP 等级与持续时间来自配置或管理员指令，不在本 Sprint 内开放玩家购买。
  - 已过期 VIP 在读取或玩家上线时必须被归零或降级到普通状态。
  - VIP 加成只能通过 application/domain 统一生效，不允许在 GUI 或命令层各自复制计算。
- 任务规则：
  - 每日任务按服务器本地自然日重置。
  - 同一任务奖励只能领取一次。
  - 任务进度更新必须由真实业务动作驱动，不能通过仅打开 GUI 或查询命令刷进度。
- 排行规则：
  - 排行默认从当前仓储快照读取，不引入额外数据库表。
  - 排行结果需要稳定排序；同值时用玩家名或 UUID 做次级稳定排序即可。

## 受影响模块
- `src/main/kotlin/com/qqfarm/v2/domain/*`
- `src/main/kotlin/com/qqfarm/v2/application/*`
- `src/main/kotlin/com/qqfarm/v2/bukkit/command/FarmCommands.kt`
- `src/main/kotlin/com/qqfarm/v2/bukkit/gui/*`
- `src/main/kotlin/com/qqfarm/v2/config/*`
- `src/main/kotlin/com/qqfarm/v2/infrastructure/storage/*`
- `src/main/resources/messages.yml`
- `src/main/resources/*.yml`
- `src/main/resources/gui/*.yml`
- `src/test/kotlin/com/qqfarm/v2/*`
- `scripts/`

## 验收标准
- 自动化验证至少覆盖：
  - VIP 过期/授予后的状态变更。
  - 至少两项 VIP 加成在对应业务动作中生效。
  - 每日任务进度会随着播种、收获、出售、偷菜更新，且奖励只能领取一次。
  - 排行服务能按约定字段返回稳定排序结果。
- `.\gradlew.bat test` 通过。
- `.\gradlew.bat build` 通过，并产出 `build/libs/QQFarm-2.0.0-SNAPSHOT.jar`。
- BlackBox 或同级本地自动化至少覆盖：
  - `/farm vip`、`/farm task`、`/farm rank` 三个入口可打开。
  - 至少一条任务奖励领取链路通过。
- CatServer 1.12.2 手测至少覆盖：
  - VIP 授予后加成立刻体现在实际主循环行为。
  - 任务进度与奖励领取 UI 行为正确。
  - 排行 GUI 可打开并展示预期分类。

## 验证方式
- 先补单元测试或仓储/服务层测试，再执行 `.\gradlew.bat test`。
- 构建阶段执行 `.\gradlew.bat build`。
- 运行验收优先扩展当前仓库的 test-cell BlackBox 脚本；如果脚本覆盖不足，再补 CatServer 手测结论。

## 约束与假设
- 本 contract 默认沿用现有 test-cell 与 BlackBox 本地回归链路，不重建另一套自动化框架。
- 本 Sprint 优先恢复“能影响当前主循环或能被当前主循环驱动”的 VIP/任务/排行能力，而不是追求旧仓库所有边角功能一次回归。
