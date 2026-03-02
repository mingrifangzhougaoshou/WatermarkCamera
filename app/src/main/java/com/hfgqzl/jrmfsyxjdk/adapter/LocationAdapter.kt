package com.hfgqzl.jrmfsyxjdk.adapter

import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.viewholder.BaseViewHolder
import com.dream.baselib.utils.LogUtil
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.entry.LocationItem

class LocationAdapter(
    private val onFavoriteClick: ((LocationItem, Int) -> Unit)? = null
) : BaseQuickAdapter<LocationItem, BaseViewHolder>(R.layout.item_location) {

    companion object {
        private const val TAG = "LocationAdapter"
    }

    private var selectedIndex: Int = -1
    private var selectedKey: String? = null
    private val favoriteItems = mutableListOf<LocationItem>()

    private fun buildKey(item: LocationItem): String {
        return "${item.title.trim()}|${item.subTitle.trim()}"
    }

    fun setSelectedIndex(index: Int) {
        selectedIndex = index
        selectedKey = if (index in data.indices) buildKey(data[index]) else null
        LogUtil.d(TAG, "setSelectedIndex index=$index")
        notifyDataSetChanged()
    }

    fun setSelectedLocation(item: LocationItem?) {
        selectedKey = item?.let { buildKey(it) }
        selectedIndex = -1
        LogUtil.d(TAG, "setSelectedLocation key=$selectedKey")
        notifyDataSetChanged()
    }

    fun updateFavorites(favorites: List<LocationItem>) {
        favoriteItems.clear()
        favoriteItems.addAll(favorites)
        LogUtil.d(TAG, "updateFavorites size=${favoriteItems.size}")
        notifyDataSetChanged()
    }

    override fun convert(holder: BaseViewHolder, item: LocationItem) {
        val tvTitle = holder.getView<TextView>(R.id.tv_title)
        val tvSubTitle = holder.getView<TextView>(R.id.tv_sub_title)
        val ivSelected = holder.getView<ImageView>(R.id.iv_selected)
        val ivFavorite = holder.getView<ImageView>(R.id.iv_favorite)
        tvTitle.text = item.title
        tvSubTitle.text = item.subTitle

        val position = holder.bindingAdapterPosition
        val isSelected = when {
            selectedKey != null -> buildKey(item) == selectedKey
            else -> position == selectedIndex
        }
        ivSelected.visibility = if (isSelected) View.VISIBLE else View.INVISIBLE

        val isFavorite = favoriteItems.any {
            it.title == item.title && it.subTitle == item.subTitle
        }
        val favoriteColor = if (isFavorite) {
            ContextCompat.getColor(context, R.color.color_288DFF)
        } else {
            ContextCompat.getColor(context, R.color.color_999999)
        }
        ivFavorite.setColorFilter(favoriteColor)

        ivFavorite.setOnClickListener {
            val clickPosition = holder.adapterPosition
            if (clickPosition >= 0) {
                LogUtil.d(TAG, "click iv_favorite position=$clickPosition title=${item.title}")
                onFavoriteClick?.invoke(item, clickPosition)
            }
        }
    }
}
