package com.hfgqzl.jrmfsyxjdk.entry

import androidx.annotation.Keep

@Keep
data class ElevtionBean(
    val city: String,
    val longitude: Double,
    val latitude: Double,
    val elevation: Float
)