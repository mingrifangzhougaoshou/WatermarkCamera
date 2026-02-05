package com.hfgqzl.jrmfsyxjdk.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import kotlinx.coroutines.flow.MutableStateFlow

class CountdownServiceConnector(context: Context) {
    private val appContext = context.applicationContext
    private var countdownService: CountdownService? = null
    private var isServiceBound = false

    // 使用StateFlow替代LiveData（可选）
    val serviceState = MutableStateFlow<CountdownService?>(null)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as? CountdownService.CountdownBinder
            countdownService = binder?.getService()
            isServiceBound = true
            serviceState.value = countdownService
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            countdownService = null
            isServiceBound = false
            serviceState.value = null
        }
    }

    fun bindService() {
        if (!isServiceBound) {
            val intent = Intent(appContext, CountdownService::class.java)
            appContext.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
            // 启动服务
            appContext.startService(intent)
        }
    }

    fun unbindService() {
        if (isServiceBound) {
            appContext.unbindService(serviceConnection)
            isServiceBound = false
            countdownService = null
            serviceState.value = null
        }
    }

    fun getService(): CountdownService? = countdownService
}