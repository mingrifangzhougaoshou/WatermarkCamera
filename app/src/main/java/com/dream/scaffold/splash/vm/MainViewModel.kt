package com.dream.scaffold.splash.vm

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.dream.baselib.base.BaseViewModel
import com.dream.baselib.network.ApiResult
import com.dream.baselib.network.safeApiCall
import com.dream.baselib.utils.LogUtil
import com.dream.scaffold.splash.repo.MainRepo
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * @author    许鹏飞
 * 创建时间   2025/7/7 20:45
 * 描述
 *
 * 更新者     $
 * 更新时间   $
 * 更新描述
 */
class MainViewModel : BaseViewModel(){
    private val mainRepo = MainRepo()
    private val _mutableLiveData = MutableLiveData<String>()
    val livedata: LiveData<String> =_mutableLiveData
    fun getUserIdloading(){

        //单次请求带loading
        safeApiCallWithLoading(
            apiCall = { mainRepo.getUserId() },
            onSuccess = { user ->
               // showSuccess(user) 默认可以发送成功的吐司
//                自己处理
                _mutableLiveData.value=user
            },
            onError = { error ->
                LogUtil.e(TAG, "login:$error ")
//                showError("用户信息加载失败: $error")//如果失败,框架默认打印失败的请求消息(网络异常)
            }
        )

    }
    fun getUserId(){
        //单次请求不带loading
        safeApiCall(
            apiCall = { mainRepo.getUserId() },
            onSuccess = { user ->
                showSuccess(user)
            },
            onError = { error ->
                LogUtil.e(TAG, "login:$error ")
                showError("用户信息加载失败: $error")
            }
        )

    }

    fun getUser(){
        //多次请求或复杂任务,
        safeLaunch{
            val doMultiRequestParallel = doMultiRequestParallel()

        }
        viewModelScope.launch {

        }
    }
    private suspend fun doMultiRequestParallel(): Pair<ApiResult<String>, ApiResult<String>> {
        return  coroutineScope{
            val userDeferred = async { mainRepo.getUserId()}
            val listDeferred = async { mainRepo.getUserId()}
            val userResult = userDeferred.await()
            val listResult = listDeferred.await()
            userResult to listResult
        }
    }
}