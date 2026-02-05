package com.hfgqzl.jrmfsyxjdk.service

import android.app.Service
import android.content.Intent
import android.os.*
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import kotlinx.coroutines.*
import java.util.*

class CountdownService : Service() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)

    // 存储所有倒计时任务
    private val countdownTasks = mutableMapOf<String, CountdownTask>()

    // LiveData用于通知UI
    private val _countdownLiveData = MutableLiveData<Map<String, CountdownState>>()
    val countdownLiveData: LiveData<Map<String, CountdownState>> get() = _countdownLiveData

    // 绑定相关
    private var isBound = false
    private val binder = CountdownBinder()

    inner class CountdownBinder : Binder() {
        fun getService(): CountdownService = this@CountdownService
    }

    override fun onCreate() {
        super.onCreate()
        // 初始化LiveData
        _countdownLiveData.value = emptyMap()
    }

    override fun onBind(intent: Intent?): IBinder {
        isBound = true
        return binder
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isBound = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        countdownTasks.clear()
    }

    /**
     * 开始一个新的倒计时
     * @param id 唯一标识符
     * @param timeMillis 倒计时总时长（毫秒）
     */
    fun startCountdown(id: String, timeMillis: Long) {
        // 如果已存在相同ID的任务，先结束它
        if (countdownTasks.containsKey(id)) {
            endCountdown(id)
        }

        val task = CountdownTask(
            id = id,
            totalTime = timeMillis,
            remainingTime = timeMillis,
            isPaused = false,
            isFinished = false,
            startTime = System.currentTimeMillis()
        )

        countdownTasks[id] = task
        updateLiveData()

        // 启动协程处理倒计时
        serviceScope.launch {
            while (countdownTasks.containsKey(id) &&
                task.remainingTime > 0 &&
                !task.isFinished) {

                if (!task.isPaused) {
                    // 计算剩余时间
                    val elapsed = System.currentTimeMillis() - task.startTime
                    task.remainingTime = maxOf(0, task.totalTime - elapsed)

                    if (task.remainingTime <= 0) {
                        task.isFinished = true
                        task.remainingTime = 0
                    }

                    updateLiveData()

                    if (task.remainingTime <= 0) {
                        break
                    }
                }

                delay(100) // 每100ms更新一次
            }

            if (task.remainingTime <= 0 && countdownTasks.containsKey(id)) {
                // 倒计时结束
                task.isFinished = true
                updateLiveData()

                // 延迟1秒后自动移除已完成的任务
                delay(1000)
                if (countdownTasks.containsKey(id)) {
                    countdownTasks.remove(id)
                    updateLiveData()
                }
            }
        }
    }

    /**
     * 暂停倒计时
     */
    fun pauseCountdown(id: String) {
        val task = countdownTasks[id]
        if (task != null && !task.isPaused && !task.isFinished) {
            task.isPaused = true
            // 更新剩余时间
            val elapsed = System.currentTimeMillis() - task.startTime
            task.remainingTime = maxOf(0, task.totalTime - elapsed)
            updateLiveData()
        }
    }

    /**
     * 继续倒计时
     */
    fun resumeCountdown(id: String) {
        val task = countdownTasks[id]
        if (task != null && task.isPaused && !task.isFinished) {
            task.isPaused = false
            task.startTime = System.currentTimeMillis() - (task.totalTime - task.remainingTime)
            updateLiveData()
        }
    }

    /**
     * 结束倒计时并从列表中移除
     */
    fun endCountdown(id: String) {
        countdownTasks.remove(id)
        updateLiveData()
    }

    /**
     * 检测任务状态
     */
    fun checkTaskState(id: String): CountdownState {
        val task = countdownTasks[id] ?: return CountdownState.NONE

        return when {
            task.isFinished -> CountdownState.FINISHED
            task.isPaused -> CountdownState.PAUSED(task.remainingTime)
            else -> CountdownState.RUNNING(task.remainingTime)
        }
    }

    /**
     * 生成唯一标识符
     */
    fun generateUniqueId(prefix: String = "timer"): String {
        return "$prefix-${UUID.randomUUID().toString().substring(0, 8)}-${System.currentTimeMillis()}"
    }

    /**
     * 获取所有正在进行的任务
     */
    fun getAllTasks(): Map<String, CountdownTask> {
        return countdownTasks.toMap()
    }

    /**
     * 更新LiveData
     */
    private fun updateLiveData() {
        val states = countdownTasks.mapValues { (id, _) ->
            checkTaskState(id)
        }
        _countdownLiveData.postValue(states)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY // Service被杀死后会自动重启
    }
}