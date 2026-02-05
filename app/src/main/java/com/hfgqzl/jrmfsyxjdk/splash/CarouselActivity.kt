package com.hfgqzl.jrmfsyxjdk.splash

import android.view.View
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.startActivityExt
import com.dream.common.adn.AdManager
import com.hfgqzl.jrmfsyxjdk.MainActivity
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityCarouselBinding
import com.hfgqzl.jrmfsyxjdk.splash.vip.VipShowActivity
import com.hfgqzl.jrmfsyxjdk.utils.VipHelper

class CarouselActivity : BaseActivity<ActivityCarouselBinding>() {
    private var currentImageIndex = 0
    private val imageResources = intArrayOf(
        R.drawable.icon_splash_1,
        R.drawable.icon_splash_2,
        R.drawable.icon_splash_3
    )

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initData() {
        AdManager.showHalfScreenAd("ad_carouse_half", this)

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
                if (AdManager.isReviewMode()) {
                    startActivityExt<MainActivity>()
                } else {
                    if (VipHelper.isValidVip()) {
                        startActivityExt<MainActivity>()
                    } else {
                        startActivityExt<VipShowActivity>() {
                            putInt("vip_from", 1)
                        }
                    }
                }
                finish()
            }
        }
    }

    override fun showLoading() {

    }
}