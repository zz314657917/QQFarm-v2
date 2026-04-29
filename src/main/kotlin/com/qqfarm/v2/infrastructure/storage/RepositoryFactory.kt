package com.qqfarm.v2.infrastructure.storage

import cc.mcstory.lmcore.api.PlayerStateHandle
import cc.mcstory.lmcore.api.PlayerStateSyncOptions
import cc.mcstory.lmcore.api.PlayerStateSyncService
import cc.mcstory.lmcore.api.DatabaseService
import cc.mcstory.lmcore.api.LmCoreApi
import com.qqfarm.v2.application.port.FarmRepository
import com.qqfarm.v2.config.PluginConfig
import com.qqfarm.v2.domain.PlayerFarmState
import java.io.File
import org.bukkit.plugin.Plugin

object RepositoryFactory {

    data class RuntimeRepository(
        val repository: FarmRepository,
        val playerStateHandle: PlayerStateHandle<PlayerFarmState>? = null
    )

    fun create(
        owner: Plugin,
        dataFolder: File,
        config: PluginConfig,
        codec: StateCodec,
        existingPlayerStateHandle: PlayerStateHandle<PlayerFarmState>? = null
    ): RuntimeRepository {
        return if (config.storage.type.equals("mysql", ignoreCase = true)) {
            createLmCoreMySqlRepository(owner, config, codec, existingPlayerStateHandle)
        } else {
            RuntimeRepository(
                repository = YamlFarmRepository(baseDir = dataFolder.toPath().resolve(config.storage.yamlFolder), codec = codec)
            )
        }
    }

    private fun createLmCoreMySqlRepository(
        owner: Plugin,
        config: PluginConfig,
        codec: StateCodec,
        existingPlayerStateHandle: PlayerStateHandle<PlayerFarmState>?
    ): RuntimeRepository {
        val profileName = config.storage.mysql.lmCoreProfile.trim().ifEmpty { "QQFarm" }
        val database = resolveLmCoreDatabase(profileName)
        val repository = MySqlFarmRepository(connectionFactory = { database.getConnection() }, codec = codec)
        val playerStateHandle = existingPlayerStateHandle ?: resolvePlayerStateSyncService().register(
            owner,
            LmCorePlayerFarmStateStore(codec),
            PlayerStateSyncOptions(LmCorePlayerFarmStateStore.STATE_KEY, true, true, 3000L)
        )
        return RuntimeRepository(repository = repository, playerStateHandle = playerStateHandle)
    }

    private fun resolveLmCoreDatabase(profileName: String): DatabaseService {
        val database = runCatching { LmCoreApi.database(profileName) }
            .getOrElse { throwable ->
                throw IllegalStateException(
                    "storage.type=mysql 需要已加载的 LmCore-v2 DatabaseService，当前无法获取 profile=$profileName",
                    throwable
                )
            }
        require(database.isEnabled()) {
            "LmCore-v2 数据库 profile=$profileName 未启用，请检查 LmCore 配置。"
        }
        require(database.isAvailable()) {
            "LmCore-v2 数据库 profile=$profileName 当前不可用: ${database.statusMessage()}"
        }
        require(database.testConnection()) {
            "LmCore-v2 数据库 profile=$profileName 连通性检查失败: ${database.statusMessage()}"
        }
        return database
    }

    private fun resolvePlayerStateSyncService(): PlayerStateSyncService {
        return LmCoreApi.get(PlayerStateSyncService::class.java)
            ?: throw IllegalStateException("storage.type=mysql 需要已加载的 LmCore-v2 PlayerStateSyncService。")
    }
}
