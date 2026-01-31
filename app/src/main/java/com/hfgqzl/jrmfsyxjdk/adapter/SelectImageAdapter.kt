package com.hfgqzl.jrmfsyxjdk.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import com.dream.baselib.utils.LogUtil
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.databinding.ItemSelectImageBinding
import com.hfgqzl.jrmfsyxjdk.splash.SelectImageActivity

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

            if (isMultiMode) {
                binding.ivCheck.visibility = android.view.View.VISIBLE
                val resId = if (item.isSelected) {
                    R.drawable.icon_image_select
                } else {
                    R.drawable.icon_image_unselect
                }
                binding.ivCheck.setImageResource(resId)
            } else {
                binding.ivCheck.visibility = android.view.View.GONE
            }
        }
    }
}