package com.hfgqzl.jrmfsyxjdk.entry

import androidx.annotation.Keep

@Keep
data class WeatherDate(
    val result: Result
)

@Keep
data class Result(
    val daily: Daily
)

@Keep
data class Daily(
    val skycon_08h_20h: List<Skycon08h20h>,
    val skycon_20h_32h: List<Skycon08h20h>,
    val temperature: List<Temperature>,
    val wind: List<Wind>,
    val humidity: List<Humidity>,
    val precipitation: List<Precipitation>,
    val pressure: List<Pressure>?,
    val oxygen: List<Oxygen>?
)

@Keep
data class Precipitation(
    val date: String,
    val probability: String
)

@Keep
data class Humidity(
    val avg: Double,
    val date: String,
    val max: Double,
    val min: Double
)

@Keep
data class Skycon08h20h(
    val date: String,
    val value: String
)

@Keep
data class Temperature(
    val avg: Double,
    val date: String,
    val max: Double,
    val min: Double
)

@Keep
data class Wind(
    val avg: AvgX,
    val date: String,
    val max: MaxX,
    val min: MinX
)

@Keep
data class AvgX(
    val direction: Double,
    val speed: Double
)

@Keep
data class MaxX(
    val direction: Double,
    val speed: Double
)

@Keep
data class MinX(
    val direction: Double,
    val speed: Double
)

@Keep
data class Pressure(
    val avg: Double,
    val date: String,
    val max: Double,
    val min: Double
)

@Keep
data class Oxygen(
    val avg: Double,
    val date: String,
    val max: Double,
    val min: Double
)
