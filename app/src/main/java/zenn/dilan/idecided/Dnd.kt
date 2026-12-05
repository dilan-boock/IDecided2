package zenn.dilan.idecided

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import zenn.dilan.idecided.fragments.DialogFragmentInfo
import zenn.dilan.idecided.model.Daily
import zenn.dilan.idecided.model.Tools
import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class Dnd : AppCompatActivity() {

    private var rolling = false
    private var question = ""
    private var soundLength = 0
    private var diceValue = 0
    private var dieAnim: ValueAnimator? = null
    private var restX = 0f
    private var restRot = 0f
    private val handler = Handler(Looper.getMainLooper())
    private val openSheet = Runnable {
        if (isFinishing || isDestroyed) return@Runnable
        val position = findViewById<TextView>(R.id.cardPosition)
        position.text = getString(R.string.rolled, diceValue)
        position.visibility = View.VISIBLE
        findViewById<Button>(R.id.but_d).isEnabled = true
        rolling = false
        val f = DialogFragmentInfo()
        f.arguments = Bundle().apply {
            putString("tool", Tools.TOOL_DND)
            putString(
                "title",
                if (question.isNotEmpty()) question
                else if (diceValue == 0) getString(R.string.dndH1) else getString(R.string.dndH)
            )
            putString("body", Daily.luckText(this@Dnd, diceValue))
            putInt("imageRes", R.drawable.dnd)
        }
        f.show(supportFragmentManager, "dice")
    }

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
        setContentView(R.layout.activity_dnd)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }

        findViewById<View>(R.id.home_d).setOnClickListener {
            handler.removeCallbacks(openSheet)
            dieAnim?.cancel()
            Sound.stopAll()
            finish()
        }
        findViewById<View>(R.id.sound_d).setOnClickListener { toggleSound() }
        updateSoundIcon()
        question = Prefs.question(this, Tools.TOOL_DND)
        findViewById<Button>(R.id.but_d).setOnClickListener { roll() }

        if (question.isEmpty()) {
            val dialog = zenn.dilan.idecided.fragments.DialogFragmentQuestion()
            dialog.setOnQuestionReady { text ->
                if (text.isNotEmpty()) {
                    question = text
                    Prefs.saveQuestion(this, Tools.TOOL_DND, text)
                }
            }
            dialog.show(supportFragmentManager, "question")
        }
    }

    private fun toggleSound() {
        Sound.setMuted(this, !Sound.isMuted(this))
        updateSoundIcon()
    }

    private fun updateSoundIcon() {
        findViewById<TextView>(R.id.sound_d).text =
            if (Sound.isMuted(this)) getString(R.string.sound_off_label) else getString(R.string.sound_on_label)
    }

    private fun easeInOut(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    private fun roll() {
        if (rolling) return
        val image = findViewById<ImageView>(R.id.dnd)
        val shadow = findViewById<View>(R.id.diceShadow)
        val stage = image.parent as View
        if (stage.height <= 0) return

        rolling = true
        handler.removeCallbacks(openSheet)
        val button = findViewById<Button>(R.id.but_d)
        button.isEnabled = false
        val position = findViewById<TextView>(R.id.cardPosition)
        position.visibility = View.INVISIBLE

        diceValue = Random().nextInt(21)

        if (soundLength <= 0) soundLength = Sound.duration(this, R.raw.sound_dnd)
        val duration = (if (soundLength > 0) soundLength else 3000).toLong()

        val rnd = Random()
        val targetX = (rnd.nextFloat() * 160f - 80f) * resources.displayMetrics.density
        val force = 0.85f + rnd.nextFloat() * 0.3f
        val targetRot = rnd.nextFloat() * 16f - 8f
        val swing = 10f + rnd.nextFloat() * 5f

        val stageH = stage.height.toFloat()
        val maxLift = stageH * 0.6f * force

        val d = image.drawable
        val iw = d?.intrinsicWidth ?: 0
        val ih = d?.intrinsicHeight ?: 0
        val drawnH = if (iw > 0 && ih > 0 && image.width > 0)
            ih * minOf(image.width.toFloat() / iw, image.height.toFloat() / ih)
        else image.height * 0.7f
        shadow.translationY = drawnH / 2f

        val startX = restX
        val startRot = restRot

        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            this.duration = duration
            interpolator = LinearInterpolator()
        }
        anim.addUpdateListener {
            val t = (it.animatedValue as Float).coerceIn(0f, 1f)

            var height = 0f
            val segEnds = floatArrayOf(0.26f, 0.44f, 0.58f, 0.68f)
            val peaks = floatArrayOf(1f, 0.45f, 0.18f, 0.07f)
            var segStart = 0f
            for (i in segEnds.indices) {
                val segEnd = segEnds[i]
                if (t <= segEnd) {
                    val p = ((t - segStart) / (segEnd - segStart)).coerceIn(0f, 1f)
                    height = maxLift * peaks[i] * 4f * p * (1f - p)
                    break
                }
                segStart = segEnd
            }

            var impact = 0f
            for (end in segEnds) {
                val dd = abs(t - end)
                if (dd < 0.035f) impact = maxOf(impact, 1f - dd / 0.035f)
            }

            val flight = (t / 0.72f).coerceIn(0f, 1f)
            val settleP = ((t - 0.72f) / 0.28f).coerceIn(0f, 1f)
            val wobble = (swing * sin(2 * Math.PI * 3.5 * t) * (1.0 - flight)).toFloat()
            val settleWobble =
                (6.0 * sin(2 * Math.PI * 2.5 * settleP) * (1.0 - settleP) * (1.0 - settleP)).toFloat()

            image.translationY = -height
            image.translationX = startX + (targetX - startX) * easeInOut(flight)
            image.rotation =
                (startRot + (targetRot - startRot) * easeInOut(flight) + wobble + settleWobble).toFloat()
            image.rotationX = (9.0 * sin(2 * Math.PI * 1.7 * t) * (1.0 - flight)).toFloat()
            image.rotationY = (7.0 * cos(2 * Math.PI * 1.3 * t) * (1.0 - flight)).toFloat()
            image.scaleY = 1f - 0.22f * impact
            image.scaleX = 1f + 0.18f * impact

            val k = (1f - height / maxLift).coerceIn(0f, 1f)
            shadow.scaleX = 0.55f + 0.45f * k
            shadow.scaleY = 0.6f + 0.4f * k
            shadow.alpha = 0.28f + 0.62f * k
            shadow.translationX = image.translationX * 0.9f
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                image.translationY = 0f
                image.translationX = targetX
                image.rotation = targetRot
                image.rotationX = 0f
                image.rotationY = 0f
                image.scaleX = 1f
                image.scaleY = 1f
                shadow.scaleX = 1f
                shadow.scaleY = 1f
                shadow.alpha = 0.9f
                shadow.translationX = targetX * 0.9f
                restX = targetX
                restRot = targetRot
            }
        })
        dieAnim = anim
        Sound.play(this, R.raw.sound_dnd)
        anim.start()
        handler.postDelayed(openSheet, duration + HOLD_AFTER_SOUND)
    }

    override fun onDestroy() {
        handler.removeCallbacks(openSheet)
        dieAnim?.cancel()
        if (isFinishing) Sound.stopAll()
        super.onDestroy()
    }

    companion object {
        private const val HOLD_AFTER_SOUND = 1000L
    }
}
