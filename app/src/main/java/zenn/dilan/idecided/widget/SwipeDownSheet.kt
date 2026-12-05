package zenn.dilan.idecided.widget

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.LinearLayout
import kotlin.math.abs

class SwipeDownSheet @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    var onDismiss: (() -> Unit)? = null

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var startY = 0f
    private var startX = 0f
    private var dragging = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startY = ev.rawY
                startX = ev.rawX
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dy = ev.rawY - startY
                val dx = ev.rawX - startX
                if (!dragging && dy > slop && dy > abs(dx)) {
                    dragging = true
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startY = ev.rawY
                startX = ev.rawX
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                translationY = (ev.rawY - startY).coerceAtLeast(0f)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val dy = translationY
                val threshold = 100 * resources.displayMetrics.density
                if (dy > threshold) {
                    animate().translationY(height.toFloat()).setDuration(180)
                        .withEndAction {
                            translationY = 0f
                            onDismiss?.invoke()
                        }.start()
                } else {
                    animate().translationY(0f).setDuration(160).start()
                }
                dragging = false
                return true
            }
        }
        return super.onTouchEvent(ev)
    }
}
