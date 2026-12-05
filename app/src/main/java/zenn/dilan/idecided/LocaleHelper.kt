package zenn.dilan.idecided

import android.content.Context
import android.content.res.Configuration

object LocaleHelper {

    fun wrap(base: Context): Context {
        val lang = Prefs.language(base)
        val config = Configuration(base.resources.configuration)
        val locale = java.util.Locale(lang)
        java.util.Locale.setDefault(locale)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}
