package com.remotecontrol.tv.core.brand

import com.remotecontrol.tv.core.i18n.AppLanguage
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder

class BrandConfigTest {

    @After
    fun tearDown() {
        AppLocaleManager.updateCurrent(AppLanguage.SYSTEM)
    }

    @Test
    fun buildsWhatsAppSupportUriWithModelSerialAndDiagnostics() {
        val uri = BrandConfig.buildSupportWhatsAppUri(
            modelName = "65HUB1",
            serialNumber = "SKJY107",
            diagnosticsSummary = "Wi-Fi: OK | VPN: OFF",
            phone = "+1 (555) 010-96-66",
            brand = "AcmeTV"
        )!!
        assertTrue(uri.startsWith("https://wa.me/15550109666?text="))
        assertTrue(uri.contains("65HUB1"))
        assertTrue(uri.contains("SKJY107"))
        assertTrue(uri.contains("AcmeTV"))
    }

    @Test
    fun localizesWhatsAppSupportMessageTemplateInEnglishAndRussian() {
        AppLocaleManager.updateCurrent(AppLanguage.EN)
        val enUri = BrandConfig.buildSupportWhatsAppUri(
            modelName = "65HUB1",
            serialNumber = "SKJY107",
            diagnosticsSummary = "Wi-Fi: Connected | VPN: Off",
            problemDescription = "YouTube does not open",
            city = "Almaty",
            macAddress = "AA:BB:CC:DD:EE:FF",
            tvSwVersion = "webOS23 (03.30.15)",
            tvActivitySummary = "YouTube | Audio: TV Speakers",
            appVersionSummary = "webOS Remote 0.2.0 (9), Android 15",
            issueCategory = "Apps (YouTube, etc.)",
            phone = "+1 (555) 010-96-66",
            brand = "AcmeTV"
        )!!
        val enDecoded = URLDecoder.decode(enUri.substringAfter("?text="), "UTF-8")
        assertTrue(enDecoded.contains("Hello! I need support for my AcmeTV TV."))
        assertTrue(enDecoded.contains("City: Almaty"))
        assertTrue(enDecoded.contains("Model: 65HUB1"))
        assertTrue(enDecoded.contains("Serial Number (S/N): SKJY107"))
        assertTrue(enDecoded.contains("MAC: AA:BB:CC:DD:EE:FF"))
        assertTrue(enDecoded.contains("TV Software: webOS23 (03.30.15)"))
        assertTrue(enDecoded.contains("Network: Wi-Fi: Connected | VPN: Off"))
        assertTrue(enDecoded.contains("On TV now: YouTube | Audio: TV Speakers"))
        assertTrue(enDecoded.contains("App: webOS Remote 0.2.0 (9), Android 15"))
        assertTrue(enDecoded.contains("Topic: Apps (YouTube, etc.)"))
        assertTrue(enDecoded.contains("Problem description:\nYouTube does not open"))

        AppLocaleManager.updateCurrent(AppLanguage.RU)
        val ruUri = BrandConfig.buildSupportWhatsAppUri(
            modelName = "65HUB1",
            serialNumber = "SKJY107",
            diagnosticsSummary = "Wi-Fi: Подключён | VPN: Выкл",
            problemDescription = "",
            city = "Алматы",
            phone = "+1 (555) 010-96-66",
            brand = "AcmeTV"
        )!!
        val ruDecoded = URLDecoder.decode(ruUri.substringAfter("?text="), "UTF-8")
        assertTrue(ruDecoded.contains("Здравствуйте! Нужна поддержка по ТВ AcmeTV."))
        assertTrue(ruDecoded.contains("Город: Алматы"))
        assertTrue(ruDecoded.contains("Модель: 65HUB1"))
        assertTrue(ruDecoded.contains("Серийный номер (S/N): SKJY107"))
        assertTrue(ruDecoded.contains("Сеть: Wi-Fi: Подключён | VPN: Выкл"))
        assertTrue(ruDecoded.contains("Описание проблемы: "))
    }

    @Test
    fun returnsNullWhenPhoneIsEmpty() {
        assertNull(
            BrandConfig.buildSupportWhatsAppUri(
                modelName = "65HUB1",
                serialNumber = "SKJY107",
                phone = "",
                brand = "AcmeTV"
            )
        )
    }
}
