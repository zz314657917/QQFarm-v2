package com.qqfarm.v2.storage

import com.qqfarm.v2.domain.BreederEffectKind
import com.qqfarm.v2.infrastructure.storage.GsonStateCodec
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GsonStateCodecTest {

    @Test
    fun `decode keeps compatibility with legacy breeder and steal fields`() {
        val payload = """
            {
              "uuid": "player-1",
              "name": "Alex",
              "level": 1,
              "exp": 0,
              "warehouseCapacity": 200,
              "fertilizerUntil": 0,
              "seedBag": {},
              "warehouse": {},
              "stats": {
                "totalPlantings": 0,
                "totalHarvests": 0,
                "totalSoldCount": 0,
                "totalSpentGold": 0,
                "totalEarnedGold": 0
              },
              "lands": [
                {
                  "unlocked": true,
                  "crop": {
                    "cropId": "wheat",
                    "plantedAt": 1,
                    "readyAt": 2,
                    "witherAt": 3,
                    "growthBonusPercent": 0,
                    "stolenAmount": 0
                  }
                },
                { "unlocked": true }
              ],
              "breederState": {
                "slots": [
                  {
                    "item": null,
                    "effects": {
                      "GUARD": 5,
                      "YIELD": 2
                    },
                    "placedAt": 100
                  }
                ]
              },
              "friendState": {
                "friends": ["player-2"],
                "incomingRequests": [],
                "outgoingRequests": []
              },
              "stealState": {
                "dailyCount": 4,
                "lastResetAt": 500,
                "ownerCooldowns": {
                  "player-2": 700
                },
                "stolenLands": ["player-2:0"]
              },
              "farmEvents": []
            }
        """.trimIndent()

        val state = GsonStateCodec().decode(payload)

        assertEquals(2, state.breederState.slots[0].effects.size)
        assertEquals(BreederEffectKind.GUARD, state.breederState.slots[0].effects[0].kind)
        assertEquals(5, state.breederState.slots[0].effects[0].level)
        assertEquals(4, state.stealState.dailyStealCount)
        assertEquals(setOf("player-2:0"), state.stealState.stolenLandKeys)
        assertEquals(0L, state.taskState.lastResetAt)
        assertEquals(emptyMap<String, Nothing>(), state.taskState.progresses)
    }
}
