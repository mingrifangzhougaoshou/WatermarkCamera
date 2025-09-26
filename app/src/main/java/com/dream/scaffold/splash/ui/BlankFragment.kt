package com.dream.scaffold.splash.ui

import com.dream.baselib.base.BaseFragment
import com.dream.common.adn.AdConstant
import com.dream.common.adn.AdManager
import com.dream.scaffold.databinding.FragmentBlankBinding

class BlankFragment : BaseFragment<FragmentBlankBinding>(){
    override fun initView() {
        AdManager.showHalfScreenAd(AdConstant.HALFSCREEN_AD_ON_TAB_1,requireActivity())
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