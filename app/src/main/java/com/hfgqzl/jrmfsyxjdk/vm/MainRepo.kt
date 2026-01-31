package com.hfgqzl.jrmfsyxjdk.vm

import com.dream.baselib.network.NetworkClient
import com.dream.baselib.network.safeApiCall

class MainRepo {

    private val apiService = NetworkClient.createApiService<ApiService>()

    suspend fun getWeatherDayList(x: String, y: String, dailysteps: String) = safeApiCall(false) {
        apiService.getWeatherDayList(x, y, dailysteps)
    }
}