package zenn.dilan.idecided

import android.content.Context
import android.content.SharedPreferences

object Prefs {

    private const val FILE = "decided_prefs"
    private const val KEY_MUTED = "muted"
    private const val KEY_LANG = "lang"
    private const val KEY_DAY_CARD = "day_card_"
    private const val KEY_DAY_LUCK = "day_luck_"

    private fun sp(context: Context): SharedPreferences =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun muted(context: Context): Boolean = sp(context).getBoolean(KEY_MUTED, false)

    fun setMuted(context: Context, value: Boolean) {
        sp(context).edit().putBoolean(KEY_MUTED, value).apply()
    }

    fun language(context: Context): String {
        val saved = sp(context).getString(KEY_LANG, null)
        if (saved != null) return saved
        val system = systemLanguage(context)
        sp(context).edit().putString(KEY_LANG, system).apply()
        return system
    }

    /** Язык системы при первом запуске: английский — если система англоязычная, иначе русский. */
    fun systemLanguage(context: Context): String =
        if (java.util.Locale.getDefault().language.equals("en", ignoreCase = true)) "en" else "ru"

    fun langPicked(context: Context): Boolean = flag(context, "lang_picked")
    fun setLangPicked(context: Context) = setFlag(context, "lang_picked", true)
    fun setLanguage(context: Context, lang: String) {
        sp(context).edit().putString(KEY_LANG, lang).putBoolean("f_lang_picked", true).apply()
    }

    fun question(context: Context, tool: String): String =
        sp(context).getString("question_" + tool, "") ?: ""

    fun saveQuestion(context: Context, tool: String, value: String) {
        sp(context).edit().putString("question_" + tool, value).apply()
    }

    fun clearQuestion(context: Context, tool: String) {
        sp(context).edit().remove("question_" + tool).apply()
    }
    fun dayCard(context: Context, day: Int): Int? {
        val v = sp(context).getInt(KEY_DAY_CARD + day, -1)
        return if (v < 0) null else v
    }

    fun saveDayCard(context: Context, day: Int, card: Int) {
        sp(context).edit().putInt(KEY_DAY_CARD + day, card).apply()
    }

    fun dayLuck(context: Context, day: Int): Int? {
        val v = sp(context).getInt(KEY_DAY_LUCK + day, -1)
        return if (v < 0) null else v
    }

    fun saveDayLuck(context: Context, day: Int, value: Int) {
        sp(context).edit().putInt(KEY_DAY_LUCK + day, value).apply()
        sp(context).edit().remove(KEY_DAY_LUCK + (day - 3)).apply()
    }

    fun notifIndex(context: Context): Int = sp(context).getInt("notif_idx", 0)

    fun setNotifIndex(context: Context, value: Int) {
        sp(context).edit().putInt("notif_idx", value).apply()
    }

    fun notifEnabled(context: Context): Boolean = sp(context).getBoolean("notif_on", true)

    fun setNotifEnabled(context: Context, value: Boolean) {
        sp(context).edit().putBoolean("notif_on", value).apply()
    }

    fun lastVisit(context: Context): Long = sp(context).getLong("last_visit", 0L)

    fun touchVisit(context: Context) {
        sp(context).edit().putLong("last_visit", System.currentTimeMillis()).apply()
    }

    fun awayIndex(context: Context): Int = sp(context).getInt("away_idx", 0)

    fun setAwayIndex(context: Context, value: Int) {
        sp(context).edit().putInt("away_idx", value).apply()
    }

    fun streakIndex(context: Context): Int = sp(context).getInt("streak_idx", 0)

    fun setStreakIndex(context: Context, value: Int) {
        sp(context).edit().putInt("streak_idx", value).apply()
    }

    fun flag(context: Context, key: String): Boolean = sp(context).getBoolean("f_" + key, false)

    fun setFlag(context: Context, key: String, value: Boolean) {
    sp(context).edit().putBoolean("f_" + key, value).apply()
    }

    fun counterGet(context: Context, key: String): Int = sp(context).getInt("c_" + key, 0)

    fun counterSet(context: Context, key: String, value: Int) {
    sp(context).edit().putInt("c_" + key, value).apply()
    }

    fun counterAdd(context: Context, key: String, delta: Int) {
    sp(context).edit().putInt("c_" + key, counterGet(context, key) + delta).apply()
    }

    fun sessionTools(context: Context): MutableSet<String> =
    sp(context).getStringSet("session_tools", emptySet())?.toMutableSet() ?: mutableSetOf()

    fun sessionAdd(context: Context, tool: String) {
    val set = sessionTools(context)
    set.add(tool)
    sp(context).edit().putStringSet("session_tools", set).apply()
    }

    fun stringSet(context: Context, key: String): Set<String> =
        sp(context).getStringSet("s_" + key, emptySet())?.toSet() ?: emptySet()

    fun stringSetPut(context: Context, key: String, values: Set<String>) {
        sp(context).edit().putStringSet("s_" + key, values).apply()
    }
    fun stringSetAdd(context: Context, key: String, value: String): Int {
        val set = stringSet(context, key).toMutableSet()
        set.add(value)
        sp(context).edit().putStringSet("s_" + key, set).apply()
        return set.size
    }
    fun sessionReset(context: Context) {
    sp(context).edit().putStringSet("session_tools", emptySet()).apply()
    }
}
