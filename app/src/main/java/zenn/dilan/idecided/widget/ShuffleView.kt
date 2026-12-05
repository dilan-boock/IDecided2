package zenn.dilan.idecided.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import zenn.dilan.idecided.R
import kotlin.math.min

class ShuffleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var phase: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    private val density = resources.displayMetrics.density

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
        isDither = true
    }

    private val resIds = intArrayOf(
        R.drawable.shirt1, R.drawable.shirt2, R.drawable.shirt3,
        R.drawable.shirt1, R.drawable.shirt2, R.drawable.shirt3,
        R.drawable.shirt1, R.drawable.shirt2
    )

    private val bitmaps = ArrayList<Bitmap?>(resIds.size)

    private val rect = RectF()

    init {
        resIds.forEach { res ->
            bitmaps.add(runCatching { BitmapFactory.decodeResource(resources, res) }.getOrNull())
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cardH = min(w, h) * 0.62f
        val cardW = cardH * 0.68f
        val cx = w / 2f
        val cy = h / 2f
        val layer = 2.4f * density
        val spread = cardW * 0.44f
        val tilt = 12f

        val splitStart = 0.06f
        val splitEnd = 0.30f
        val fallStart = 0.33f
        val fallEnd = 0.84f

        val count = bitmaps.size
        for (i in 0 until count) {
            val bmp = bitmaps[i] ?: continue
            val side = if (i % 2 == 0) -1f else 1f
            val pile = i / 2

            val homeX = cx + (i - (count - 1) / 2f) * layer
            val homeY = cy + (i - (count - 1) / 2f) * layer
            val pileX = cx + side * spread + (pile - 1.5f) * layer
            val pileY = cy + (pile - 1.5f) * layer

            var x = homeX
            var y = homeY
            var rot = 0f

            val p = phase
            when {
                p < splitEnd && p > splitStart -> {
                    val t = easeOut((p - splitStart) / (splitEnd - splitStart))
                    x = homeX + (pileX - homeX) * t
                    y = homeY + (pileY - homeY) * t
                    rot = -side * tilt * t
                }
                p in splitEnd..fallStart -> {
                    x = pileX
                    y = pileY
                    rot = -side * tilt
                }
                p in fallStart..fallEnd -> {
                    val per = (fallEnd - fallStart) / count
                    val start = fallStart + per * i * 0.85f
                    val t = easeIn((p - start) / per)
                    x = pileX + (homeX - pileX) * t
                    y = pileY + (homeY - pileY) * t
                    rot = -side * tilt * (1f - t)
                }
            }

            canvas.save()
            canvas.rotate(rot, x, y)
            rect.set(x - cardW / 2f, y - cardH / 2f, x + cardW / 2f, y + cardH / 2f)
            canvas.drawBitmap(bmp, null, rect, paint)
            canvas.restore()
        }
    }

    private fun easeOut(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return 1f - (1f - c) * (1f - c)
    }

    private fun easeIn(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c
    }
}
