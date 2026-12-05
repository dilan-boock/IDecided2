package zenn.dilan.idecided

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import zenn.dilan.idecided.fragments.DialogFragmentInfo
import zenn.dilan.idecided.model.Tools
import java.util.Random

class Money : AppCompatActivity() {

    private var spinning = false
    private var question = ""
    private var soundLength = 0
    private var coinAnim: ValueAnimator? = null
    private var pendingResult = R.drawable.money
    private var pendingText = ""
    private val handler = Handler(Looper.getMainLooper())
    private val openSheet = Runnable {
        if (isFinishing || isDestroyed) return@Runnable
        findViewById<Button>(R.id.but_m).isEnabled = true
        spinning = false
        showSheet(pendingResult, pendingText)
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
        setContentView(R.layout.activity_money)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }

        findViewById<View>(R.id.home_m).setOnClickListener {
            handler.removeCallbacks(openSheet)
            coinAnim?.cancel()
            Sound.stopAll()
            finish()
        }
        findViewById<View>(R.id.sound_m).setOnClickListener { toggleSound() }
        updateSoundIcon()
        findViewById<Button>(R.id.but_m).setOnClickListener { spin() }

        findViewById<ImageView>(R.id.money).cameraDistance =
            24000f * resources.displayMetrics.density

        if (question.isEmpty()) {
            val dialog = zenn.dilan.idecided.fragments.DialogFragmentQuestion()
            dialog.setOnQuestionReady { text ->
                if (text.isNotEmpty()) {
                    question = text
                    Prefs.saveQuestion(this, Tools.TOOL_MONEY, text)
                    applyQuestion()
                }
            }
            dialog.show(supportFragmentManager, "question")
        }
    }

    private fun applyQuestion() {
        val title = findViewById<TextView>(R.id.cardTitle)
        if (question.isEmpty()) {
            title.text = getString(R.string.but3)
        } else {
            title.text = question
        }
    }

    private fun clearQuestion() {
        question = ""
        Prefs.clearQuestion(this, Tools.TOOL_MONEY)
        applyQuestion()
    }

    private fun toggleSound() {
        Sound.setMuted(this, !Sound.isMuted(this))
        updateSoundIcon()
    }

    private fun updateSoundIcon() {
        findViewById<TextView>(R.id.sound_m).text =
            if (Sound.isMuted(this)) getString(R.string.sound_off_label) else getString(R.string.sound_on_label)
    }

    private fun spin() {
        if (spinning) return
        spinning = true
        handler.removeCallbacks(openSheet)
        val button = findViewById<Button>(R.id.but_m)
        button.isEnabled = false
        val image = findViewById<ImageView>(R.id.money)

        val roll = Random().nextInt(3)
        val heads = roll == 0
        val maybe = roll == 2
        pendingResult = when {
            heads -> R.drawable.money_yes
            maybe -> R.drawable.money_hz
            else -> R.drawable.money_no
        }
        pendingText = when {
            heads -> getString(R.string.coin_heads)
            maybe -> getString(R.string.coin_maybe)
            else -> getString(R.string.coin_tails)
        }

        val total = 3 * 360f + 360f

        image.rotationY = 0f
        image.alpha = 1f
        image.scaleX = 1f
        image.scaleY = 1f
        image.setImageResource(R.drawable.money)

        if (soundLength <= 0) soundLength = Sound.duration(this, R.raw.sound_money)
        val duration = if (soundLength > 0) soundLength.toLong() else 4000L

        var revealed = false
        val anim = ValueAnimator.ofFloat(0f, total).apply {
            this.duration = duration
            interpolator = DecelerateInterpolator(1.5f)
        }
        anim.addUpdateListener {
            val v = it.animatedValue as Float
            image.rotationY = v % 360f
            if (!revealed && v >= total - 90f) {
                revealed = true
                image.setImageResource(pendingResult)
            }
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                image.rotationY = 0f
                image.alpha = 1f
                if (!revealed) image.setImageResource(pendingResult)
            }
        })
        coinAnim = anim
        Sound.play(this, R.raw.sound_money)
        anim.start()
        handler.postDelayed(openSheet, duration + HOLD_AFTER_SOUND)
    }

    private fun showSheet(imageRes: Int, text: String) {
        val f = DialogFragmentInfo()
        f.arguments = Bundle().apply {
            putString("tool", Tools.TOOL_MONEY)
            putString("title", getString(R.string.but3))
            putString("body", text)
            putInt("counter", when (imageRes) {
                R.drawable.money_yes -> 1
                R.drawable.money_hz -> 3
                else -> 2
            })
            putInt("imageRes", imageRes)
        }
        f.show(supportFragmentManager, "coin")
    }

    override fun onDestroy() {
        handler.removeCallbacks(openSheet)
        if (isFinishing) Sound.stopAll()
        super.onDestroy()
    }

    companion object {
        private const val HOLD_AFTER_SOUND = 1000L
    }
}
