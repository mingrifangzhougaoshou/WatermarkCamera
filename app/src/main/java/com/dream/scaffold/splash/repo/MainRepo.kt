package com.dream.scaffold.splash.repo

import com.dream.baselib.network.NetworkClient
import com.dream.baselib.network.safeApiCall
import com.dream.scaffold.ApiService

/**
 * @author    许鹏飞
 * 创建时间   2025/7/10 9:31
 * 描述
 *
 * 更新者     $
 * 更新时间   $
 * 更新描述
 */
class MainRepo {
    private val apiService = NetworkClient.createApiService<ApiService>()
    suspend fun getUserId()= safeApiCall(false) {
        apiService.getUserId()
    }
}