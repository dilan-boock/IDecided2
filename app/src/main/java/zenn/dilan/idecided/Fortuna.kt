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
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import zenn.dilan.idecided.fragments.DialogFragmentInfo
import zenn.dilan.idecided.model.Daily
import zenn.dilan.idecided.model.Tools
import zenn.dilan.idecided.widget.WheelView
import java.util.Random

class Fortuna : AppCompatActivity() {

    private var spinning = false
    private var soundLength = 0
    private var wheelAnim: ValueAnimator? = null
    private var pendingSector = 1
    private val handler = Handler(Looper.getMainLooper())
    private val openSheet = Runnable {
        if (isFinishing || isDestroyed) return@Runnable
        findViewById<Button>(R.id.but_f).isEnabled = true
        spinning = false
        showSheet(pendingSector)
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
        setContentView(R.layout.activity_fortuna)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }

        findViewById<View>(R.id.home_f).setOnClickListener {
            handler.removeCallbacks(openSheet)
            wheelAnim?.cancel()
            Sound.stopAll()
            finish()
        }
        findViewById<View>(R.id.sound_f).setOnClickListener { toggleSound() }
        updateSoundIcon()
        findViewById<Button>(R.id.but_f).setOnClickListener { spin() }

        findViewById<WheelView>(R.id.wheelOverlay).angle = -90f
    }

    private fun toggleSound() {
        Sound.setMuted(this, !Sound.isMuted(this))
        updateSoundIcon()
    }

    private fun updateSoundIcon() {
        findViewById<TextView>(R.id.sound_f).text =
            if (Sound.isMuted(this)) getString(R.string.sound_off_label) else getString(R.string.sound_on_label)
    }

    private fun sectorAngle(sector: Int): Float = -90f + (sector - 1) * 45f

    private fun spin() {
        if (spinning) return
        spinning = true
        handler.removeCallbacks(openSheet)
        val button = findViewById<Button>(R.id.but_f)
        button.isEnabled = false
        val wheel = findViewById<WheelView>(R.id.wheelOverlay)

        pendingSector = Random().nextInt(8) + 1
        val finishAngle = sectorAngle(pendingSector)
        val startAngle = wheel.angle
        val turns = 4
        val total = finishAngle + turns * 360f
        val from = startAngle - 360f * (((startAngle - finishAngle) / 360f).toInt() + 1).coerceAtLeast(1).let { 0 } - 0f
        val begin = finishAngle - 360f
        val distance = total - begin

        if (soundLength <= 0) soundLength = Sound.duration(this, R.raw.sound_koleso)
        val duration = if (soundLength > 0) soundLength.toLong() else 3000L

        val anim = ValueAnimator.ofFloat(0f, distance).apply {
            this.duration = duration
            interpolator = DecelerateInterpolator(1.6f)
        }
        anim.addUpdateListener {
            wheel.angle = begin + (it.animatedValue as Float)
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                wheel.angle = finishAngle
                wheel.selected = pendingSector
                findViewById<TextView>(R.id.cardPosition).visibility = View.INVISIBLE
            }
        })
        findViewById<TextView>(R.id.cardPosition).visibility = View.INVISIBLE
        wheel.selected = 0
        findViewById<TextView>(R.id.cardPosition).visibility = View.INVISIBLE
        wheel.angle = begin
        wheelAnim = anim
        Sound.play(this, R.raw.sound_koleso)
        anim.start()
        handler.postDelayed(openSheet, duration + HOLD_AFTER_SOUND)
    }

    private fun showSheet(sector: Int) {
        zenn.dilan.idecided.model.Achievements.trackWheel(this, sector)
        val f = DialogFragmentInfo()
        f.arguments = Bundle().apply {
            putString("tool", Tools.TOOL_FORTUNA)
            putString("title", getString(R.string.but4))
            putString("body", Daily.sectorText(this@Fortuna, sector))
            putInt("imageRes", R.drawable.koleso)
            putInt("cardIndex", sector)
        }
        f.show(supportFragmentManager, "wheel")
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
