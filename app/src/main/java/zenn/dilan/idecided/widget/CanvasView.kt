package zenn.dilan.idecided.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

class CanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    var mode = MODE_PEN
        set(value) {
            field = value
            dragBlock = null
            resizeBlock = null
            blocks().forEach { b ->
                b.isCursorVisible = (value == MODE_TEXT)
                b.isEnabled = (value == MODE_TEXT)
                b.isClickable = (value == MODE_TEXT)
                b.isLongClickable = false
                b.isFocusable = (value == MODE_TEXT)
                b.isFocusableInTouchMode = (value == MODE_TEXT)
                if (value != MODE_TEXT) { b.clearFocus() }
            }
            if (value != MODE_TEXT) hideKeyboard()
            invalidate()
        }

    var onBlocksChanged: (() -> Unit)? = null

    private var base: Bitmap? = null
    private var ink: Bitmap? = null

    private var drawing = false
    private var lastX = 0f
    private var lastY = 0f

    private var selected: EditText? = null
    private var dragBlock: EditText? = null
    private var resizeBlock: EditText? = null
    private var moveStartX = 0f
    private var moveStartY = 0f
    private var blockStartX = 0
    private var blockStartY = 0
    private var sizeStartW = 0
    private var sizeStartH = 0
    private var pendingTap: FloatArray? = null
    private var moved = false

    private val d = resources.displayMetrics.density
    private val eraseRadius = 13f * d
    private val minW = 80 * d
    private val minH = 36 * d
    private val handle = 26f * d

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * d
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#E8D3A0")
    }

    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private val erasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = eraseRadius * 2f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }

    private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * d
        color = Color.parseColor("#C9A227")
    }

    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * d
        color = Color.parseColor("#8CC9A227")
    }

    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#66C9A227")
    }

    private val segment = Path()

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        isClickable = true
        isSoundEffectsEnabled = false
        setWillNotDraw(false)
        if (android.os.Build.VERSION.SDK_INT >= 26) defaultFocusHighlightEnabled = false
    }

    // ------------------------------------------------------------ загрузка / сохранение

    fun load(sketchFile: File?, blocksData: String) {
        removeConfiguredBlocks()
        base = null
        ink?.recycle()
        ink = null
        if (sketchFile != null && sketchFile.exists()) {
            base = runCatching { BitmapFactory.decodeFile(sketchFile.absolutePath) }.getOrNull()
        }
        parseBlocks(blocksData)
        invalidate()
    }

    private fun parseBlocks(data: String) {
        if (data.isBlank()) return
        data.split("\n").forEach { line ->
            if (line.isBlank()) return@forEach
            val p = line.split("\u001F")
            if (p.size < 5) return@forEach
            val b = newBlock()
            b.setText(p.drop(4).joinToString("\u001F"))
            b.isCursorVisible = false
            b.isEnabled = false
            b.isFocusable = false
            val w = max(minW, p[2].toFloatOrNull() ?: minW).toInt()
            val h = max(minH, p[3].toFloatOrNull() ?: (minH * 1.6f)).toInt()
            val lp = LayoutParams(w, h)
            lp.leftMargin = max(0, (p[0].toFloatOrNull() ?: 0f).toInt())
            lp.topMargin = max(0, (p[1].toFloatOrNull() ?: 0f).toInt())
            addView(b, lp)
        }
    }

    fun blocksData(): String {
        if (width <= 0 || height <= 0) return ""
        return blocks().filter { it.text.isNotBlank() }.joinToString("\n") { b ->
            listOf(
                b.x.toString(),
                b.y.toString(),
                b.width.toString(),
                b.height.toString(),
                b.text.toString()
            ).joinToString("\u001F")
        }
    }

    fun hasBlocks(): Boolean = blocks().any { it.text.isNotBlank() }

    fun hasInk(): Boolean = base != null || ink != null

    fun isEmpty(): Boolean = base == null && ink == null && !hasBlocks()

    fun saveTo(file: File): String? {
        if (base == null && ink == null) return null
        if (width <= 0 || height <= 0) return null
        val full = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(full)
        canvas.drawColor(Color.TRANSPARENT)
        base?.let { drawFitted(canvas, it) }
        ink?.let { canvas.drawBitmap(it, 0f, 0f, bitmapPaint) }
        runCatching {
            FileOutputStream(file).use { full.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        full.recycle()
        return file.absolutePath
    }

    fun clearAll() {
        removeConfiguredBlocks()
        base = null
        ink?.recycle()
        ink = null
        invalidate()
    }

    fun clearDrawings() {
        base = null
        ink?.recycle()
        ink = null
        invalidate()
    }

    // ------------------------------------------------------------ блоки

    private fun blocks(): List<EditText> =
        (0 until childCount).mapNotNull { getChildAt(it) as? EditText }

    private fun removeConfiguredBlocks() {
        selected = null
        dragBlock = null
        resizeBlock = null
        removeAllViews()
    }

    private fun newBlock(): EditText {
        val b = EditText(context)
        b.setBackgroundColor(Color.TRANSPARENT)
        b.setTextColor(Color.parseColor("#E8D3A0"))
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        b.gravity = Gravity.TOP or Gravity.START
        b.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        b.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
        b.isCursorVisible = false
        b.setPadding((6 * d).toInt(), (4 * d).toInt(), (6 * d).toInt(), (4 * d).toInt())
        b.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                onBlocksChanged?.invoke()
            }
        })
        return b
    }

    private fun createBlock(x: Float, y: Float) {
        val b = newBlock()
        val w = min(width * 0.72f, 340 * d).toInt().coerceAtLeast(minW.toInt())
        val h = (minH * 1.7f).toInt()
        val lp = LayoutParams(w, h)
        lp.leftMargin = x.toInt().coerceIn(0, max(0, width - w))
        lp.topMargin = y.toInt().coerceIn(0, max(0, height - h))
        addView(b, lp)
        selected = b
        b.isCursorVisible = true
        showKeyboard(b)
        invalidate()
    }

    fun showKeyboard(b: EditText) {
        b.requestFocus()
        b.postDelayed({
            val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
                as? android.view.inputmethod.InputMethodManager
            imm?.showSoftInput(b, android.view.inputmethod.InputMethodManager.SHOW_FORCED)
        }, 120)
    }

    fun hideKeyboard() {
        val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
            as? android.view.inputmethod.InputMethodManager
        imm?.hideSoftInputFromWindow(windowToken, 0)
    }

    private fun clampBlock(b: EditText) {
        val lp = b.layoutParams as LayoutParams
        lp.width = lp.width.coerceAtMost(max(1, width))
        lp.leftMargin = lp.leftMargin.coerceIn(0, max(0, width - lp.width))
        lp.topMargin = lp.topMargin.coerceIn(0, max(0, height - lp.height))
        b.layoutParams = lp
    }

    private fun blockAt(x: Float, y: Float): EditText? =
        blocks().lastOrNull { x >= it.x && x <= it.x + it.width && y >= it.y && y <= it.y + it.height }

    private fun handleAt(b: EditText, x: Float, y: Float): Boolean =
        x >= b.x + b.width - handle && y >= b.y + b.height - handle

    private fun edgeAt(b: EditText, x: Float, y: Float): Boolean {
        val closeRight = x >= b.x + b.width - handle
        val closeBottom = y >= b.y + b.height - handle
        val insideOuter = x >= b.x - handle && x <= b.x + b.width + handle &&
            y >= b.y - handle && y <= b.y + b.height + handle
        return insideOuter && (closeRight || closeBottom)
    }

    // ------------------------------------------------------------ касания

    /** Два пальца — прокрутка страницы: события уходят родительскому ScrollView. */
    private var scrollingWithTwoFingers = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_POINTER_DOWN && ev.pointerCount >= 2) {
            scrollingWithTwoFingers = true
            drawing = false
            dragBlock = null
            resizeBlock = null
            pendingTap = null
            parent?.requestDisallowInterceptTouchEvent(false)
            return false
        }
        if (scrollingWithTwoFingers) {
            if (ev.actionMasked == MotionEvent.ACTION_UP ||
                ev.actionMasked == MotionEvent.ACTION_CANCEL
            ) {
                scrollingWithTwoFingers = false
            }
            return false
        }
        if (mode != MODE_TEXT) {
            handleInkTouch(ev)
            return true
        }
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            val b = blockAt(ev.x, ev.y)
            moved = false
            if (b == null) {
                selected = null
                pendingTap = floatArrayOf(ev.x, ev.y)
                parent?.requestDisallowInterceptTouchEvent(true)
            } else {
                selected = b
                pendingTap = null
                if (edgeAt(b, ev.x, ev.y) && handleAt(b, ev.x, ev.y)) {
                    resizeBlock = b
                    sizeStartW = b.width
                    sizeStartH = b.height
                    blockStartX = ev.x.toInt()
                    blockStartY = ev.y.toInt()
                    b.isCursorVisible = false
                    parent?.requestDisallowInterceptTouchEvent(true)
                } else {
                    // тащим за сам текст: блок двигается, пока палец идёт, иначе — обычное редактирование
                    dragBlock = b
                    moveStartX = ev.x
                    moveStartY = ev.y
                    blockStartX = b.x.toInt()
                    blockStartY = b.y.toInt()
                    b.isCursorVisible = false
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
            invalidate()
            return true
        }
        ev.let { }
        return grabText(ev)
    }

    private fun grabText(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (dragBlock != null || resizeBlock != null) moved = true
                if (dragBlock != null) {
                    val b = dragBlock!!
                    val lp = b.layoutParams as LayoutParams
                    lp.leftMargin = (blockStartX + (ev.x - moveStartX)).toInt()
                        .coerceIn(0, max(0, width - b.width))
                    lp.topMargin = (blockStartY + (ev.y - moveStartY)).toInt()
                        .coerceIn(0, max(0, height - b.height))
                    b.layoutParams = lp
                } else if (resizeBlock != null) {
                    val b = resizeBlock!!
                    val lp = b.layoutParams as LayoutParams
                    lp.width = max(minW.toInt(), sizeStartW + (ev.x - blockStartX).toInt())
                        .coerceAtMost(max(minW.toInt(), width - b.x.toInt()))
                    lp.height = max(minH.toInt(), sizeStartH + (ev.y - blockStartY).toInt())
                    b.layoutParams = lp
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (!moved) {
                    if (selected != null && dragBlock == null && resizeBlock == null) {
                        selected?.requestFocus()
                        selected?.isCursorVisible = true
                        selected?.setSelection(selected?.text?.length ?: 0)
                    } else {
                        pendingTap?.let { p -> createBlock(p[0], p[1]) }
                    }
                }
                pendingTap = null
                dragBlock = null
                resizeBlock = null
                moved = false
                invalidate()
                return true
            }
        }
        return true
    }

    private fun handleInkTouch(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                drawing = true
                lastX = event.x
                lastY = event.y
                if (mode == MODE_ERASE) erase(event.x, event.y, event.x, event.y)
                else drawDot(event.x, event.y)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!drawing) return
                for (h in 0 until event.historySize) {
                    handleMove(event.getHistoricalX(0, h), event.getHistoricalY(0, h))
                }
                handleMove(event.x, event.y)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (drawing) handleMove(event.x, event.y)
                drawing = false
                parent?.requestDisallowInterceptTouchEvent(false)
                invalidate()
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (mode == MODE_TEXT) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                drawing = true
                lastX = event.x
                lastY = event.y
                if (mode == MODE_ERASE) erase(event.x, event.y, event.x, event.y)
                else drawDot(event.x, event.y)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!drawing) return true
                for (h in 0 until event.historySize) {
                    handleMove(event.getHistoricalX(0, h), event.getHistoricalY(0, h))
                }
                handleMove(event.x, event.y)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (drawing) handleMove(event.x, event.y)
                drawing = false
                parent?.requestDisallowInterceptTouchEvent(false)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handleMove(x: Float, y: Float) {
        if (mode == MODE_ERASE) erase(lastX, lastY, x, y) else drawLine(lastX, lastY, x, y)
        lastX = x
        lastY = y
    }

    // ------------------------------------------------------------ чернила

    private fun drawFitted(canvas: Canvas, bmp: Bitmap) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val scale = min(w / bmp.width, h / bmp.height)
        val dw = bmp.width * scale
        val dh = bmp.height * scale
        canvas.drawBitmap(
            bmp, null,
            RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f),
            bitmapPaint
        )
    }

    private fun ensureInk(): Bitmap? {
        if (width <= 0 || height <= 0) return null
        val current = ink
        if (current != null && current.width == width && current.height == height) return current
        val fresh = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        if (current != null) {
            Canvas(fresh).drawBitmap(current, 0f, 0f, bitmapPaint)
            current.recycle()
        }
        ink = fresh
        return fresh
    }

    private fun mergeBase() {
        val b = base ?: return
        val layer = ensureInk() ?: return
        if (width <= 0 || height <= 0) return
        drawFitted(Canvas(layer), b)
        b.recycle()
        base = null
        invalidate()
    }

    private fun drawDot(x: Float, y: Float) {
        val bmp = ensureInk() ?: return
        Canvas(bmp).drawCircle(x, y, strokePaint.strokeWidth / 2f, strokePaint)
        invalidate()
    }

    private fun drawLine(fromX: Float, fromY: Float, toX: Float, toY: Float) {
        val bmp = ensureInk() ?: return
        segment.reset()
        segment.moveTo(fromX, fromY)
        segment.lineTo(toX, toY)
        Canvas(bmp).drawPath(segment, strokePaint)
        invalidate()
    }

    private fun erase(fromX: Float, fromY: Float, toX: Float, toY: Float) {
        mergeBase()
        val bmp = ensureInk() ?: return
        segment.reset()
        segment.moveTo(fromX, fromY)
        segment.lineTo(toX, toY)
        Canvas(bmp).drawPath(segment, erasePaint)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        base?.let { drawFitted(canvas, it) }
        ink?.let { canvas.drawBitmap(it, 0f, 0f, bitmapPaint) }
        if (mode == MODE_TEXT) {
            selected?.let { b ->
                canvas.drawRect(b.x, b.y, b.x + b.width, b.y + b.height, framePaint)
                canvas.drawRect(
                    b.x + b.width - handle, b.y + b.height - handle,
                    b.x + b.width, b.y + b.height, handlePaint
                )
            }
        }
    }

    companion object {
        const val MODE_TEXT = 0
        const val MODE_PEN = 1
        const val MODE_ERASE = 2
    }
}
