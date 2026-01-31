package com.hfgqzl.jrmfsyxjdk.entry

import androidx.annotation.Keep

@Keep
data class StatusItem(
    val id: Int,
    val iconRes: Int,
    var isSelect: Boolean
)