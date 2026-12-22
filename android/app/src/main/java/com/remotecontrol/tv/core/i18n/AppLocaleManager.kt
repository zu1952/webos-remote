package com.remotecontrol.tv.core.i18n

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale

enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    EN("en"),
    RU("ru"),
    FR("fr"),
    ES("es"),
    DE("de"),
    AR("ar-AE"),
    ZH_HANT("zh-Hant"),
    KO("ko"),
    JA("ja")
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
        AppLanguage.EN -> "en"
        AppLanguage.RU -> "ru"
        AppLanguage.FR -> "fr"
        AppLanguage.ES -> "es"
        AppLanguage.DE -> "de"
        AppLanguage.AR -> "ar-AE"
        AppLanguage.ZH_HANT -> "zh-Hant"
        AppLanguage.KO -> "ko"
        AppLanguage.JA -> "ja"
        AppLanguage.SYSTEM -> {
            val normalized = systemLanguageTag.orEmpty().trim().lowercase().replace('_', '-')
            when {
                normalized.startsWith("ru") -> "ru"
                normalized.startsWith("fr") -> "fr"
                normalized.startsWith("es") -> "es"
                normalized.startsWith("de") -> "de"
                normalized.startsWith("ar") -> "ar-AE"
                normalized.startsWith("zh-hant") ||
                    normalized.startsWith("zh-tw") ||
                    normalized.startsWith("zh-hk") ||
                    normalized.startsWith("zh-mo") -> "zh-Hant"
                normalized.startsWith("ko") -> "ko"
                normalized.startsWith("ja") -> "ja"
                else -> "en"
            }
        }
    }

    fun systemLanguageTag(): String {
        appContextLanguageTag?.takeIf { it.isNotBlank() }?.let { return it }
        val sysTag = runCatching {
            Resources.getSystem().configuration.locales.get(0)?.toLanguageTag()
        }.getOrNull()
        return sysTag?.takeIf { it.isNotBlank() && it != "und" } ?: Locale.getDefault().toLanguageTag()
    }

    fun effectiveTag(language: AppLanguage = currentLanguage): String =
        resolveEffectiveTag(language, systemLanguageTag())

    fun isRussian(language: AppLanguage = currentLanguage): Boolean =
        effectiveTag(language) == "ru"

    fun isRtl(language: AppLanguage = currentLanguage): Boolean =
        effectiveTag(language).startsWith("ar")

    fun tr(
        ru: String,
        en: String,
        fr: String = en,
        es: String = en,
        de: String = en,
        ar: String = en,
        zhHant: String = en,
        ko: String = en,
        ja: String = en
    ): String = when (effectiveTag()) {
        "ru" -> ru
        "fr" -> fr
        "es" -> es
        "de" -> de
        "ar-AE" -> ar
        "zh-Hant" -> zhHant
        "ko" -> ko
        "ja" -> ja
        else -> en
    }

    fun speechRecognitionLocale(): String = when (effectiveTag()) {
        "ru" -> "ru-RU"
        "fr" -> "fr-FR"
        "es" -> "es-ES"
        "de" -> "de-DE"
        "ar-AE" -> "ar-AE"
        "zh-Hant" -> "zh-TW"
        "ko" -> "ko-KR"
        "ja" -> "ja-JP"
        else -> "en-US"
    }

    fun youtubeHl(): String = when (effectiveTag()) {
        "ar-AE" -> "ar"
        "zh-Hant" -> "zh-TW"
        else -> effectiveTag()
    }

    fun youtubeGl(): String = when (effectiveTag()) {
        "ru" -> "RU"
        "fr" -> "FR"
        "es" -> "ES"
        "de" -> "DE"
        "ar-AE" -> "AE"
        "zh-Hant" -> "TW"
        "ko" -> "KR"
        "ja" -> "JP"
        else -> "US"
    }

    fun acceptLanguageHeader(): String = when (effectiveTag()) {
        "ru" -> "ru-RU,ru;q=0.9,en;q=0.8"
        "fr" -> "fr-FR,fr;q=0.9,en;q=0.8"
        "es" -> "es-ES,es;q=0.9,en;q=0.8"
        "de" -> "de-DE,de;q=0.9,en;q=0.8"
        "ar-AE" -> "ar-AE,ar;q=0.9,en;q=0.8"
        "zh-Hant" -> "zh-TW,zh-Hant;q=0.9,zh;q=0.8,en;q=0.7"
        "ko" -> "ko-KR,ko;q=0.9,en;q=0.8"
        "ja" -> "ja-JP,ja;q=0.9,en;q=0.8"
        else -> "en-US,en;q=0.9"
    }

    fun wrapContext(base: Context, language: AppLanguage): Context {
        val baseLocaleTag = runCatching {
            base.resources.configuration.locales.get(0)?.toLanguageTag()
        }.getOrNull()?.takeIf { it.isNotBlank() && it != "und" } ?: Locale.getDefault().toLanguageTag()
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
