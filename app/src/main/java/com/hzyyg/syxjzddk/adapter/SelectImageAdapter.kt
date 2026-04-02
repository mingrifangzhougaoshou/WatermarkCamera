package com.hzyyg.syxjzddk.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import com.dream.baselib.utils.LogUtil
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ItemSelectImageBinding
import com.hzyyg.syxjzddk.splash.SelectImageActivity
import java.util.Locale

class SelectImageAdapter(
    private val items: List<SelectImageActivity.AlbumImage>,
    private val onItemClick: (position: Int) -> Unit
) : RecyclerView.Adapter<SelectImageAdapter.ImageViewHolder>() {

    var isMultiMode: Boolean = false
    private val glideOptions = RequestOptions()
        .centerCrop()
        .override(300, 300) // 限制图片大小

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ImageViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val binding = ItemSelectImageBinding.inflate(inflater, parent, false)
        return ImageViewHolder(binding, onItemClick, glideOptions)
    }

    override fun onBindViewHolder(holder: ImageViewHolder, position: Int) {
        val item = items[position]
        holder.bind(item, isMultiMode, position)
    }

    override fun getItemCount(): Int {
        return items.size
    }

    override fun onViewRecycled(holder: ImageViewHolder) {
        super.onViewRecycled(holder)
        // 当 ViewHolder 被回收时，清除 Glide 的请求
        Glide.with(holder.itemView.context).clear(holder.binding.ivPhoto)
    }

    class ImageViewHolder(
        val binding: ItemSelectImageBinding,
        private val onItemClick: (position: Int) -> Unit,
        private val glideOptions: RequestOptions
    ) : RecyclerView.ViewHolder(binding.root) {

        init {
            binding.root.setOnClickListener {
                val pos = bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) {
                    LogUtil.d("SelectImageAdapter", "click item position=$pos")
                    onItemClick(pos)
                }
            }
        }

        fun bind(item: SelectImageActivity.AlbumImage, isMultiMode: Boolean, position: Int) {
            // 使用 Glide 加载图片，优化内存使用
            Glide.with(binding.root.context)
                .load(item.uri)
                .apply(glideOptions)
                .into(binding.ivPhoto)

            if (item.isVideo) {
                binding.tvVideoDuration.visibility = android.view.View.VISIBLE
                binding.tvVideoDuration.text = formatVideoDuration(item.durationMs)
            } else {
                binding.tvVideoDuration.visibility = android.view.View.GONE
            }

            if (isMultiMode) {
                binding.ivCheck.visibility = android.view.View.VISIBLE
                val resId = if (item.isSelected) {
                    R.drawable.tab2_icon_mini_yellowyes
                } else {
                    R.drawable.icon_image_unselect
                }
                binding.ivCheck.setImageResource(resId)
            } else {
                binding.ivCheck.visibility = android.view.View.GONE
            }
        }

        private fun formatVideoDuration(durationMs: Long): String {
            val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
            val hours = totalSec / 3600L
            val minutes = (totalSec % 3600L) / 60L
            val seconds = totalSec % 60L
            return if (hours > 0L) {
                String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
            }
        }
    }
}
