package com.qqfarm.v2.domain

import com.qqfarm.v2.config.BreederEffectConfig
import java.util.regex.Pattern

data class BreederRules(
    val slots: BreederSlotRules = BreederSlotRules(),
    val effects: BreederEffectRules = BreederEffectRules(),
    val events: BreederEventRules = BreederEventRules()
)

data class BreederSlotRules(
    val defaultOpen: Int = 1,
    val maxSlots: Int = 3
)

data class BreederEffectRules(
    val guard: BreederEffectConfig = BreederEffectConfig(),
    val growth: BreederEffectConfig = BreederEffectConfig(),
    val yield: BreederEffectConfig = BreederEffectConfig(),
    val sell: BreederEffectConfig = BreederEffectConfig(),
    val exp: BreederEffectConfig = BreederEffectConfig()
)

data class BreederEventRules(
    val maxRecent: Int = 50
)

class BreederCalculator(
    private val rules: BreederRules
) {

    private val compiledPatterns = mapOf(
        BreederEffectKind.GUARD to compilePatterns(rules.effects.guard.patterns),
        BreederEffectKind.GROWTH to compilePatterns(rules.effects.growth.patterns),
        BreederEffectKind.YIELD to compilePatterns(rules.effects.yield.patterns),
        BreederEffectKind.SELL to compilePatterns(rules.effects.sell.patterns),
        BreederEffectKind.EXP to compilePatterns(rules.effects.exp.patterns)
    )

    fun parseEffects(item: StoredItemSnapshot): List<BreederEffectState> {
        val lines = buildList {
            item.displayName?.takeIf { it.isNotBlank() }?.let(::add)
            addAll(item.lore)
        }
        if (lines.isEmpty()) {
            return emptyList()
        }
        val highestByKind = LinkedHashMap<BreederEffectKind, Int>()
        for ((kind, patterns) in compiledPatterns) {
            var highest = 0
            for (line in lines) {
                for (pattern in patterns) {
                    val matcher = pattern.matcher(line)
                    while (matcher.find()) {
                        val level = matcher.group(1)?.toIntOrNull() ?: continue
                        highest = maxOf(highest, level)
                    }
                }
            }
            if (highest > 0) {
                highestByKind[kind] = highest
            }
        }
        return highestByKind.entries.map { BreederEffectState(it.key, it.value) }
    }

    fun summarize(state: BreederState, maxSlots: Int = rules.slots.maxSlots): BreederSummary {
        val usedSlots = state.slots.count { it.item != null }
        var guardFailRate = 1.0 - (rules.effects.guard.baseChance / 100.0)
        var growth = 0
        var yield = 0
        var sell = 0
        var exp = 0

        for (slot in state.slots) {
            for (effect in slot.effects) {
                when (effect.kind) {
                    BreederEffectKind.GUARD -> {
                        repeat(effect.level.coerceAtLeast(0)) {
                            guardFailRate *= rules.effects.guard.multiplier
                        }
                    }
                    BreederEffectKind.GROWTH -> growth += effect.level * rules.effects.growth.perLevelPercent
                    BreederEffectKind.YIELD -> yield += effect.level * rules.effects.yield.perLevelPercent
                    BreederEffectKind.SELL -> sell += effect.level * rules.effects.sell.perLevelPercent
                    BreederEffectKind.EXP -> exp += effect.level * rules.effects.exp.perLevelPercent
                }
            }
        }

        val guardChance = ((1.0 - guardFailRate) * 100.0).toInt()
            .coerceIn(rules.effects.guard.baseChance, rules.effects.guard.maxTotalPercent)

        return BreederSummary(
            maxSlots = maxSlots,
            usedSlots = usedSlots,
            guardChancePercent = guardChance,
            growthBonusPercent = growth.coerceAtMost(rules.effects.growth.maxTotalPercent),
            yieldBonusPercent = yield.coerceAtMost(rules.effects.yield.maxTotalPercent),
            sellBonusPercent = sell.coerceAtMost(rules.effects.sell.maxTotalPercent),
            expBonusPercent = exp.coerceAtMost(rules.effects.exp.maxTotalPercent)
        )
    }

    private fun compilePatterns(patterns: List<String>): List<Pattern> {
        return patterns.filter { it.isNotBlank() }.map { Pattern.compile(it, Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE) }
    }
}
