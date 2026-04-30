package com.qqfarm.v2.application

import cc.mcstory.lmcore.api.PlayerStateHandle
import cc.mcstory.lmcore.api.PlayerStateLoadState
import cc.mcstory.lmcore.api.PlayerStateSaveResult
import com.qqfarm.v2.application.port.FarmEconomyGateway
import com.qqfarm.v2.application.port.FarmRepository
import com.qqfarm.v2.config.FriendConfig
import com.qqfarm.v2.config.StealConfig
import com.qqfarm.v2.config.TaskConfig
import com.qqfarm.v2.domain.CropDefinition
import com.qqfarm.v2.domain.DailyTaskDefinition
import com.qqfarm.v2.domain.DailyTaskProgress
import com.qqfarm.v2.domain.DailyTaskType
import com.qqfarm.v2.domain.FarmEngine
import com.qqfarm.v2.domain.FarmEvent
import com.qqfarm.v2.domain.FarmEventType
import com.qqfarm.v2.domain.FriendRequestState
import com.qqfarm.v2.domain.PlayerFarmState
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

enum class FertilizerMode {
    BASIC,
    INSTANT
}

data class HarvestAllResult(
    val state: PlayerFarmState,
    val harvestedLands: Int,
    val totalYield: Int
)

class FarmApplicationService(
    private val repository: FarmRepository,
    private val engine: FarmEngine,
    private val economyGateway: FarmEconomyGateway,
    private val cropDefinitions: Map<String, CropDefinition>,
    private val fertilizerGoldCost: Long = 50L,
    private val fertilizerPointCost: Int = 1,
    private val friendConfig: FriendConfig = FriendConfig(),
    private val stealConfig: StealConfig = StealConfig(),
    private val taskConfig: TaskConfig = TaskConfig(),
    private val recentEventLimit: Int = 50,
    private val playerStateHandle: PlayerStateHandle<PlayerFarmState>? = null,
    private val playerStateFlushTimeoutMillis: Long = 3000L,
    private val rankingCacheMillis: Long = 60_000L
) : AutoCloseable {

    private val loadedStates = ConcurrentHashMap<String, PlayerFarmState>()
    private val pendingStateLoads = ConcurrentHashMap<String, CompletableFuture<PlayerStateLoadState>>()
    private val rankingCache = ConcurrentHashMap<RankingCategory, CachedRanking>()
    private val knownPlayersByName = ConcurrentHashMap<String, KnownPlayer>()

    fun allCropDefinitions(): List<CropDefinition> {
        return cropDefinitions.values.sortedBy { it.id }
    }

    fun loadOrCreate(uuid: String, name: String): PlayerFarmState {
        if (playerStateHandle != null) {
            return loadOrCreateWithPlayerState(uuid, name)
        }
        val current = loadedStates[uuid] ?: repository.load(uuid)
        if (current != null) {
            return if (current.name == name) {
                cacheState(current)
            } else {
                persistState(current.copy(name = name))
            }
        }
        return persistState(engine.createNewPlayer(uuid, name))
    }

    fun loadSocialState(uuid: String, name: String, now: Long): PlayerFarmState {
        return normalizeSocialState(loadOrCreate(uuid, name), now)
    }

    fun recentEvents(uuid: String, name: String, now: Long): List<FarmEvent> {
        return loadSocialState(uuid, name, now).farmEvents
    }

    fun getDailyTaskBoard(uuid: String, name: String, now: Long): DailyTaskBoard {
        val state = normalizeAndPersistTaskState(loadOrCreate(uuid, name), now)
        val tasks = configuredDailyTasks().map { task ->
            val progress = state.taskState.progresses[task.id] ?: DailyTaskProgress()
            DailyTaskEntry(
                definition = task,
                current = progress.current.coerceAtMost(task.target),
                claimed = progress.claimed
            )
        }
        return DailyTaskBoard(
            tasks = tasks,
            completedCount = tasks.count { it.completed },
            claimedCount = tasks.count { it.claimed }
        )
    }

    fun claimDailyTaskReward(uuid: String, name: String, taskId: String, now: Long): PlayerFarmState {
        val task = configuredDailyTasks().firstOrNull { it.id == taskId } ?: error("task-not-found")
        val state = normalizeAndPersistTaskState(loadOrCreate(uuid, name), now)
        val progress = state.taskState.progresses[task.id] ?: DailyTaskProgress()
        require(progress.current >= task.target) { "task-not-ready" }
        require(progress.claimed.not()) { "task-already-claimed" }
        if (task.reward.gold > 0L) {
            require(economyGateway.isGoldEnabled()) { "gold-disabled" }
            require(economyGateway.depositGold(uuid, task.reward.gold)) { "gold-deposit-failed" }
        }
        var updated = state
        if (task.reward.exp > 0) {
            updated = engine.grantExperience(updated, task.reward.exp)
        }
        task.reward.seeds.forEach { (cropId, amount) ->
            if (amount > 0) {
                updated = updated.withSeed(cropId, amount)
            }
        }
        val nextProgresses = updated.taskState.progresses.toMutableMap()
        nextProgresses[task.id] = progress.copy(claimed = true)
        return persistState(updated.copy(taskState = updated.taskState.copy(progresses = nextProgresses)))
    }

    fun getRanking(category: RankingCategory, limit: Int = 10): List<RankingEntry> {
        if (limit <= 0) {
            return emptyList()
        }
        val entries = rankingSnapshot(category, System.currentTimeMillis(), allowRefresh = true)
        return entries.take(limit)
    }

    fun getRankingPage(category: RankingCategory, page: Int, pageSize: Int, selfUuid: String? = null): RankingPage {
        val safePageSize = pageSize.coerceAtLeast(1)
        val entries = rankingSnapshot(category, System.currentTimeMillis(), allowRefresh = false)
        val maxPage = ((entries.size - 1).coerceAtLeast(0)) / safePageSize
        val safePage = page.coerceIn(0, maxPage)
        val fromIndex = safePage * safePageSize
        return RankingPage(
            entries = entries.drop(fromIndex).take(safePageSize),
            selfRank = selfUuid?.let { uuid -> entries.firstOrNull { it.uuid == uuid } },
            page = safePage,
            maxPage = maxPage,
            totalEntries = entries.size
        )
    }

    fun refreshRankingSnapshots() {
        val now = System.currentTimeMillis()
        flushHandleSnapshotsForRanking()
        val states = runCatching { repository.loadAll() }
            .getOrElse { throwable ->
                logPlayerStateWarning("ranking-all", throwable.message ?: "ranking-refresh-failed")
                return
        }
        states.forEach(::indexKnownPlayer)
        RankingCategory.values().forEach { category ->
            rankingCache[category] = CachedRanking(
                entries = buildRankingEntries(states, category),
                expiresAt = now + rankingCacheMillis.coerceAtLeast(1L)
            )
        }
    }

    fun refreshRankingSnapshot(category: RankingCategory) {
        rankingSnapshot(category, System.currentTimeMillis(), allowRefresh = true, forceRefresh = true)
    }

    fun refreshKnownPlayerIndex() {
        loadedStates.values.forEach(::indexKnownPlayer)
        val states = runCatching { repository.loadAll() }
            .getOrElse { throwable ->
                logPlayerStateWarning("known-player-index", throwable.message ?: "known-player-index-refresh-failed")
                return
        }
        states.forEach(::indexKnownPlayer)
    }

    fun findKnownPlayerByName(name: String): KnownPlayer? {
        val key = normalizePlayerName(name)
        if (key.isEmpty()) {
            return null
        }
        knownPlayersByName[key]?.let { return it }
        loadedStates.values.forEach(::indexKnownPlayer)
        return knownPlayersByName[key]
    }

    private fun rankingSnapshot(
        category: RankingCategory,
        now: Long,
        allowRefresh: Boolean,
        forceRefresh: Boolean = false
    ): List<RankingEntry> {
        val cached = rankingCache[category]
        if (!forceRefresh && cached != null && (cached.expiresAt > now || !allowRefresh)) {
            return cached.entries
        }
        if (!allowRefresh) {
            return emptyList()
        }
        flushHandleSnapshotsForRanking()
        val states = runCatching { repository.loadAll() }
            .getOrElse { throwable ->
                logPlayerStateWarning("ranking-${category.name.lowercase()}", throwable.message ?: "ranking-refresh-failed")
                return cached?.entries ?: throw throwable
            }
        states.forEach(::indexKnownPlayer)
        val entries = buildRankingEntries(states, category)
        rankingCache[category] = CachedRanking(entries, now + rankingCacheMillis.coerceAtLeast(1L))
        return entries
    }

    fun sendFriendRequest(
        fromUuid: String,
        fromName: String,
        targetUuid: String,
        targetName: String,
        now: Long
    ): PlayerFarmState {
        require(fromUuid != targetUuid) { "friend-self-not-allowed" }
        val requester = normalizeSocialState(loadOrCreate(fromUuid, fromName), now)
        val target = normalizeSocialState(loadOrCreate(targetUuid, targetName), now)
        require(target.friendState.friends.contains(fromUuid).not()) { "friend-already-added" }
        require(requester.friendState.friends.contains(targetUuid).not()) { "friend-already-added" }
        require(requester.friendState.outgoingRequests.none { it.toUuid == targetUuid }) { "friend-request-exists" }
        require(target.friendState.incomingRequests.none { it.fromUuid == fromUuid }) { "friend-request-exists" }

        val request = FriendRequestState(fromUuid = fromUuid, toUuid = targetUuid, createdAt = now)
        val requesterUpdated = persistState(
            requester.copy(
                friendState = requester.friendState.copy(
                    outgoingRequests = requester.friendState.outgoingRequests + request
                )
            )
        )
        persistState(
            target.copy(
                friendState = target.friendState.copy(
                    incomingRequests = target.friendState.incomingRequests + request
                ),
                farmEvents = appendEvent(
                    target,
                    FarmEvent(
                        type = FarmEventType.FRIEND_REQUEST_RECEIVED,
                        actorUuid = fromUuid,
                        ownerUuid = targetUuid,
                        createdAt = now,
                        targetUuid = targetUuid
                    )
                )
            )
        )
        releaseBorrowedPlayer(fromUuid, targetUuid)
        return requesterUpdated
    }

    fun acceptFriendRequest(
        ownerUuid: String,
        requesterUuid: String,
        now: Long
    ): PlayerFarmState {
        require(ownerUuid != requesterUuid) { "friend-self-not-allowed" }
        val owner = normalizeSocialState(requirePlayer(ownerUuid), now)
        val requester = normalizeSocialState(requirePlayer(requesterUuid), now)
        require(owner.friendState.incomingRequests.any { it.fromUuid == requesterUuid }) { "friend-request-not-found" }
        require(owner.friendState.friends.size < friendConfig.maxFriends) { "friend-limit-reached" }
        require(requester.friendState.friends.size < friendConfig.maxFriends) { "friend-limit-reached" }

        val ownerUpdated = persistState(
            owner.copy(
                friendState = owner.friendState.copy(
                    friends = owner.friendState.friends + requesterUuid,
                    incomingRequests = owner.friendState.incomingRequests.filterNot { it.fromUuid == requesterUuid },
                    outgoingRequests = owner.friendState.outgoingRequests.filterNot { it.toUuid == requesterUuid }
                ),
                farmEvents = appendEvent(
                    owner,
                    FarmEvent(
                        type = FarmEventType.FRIEND_REQUEST_ACCEPTED,
                        actorUuid = requesterUuid,
                        ownerUuid = ownerUuid,
                        createdAt = now,
                        targetUuid = requesterUuid
                    )
                )
            )
        )
        persistState(
            requester.copy(
                friendState = requester.friendState.copy(
                    friends = requester.friendState.friends + ownerUuid,
                    incomingRequests = requester.friendState.incomingRequests.filterNot { it.fromUuid == ownerUuid },
                    outgoingRequests = requester.friendState.outgoingRequests.filterNot { it.toUuid == ownerUuid }
                ),
                farmEvents = appendEvent(
                    requester,
                    FarmEvent(
                        type = FarmEventType.FRIEND_REQUEST_ACCEPTED,
                        actorUuid = ownerUuid,
                        ownerUuid = requesterUuid,
                        createdAt = now,
                        targetUuid = ownerUuid
                    )
                )
            )
        )
        releaseBorrowedPlayer(ownerUuid, requesterUuid)
        return ownerUpdated
    }

    fun stealCrop(
        visitorUuid: String,
        ownerUuid: String,
        landIndex: Int,
        now: Long
    ): PlayerFarmState {
        require(visitorUuid != ownerUuid) { "friend-self-not-allowed" }
        val visitor = normalizeSocialState(requirePlayer(visitorUuid), now)
        val owner = normalizeSocialState(requirePlayer(ownerUuid), now)
        require(visitor.friendState.friends.contains(ownerUuid) && owner.friendState.friends.contains(visitorUuid)) {
            "friend-visit-not-allowed"
        }

        val normalizedVisitorSteal = normalizeStealState(visitor, now)
        require(normalizedVisitorSteal.stealState.dailyStealCount < stealConfig.dailyLimit) { "steal-daily-limit" }
        require((normalizedVisitorSteal.stealState.ownerCooldowns[ownerUuid] ?: 0L) <= now) { "steal-owner-cooldown" }
        val landKey = "$ownerUuid:$landIndex"
        require(landKey !in normalizedVisitorSteal.stealState.stolenLandKeys) { "steal-land-already-used" }

        val land = owner.lands.getOrNull(landIndex) ?: error("land-not-found")
        val crop = land.crop ?: error("land-no-crop")
        val definition = requireCrop(crop.cropId)
        require(crop.stageAt(now) == com.qqfarm.v2.domain.CropStage.MATURE) { "crop-not-ready" }

        val amount = calculateStealAmount(definition)
        require(normalizedVisitorSteal.warehouse.values.sum() + amount <= normalizedVisitorSteal.warehouseCapacity) {
            "warehouse-full"
        }

        val visitorWarehouse = normalizedVisitorSteal.warehouse.toMutableMap()
        visitorWarehouse[definition.id] = (visitorWarehouse[definition.id] ?: 0) + amount
        val visitorUpdated = persistState(
            applyTaskProgress(
                normalizedVisitorSteal.copy(
                warehouse = visitorWarehouse,
                stealState = normalizedVisitorSteal.stealState.copy(
                    dailyStealCount = normalizedVisitorSteal.stealState.dailyStealCount + 1,
                    lastResetAt = now,
                    ownerCooldowns = normalizedVisitorSteal.stealState.ownerCooldowns + (ownerUuid to (now + stealConfig.ownerCooldownSeconds * 1000L)),
                    stolenLandKeys = normalizedVisitorSteal.stealState.stolenLandKeys + landKey
                )
                ),
                now,
                DailyTaskType.STEAL,
                1
            )
        )

        val ownerLands = owner.lands.toMutableList()
        ownerLands[landIndex] = land.copy(crop = null)
        persistState(
            owner.copy(
                lands = ownerLands,
                farmEvents = appendEvent(
                    owner,
                    FarmEvent(
                        type = FarmEventType.STEAL_SUCCESS,
                        actorUuid = visitorUuid,
                        ownerUuid = ownerUuid,
                        createdAt = now,
                        targetUuid = ownerUuid,
                        landIndex = landIndex,
                        cropId = definition.id,
                        amount = amount
                    )
                )
            )
        )
        releaseBorrowedPlayer(visitorUuid, ownerUuid)
        return visitorUpdated
    }

    fun loadVisitTarget(
        visitorUuid: String,
        visitorName: String,
        ownerUuid: String,
        ownerName: String,
        ownerOnline: Boolean,
        now: Long
    ): PlayerFarmState {
        require(visitorUuid != ownerUuid) { "friend-self-not-allowed" }
        val visitor = normalizeSocialState(loadOrCreate(visitorUuid, visitorName), now)
        val owner = normalizeSocialState(loadOrCreate(ownerUuid, ownerName), now)
        require(visitor.friendState.friends.contains(ownerUuid) && owner.friendState.friends.contains(visitorUuid)) {
            "friend-visit-not-allowed"
        }
        require(friendConfig.allowOfflineVisit || ownerOnline) { "friend-offline-visit-disabled" }
        return owner
    }

    fun tryBuySeeds(uuid: String, cropId: String, amount: Int, currency: CurrencyType): ServiceResult<PlayerFarmState> {
        return runCatching { buySeeds(uuid, cropId, amount, currency) }
            .fold(
                onSuccess = { ServiceResult(success = true, state = it) },
                onFailure = { ServiceResult(success = false, reason = it.message) }
            )
    }

    fun buySeeds(uuid: String, cropId: String, amount: Int, currency: CurrencyType): PlayerFarmState {
        require(amount > 0) { "invalid-amount" }
        val definition = requireCrop(cropId)
        val state = requirePlayer(uuid)
        require(state.level >= definition.requiredLevel) { "error.level-insufficient-buy" }

        val updated = when (currency) {
            CurrencyType.GOLD -> {
                require(economyGateway.isGoldEnabled()) { "gold-disabled" }
                val totalCost = definition.seedGoldPrice * amount
                require(economyGateway.withdrawGold(uuid, totalCost)) { "gold-insufficient" }
                state.withSeed(cropId, amount).copy(
                    stats = state.stats.copy(totalSpentGold = state.stats.totalSpentGold + totalCost)
                )
            }

            CurrencyType.POINTS -> {
                require(economyGateway.isPointsEnabled()) { "points-disabled" }
                val totalCost = definition.seedPointPrice * amount
                require(economyGateway.withdrawPoints(uuid, totalCost)) { "points-insufficient" }
                state.withSeed(cropId, amount)
            }
        }

        return persistState(updated)
    }

    fun buyFertilizer(uuid: String, currency: CurrencyType, amount: Int, now: Long): PlayerFarmState {
        require(amount > 0) { "invalid-amount" }
        val state = requirePlayer(uuid)
        when (currency) {
            CurrencyType.GOLD -> {
                require(economyGateway.isGoldEnabled()) { "gold-disabled" }
                require(economyGateway.withdrawGold(uuid, fertilizerGoldCost * amount)) { "gold-insufficient" }
            }

            CurrencyType.POINTS -> {
                require(economyGateway.isPointsEnabled()) { "points-disabled" }
                require(economyGateway.withdrawPoints(uuid, fertilizerPointCost * amount)) { "points-insufficient" }
            }
        }
        return persistState(engine.buyFertilizer(state, amount, now))
    }

    fun giveFertilizerMinutes(uuid: String, minutes: Long, now: Long): PlayerFarmState {
        val state = requirePlayer(uuid)
        return persistState(engine.giveFertilizerMinutes(state, minutes, now))
    }

    fun takeFertilizerMinutes(uuid: String, minutes: Long, now: Long): PlayerFarmState {
        val state = requirePlayer(uuid)
        return persistState(engine.takeFertilizerMinutes(state, minutes, now))
    }

    fun setFertilizerMinutes(uuid: String, minutes: Long, now: Long): PlayerFarmState {
        val state = requirePlayer(uuid)
        return persistState(engine.setFertilizerMinutes(state, minutes, now))
    }

    fun useFertilizer(uuid: String, landIndex: Int, mode: FertilizerMode, now: Long): PlayerFarmState {
        val state = requirePlayer(uuid)
        return persistState(engine.useFertilizer(state, landIndex, now, mode == FertilizerMode.INSTANT))
    }

    fun plantCrop(uuid: String, landIndex: Int, cropId: String, now: Long): PlayerFarmState {
        val state = normalizeTaskState(requirePlayer(uuid), now)
        val definition = requireCrop(cropId)
        require(state.level >= definition.requiredLevel) { "error.level-insufficient-plant" }
        return persistState(applyTaskProgress(engine.plant(state, landIndex, definition, now), now, DailyTaskType.PLANT, 1))
    }

    fun harvestCrop(uuid: String, landIndex: Int, now: Long): PlayerFarmState {
        val state = normalizeTaskState(requirePlayer(uuid), now)
        val cropId = state.lands.getOrNull(landIndex)?.crop?.cropId ?: error("crop-not-found")
        return persistState(applyTaskProgress(engine.harvest(state, landIndex, requireCrop(cropId), now).state, now, DailyTaskType.HARVEST, 1))
    }

    fun harvestAllMature(uuid: String, now: Long): HarvestAllResult {
        var state = normalizeTaskState(requirePlayer(uuid), now)
        var harvestedLands = 0
        var totalYield = 0

        for (landIndex in state.lands.indices) {
            val crop = state.lands[landIndex].crop ?: continue
            if (crop.stageAt(now) != com.qqfarm.v2.domain.CropStage.MATURE) {
                continue
            }
            val result = engine.harvest(state, landIndex, requireCrop(crop.cropId), now)
            state = result.state
            harvestedLands++
            totalYield += result.amount
        }

        require(harvestedLands > 0) { "no-mature-crops" }
        state = applyTaskProgress(state, now, DailyTaskType.HARVEST, harvestedLands)
        return HarvestAllResult(
            state = persistState(state),
            harvestedLands = harvestedLands,
            totalYield = totalYield
        )
    }

    fun clearCrop(uuid: String, landIndex: Int): PlayerFarmState {
        val state = requirePlayer(uuid)
        val nextLands = state.lands.toMutableList()
        val current = nextLands.getOrNull(landIndex) ?: error("land-not-found")
        nextLands[landIndex] = current.copy(crop = null)
        val updated = state.copy(lands = nextLands)
        return persistState(updated)
    }

    fun plantFirstAvailable(uuid: String, cropId: String, amount: Int, now: Long): Pair<PlayerFarmState, Int> {
        require(amount > 0) { "invalid-amount" }
        var state = normalizeTaskState(requirePlayer(uuid), now)
        val definition = requireCrop(cropId)
        require(state.level >= definition.requiredLevel) { "error.level-insufficient-plant" }
        var planted = 0
        repeat(amount) {
            val index = state.lands.indexOfFirst { it.unlocked && it.crop == null }
            if (index < 0) {
                return@repeat
            }
            if ((state.seedBag[cropId] ?: 0) <= 0) {
                return@repeat
            }
            state = engine.plant(state, index, definition, now)
            planted++
        }
        state = applyTaskProgress(state, now, DailyTaskType.PLANT, planted)
        return persistState(state) to planted
    }

    fun sellCrop(uuid: String, cropId: String, amount: Int, now: Long = System.currentTimeMillis()): PlayerFarmState {
        require(amount > 0) { "invalid-amount" }
        require(economyGateway.isGoldEnabled()) { "gold-disabled" }
        val definition = requireCrop(cropId)
        val state = normalizeTaskState(requirePlayer(uuid), now)
        val current = state.warehouse[cropId] ?: 0
        require(current >= amount) { "warehouse-insufficient" }

        val revenue = definition.sellGold * amount
        require(economyGateway.depositGold(uuid, revenue)) { "gold-deposit-failed" }

        val nextWarehouse = state.warehouse.toMutableMap()
        if (current == amount) {
            nextWarehouse.remove(cropId)
        } else {
            nextWarehouse[cropId] = current - amount
        }
        val updated = state.copy(
            warehouse = nextWarehouse,
            stats = state.stats.copy(
                totalSoldCount = state.stats.totalSoldCount + amount,
                totalEarnedGold = state.stats.totalEarnedGold + revenue
            )
        )
        return persistState(applyTaskProgress(updated, now, DailyTaskType.SELL, amount))
    }

    fun unlockNextLand(uuid: String, currency: CurrencyType): PlayerFarmState {
        val state = requirePlayer(uuid)
        val cost = engine.nextUnlockCost(state)
        when (currency) {
            CurrencyType.GOLD -> {
                require(economyGateway.isGoldEnabled()) { "gold-disabled" }
                require(economyGateway.withdrawGold(uuid, cost.gold)) { "gold-insufficient" }
            }

            CurrencyType.POINTS -> {
                require(economyGateway.isPointsEnabled()) { "points-disabled" }
                require(economyGateway.withdrawPoints(uuid, cost.points)) { "points-insufficient" }
            }
        }
        return persistState(engine.unlockNextLand(state))
    }

    fun getPlayerState(uuid: String): PlayerFarmState? {
        loadedStates[uuid]?.let { return it }
        if (playerStateHandle != null) {
            val playerId = parsePlayerId(uuid)
            if (playerStateHandle.loadState(playerId) != PlayerStateLoadState.READY) {
                return null
            }
            return playerStateHandle.snapshot(playerId)?.also { loadedStates[uuid] = it }
        }
        return repository.load(uuid)?.also { loadedStates[uuid] = it }
    }

    fun preloadPlayer(uuid: String, name: String) {
        if (playerStateHandle == null) {
            loadOrCreate(uuid, name)
            return
        }
        val cached = loadedStates[uuid]
        if (cached != null) {
            if (cached.name != name) {
                persistState(cached.copy(name = name))
            }
            return
        }
        val playerId = parsePlayerId(uuid)
        when (playerStateHandle.loadState(playerId)) {
            PlayerStateLoadState.READY -> {
                val snapshot = playerStateHandle.snapshot(playerId)
                if (snapshot != null) {
                    if (snapshot.name == name) {
                        cacheState(snapshot)
                    } else {
                        persistState(snapshot.copy(name = name))
                    }
                } else {
                    persistState(engine.createNewPlayer(uuid, name))
                }
            }
            PlayerStateLoadState.NOT_REQUESTED,
            PlayerStateLoadState.STALE -> requestPlayerStateLoad(uuid)
            PlayerStateLoadState.LOADING,
            PlayerStateLoadState.FAILED -> Unit
        }
    }

    fun unloadPlayer(uuid: String) {
        if (playerStateHandle == null) {
            val state = loadedStates.remove(uuid) ?: return
            repository.save(state)
            return
        }
        releasePlayerState(uuid, flushFirst = true)
    }

    fun refreshPlayer(uuid: String, name: String, now: Long): PlayerFarmState {
        val state = loadOrCreate(uuid, name)
        val refreshed = engine.refreshGrowth(normalizeTaskState(state, now), cropDefinitions, now)
        return if (refreshed != state) {
            persistState(refreshed)
        } else {
            refreshed
        }
    }

    fun expRequiredForNextLevel(state: PlayerFarmState): Int {
        return engine.requiredExpForNextLevel(state.level)
    }

    fun expProgressPercent(state: PlayerFarmState): Int {
        return engine.expProgressPercent(state)
    }

    fun remainingFertilizerMinutes(state: PlayerFarmState, now: Long): Long {
        return engine.remainingFertilizerMillis(state, now) / 60_000L
    }

    override fun close() {
        flushLoadedStates()
        if (playerStateHandle != null) {
            loadedStates.keys.toList().forEach { uuid ->
                releasePlayerState(uuid, flushFirst = true)
            }
            pendingStateLoads.clear()
        }
        loadedStates.clear()
        rankingCache.clear()
        knownPlayersByName.clear()
    }

    private fun requirePlayer(uuid: String): PlayerFarmState {
        loadedStates[uuid]?.let { return it }
        if (playerStateHandle != null) {
            return requireReadyPlayerState(uuid, null, false)
        }
        return repository.load(uuid)?.also { loadedStates[uuid] = it } ?: error("player-not-found")
    }

    private fun requireCrop(cropId: String): CropDefinition {
        return cropDefinitions[cropId] ?: error("crop-not-found")
    }

    private fun cacheState(state: PlayerFarmState): PlayerFarmState {
        loadedStates[state.uuid] = state
        indexKnownPlayer(state)
        return state
    }

    private fun persistState(state: PlayerFarmState): PlayerFarmState {
        loadedStates[state.uuid] = state
        indexKnownPlayer(state)
        expireRankingCache()
        if (playerStateHandle != null) {
            val playerId = parsePlayerId(state.uuid)
            playerStateHandle.setSnapshot(playerId, state)
            logAsyncSave(state.uuid, playerStateHandle.save(playerId))
            return state
        }
        repository.save(state)
        return state
    }

    private fun normalizeSocialState(state: PlayerFarmState, now: Long): PlayerFarmState {
        val cutoff = expiredRequestCutoff(now)
        val normalizedFriendState = state.friendState.copy(
            incomingRequests = state.friendState.incomingRequests.filter { it.createdAt >= cutoff },
            outgoingRequests = state.friendState.outgoingRequests.filter { it.createdAt >= cutoff }
        )
        val normalizedStealState = normalizeStealState(state.copy(friendState = normalizedFriendState), now).stealState
        val normalized = if (normalizedFriendState == state.friendState && normalizedStealState == state.stealState) {
            state
        } else {
            state.copy(friendState = normalizedFriendState, stealState = normalizedStealState)
        }
        return if (normalized != state) persistState(normalized) else normalized
    }

    private fun normalizeAndPersistTaskState(state: PlayerFarmState, now: Long): PlayerFarmState {
        val normalized = normalizeTaskState(state, now)
        return if (normalized != state) persistState(normalized) else normalized
    }

    private fun normalizeTaskState(state: PlayerFarmState, now: Long): PlayerFarmState {
        if (configuredDailyTasks().isEmpty()) {
            return if (state.taskState == com.qqfarm.v2.domain.TaskState()) state else state.copy(taskState = com.qqfarm.v2.domain.TaskState())
        }
        if (state.taskState.lastResetAt == 0L) {
            return state.copy(taskState = state.taskState.copy(lastResetAt = now))
        }
        if (isSameTaskDay(state.taskState.lastResetAt, now)) {
            return state
        }
        return state.copy(taskState = com.qqfarm.v2.domain.TaskState(lastResetAt = now))
    }

    private fun applyTaskProgress(state: PlayerFarmState, now: Long, type: DailyTaskType, amount: Int): PlayerFarmState {
        val normalized = normalizeTaskState(state, now)
        if (amount <= 0 || configuredDailyTasks().isEmpty()) {
            return normalized
        }
        val nextProgresses = normalized.taskState.progresses.toMutableMap()
        configuredDailyTasks()
            .filter { task -> task.type == type }
            .forEach { task ->
                val current = nextProgresses[task.id] ?: DailyTaskProgress()
                nextProgresses[task.id] = current.copy(current = (current.current + amount).coerceAtMost(task.target))
            }
        return normalized.copy(taskState = normalized.taskState.copy(lastResetAt = now, progresses = nextProgresses))
    }

    private fun normalizeStealState(state: PlayerFarmState, now: Long): PlayerFarmState {
        if (state.stealState.lastResetAt == 0L) {
            return state
        }
        if (isSameLocalDay(state.stealState.lastResetAt, now)) {
            return state
        }
        return state.copy(
            stealState = state.stealState.copy(
                dailyStealCount = 0,
                lastResetAt = now,
                ownerCooldowns = emptyMap(),
                stolenLandKeys = emptySet()
            )
        )
    }

    private fun expiredRequestCutoff(now: Long): Long {
        val expireDays = friendConfig.requestExpireDays
        if (expireDays <= 0) {
            return Long.MIN_VALUE
        }
        return now - expireDays * 24L * 60L * 60L * 1000L
    }

    private fun appendEvent(state: PlayerFarmState, event: FarmEvent): List<FarmEvent> {
        return (listOf(event) + state.farmEvents).sortedByDescending { it.createdAt }.take(recentEventLimit.coerceAtLeast(1))
    }

    private fun calculateStealAmount(definition: CropDefinition): Int {
        val raw = (definition.yieldAmount * stealConfig.maxStealRatio).toInt()
        val upperBound = minOf(stealConfig.singleStealMax, definition.yieldAmount).coerceAtLeast(stealConfig.singleStealMin)
        return raw.coerceIn(stealConfig.singleStealMin, upperBound)
    }

    private fun configuredDailyTasks(): List<DailyTaskDefinition> {
        return if (taskConfig.enabled) taskConfig.dailyTasks else emptyList()
    }

    private fun rankingValue(state: PlayerFarmState, category: RankingCategory): Long {
        return when (category) {
            RankingCategory.LEVEL -> state.level.toLong()
            RankingCategory.GOLD_EARNED -> state.stats.totalEarnedGold
            RankingCategory.HARVEST -> state.stats.totalHarvests.toLong()
        }
    }

    private fun isSameLocalDay(left: Long, right: Long): Boolean {
        val zone = ZoneId.systemDefault()
        val leftDate = Instant.ofEpochMilli(left).atZone(zone).toLocalDate()
        val rightDate = Instant.ofEpochMilli(right).atZone(zone).toLocalDate()
        return leftDate == rightDate
    }

    private fun isSameTaskDay(left: Long, right: Long): Boolean {
        val zone = ZoneId.systemDefault()
        val resetHour = taskConfig.resetHour.toLong().coerceIn(0L, 23L)
        val leftDate = Instant.ofEpochMilli(left).atZone(zone).minusHours(resetHour).toLocalDate()
        val rightDate = Instant.ofEpochMilli(right).atZone(zone).minusHours(resetHour).toLocalDate()
        return leftDate == rightDate
    }

    private fun flushLoadedStates() {
        if (playerStateHandle != null) {
            loadedStates.values.forEach { state ->
                playerStateHandle.setSnapshot(parsePlayerId(state.uuid), state)
            }
            if (!playerStateHandle.flushAll(playerStateFlushTimeoutMillis)) {
                loadedStates.keys.forEach { uuid ->
                    logPlayerStateWarning(uuid, "flush-all-failed")
                }
            }
            return
        }
        loadedStates.values.forEach { state ->
            repository.save(state)
        }
    }

    fun releaseBorrowedPlayer(playerUuid: String, ownerUuid: String) {
        if (playerStateHandle == null || ownerUuid == playerUuid) {
            return
        }
        releasePlayerState(ownerUuid, flushFirst = true)
    }

    private fun loadOrCreateWithPlayerState(uuid: String, name: String): PlayerFarmState {
        loadedStates[uuid]?.let { current ->
            return if (current.name == name) current else persistState(current.copy(name = name))
        }
        return requireReadyPlayerState(uuid, name, true)
    }

    private fun requireReadyPlayerState(uuid: String, name: String?, createIfMissing: Boolean): PlayerFarmState {
        val playerId = parsePlayerId(uuid)
        return when (playerStateHandle!!.loadState(playerId)) {
            PlayerStateLoadState.READY -> {
                val snapshot = playerStateHandle.snapshot(playerId)
                if (snapshot != null) {
                    val normalized = if (name != null && snapshot.name != name) snapshot.copy(name = name) else snapshot
                    if (normalized !== snapshot) {
                        persistState(normalized)
                    } else {
                        cacheState(normalized)
                    }
                } else if (createIfMissing && name != null) {
                    persistState(engine.createNewPlayer(uuid, name))
                } else {
                    error("player-not-found")
                }
            }
            PlayerStateLoadState.FAILED -> error("player-state-unavailable")
            PlayerStateLoadState.LOADING -> error("player-state-loading")
            PlayerStateLoadState.NOT_REQUESTED,
            PlayerStateLoadState.STALE -> {
                requestPlayerStateLoad(uuid)
                error("player-state-loading")
            }
        }
    }

    private fun requestPlayerStateLoad(uuid: String) {
        if (playerStateHandle == null || pendingStateLoads.containsKey(uuid)) {
            return
        }
        val playerId = parsePlayerId(uuid)
        val future = playerStateHandle.ensureLoaded(playerId)
        pendingStateLoads[uuid] = future
        future.whenComplete { _, _ -> pendingStateLoads.remove(uuid) }
    }

    private fun flushHandleSnapshotsForRanking() {
        if (playerStateHandle == null || loadedStates.isEmpty()) {
            return
        }
        loadedStates.values.forEach { state ->
            playerStateHandle.setSnapshot(parsePlayerId(state.uuid), state)
        }
        playerStateHandle.flushAll(playerStateFlushTimeoutMillis)
    }

    private fun releasePlayerState(uuid: String, flushFirst: Boolean) {
        val state = loadedStates.remove(uuid)
        pendingStateLoads.remove(uuid)
        if (playerStateHandle == null) {
            return
        }
        val playerId = parsePlayerId(uuid)
        if (state != null) {
            playerStateHandle.setSnapshot(playerId, state)
        }
        val flushSucceeded = if (!flushFirst) true else playerStateHandle.flush(playerId, playerStateFlushTimeoutMillis)
        if (flushFirst && !flushSucceeded) {
            logPlayerStateWarning(uuid, "flush-failed-before-release")
            return
        }
        if (!playerStateHandle.release(playerId, false, playerStateFlushTimeoutMillis)) {
            logPlayerStateWarning(uuid, "release-failed")
        }
    }

    private fun parsePlayerId(uuid: String): UUID {
        return runCatching { UUID.fromString(uuid) }
            .getOrElse { throw IllegalStateException("invalid-player-uuid") }
    }

    private fun logAsyncSave(uuid: String, future: CompletableFuture<PlayerStateSaveResult>) {
        future.whenComplete { result, throwable ->
            if (throwable != null) {
                loadedStates.remove(uuid)
                expireRankingCache()
                logPlayerStateWarning(uuid, throwable.message ?: "save-exception")
                return@whenComplete
            }
            when (result) {
                PlayerStateSaveResult.SUCCESS,
                PlayerStateSaveResult.NO_CHANGES -> Unit
                else -> {
                    loadedStates.remove(uuid)
                    expireRankingCache()
                    logPlayerStateWarning(uuid, result?.name ?: "save-failed")
                }
            }
        }
    }

    private fun logPlayerStateWarning(uuid: String, reason: String) {
        java.util.logging.Logger.getLogger("QQFarm-v2").warning("player-state issue for $uuid: $reason")
    }

    private fun indexKnownPlayer(state: PlayerFarmState) {
        val key = normalizePlayerName(state.name)
        if (key.isNotEmpty()) {
            knownPlayersByName[key] = KnownPlayer(uuid = state.uuid, name = state.name)
        }
    }

    private fun buildRankingEntries(states: List<PlayerFarmState>, category: RankingCategory): List<RankingEntry> {
        return states
            .sortedWith(
                compareByDescending<PlayerFarmState> { rankingValue(it, category) }
                    .thenBy { it.name.lowercase() }
                    .thenBy { it.uuid }
            )
            .mapIndexed { index, state ->
                RankingEntry(
                    rank = index + 1,
                    uuid = state.uuid,
                    name = state.name,
                    value = rankingValue(state, category)
                )
            }
    }

    private fun expireRankingCache() {
        rankingCache.entries.forEach { (category, cached) ->
            rankingCache[category] = cached.copy(expiresAt = 0L)
        }
    }

    private fun normalizePlayerName(name: String): String {
        return name.trim().lowercase()
    }

    private data class CachedRanking(
        val entries: List<RankingEntry>,
        val expiresAt: Long
    )
}
