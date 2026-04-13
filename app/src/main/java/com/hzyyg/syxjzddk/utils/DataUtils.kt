package com.hzyyg.syxjzddk.utils

import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.entry.StatusItem
import oooO0OOOoo.data.GoodsInfo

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
     * mini小水印数据
     */
    val miniList = listOf(
        StatusItem(100,R.drawable.icon_mini_1,false),StatusItem(101,R.drawable.icon_mini_2,false),
        StatusItem(102,R.drawable.icon_mini_3,false),StatusItem(103,R.drawable.icon_mini_4,false)
    )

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

    /**
     * mini小水印配置
     */
    // 当前mini样式索引：1-4
    var MINI_STYLE_INDEX = "mini_style_index"
    // 是否已明确选择过mini样式
    var MINI_STYLE_SELECTED = "mini_style_selected"
    // mini水印缩放进度：0-100
    var MINI_SIZE_PROGRESS = "mini_size_progress"
    // mini水印透明度进度：0-100
    var MINI_ALPHA_PROGRESS = "mini_alpha_progress"
    // 是否显示防伪行
    var MINI_ANTIFAKE_ENABLED = "mini_antifake_enabled"
    // 防伪标题
    var MINI_ANTIFAKE_TITLE = "mini_antifake_title"
    // 防伪码数字
    var MINI_ANTIFAKE_CODE = "mini_antifake_code"
    // 防伪码水平方向偏移，单位dp，左移为负，右移为正
    var MINI_ANTIFAKE_OFFSET_X = "mini_antifake_offset_x"
    // 防伪码竖直方向偏移，单位dp，上移为正，下移为负
    var MINI_ANTIFAKE_OFFSET_Y = "mini_antifake_offset_y"
    // 竖直方向偏移，单位dp，可正可负
    var MINI_OFFSET_Y = "mini_offset_y"
    // 水平方向偏移，单位dp，可正可负
    var MINI_OFFSET_X = "mini_offset_x"
    // mini 水印默认上移，避免底部防伪码被底栏遮挡
    const val MINI_OFFSET_Y_DEFAULT_DP = 18

    var WATERMARK_OFFSET_X_0 = "watermark_offset_x_0"
    var WATERMARK_OFFSET_Y_0 = "watermark_offset_y_0"
    var WATERMARK_OFFSET_X_90 = "watermark_offset_x_90"
    var WATERMARK_OFFSET_Y_90 = "watermark_offset_y_90"
    var WATERMARK_OFFSET_X_180 = "watermark_offset_x_180"
    var WATERMARK_OFFSET_Y_180 = "watermark_offset_y_180"
    var WATERMARK_OFFSET_X_270 = "watermark_offset_x_270"
    var WATERMARK_OFFSET_Y_270 = "watermark_offset_y_270"

    object Flag {
        var isViewVideoAd = false
        var countDownId = ""

        var goodInfo: GoodsInfo? = null
    }

}
