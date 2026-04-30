package com.qqfarm.v2.bukkit.command

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Paths

class FarmCommandsSourceTest {

    @Test
    fun `commands do not enumerate all offline players`() {
        val source = String(
            Files.readAllBytes(Paths.get("src/main/kotlin/com/qqfarm/v2/bukkit/command/FarmCommands.kt")),
            Charsets.UTF_8
        )

        assertFalse(source.contains("getOfflinePlayers("))
    }
}
