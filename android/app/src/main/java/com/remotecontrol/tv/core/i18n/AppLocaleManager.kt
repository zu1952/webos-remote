package com.remotecontrol.tv.core.i18n

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale

enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    RU("ru"),
    KK("kk"),
    KY("ky"),
    UZ("uz"),
    EN("en")
}

object AppLocaleManager {

    @Volatile
    var currentLanguage: AppLanguage = AppLanguage.SYSTEM
        private set

    @Volatile
    private var appContextLanguageTag: String? = null

    fun updateCurrent(language: AppLanguage) {
        currentLanguage = language
    }

    fun updateAppContextLanguageTag(tag: String?) {
        appContextLanguageTag = tag?.trim()?.takeIf { it.isNotBlank() }
    }

    fun resolveEffectiveTag(language: AppLanguage, systemLanguageTag: String?): String = when (language) {
        AppLanguage.RU -> "ru"
        AppLanguage.KK -> "kk"
        AppLanguage.KY -> "ky"
        AppLanguage.UZ -> "uz"
        AppLanguage.EN -> "en"
        AppLanguage.SYSTEM -> {
            val normalized = systemLanguageTag.orEmpty().trim().lowercase()
            when {
                normalized.startsWith("ru") -> "ru"
                normalized.startsWith("kk") -> "kk"
                normalized.startsWith("ky") -> "ky"
                normalized.startsWith("uz") -> "uz"
                else -> "en"
            }
        }
    }

    fun systemLanguageTag(): String {
        appContextLanguageTag?.takeIf { it.isNotBlank() }?.let { return it }
        val sysTag = runCatching {
            Resources.getSystem().configuration.locales.get(0)?.language
        }.getOrNull()
        return sysTag?.takeIf { it.isNotBlank() } ?: Locale.getDefault().language
    }

    fun effectiveTag(language: AppLanguage = currentLanguage): String =
        resolveEffectiveTag(language, systemLanguageTag())

    fun isRussian(language: AppLanguage = currentLanguage): Boolean =
        effectiveTag(language) == "ru"

    fun tr(
        ru: String,
        en: String,
        kk: String = ru,
        ky: String = ru,
        uz: String = en
    ): String = when (effectiveTag()) {
        "ru" -> ru
        "kk" -> kk
        "ky" -> ky
        "uz" -> uz
        else -> en
    }

    fun speechRecognitionLocale(): String = when (effectiveTag()) {
        "ru" -> "ru-RU"
        "kk" -> "kk-KZ"
        "ky" -> "ky-KG"
        "uz" -> "uz-UZ"
        else -> "en-US"
    }

    fun youtubeHl(): String = effectiveTag()

    fun youtubeGl(): String = when (effectiveTag()) {
        "ru" -> "RU"
        "kk" -> "KZ"
        "ky" -> "KG"
        "uz" -> "UZ"
        else -> "US"
    }

    fun acceptLanguageHeader(): String = when (effectiveTag()) {
        "ru" -> "ru-RU,ru;q=0.9,en;q=0.8"
        "kk" -> "kk-KZ,kk;q=0.9,ru;q=0.8,en;q=0.7"
        "ky" -> "ky-KG,ky;q=0.9,ru;q=0.8,en;q=0.7"
        "uz" -> "uz-UZ,uz;q=0.9,ru;q=0.8,en;q=0.7"
        else -> "en-US,en;q=0.9"
    }

    fun wrapContext(base: Context, language: AppLanguage): Context {
        val baseLocaleTag = runCatching {
            base.resources.configuration.locales.get(0)?.language
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: Locale.getDefault().language
        updateAppContextLanguageTag(baseLocaleTag)
        val effectiveTag = resolveEffectiveTag(language, baseLocaleTag)
        val locale = Locale.forLanguageTag(effectiveTag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
