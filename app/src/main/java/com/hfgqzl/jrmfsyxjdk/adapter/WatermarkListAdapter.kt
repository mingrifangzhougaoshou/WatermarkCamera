package com.hfgqzl.jrmfsyxjdk.adapter

import android.view.View
import android.widget.ImageView
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.viewholder.BaseViewHolder
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.entry.StatusItem

class WatermarkListAdapter : BaseQuickAdapter<StatusItem, BaseViewHolder>(R.layout.item_watermark_edit) {

    // 当前选中的水印项 id
    private var selectedId: Int = -1

    init {
        // 注册子 View 点击事件，支持编辑按钮单独点击
        addChildClickViewIds(R.id.iv_edit)
    }

    fun setSelectedId(id: Int) {
        selectedId = id
        notifyDataSetChanged()
    }

    override fun convert(holder: BaseViewHolder, item: StatusItem) {
        val ivCover = holder.getView<ImageView>(R.id.iv_cover)
        val ivEdit = holder.getView<ImageView>(R.id.iv_edit)
        val rootView = holder.getView<View>(R.id.main)
        ivCover.setImageResource(item.iconRes)
        val isSelected = item.id == selectedId
        if (isSelected) {
            rootView.setBackgroundResource(R.drawable.shape_blue_line_10)
            ivEdit.visibility = View.VISIBLE
        } else {
            rootView.setBackgroundResource(0)
            ivEdit.visibility = View.GONE
        }
    }
}
