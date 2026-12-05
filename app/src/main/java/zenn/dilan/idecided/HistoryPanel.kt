package zenn.dilan.idecided

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import zenn.dilan.idecided.model.Db
import zenn.dilan.idecided.model.EntryText
import zenn.dilan.idecided.model.Entry
import zenn.dilan.idecided.model.ToolMeta
import zenn.dilan.idecided.model.Tools
import java.util.Calendar

class HistoryPanel(
    private val activity: AppCompatActivity,
    private val include: View,
    private val onOpenEntry: (Long) -> Unit
) {

    private var filterKind = -1

    private val panelRoot: View get() = include as? View ?: include

    fun attach() {

        val chips = intArrayOf(R.id.chipAll, R.id.chipThink, R.id.chipChance, R.id.chipFate)
        chips.forEachIndexed { index, id ->
            panelRoot.findViewById<TextView>(id).setOnClickListener {
                filterKind = index - 1
                updateChips(chips)
                renderList()
            }
        }
        updateChips(chips)
        renderList()
    }

    fun render() {
        renderList()
    }

    private fun updateChips(chips: IntArray) {
        chips.forEachIndexed { index, id ->
            val tv = panelRoot.findViewById<TextView>(id)
            val selected = index - 1 == filterKind
            tv.isSelected = selected
            tv.setTextColor(
                ContextCompat.getColor(activity, if (selected) R.color.gold_soft else R.color.muted)
            )
        }
    }

    private fun renderList() {
        val container = panelRoot.findViewById<LinearLayout>(R.id.list) ?: return
        container.removeAllViews()
        val where = if (filterKind < 0) null else ToolMeta.forKind(activity, filterKind)
        val entries = Db.get(activity).recent(200, where)
        panelRoot.findViewById<TextView>(R.id.count).text = "${entries.size} ${activity.getString(R.string.records)}"

        if (entries.isEmpty()) {
            container.addView(TextView(activity).apply {
                text = activity.getString(R.string.no_decisions)
                setTextColor(ContextCompat.getColor(activity, R.color.dim))
                textSize = 13f
                setPadding(0, (28 * activity.resources.displayMetrics.density).toInt(), 0, 0)
            })
            return
        }

        entries.forEach { entry -> container.addView(row(entry)) }
    }

    private fun row(entry: Entry): View {
        val d = activity.resources.displayMetrics.density
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.TOP
            setPadding((2 * d).toInt(), (12 * d).toInt(), (2 * d).toInt(), (12 * d).toInt())
            isClickable = true
            setOnClickListener { onOpenEntry(entry.id) }
        }
        val meta = ToolMeta.list.firstOrNull { it.key == entry.tool }
        val kind = Tools.kindOf(entry.tool)
        val iconRes = when (kind) {
            Tools.KIND_THINK -> R.drawable.ic_kind_think
            Tools.KIND_CHANCE -> R.drawable.ic_kind_dice
            else -> R.drawable.ic_kind_fate
        }
        val badge = android.widget.FrameLayout(activity).apply {
            background = ContextCompat.getDrawable(activity, R.drawable.badge_bg)
        }
        badge.addView(android.widget.ImageView(activity).apply {
            setImageResource(iconRes)
            contentDescription = meta?.let { activity.getString(it.nameRes) }
            setColorFilter(
                ContextCompat.getColor(activity, if (kind == Tools.KIND_CHANCE) R.color.wine else R.color.gold),
                android.graphics.PorterDuff.Mode.SRC_IN
            )
            val pad = (6 * d).toInt()
            setPadding(pad, pad, pad, pad)
        })
        row.addView(badge, LinearLayout.LayoutParams((32 * d).toInt(), (32 * d).toInt()))

        val texts = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((11 * d).toInt(), 0, 0, 0)
        }
        texts.addView(TextView(activity).apply {
            text = EntryText.title(activity, entry)
            setTextColor(0xFFE3DCCB.toInt())
            textSize = 15f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        texts.addView(TextView(activity).apply {
            val sub = if (meta != null) activity.getString(meta.nameRes) + " · " + EntryText.body(activity, entry).replace('\n', ' ')
            else entry.body
            text = sub
            setTextColor(ContextCompat.getColor(activity, R.color.muted))
            textSize = 13f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, (2 * d).toInt(), 0, 0)
        })
        row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        row.addView(TextView(activity).apply {
            text = android.text.format.DateFormat.format("d MMM", entry.createdAt).toString()
            setTextColor(0xFF5A5346.toInt())
            textSize = 11f
            letterSpacing = 0.04f
            setPadding((6 * d).toInt(), (2 * d).toInt(), 0, 0)
        })
        return row
    }
}
