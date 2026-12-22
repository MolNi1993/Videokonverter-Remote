package app.videokonverterremote

import android.content.Context
import android.content.res.Configuration
import androidx.core.content.edit
import java.util.Locale

/** Sprache der App, unabhängig von der Systemsprache. */
object Language {
    val ALL = listOf(
        "en" to "English", "de" to "Deutsch", "zh" to "中文（普通话）", "hi" to "हिन्दी", "es" to "Español", "fr" to "Français",
        "ar" to "العربية", "bn" to "বাংলা", "pt" to "Português", "ru" to "Русский", "ur" to "اردو",
    )

    private fun prefs(c: Context) = c.getSharedPreferences("remote", Context.MODE_PRIVATE)

    fun code(c: Context): String = prefs(c).getString("language", null) ?: BuildConfig.DEFAULT_LANGUAGE

    /** Falsch nur beim allerersten Start, dann erscheint die Sprachauswahl. */
    fun chosen(c: Context): Boolean = !BuildConfig.ASK_LANGUAGE || prefs(c).contains("language")

    fun choose(app: App, code: String) {
        prefs(app).edit { putString("language", code) }
        app.applyLanguage()
    }

    /** Kontext, dessen Texte und Schreibrichtung der gewählten Sprache folgen (Ziffern immer 0–9). */
    fun wrap(base: Context): Context {
        val locale = Locale.forLanguageTag(code(base) + "-u-nu-latn")
        Locale.setDefault(locale)
        return base.createConfigurationContext(Configuration().apply { setLocale(locale); setLayoutDirection(locale) })
    }
}
