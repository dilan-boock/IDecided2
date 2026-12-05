package zenn.dilan.idecided.model

import android.content.Context
import zenn.dilan.idecided.Prefs
import zenn.dilan.idecided.R
import java.util.Calendar
import java.util.Random

object Daily {

    fun dayIndex(): Int {
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return (c.timeInMillis / 86_400_000L).toInt()
    }

    fun dayStart(): Long = dayIndex().toLong() * 86_400_000L

    /** Карта дня сегодня, только если её уже вытянули и сохранили. */
    fun savedCard(context: Context): Int? = Prefs.dayCard(context, dayIndex())

    /** Тянет карту дня, но не запоминает её: сохранение — по кнопке в шторке. */
    fun card(context: Context): Int {
        val day = dayIndex()
        Prefs.dayCard(context, day)?.let { return it }
        return Random().nextInt(22) + 1
    }

    fun saveCard(context: Context, card: Int) {
        Prefs.saveDayCard(context, dayIndex(), card)
    }

    fun luck(context: Context): Int? = Prefs.dayLuck(context, dayIndex())

    fun rollLuck(context: Context): Int {
        luck(context)?.let { return it }
        val value = Random().nextInt(21)
        Prefs.saveDayLuck(context, dayIndex(), value)
        return value
    }

    fun missedYesterday(context: Context): Boolean {
        val days = entryDays(context)
        if (days.isEmpty()) return false
        val today = dayIndex().toLong()
        val last = days.filter { it < today }.maxOrNull() ?: return false
        if (last > today - 2) return false
        if (!days.contains(last - 1)) return false
        return last <= today - 2
    }

    fun entryDays(context: Context): Set<Long> =
        Db.get(context).all().map { it.createdAt / 86_400_000L }.toSet()

    fun streak(context: Context): Int {
        val entries = Db.get(context).all()
        if (entries.isEmpty()) return 0
        val days = entries.map { it.createdAt / 86_400_000L }.toSet()
        var day = dayIndex().toLong()
        if (!days.contains(day)) day -= 1
        var streak = 0
        while (days.contains(day)) {
            streak++
            day--
        }
        return streak
    }

    fun dayOf(timestamp: Long): Long = timestamp / 86_400_000L

    fun runEndingAt(days: Set<Long>, end: Long): Int {
        var day = end
        if (!days.contains(day)) day -= 1
        var run = 0
        while (days.contains(day)) {
            run++
            day--
        }
        return run
    }

    fun toolDays(context: Context, tool: String): Set<Long> =
        Db.get(context).all().filter { it.tool == tool }.map { dayOf(it.createdAt) }.toSet()

    fun toolRun(context: Context, tool: String): Int =
        runEndingAt(toolDays(context, tool), dayIndex().toLong())

    fun maxToolRun(context: Context, tool: String): Int {
        val days = toolDays(context, tool).sorted()
        if (days.isEmpty()) return 0
        var best = 1
        var cur = 1
        for (i in 1 until days.size) {
            cur = if (days[i] == days[i - 1] + 1) cur + 1 else 1
            if (cur > best) best = cur
        }
        return best
    }

    fun noteCount(context: Context): Int =
        Db.get(context).all().count { it.note.isNotBlank() || it.noteSketch.isNotBlank() }

    fun sectorText(context: Context, sector: Int): String {
        val ids = intArrayOf(
            R.string.fortuna1, R.string.fortuna2, R.string.fortuna3, R.string.fortuna4,
            R.string.fortuna5, R.string.fortuna6, R.string.fortuna7, R.string.fortuna8
        )
        return context.getString(ids[sector.coerceIn(1, ids.size) - 1])
    }

    fun luckText(context: Context, value: Int): String {
        val ids = intArrayOf(
            R.string.dnd0, R.string.dnd1, R.string.dnd2, R.string.dnd3, R.string.dnd4,
            R.string.dnd5, R.string.dnd6, R.string.dnd7, R.string.dnd8, R.string.dnd9,
            R.string.dnd10, R.string.dnd11, R.string.dnd12, R.string.dnd13, R.string.dnd14,
            R.string.dnd15, R.string.dnd16, R.string.dnd17, R.string.dnd18, R.string.dnd19,
            R.string.dnd20
        )
        return context.getString(ids[value.coerceIn(0, ids.size - 1)])
    }
}