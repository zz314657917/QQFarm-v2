# QQFarm-v2

`QQFarm-v2` 是从旧 `QQFarm` 仓库拆出的独立新仓库，专门承载 `TabooLib + Kotlin + Gradle` 的 v2 重写线。

插件身份仍保持：
- 插件名：`QQFarm`
- 主命令：`/farm`
- 运行目标：Bukkit / Paper 1.12.2

当前这是第一阶段 breaking rewrite：
- 不承诺兼容旧配置、旧数据和旧 GUI YAML
- 只先交付“种植经济环”
- friend、vip、task、rank、pet、breeder 延后到后续 sprint

## 当前已实现

- TabooLib v2 插件入口与 Gradle Kotlin DSL 构建
- 领域规则与测试：土地、播种、成长阶段、施肥、收获、仓库、地块解锁
- 等级 / 经验：收获经验、固定递增升级门槛、收获连升级、作物等级限制
- 持久化：YAML 与 MySQL 两种仓储实现
- 应用层：买种、播种、收获、卖出、施肥、解锁、成长刷新入口
- Hook 边界：Vault、PlayerPoints、PlaceholderAPI
- 基础交互：`/farm`、`/farm shop`、`/farm warehouse`、`/farm stats`、`/farm reload`
- 基础 GUI：主农场、商店、仓库
- 中文消息源：GUI 标题、按钮 lore、统计输出和玩家错误提示统一走 `messages.yml`

## 构建

```powershell
$env:JAVA_HOME='C:/Users/Administrator/.jdks/ms-21.0.10'
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
.\gradlew.bat test
.\gradlew.bat build
.\gradlew.bat prepareOfflineServerBundle
.\gradlew.bat prepareOfflineServerRuntime
```

说明：
- Gradle wrapper：`8.14.3`
- Gradle 运行时：JDK 21
- 目标字节码：Java 8

## 当前资源

当前默认资源位于 `src/main/resources/`：
- `config.yml`
- `crops.yml`
- `messages.yml`

## 当前产物

- `build/libs/QQFarm-2.0.0-SNAPSHOT.jar`

## 离线部署

当前 TabooLib 运行时仍会依赖服务端根目录下的 `libraries/`。如果测试服不能联网，不要只复制插件 jar。

可用命令：

```powershell
$env:JAVA_HOME='C:/Users/Administrator/.jdks/ms-21.0.10'
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
.\gradlew.bat prepareOfflineServerBundle
.\gradlew.bat prepareOfflineServerRuntime
```

产物会生成到：
- `build/offline-server-bundle/plugins/`
- `build/offline-server-bundle/libraries/`
- `F:/mcplugins/CatServer-1.12.2/build/server-qqfarm-v2/`

如果要直接部署到本机测试服，可执行：

```powershell
$env:JAVA_HOME='C:/Users/Administrator/.jdks/ms-21.0.10'
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
.\gradlew.bat deployToLocalTestServer
```

默认目标目录是 `F:/minecraft/server/paper-1.12.2`，也可以用 `-PlocalServerDir=...` 覆盖。

注意：
- `TabooLib 6.2.3` 本身已经使用新仓库地址，这次超时通常不是 `repo_migration` 没做，而是运行时没有从当前工作目录命中 `libraries/`
- 如果你手工启动服务端，进程工作目录必须就是服务端根目录
- `prepareOfflineServerRuntime` 会额外生成一个可直接启动的本地离线目录，并写入正确的 `start.bat`
- 离线 `libraries/` 目录现在会同时生成 `*.jar` 和对应的 `*.jar.sha1`；没有 `.sha1` 时，`PrimitiveLoader` 会把本地依赖当作未准备好，继续联网下载
- 启动离线目录时请运行 `F:/mcplugins/CatServer-1.12.2/build/server-qqfarm-v2/start.bat`
- `2026-04-21` 已验证：`reflex / analyser / common-env` 超时链路已消除，`QQFarm` 能在 CatServer 1.12.2 正常 `Loading / Enabling`
- `2026-04-21` 已验证：新版本 jar 在 `CatServer` 启动成功，`messages.yml` / `config.yml` 缺失键会在启动或 `/farm reload` 时自动补齐
- 代码和 GUI 结构改动默认需要重启服务端；`/farm reload` 只负责资源默认值合并、运行时重建、PAPI 重绑和已打开 GUI 刷新
- 当前首启仍会从 `repo-central` 拉取 `snakeyaml / typesafe-config / night-config` 这组额外配置库；它们不再阻塞当前启动，但如果要做完全离线服，还需要继续收口这一段解析链

## 仍需手测

1. 启动 `Paper 1.12.2` 和 `CatServer 1.12.2` 测试服并确认插件加载。
2. 执行 `/farm`、`/farm shop`、`/farm warehouse`、`/farm stats`、`/farm reload`。
3. 走通买种、播种、成熟、收获、出售、施肥主循环。
4. 验证升级、经验增长、等级不足购买失败、等级不足播种失败。
5. 验证未安装 Vault、PlayerPoints、PlaceholderAPI 时的降级行为。
6. 验证 `%qqfarm_gold%`、`%qqfarm_level%`、`%qqfarm_exp%`、`%qqfarm_exp_progress%`、`%qqfarm_warehouse_used%` 等核心占位符。
