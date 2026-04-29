package com.qqfarm.v2.bukkit.command

import com.qqfarm.v2.QQFarmRuntime
import com.qqfarm.v2.QQFarmPlugin
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import taboolib.common.platform.command.CommandBody
import taboolib.common.platform.command.CommandHeader
import taboolib.common.platform.command.PermissionDefault
import taboolib.common.platform.command.mainCommand
import taboolib.common.platform.command.subCommand

@CommandHeader(
    name = "farm",
    aliases = ["qqf"],
    description = "QQ农场 v2 命令",
    permission = "farm.use",
    permissionDefault = PermissionDefault.TRUE
)
object FarmCommands {

    private val gui by lazy { QQFarmPlugin.guiService }
    private val suggestedFertilizerMinutes = listOf("5", "30", "60", "120")

    private fun sendHelp(sender: CommandSender) {
        QQFarmRuntime.messages.sendList(sender, "help.lines")
    }

    private fun resolveTargetPlayer(name: String): OfflinePlayer? {
        val online = Bukkit.getPlayerExact(name)
        if (online != null) {
            return online
        }
        return Bukkit.getOfflinePlayers().firstOrNull { it.name?.equals(name, ignoreCase = true) == true }
    }

    private fun sendFailure(sender: CommandSender, throwable: Throwable) {
        val key = throwable.message ?: "error.operation-failed"
        when {
            QQFarmRuntime.messages.contains(key) -> QQFarmRuntime.messages.send(sender, key)
            QQFarmRuntime.messages.contains("error.$key") -> QQFarmRuntime.messages.send(sender, "error.$key")
            else -> QQFarmRuntime.messages.send(sender, "operation-failed")
        }
    }

    private fun adjustFertilizer(
        sender: CommandSender,
        targetName: String,
        rawMinutes: String,
        action: String
    ) {
        val target = resolveTargetPlayer(targetName)
        if (target == null || target.name.isNullOrBlank()) {
            QQFarmRuntime.messages.send(sender, "target-player-not-found", mapOf("player" to targetName))
            return
        }
        val minutes = rawMinutes.toLongOrNull()
        val invalid = minutes == null || when (action) {
            "set" -> minutes < 0L
            else -> minutes <= 0L
        }
        if (invalid) {
            QQFarmRuntime.messages.send(sender, "invalid-amount")
            return
        }
        val validMinutes = minutes ?: return
        runCatching {
            val now = System.currentTimeMillis()
            QQFarmRuntime.service.preloadPlayer(target.uniqueId.toString(), target.name!!)
            val updated = when (action) {
                "give" -> QQFarmRuntime.service.giveFertilizerMinutes(target.uniqueId.toString(), validMinutes, now)
                "take" -> QQFarmRuntime.service.takeFertilizerMinutes(target.uniqueId.toString(), validMinutes, now)
                "set" -> QQFarmRuntime.service.setFertilizerMinutes(target.uniqueId.toString(), validMinutes, now)
                else -> error("operation-failed")
            }
            val remaining = QQFarmRuntime.service.remainingFertilizerMinutes(updated, now)
            QQFarmRuntime.messages.send(
                sender,
                "fertilizer-admin-$action",
                mapOf(
                    "player" to target.name!!,
                    "minutes" to validMinutes.toString(),
                    "remaining" to remaining.toString()
                )
            )
            target.player?.let { online ->
                QQFarmRuntime.messages.send(
                    online,
                    "fertilizer-admin-notify",
                    mapOf("remaining" to remaining.toString())
                )
            }
            gui.refresh(target.player ?: return@runCatching)
        }.onFailure { sendFailure(sender, it) }
    }

    @CommandBody
    val main = mainCommand {
        execute<CommandSender> { sender, _, _ ->
            if (sender !is Player) {
                QQFarmRuntime.messages.send(sender, "player-only")
                return@execute
            }
            gui.openMain(sender)
        }
        literal("help") {
            execute<CommandSender> { sender, _, _ ->
                sendHelp(sender)
            }
        }
        literal("?") {
            execute<CommandSender> { sender, _, _ ->
                sendHelp(sender)
            }
        }
        literal("shop") {
            execute<CommandSender> { sender, _, _ ->
                if (sender !is Player) {
                    QQFarmRuntime.messages.send(sender, "player-only")
                    return@execute
                }
                gui.openShop(sender)
            }
        }
        literal("warehouse") {
            execute<CommandSender> { sender, _, _ ->
                if (sender !is Player) {
                    QQFarmRuntime.messages.send(sender, "player-only")
                    return@execute
                }
                gui.openWarehouse(sender)
            }
        }
        literal("stats") {
            execute<CommandSender> { sender, _, _ ->
                if (sender !is Player) {
                    QQFarmRuntime.messages.send(sender, "player-only")
                    return@execute
                }
                gui.sendStats(sender)
            }
        }
        literal("reload", permission = "farm.admin.reload") {
            execute<CommandSender> { sender, _, _ ->
                runCatching { QQFarmPlugin.reloadRuntime() }
                    .onSuccess { QQFarmRuntime.messages.send(sender, "reloaded") }
                    .onFailure { sendFailure(sender, it) }
            }
        }
        literal("fertilizer", permission = "farm.admin.fertilizer") {
            literal("give") {
                dynamic("player") {
                    suggestion<CommandSender> { _, _ ->
                        Bukkit.getOnlinePlayers().map { it.name }
                    }
                    dynamic("minutes") {
                        suggestion<CommandSender> { _, _ ->
                            suggestedFertilizerMinutes
                        }
                        execute<CommandSender> { sender, context, _ ->
                            adjustFertilizer(sender, context["player"], context["minutes"], "give")
                        }
                    }
                }
            }
            literal("take") {
                dynamic("player") {
                    suggestion<CommandSender> { _, _ ->
                        Bukkit.getOnlinePlayers().map { it.name }
                    }
                    dynamic("minutes") {
                        suggestion<CommandSender> { _, _ ->
                            suggestedFertilizerMinutes
                        }
                        execute<CommandSender> { sender, context, _ ->
                            adjustFertilizer(sender, context["player"], context["minutes"], "take")
                        }
                    }
                }
            }
            literal("set") {
                dynamic("player") {
                    suggestion<CommandSender> { _, _ ->
                        Bukkit.getOnlinePlayers().map { it.name }
                    }
                    dynamic("minutes") {
                        suggestion<CommandSender> { _, _ ->
                            suggestedFertilizerMinutes + "0"
                        }
                        execute<CommandSender> { sender, context, _ ->
                            adjustFertilizer(sender, context["player"], context["minutes"], "set")
                        }
                    }
                }
            }
        }
    }

    @CommandBody
    val friend = subCommand {
        execute<CommandSender> { sender, _, _ ->
            if (sender !is Player) {
                QQFarmRuntime.messages.send(sender, "player-only")
                return@execute
            }
            gui.openFriendList(sender)
        }
        literal("add") {
            dynamic("player") {
                suggestion<CommandSender> { _, _ ->
                    Bukkit.getOnlinePlayers().map { it.name }
                }
                execute<CommandSender> { sender, context, _ ->
                    if (sender !is Player) {
                        QQFarmRuntime.messages.send(sender, "player-only")
                        return@execute
                    }
                    val targetName = context["player"]
                    val target = resolveTargetPlayer(targetName)
                    if (target == null || target.name.isNullOrBlank()) {
                        QQFarmRuntime.messages.send(sender, "target-player-not-found", mapOf("player" to targetName))
                        return@execute
                    }
                    runCatching {
                        QQFarmRuntime.service.sendFriendRequest(
                            fromUuid = sender.uniqueId.toString(),
                            fromName = sender.name,
                            targetUuid = target.uniqueId.toString(),
                            targetName = target.name!!,
                            now = System.currentTimeMillis()
                        )
                        QQFarmRuntime.messages.send(sender, "friend-request-sent", mapOf("player" to target.name!!))
                    }.onFailure { sendFailure(sender, it) }
                }
            }
        }
        literal("accept") {
            dynamic("player") {
                suggestion<CommandSender> { sender, _ ->
                    if (sender !is Player) {
                        return@suggestion emptyList<String>()
                    }
                    QQFarmRuntime.service.loadSocialState(sender.uniqueId.toString(), sender.name, System.currentTimeMillis())
                        .friendState.incomingRequests
                        .map { request ->
                            runCatching { Bukkit.getOfflinePlayer(java.util.UUID.fromString(request.fromUuid)).name ?: request.fromUuid }
                                .getOrElse { request.fromUuid }
                        }
                }
                execute<CommandSender> { sender, context, _ ->
                    if (sender !is Player) {
                        QQFarmRuntime.messages.send(sender, "player-only")
                        return@execute
                    }
                    val targetName = context["player"]
                    val target = resolveTargetPlayer(targetName)
                    if (target == null || target.name.isNullOrBlank()) {
                        QQFarmRuntime.messages.send(sender, "target-player-not-found", mapOf("player" to targetName))
                        return@execute
                    }
                    runCatching {
                        QQFarmRuntime.service.acceptFriendRequest(
                            ownerUuid = sender.uniqueId.toString(),
                            requesterUuid = target.uniqueId.toString(),
                            now = System.currentTimeMillis()
                        )
                        QQFarmRuntime.messages.send(sender, "friend-request-accepted", mapOf("player" to target.name!!))
                    }.onFailure { sendFailure(sender, it) }
                }
            }
        }
        literal("visit") {
            dynamic("player") {
                suggestion<CommandSender> { sender, _ ->
                    if (sender !is Player) {
                        return@suggestion emptyList<String>()
                    }
                    QQFarmRuntime.service.loadSocialState(sender.uniqueId.toString(), sender.name, System.currentTimeMillis())
                        .friendState.friends
                        .map { friendId ->
                            runCatching { Bukkit.getOfflinePlayer(java.util.UUID.fromString(friendId)).name ?: friendId }.getOrElse { friendId }
                        }
                }
                execute<CommandSender> { sender, context, _ ->
                    if (sender !is Player) {
                        QQFarmRuntime.messages.send(sender, "player-only")
                        return@execute
                    }
                    val targetName = context["player"]
                    val target = resolveTargetPlayer(targetName)
                    if (target == null || target.name.isNullOrBlank()) {
                        QQFarmRuntime.messages.send(sender, "target-player-not-found", mapOf("player" to targetName))
                        return@execute
                    }
                    runCatching {
                        gui.openMain(sender, target.uniqueId.toString(), target.name!!, target.isOnline)
                    }.onFailure { sendFailure(sender, it) }
                }
            }
        }
        literal("events") {
            execute<CommandSender> { sender, _, _ ->
                if (sender !is Player) {
                    QQFarmRuntime.messages.send(sender, "player-only")
                    return@execute
                }
                gui.openFarmEvents(sender)
            }
        }
    }

    @CommandBody
    val vip = subCommand {
        execute<CommandSender> { sender, _, _ ->
            QQFarmRuntime.messages.send(sender, "feature-deferred")
        }
    }

    @CommandBody
    val rank = subCommand {
        execute<CommandSender> { sender, _, _ ->
            if (sender !is Player) {
                QQFarmRuntime.messages.send(sender, "player-only")
                return@execute
            }
            gui.openRankMenu(sender)
        }
    }

    @CommandBody
    val task = subCommand {
        execute<CommandSender> { sender, _, _ ->
            if (sender !is Player) {
                QQFarmRuntime.messages.send(sender, "player-only")
                return@execute
            }
            gui.openTaskMenu(sender)
        }
    }

    @CommandBody
    val pet = subCommand {
        execute<CommandSender> { sender, _, _ ->
            QQFarmRuntime.messages.send(sender, "feature-deferred")
        }
    }

    @CommandBody
    val breeder = subCommand {
        execute<CommandSender> { sender, _, _ ->
            QQFarmRuntime.messages.send(sender, "feature-deferred")
        }
    }
}
