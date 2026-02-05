package com.hfgqzl.jrmfsyxjdk.service

data class CountdownTask(
    val id: String,
    var totalTime: Long, // 总时长（毫秒）
    var remainingTime: Long, // 剩余时间（毫秒）
    var isPaused: Boolean = false,
    var isFinished: Boolean = false,
    var startTime: Long = 0L // 开始时间戳
)