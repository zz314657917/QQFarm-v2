---
title: Build And Verify
type: build
repo: QQFarm-v2
last_verified: 2026-04-22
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

# 当前已验证结果
- `2026-04-21` 执行 `.\gradlew.bat test`：PASS
- `2026-04-21` 执行 `.\gradlew.bat build`：PASS
- `2026-04-21` 执行 `.\gradlew.bat prepareOfflineServerRuntime`：PASS
- `2026-04-21` 在 `F:/mcplugins/CatServer-1.12.2/build/server-qqfarm-v2` 用 `java -jar CatServer-universal.jar nogui` 启动：PASS，日志出现 `[QQFarm] Enabling QQFarm v2.0.0-SNAPSHOT`
- `2026-04-21` 已把 `build/libs/QQFarm-2.0.0-SNAPSHOT.jar` 同步到 `F:/minecraft/server/paper-1.12.2/plugins/` 和 `F:/mcplugins/CatServer-1.12.2/build/server-qqfarm-v2/plugins/`
- `2026-04-21` 用户确认最近一轮服内手测通过，当前新增的 GUI 布局刷新、种子购买花费提示、仓库卖出收益提示和一键收获行为没有发现异常

# BlackBoxPro / test-cell 补充结论
- `2026-04-22` BlackBoxPro 本地 1.12.2 流程已经分层：开关手测环境、看池状态、按显式 deploy profile 自动构建并复制插件，用 `blackboxpro-manual-session`；跑 `smoke / full` 回归、排障和结果汇总，继续用 `blackboxpro-local-regression`。
- `blackboxpro-manual-session` 的 `open` 默认顺序是：识别工作区 -> 命中显式 deploy profile 时先构建当前仓库 -> 复制最新 jar 到抢到的 test-cell `plugins/` -> 执行 `ensure` -> 校验 relay / bot ready -> 写入最近一次成功打开的 session state；`close` 默认执行 `stop + release`。
- 当前第一版只支持显式 deploy profile，不做任意仓库自动猜测；`C:/Users/Administrator/.codex/skills/blackboxpro-manual-session/scripts/repo-deploy-profiles.json` 目前首个样例是旧仓库 `F:/mcplugins/QQFarm`，不要误以为 `QQFarm-v2` 已自动接入这条“开环境前先复制当前插件”的链路。
- `F:/mcplugins/BlackBoxPro-dev-2.0/scripts/test-cells/Invoke-TestCell.ps1` 和 `Invoke-TestCell1201.ps1` 在 PowerShell StrictMode 下收集 bot classpath 时，不能直接访问 `$lib.downloads.artifact.path`；`bot.json` 的 `libraries` 里有条目缺少 `downloads`，也有 `downloads` 下没有 `artifact`，必须先判断属性是否存在，否则 `ensure` 会在 bot 启动前直接失败。
- 这组结论属于跨仓库可复用的 BlackBoxPro 工作流经验；如果后续需要同步全局记忆，可按 `LEARNINGS.md` 候选条目晋升，而不是只留在当前会话里。

# 产物目录
- `build/libs/QQFarm-2.0.0-SNAPSHOT.jar`
- `build/offline-server-bundle/plugins/QQFarm-2.0.0-SNAPSHOT.jar`
- `build/offline-server-bundle/libraries/**`
- `F:/mcplugins/CatServer-1.12.2/build/server-qqfarm-v2/**`

# 离线部署说明
- 这版 TabooLib 运行时需要服务端根目录下的 `libraries/`
- 如果测试服不能联网，不要只复制插件 jar
- `prepareOfflineServerBundle` 会把插件 jar 和所需的 TabooLib / Reflex / Kotlin 运行库一起整理出来
- `prepareOfflineServerRuntime` 会把插件、`libraries/`、服务端 jar 和正确的 `start.bat` 一起整理到独立目录
- `deployToLocalTestServer` 会把这两部分直接复制到本机测试服

# Reload 边界
- 代码和 GUI 结构改动必须重启服务端
- `/farm reload` 只负责 `config.yml`、`crops.yml`、`messages.yml` 和 `gui/*.yml` 的默认值补齐、运行时重建、PAPI 重绑和已打开 GUI 刷新
- `F:/minecraft/server/paper-1.12.2` 目前是部署目录，不含可直接启动的 Paper 服务端 jar

# 当前推荐下一步
1. 如果需要双环境完整验收，补 Paper 服务端运行目录并完成 Paper 启动 / 手测
2. 如果当前阶段接受 CatServer 实服手测结果，则开始下一阶段规划或整理交付说明
