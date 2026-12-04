package zenn.dilan.idecided

import android.content.Intent
import android.content.Context
import android.os.Bundle
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import zenn.dilan.idecided.fragments.DialogFragmentInfo
import zenn.dilan.idecided.widget.DockView
import zenn.dilan.idecided.model.Daily
import zenn.dilan.idecided.model.Db
import zenn.dilan.idecided.model.Entry
import zenn.dilan.idecided.model.Tarot
import zenn.dilan.idecided.model.ToolMeta
import zenn.dilan.idecided.model.Tools
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private companion object {
        const val TAB_HOME = 0
        const val TAB_HISTORY = 1
        const val TAB_SETTINGS = 2
    }

    private val dateFormat: SimpleDateFormat by lazy {
        SimpleDateFormat("d MMM HH:mm", Locale("ru"))
    }

    override fun attachBaseContext(newBase: Context) {

        super.attachBaseContext(LocaleHelper.wrap(newBase))

    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(0, bars.top, 0, 0)
            insets
        }

        findViewById<TextView>(R.id.sub).text =
            SimpleDateFormat("EEEE, d MMMM", Locale("ru")).format(Date()) + " · " + getString(R.string.today_sub)

        findViewById<TextView>(R.id.language).setOnClickListener { toggleLanguage() }

        buildToolsGrid()
        buildDock()
        renderDayCard()
        renderLuck()
        renderRecent()
        if (tab == TAB_HISTORY) showTab(TAB_HISTORY, animate = false)
    }

    override fun onResume() {
        super.onResume()
        renderRecent()
        renderDayCard()
        renderLuck()
    }

    private fun toggleLanguage() {
        val next = if (Prefs.language(this) == "en") "ru" else "en"
        Prefs.setLanguage(this, next)
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun buildToolsGrid() {
        val grid = findViewById<GridLayout>(R.id.toolsGrid)
        grid.removeAllViews()
        val density = resources.displayMetrics.density
        val gap = (8 * density).toInt()
        val cardW = (resources.displayMetrics.widthPixels - (16 * 2 * density).toInt() - gap) / 2
        val cardH = (96 * density).toInt()

        ToolMeta.list.forEachIndexed { index, meta ->
            val chance = Tools.kindOf(meta.key) == Tools.KIND_CHANCE
            val cell = FrameLayout(this).apply {
                background = ContextCompat.getDrawable(this@MainActivity, R.drawable.mini_bg)
                isClickable = true
                isFocusable = true
                setOnClickListener { openTool(meta.key) }
            }

            cell.addView(View(this).apply {
                background = ContextCompat.getDrawable(
                    this@MainActivity,
                    if (chance) R.drawable.edge_wine else R.drawable.edge_gold
                )
            }, FrameLayout.LayoutParams(
                (2 * density).toInt(),
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.START
            ))

            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(
                    (10 * density).toInt(), (6 * density).toInt(),
                    (10 * density).toInt(), (6 * density).toInt()
                )
            }
            content.addView(TextView(this).apply {
                text = getString(meta.kindRes).uppercase()
                textSize = 14f
                letterSpacing = 0.12f
                isSingleLine = true
                ellipsize = android.text.TextUtils.TruncateAt.END
                setTextColor(if (chance) 0xFF9A5560.toInt() else 0xFF7D6A35.toInt())
            })

            content.addView(TextView(this).apply {
                text = getString(meta.nameRes)
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                textSize = 24f
                includeFontPadding = false
                letterSpacing = 0.02f
                setLineSpacing(0f, 1.2f)
                typeface = androidx.core.content.res.ResourcesCompat.getFont(this@MainActivity, R.font.rosarium)
                setTextColor(0xFFEDE6D5.toInt())
                setPadding(0, (4 * density).toInt(), 0, 0)
            })

            cell.addView(content, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))

            val lp = GridLayout.LayoutParams().apply {
                width = cardW.toInt()
                height = cardH
                setMargins(
                    if (index % 2 == 0) 0 else gap, if (index >= 2) gap else 0,
                    0, 0
                )
            }
            grid.addView(cell, lp)
        }
    }

    private var historyPanel: HistoryPanel? = null
    private var lastDayCard = 1
    private var tab = TAB_HOME

    private fun buildDock() {
        val dock = findViewById<DockView>(R.id.dock) ?: return
        dock.onSelect = { index ->
            when (index) {
                1 -> showTab(TAB_HISTORY)
                2 -> showTab(TAB_SETTINGS)
                else -> showTab(TAB_HOME)
            }
        }
        showTab(tab, animate = false)
    }

    private fun showTab(index: Int, animate: Boolean = true) {
        tab = index
        val home = findViewById<View>(R.id.scroll)
        val history = findViewById<View>(R.id.historyPanel)
        val settings = findViewById<View>(R.id.settingsPanel)
        if (home == null || history == null || settings == null) return
        home.visibility = if (index == TAB_HOME) View.VISIBLE else View.GONE
        history.visibility = if (index == TAB_HISTORY) View.VISIBLE else View.GONE
        settings.visibility = if (index == TAB_SETTINGS) View.VISIBLE else View.GONE
        if (index == TAB_HISTORY) {
            if (historyPanel == null) {
                historyPanel = HistoryPanel(this, history) { id -> openEntry(id) }.also { it.attach() }
            } else historyPanel?.render()
        } else if (index == TAB_SETTINGS) {
            renderSettings()
        } else {
            renderRecent()
        }
        findViewById<DockView>(R.id.dock)?.select(index, animate = animate)
        if (animate) {
            (if (index == TAB_HOME) home else history).let { v ->
                v.alpha = 0f
                v.animate().alpha(1f).setDuration(180).start()
            }
        }
    }


    private fun renderSettings() {
        val d = resources.displayMetrics.density
        val sound = findViewById<TextView>(R.id.setSound)
        val ru = findViewById<TextView>(R.id.setRu)
        val en = findViewById<TextView>(R.id.setEn)
        val muted = Sound.isMuted(this)
        sound.text = getString(if (muted) R.string.sound_off_label else R.string.sound_on_label)
        sound.isSelected = !muted
        sound.setTextColor(ContextCompat.getColor(this, if (muted) R.color.muted else R.color.gold_soft))
        sound.setOnClickListener {
            Sound.setMuted(this, !Sound.isMuted(this))
            renderSettings()
        }
        val lang = Prefs.language(this)
        ru.isSelected = lang != "en"
        en.isSelected = lang == "en"
        ru.setTextColor(ContextCompat.getColor(this, if (ru.isSelected) R.color.gold_soft else R.color.muted))
        en.setTextColor(ContextCompat.getColor(this, if (en.isSelected) R.color.gold_soft else R.color.muted))
        ru.setOnClickListener { if (Prefs.language(this) != "ru") toggleLanguage() }
        en.setOnClickListener { if (Prefs.language(this) != "en") toggleLanguage() }
    }

    private fun openEntry(id: Long) {
        startActivity(Intent(this, DecisionActivity::class.java).putExtra("entryId", id))
    }
    private fun renderDayCard() {
        val image = findViewById<ImageView>(R.id.dayCardImage)
        val title = findViewById<TextView>(R.id.dayCardTitle)
        val textView = findViewById<TextView>(R.id.dayCardText)
        val button = findViewById<TextView>(R.id.dayCardOpen)
        val cardView = findViewById<View>(R.id.dayCard)

        val streak = Daily.streak(this)
        val streakRow = findViewById<View>(R.id.dayCardStreakRow)
        val streakText = findViewById<TextView>(R.id.dayCardStreak)
        if (streak > 1) {
            streakRow.visibility = View.VISIBLE
            streakText.visibility = View.VISIBLE
            streakText.text = getString(R.string.streak_format, streak)
        } else {
            streakRow.visibility = View.GONE
            streakText.visibility = View.GONE
        }

        val saved = Daily.savedCard(this)
        if (saved == null) {
            image.setImageResource(R.drawable.shirt1)
            title.text = getString(R.string.card_of_day)
            textView.text = getString(R.string.day_card_locked)
            button.text = getString(R.string.day_card_pull)
            cardView.setOnClickListener { pullDayCard() }
            return
        }

        val card = Tarot.byIndex(saved)
        image.setImageResource(card.imageRes)
        title.setText(card.titleRes)
        textView.text = getString(card.uprightRes)
        button.text = getString(R.string.open_text)
        cardView.setOnClickListener {
            showResult(Tools.TOOL_DAY_CARD, getString(card.titleRes), getString(card.uprightRes), card.imageRes)
        }
    }

    private fun pullDayCard() {
        val index = Daily.card(this)
        lastDayCard = index
        val card = Tarot.byIndex(index)
        if (Sound.isMuted(this)) Unit else Sound.play(this, R.raw.sound_taro)
        findViewById<ImageView>(R.id.dayCardImage).setAlpha(0f)
        findViewById<ImageView>(R.id.dayCardImage).setImageResource(card.imageRes)
        findViewById<ImageView>(R.id.dayCardImage).animate().alpha(1f).setDuration(360).start()
        findViewById<TextView>(R.id.dayCardTitle).setText(card.titleRes)
        findViewById<TextView>(R.id.dayCardText).text = getString(card.uprightRes)
        findViewById<TextView>(R.id.dayCardOpen).text = getString(R.string.open_text)
        showResult(Tools.TOOL_DAY_CARD, getString(card.titleRes), getString(card.uprightRes), card.imageRes)
    }
    private fun renderLuck() {
        val value = Daily.luck(this)
        val text = findViewById<TextView>(R.id.luckText)
        val button = findViewById<TextView>(R.id.luckButton)
        val status = findViewById<TextView>(R.id.luckStatus)
        val statusInline = findViewById<TextView>(R.id.luckStatusInline)
        val narrow = resources.getBoolean(R.bool.narrow_home)
        status.visibility = View.GONE
        statusInline.visibility = View.GONE
        if (value == null) {
            text.text = getString(R.string.luck_open)
            button.text = getString(R.string.luck_roll)
            button.setOnClickListener { rollLuck(animate = true) }
        } else {
            text.text = Daily.luckText(this, value)
            button.text = getString(R.string.luck_locked)
            button.setOnClickListener { }
            if (narrow) {
                button.visibility = View.GONE
                statusInline.visibility = View.VISIBLE
            }
        }
    }

    private fun rollLuck(animate: Boolean) {
        val value = Daily.rollLuck(this)
        val text = findViewById<TextView>(R.id.luckText)
        text.animate().alpha(0f).setDuration(120).withEndAction {
            text.text = Daily.luckText(this, value)
            text.animate().alpha(1f).setDuration(220).start()
        }.start()
        findViewById<TextView>(R.id.luckButton).text = ""
        Db.get(this).insert(
            Entry(
                id = 0, tool = Tools.TOOL_DAY_LUCK, title = Daily.luckText(this, value),
                body = "", createdAt = System.currentTimeMillis(), counter = value
            )
        )
    }

    private fun renderRecent() {
        val container = findViewById<View>(R.id.toolsGrid)
        val parent = container.parent as? LinearLayout ?: return
        val old = parent.findViewById<LinearLayout>(R.id.recentBlock)
        if (old != null) parent.removeView(old)

        val block = LinearLayout(this).apply {
            id = R.id.recentBlock
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setPadding(
                (16 * resources.displayMetrics.density).toInt(), (20 * resources.displayMetrics.density).toInt(),
                (16 * resources.displayMetrics.density).toInt(), 0
            )
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this@MainActivity).apply {
            text = getString(R.string.recent)
            typeface = androidx.core.content.res.ResourcesCompat.getFont(this@MainActivity, R.font.rosarium)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.ink))
            textSize = 22f
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(TextView(this@MainActivity).apply {
            text = getString(R.string.all_decisions).uppercase()
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.dim))
            textSize = 16f
            letterSpacing = 0.14f
            setOnClickListener { showTab(TAB_HISTORY) }
        })
        block.addView(header)

        val entries = Db.get(this).recent(3)
        if (entries.isEmpty()) {
            block.addView(TextView(this).apply {
                text = getString(R.string.no_decisions)
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.dim))
                textSize = 16f
                setPadding(0, (12 * resources.displayMetrics.density).toInt(), 0, 0)
            })
        } else {
            entries.forEach { block.addView(entryRow(it)) }
        }
        parent.addView(block)
    }

    private fun entryRow(e: Entry): View {
        val d = resources.displayMetrics.density
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, (11 * d).toInt(), 0, (11 * d).toInt())
            isClickable = true
            setOnClickListener {
                startActivity(
                    Intent(this@MainActivity, DecisionActivity::class.java)
                        .putExtra("entryId", e.id)
                )
            }
        }

        val kind = Tools.kindOf(e.tool)
        val iconRes = when (kind) {
            Tools.KIND_THINK -> R.drawable.ic_kind_think
            Tools.KIND_CHANCE -> R.drawable.ic_kind_dice
            else -> R.drawable.ic_kind_fate
        }
        val badge = FrameLayout(this).apply {
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.badge_bg)
        }
        badge.addView(ImageView(this).apply {
            setImageResource(iconRes)
            setColorFilter(
                ContextCompat.getColor(this@MainActivity, if (kind == Tools.KIND_CHANCE) R.color.wine else R.color.gold),
                android.graphics.PorterDuff.Mode.SRC_IN
            )
            val pad = (5 * d).toInt()
            setPadding(pad, pad, pad, pad)
        })
        row.addView(badge, LinearLayout.LayoutParams((30 * d).toInt(), (30 * d).toInt()))

        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((11 * d).toInt(), 0, 0, 0)
        }
        texts.addView(TextView(this).apply {
            text = e.title
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.ink_dim))
            textSize = 15f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        texts.addView(TextView(this).apply {
            text = e.body.ifEmpty { e.title }.replace('\n', ' ')
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.dim))
            textSize = 13f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        row.addView(TextView(this).apply {
            text = dateFormat.format(Date(e.createdAt))
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.dim))
            textSize = 16f
        })
        return row
    }

    private fun openTool(key: String) {
        when (key) {
            Tools.TOOL_QUADRAT -> startActivity(Intent(this, Quadrat::class.java))
            Tools.TOOL_LIST -> startActivity(Intent(this, List::class.java))
            Tools.TOOL_MONEY -> startActivity(Intent(this, Money::class.java))
            Tools.TOOL_FORTUNA -> startActivity(Intent(this, Fortuna::class.java))
            Tools.TOOL_TARO -> startActivity(Intent(this, Taro::class.java))
            Tools.TOOL_DND -> startActivity(Intent(this, Dnd::class.java))
        }
    }

    private fun showResult(tool: String, title: String, body: String, imageRes: Int) {
        val f = DialogFragmentInfo()
        f.arguments = Bundle().apply {
            putInt("buttonId", -1)
            putString("tool", tool)
            putString("title", title)
            putString("body", body)
            putInt("imageRes", imageRes)
        }
        f.setOnSaved {
            if (tool == Tools.TOOL_DAY_CARD) Daily.saveCard(this, lastDayCard)
            renderDayCard()
            renderRecent()
            if (tab == TAB_HISTORY) showTab(TAB_HISTORY, animate = false)
        }
        f.show(supportFragmentManager, "result")
    }

    override fun onDestroy() {
        if (isFinishing) Sound.stopAll()
        super.onDestroy()
    }
}
