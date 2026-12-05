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
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

class SketchView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var mode = MODE_PEN
        set(value) {
            field = value
            drawing = false
            invalidate()
        }

    var onModeChanged: (() -> Unit)? = null

    private var base: Bitmap? = null
    private var ink: Bitmap? = null

    private var drawing = false
    private var lastX = 0f
    private var lastY = 0f

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#E8D3A0")
    }

    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private val eraseRadius = 13f * resources.displayMetrics.density

    private val erasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.BLACK
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }

    private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * resources.displayMetrics.density
        color = Color.parseColor("#C9A227")
    }

    private val segment = Path()

    init {
        isClickable = true
        isFocusable = true
        isFocusableInTouchMode = true
        isSoundEffectsEnabled = false
        isHapticFeedbackEnabled = false
        isSaveEnabled = false
        if (android.os.Build.VERSION.SDK_INT >= 26) defaultFocusHighlightEnabled = false
    }

    fun isEmpty(): Boolean = base == null && ink == null

    fun clear() {
        base = null
        ink?.recycle()
        ink = null
        invalidate()
    }

    fun load(file: File?) {
        base = null
        ink?.recycle()
        ink = null
        if (file != null && file.exists()) {
            base = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        }
        invalidate()
    }

    fun saveTo(file: File): String? {
        if (isEmpty()) return null
        if (width <= 0 || height <= 0) return null
        val full = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(full)
        canvas.drawColor(Color.parseColor("#16120D"))
        base?.let { drawFitted(canvas, it) }
        ink?.let { canvas.drawBitmap(it, 0f, 0f, bitmapPaint) }
        runCatching {
            FileOutputStream(file).use { full.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        full.recycle()
        return file.absolutePath
    }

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

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        val old = ink
        ink = null
        val fresh = ensureInk() ?: return
        if (old != null) {
            Canvas(fresh).drawBitmap(old, 0f, 0f, bitmapPaint)
            old.recycle()
        }
    }

    private fun drawDot(x: Float, y: Float) {
        val bmp = ensureInk() ?: return
        Canvas(bmp).drawCircle(x, y, strokePaint.strokeWidth / 2f, strokePaint)
        invalidate()
    }

    private fun drawLine(fromX: Float, fromY: Float, toX: Float, toY: Float) {
        val bmp = ensureInk() ?: return
        val c = Canvas(bmp)
        segment.reset()
        segment.moveTo(fromX, fromY)
        segment.lineTo(toX, toY)
        c.drawPath(segment, strokePaint)
        invalidate()
    }

    private fun erase(fromX: Float, fromY: Float, toX: Float, toY: Float) {
        val bmp = ensureInk() ?: return
        val c = Canvas(bmp)
        segment.reset()
        segment.moveTo(fromX, fromY)
        segment.lineTo(toX, toY)
        // Стираются и новые штрихи, и уже сохранённый рисунок: base плашмя тоже стирается
        erasePaint.style = Paint.Style.STROKE
        erasePaint.strokeWidth = eraseRadius * 2f
        erasePaint.strokeCap = Paint.Cap.ROUND
        c.drawPath(segment, erasePaint)
        invalidate()
    }

    /** Стирает по части уже загруженного рисунка (base), чтобы его можно было убрать ластиком. */
    private fun eraseFromBase(x: Float, y: Float) {
        val src = base ?: return
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, bitmapPaint)
        // координаты вида -> координаты исходного рисунка
        val scale = min(width.toFloat() / src.width, height.toFloat() / src.height)
        val dw = src.width * scale
        val dh = src.height * scale
        val ox = (width - dw) / 2f
        val oy = (height - dh) / 2f
        val bx = (x - ox) / scale
        val by = (y - oy) / scale
        val r = eraseRadius / scale
        val clearPaint = Paint().apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        c.drawCircle(bx, by, r, clearPaint)
        base = out
        src.recycle()

        // переносим то, что уже нарисовано поверх base
        ink?.let {
            val old = it
            val fresh = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            Canvas(fresh).drawBitmap(old, 0f, 0f, bitmapPaint)
            ink = fresh
        }
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                drawing = true
                lastX = event.x
                lastY = event.y
                if (mode == MODE_ERASE) {
                    val bmp = ensureInk() ?: return true
                    Canvas(bmp).drawCircle(event.x, event.y, eraseRadius, erasePaint.apply { style = Paint.Style.FILL })
                    invalidate()
                } else {
                    drawDot(event.x, event.y)
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!drawing) return true
                for (h in 0 until event.historySize) {
                    val hx = event.getHistoricalX(0, h)
                    val hy = event.getHistoricalY(0, h)
                    handleMove(hx, hy)
                }
                handleMove(event.x, event.y)
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (drawing) {
                    handleMove(event.x, event.y)
                }
                drawing = false
                parent?.requestDisallowInterceptTouchEvent(false)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handleMove(x: Float, y: Float) {
        if (mode == MODE_ERASE) {
            erase(lastX, lastY, x, y)
        } else {
            drawLine(lastX, lastY, x, y)
        }
        lastX = x
        lastY = y
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        base?.let { drawFitted(canvas, it) }
        ink?.let { canvas.drawBitmap(it, 0f, 0f, bitmapPaint) }
        if (mode == MODE_ERASE && drawing) canvas.drawCircle(lastX, lastY, eraseRadius, cursorPaint)
    }

    companion object {
        const val MODE_TEXT = 0
        const val MODE_PEN = 1
        const val MODE_ERASE = 2
    }
}
