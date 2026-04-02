package com.hzyyg.syxjzddk.splash

import android.view.View
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.startActivityExt
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityCarouselBinding
import com.hzyyg.syxjzddk.splash.vip.VipShowActivity

class CarouselActivity : BaseActivity<ActivityCarouselBinding>() {
    private var currentImageIndex = 0
    private val imageResources = intArrayOf(
        R.drawable.tab_icon_guide1,
        R.drawable.tab_icon_guide2,
        R.drawable.tab_icon_guide3
    )

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initData() {

    }

    override fun initView() {
        // 初始化显示第一张图片（icon_splash_1）
        binding.imgCarousel.setImageResource(imageResources[currentImageIndex])
    }

    override fun observeData() {

    }

    override fun setListeners() {
        binding.tvNext.setOnClickListener {
            currentImageIndex++
            if (currentImageIndex < imageResources.size) {
                // 切换到下一张图片
                binding.imgCarousel.setImageResource(imageResources[currentImageIndex])
            } else {
                // 所有图片显示完毕，跳转到HomeActivity
                startActivityExt<VipShowActivity>() {
                    putInt("vip_from", 1)
                }
                finish()
            }
        }
    }

    override fun showLoading() {

    }
}
