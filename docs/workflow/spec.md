---
repo: QQFarm-v2
project_type: minecraft-plugin
qa_mode: plugin
last_verified: 2026-04-22
---

# Product Spec

## 一句话需求
- 在独立新仓库 `QQFarm-v2` 中持续推进 `QQFarm` 的 `TabooLib + Kotlin + Gradle` v2 重写，按 Sprint 分阶段恢复旧玩法闭环。

## 当前产品状态
- Sprint 01 已交付种植经济主循环：土地、播种、成长、成熟、收获、仓库、商店、施肥和核心 Hook。
- Sprint 02 已交付社交访问链路：好友申请/接受、访问好友农场、偷菜、owner 事件记录，以及当前仓库自己的 BlackBox test-cell 自动化入口。
- 当前仓库仍保持 breaking rewrite 边界：不承诺兼容旧配置、旧数据和旧 GUI YAML。

## 目标与非目标
- 目标：保持插件身份为 `QQFarm` 与 `/farm` 主命令，同时把 v2 研发与旧 Java 线彻底拆仓。
- 目标：在下一阶段恢复 `VIP / 任务 / 排行` 这条扩展系统链路，并与现有种植经济、好友访问和偷菜规则接通。
- 目标：继续沿用 `domain -> application -> bukkit -> storage/hook` 的分层方向，不回退到旧仓库的职责耦合写法。
- 非目标：当前阶段不恢复 `pet`、`breeder` 的完整玩法闭环。
- 非目标：不做 side-by-side 双插件并行，不恢复旧 JavaPlugin 入口。
- 非目标：不在没有明确价值的前提下，把 Sprint 03 扩大成全量旧服功能追平。

## 关键约束
- 运行目标仍是 Bukkit / Paper / CatServer 1.12.2，对外行为要避开高版本 API。
- `qa_mode=plugin`，验收以 Gradle 构建、自动化测试、BlackBox 本地回归和 1.12.2 手测清单为主。
- 当前仓库已经有 test-cell 自动化脚本，后续 GUI/命令型能力优先复用这条回归入口。
- 继续以当前 v2 数据模型为主，不为了兼容旧夹具而把旧结构重新带回核心业务模型。

## 技术方向
- `domain` 负责土地、作物、好友访问、偷菜、VIP 加成、任务进度与排行快照等纯业务规则。
- `application` 负责玩家加载保存、播种/收获/出售、好友操作、VIP 授权、任务进度更新、排行查询等用例编排。
- `bukkit` 负责 TabooLib 插件入口、命令注册、监听器、Inventory GUI 与调度绑定。
- `storage` 负责 YAML / MySQL 仓储与旧数据兼容读取；`hook` 负责 Vault、PlaceholderAPI、PlayerPoints 的能力探测和翻译。
- 新阶段继续优先补测试和 BlackBox 自动化，再做 GUI/命令接线。

## Sprint 计划
- Sprint 1：v2 基础版，覆盖构建骨架、核心领域、YAML/MySQL 持久化、主命令、基础 GUI、外部 Hook 和测试基线。
- Sprint 2：恢复好友访问与社交偷菜链路，并补齐 owner event 与 BlackBox 本地自动化回归。
- Sprint 3：恢复 `VIP / 任务 / 排行` 这条扩展系统链路。
- Sprint 4：性能与稳定性治理，重点处理主线程 IO、排行榜后台刷新/索引、离线玩家查找、reload 失败提示和本机路径配置化。
- Sprint 5：恢复 `pet / breeder` 及其关联 GUI 与联动效果。
- Sprint 6：做收口优化、兼容说明、迁移辅助和长期维护文档。
