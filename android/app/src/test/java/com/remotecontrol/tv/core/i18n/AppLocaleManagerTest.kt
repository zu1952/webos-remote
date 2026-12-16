package com.remotecontrol.tv.core.i18n

import org.junit.After
import org.junit.Assert.assertEquals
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
        AppLocaleManager.updateAppContextLanguageTag("kk")
        assertEquals("kk", AppLocaleManager.effectiveTag())
        assertEquals("kk", AppLocaleManager.youtubeHl())
        assertEquals("KZ", AppLocaleManager.youtubeGl())
    }

    @Test
    fun systemLanguageResolvesSupportedCentralAsianAndRussianLocalesAndFallsBackToEn() {
        assertEquals("ru", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "ru"))
        assertEquals("ru", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "ru-RU"))
        assertEquals("ru", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "RU"))
        assertEquals("kk", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "kk"))
        assertEquals("kk", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "kk-KZ"))
        assertEquals("ky", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "ky"))
        assertEquals("ky", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "ky-KG"))
        assertEquals("uz", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "uz"))
        assertEquals("uz", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "uz-Latn-UZ"))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "en"))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "en-US"))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, "de"))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, ""))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.SYSTEM, null))
    }

    @Test
    fun explicitLanguageOverridesSystemLocale() {
        assertEquals("ru", AppLocaleManager.resolveEffectiveTag(AppLanguage.RU, "en-US"))
        assertEquals("kk", AppLocaleManager.resolveEffectiveTag(AppLanguage.KK, "ru-RU"))
        assertEquals("ky", AppLocaleManager.resolveEffectiveTag(AppLanguage.KY, "en-US"))
        assertEquals("uz", AppLocaleManager.resolveEffectiveTag(AppLanguage.UZ, "ru-RU"))
        assertEquals("en", AppLocaleManager.resolveEffectiveTag(AppLanguage.EN, "ru-RU"))
    }

    @Test
    fun trAndLocaleHelpersSwitchAcrossAllFiveLanguages() {
        AppLocaleManager.updateCurrent(AppLanguage.RU)
        assertEquals("Привет", AppLocaleManager.tr("Привет", "Hello", "Сәлем", "Салам", "Salom"))
        assertEquals("ru-RU", AppLocaleManager.speechRecognitionLocale())
        assertEquals("ru", AppLocaleManager.youtubeHl())
        assertEquals("RU", AppLocaleManager.youtubeGl())

        AppLocaleManager.updateCurrent(AppLanguage.KK)
        assertEquals("Сәлем", AppLocaleManager.tr("Привет", "Hello", "Сәлем", "Салам", "Salom"))
        assertEquals("kk-KZ", AppLocaleManager.speechRecognitionLocale())
        assertEquals("kk", AppLocaleManager.youtubeHl())
        assertEquals("KZ", AppLocaleManager.youtubeGl())

        AppLocaleManager.updateCurrent(AppLanguage.KY)
        assertEquals("Салам", AppLocaleManager.tr("Привет", "Hello", "Сәлем", "Салам", "Salom"))
        assertEquals("ky-KG", AppLocaleManager.speechRecognitionLocale())
        assertEquals("ky", AppLocaleManager.youtubeHl())
        assertEquals("KG", AppLocaleManager.youtubeGl())

        AppLocaleManager.updateCurrent(AppLanguage.UZ)
        assertEquals("Salom", AppLocaleManager.tr("Привет", "Hello", "Сәлем", "Салам", "Salom"))
        assertEquals("uz-UZ", AppLocaleManager.speechRecognitionLocale())
        assertEquals("uz", AppLocaleManager.youtubeHl())
        assertEquals("UZ", AppLocaleManager.youtubeGl())

        AppLocaleManager.updateCurrent(AppLanguage.EN)
        assertEquals("Hello", AppLocaleManager.tr("Привет", "Hello", "Сәлем", "Салам", "Salom"))
        assertEquals("en-US", AppLocaleManager.speechRecognitionLocale())
        assertEquals("en", AppLocaleManager.youtubeHl())
        assertEquals("US", AppLocaleManager.youtubeGl())
    }
}
