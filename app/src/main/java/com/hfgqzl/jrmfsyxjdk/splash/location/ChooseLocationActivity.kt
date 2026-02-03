package com.hfgqzl.jrmfsyxjdk.splash.location

import android.view.View
import androidx.core.content.ContextCompat
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityChooseLocationBinding

/**
 * 选择地点页面
 */
class ChooseLocationActivity : BaseActivity<ActivityChooseLocationBinding>() {

    companion object {
        private const val TAG = "ChooseLocationActivity"
    }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        LogUtil.d(TAG, "initView")
        binding.tvTitle.text = "选择地点"
        updateTabSelection(0)
        updateItemSelection(1)
    }

    override fun initData() {
        LogUtil.d(TAG, "initData")
    }

    override fun observeData() {
        LogUtil.d(TAG, "observeData")
    }

    override fun setListeners() {
        LogUtil.d(TAG, "setListeners")

        binding.ivBack.setOnClickListener {
            LogUtil.d(TAG, "click ivBack finish ChooseLocationActivity")
            finish()
        }

        binding.tvRefresh.setOnClickListener {
            LogUtil.d(TAG, "click tvRefresh request refresh location")
        }

        binding.tvEditLocation.setOnClickListener {
            LogUtil.d(TAG, "click tvEditLocation edit current location")
        }

        binding.tvLock.setOnClickListener {
            LogUtil.d(TAG, "click tvLock")
        }

        binding.tvCollect.setOnClickListener {
            LogUtil.d(TAG, "click tvCollect")
        }

        binding.tvTabNearby.setOnClickListener {
            LogUtil.d(TAG, "click tvTabNearby")
            updateTabSelection(0)
        }

        binding.tvTabFavorite.setOnClickListener {
            LogUtil.d(TAG, "click tvTabFavorite")
            updateTabSelection(1)
        }

        binding.tvTabRecent.setOnClickListener {
            LogUtil.d(TAG, "click tvTabRecent")
            updateTabSelection(2)
        }

        binding.itemLocation1.setOnClickListener {
            LogUtil.d(TAG, "click itemLocation1")
            updateItemSelection(1)
        }

        binding.itemLocation2.setOnClickListener {
            LogUtil.d(TAG, "click itemLocation2")
            updateItemSelection(2)
        }

        binding.itemLocation3.setOnClickListener {
            LogUtil.d(TAG, "click itemLocation3")
            updateItemSelection(3)
        }

        binding.tvFinish.setOnClickListener {
            LogUtil.d(TAG, "click tvFinish complete choose location")
            finish()
        }
    }

    private fun updateTabSelection(index: Int) {
        val selectedColor = ContextCompat.getColor(this, R.color.color_288DFF)
        val normalColor = ContextCompat.getColor(this, R.color.color_999999)
        binding.tvTabNearby.setTextColor(if (index == 0) selectedColor else normalColor)
        binding.tvTabFavorite.setTextColor(if (index == 1) selectedColor else normalColor)
        binding.tvTabRecent.setTextColor(if (index == 2) selectedColor else normalColor)
        LogUtil.d(TAG, "updateTabSelection index=$index")
    }

    private fun updateItemSelection(index: Int) {
        binding.ivSelected1.visibility = if (index == 1) View.VISIBLE else View.GONE
        binding.ivSelected2.visibility = if (index == 2) View.VISIBLE else View.GONE
        binding.ivSelected3.visibility = if (index == 3) View.VISIBLE else View.GONE
        LogUtil.d(TAG, "updateItemSelection index=$index")
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }
}
