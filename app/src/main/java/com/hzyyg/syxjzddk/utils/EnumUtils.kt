package com.hzyyg.syxjzddk.utils

object EnumUtils {
    /**
     * 拍摄模式
     */
    enum class ShootMode {
        VIDEO,
        PHOTO,
        STITCH
    }

    /**
     * 预览比例
     */
    enum class PreviewRatio(val label: String) {
        RATIO_1_1("1:1"),
        RATIO_3_4("4:3"),
        RATIO_9_16("16:9")
    }

    /**
     * 边拍边拼排版样式
     */
    enum class StitchLayoutPattern {
        SINGLE,
        DOUBLE,
        TRIPLE,
        QUAD
    }

    /**
     * 闪光灯模式
     */
    enum class FlashMode {
        OFF,
        ON,
        AUTO,
        ALWAYS
    }
}
