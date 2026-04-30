package com.qqfarm.v2

import com.qqfarm.v2.application.FarmApplicationService
import com.qqfarm.v2.application.port.FarmRepository
import com.qqfarm.v2.config.MessageBundle
import com.qqfarm.v2.config.PluginConfig
import com.qqfarm.v2.infrastructure.hook.CompositeEconomyGateway

object QQFarmRuntime {

    private var configRef: PluginConfig? = null
    private var messagesRef: MessageBundle? = null
    private var repositoryRef: FarmRepository? = null
    private var serviceRef: FarmApplicationService? = null
    private var economyRef: CompositeEconomyGateway? = null

    val config: PluginConfig
        get() = configRef ?: error("runtime-not-installed")
    val messages: MessageBundle
        get() = messagesRef ?: error("runtime-not-installed")
    val repository: FarmRepository
        get() = repositoryRef ?: error("runtime-not-installed")
    val service: FarmApplicationService
        get() = serviceRef ?: error("runtime-not-installed")
    val economy: CompositeEconomyGateway
        get() = economyRef ?: error("runtime-not-installed")

    fun isInstalled(): Boolean {
        return configRef != null && messagesRef != null && repositoryRef != null && serviceRef != null && economyRef != null
    }

    fun install(
        config: PluginConfig,
        messages: MessageBundle,
        repository: FarmRepository,
        service: FarmApplicationService,
        economy: CompositeEconomyGateway
    ) {
        this.configRef = config
        this.messagesRef = messages
        this.repositoryRef = repository
        this.serviceRef = service
        this.economyRef = economy
    }

    fun reset() {
        serviceRef?.close()
        repositoryRef?.close()
        serviceRef = null
        repositoryRef = null
        economyRef = null
        messagesRef = null
        configRef = null
    }
}
