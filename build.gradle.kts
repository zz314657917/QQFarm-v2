import io.izzel.taboolib.gradle.Basic
import io.izzel.taboolib.gradle.Bukkit
import org.gradle.api.artifacts.ResolvedArtifact
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.io.File
import java.security.MessageDigest

plugins {
    kotlin("jvm") version "1.8.22"
    id("io.izzel.taboolib") version "2.0.36"
}

group = "com.qqfarm"
version = "2.0.0-SNAPSHOT"

val tabooLibVersion = "6.2.3"
val reflexVersion = "1.1.8"
val asmVersion = "9.6"
val jarRelocatorVersion = "1.7"
val snakeYamlVersion = "2.2"
val typesafeConfigVersion = "1.4.3"
val nightConfigVersion = "3.6.7"
val kotlinRuntimeVersion = "1.8.22"
val coroutineRuntimeVersion = "1.7.3"

val localServerDir = providers.gradleProperty("localServerDir")
    .orElse(providers.environmentVariable("QQFARM_LOCAL_SERVER_DIR"))

val localServerJar = providers.gradleProperty("localServerJar")
    .orElse(providers.environmentVariable("QQFARM_LOCAL_SERVER_JAR"))

val localServerRuntimeDir = providers.gradleProperty("localServerRuntimeDir")
    .orElse(providers.environmentVariable("QQFARM_LOCAL_SERVER_RUNTIME_DIR"))

// Optional real LmCore API jar for local integration checks. Normal test/build uses compile-only stubs.
val lmCoreV2JarPath = providers.gradleProperty("lmCoreV2Jar")
    .orElse(providers.environmentVariable("LMCORE_V2_JAR"))

val taboolibOfflineBundle by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = true
}

repositories {
    mavenLocal()
    mavenCentral()
    maven("https://jitpack.io")
    maven("https://repo.tabooproject.org/repository/releases")
    maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/")
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
    maven("https://repo.codemc.io/repository/maven-releases/")
}

sourceSets {
    named("main") {
        java.setSrcDirs(emptyList<String>())
        resources.setSrcDirs(listOf("src/main/resources"))
    }
    named("test") {
        java.setSrcDirs(emptyList<String>())
        resources.setSrcDirs(listOf("src/test/resources"))
    }
    create("lmcoreApiStubs") {
        java.setSrcDirs(listOf("src/lmcoreApiStubs/java"))
        resources.setSrcDirs(emptyList<String>())
    }
}

val lmCoreApiStubsJar by tasks.registering(Jar::class) {
    archiveClassifier.set("lmcore-api-stubs")
    from(sourceSets.named("lmcoreApiStubs").get().output)
}

dependencies {
    compileOnly(kotlin("stdlib"))
    compileOnly("org.spigotmc:spigot-api:1.12.2-R0.1-SNAPSHOT")
    compileOnly("me.clip:placeholderapi:2.11.5")
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1")
    compileOnly("org.black_ixx:playerpoints:3.2.5")
    lmCoreV2JarPath.orNull
        ?.let(::file)
        ?.takeIf { it.exists() }
        ?.let { compileOnly(files(it)) }
    compileOnly(files(tasks.named("lmCoreApiStubsJar")))

    implementation("com.google.code.gson:gson:2.10.1")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter-api:5.10.2")
    testImplementation("org.junit.jupiter:junit-jupiter-params:5.10.2")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.10.2")
    testImplementation("org.spigotmc:spigot-api:1.12.2-R0.1-SNAPSHOT")
    testImplementation("com.h2database:h2:2.2.224")
    lmCoreV2JarPath.orNull
        ?.let(::file)
        ?.takeIf { it.exists() }
        ?.let { testImplementation(files(it)) }
    testImplementation(files(tasks.named("lmCoreApiStubsJar")))

    taboolibOfflineBundle("io.izzel.taboolib:common:$tabooLibVersion")
    taboolibOfflineBundle("io.izzel.taboolib:common-env:$tabooLibVersion")
    taboolibOfflineBundle("io.izzel.taboolib:common-util:$tabooLibVersion")
    taboolibOfflineBundle("io.izzel.taboolib:common-legacy-api:$tabooLibVersion")
    taboolibOfflineBundle("io.izzel.taboolib:common-platform-api:$tabooLibVersion")
    taboolibOfflineBundle("io.izzel.taboolib:common-reflex:$tabooLibVersion")
    taboolibOfflineBundle("io.izzel.taboolib:basic-configuration:$tabooLibVersion")
    taboolibOfflineBundle("io.izzel.taboolib:basic-submit-chain:$tabooLibVersion")
    taboolibOfflineBundle("io.izzel.taboolib:platform-bukkit:$tabooLibVersion")
    taboolibOfflineBundle("io.izzel.taboolib:platform-bukkit-impl:$tabooLibVersion")
    taboolibOfflineBundle("me.lucko:jar-relocator:$jarRelocatorVersion")
    taboolibOfflineBundle("org.ow2.asm:asm:$asmVersion")
    taboolibOfflineBundle("org.ow2.asm:asm-commons:$asmVersion")
    taboolibOfflineBundle("org.ow2.asm:asm-util:$asmVersion")
    taboolibOfflineBundle("org.tabooproject.reflex:reflex:$reflexVersion")
    taboolibOfflineBundle("org.tabooproject.reflex:analyser:$reflexVersion")
    taboolibOfflineBundle("org.jetbrains.kotlin:kotlin-stdlib:$kotlinRuntimeVersion")
    taboolibOfflineBundle("org.jetbrains.kotlin:kotlin-stdlib-jdk8:$kotlinRuntimeVersion")
    taboolibOfflineBundle("org.jetbrains.kotlinx:kotlinx-coroutines-core:$coroutineRuntimeVersion")
    taboolibOfflineBundle("org.yaml:snakeyaml:$snakeYamlVersion")
    taboolibOfflineBundle("com.typesafe:config:$typesafeConfigVersion")
    taboolibOfflineBundle("com.electronwill.night-config:core:$nightConfigVersion")
    taboolibOfflineBundle("com.electronwill.night-config:toml:$nightConfigVersion")
    taboolibOfflineBundle("com.electronwill.night-config:json:$nightConfigVersion")
    taboolibOfflineBundle("com.electronwill.night-config:hocon:$nightConfigVersion")
}

taboolib {
    env {
        install(Basic, Bukkit)
    }
    version {
        taboolib = tabooLibVersion
        coroutines = coroutineRuntimeVersion
        skipKotlin = false
        skipKotlinRelocate = false
        skipTabooLibRelocate = false
    }
    description {
        name("QQFarm")
        desc("Minecraft 1.12.2 QQFarm TabooLib v2")
        bukkitApi("1.12")
        contributors {
            name("QQFarm Team")
            name("OpenAI Codex")
        }
        dependencies {
            name("LmCore").optional(true)
            name("Vault").optional(true)
            name("PlaceholderAPI").optional(true)
            name("PlayerPoints").optional(true)
        }
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

tasks.withType<Test> {
    useJUnitPlatform()
}

tasks.withType<KotlinCompile> {
    kotlinOptions {
        jvmTarget = "1.8"
        freeCompilerArgs = listOf("-Xjvm-default=all")
    }
}

fun copyArtifactToMavenLayout(root: File, artifact: ResolvedArtifact) {
    val groupPath = artifact.moduleVersion.id.group.replace('.', '/')
    val name = artifact.name
    val version = artifact.moduleVersion.id.version
    val targetDir = root.resolve("$groupPath/$name/$version")
    targetDir.mkdirs()
    val targetJar = targetDir.resolve(artifact.file.name)
    artifact.file.copyTo(targetJar, overwrite = true)
    targetDir.resolve("${artifact.file.name}.sha1").writeText("${sha1(targetJar)}\n")
}

fun sha1(file: File): String {
    val digest = MessageDigest.getInstance("SHA-1")
    file.inputStream().use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) {
                break
            }
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

fun writeWindowsStartScript(target: File, serverJarName: String) {
    target.writeText(
        listOf(
            "@echo off",
            "cd /d \"%~dp0\"",
            "set JAVA_OPTS=-Xms2G -Xmx2G",
            "java %JAVA_OPTS% -jar $serverJarName nogui",
            "pause"
        ).joinToString("\r\n", postfix = "\r\n")
    )
}

val prepareOfflineServerBundle by tasks.registering {
    group = "distribution"
    description = "Prepare an offline deployment bundle with the plugin jar and required libraries/."
    dependsOn("build")
    outputs.upToDateWhen { false }

    val bundleDir = layout.buildDirectory.dir("offline-server-bundle")
    outputs.dir(bundleDir)

    doLast {
        val bundleRoot = bundleDir.get().asFile
        delete(bundleRoot)
        val pluginsDir = bundleRoot.resolve("plugins").apply { mkdirs() }
        val librariesDir = bundleRoot.resolve("libraries").apply { mkdirs() }

        val pluginJar = tasks.named("jar").get().outputs.files.singleFile
        pluginJar.copyTo(pluginsDir.resolve(pluginJar.name), overwrite = true)

        taboolibOfflineBundle.resolvedConfiguration.resolvedArtifacts
            .sortedBy { "${it.moduleVersion.id.group}:${it.name}:${it.moduleVersion.id.version}" }
            .forEach { artifact ->
                copyArtifactToMavenLayout(librariesDir, artifact)
            }
    }
}

val deployToLocalTestServer by tasks.registering {
    group = "deployment"
    description = "Copy the plugin jar and offline libraries/ bundle to the local Paper 1.12.2 test server."
    dependsOn(prepareOfflineServerBundle)
    outputs.upToDateWhen { false }

    doLast {
        val serverRoot = file(
            localServerDir.orNull ?: error("Set -PlocalServerDir or QQFARM_LOCAL_SERVER_DIR before running deployToLocalTestServer.")
        )
        val pluginTargetDir = serverRoot.resolve("plugins").apply { mkdirs() }
        val librariesTargetDir = serverRoot.resolve("libraries").apply { mkdirs() }
        val bundleRoot = layout.buildDirectory.dir("offline-server-bundle").get().asFile

        copy {
            from(bundleRoot.resolve("plugins"))
            into(pluginTargetDir)
        }
        copy {
            from(bundleRoot.resolve("libraries"))
            into(librariesTargetDir)
        }
    }
}

val prepareOfflineServerRuntime by tasks.registering {
    group = "distribution"
    description = "Prepare a self-contained local server runtime with the plugin, libraries/, server jar, and start.bat."
    dependsOn(prepareOfflineServerBundle)
    outputs.upToDateWhen { false }

    doLast {
        val runtimeRoot = file(
            localServerRuntimeDir.orNull
                ?: error("Set -PlocalServerRuntimeDir or QQFARM_LOCAL_SERVER_RUNTIME_DIR before running prepareOfflineServerRuntime.")
        )
        val serverJar = file(
            localServerJar.orNull
                ?: error("Set -PlocalServerJar or QQFARM_LOCAL_SERVER_JAR before running prepareOfflineServerRuntime.")
        )
        val bundleRoot = layout.buildDirectory.dir("offline-server-bundle").get().asFile

        require(serverJar.exists()) {
            "Local server jar not found: ${serverJar.absolutePath}"
        }

        delete(runtimeRoot)
        runtimeRoot.mkdirs()
        runtimeRoot.resolve("plugins").mkdirs()
        runtimeRoot.resolve("libraries").mkdirs()

        copy {
            from(bundleRoot.resolve("plugins"))
            into(runtimeRoot.resolve("plugins"))
        }
        copy {
            from(bundleRoot.resolve("libraries"))
            into(runtimeRoot.resolve("libraries"))
        }

        serverJar.copyTo(runtimeRoot.resolve(serverJar.name), overwrite = true)
        writeWindowsStartScript(runtimeRoot.resolve("start.bat"), serverJar.name)
    }
}
