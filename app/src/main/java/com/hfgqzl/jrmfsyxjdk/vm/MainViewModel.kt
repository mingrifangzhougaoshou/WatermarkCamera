package com.hfgqzl.jrmfsyxjdk.vm

import androidx.lifecycle.MutableLiveData
import com.dream.baselib.base.BaseViewModel
import com.dream.baselib.utils.AesUtil
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.LogUtil
import com.hfgqzl.jrmfsyxjdk.entry.CombinedWeatherData
import com.hfgqzl.jrmfsyxjdk.entry.Humidity
import com.hfgqzl.jrmfsyxjdk.entry.Oxygen
import com.hfgqzl.jrmfsyxjdk.entry.Precipitation
import com.hfgqzl.jrmfsyxjdk.entry.Pressure
import com.hfgqzl.jrmfsyxjdk.entry.Skycon08h20h
import com.hfgqzl.jrmfsyxjdk.entry.Temperature
import com.hfgqzl.jrmfsyxjdk.entry.WeatherDate
import com.hfgqzl.jrmfsyxjdk.entry.Wind

class MainViewModel :BaseViewModel(){

    private val weatherRepo = MainRepo()

    private val _weatherDayList = MutableLiveData<List<CombinedWeatherData>>()

    val weatherDayList = _weatherDayList

    fun getWeatherDayList(x: String, y: String, dailysteps: String) {
        safeApiCall(
            apiCall = { weatherRepo.getWeatherDayList(x, y, dailysteps) },
            onSuccess = {
                val compatible = AesUtil.decryptCbcCompatible(it.d, AesUtil.obtainSecret(), it.i)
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
                        fromJson.result.daily.oxygen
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
            )
        }
    }
}