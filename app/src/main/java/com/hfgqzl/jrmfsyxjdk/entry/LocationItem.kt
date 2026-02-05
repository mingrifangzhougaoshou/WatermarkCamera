package com.hfgqzl.jrmfsyxjdk.entry

import androidx.annotation.Keep

@Keep
data class LocationItem(
    val title: String,
    val subTitle: String,
    val province: String = "",
    val city: String = "",
    val district: String = "",
    val address: String = ""
)