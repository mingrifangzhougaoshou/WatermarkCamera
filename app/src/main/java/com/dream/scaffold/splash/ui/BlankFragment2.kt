package com.dream.scaffold.splash.ui

import com.dream.baselib.base.BaseFragment
import com.dream.common.adn.AdConstant
import com.dream.common.adn.AdManager
import com.dream.scaffold.R
import com.dream.scaffold.databinding.FragmentBlank2Binding
import com.lxj.xpopup.XPopup
import com.lxj.xpopup.impl.LoadingPopupView


class BlankFragment2 : BaseFragment<FragmentBlank2Binding>() {
    override fun initView() {
        AdManager.showHalfScreenAd(AdConstant.HALFSCREEN_AD_ON_TAB_2,requireActivity())
    }

    override fun initData() {
    }

    override fun setListeners() {
    }

    override fun observeData() {
    }

    override fun showLoading() {
    }

}