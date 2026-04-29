package com.qqfarm.v2.domain

data class LandState(
    val unlocked: Boolean,
    val crop: CropState? = null
) {

    fun isEmpty(): Boolean = crop == null
}
