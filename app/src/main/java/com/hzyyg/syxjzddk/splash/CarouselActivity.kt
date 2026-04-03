package com.hzyyg.syxjzddk.splash

import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.appcompat.widget.AppCompatImageView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.startActivityExt
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityCarouselBinding
import com.hzyyg.syxjzddk.splash.vip.VipShowActivity

class CarouselActivity : BaseActivity<ActivityCarouselBinding>() {
    private var currentImageIndex = 0
    private var hasEnteredApp = false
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
        binding.vpGuide.adapter = GuidePagerAdapter(imageResources)
        binding.vpGuide.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                currentImageIndex = position
                updateNextText()
            }
        })
        updateNextText()
    }

    override fun observeData() {

    }

    override fun setListeners() {
        binding.tvNext.setOnClickListener {
            val next = currentImageIndex + 1
            if (next <= imageResources.lastIndex) {
                binding.vpGuide.setCurrentItem(next, true)
            } else {
                enterApp()
            }
        }
    }

    override fun showLoading() {

    }

    private fun updateNextText() {
        binding.tvNext.text = if (currentImageIndex == imageResources.lastIndex) "进入应用" else "下一步"
    }

    private fun enterApp() {
        if (hasEnteredApp) return
        hasEnteredApp = true
        startActivityExt<VipShowActivity> {
            putInt("vip_from", 1)
        }
        finish()
    }

    private class GuidePagerAdapter(
        private val images: IntArray
    ) : RecyclerView.Adapter<GuidePagerAdapter.GuideHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GuideHolder {
            val imageView = AppCompatImageView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.FIT_XY
            }
            return GuideHolder(imageView)
        }

        override fun onBindViewHolder(holder: GuideHolder, position: Int) {
            holder.imageView.setImageResource(images[position])
        }

        override fun getItemCount(): Int = images.size

        class GuideHolder(val imageView: AppCompatImageView) : RecyclerView.ViewHolder(imageView)
    }
}
