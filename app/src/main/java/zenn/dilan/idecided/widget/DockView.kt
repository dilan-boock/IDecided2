package zenn.dilan.idecided.widget

import android.content.Context
import android.graphics.PorterDuff
import android.util.AttributeSet
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import zenn.dilan.idecided.R

class DockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    var onSelect: ((Int) -> Unit)? = null

    private val columns = mutableListOf<LinearLayout>()
    private val icons = mutableListOf<ImageView>()
    private var current = 0

    private val items = listOf(
        context.getString(R.string.nav_home) to R.drawable.ic_dock_home,
        context.getString(R.string.nav_history) to R.drawable.ic_dock_idea,
        context.getString(R.string.nav_achievements) to R.drawable.ic_trophy,
        context.getString(R.string.settings) to R.drawable.ic_dock_settings
    )

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        val d = resources.displayMetrics.density
        val height = (40 * d).toInt()
        val size = (22 * d).toInt()
        items.forEachIndexed { index, (label, iconRes) ->
            val column = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 0)
                background = ContextCompat.getDrawable(context, R.drawable.dock_item_bg)
                isClickable = true
                isFocusable = true
                contentDescription = label
            }
            val icon = ImageView(context).apply {
                setImageResource(iconRes)
                contentDescription = label
            }
            column.addView(icon, LayoutParams(size, size))
            column.setOnClickListener { select(index) }
            addView(column, LayoutParams(0, height, 1f))
            columns.add(column)
            icons.add(icon)
        }
        select(0, animate = false)
    }

    fun select(index: Int, animate: Boolean = true) {
        current = index
        columns.forEachIndexed { i, column ->
            val selected = i == index
            column.isSelected = selected
            val icon = icons[i]
            val color = ContextCompat.getColor(context, if (selected) R.color.gold_soft else R.color.dim)
            icon.setColorFilter(color, PorterDuff.Mode.SRC_IN)
            if (animate) {
                icon.animate().cancel()
                if (selected) {
                    icon.alpha = 0.5f
                    icon.animate().alpha(1f).setDuration(220).start()
                } else {
                    icon.alpha = 1f
                }
            } else {
                icon.alpha = 1f
            }
        }
    }

    private fun select(index: Int) {
        if (index == current && onSelect == null) return
        select(index, animate = true)
        onSelect?.invoke(index)
    }
}
