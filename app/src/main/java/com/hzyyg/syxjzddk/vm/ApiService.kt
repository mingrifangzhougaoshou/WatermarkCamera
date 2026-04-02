package com.hzyyg.syxjzddk.vm

import com.dream.baselib.network.BaseResponse
import com.hzyyg.syxjzddk.entry.WeatherEncrptyData
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface ApiService {

    @GET("/app-centre/app/weather/v1/daily")
    suspend fun getWeatherDayList(
        @Query("x") x: String,
        @Query("y") y: String,
        @Query("dailysteps") dailysteps: String
    ): Response<BaseResponse<WeatherEncrptyData>>

}
