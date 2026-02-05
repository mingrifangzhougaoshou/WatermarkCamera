package com.hfgqzl.jrmfsyxjdk.service

sealed class CountdownState {
    object NONE : CountdownState()
    data class RUNNING(val remainingTime: Long) : CountdownState()
    data class PAUSED(val remainingTime: Long) : CountdownState()
    object FINISHED : CountdownState()
}