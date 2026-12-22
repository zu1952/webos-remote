package com.remotecontrol.tv.core.i18n

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLocaleManagerTest {

    @After
    fun tearDown() {
        AppLocaleManager.updateCurrent(AppLanguage.SYSTEM)
        AppLocaleManager.updateAppContextLanguageTag(null)
    }

    @Test
    fun systemModeUsesAppContextLanguageTagWhenSet() {
        AppLocaleManager.updateCurrent(AppLanguage.SYSTEM)
        AppLocaleManager.updateAppContextLanguageTag("ar-AE")
        assertEquals("ar-AE", AppLocaleManager.effectiveTag())
        assertEquals("ar", AppLocaleManager.youtubeHl())
        assertEquals("AE", AppLocaleManager.youtubeGl())
        assertTrue(AppLocaleManager.isRtl())
    }

    @Test
    fun systemLanguageResolvesSupportedWorldLocalesAndFallsBackToEn() {
        assertEquals("ru", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "ru"))
        assertEquals("ru", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "ru-RU"))
        assertEquals("ru", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "RU"))
        assertEquals("fr", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "fr"))
        assertEquals("fr", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "fr-FR"))
        assertEquals("es", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "es"))
        assertEquals("es", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "es-MX"))
        assertEquals("de", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "de"))
        assertEquals("de", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "de-DE"))
        assertEquals("ar-AE", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "ar"))
        assertEquals("ar-AE", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "ar-AE"))
        assertEquals("zh-Hant", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "zh-Hant"))
        assertEquals("zh-Hant", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "zh-TW"))
        assertEquals("zh-Hant", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "zh-HK"))
        assertEquals("zh-Hant", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "zh-MO"))
        assertEquals("zh-Hant", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "zh_TW"))
        assertEquals("ko", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "ko"))
        assertEquals("ko", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "ko-KR"))
        assertEquals("ja", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "ja"))
        assertEquals("ja", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "ja-JP"))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "en"))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "en-US"))
        // Removed regional and unsupported locales fall back to English
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "kk"))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "ky"))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "uz"))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "zh-CN"))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "pt"))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, ""))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, null))
    }

    @Test
    fun explicitLanguageOverridesSystemLocale() {
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.EN, "ru-RU"))
        assertEquals("ru", AppLocaleManager.resolveEffectiveTag(AppLanguage.RU, "en-US"))
        assertEquals("fr", AppLocaleManager.resolveEffectiveTag(AppLanguage.FR, "en-US"))
        assertEquals("es", AppLocaleManager.resolveEffectiveTag(AppLanguage.ES, "en-US"))
        assertEquals("de", AppLocaleManager.resolveEffectiveTag(AppLanguage.DE, "en-US"))
        assertEquals("ar-AE", AppLocaleManager.resolveEffectiveTag(AppLanguage.AR, "en-US"))
        assertEquals("zh-Hant", AppLocaleManager.resolveEffectiveTag(AppLanguage.ZH_HANT, "en-US"))
        assertEquals("ko", AppLocaleManager.resolveEffectiveTag(AppLanguage.KO, "en-US"))
        assertEquals("ja", AppLocaleManager.resolveEffectiveTag(AppLanguage.JA, "en-US"))
    }

    @Test
    fun trAndLocaleHelpersSwitchAcrossAllNineLanguages() {
        fun sampleTr() = AppLocaleManager.tr(
            ru = "Привет",
            en = "Hello",
            fr = "Bonjour",
            es = "Hola",
            de = "Hallo",
            ar = "مرحباً",
            zhHant = "你好",
            ko = "안녕하세요",
            ja = "こんにちは"
        )

        AppLocaleManager.updateCurrent(AppLanguage.EN)
        assertEquals("Hello", sampleTr())
        assertEquals("en-US", AppLocaleManager.speechRecognitionLocale())
        assertEquals("en", AppLocaleManager.youtubeHl())
        assertEquals("US", AppLocaleManager.youtubeGl())
        assertEquals("en-US,en;q=0.9", AppLocaleManager.acceptLanguageHeader())
        assertFalse(AppLocaleManager.isRtl())

        AppLocaleManager.updateCurrent(AppLanguage.RU)
        assertEquals("Привет", sampleTr())
        assertEquals("ru-RU", AppLocaleManager.speechRecognitionLocale())
        assertEquals("ru", AppLocaleManager.youtubeHl())
        assertEquals("RU", AppLocaleManager.youtubeGl())
        assertEquals("ru-RU,ru;q=0.9,en;q=0.8", AppLocaleManager.acceptLanguageHeader())
        assertFalse(AppLocaleManager.isRtl())

        AppLocaleManager.updateCurrent(AppLanguage.FR)
        assertEquals("Bonjour", sampleTr())
        assertEquals("fr-FR", AppLocaleManager.speechRecognitionLocale())
        assertEquals("fr", AppLocaleManager.youtubeHl())
        assertEquals("FR", AppLocaleManager.youtubeGl())
        assertEquals("fr-FR,fr;q=0.9,en;q=0.8", AppLocaleManager.acceptLanguageHeader())
        assertFalse(AppLocaleManager.isRtl())

        AppLocaleManager.updateCurrent(AppLanguage.ES)
        assertEquals("Hola", sampleTr())
        assertEquals("es-ES", AppLocaleManager.speechRecognitionLocale())
        assertEquals("es", AppLocaleManager.youtubeHl())
        assertEquals("ES", AppLocaleManager.youtubeGl())
        assertEquals("es-ES,es;q=0.9,en;q=0.8", AppLocaleManager.acceptLanguageHeader())
        assertFalse(AppLocaleManager.isRtl())

        AppLocaleManager.updateCurrent(AppLanguage.DE)
        assertEquals("Hallo", sampleTr())
        assertEquals("de-DE", AppLocaleManager.speechRecognitionLocale())
        assertEquals("de", AppLocaleManager.youtubeHl())
        assertEquals("DE", AppLocaleManager.youtubeGl())
        assertEquals("de-DE,de;q=0.9,en;q=0.8", AppLocaleManager.acceptLanguageHeader())
        assertFalse(AppLocaleManager.isRtl())

        AppLocaleManager.updateCurrent(AppLanguage.AR)
        assertEquals("مرحباً", sampleTr())
        assertEquals("ar-AE", AppLocaleManager.speechRecognitionLocale())
        assertEquals("ar", AppLocaleManager.youtubeHl())
        assertEquals("AE", AppLocaleManager.youtubeGl())
        assertEquals("ar-AE,ar;q=0.9,en;q=0.8", AppLocaleManager.acceptLanguageHeader())
        assertTrue(AppLocaleManager.isRtl())

        AppLocaleManager.updateCurrent(AppLanguage.ZH_HANT)
        assertEquals("你好", sampleTr())
        assertEquals("zh-TW", AppLocaleManager.speechRecognitionLocale())
        assertEquals("zh-TW", AppLocaleManager.youtubeHl())
        assertEquals("TW", AppLocaleManager.youtubeGl())
        assertEquals("zh-TW,zh-Hant;q=0.9,zh;q=0.8,en;q=0.7", AppLocaleManager.acceptLanguageHeader())
        assertFalse(AppLocaleManager.isRtl())

        AppLocaleManager.updateCurrent(AppLanguage.KO)
        assertEquals("안녕하세요", sampleTr())
        assertEquals("ko-KR", AppLocaleManager.speechRecognitionLocale())
        assertEquals("ko", AppLocaleManager.youtubeHl())
        assertEquals("KR", AppLocaleManager.youtubeGl())
        assertEquals("ko-KR,ko;q=0.9,en;q=0.8", AppLocaleManager.acceptLanguageHeader())
        assertFalse(AppLocaleManager.isRtl())

        AppLocaleManager.updateCurrent(AppLanguage.JA)
        assertEquals("こんにちは", sampleTr())
        assertEquals("ja-JP", AppLocaleManager.speechRecognitionLocale())
        assertEquals("ja", AppLocaleManager.youtubeHl())
        assertEquals("JP", AppLocaleManager.youtubeGl())
        assertEquals("ja-JP,ja;q=0.9,en;q=0.8", AppLocaleManager.acceptLanguageHeader())
        assertFalse(AppLocaleManager.isRtl())
    }
}
