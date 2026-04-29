package com.qqfarm.v2.domain

import com.qqfarm.v2.config.BreederEffectConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BreederRulesTest {

    @Test
    fun `parser extracts multiple effect kinds from one item and keeps highest level per kind`() {
        val rules = BreederRules(
            slots = BreederSlotRules(),
            effects = BreederEffectRules(
                guard = BreederEffectConfig(patterns = listOf("守护(\\d+)"), baseChance = 30, multiplier = 0.7, maxTotalPercent = 95),
                growth = BreederEffectConfig(patterns = listOf("生长(\\d+)"), perLevelPercent = 3, maxTotalPercent = 30),
                yield = BreederEffectConfig(patterns = listOf("丰收(\\d+)", "产量(\\d+)"), perLevelPercent = 5, maxTotalPercent = 50),
                sell = BreederEffectConfig(patterns = listOf("财运(\\d+)"), perLevelPercent = 5, maxTotalPercent = 50),
                exp = BreederEffectConfig(patterns = listOf("历练(\\d+)"), perLevelPercent = 5, maxTotalPercent = 100)
            ),
            events = BreederEventRules()
        )
        val snapshot = StoredItemSnapshot(
            material = "DIAMOND_HOE",
            displayName = "守护5 丰收2",
            lore = listOf("生长3", "丰收4", "历练1")
        )

        val parsed = BreederCalculator(rules).parseEffects(snapshot)

        assertEquals(4, parsed.size)
        assertTrue(parsed.contains(BreederEffectState(BreederEffectKind.GUARD, 5)))
        assertTrue(parsed.contains(BreederEffectState(BreederEffectKind.GROWTH, 3)))
        assertTrue(parsed.contains(BreederEffectState(BreederEffectKind.YIELD, 4)))
        assertTrue(parsed.contains(BreederEffectState(BreederEffectKind.EXP, 1)))
    }

    @Test
    fun `guard chance uses diminishing return model and respects cap`() {
        val rules = BreederRules(
            slots = BreederSlotRules(),
            effects = BreederEffectRules(
                guard = BreederEffectConfig(patterns = listOf("守护(\\d+)"), baseChance = 30, multiplier = 0.7, maxTotalPercent = 95),
                growth = BreederEffectConfig(patterns = emptyList(), perLevelPercent = 3, maxTotalPercent = 30),
                yield = BreederEffectConfig(patterns = emptyList(), perLevelPercent = 5, maxTotalPercent = 50),
                sell = BreederEffectConfig(patterns = emptyList(), perLevelPercent = 5, maxTotalPercent = 50),
                exp = BreederEffectConfig(patterns = emptyList(), perLevelPercent = 5, maxTotalPercent = 100)
            ),
            events = BreederEventRules()
        )
        val breederState = BreederState(
            slots = listOf(
                BreederSlotState(effects = listOf(BreederEffectState(BreederEffectKind.GUARD, 5))),
                BreederSlotState(effects = listOf(BreederEffectState(BreederEffectKind.GUARD, 3))),
                BreederSlotState(effects = listOf(BreederEffectState(BreederEffectKind.GUARD, 2)))
            )
        )

        val summary = BreederCalculator(rules).summarize(breederState)

        assertEquals(95, summary.guardChancePercent)
    }
}
