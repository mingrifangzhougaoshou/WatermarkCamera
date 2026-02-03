package com.hfgqzl.jrmfsyxjdk.entry

import androidx.annotation.Keep

@Keep
data class WeatherInfo(
    var weather:String,//天气
    var temperature:String,//温度
    var wind:String,//风速（东南风3级）
    var humidity:String,//湿度
    var airValue:String,//空气质量
)
