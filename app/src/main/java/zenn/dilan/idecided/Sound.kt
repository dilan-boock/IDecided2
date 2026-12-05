package zenn.dilan.idecided

import android.content.Context
import android.media.MediaPlayer

object Sound {
    private val players = HashMap<Int, MediaPlayer>()

    fun isMuted(context: Context): Boolean = Prefs.muted(context)

    fun setMuted(context: Context, value: Boolean) {
        Prefs.setMuted(context, value)
        if (value) stopAll()
    }

    fun play(context: Context, resId: Int) {
        if (Prefs.muted(context)) return
        val p = players.getOrPut(resId) {
            MediaPlayer.create(context, resId) ?: return
        }
        try {
            p.seekTo(0)
            p.start()
        } catch (e: IllegalStateException) {
            players.remove(resId)?.release()
        }
    }


    fun playOnce(context: Context, resId: Int, onDone: (() -> Unit)? = null) {
        if (Prefs.muted(context)) {
            onDone?.invoke()
            return
        }
        val p = MediaPlayer.create(context, resId)
        if (p == null) {
            onDone?.invoke()
            return
        }
        p.setOnCompletionListener {
            it.release()
            onDone?.invoke()
        }
        p.setOnErrorListener { mp, _, _ ->
            mp.release()
            onDone?.invoke()
            true
        }
        try {
            p.start()
        } catch (e: IllegalStateException) {
            p.release()
            onDone?.invoke()
        }
    }
    fun duration(context: Context, resId: Int): Int {
        players[resId]?.let {
            val d = it.duration
            if (d > 0) return d
        }
        val p = MediaPlayer.create(context, resId) ?: return 0
        val d = p.duration
        p.release()
        return if (d > 0) d else 0
    }

    fun stopAll() {
        players.values.forEach {
            try {
                if (it.isPlaying) it.stop()
            } catch (_: IllegalStateException) {
            }
        }
    }

    fun releaseAll() {
        players.values.forEach {
            try {
                it.release()
            } catch (_: Exception) {
            }
        }
        players.clear()
    }
}
