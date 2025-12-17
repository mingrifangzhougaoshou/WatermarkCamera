package com.dream.scaffold.splash.ui

import android.widget.Toast
import androidx.core.content.ContentProviderCompat.requireContext
import com.dream.baselib.base.BaseFragment
import com.dream.baselib.ext.toast
import com.dream.baselib.utils.LogUtil
import com.dream.common.adn.AdConstant
import com.dream.common.adn.AdManager
import com.dream.common.manager.FeedbackManager
import com.dream.common.privacy.PrivacyManager
import com.dream.common.utils.AndroidIdHelper
import com.dream.scaffold.R
import com.dream.scaffold.databinding.FragmentBlankBinding



class BlankFragment3 : BaseFragment<FragmentBlankBinding>() {
    override fun initView() {
        AdManager.showHalfScreenAd(AdConstant.HALFSCREEN_AD_ON_TAB_3,requireActivity())
    }

    override fun initData() {
    }

    override fun setListeners() {
    }

    override fun observeData() {
    }

    override fun showLoading() {
    }

    //以下是在我的页面点击对应的条目的方法,在onclick点击监听直接调用即可
    //联系我们
    private fun openContactUs() {
        val email = resources.getString(R.string.email)
        LogUtil.d(TAG, "openContactUs: $email ")
        PrivacyManager.copyEmail(email)
    }
    //投诉反馈
    private fun openFeedback() {
        FeedbackManager.intoNewFeedback(requireContext())
    }
    //关于我们
    private fun openAbout() {
        FeedbackManager.intoAbout(requireContext())
    }
    private fun openPrivacyPolicy() {
        // 跳转到隐私清单页面
        PrivacyManager.intoPrivacyList(requireActivity())
    }

    private fun checkForUpdates() {
        // 这里可以检查应用更新
        "暂无新版本".toast(requireContext(), Toast.LENGTH_SHORT)
    }

    /**
     * 获取用户id用于展示
     *
     * @return
     */
    private fun obtainUserId():String=AndroidIdHelper.get8DigitAndroidId(requireContext())
}