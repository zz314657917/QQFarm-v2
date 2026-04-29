package com.qqfarm.v2.infrastructure.storage

import com.qqfarm.v2.application.port.FarmRepository
import com.qqfarm.v2.domain.PlayerFarmState
import org.bukkit.configuration.file.YamlConfiguration
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.inputStream
import kotlin.io.path.nameWithoutExtension

class YamlFarmRepository(
    private val baseDir: Path,
    private val codec: StateCodec
) : FarmRepository {

    init {
        Files.createDirectories(baseDir)
    }

    override fun load(uuid: String): PlayerFarmState? {
        val file = resolveFile(uuid)
        if (!file.exists()) {
            return null
        }
        val yaml = file.inputStream().use { YamlConfiguration.loadConfiguration(it.reader(Charsets.UTF_8)) }
        val payload = yaml.getString("data") ?: return null
        return codec.decode(payload)
    }

    override fun loadAll(): List<PlayerFarmState> {
        if (!baseDir.toFile().exists()) {
            return emptyList()
        }
        val states = ArrayList<PlayerFarmState>()
        Files.newDirectoryStream(baseDir, "*.yml").use { paths ->
            for (path in paths) {
                load(path.nameWithoutExtension)?.let(states::add)
            }
        }
        return states
    }

    override fun save(state: PlayerFarmState) {
        Files.createDirectories(baseDir)
        val yaml = YamlConfiguration()
        yaml.set("version", 2)
        yaml.set("playerName", state.name)
        yaml.set("data", codec.encode(state))
        yaml.save(resolveFile(state.uuid).toFile())
    }

    override fun delete(uuid: String) {
        Files.deleteIfExists(resolveFile(uuid))
    }

    private fun resolveFile(uuid: String): Path {
        return baseDir.resolve("$uuid.yml")
    }
}
