package com.qqfarm.v2.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.writeText

class CropCatalogLoaderTest {

    @field:TempDir
    lateinit var tempDir: Path

    @Test
    fun `loader localizes legacy english crop names`() {
        val file = tempDir.resolve("crops.yml")
        file.writeText(
            """
            wheat:
              display-name: "Wheat"
              required-level: 1
            carrot:
              display-name: "Carrot"
              required-level: 2
            """.trimIndent()
        )

        val crops = CropCatalogLoader.load(file.toFile())

        assertEquals("小麦", crops.getValue("wheat").displayName)
        assertEquals("胡萝卜", crops.getValue("carrot").displayName)
        assertEquals(2, crops.getValue("carrot").requiredLevel)
    }
}
