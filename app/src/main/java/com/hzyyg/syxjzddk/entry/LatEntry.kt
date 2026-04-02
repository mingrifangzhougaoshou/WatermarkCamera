package com.hzyyg.syxjzddk.entry

import androidx.annotation.Keep

@Keep
data class LatEntry (
    var lat: Double,
    var lng:Double,
    var unit:String
)