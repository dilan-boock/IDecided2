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
import zenn.dilan.idecided.model.Tarot
import zenn.dilan.idecided.model.Tools
import zenn.dilan.idecided.widget.ShuffleView
import java.util.Random
import kotlin.math.floor

class Taro : AppCompatActivity() {

    private var busy = false
    private var card: Tarot.Card? = null
    private var reversed = false
    private var soundLength = 0
    private var shuffleAnim: ValueAnimator? = null
    private val handler = Handler(Looper.getMainLooper())
    private val openSheet = Runnable {
        if (isFinishing || isDestroyed) return@Runnable
        findViewById<Button>(R.id.pull).isEnabled = true
        busy = false
        showResult()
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
        setContentView(R.layout.activity_taro)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }

        findViewById<View>(R.id.back).setOnClickListener {
            handler.removeCallbacks(openSheet)
            shuffleAnim?.cancel()
            Sound.stopAll()
            finish()
        }
        findViewById<View>(R.id.sound).setOnClickListener { toggleSound() }
        updateSoundIcon()

        findViewById<Button>(R.id.pull).setOnClickListener { draw() }
    }

    private fun toggleSound() {
        Sound.setMuted(this, !Sound.isMuted(this))
        updateSoundIcon()
    }

    private fun updateSoundIcon() {
        val sound = findViewById<TextView>(R.id.sound)
        sound.text = if (Sound.isMuted(this)) getString(R.string.sound_off_label)
        else getString(R.string.sound_on_label)
    }

    private fun draw() {
        if (busy) return
        busy = true
        handler.removeCallbacks(openSheet)
        val button = findViewById<Button>(R.id.pull)
        button.isEnabled = false

        val image = findViewById<ImageView>(R.id.taro)
        val shuffle = findViewById<ShuffleView>(R.id.shuffle)
        findViewById<View>(R.id.hiddenCard).visibility = View.INVISIBLE

        val picked = Tarot.cards[Random().nextInt(Tarot.cards.size)]
        card = picked
        reversed = Random().nextInt(11) in 1..5

        if (soundLength <= 0) soundLength = Sound.duration(this, R.raw.sound_taro)
        val duration = if (soundLength > 0) soundLength.toLong() else 4000L
        val cycles = (duration / 1100L).coerceAtLeast(1L).toInt()

        image.visibility = View.INVISIBLE
        shuffle.phase = 0f
        shuffle.visibility = View.VISIBLE

        val anim = ValueAnimator.ofFloat(0f, cycles.toFloat()).apply {
            this.duration = duration
            interpolator = LinearInterpolator()
        }
        anim.addUpdateListener {
            val v = it.animatedValue as Float
            shuffle.phase = v - floor(v)
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                shuffle.visibility = View.INVISIBLE
                image.visibility = View.VISIBLE
                image.rotationY = 0f
                image.translationX = 0f
                image.translationY = 0f
                image.scaleX = 1f
                image.scaleY = 1f
                image.setImageResource(picked.imageRes)
                image.rotation = if (reversed) 180f else 0f
                val title = findViewById<TextView>(R.id.cardTitle)
                title.text = getString(picked.titleRes)
            }
        })
        shuffleAnim = anim
        Sound.play(this, R.raw.sound_taro)
        anim.start()
        handler.postDelayed(openSheet, duration + HOLD_AFTER_SOUND)
    }

    private fun showResult() {
        val c = card ?: return
        val f = DialogFragmentInfo()
        f.arguments = Bundle().apply {
            putString("tool", Tools.TOOL_TARO)
            putString("title", getString(c.titleRes))
            putString(
                "body",
                getString(if (reversed) c.reversedRes else c.uprightRes)
            )
            putInt("imageRes", c.imageRes)
            putInt("cardIndex", c.index)
            putBoolean("reversed", reversed)
        }
        f.show(supportFragmentManager, "tarot")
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
