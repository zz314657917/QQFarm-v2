package com.qqfarm.v2.build

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Paths

class BuildScriptSourceTest {

    @Test
    fun `build does not hardcode local lmcore jar path`() {
        val source = String(Files.readAllBytes(Paths.get("build.gradle.kts")), Charsets.UTF_8)

        assertFalse(source.contains("F:/mcplugins/LmCore-v2"))
    }

    @Test
    fun `build does not hardcode local deployment paths`() {
        val source = String(Files.readAllBytes(Paths.get("build.gradle.kts")), Charsets.UTF_8)

        assertFalse(source.contains("F:/"))
    }
}
