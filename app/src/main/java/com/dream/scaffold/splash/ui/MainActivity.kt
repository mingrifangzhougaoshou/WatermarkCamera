package com.dream.scaffold.splash.ui

import androidx.activity.viewModels
import com.dream.baselib.base.BaseActivity
import com.dream.scaffold.databinding.ActivtyMainBinding
import com.dream.scaffold.splash.vm.MainViewModel

/**
 * @author    许鹏飞
 * 创建时间   2025/7/7 20:50
 * 描述      演示mvvm
 *
 * 更新者     $
 * 更新时间   $
 * 更新描述
 */
class MainActivity : BaseActivity<ActivtyMainBinding>() {
    override val viewModel: MainViewModel by viewModels()
    override fun initData() {
    }

    override fun initView() {
    }

    override fun observeData() {
    }

    override fun setListeners() {
    }

    override fun showLoading() {
    }
}