package com.hfgqzl.jrmfsyxjdk.splash

import android.view.View
import android.widget.Toast
import androidx.core.content.ContentProviderCompat.requireContext
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.gone
import com.dream.baselib.ext.setDebounceClickListener
import com.dream.baselib.ext.startActivityExt
import com.dream.baselib.ext.toast
import com.dream.baselib.utils.AppUtils
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.dream.common.adn.AdManager
import com.dream.common.manager.FeedbackManager
import com.dream.common.privacy.PrivacyManager
import com.dream.common.utils.AndroidIdHelper
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityMineBinding
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityMineNoneBinding
import com.hfgqzl.jrmfsyxjdk.pop.IosChoicePopup
import com.hfgqzl.jrmfsyxjdk.service.CountdownService
import com.hfgqzl.jrmfsyxjdk.service.CountdownServiceConnector
import com.hfgqzl.jrmfsyxjdk.service.CountdownState
import com.hfgqzl.jrmfsyxjdk.splash.vip.VipShowActivity
import com.hfgqzl.jrmfsyxjdk.utils.DataUtils
import com.hfgqzl.jrmfsyxjdk.utils.VipHelper
import com.lxj.xpopup.XPopup
import com.manager.AccountManager
import kotlinx.coroutines.launch
import oooO0OOOoo.data.GoodsItem
import oooO0OOOoo.data.UserInfo

class MineNoneActivity : BaseActivity<ActivityMineNoneBinding>() {

    companion object {
        private const val TAG = "MineActivity"
        // 照片分辨率默认值
        private const val DEFAULT_PHOTO_RESOLUTION = "高清 2560*1920"
        // 水印方向默认值
        private const val DEFAULT_WATERMARK_ORIENTATION = "随屏幕旋转"
        // 网格线依然使用本地 key
        private const val KEY_GRID_LINE = "SETTING_GRID_LINE"
    }

    private lateinit var serviceConnector: CountdownServiceConnector
    private var countdownId: String = ""
    private var countdownInitialized: Boolean = false

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        AdManager.showHalfScreenAd("ad_mine_half",this)

        // 初始化版本文案
        val versionName = AppUtils.getAppVersionName(this)
        binding.tvVersion.text = "版本信息  V$versionName"
        LogUtil.d(TAG, "initView versionName=$versionName")

        // 读取本地配置初始化开关状态（相机设置）
        val burstMode = MMKVUtils.getBoolean(DataUtils.BURST_MODE, true)
        val saveOriginal = MMKVUtils.getBoolean(DataUtils.PRESERVE_BASE_IMAGE, false)
        val logoWatermark = MMKVUtils.getBoolean(DataUtils.RIGHT_LOGO, false)
        val shutterSound = MMKVUtils.getBoolean(DataUtils.PHOTO_SOUND, false)
        val gridLine = MMKVUtils.getBoolean(KEY_GRID_LINE, false)

        // 照片分辨率，若本地无值则写入默认值
        val savedPhotoResolution = MMKVUtils.getString(DataUtils.PHOTO_RESOLUTION)
        val photoResolution = if (savedPhotoResolution.isNullOrEmpty()) {
            LogUtil.d(TAG, "initView use default photoResolution=$DEFAULT_PHOTO_RESOLUTION")
            MMKVUtils.put(DataUtils.PHOTO_RESOLUTION, DEFAULT_PHOTO_RESOLUTION)
            DEFAULT_PHOTO_RESOLUTION
        } else {
            savedPhotoResolution
        }

        // 水印方向，若本地无值则写入默认值
        val savedWatermarkOrientation = MMKVUtils.getString(DataUtils.WATERMARK_DIRECTION)
        val watermarkOrientation = if (savedWatermarkOrientation.isNullOrEmpty()) {
            LogUtil.d(TAG, "initView use default watermarkOrientation=$DEFAULT_WATERMARK_ORIENTATION")
            MMKVUtils.put(DataUtils.WATERMARK_DIRECTION, DEFAULT_WATERMARK_ORIENTATION)
            DEFAULT_WATERMARK_ORIENTATION
        } else {
            savedWatermarkOrientation
        }

        binding.switchBurstMode.isChecked = burstMode
        binding.switchSaveOriginal.isChecked = saveOriginal
        binding.switchLogoWatermark.isChecked = logoWatermark
        binding.switchShutterSound.isChecked = shutterSound
        binding.switchGridLine.isChecked = gridLine
        binding.tvPhotoResolution.text = "$photoResolution >"
        binding.tvWatermarkOrientation.text = "$watermarkOrientation >"

        LogUtil.d(
            TAG,
            "initView burstMode=$burstMode saveOriginal=$saveOriginal logoWatermark=$logoWatermark shutterSound=$shutterSound gridLine=$gridLine photoResolution=$photoResolution watermarkOrientation=$watermarkOrientation"
        )
    }

    override fun initData() {

        AdManager.showHalfScreenAd("ad_mine_half",this)

    }

    override fun onStart() {
        super.onStart()
    }

    override fun observeData() {
    }

    override fun setListeners() {
        // 关闭按钮
        binding.ivClose.setOnClickListener {
            LogUtil.d(TAG, "click ivClose finish MineActivity")
            finish()
        }

        // 顶部登录区域
        binding.headerContainer.setOnClickListener {
            LogUtil.d(TAG, "click headerContainer to login")
            // 预留跳转登录页面
        }


        // 连拍模式开关
        binding.itemBurstMode.setOnClickListener {
            binding.switchBurstMode.isChecked = !binding.switchBurstMode.isChecked
        }
        binding.switchBurstMode.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchBurstMode checked=$isChecked")
            MMKVUtils.put(DataUtils.BURST_MODE, isChecked)
        }

        // 保存原图开关
        binding.itemSaveOriginal.setOnClickListener {
            binding.switchSaveOriginal.isChecked = !binding.switchSaveOriginal.isChecked
        }
        binding.switchSaveOriginal.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchSaveOriginal checked=$isChecked")
            MMKVUtils.put(DataUtils.PRESERVE_BASE_IMAGE, isChecked)
        }

        // 右下角 logo 水印
        binding.itemLogoWatermark.setOnClickListener {
            binding.switchLogoWatermark.isChecked = !binding.switchLogoWatermark.isChecked
        }
        binding.switchLogoWatermark.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchLogoWatermark checked=$isChecked")
            MMKVUtils.put(DataUtils.RIGHT_LOGO, isChecked)
        }

        // 拍照声音
        binding.itemShutterSound.setOnClickListener {
            binding.switchShutterSound.isChecked = !binding.switchShutterSound.isChecked
        }
        binding.switchShutterSound.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchShutterSound checked=$isChecked")
            MMKVUtils.put(DataUtils.PHOTO_SOUND, isChecked)
        }

        // 网格线
        binding.itemGridLine.setOnClickListener {
            binding.switchGridLine.isChecked = !binding.switchGridLine.isChecked
        }
        binding.switchGridLine.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchGridLine checked=$isChecked")
            MMKVUtils.put(KEY_GRID_LINE, isChecked)
        }

        // 照片分辨率
        binding.itemPhotoResolution.setOnClickListener {
            LogUtil.d(TAG, "click itemPhotoResolution current=${binding.tvPhotoResolution.text}")
            showResolutionDialog()
        }

        // 水印方向
        binding.itemWatermarkOrientation.setOnClickListener {
            LogUtil.d(TAG, "click itemWatermarkOrientation current=${binding.tvWatermarkOrientation.text}")
            showWatermarkOrientationDialog()
            // 预留后续弹出方向选择，选择后需要写回 DataUtils.WATERMARK_DIRECTION
        }

        // 关于我们
        binding.llAbout.setOnClickListener {
            LogUtil.d(TAG, "click itemContactUs")
            openAbout()
        }

        // 意见反馈
        binding.llOpinion.setOnClickListener {
            LogUtil.d(TAG, "click itemFeedback")
            // 预留跳转意见反馈
            openFeedback()
        }

        // 隐私声明
        binding.llPrivacy.setOnClickListener {
            LogUtil.d(TAG, "click itemPrivacy")
            // 预留跳转隐私声明
            openPrivacyPolicy()
        }
    }

    private fun showResolutionDialog() {
        val options = arrayOf("低清 (640*480)", "一般 (1600*1200)", "高清 (2560*1920)", "超清 (4160*3120)")
        val current = MMKVUtils.getString(DataUtils.PHOTO_RESOLUTION) ?: DEFAULT_PHOTO_RESOLUTION
        var checkedItem = options.indexOfFirst { it.contains(current.split(" ").last()) }
        if (checkedItem == -1) checkedItem = 2 // 默认高清

        XPopup.Builder(this)
            .isDestroyOnDismiss(true)
            .asCustom(
                IosChoicePopup(
                    context = this,
                    title = "照片分辨率",
                    options = options.toList(),
                    checkedIndex = checkedItem,
                    cancelText = "取消"
                ) { _, option ->
                    val selected = option.toString()
                    MMKVUtils.put(DataUtils.PHOTO_RESOLUTION, selected)
                    binding.tvPhotoResolution.text = "$selected >"
                    LogUtil.d(TAG, "Resolution changed to: $selected")
                }
            )
            .show()
    }

    private fun showWatermarkOrientationDialog() {
        val options = arrayOf("随屏幕旋转", "固定方向")
        val current =
            MMKVUtils.getString(DataUtils.WATERMARK_DIRECTION) ?: DEFAULT_WATERMARK_ORIENTATION
        val checkedItem = if (current.contains("固定")) 1 else 0

        XPopup.Builder(this)
            .isDestroyOnDismiss(true)
            .asCustom(
                IosChoicePopup(
                    context = this,
                    title = "水印方向",
                    options = options.toList(),
                    checkedIndex = checkedItem,
                    cancelText = "取消"
                ) { _, option ->
                    val selected = option.toString()
                    MMKVUtils.put(DataUtils.WATERMARK_DIRECTION, selected)
                    binding.tvWatermarkOrientation.text = "$selected >"
                    LogUtil.d(TAG, "Watermark orientation changed to: $selected")
                }
            )
            .show()
    }

    override fun showLoading() {
    }

    //投诉反馈
    private fun openFeedback() {
        FeedbackManager.intoNewFeedback(this)
    }

    //关于我们
    private fun openAbout() {
        FeedbackManager.intoAbout(this)
    }

    private fun openPrivacyPolicy() {
        // 跳转到隐私清单页面
        PrivacyManager.intoPrivacyList(this)
    }

    private fun checkForUpdates() {
        // 这里可以检查应用更新
        "暂无新版本".toast(this, Toast.LENGTH_SHORT)
    }

    /**
     * 获取用户id用于展示
     *
     * @return
     */
    private fun obtainUserId(): String = AndroidIdHelper.get8DigitAndroidId(this)


    override fun onDestroy() {
        super.onDestroy()
    }
}
