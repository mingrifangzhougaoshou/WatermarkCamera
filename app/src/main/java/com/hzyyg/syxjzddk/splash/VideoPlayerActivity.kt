package com.hzyyg.syxjzddk.splash

import android.media.MediaPlayer
import android.net.Uri
import android.view.View
import android.widget.FrameLayout
import android.widget.MediaController
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.toast
import com.hzyyg.syxjzddk.databinding.ActivityVideoPlayerBinding

class VideoPlayerActivity : BaseActivity<ActivityVideoPlayerBinding>() {

    companion object {
        const val EXTRA_VIDEO_URI = "extra_video_uri"
    }

    private var mediaController: MediaController? = null

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        binding.ivBack.setOnClickListener { finish() }
        val uriString = intent.getStringExtra(EXTRA_VIDEO_URI).orEmpty()
        if (uriString.isBlank()) {
            "视频地址无效".toast()
            finish()
            return
        }
        val uri = Uri.parse(uriString)
        mediaController = MediaController(this).apply {
            setAnchorView(binding.videoView)
        }
        binding.videoView.setMediaController(mediaController)
        binding.videoView.setVideoURI(uri)
        binding.videoView.setOnPreparedListener { mp: MediaPlayer ->
            mp.isLooping = false
            adjustVideoViewSize(mp.videoWidth, mp.videoHeight)
            binding.videoView.start()
        }
        binding.videoView.setOnErrorListener { _, _, _ ->
            "视频播放失败".toast()
            true
        }
    }

    override fun initData() {}
    override fun observeData() {}
    override fun setListeners() {}
    override fun showLoading() {}

    override fun onPause() {
        super.onPause()
        if (binding.videoView.isPlaying) {
            binding.videoView.pause()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        binding.videoView.stopPlayback()
    }

    private fun adjustVideoViewSize(videoWidth: Int, videoHeight: Int) {
        val container = binding.flVideoContainer
        if (videoWidth <= 0 || videoHeight <= 0) {
            return
        }
        container.post {
            val containerWidth = container.width
            val containerHeight = container.height
            if (containerWidth <= 0 || containerHeight <= 0) {
                return@post
            }

            val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
            val containerRatio = containerWidth.toFloat() / containerHeight.toFloat()

            val targetWidth: Int
            val targetHeight: Int
            if (videoRatio > containerRatio) {
                targetWidth = containerWidth
                targetHeight = (containerWidth / videoRatio).toInt()
            } else {
                targetHeight = containerHeight
                targetWidth = (containerHeight * videoRatio).toInt()
            }

            val lp = binding.videoView.layoutParams as FrameLayout.LayoutParams
            lp.width = targetWidth.coerceAtLeast(1)
            lp.height = targetHeight.coerceAtLeast(1)
            lp.gravity = android.view.Gravity.CENTER
            binding.videoView.layoutParams = lp
            binding.videoView.requestLayout()
        }
    }
}
