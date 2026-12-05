package zenn.dilan.idecided

import android.animation.ObjectAnimator
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.graphics.Bitmap
import android.graphics.Matrix
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import zenn.dilan.idecided.model.Db
import zenn.dilan.idecided.model.Entry
import zenn.dilan.idecided.model.Tarot
import zenn.dilan.idecided.model.Tools
import zenn.dilan.idecided.fragments.NoteDeleteSheet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DecisionActivity : AppCompatActivity() {

    private var entry: Entry? = null

    override fun onResume() {
        super.onResume()
        AwardBanner.check(this)
    }

    override fun attachBaseContext(newBase: Context) {

        super.attachBaseContext(LocaleHelper.wrap(newBase))

    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_decision)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }

        findViewById<View>(R.id.back).setOnClickListener { finish() }
        val id = intent.getLongExtra("entryId", -1)
        entry = Db.get(this).byId(id)
        if (entry == null) {
            finish()
            return
        }
        bind()
    }

    private fun bind() {
        val e = entry ?: return
        val d = resources.displayMetrics.density
        val date = SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Date(e.createdAt))

        findViewById<TextView>(R.id.date).text = date
        findViewById<TextView>(R.id.title).text = zenn.dilan.idecided.model.EntryText.title(this, e)

        val tarot = if (e.tool == Tools.TOOL_TARO) Tarot.byIndex(e.cardIndex) else null
        if (tarot != null) {
            findViewById<TextView>(R.id.kicker).text =
                getString(R.string.taroKicker).uppercase() + " · " + e.cardIndex
            findViewById<TextView>(R.id.position).apply {
                visibility = View.VISIBLE
                text = getString(if (e.reversed) R.string.taroReversed else R.string.taroUpright)
            }
            val image = findViewById<ImageView>(R.id.image)
            image.visibility = View.VISIBLE
            image.setImageResource(tarot.imageRes)
            if (e.reversed) {
                val bitmap = (image.drawable as? BitmapDrawable)?.bitmap
                if (bitmap != null) {
                    image.setImageBitmap(
                        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { preScale(1f, -1f) }, false)
                    )
                }
            }
            findViewById<TextView>(R.id.body).text = getString(if (e.reversed) tarot.reversedRes else tarot.uprightRes)
        } else {
            val meta = zenn.dilan.idecided.model.ToolMeta.list.firstOrNull { it.key == e.tool }
            findViewById<TextView>(R.id.kicker).text = (meta?.let { getString(it.nameRes) } ?: "").uppercase()
            findViewById<TextView>(R.id.body).text = zenn.dilan.idecided.model.EntryText.body(this, e)
        }

        if (e.tool == Tools.TOOL_QUADRAT || e.tool == Tools.TOOL_LIST) {
            findViewById<View>(R.id.scoreBlock).visibility = View.VISIBLE
            val plus = if (e.tool == Tools.TOOL_LIST) e.score else e.score
            val minus = e.counter
            findViewById<TextView>(R.id.plus).text = plus.toString()
            findViewById<TextView>(R.id.minus).text = minus.toString()
            findViewById<TextView>(R.id.balanceNoteFor).text =
                getString(R.string.verdict_for).uppercase() + " " + plus
            findViewById<TextView>(R.id.balanceNoteAgainst).text =
                getString(R.string.verdict_against).uppercase() + " " + minus
            val total = (plus + minus).coerceAtLeast(1)
            val ratio = plus.toFloat() / total
            findViewById<View>(R.id.balanceFill).post {
                val track = findViewById<View>(R.id.balanceTrack)
                (findViewById<View>(R.id.balanceFill).layoutParams as android.widget.LinearLayout.LayoutParams)
                    .weight = ratio.coerceIn(0.05f, 0.95f)
                (findViewById<View>(R.id.balanceRest).layoutParams as android.widget.LinearLayout.LayoutParams)
                    .weight = (1 - ratio).coerceIn(0.05f, 0.95f)
                findViewById<View>(R.id.balanceFill).requestLayout()
            }
            findViewById<TextView>(R.id.outcomeText).text = when {
                plus > minus -> getString(R.string.mess2)
                plus < minus -> getString(R.string.mess1)
                else -> getString(R.string.mess3)
            }
        } else if (e.body.isNotEmpty() && e.tool != Tools.TOOL_TARO) {
            findViewById<View>(R.id.outcomeBlock).visibility = View.VISIBLE
        }

        val chips = if (e.tool == Tools.TOOL_QUADRAT || e.tool == Tools.TOOL_LIST) {
            listOf(R.id.chipYes to 1, R.id.chipNo to 2, R.id.chipLater to 3, R.id.chipUndecided to 4)
        } else {
            listOf(R.id.chipYes to 1, R.id.chipNo to 2, R.id.chipLater to 3)
        }
        chips.forEach { (id, value) ->
            val tv = findViewById<TextView>(id)
            tv.text = outcomeLabel(e.tool, value)
            tv.setOnClickListener {
                Db.get(this).setOutcome(e.id, value)
                entry = e.copy(outcome = value)
                updateChips(value)
                if (e.tool == Tools.TOOL_DAY_CARD && Prefs.flag(this, "taro_note_used")) {
                    zenn.dilan.idecided.model.Achievements.trackTaroNote(this, true)
                }
                AwardBanner.check(this)
            }
        }
        findViewById<TextView>(R.id.chipUndecided).visibility =
            if (chips.any { it.first == R.id.chipUndecided }) View.VISIBLE else View.GONE
        updateChips(e.outcome)

        val target = findViewById<TextView>(R.id.delete)
        target.setOnClickListener {
            Db.get(this).delete(e.id)
            finish()
        }

        bindNote()
    }

    private var noteEditing = false

    private fun bindNote() {
        val e = entry ?: return
        val viewBox = findViewById<View>(R.id.noteView)
        val editBox = findViewById<View>(R.id.noteEditBox)
        val preview = findViewById<zenn.dilan.idecided.widget.CanvasView>(R.id.notePreview)
        val previewScroll = findViewById<View>(R.id.notePreviewScroll)
        val previewHolder = findViewById<View>(R.id.notePreviewHolder)
        val edit = findViewById<TextView>(R.id.noteEdit)
        val deleteTop = findViewById<View>(R.id.noteDelete)
        val delEdit = findViewById<View>(R.id.noteDelEdit)
        val canvas = findViewById<zenn.dilan.idecided.widget.CanvasView>(R.id.noteSketch)
        val save = findViewById<TextView>(R.id.noteSave)
        val cancel = findViewById<TextView>(R.id.noteCancel)
        val toolText = findViewById<TextView>(R.id.toolText)
        val toolPen = findViewById<TextView>(R.id.toolPen)
        val toolErase = findViewById<TextView>(R.id.toolErase)

        val hasNote = e.noteSketch.isNotEmpty() || e.note.isNotBlank()
        viewBox.visibility = if (noteEditing) View.GONE else View.VISIBLE
        editBox.visibility = if (noteEditing) View.VISIBLE else View.GONE

        val card = findViewById<View>(R.id.noteBlock)
        card?.setBackgroundResource(
            if (hasNote) R.drawable.gold_block_bg else android.graphics.Color.TRANSPARENT
        )

        if (!noteEditing) {
            if (hasNote) {
                preview.mode = zenn.dilan.idecided.widget.CanvasView.MODE_PEN
                preview.load(
                    if (e.noteSketch.isEmpty()) null else java.io.File(e.noteSketch),
                    e.note
                )
                previewHolder?.visibility = View.VISIBLE
            } else {
                preview.clearAll()
                previewHolder?.visibility = View.GONE
            }
            edit.text = getString(if (hasNote) R.string.note_edit else R.string.note_add)
            edit.setOnClickListener {
                canvas.mode = noteMode
                canvas.load(
                    if (e.noteSketch.isEmpty()) null else java.io.File(e.noteSketch),
                    e.note
                )
                noteEditing = true
                bindNote()
            }
            deleteTop.visibility = if (hasNote) View.VISIBLE else View.GONE
            deleteTop.setOnClickListener { askDeleteNote(e.id) }
            return
        }

        canvas.load(
            if (e.noteSketch.isEmpty()) null else java.io.File(e.noteSketch),
            e.note
        )
        canvas.onBlocksChanged = null
        toolText.setOnClickListener { selectTool(zenn.dilan.idecided.widget.CanvasView.MODE_TEXT) }
        toolPen.setOnClickListener { selectTool(zenn.dilan.idecided.widget.CanvasView.MODE_PEN) }
        toolErase.setOnClickListener { selectTool(zenn.dilan.idecided.widget.CanvasView.MODE_ERASE) }
        selectTool(noteMode)

        save.setOnClickListener {
            val dir = java.io.File(filesDir, "notes").apply { mkdirs() }
            val file = java.io.File(dir, "note-${e.id}.png")
            val hasInk = canvas.hasInk()
            val sketchPath = if (hasInk) (canvas.saveTo(file) ?: "") else ""
            if (!hasInk) runCatching { file.delete() }
            val blocks = canvas.blocksData()
            Db.get(this).setNote(e.id, blocks, sketchPath)
            entry = e.copy(note = blocks, noteSketch = sketchPath)
            noteEditing = false
            bindNote()
            AwardBanner.check(this)
        }
        cancel.setOnClickListener {
            noteEditing = false
            bindNote()
        }
        delEdit.setOnClickListener { askDeleteNote(e.id) }
    }

    private fun askDeleteNote(id: Long) {
        val sheet = NoteDeleteSheet()
        sheet.onConfirm = {
            val e = entry
            if (e != null && e.noteSketch.isNotEmpty()) {
                runCatching { java.io.File(e.noteSketch).delete() }
            }
            Db.get(this).setNote(id, "", "")
            entry = entry?.copy(note = "", noteSketch = "")
            noteEditing = false
            bindNote()
        }
        sheet.show(supportFragmentManager, "note-delete")
    }

    private var noteMode = zenn.dilan.idecided.widget.CanvasView.MODE_TEXT

    private fun selectTool(mode: Int) {
        noteMode = mode
        val canvas = findViewById<zenn.dilan.idecided.widget.CanvasView>(R.id.noteSketch)
        canvas.mode = mode
        val buttons = listOf(
            zenn.dilan.idecided.widget.CanvasView.MODE_TEXT to findViewById<TextView>(R.id.toolText),
            zenn.dilan.idecided.widget.CanvasView.MODE_PEN to findViewById<TextView>(R.id.toolPen),
            zenn.dilan.idecided.widget.CanvasView.MODE_ERASE to findViewById<TextView>(R.id.toolErase)
        )
        buttons.forEach { (m, tv) ->
            val on = m == mode
            tv.isSelected = on
            tv.setTextColor(ContextCompat.getColor(this, if (on) R.color.void_bg else R.color.muted))
            tv.setBackgroundResource(if (on) R.drawable.btn_primary else R.drawable.chip_bg)
        }
    }
    private fun updateNoteEmpty(
        empty: TextView,
        sketch: zenn.dilan.idecided.widget.SketchView,
        text: android.widget.EditText
    ) {
        val hasText = text.text.toString().isNotBlank()
        val hasSketch = !sketch.isEmpty()
        if (hasText || hasSketch) {
            empty.visibility = View.GONE
        } else {
            empty.visibility = View.VISIBLE
            empty.text = getString(R.string.note_empty)
        }
    }

    private fun outcomeLabel(tool: String, value: Int): String = when (value) {
        1 -> getString(if (tool == Tools.TOOL_QUADRAT || tool == Tools.TOOL_LIST) R.string.outcome_good else R.string.outcome_yes)
        2 -> getString(if (tool == Tools.TOOL_QUADRAT || tool == Tools.TOOL_LIST) R.string.outcome_bad else R.string.outcome_no)
        3 -> getString(if (tool == Tools.TOOL_QUADRAT || tool == Tools.TOOL_LIST) R.string.outcome_unclear else R.string.outcome_later)
        else -> getString(R.string.outcome_undecided)
    }

    private fun updateChips(outcome: Int) {
        listOf(R.id.chipYes to 1, R.id.chipNo to 2, R.id.chipLater to 3).forEach { (id, value) ->
            val tv = findViewById<TextView>(id)
            val on = value == outcome
            tv.isSelected = on
            tv.setTextColor(ContextCompat.getColor(this, if (on) R.color.gold_soft else R.color.muted))
        }
    }
}
