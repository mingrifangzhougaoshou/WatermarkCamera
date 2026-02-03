package com.hfgqzl.jrmfsyxjdk.entry.waterEntry

import androidx.annotation.Keep

/**
 * 工程
 */
@Keep
data class GCMarkEntry (
    var title:String = "",//工程标题
    var sgConten:String = "",//施工内容
    var sgArea:String = "",//施工区域
    var leader:String = "",//负责人
    var supervisor:String = "",//监理人
    var buildUnit:String = "",//建设单位
    var monitorUnit:String = "",//班组/分包商
    var designUnit:String = "",//设计单位
)