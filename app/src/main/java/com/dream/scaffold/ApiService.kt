package com.dream.scaffold

import com.dream.baselib.network.BaseResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * @author    许鹏飞
 * 创建时间   2025/7/10 9:31
 * 描述
 *
 * 更新者     $
 * 更新时间   $
 * 更新描述
 */
interface ApiService {
    @GET
    suspend fun getUserId(): Response<BaseResponse<String>>
}