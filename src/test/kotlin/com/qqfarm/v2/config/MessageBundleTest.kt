package com.qqfarm.v2.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.writeText

class MessageBundleTest {

    @field:TempDir
    lateinit var tempDir: Path

    @Test
    fun `bundle resolves grouped keys and legacy english text`() {
        val file = tempDir.resolve("messages.yml")
        file.writeText(
            """
            gui:
              title:
                main: "&6QQ农场 v2"
            player-only: "&cThis command is only available to players."
            """.trimIndent()
        )

        val bundle = MessageBundle.load(file.toFile())

        assertEquals("§6QQ农场 v2", bundle.get("gui.title.main"))
        assertEquals("§c该命令只能由玩家执行。", bundle.get("player-only"))
    }
}
