package com.dream.scaffold.splash

import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.NavigationUI
import androidx.navigation.ui.setupWithNavController
import com.dream.baselib.base.BaseActivity
import com.dream.scaffold.R
import com.dream.scaffold.databinding.ActivityHomeBinding


class HomeActivity : BaseActivity<ActivityHomeBinding>() {
    override fun initData() {
    }

    override fun initView() {
        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.fragment_navi) as NavHostFragment
        val navController = navHostFragment.navController
//        val navController = findNavController(R.id.fragment_navi) 需要改成fragment
        val bottomNav = binding.bottomNavigation
        bottomNav.setupWithNavController(navController)
        bottomNav.itemIconTintList = null
    }

    override fun observeData() {
    }

    override fun setListeners() {
    }

    override fun showLoading() {
    }
}