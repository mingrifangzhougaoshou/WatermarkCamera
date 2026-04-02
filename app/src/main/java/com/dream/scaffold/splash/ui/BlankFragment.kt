package com.dream.scaffold.splash.ui

import android.content.Intent
import android.widget.Toast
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
import com.hzyyg.syxjzddk.splash.MineActivity
import com.hzyyg.syxjzddk.splash.MineNoneActivity
import com.hzyyg.syxjzddk.splash.PhotoCompressionActivity
import com.hzyyg.syxjzddk.splash.SelectImageActivity

class BlankFragment : BaseFragment<FragmentBlankBinding>() {
    override fun initView() {
        applyTabSelectedState(isMineSelected = false)
    }

    override fun initData() {
    }

    override fun setListeners() {
        binding.tabHome.setDebounceClickListener {
            applyTabSelectedState(isMineSelected = false)
        }
        binding.ivTabCamera.setDebounceClickListener {
            openCameraWithMode(MainActivity.LAUNCH_MODE_PHOTO)
        }
        binding.tabMine.setDebounceClickListener {
            applyTabSelectedState(isMineSelected = true)
            if (AdManager.isReviewMode()) {
                startActivity(Intent(requireContext(), MineNoneActivity::class.java))
            } else {
                startActivity(Intent(requireContext(), MineActivity::class.java))
            }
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

        // 六个特色功能：按 BeautyCamera 的顺序映射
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
        applyTabSelectedState(isMineSelected = false)
    }

    private fun applyTabSelectedState(isMineSelected: Boolean) {
        binding.ivTabHome.setImageResource(
            if (isMineSelected) com.hzyyg.syxjzddk.R.drawable.tab_icon_home_unchecked
            else com.hzyyg.syxjzddk.R.drawable.tab_icon_home_checked
        )
        binding.ivTabMine.setImageResource(
            if (isMineSelected) com.hzyyg.syxjzddk.R.drawable.tab_icon_my_checked
            else com.hzyyg.syxjzddk.R.drawable.tab_icon_my_unchecked
        )
        binding.tvTabHome.setTextColor(
            android.graphics.Color.parseColor(if (isMineSelected) "#C0C0C0" else "#333333")
        )
        binding.tvTabMine.setTextColor(
            android.graphics.Color.parseColor(if (isMineSelected) "#333333" else "#C0C0C0")
        )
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
