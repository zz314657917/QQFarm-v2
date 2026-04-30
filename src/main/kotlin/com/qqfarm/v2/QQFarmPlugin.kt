package com.qqfarm.v2

import com.qqfarm.v2.application.FarmApplicationService
import com.qqfarm.v2.bukkit.gui.FarmGuiService
import com.qqfarm.v2.bukkit.gui.FarmInventoryListener
import com.qqfarm.v2.bukkit.player.FarmPlayerLifecycleListener
import com.qqfarm.v2.config.CropCatalogLoader
import com.qqfarm.v2.config.MessageBundle
import com.qqfarm.v2.config.PluginConfigLoader
import com.qqfarm.v2.domain.FarmEngine
import com.qqfarm.v2.infrastructure.hook.CompositeEconomyGateway
import com.qqfarm.v2.infrastructure.hook.NoopGoldGateway
import com.qqfarm.v2.infrastructure.hook.NoopPointsGateway
import com.qqfarm.v2.infrastructure.hook.PlayerPointsGateway
import com.qqfarm.v2.infrastructure.hook.QQFarmPlaceholderExpansion
import com.qqfarm.v2.infrastructure.hook.VaultGoldGateway
import com.qqfarm.v2.infrastructure.storage.GsonStateCodec
import com.qqfarm.v2.infrastructure.storage.RepositoryFactory
import org.bukkit.Bukkit
import org.bukkit.configuration.file.YamlConfiguration
import taboolib.common.platform.Plugin
import taboolib.platform.BukkitPlugin
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

object QQFarmPlugin : Plugin() {

    val guiService = FarmGuiService()
    private val guiListener = FarmInventoryListener(guiService)
    private val lifecycleListener = FarmPlayerLifecycleListener()
    private var refreshTaskId: Int = -1
    private var rankingRefreshTaskId: Int = -1
    private var placeholderExpansion: QQFarmPlaceholderExpansion? = null
    private var playerStateHandle: cc.mcstory.lmcore.api.PlayerStateHandle<com.qqfarm.v2.domain.PlayerFarmState>? = null
    private var activeMysqlProfile: String? = null

    override fun onEnable() {
        runCatching { reloadRuntime() }
            .onFailure { throwable ->
                BukkitPlugin.getInstance().logger.severe("QQFarm v2 启动失败: ${throwable.message}")
                throwable.printStackTrace()
                Bukkit.getPluginManager().disablePlugin(BukkitPlugin.getInstance())
                return
            }
        Bukkit.getPluginManager().registerEvents(guiListener, BukkitPlugin.getInstance())
        Bukkit.getPluginManager().registerEvents(lifecycleListener, BukkitPlugin.getInstance())
    }

    override fun onDisable() {
        if (refreshTaskId >= 0) {
            Bukkit.getScheduler().cancelTask(refreshTaskId)
        }
        if (rankingRefreshTaskId >= 0) {
            Bukkit.getScheduler().cancelTask(rankingRefreshTaskId)
        }
        runCatching { placeholderExpansion?.unregister() }
        QQFarmRuntime.reset()
    }

    fun reloadRuntime() {
        if (refreshTaskId >= 0) {
            Bukkit.getScheduler().cancelTask(refreshTaskId)
            refreshTaskId = -1
        }
        if (rankingRefreshTaskId >= 0) {
            Bukkit.getScheduler().cancelTask(rankingRefreshTaskId)
            rankingRefreshTaskId = -1
        }
        runCatching { placeholderExpansion?.unregister() }
        QQFarmRuntime.reset()

        ensureDefaults()

        val dataFolder = BukkitPlugin.getInstance().dataFolder
        val config = PluginConfigLoader.load(dataFolder.resolve("config.yml"), dataFolder.resolve("gui"))
        verifyReloadSafeStorageSettings(config)
        val crops = CropCatalogLoader.load(dataFolder.resolve("crops.yml"))
        val messages = MessageBundle.load(dataFolder.resolve("messages.yml"))
        val runtimeRepository = RepositoryFactory.create(
            owner = BukkitPlugin.getInstance(),
            dataFolder = dataFolder,
            config = config,
            codec = GsonStateCodec(),
            existingPlayerStateHandle = playerStateHandle
        )
        playerStateHandle = runtimeRepository.playerStateHandle
        activeMysqlProfile = if (config.storage.type.equals("mysql", ignoreCase = true)) {
            config.storage.mysql.lmCoreProfile.trim().ifEmpty { "QQFarm" }
        } else {
            null
        }
        val economy = CompositeEconomyGateway(
            goldGateway = runCatching { VaultGoldGateway() }.getOrElse { NoopGoldGateway },
            pointsGateway = runCatching { PlayerPointsGateway() }.getOrElse { NoopPointsGateway }
        )
        val service = FarmApplicationService(
            repository = runtimeRepository.repository,
            engine = FarmEngine(config.rules),
            economyGateway = economy,
            cropDefinitions = crops,
            fertilizerGoldCost = config.fertilizerGoldCost,
            fertilizerPointCost = config.fertilizerPointCost,
            friendConfig = config.friend,
            stealConfig = config.steal,
            taskConfig = config.tasks,
            recentEventLimit = config.breeder.events.maxRecent,
            playerStateHandle = runtimeRepository.playerStateHandle
        )

        QQFarmRuntime.install(
            config = config,
            messages = messages,
            repository = runtimeRepository.repository,
            service = service,
            economy = economy
        )

        Bukkit.getOnlinePlayers().forEach { player ->
            service.preloadPlayer(player.uniqueId.toString(), player.name)
        }

        refreshTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(
            BukkitPlugin.getInstance(),
            {
                val now = System.currentTimeMillis()
                Bukkit.getOnlinePlayers().forEach { player ->
                    service.refreshPlayer(player.uniqueId.toString(), player.name, now)
                }
                guiService.refreshOpenMenus()
            },
            config.growthRefreshTicks,
            config.growthRefreshTicks
        )

        rankingRefreshTaskId = Bukkit.getScheduler().runTaskTimerAsynchronously(
            BukkitPlugin.getInstance(),
            Runnable { service.refreshRankingSnapshots() },
            20L,
            config.growthRefreshTicks.coerceAtLeast(20L)
        ).taskId

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            placeholderExpansion = QQFarmPlaceholderExpansion().also { it.register() }
        }
        guiService.refreshOpenMenus()
    }

    private fun verifyReloadSafeStorageSettings(config: com.qqfarm.v2.config.PluginConfig) {
        val requestedMysql = config.storage.type.equals("mysql", ignoreCase = true)
        if (playerStateHandle == null) {
            return
        }
        require(requestedMysql) {
            "已启用 LmCore-v2 玩家态同步，运行时切换 storage.type 需要重启服务器。"
        }
        val nextProfile = config.storage.mysql.lmCoreProfile.trim().ifEmpty { "QQFarm" }
        require(activeMysqlProfile == null || activeMysqlProfile == nextProfile) {
            "运行时切换 storage.mysql.lmcore-profile 需要重启服务器。"
        }
    }

    private fun ensureDefaults() {
        syncYamlDefaults("config.yml")
        syncYamlDefaults("crops.yml")
        syncYamlDefaults("messages.yml")
        syncYamlDefaults("breeder.yml")
        syncYamlDefaults("friend.yml")
        syncYamlDefaults("steal.yml")
        syncYamlDefaults("tasks.yml")
        syncYamlDefaults("gui/main.yml")
        syncYamlDefaults("gui/shop.yml")
        syncYamlDefaults("gui/warehouse.yml")
        syncYamlDefaults("gui/seed-bag.yml")
        syncYamlDefaults("gui/breeder.yml")
        syncYamlDefaults("gui/friend-list.yml")
        syncYamlDefaults("gui/friend-requests.yml")
        syncYamlDefaults("gui/farm-events.yml")
        syncYamlDefaults("gui/task.yml")
        syncYamlDefaults("gui/rank.yml")
    }

    private fun syncYamlDefaults(path: String) {
        val target = BukkitPlugin.getInstance().dataFolder.resolve(path)
        target.parentFile?.mkdirs()
        if (!target.exists()) {
            BukkitPlugin.getInstance().saveResource(path, false)
            return
        }
        BukkitPlugin.getInstance().getResource(path)?.use { stream ->
            InputStreamReader(stream, StandardCharsets.UTF_8).use { reader ->
                val current = YamlConfiguration.loadConfiguration(target)
                val defaults = YamlConfiguration.loadConfiguration(reader)
                current.setDefaults(defaults)
                current.options().copyDefaults(true)
                current.save(target)
            }
        }
    }
}
