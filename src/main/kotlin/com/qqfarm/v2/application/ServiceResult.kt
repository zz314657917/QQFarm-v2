package com.qqfarm.v2.application

data class ServiceResult<T>(
    val success: Boolean,
    val state: T? = null,
    val reason: String? = null
)
