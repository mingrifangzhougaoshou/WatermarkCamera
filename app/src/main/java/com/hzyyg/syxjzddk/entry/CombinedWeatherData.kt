package com.hzyyg.syxjzddk.entry

import androidx.annotation.Keep

@Keep
data class CombinedWeatherData(
    val date: String,
    val daytimeWeather: Skycon08h20h,
    val eveningWeather: Skycon08h20h,
    val surfaceTemperature: Temperature,
    val windSpeed: Wind,
    val humidity: Humidity,
    val precipitation: Precipitation,
    val airPressure: Pressure?,
    val oxygenContent: Oxygen?,
    val airQuality: String?
)
