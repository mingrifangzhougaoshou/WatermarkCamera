package com.hfgqzl.jrmfsyxjdk.entry.waterEntry

import androidx.annotation.Keep

/**
 * 通用的水印
 */
@Keep
data class SimpleMarkRntry (
    var id:Int,//水印id
    var data:String,//日期
    var time:String,//时间
    var week:String,//周几
    var weather:String,//天气
    var address:String,//地址
    var lat:String,//经纬度
    var isLatShow:Boolean = false,//经纬度是否显示
    var elevation:String,//海拔
    var isShowElevation:Boolean = false,//是否显示海拔
    var remark:String,//备注
    var isShowRemark:Boolean = false,//是否显示备注
    var weight:String,//水印大小
    var colorS:String//选中的水印颜色
)