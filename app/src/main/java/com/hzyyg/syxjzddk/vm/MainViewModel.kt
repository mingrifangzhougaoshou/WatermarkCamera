package com.hzyyg.syxjzddk.vm

import androidx.lifecycle.MutableLiveData
import com.dream.baselib.base.BaseViewModel
import com.dream.baselib.utils.AesUtil
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.LogUtil
import com.hzyyg.syxjzddk.entry.CombinedWeatherData
import com.hzyyg.syxjzddk.entry.Humidity
import com.hzyyg.syxjzddk.entry.Oxygen
import com.hzyyg.syxjzddk.entry.Precipitation
import com.hzyyg.syxjzddk.entry.Pressure
import com.hzyyg.syxjzddk.entry.Skycon08h20h
import com.hzyyg.syxjzddk.entry.Temperature
import com.hzyyg.syxjzddk.entry.WeatherDate
import com.hzyyg.syxjzddk.entry.Wind
import org.json.JSONArray
import org.json.JSONObject

class MainViewModel :BaseViewModel(){

    private val weatherRepo = MainRepo()

    private val _weatherDayList = MutableLiveData<List<CombinedWeatherData>>()

    val weatherDayList = _weatherDayList

    fun getWeatherDayList(x: String, y: String, dailysteps: String) {
        safeApiCall(
            apiCall = { weatherRepo.getWeatherDayList(x, y, dailysteps) },
            onSuccess = {
                val compatible = AesUtil.decryptCbcCompatible(it.d, AesUtil.obtainSecret(), it.i)
                val hasAqiField = compatible.contains("\"aqi\"", ignoreCase = true) ||
                    compatible.contains("air_quality", ignoreCase = true) ||
                    compatible.contains("pm25", ignoreCase = true) ||
                    compatible.contains("pm2_5", ignoreCase = true)
                LogUtil.d(
                    "NetworkVM",
                    "weather raw contains aqi fields=$hasAqiField"
                )
                val airQualityByDate = extractAirQualityByDate(compatible)
                LogUtil.d("NetworkVM", "weather parsed air quality size=${airQualityByDate.size}")
                runCatching {
                    val fromJson = GsonTools.fromJson(compatible, WeatherDate::class.java)
                    combineWeatherData(
                        fromJson.result.daily.skycon_08h_20h,
                        fromJson.result.daily.skycon_20h_32h,
                        fromJson.result.daily.temperature,
                        fromJson.result.daily.wind,
                        fromJson.result.daily.humidity,
                        fromJson.result.daily.precipitation,
                        fromJson.result.daily.pressure,
                        fromJson.result.daily.oxygen,
                        airQualityByDate
                    )
                }.onSuccess { list ->
                    _weatherDayList.postValue(list)
                }.onFailure { error ->
                    LogUtil.e("NetworkVM", "getWeatherDayList:$error ")
                    _weatherDayList.postValue(emptyList())
                }
            },
            onError = { error ->
                LogUtil.e("NetworkVM", "getWeatherDayList:$error ")
                _weatherDayList.postValue(emptyList())
            }
        )
    }



    private fun combineWeatherData(
        skyconDay: List<Skycon08h20h>,
        skyconNight: List<Skycon08h20h>,
        temperature: List<Temperature>,
        wind: List<Wind>,
        humidity: List<Humidity>,
        precipitation: List<Precipitation>,
        pressure: List<Pressure>?,
        oxygen: List<Oxygen>?,
        airQualityByDate: Map<String, String>,
    ): List<CombinedWeatherData> {
        val skyconDayMap = skyconDay.associateBy { it.date }
        val skyconNightMap = skyconNight.associateBy { it.date }
        val temperatureMap = temperature.associateBy { it.date }
        val windMap = wind.associateBy { it.date }
        val humidityMap = humidity.associateBy { it.date }
        val precipitationMap = precipitation.associateBy { it.date }
        val pressureMap = pressure?.associateBy { it.date }
        val oxygenMap = oxygen?.associateBy { it.date }

        val commonDates = skyconDayMap.keys
            .intersect(skyconNightMap.keys)
            .intersect(temperatureMap.keys)
            .intersect(windMap.keys)
            .intersect(humidityMap.keys)
            .intersect(precipitationMap.keys)
            .sorted()

        return commonDates.mapNotNull { date ->
            val normalizedDate = normalizeDateKey(date)
            val resolvedAirQuality = airQualityByDate[date]
                ?: airQualityByDate[normalizedDate]
                ?: airQualityByDate.entries.firstOrNull {
                    normalizeDateKey(it.key) == normalizedDate
                }?.value
            CombinedWeatherData(
                date = date,
                daytimeWeather = skyconDayMap[date]!!,
                eveningWeather = skyconNightMap[date]!!,
                surfaceTemperature = temperatureMap[date]!!,
                windSpeed = windMap[date]!!,
                humidity = humidityMap[date]!!,
                precipitation = precipitationMap[date]!!,
                airPressure = pressureMap?.get(date),
                oxygenContent = oxygenMap?.get(date),
                airQuality = resolvedAirQuality
            )
        }
    }

    private fun extractAirQualityByDate(raw: String): Map<String, String> {
        return runCatching {
            val daily = JSONObject(raw).optJSONObject("result")?.optJSONObject("daily")
                ?: return emptyMap()
            val result = linkedMapOf<String, String>()
            val keys = daily.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val lower = key.lowercase()
                if (
                    !lower.contains("aqi") &&
                    !lower.contains("air_quality") &&
                    !lower.contains("airquality") &&
                    !lower.contains("pm25") &&
                    !lower.contains("pm2_5")
                ) {
                    continue
                }
                collectAirQualityRecursively(daily.opt(key), result)
            }
            result
        }.onFailure {
            LogUtil.e("NetworkVM", "extractAirQualityByDate error=${it.message}")
        }.getOrDefault(emptyMap())
    }

    private fun collectAirQualityRecursively(node: Any?, out: MutableMap<String, String>) {
        when (node) {
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectAirQualityRecursively(node.opt(i), out)
                }
            }

            is JSONObject -> {
                if (node.has("date")) {
                    val date = node.optString("date").orEmpty().trim()
                    val text = extractAirQualityText(node)
                    if (date.isNotBlank() && text.isNotBlank()) {
                        out[date] = text
                        out[normalizeDateKey(date)] = text
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    collectAirQualityRecursively(node.opt(key), out)
                }
            }
        }
    }

    private fun extractAirQualityText(item: JSONObject): String {
        val candidateKeys = arrayOf(
            "aqi", "air_quality", "airQuality", "pm25", "pm2_5",
            "value", "level", "desc", "chn", "quality", "index", "avg"
        )
        for (key in candidateKeys) {
            if (!item.has(key)) continue
            val value = normalizeAirValue(item.opt(key))
            if (value.isNotBlank()) return value
        }
        // 兜底：在对象中递归寻找第一个可用空气质量文本
        val keys = item.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = normalizeAirValue(item.opt(key))
            if (value.isNotBlank()) return value
        }
        return ""
    }

    private fun normalizeAirValue(value: Any?): String {
        return when (value) {
            null -> ""
            is Number -> {
                val d = value.toDouble()
                if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()
            }

            is String -> value.trim()
            is JSONObject -> {
                val keys = arrayOf("aqi", "value", "level", "desc", "chn", "quality", "index", "avg")
                for (key in keys) {
                    if (!value.has(key)) continue
                    val text = normalizeAirValue(value.opt(key))
                    if (text.isNotBlank()) return text
                }
                ""
            }

            is JSONArray -> {
                if (value.length() <= 0) ""
                else normalizeAirValue(value.opt(0))
            }

            else -> value.toString().trim()
        }
    }

    private fun normalizeDateKey(raw: String): String {
        val text = raw.trim()
        if (text.isBlank()) return ""
        val match = Regex("\\d{4}-\\d{2}-\\d{2}").find(text)?.value
        if (!match.isNullOrBlank()) return match
        return text
    }
}
