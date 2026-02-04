package com.hfgqzl.jrmfsyxjdk.entry

import androidx.annotation.Keep
import com.amap.api.location.DPoint

@Keep
data class LatEntry (
    var lat: Double,
    var lng:Double,
    var unit:String
)