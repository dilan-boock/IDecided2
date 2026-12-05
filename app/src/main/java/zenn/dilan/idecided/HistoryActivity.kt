package zenn.dilan.idecided

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import zenn.dilan.idecided.model.EntryText
import zenn.dilan.idecided.model.ToolMeta
import zenn.dilan.idecided.model.Tools
import zenn.dilan.idecided.widget.DockView
import java.util.Calendar

class HistoryActivity : AppCompatActivity() {

    private var filterKind = -1

    override fun attachBaseContext(newBase: Context) {

        super.attachBaseContext(LocaleHelper.wrap(newBase))

    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)
        bind()

        findViewById<View>(R.id.back).setOnClickListener { finish() }
        findViewById<DockView>(R.id.dock)?.let { dock ->
            dock.select(1, animate = false)
            dock.onSelect = { index ->
                when (index) {
                    0 -> {
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    }
                    2 -> showAbout()
                    else -> Unit
                }
            }
        }
        findViewById<TextView>(R.id.month).text = android.text.format.DateFormat
            .format("LLLL yyyy", Calendar.getInstance()).toString().uppercase()

        val chips = intArrayOf(R.id.chipAll, R.id.chipThink, R.id.chipChance, R.id.chipFate)
        chips.forEachIndexed { index, id ->
            findViewById<TextView>(id).setOnClickListener {
                filterKind = index - 1
                updateChips(chips)
                renderList()
            }
        }
        updateChips(chips)
        renderList()
    }

    override fun onResume() {
        super.onResume()
        renderList()
        AwardBanner.check(this)
    }

    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, HistoryActivity::class.java))
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    internal fun bind() {
        renderList()
    }

    private fun showAbout() {
        val f = zenn.dilan.idecided.fragments.DialogFragmentInfo()
        f.arguments = Bundle().apply { putInt("buttonId", 0) }
        f.show(supportFragmentManager, "about")
    }

    fun updateChips(chips: IntArray) {
        chips.forEachIndexed { index, id ->
            val tv = findViewById<TextView>(id)
            val selected = index - 1 == filterKind
            tv.isSelected = selected
            tv.setTextColor(
                ContextCompat.getColor(this, if (selected) R.color.gold_soft else R.color.muted)
            )
        }
    }

    fun renderList() {
        val container = findViewById<LinearLayout>(R.id.list) ?: return
        container.removeAllViews()
        val where = if (filterKind < 0) null else ToolMeta.forKind(this, filterKind)
        val entries = zenn.dilan.idecided.model.Db.get(this).recent(200, where)
        findViewById<TextView>(R.id.count).text = "${entries.size} ${getString(R.string.records)}"

        if (entries.isEmpty()) {
            container.addView(TextView(this).apply {
                text = getString(R.string.no_decisions)
                setTextColor(ContextCompat.getColor(this@HistoryActivity, R.color.dim))
                textSize = 13f
                setPadding(0, (28 * resources.displayMetrics.density).toInt(), 0, 0)
            })
            return
        }

        entries.forEach { entry ->
            val d = resources.displayMetrics.density
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.TOP
                setPadding((2 * d).toInt(), (12 * d).toInt(), (2 * d).toInt(), (12 * d).toInt())
                isClickable = true
                setOnClickListener {
                    startActivity(
                        Intent(this@HistoryActivity, DecisionActivity::class.java)
                            .putExtra("entryId", entry.id)
                    )
                }
            }
            val meta = ToolMeta.list.firstOrNull { it.key == entry.tool }
            row.addView(TextView(this).apply {
                text = meta?.glyph ?: "\u2727"
                gravity = android.view.Gravity.CENTER
                includeFontPadding = false
                typeface = androidx.core.content.res.ResourcesCompat.getFont(this@HistoryActivity, R.font.rosarium)
                textSize = 14f
                background = ContextCompat.getDrawable(this@HistoryActivity, R.drawable.badge_bg)
                setTextColor(
                    ContextCompat.getColor(
                        this@HistoryActivity,
                        if (Tools.kindOf(entry.tool) == Tools.KIND_CHANCE) R.color.wine else R.color.gold
                    )
                )
            }, LinearLayout.LayoutParams((32 * d).toInt(), (32 * d).toInt()))

            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((11 * d).toInt(), 0, 0, 0)
            }
            texts.addView(TextView(this).apply {
                text = EntryText.title(this@HistoryActivity, entry)
                setTextColor(0xFFE3DCCB.toInt())
                textSize = 15f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            texts.addView(TextView(this).apply {
                val sub = if (meta != null) getString(meta.nameRes) + " · " + EntryText.body(this@HistoryActivity, entry).replace('\n', ' ')
                else entry.body
                text = sub
                setTextColor(ContextCompat.getColor(this@HistoryActivity, R.color.muted))
                textSize = 13f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, (2 * d).toInt(), 0, 0)
            })
            row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

            row.addView(TextView(this).apply {
                text = android.text.format.DateFormat.format("d MMM", entry.createdAt).toString()
                setTextColor(0xFF5A5346.toInt())
                textSize = 11f
                letterSpacing = 0.04f
                setPadding((6 * d).toInt(), (2 * d).toInt(), 0, 0)
            })
            container.addView(row)
            container.addView(View(this).apply {
                setBackgroundColor(0xFF211C15.toInt())
            }, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1
            ))
        }
    }
}
