package com.hfgqzl.jrmfsyxjdk.utils

import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.entry.StatusItem

object DataUtils {

    /**
     * 水印数据
     * 1、
     * 2、
     * 3、
     * 4、
     */
    val nomberWMList = listOf(
        StatusItem(1,R.drawable.icon_ty_1,false),StatusItem(2,R.drawable.icon_ty_2,false),
        StatusItem(3,R.drawable.icon_ty_3,false),StatusItem(4,R.drawable.icon_ty_4,false),
        StatusItem(5,R.drawable.icon_ty_5,false),StatusItem(6,R.drawable.icon_ty_6,false),
        StatusItem(7,R.drawable.icon_ty_7,false),StatusItem(8,R.drawable.icon_ty_8,false),)
    val daWMList = listOf(StatusItem(9,R.drawable.icon_kqdk_1,false),StatusItem(10,R.drawable.icon_kqdk_2,false),
        StatusItem(11,R.drawable.icon_kqdk_3,false),StatusItem(12,R.drawable.icon_kqdk_4,false),
        StatusItem(13,R.drawable.icon_kqdk_5,false),StatusItem(14,R.drawable.icon_kqdk_6,false),)
    val gongWMList = listOf(StatusItem(15,R.drawable.icon_gcjl_1,false),StatusItem(16,R.drawable.icon_gcjl_2,false),
        StatusItem(17,R.drawable.icon_gcjl_3,false),StatusItem(18,R.drawable.icon_gcjl_4,false),
        StatusItem(19,R.drawable.icon_gcjl_5,false),StatusItem(20,R.drawable.icon_gcjl_6,false),)
    val wuWMList = listOf(StatusItem(21,R.drawable.icon_wygl_1,false),StatusItem(22,R.drawable.icon_wygl_2,false),
        StatusItem(23,R.drawable.icon_wygl_3,false),StatusItem(24,R.drawable.icon_wygl_4,false),
        StatusItem(25,R.drawable.icon_wygl_5,false),StatusItem(26,R.drawable.icon_wygl_6,false),)


    /**
     *相机设置
     */
    //1、连拍模式
    var BURST_MODE = "burst_mode"
    //2、保存原图
    var PRESERVE_BASE_IMAGE = "preserve_base_image"
    //3、右下角logo水印
    var RIGHT_LOGO = "right_logo"
    //4、拍照声音
    var PHOTO_SOUND = "photo_sound"
    //5、照片分辨率
    var PHOTO_RESOLUTION = "photo_resolution"
    //6、水印方向
    var WATERMARK_DIRECTION = "watermark_direction"

}