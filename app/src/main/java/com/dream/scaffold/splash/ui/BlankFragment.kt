package com.dream.scaffold.splash.ui

import android.content.Intent
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.dream.baselib.base.BaseFragment
import com.dream.baselib.ext.setDebounceClickListener
import com.dream.baselib.ext.toast
import com.dream.baselib.utils.PermissionUtils
import com.dream.common.adn.AdManager
import com.dream.senalib.advanced_popup.CenterPermissionStatementPopup
import com.dream.senalib.advanced_popup.tools.quickShow
import com.hzyyg.syxjzddk.MainActivity
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.FragmentBlankBinding
import com.hzyyg.syxjzddk.splash.FormatConversionActivity
import com.hzyyg.syxjzddk.splash.PhotoCompressionActivity
import com.hzyyg.syxjzddk.splash.SelectImageActivity
import com.hzyyg.syxjzddk.utils.VipHelper

class BlankFragment : BaseFragment<FragmentBlankBinding>() {

    companion object {
        private const val TAG_MINE_REVIEW = "mine_review_fragment"
        private const val TAG_MINE_NORMAL = "mine_normal_fragment"
        private const val NAV_BAR_OCCUPIED_MIN_DP = 32
    }

    private var infoStreamLoaded = false
    private var isMineSelected = false
    private var originalBottomBarHeight = 0
    private var originalBottomBarPaddingBottom = 0
    private var originalBottomBarMarginBottom = 0
    private var originalHomeScrollPaddingBottom = 0

    override fun initView() {
        originalBottomBarHeight = binding.bottomBar.layoutParams.height
        originalBottomBarPaddingBottom = binding.bottomBar.paddingBottom
        originalBottomBarMarginBottom =
            (binding.bottomBar.layoutParams as? android.view.ViewGroup.MarginLayoutParams)?.bottomMargin
                ?: 0
        originalHomeScrollPaddingBottom = binding.homeScroll.paddingBottom
        ensureCameraTabCanOverflow()
        applySystemBarInsets()
        switchToHome()
    }

    override fun initData() {
        loadInfoStreamAd()
    }

    override fun setListeners() {
        binding.tabHome.setDebounceClickListener {
            switchToHome()
        }
        binding.ivTabCamera.setDebounceClickListener {
            openCameraWithMode(MainActivity.LAUNCH_MODE_PHOTO)
        }
        binding.tabMine.setDebounceClickListener {
            switchToMine()
        }

        binding.ivCardMainCamera.setDebounceClickListener {
            openCameraWithMode(MainActivity.LAUNCH_MODE_PHOTO)
        }
        binding.ivCardStitch.setDebounceClickListener {
            openCameraWithMode(MainActivity.LAUNCH_MODE_STITCH)
        }
        binding.ivCardVideo.setDebounceClickListener {
            openCameraWithMode(MainActivity.LAUNCH_MODE_VIDEO)
        }

        binding.cardFeature1.setDebounceClickListener {
            openFeatureSelectImage(min = 2, max = 9, type = "横向拼图")
        }
        binding.cardFeature2.setDebounceClickListener {
            openFeatureSelectImage(min = 2, max = 9, type = "长图拼接")
        }
        binding.cardFeature3.setDebounceClickListener {
            openFeatureSelectImage(min = 2, max = 9, type = "自由拼接")
        }
        binding.cardFeature4.setDebounceClickListener {
            openFeatureSelectImage(min = 1, max = 1, type = "九宫格")
        }
        binding.cardFeature5.setDebounceClickListener {
            openFormatConversion()
        }
        binding.cardFeature6.setDebounceClickListener {
            openPhotoCompression()
        }

        binding.cardTemplate1.setDebounceClickListener {
            openCameraWithModeAndWatermark(MainActivity.LAUNCH_MODE_PHOTO, 3)
        }
        binding.cardTemplate2.setDebounceClickListener {
            openCameraWithModeAndWatermark(MainActivity.LAUNCH_MODE_PHOTO, 10)
        }
        binding.cardTemplate3.setDebounceClickListener {
            openCameraWithModeAndWatermark(MainActivity.LAUNCH_MODE_PHOTO, 16)
        }
        binding.cardTemplate4.setDebounceClickListener {
            openCameraWithModeAndWatermark(MainActivity.LAUNCH_MODE_PHOTO, 21)
        }
    }

    override fun observeData() {
    }

    override fun showLoading() {
    }

    override fun onResume() {
        super.onResume()
        renderTabContent()
        if (!infoStreamLoaded) {
            loadInfoStreamAd()
        }
    }

    private fun loadInfoStreamAd() {
        val act = activity ?: return
        if (VipHelper.isMemberUser()) {
            infoStreamLoaded = false
            binding.flInfoStreamContainer.removeAllViews()
            binding.flInfoStreamContainer.visibility = View.GONE
            return
        }
        binding.flInfoStreamContainer.visibility = View.GONE
        infoStreamLoaded = AdManager.showInforStreamAd(
            "ad_home_info_stream",
            act,
            binding.flInfoStreamContainer
        ) { success ->
            binding.flInfoStreamContainer.visibility =
                if (success) View.VISIBLE else View.GONE
        }
        if (!infoStreamLoaded) {
            binding.flInfoStreamContainer.visibility = View.GONE
        }
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val navBarOccupiedBottom = resolveNavigationBarOccupiedBottom(insets)
            (binding.bottomBar.layoutParams as? android.view.ViewGroup.MarginLayoutParams)?.let { lp ->
                val targetBottomMargin = originalBottomBarMarginBottom + navBarOccupiedBottom
                val targetHeight = originalBottomBarHeight
                var changed = false
                if (lp.bottomMargin != targetBottomMargin) {
                    lp.bottomMargin = targetBottomMargin
                    changed = true
                }
                if (lp.height != targetHeight) {
                    lp.height = targetHeight
                    changed = true
                }
                if (changed) {
                    binding.bottomBar.layoutParams = lp
                }
            }
            binding.bottomBar.setPadding(
                binding.bottomBar.paddingLeft,
                binding.bottomBar.paddingTop,
                binding.bottomBar.paddingRight,
                originalBottomBarPaddingBottom
            )
            binding.homeScroll.setPadding(
                binding.homeScroll.paddingLeft,
                binding.homeScroll.paddingTop,
                binding.homeScroll.paddingRight,
                originalHomeScrollPaddingBottom
            )
            insets
        }
        binding.root.requestApplyInsets()
    }

    /**
     * 获取底部导航栏实际占位（像素）：
     * - 仅当占位达到“典型三键导航高度”时才生效
     * - 过滤手势导航下较小的系统手势保留区
     */
    private fun resolveNavigationBarOccupiedBottom(insets: WindowInsetsCompat): Int {
        val bottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
        val minPx = (resources.displayMetrics.density * NAV_BAR_OCCUPIED_MIN_DP).toInt()
        return if (bottom >= minPx) bottom else 0
    }

    private fun ensureCameraTabCanOverflow() {
        var current: View? = binding.ivTabCamera
        while (current != null) {
            val parent = current.parent as? ViewGroup ?: break
            parent.clipChildren = false
            parent.clipToPadding = false
            current = parent
        }
    }

    private fun applyTabSelectedState(isMineSelected: Boolean) {
        this.isMineSelected = isMineSelected
        binding.ivTabHome.setImageResource(
            if (isMineSelected) R.drawable.tab_icon_home_unchecked
            else R.drawable.tab_icon_home_checked
        )
        binding.ivTabMine.setImageResource(
            if (isMineSelected) R.drawable.tab_icon_my_checked
            else R.drawable.tab_icon_my_unchecked
        )
        binding.tvTabHome.setTextColor(
            Color.parseColor(if (isMineSelected) "#C0C0C0" else "#333333")
        )
        binding.tvTabMine.setTextColor(
            Color.parseColor(if (isMineSelected) "#333333" else "#C0C0C0")
        )
    }

    private fun switchToHome() {
        applyTabSelectedState(isMineSelected = false)
        renderTabContent()
    }

    private fun switchToMine() {
        applyTabSelectedState(isMineSelected = true)
        ensureMineFragmentLoaded()
        renderTabContent()
    }

    private fun renderTabContent() {
        binding.homeScroll.visibility = if (isMineSelected) View.GONE else View.VISIBLE
        binding.mineContainer.visibility = if (isMineSelected) View.VISIBLE else View.GONE
    }

    private fun ensureMineFragmentLoaded() {
        val targetTag = if (AdManager.isReviewMode()) TAG_MINE_REVIEW else TAG_MINE_NORMAL
        val existing = childFragmentManager.findFragmentByTag(targetTag)
        if (existing != null) {
            return
        }
        val fragment: Fragment = if (AdManager.isReviewMode()) {
            MineNoneTabFragment()
        } else {
            MineTabFragment()
        }
        childFragmentManager.beginTransaction()
            .replace(R.id.mineContainer, fragment, targetTag)
            .commitAllowingStateLoss()
    }

    private fun openCameraWithMode(mode: String) {
        try {
            val intent = Intent(requireContext(), MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_LAUNCH_MODE, mode)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "打开拍摄页失败", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openCameraWithModeAndWatermark(mode: String, watermarkMode: Int) {
        try {
            val intent = Intent(requireContext(), MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_LAUNCH_MODE, mode)
                putExtra(MainActivity.EXTRA_WATERMARK_MODE, watermarkMode)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "打开拍摄页失败", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openFeatureSelectImage(min: Int, max: Int, type: String) {
        val context = requireContext()
        if (PermissionUtils.isGrantedPermission(
                context,
                PermissionUtils.PermissionType.READ_MEDIA_IMAGES
            )
        ) {
            startActivity(Intent(context, SelectImageActivity::class.java).apply {
                putExtra(SelectImageActivity.EXTRA_MIN_SELECT, min)
                putExtra(SelectImageActivity.EXTRA_MAX_SELECT, max)
                putExtra(SelectImageActivity.EXTRA_TYPE_SELECT, type)
            })
            return
        }
        CenterPermissionStatementPopup(context, R.layout.pop_permission_pop).apply {
            setOnConfirmClickListener {
                PermissionUtils.requestReadMediaImagesPermission(context) { isApply ->
                    if (isApply) {
                        startActivity(Intent(context, SelectImageActivity::class.java).apply {
                            putExtra(SelectImageActivity.EXTRA_MIN_SELECT, min)
                            putExtra(SelectImageActivity.EXTRA_MAX_SELECT, max)
                            putExtra(SelectImageActivity.EXTRA_TYPE_SELECT, type)
                        })
                    } else {
                        "未获得相册读取权限，无法加载图片".toast()
                    }
                }
            }
        }.quickShow(context)
    }

    private fun openFormatConversion() {
        val context = requireContext()
        if (PermissionUtils.isGrantedPermission(
                context,
                PermissionUtils.PermissionType.READ_MEDIA_IMAGES
            )
        ) {
            startActivity(Intent(context, FormatConversionActivity::class.java))
            return
        }
        CenterPermissionStatementPopup(context, R.layout.pop_permission_pop).apply {
            setOnConfirmClickListener {
                PermissionUtils.requestReadMediaImagesPermission(context) { isApply ->
                    if (isApply) {
                        startActivity(Intent(context, FormatConversionActivity::class.java))
                    } else {
                        "未获得相册读取权限，无法加载图片".toast()
                    }
                }
            }
        }.quickShow(context)
    }

    private fun openPhotoCompression() {
        val context = requireContext()
        if (PermissionUtils.isGrantedPermission(
                context,
                PermissionUtils.PermissionType.READ_MEDIA_IMAGES
            )
        ) {
            startActivity(Intent(context, PhotoCompressionActivity::class.java))
            return
        }
        CenterPermissionStatementPopup(context, R.layout.pop_permission_pop).apply {
            setOnConfirmClickListener {
                PermissionUtils.requestReadMediaImagesPermission(context) { isApply ->
                    if (isApply) {
                        startActivity(Intent(context, PhotoCompressionActivity::class.java))
                    } else {
                        "未获得相册读取权限，无法加载图片".toast()
                    }
                }
            }
        }.quickShow(context)
    }
}
