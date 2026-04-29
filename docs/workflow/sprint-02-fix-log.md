---
sprint: 2
status: resolved
last_verified: 2026-04-22
---

# Sprint 02 Fix Log

## Fix 1
- 失败项：BlackBox 自动化第一次运行时，`/farm friend` / `/farm friend visit` 直接抛内部异常。
- 根因：test-cell 历史夹具仍使用旧存档结构，`breederState.slots[*].effects` 是对象，`stealState` 仍是 `dailyCount` / `stolenLands`，当前 `GsonStateCodec` 直接按新模型解码导致失败。
- 修复点：
  - 在 `GsonStateCodec` 里加入旧 JSON 到新模型的兼容归一化。
  - 新增 `GsonStateCodecTest` 覆盖旧字段解码。
- 待回归点：test-cell 历史玩家存档加载、好友菜单与访问态命令。

## Fix 2
- 失败项：兼容层本地单测通过，但 test-cell 运行时仍抛 `NoSuchMethodError: JsonParser.parseString(...)`。
- 根因：CatServer 1.12.2 运行时可见的 Gson 版本较旧，不支持 `JsonParser.parseString` 静态方法。
- 修复点：
  - 改为旧版 Gson 也支持的 `JsonParser().parse(payload)` 调用。
  - 保留同一条兼容性单测，验证 decode 行为不变。
- 待回归点：BlackBox 真机环境下的 `friend visit -> steal -> owner event` 全链路。
