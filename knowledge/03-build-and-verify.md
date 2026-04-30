---
title: Build And Verify
type: build
repo: QQFarm-v2
last_verified: 2026-04-30
---

# 构建工具
- Gradle Wrapper `8.14.3`
- Kotlin JVM `1.8.22`
- TabooLib Gradle Plugin `2.0.36`
- Gradle 运行时 JDK `21`
- 目标字节码 `Java 8`

# 常用命令
- `.\gradlew.bat test`
- `.\gradlew.bat build`
- `.\gradlew.bat prepareOfflineServerBundle`
- `.\gradlew.bat prepareOfflineServerRuntime`
- `.\gradlew.bat deployToLocalTestServer`

# 当前已确认验证结果
- `2026-04-30` 执行 `gradlew.bat --project-dir F:/mcplugins/QQFarm-v2 test --tests com.qqfarm.v2.application.FarmApplicationServiceTest --tests com.qqfarm.v2.config.PluginConfigLoaderTest --tests com.qqfarm.v2.storage.FarmRepositoryContractTest`：PASS
- `2026-04-30` 执行 `gradlew.bat --project-dir F:/mcplugins/QQFarm-v2 test`：PASS
- `2026-04-30` 执行 `gradlew.bat --project-dir F:/mcplugins/QQFarm-v2 build`：PASS
- `2026-04-30` 执行 `jar tf F:/mcplugins/QQFarm-v2/build/libs/QQFarm-2.0.0-SNAPSHOT.jar | Select-String cc/mcstory/lmcore/api`：无输出，确认 compile-only LmCore API stubs 没被打进插件 jar
- `2026-04-21` 执行 `.\gradlew.bat prepareOfflineServerRuntime`：PASS
- `2026-04-21` 在 `F:/mcplugins/CatServer-1.12.2/build/server-qqfarm-v2` 用 `java -jar CatServer-universal.jar nogui` 启动：PASS，日志出现 `[QQFarm] Enabling QQFarm v2.0.0-SNAPSHOT`
- `2026-04-21` 已把 `build/libs/QQFarm-2.0.0-SNAPSHOT.jar` 同步到 `F:/minecraft/server/paper-1.12.2/plugins/` 和 `F:/mcplugins/CatServer-1.12.2/build/server-qqfarm-v2/plugins/`
- `2026-04-21` 用户确认最近一轮服内手测通过，GUI 布局刷新、种子购买提示、仓库卖出提示和一键收获未见异常

# Sprint 04 已落实的验证语义
- 排行榜 GUI 已改为读只读快照，不再在打开或翻页时触发全量扫描
- 排行快照刷新失败时保留上一份成功快照
- 离线玩家目标查找不再兜底扫 `Bukkit.getOfflinePlayers()`
- `loadedStates` / `pendingStateLoads` 已改为 `ConcurrentHashMap`
- `MySqlFarmRepository.save()` 已补 `rollback()` 和 `autoCommit` 恢复
- `PluginConfigLoader` 已对调度 tick、土地数、仓库容量、肥料参数、升级经验和开地价格做边界规整
- reload 失败后 runtime 会明确回到 `not installed` 语义，不继续暴露旧对象
- 商店种子支持中键按空地数购买，相关消息与测试已补齐

# BlackBoxPro / test-cell 补充结论
- `2026-04-22` 本地 1.12.2 BlackBoxPro 流程已分层：开关手测环境用 `blackboxpro-manual-session`，跑 `smoke / full` 回归和排障用 `blackboxpro-local-regression`
- `QQFarm-v2` 当前没有自动接入“开 test-cell 前先复制当前仓库插件”的显式 deploy profile，不要混同旧仓库 `QQFarm`
- `Invoke-TestCell.ps1` / `Invoke-TestCell1201.ps1` 在 StrictMode 下收集 bot classpath 时，必须先判断 `downloads.artifact.path` 是否存在，否则 `ensure` 会在 bot 启动前失败

# 产物目录
- `build/libs/QQFarm-2.0.0-SNAPSHOT.jar`
- `build/offline-server-bundle/plugins/QQFarm-2.0.0-SNAPSHOT.jar`
- `build/offline-server-bundle/libraries/**`
- `F:/mcplugins/CatServer-1.12.2/build/server-qqfarm-v2/**`

# 离线部署说明
- 当前 TabooLib 运行时仍需要服务端根目录下的 `libraries/`
- 如果测试服不能联网，不要只复制插件 jar
- `prepareOfflineServerBundle` 会整理插件 jar 和所需运行库
- `prepareOfflineServerRuntime` 会把插件、`libraries/`、服务端 jar 和可直接启动的 `start.bat` 一起整理到独立目录
- `deployToLocalTestServer` 会把这些内容直接复制到本机测试服

# Reload 边界
- 代码和 GUI 结构改动仍然需要重启服务端
- `/farm reload` 只负责 `config.yml`、`crops.yml`、`messages.yml`、`gui/*.yml` 的默认值补齐、运行时重建、PAPI 重绑和已打开 GUI 刷新
- `F:/minecraft/server/paper-1.12.2` 目前只是部署目录，不含可直接启动的 Paper 服务端 jar

# 当前推荐下一步
1. 按 `docs/workflow/sprint-04-qa.md` 做 Sprint 04 QA，而不是继续加功能
2. 重点手测 `/farm rank` 打开、翻页、切分类
3. 重点验证目标玩家未命中路径与故意配错配置后的 reload 失败提示
