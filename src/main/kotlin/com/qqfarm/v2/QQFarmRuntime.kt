package com.qqfarm.v2

import com.qqfarm.v2.application.FarmApplicationService
import com.qqfarm.v2.application.port.FarmRepository
import com.qqfarm.v2.config.MessageBundle
import com.qqfarm.v2.config.PluginConfig
import com.qqfarm.v2.infrastructure.hook.CompositeEconomyGateway

object QQFarmRuntime {

    lateinit var config: PluginConfig
        private set
    lateinit var messages: MessageBundle
        private set
    lateinit var repository: FarmRepository
        private set
    lateinit var service: FarmApplicationService
        private set
    lateinit var economy: CompositeEconomyGateway
        private set

    fun install(
        config: PluginConfig,
        messages: MessageBundle,
        repository: FarmRepository,
        service: FarmApplicationService,
        economy: CompositeEconomyGateway
    ) {
        this.config = config
        this.messages = messages
        this.repository = repository
        this.service = service
        this.economy = economy
    }

    fun reset() {
        if (::service.isInitialized) {
            service.close()
        }
        if (::repository.isInitialized) {
            repository.close()
        }
    }
}
