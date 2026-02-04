package com.hfgqzl.jrmfsyxjdk.entry.waterEntry

import androidx.annotation.Keep

@Keep
data class XcMarkEntry(
    var title:String,//巡检类型
     var type:String,//巡检类型
    var problemM:String,//问题描述
    var leader:String,//巡检人
)