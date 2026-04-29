package com.qqfarm.v2.infrastructure.storage

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.qqfarm.v2.domain.PlayerFarmState

class GsonStateCodec(
    private val gson: Gson = GsonBuilder().create()
) : StateCodec {

    override fun encode(state: PlayerFarmState): String {
        return gson.toJson(state)
    }

    override fun decode(payload: String): PlayerFarmState {
        val tree = JsonParser().parse(payload)
        if (tree.isJsonObject) {
            normalizeLegacyPayload(tree.asJsonObject)
        }
        return gson.fromJson(tree, PlayerFarmState::class.java)
    }

    private fun normalizeLegacyPayload(root: JsonObject) {
        normalizeLegacyBreederState(root)
        normalizeLegacyStealState(root)
        normalizeTaskState(root)
    }

    private fun normalizeLegacyBreederState(root: JsonObject) {
        val breederState = root.getAsJsonObject("breederState") ?: return
        val slots = breederState.getAsJsonArray("slots") ?: return
        for (slotElement in slots) {
            if (!slotElement.isJsonObject) {
                continue
            }
            val slot = slotElement.asJsonObject
            val effects = slot.get("effects") ?: continue
            if (!effects.isJsonObject) {
                continue
            }
            val normalized = JsonArray()
            for ((kind, value) in effects.asJsonObject.entrySet()) {
                if (!value.isJsonPrimitive || !value.asJsonPrimitive.isNumber) {
                    continue
                }
                normalized.add(JsonObject().apply {
                    addProperty("kind", kind)
                    addProperty("level", value.asInt)
                })
            }
            slot.add("effects", normalized)
        }
    }

    private fun normalizeLegacyStealState(root: JsonObject) {
        val stealState = root.getAsJsonObject("stealState") ?: return
        if (!stealState.has("dailyStealCount") && stealState.has("dailyCount")) {
            stealState.add("dailyStealCount", stealState.get("dailyCount"))
        }
        if (!stealState.has("stolenLandKeys") && stealState.has("stolenLands")) {
            stealState.add("stolenLandKeys", stealState.get("stolenLands"))
        }
    }

    private fun normalizeTaskState(root: JsonObject) {
        if (root.has("taskState") && root.get("taskState").isJsonObject) {
            val taskState = root.getAsJsonObject("taskState")
            if (!taskState.has("lastResetAt")) {
                taskState.addProperty("lastResetAt", 0L)
            }
            if (!taskState.has("progresses")) {
                taskState.add("progresses", JsonObject())
            }
            return
        }
        root.add("taskState", JsonObject().apply {
            addProperty("lastResetAt", 0L)
            add("progresses", JsonObject())
        })
    }
}
