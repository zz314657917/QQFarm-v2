package com.qqfarm.v2.domain

class FarmEngine(
    private val rules: FarmRules
) {

    fun createNewPlayer(uuid: String, name: String): PlayerFarmState {
        return PlayerFarmState(
            uuid = uuid,
            name = name,
            warehouseCapacity = rules.warehouseBaseCapacity,
            lands = List(rules.maxLands) { index ->
                LandState(unlocked = index < rules.initialUnlockedLands)
            }
        )
    }

    fun plant(state: PlayerFarmState, landIndex: Int, definition: CropDefinition, now: Long): PlayerFarmState {
        require(landIndex in state.lands.indices) { "invalid-land-index" }
        require(state.lands[landIndex].unlocked) { "land-locked" }
        require(state.lands[landIndex].crop == null) { "land-occupied" }
        val currentSeeds = state.seedBag[definition.id] ?: 0
        require(currentSeeds > 0) { "seed-not-owned" }

        val growMillis = definition.growMinutes * 60_000L
        val witherMillis = definition.witherMinutes * 60_000L
        val crop = CropState(
            cropId = definition.id,
            plantedAt = now,
            readyAt = now + growMillis,
            witherAt = now + growMillis + witherMillis
        )

        val nextSeeds = state.seedBag.toMutableMap()
        if (currentSeeds == 1) {
            nextSeeds.remove(definition.id)
        } else {
            nextSeeds[definition.id] = currentSeeds - 1
        }

        val nextLands = state.lands.toMutableList()
        nextLands[landIndex] = nextLands[landIndex].copy(crop = crop)
        return state.copy(
            seedBag = nextSeeds,
            lands = nextLands,
            stats = state.stats.copy(totalPlantings = state.stats.totalPlantings + 1)
        )
    }

    fun buyFertilizer(state: PlayerFarmState, amount: Int, now: Long): PlayerFarmState {
        require(amount > 0) { "invalid-amount" }
        val packageMillis = rules.fertilizerMinutesPerPurchase * 60_000L
        return state.copy(
            fertilizerUntil = maxOf(state.fertilizerUntil, now) + packageMillis * amount
        )
    }

    fun giveFertilizerMinutes(state: PlayerFarmState, minutes: Long, now: Long): PlayerFarmState {
        require(minutes > 0) { "invalid-amount" }
        return state.copy(
            fertilizerUntil = maxOf(state.fertilizerUntil, now) + minutes * 60_000L
        )
    }

    fun takeFertilizerMinutes(state: PlayerFarmState, minutes: Long, now: Long): PlayerFarmState {
        require(minutes > 0) { "invalid-amount" }
        val remaining = remainingFertilizerMillis(state, now) - minutes * 60_000L
        return state.copy(
            fertilizerUntil = if (remaining <= 0L) 0L else now + remaining
        )
    }

    fun setFertilizerMinutes(state: PlayerFarmState, minutes: Long, now: Long): PlayerFarmState {
        require(minutes >= 0) { "invalid-amount" }
        return state.copy(
            fertilizerUntil = if (minutes == 0L) 0L else now + minutes * 60_000L
        )
    }

    fun useFertilizer(state: PlayerFarmState, landIndex: Int, now: Long, instant: Boolean): PlayerFarmState {
        require(landIndex in state.lands.indices) { "invalid-land-index" }
        require(remainingFertilizerMillis(state, now) >= rules.fertilizerMinutesPerPurchase * 60_000L) {
            "fertilizer-insufficient"
        }
        val land = state.lands[landIndex]
        require(land.unlocked) { "land-locked" }
        val crop = land.crop ?: error("land-no-crop")
        require(crop.stageAt(now) != CropStage.MATURE) { "crop-not-ready-fertilizer" }
        require(crop.stageAt(now) != CropStage.WITHERED) { "crop-not-ready-fertilizer" }

        val nextCrop = if (instant) {
            val witherWindow = (crop.witherAt - crop.readyAt).coerceAtLeast(60_000L)
            crop.copy(
                readyAt = now,
                witherAt = now + witherWindow
            )
        } else {
            val remainingGrowth = (crop.readyAt - now).coerceAtLeast(0L)
            val reduction = (remainingGrowth * rules.fertilizerGrowthReductionPercent / 100L).coerceAtLeast(60_000L)
            crop.copy(
                readyAt = (crop.readyAt - reduction).coerceAtLeast(now),
                witherAt = (crop.witherAt - reduction).coerceAtLeast(now + 60_000L)
            )
        }
        val nextLands = state.lands.toMutableList()
        nextLands[landIndex] = land.copy(crop = nextCrop)
        val remaining = (maxOf(state.fertilizerUntil, now) - rules.fertilizerMinutesPerPurchase * 60_000L)
        return state.copy(
            fertilizerUntil = if (remaining <= now) 0L else remaining,
            lands = nextLands
        )
    }

    fun refreshGrowth(state: PlayerFarmState, definitions: Map<String, CropDefinition>, now: Long): PlayerFarmState {
        var refreshed = state
        if (refreshed.fertilizerUntil != 0L && refreshed.fertilizerUntil <= now) {
            refreshed = refreshed.copy(fertilizerUntil = 0L)
        }
        if (definitions.isEmpty() && now < 0) {
            return refreshed
        }
        return refreshed
    }

    fun harvest(state: PlayerFarmState, landIndex: Int, definition: CropDefinition, now: Long): HarvestResult {
        require(landIndex in state.lands.indices) { "invalid-land-index" }
        val land = state.lands[landIndex]
        val crop = land.crop ?: error("land-no-crop")
        require(crop.cropId == definition.id) { "crop-mismatch" }
        require(crop.stageAt(now) == CropStage.MATURE) { "crop-not-ready" }

        val currentAmount = state.warehouse[definition.id] ?: 0
        val nextAmount = currentAmount + definition.yieldAmount
        require(nextWarehouseLoad(state, definition.id, definition.yieldAmount) <= state.warehouseCapacity) {
            "warehouse-full"
        }

        val nextWarehouse = state.warehouse.toMutableMap()
        nextWarehouse[definition.id] = nextAmount
        val nextLands = state.lands.toMutableList()
        nextLands[landIndex] = land.copy(crop = null)
        val progressed = applyHarvestExperience(
            state.copy(
                warehouse = nextWarehouse,
                lands = nextLands,
                stats = state.stats.copy(totalHarvests = state.stats.totalHarvests + 1)
            ),
            definition
        )

        return HarvestResult(
            state = progressed,
            amount = definition.yieldAmount
        )
    }

    fun requiredExpForNextLevel(level: Int): Int {
        return rules.levelExpBase + (level - 1).coerceAtLeast(0) * rules.levelExpStep
    }

    fun expProgressPercent(state: PlayerFarmState): Int {
        val required = requiredExpForNextLevel(state.level).coerceAtLeast(1)
        return ((state.exp.toDouble() / required.toDouble()) * 100.0)
            .toInt()
            .coerceIn(0, 100)
    }

    fun harvestExp(definition: CropDefinition): Int {
        return when (rules.harvestExpFormula.lowercase()) {
            "required-level-times-yield" -> definition.requiredLevel * definition.yieldAmount
            else -> definition.requiredLevel * definition.yieldAmount
        }
    }

    fun grantExperience(state: PlayerFarmState, amount: Int): PlayerFarmState {
        require(amount >= 0) { "invalid-amount" }
        var level = state.level
        var exp = state.exp + amount
        while (exp >= requiredExpForNextLevel(level)) {
            exp -= requiredExpForNextLevel(level)
            level++
        }
        return state.copy(level = level, exp = exp)
    }

    fun remainingFertilizerMillis(state: PlayerFarmState, now: Long): Long {
        return (state.fertilizerUntil - now).coerceAtLeast(0L)
    }

    fun nextUnlockCost(state: PlayerFarmState): UnlockCost {
        val offset = (state.unlockedLandCount() - rules.initialUnlockedLands).coerceAtLeast(0)
        return UnlockCost(
            gold = rules.landUnlockBaseGold + rules.landUnlockGoldStep * offset,
            points = rules.landUnlockBasePoints + rules.landUnlockPointsStep * offset
        )
    }

    fun unlockNextLand(state: PlayerFarmState): PlayerFarmState {
        val nextIndex = state.lands.indexOfFirst { !it.unlocked }
        require(nextIndex >= 0) { "no-locked-land" }
        val nextLands = state.lands.toMutableList()
        nextLands[nextIndex] = nextLands[nextIndex].copy(unlocked = true)
        return state.copy(lands = nextLands)
    }

    private fun nextWarehouseLoad(state: PlayerFarmState, cropId: String, delta: Int): Int {
        return state.warehouse.values.sum() - (state.warehouse[cropId] ?: 0) + ((state.warehouse[cropId] ?: 0) + delta)
    }

    private fun applyHarvestExperience(state: PlayerFarmState, definition: CropDefinition): PlayerFarmState {
        return grantExperience(state, harvestExp(definition))
    }
}
