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
import zenn.dilan.idecided.model.Achievements
import zenn.dilan.idecided.model.Award
import zenn.dilan.idecided.model.AwardState
import zenn.dilan.idecided.model.Daily
import zenn.dilan.idecided.model.Db
import zenn.dilan.idecided.model.EntryText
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
        const val TAB_ACHIEVEMENTS = 2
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

        Prefs.setFlag(this, "first_launch", true)
        findViewById<View>(R.id.settingsButton)?.setOnClickListener { openSettings() }

        buildToolsGrid()
        buildDock()
        renderDayCard()
        renderLuck()
        renderRecent()
        Prefs.touchVisit(this)
        Notifier.ensurePermission(this)
        if (Prefs.notifEnabled(this)) Notifier.scheduleNext(this)
        handleNotifIntent(intent)
        if (tab == TAB_HISTORY) showTab(TAB_HISTORY, animate = false)
        if (!Prefs.langPicked(this)) findViewById<View>(R.id.main).post { askLanguage() }
    }

    override fun onResume() {
        super.onResume()
        Achievements.trackMenu(this)
        checkAwards()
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
                TAB_HISTORY -> showTab(TAB_HISTORY)
                TAB_ACHIEVEMENTS -> showTab(TAB_ACHIEVEMENTS)
                else -> showTab(TAB_HOME)
            }
        }
        showTab(tab, animate = false)
    }

    private fun showTab(index: Int, animate: Boolean = true) {
        tab = index
        val home = findViewById<View>(R.id.scroll)
        val history = findViewById<View>(R.id.historyPanel)
        val awards = findViewById<View>(R.id.achievementsPanel)
        if (home == null || history == null || awards == null) return
        home.visibility = if (index == TAB_HOME) View.VISIBLE else View.GONE
        history.visibility = if (index == TAB_HISTORY) View.VISIBLE else View.GONE
        awards.visibility = if (index == TAB_ACHIEVEMENTS) View.VISIBLE else View.GONE
        if (index == TAB_HISTORY) {
            if (historyPanel == null) {
                historyPanel = HistoryPanel(this, history) { id -> openEntry(id) }.also { it.attach() }
            } else historyPanel?.render()
        } else if (index == TAB_ACHIEVEMENTS) {
            renderAchievements()
        } else {
            renderRecent()
        }
        findViewById<DockView>(R.id.dock)?.select(index, animate = animate)
        if (animate) {
            val target = when (index) {
                TAB_HISTORY -> history
                TAB_ACHIEVEMENTS -> awards
                else -> home
            }
            target.alpha = 0f
            target.animate().alpha(1f).setDuration(180).start()
        }
    }


    private fun renderAchievements() {
        val d = resources.displayMetrics.density
        val streak = Daily.streak(this)
        val total = Db.get(this).all().size
        findViewById<TextView>(R.id.streakValue).text = streak.toString()
        findViewById<TextView>(R.id.totalValue).text = total.toString()
        findViewById<TextView>(R.id.streakHint).text =
            if (streak > 0) streak.toString() + " " + getString(R.string.awards_streak_days)
            else getString(R.string.awards_start)
        val list = findViewById<LinearLayout>(R.id.awardsList)
        list.removeAllViews()
        val statesList = Achievements.sorted(this)
        val doneCount = statesList.count { it.done }
        findViewById<TextView>(R.id.awardsDone).text = "$doneCount / ${statesList.size}"
        statesList.forEach { state ->
            list.addView(awardRow(state))
        }
    }

    private fun awardRow(state: AwardState): View {
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val gold = ContextCompat.getColor(this, R.color.gold_soft)
        val dim = ContextCompat.getColor(this, R.color.ink_dim)
        val muted = ContextCompat.getColor(this, R.color.dim)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
            background = ContextCompat.getDrawable(
                this@MainActivity,
                if (state.done) R.drawable.gold_block_bg else R.drawable.dock_bg
            )
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        val mark = ImageView(this).apply {
            val id = resources.getIdentifier("award_" + state.award.id, "drawable", packageName)
            if (id != 0) setImageResource(id)
            alpha = if (state.done) 1f else 0.35f
            setPadding(0, 0, dp(12), 0)
        }
        val hidden = state.award.secret && !state.done
        val title = TextView(this).apply {
            text = if (hidden) getString(R.string.award_secret_title) else state.award.title
            textSize = 17f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(if (state.done) gold else ContextCompat.getColor(this@MainActivity, R.color.ink))
        }
        head.addView(mark, LinearLayout.LayoutParams(dp(40), dp(40)))
        head.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        card.addView(head)
        if (!hidden) {
            card.addView(TextView(this).apply {
                text = state.award.condition
                textSize = 14f
                setTextColor(dim)
                setPadding(0, dp(8), 0, 0)
            })
        }
        card.addView(TextView(this).apply {
            text = if (hidden) getString(R.string.award_secret_hint) else state.award.description
            textSize = 14f
            setLineSpacing(dp(3).toFloat(), 1f)
            setTextColor(muted)
            setPadding(0, dp(8), 0, 0)
        })
        return card
    }
    private var settingsDialog: android.app.AlertDialog? = null

    private fun openSettings() {
        if (settingsDialog?.isShowing == true) return
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val goldSoft = ContextCompat.getColor(this, R.color.gold_soft)
        val mutedColor = ContextCompat.getColor(this, R.color.muted)
        val dim = ContextCompat.getColor(this, R.color.dim)
        val inkDim = ContextCompat.getColor(this, R.color.ink_dim)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(8))
        }
        content.addView(TextView(this).apply {
            text = getString(R.string.settings)
            textSize = 22f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(goldSoft)
        })

        content.addView(TextView(this).apply {
            text = getString(R.string.sound).uppercase()
            textSize = 12f
            letterSpacing = 0.14f
            setTextColor(dim)
            setPadding(0, dp(18), 0, 0)
        })
        val sound = TextView(this).apply {
            val muted = Sound.isMuted(this@MainActivity)
            text = getString(if (muted) R.string.sound_off_label else R.string.sound_on_label)
            textSize = 16f
            isSelected = !muted
            setTextColor(if (muted) mutedColor else goldSoft)
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.chip_bg)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.topMargin = dp(10)
            layoutParams = lp
            setOnClickListener {
                Sound.setMuted(this@MainActivity, !Sound.isMuted(this@MainActivity))
                val nowMuted = Sound.isMuted(this@MainActivity)
                text = getString(if (nowMuted) R.string.sound_off_label else R.string.sound_on_label)
                isSelected = !nowMuted
                setTextColor(if (nowMuted) mutedColor else goldSoft)
            }
        }
        content.addView(sound)

        content.addView(TextView(this).apply {
            text = getString(R.string.language).uppercase()
            textSize = 12f
            letterSpacing = 0.14f
            setTextColor(dim)
            setPadding(0, dp(18), 0, 0)
        })
        val langs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.topMargin = dp(10)
            layoutParams = lp
        }
        fun chip(label: String, code: String): TextView = TextView(this).apply {
            text = label
            textSize = 16f
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.chip_bg)
            setPadding(dp(18), dp(8), dp(18), dp(8))
            val active = Prefs.language(this@MainActivity) != "en" == (code == "ru")
            setTextColor(if (active || Prefs.language(this@MainActivity) == code) goldSoft else mutedColor)
            setOnClickListener {
                if (Prefs.language(this@MainActivity) != code) {
                    settingsDialog?.dismiss()
                    toggleLanguage()
                }
            }
        }
        val ru = chip(getString(R.string.lang_ru), "ru")
        val en = chip(getString(R.string.lang_en), "en")
        val enLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        enLp.marginStart = dp(8)
        langs.addView(ru)
        langs.addView(en, enLp)
        content.addView(langs)

        content.addView(TextView(this).apply {
            text = getString(R.string.about_app).uppercase()
            textSize = 12f
            letterSpacing = 0.14f
            setTextColor(dim)
            setPadding(0, dp(18), 0, 0)
        })
        content.addView(TextView(this).apply {
            text = getString(R.string.about_text)
            textSize = 15f
            setTextColor(inkDim)
            setPadding(0, dp(8), 0, 0)
        })
        content.addView(TextView(this).apply {
            text = getString(R.string.infoOut1)
            textSize = 15f
            setTextColor(goldSoft)
            gravity = android.view.Gravity.END
            setPadding(0, dp(18), 0, dp(6))
            setOnClickListener { settingsDialog?.dismiss() }
        })

        val dialog = android.app.AlertDialog.Builder(this)
            .setView(android.widget.ScrollView(this).apply {
                addView(content)
                isFillViewport = true
            })
            .create()
        dialog.window?.setBackgroundDrawableResource(R.drawable.gold_block_bg)
        settingsDialog = dialog
        dialog.show()
    }


    private var langDialog: android.app.AlertDialog? = null

    private fun askLanguage() {
        if (langDialog?.isShowing == true) return
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val goldSoft = ContextCompat.getColor(this, R.color.gold_soft)
        val mutedColor = ContextCompat.getColor(this, R.color.muted)
        val inkDim = ContextCompat.getColor(this, R.color.ink_dim)
        val dimColor = ContextCompat.getColor(this, R.color.dim)
        val current = Prefs.language(this)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(26), dp(22), dp(26), dp(10))
        }
        content.addView(TextView(this).apply {
            text = getString(R.string.brand_sub)
            textSize = 24f
            setTextColor(goldSoft)
            gravity = android.view.Gravity.CENTER_HORIZONTAL
        })
        content.addView(TextView(this).apply {
            text = getString(R.string.pick_language)
            textSize = 16f
            setTextColor(inkDim)
            gravity = android.view.Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(6), 0, 0)
        })
        content.addView(TextView(this).apply {
            text = getString(R.string.pick_language_hint)
            textSize = 13f
            setTextColor(dimColor)
            gravity = android.view.Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(6), 0, 0)
        })

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.topMargin = dp(20)
            layoutParams = lp
        }
        fun pick(label: String, code: String): TextView = TextView(this).apply {
            text = label
            textSize = 17f
            gravity = android.view.Gravity.CENTER
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.chip_bg)
            setPadding(dp(10), dp(12), dp(10), dp(12))
            setTextColor(if (current == code) goldSoft else mutedColor)
            setOnClickListener {
                Prefs.setLanguage(this@MainActivity, code)
                Prefs.setLangPicked(this@MainActivity)
                langDialog?.dismiss()
                langDialog = null
                startActivity(Intent(this@MainActivity, MainActivity::class.java))
                finish()
            }
        }
        val ru = pick(getString(R.string.lang_ru), "ru")
        val en = pick(getString(R.string.lang_en), "en")
        val rlp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        val elp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        elp.marginStart = dp(10)
        row.addView(ru, rlp)
        row.addView(en, elp)
        content.addView(row)

        val dialog = android.app.AlertDialog.Builder(this)
            .setView(content)
            .create()
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
        dialog.window?.setBackgroundDrawableResource(R.drawable.gold_block_bg)
        langDialog = dialog
        dialog.show()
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
        title.text = getString(card.titleRes)
        textView.text = getString(card.uprightRes)
        button.text = getString(R.string.open_text)
        cardView.setOnClickListener {
            showResult(Tools.TOOL_DAY_CARD, getString(card.titleRes), getString(card.uprightRes), card.imageRes)
        }
    }

    private var dayCardPulling = false

    private fun pullDayCard() {
        if (dayCardPulling) return
        val index = Daily.card(this)
        lastDayCard = index
        val card = Tarot.byIndex(index)
        val image = findViewById<ImageView>(R.id.dayCardImage)
        val title = findViewById<TextView>(R.id.dayCardTitle)
        val textView = findViewById<TextView>(R.id.dayCardText)
        val open = findViewById<TextView>(R.id.dayCardOpen)
        dayCardPulling = true
        image.setImageResource(R.drawable.shirt1)
        image.setAlpha(1f)
        image.animate().cancel()
        title.text = getString(R.string.day_card_pulling)
        textView.text = getString(R.string.day_card_pulling_hint)
        open.text = ""
        var done = false
        fun reveal() {
            if (done || isFinishing || isDestroyed) return
            done = true
            dayCardPulling = false
            image.setAlpha(0f)
            image.setImageResource(card.imageRes)
            image.animate().alpha(1f).setDuration(360).start()
            title.text = getString(card.titleRes)
            textView.text = getString(card.uprightRes)
            open.text = getString(R.string.open_text)
            showResult(Tools.TOOL_DAY_CARD, getString(card.titleRes), getString(card.uprightRes), card.imageRes)
            checkAwards()
        }
        image.postDelayed({ reveal() }, 6000L)
        Sound.playOnce(this, R.raw.sound_day) { reveal() }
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
        val button = findViewById<TextView>(R.id.luckButton)
        button.text = ""
        button.setOnClickListener { }
        text.animate().cancel()
        text.alpha = 1f
        text.text = getString(R.string.dice_rolling)
        Sound.playOnce(this, R.raw.sound_day) {
            text.animate().alpha(0f).setDuration(120).withEndAction {
                text.text = Daily.luckText(this, value)
                text.animate().alpha(1f).setDuration(220).start()
                Db.get(this).insert(
                    Entry(
                        id = 0, tool = Tools.TOOL_DAY_LUCK, title = Daily.luckText(this, value),
                        body = "", createdAt = System.currentTimeMillis(), counter = value
                    )
                )
                renderRecent()
                if (historyPanel != null) historyPanel?.render()
                checkAwards()
            }.start()
        }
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
            text = EntryText.title(this@MainActivity, e)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.ink_dim))
            textSize = 15f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        texts.addView(TextView(this).apply {
            text = EntryText.body(this@MainActivity, e).ifEmpty { EntryText.title(this@MainActivity, e) }.replace('\n', ' ')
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

    private fun handleNotifIntent(intent: Intent?) {
        val tool = intent?.getStringExtra(Notifier.EXTRA_TOOL) ?: return
        intent.removeExtra(Notifier.EXTRA_TOOL)
        when (tool) {
            Tools.TOOL_DAY_CARD, Tools.TOOL_DAY_LUCK -> showTab(TAB_HOME)
            else -> openTool(tool)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotifIntent(intent)
    }

    private fun openTool(key: String) {
        Achievements.trackSession(this, key)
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
            checkAwards()
        }
        f.show(supportFragmentManager, "result")
    }


    private fun checkAwards() {
        AwardBanner.check(this)
    }
    override fun onDestroy() {
        if (isFinishing) Sound.stopAll()
        super.onDestroy()
    }
}
