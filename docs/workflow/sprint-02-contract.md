---
sprint: 2
status: draft
qa_mode: plugin
last_verified: 2026-04-22
---

# Sprint 02 Contract

## Sprint 目标
- 在不扩展到 `vip`、`rank`、`task`、`pet`、`breeder` 的前提下，补齐 `friend visit -> steal -> owner event` 的最小可玩闭环。
- 让玩家能够通过好友入口访问好友农场，在受限规则下执行偷菜，并让农场主人看到最近事件记录。

## 范围
- 实现 `friend` 方向的最小命令和 GUI 入口，包括好友列表、好友请求、请求处理和访问好友农场。
- 实现好友申请与接受闭环，并把相关状态持久化到现有 `friendState`。
- 实现访问态下的偷菜链路，复用现有 `steal.yml` 配置和 `stealState` 数据结构。
- 实现主人事件记录，至少覆盖 `FRIEND_REQUEST_RECEIVED`、`FRIEND_REQUEST_ACCEPTED`、`STEAL_SUCCESS` 三类事件。
- 为本轮新增界面补齐 `gui/*.yml`、`messages.yml` 和必要的点击/提示文案。

## 非范围
- 不恢复 `vip`、`rank`、`task`、`pet`、`breeder` 的完整功能。
- 不实现 breeder 守卫概率、加成生效或 breeder 运营界面。
- 不做旧版好友数据迁移、跨服同步、排行类能力或跨会话通知系统。
- 不把当前 Sprint 扩成完整社交系统，只交付能支撑访问和偷菜的最小闭环。

## 输入 / 输出接口或命令面
- `/farm friend`：打开好友列表 GUI。
- `/farm friend add <player>`：向目标玩家发起好友申请。
- `/farm friend accept <player>`：接受指定玩家的好友申请。
- `/farm friend visit <player>`：进入目标好友的农场访问态。
- `/farm friend events`：打开最近农场事件 GUI。
- GUI 入口：
  - 主界面 `friend-slot` 打开好友列表。
  - 好友列表保留请求入口，事件列表通过命令入口打开，不要求在本 Sprint 再新增额外主界面按钮。

## 业务规则
- 好友规则：
  - 自己不能向自己发起申请、接受自己或访问自己。
  - 重复好友申请、重复好友关系和不存在的请求必须被拒绝并给出明确提示。
  - `friend.request-expire-days` 属于本 Sprint 合同范围，过期请求在读取或执行好友操作前必须被清理。
- 访问规则：
  - 非好友不能进入访问态。
  - 当 `friend.allow-offline-visit=false` 时，不能访问离线好友农场。
  - 访问态只允许查看目标农场并执行偷菜；访问者不能种植、施肥、解锁土地、普通收获或改写目标的其他农场数据。
  - 访问态必须提供明确返回自己农场的路径。
- 偷菜规则：
  - 只允许对访问目标的成熟作物执行偷菜。
  - 偷菜成功后，目标地块作物被清空，访问者获得对应作物产量并写入自己的 `warehouse`。
  - 偷菜不计入访问者的普通收获经验和 `totalHarvests`，避免混入种植主循环统计。
  - 如果访问者仓库容量不足，则偷菜失败且不修改双方状态。
  - 每日次数限制、同一地主冷却和同一地块重复限制必须分别受 `steal.daily-limit`、`steal.owner-cooldown-seconds` 和 `stolenLandKeys` 约束。
  - `daily-limit` 按服务器本地自然日重置。
- 事件规则：
  - 好友申请发起时给目标玩家追加 `FRIEND_REQUEST_RECEIVED`。
  - 好友申请接受时给双方追加 `FRIEND_REQUEST_ACCEPTED`。
  - 偷菜成功时给地主追加 `STEAL_SUCCESS`，至少包含操作者、目标地块、作物、数量和时间。
  - 最近事件列表需要按时间倒序展示，并遵守现有 `maxRecent` 上限。

## 受影响模块
- `src/main/kotlin/com/qqfarm/v2/application/FarmApplicationService.kt`
- `src/main/kotlin/com/qqfarm/v2/domain/*`
- `src/main/kotlin/com/qqfarm/v2/bukkit/command/FarmCommands.kt`
- `src/main/kotlin/com/qqfarm/v2/bukkit/gui/*`
- `src/main/kotlin/com/qqfarm/v2/config/PluginConfigLoader.kt`
- `src/main/resources/messages.yml`
- `src/main/resources/gui/*.yml`
- `src/test/kotlin/com/qqfarm/v2/*`

## 验收标准
- 自动化验证至少覆盖：
  - 好友申请、过期清理、接受后的状态变更。
  - 非好友、自访问和 `allow-offline-visit=false` 时的访问拒绝。
  - 访问态下种植、施肥、解锁、普通收获被正确拦截。
  - 偷菜受每日次数、同一地主冷却、单地块重复限制和访问者仓库容量约束。
  - 偷菜成功后访问者仓库增加、地主地块清空且追加事件记录。
  - `/farm friend events` 能展示最近事件。
- `.\gradlew.bat test` 通过。
- `.\gradlew.bat build` 通过，并产出 `build/libs/QQFarm-2.0.0-SNAPSHOT.jar`。
- CatServer 1.12.2 服内手测至少覆盖：
  - 两个玩家完成 `add -> accept -> visit`。
  - 访问者只能偷成熟作物，不能执行种植、收获、解锁、施肥。
  - 访问者偷菜成功后，作物进入访问者仓库且地主地块被清空。
  - 主人能够在事件面板中看到本轮新增事件。

## 验证方式
- 先补单元测试或仓储契约测试，再执行 `.\gradlew.bat test`。
- 构建阶段执行 `.\gradlew.bat build`。
- 运行验收默认以 `CatServer 1.12.2` 为主；当前本机缺少可直接启动的 Paper server jar，不把 Paper 本地启动作为本 contract 的阻塞项。

## 约束与假设
- 本 contract 默认沿用现有 `friend.yml`、`steal.yml`、`farm-events.yml` 配置地基，不另起新的配置体系。
- 访问态默认复用现有农场 GUI 渲染，但必须通过 holder 或上下文显式区分“自己农场”和“访问好友农场”。
- 本 Sprint 只交付最小闭环，不要求补齐删除好友、拒绝申请、批量操作或 breeder 联动特效。
