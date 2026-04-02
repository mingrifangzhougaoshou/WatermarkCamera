package com.hzyyg.syxjzddk.pop

import android.content.Context
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.hzyyg.syxjzddk.R
import com.dream.baselib.utils.LogUtil
import com.lxj.xpopup.core.BottomPopupView

class PaiBanPop(
    context: Context,
    private val onLayoutSelected: (columns: Int) -> Unit,
    private val onAutoCountChanged: (count: Int) -> Unit,
    private val initialColumns: Int,
    private val initialAutoCount: Int,
    private val alreadyShotCount: Int
) : BottomPopupView(context) {

    private var currentColumns: Int = initialColumns
    private var currentAutoCount: Int = initialAutoCount

    companion object {
        private const val TAG = "PaiBanPop"
    }

    override fun getImplLayoutId(): Int {
        return R.layout.pop_pai_ban
    }

    override fun onCreate() {
        super.onCreate()
        val tvClose = findViewById<ImageView>(R.id.tvStitchLayoutClose)
        val llSingle = findViewById<LinearLayout>(R.id.llStitchPatternSingle)
        val llDouble = findViewById<LinearLayout>(R.id.llStitchPatternDouble)
        val llTriple = findViewById<LinearLayout>(R.id.llStitchPatternTriple)
        val llQuad = findViewById<LinearLayout>(R.id.llStitchPatternQuad)
        val ivSingle = findViewById<ImageView>(R.id.viewStitchPatternSingle)
        val ivDouble = findViewById<ImageView>(R.id.viewStitchPatternDouble)
        val ivTriple = findViewById<ImageView>(R.id.viewStitchPatternTriple)
        val ivQuad = findViewById<ImageView>(R.id.viewStitchPatternQuad)
        val tvSingle = findViewById<TextView>(R.id.tvStitchPatternSingle)
        val tvDouble = findViewById<TextView>(R.id.tvStitchPatternDouble)
        val tvTriple = findViewById<TextView>(R.id.tvStitchPatternTriple)
        val tvQuad = findViewById<TextView>(R.id.tvStitchPatternQuad)
        val tvAutoMinus = findViewById<ImageView>(R.id.tvStitchAutoMinus)
        val tvAutoPlus = findViewById<ImageView>(R.id.tvStitchAutoPlus)
        val tvAutoCount = findViewById<TextView>(R.id.tvStitchAutoCount)

        tvAutoCount.text = currentAutoCount.toString()
        fun updateAutoCountUi() {
            tvAutoCount.text = currentAutoCount.toString()
            val canMinus = currentAutoCount > 2
            val canPlus = currentAutoCount < 20
            tvAutoMinus.setImageResource(if (canMinus) R.drawable.tab2_icon_dec else R.drawable.tab2_icon_nodec)
            tvAutoPlus.setImageResource(if (canPlus) R.drawable.tab2_icon_add else R.drawable.tab2_icon_noadd)
            tvAutoMinus.isEnabled = canMinus
            tvAutoPlus.isEnabled = canPlus
        }
        updateAutoCountUi()

        fun updatePatternUi() {
            val singleSelected = currentColumns == 1
            val doubleSelected = currentColumns == 2
            val tripleSelected = currentColumns == 3
            val quadSelected = currentColumns == 4

            ivSingle.setImageResource(if (singleSelected) R.drawable.icon_bpbp_1_select else R.drawable.icon_bpbp_1)
            ivDouble.setImageResource(if (doubleSelected) R.drawable.icon_bpbp_2_select else R.drawable.icon_bpbp_2)
            ivTriple.setImageResource(if (tripleSelected) R.drawable.icon_bpbp_3_select else R.drawable.icon_bpbp_3)
            ivQuad.setImageResource(if (quadSelected) R.drawable.icon_bpbp_4_select else R.drawable.icon_bpbp_4)

            ivSingle.background = null
            ivDouble.background = null
            ivTriple.background = null
            ivQuad.background = null
        }

        updatePatternUi()

        fun selectColumns(columns: Int) {
            currentColumns = columns
            val baseCount = columns * 3
            val adjustedCount =
                if (alreadyShotCount >= baseCount) {
                    alreadyShotCount + 1
                } else {
                    baseCount
                }
            currentAutoCount = adjustedCount.coerceIn(2, 20)
            updateAutoCountUi()
            updatePatternUi()
            LogUtil.d(
                TAG,
                "selectColumns columns=$columns baseCount=$baseCount alreadyShot=$alreadyShotCount autoCount=$currentAutoCount"
            )
            onLayoutSelected(columns)
            onAutoCountChanged(currentAutoCount)
        }

        llSingle.setOnClickListener {
            selectColumns(1)
        }
        llDouble.setOnClickListener {
            selectColumns(2)
        }
        llTriple.setOnClickListener {
            selectColumns(3)
        }
        llQuad.setOnClickListener {
            selectColumns(4)
        }

        tvAutoMinus.setOnClickListener {
            if (currentAutoCount > 2) {
                currentAutoCount -= 1
                updateAutoCountUi()
                onAutoCountChanged(currentAutoCount)
            }
        }

        tvAutoPlus.setOnClickListener {
            if (currentAutoCount < 20) {
                currentAutoCount += 1
                updateAutoCountUi()
                onAutoCountChanged(currentAutoCount)
            }
        }

        tvClose.setOnClickListener {
            dismiss()
        }
    }

    override fun doAfterShow() {
        super.doAfterShow()
        val decorView = this.hostWindow?.decorView
        decorView?.apply {
            ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
                val system = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                this@PaiBanPop.setPadding(
                    system.left,
                    0,
                    system.right,
                    system.bottom
                )
                insets
            }
            requestApplyInsets()
        }
    }

}
