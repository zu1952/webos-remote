package com.remotecontrol.tv.network

import com.remotecontrol.tv.core.i18n.AppLanguage
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkDiagnosticsTest {

    @After
    fun tearDown() {
        AppLocaleManager.updateCurrent(AppLanguage.SYSTEM)
    }

    @Test
    fun prefersWlanOverCellularAndVpnInterfaces() {
        val candidates = listOf(
            "rmnet_data0" to "10.120.0.5",
            "tun0" to "10.8.0.2",
            "wlan0" to "192.168.1.50"
        )
        assertEquals("192.168.1.50", NetworkDiagnostics.selectPreferredLanIpv4(candidates))
    }

    @Test
    fun excludesVpnAndCellularEvenWhenAlone() {
        val candidates = listOf(
            "tun0" to "10.8.0.2",
            "rmnet_data1" to "10.200.1.4",
            "pdp0" to "10.0.0.9"
        )
        assertNull(NetworkDiagnostics.selectPreferredLanIpv4(candidates))
    }

    @Test
    fun prefersEthernetOverUnknownAndRejectsPublicOrLoopback() {
        val candidates = listOf(
            "lo" to "127.0.0.1",
            "bridge0" to "192.168.50.2",
            "eth0" to "192.168.1.88",
            "wlan0" to "8.8.8.8"
        )
        assertEquals("192.168.1.88", NetworkDiagnostics.selectPreferredLanIpv4(candidates))
    }

    @Test
    fun formatsNetworkSummaryWithoutLocalIpAddressesOrPorts() {
        AppLocaleManager.updateCurrent(AppLanguage.RU)
        val report = NetworkDiagnosticsReport(
            wifiConnected = true,
            vpnActive = false,
            localIpv4 = "192.168.8.21",
            targetIp = "192.168.8.35",
            port3001Open = true,
            port3000Open = false,
            latencyMs = 13L
        )
        val summary = NetworkDiagnostics.formatSummary(
            report = report,
            tvConnectionType = "wifi",
            tvOnInternet = true
        )
        assertTrue(summary.contains("Wi-Fi: Подключён"))
        assertTrue(summary.contains("VPN: Выкл"))
        assertTrue(summary.contains("Связь с ТВ: ОК"))
        assertTrue(summary.contains("ТВ: Wi-Fi (интернет ОК)"))
        assertFalse(summary.contains("192.168."))
        assertFalse(summary.contains("Phone IP"))
        assertFalse(summary.contains("3001"))
        assertFalse(summary.contains("3000"))

        val wiredNoInternet = NetworkDiagnostics.formatSummary(
            report = report,
            tvConnectionType = "wired",
            tvOnInternet = false
        )
        assertTrue(wiredNoInternet.contains("ТВ: Кабель (нет интернета)"))

        val connectedOverridesStaleProbe = NetworkDiagnostics.formatSummary(
            report = NetworkDiagnosticsReport(
                wifiConnected = true,
                vpnActive = false,
                localIpv4 = "192.168.8.21",
                targetIp = "192.168.8.35",
                port3001Open = false,
                port3000Open = false,
                latencyMs = null
            ),
            isTvConnected = true
        )
        assertTrue(connectedOverridesStaleProbe.contains("Связь с ТВ: ОК"))
        assertFalse(connectedOverridesStaleProbe.contains("Нет связи"))
    }

    @Test
    fun parsesDetectedCityJsonAndRejectsErrors() {
        assertEquals(
            "Алматы",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"Алматы"}""")
        )
        assertEquals(
            "Алматы",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"Алма-Ата"}""")
        )
        assertEquals(
            "Алматы",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"Almaty"}""", languageTag = "ru")
        )
        assertEquals(
            "Almaty",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"  Almaty  "}""", languageTag = "en")
        )
        assertEquals(
            "Астана",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"Нур-Султан"}""")
        )
        assertEquals(
            "Шымкент",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"Чимкент"}""")
        )
        assertEquals(
            "Конаев",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"Капчагай"}""")
        )
        assertEquals(
            "Жезказган",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"Джезказган"}""")
        )
        assertEquals(
            "Бишкек",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"Фрунзе"}""")
        )
        assertEquals(
            "Каракол",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"Пржевальск"}""")
        )
        assertEquals(
            "Худжанд",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"Ленинабад"}""")
        )
        assertEquals(
            "Бохтар",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"Курган-Тюбе"}""")
        )
        assertEquals(
            "Туркменабат",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"Чарджоу"}""")
        )
        assertEquals(
            "Ташкент",
            NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":"Ташкент"}""")
        )
        assertNull(NetworkDiagnostics.parseDetectedCityJson("""{"success":false,"city":"Almaty"}"""))
        assertNull(NetworkDiagnostics.parseDetectedCityJson("""{"success":true,"city":null}"""))
        assertNull(NetworkDiagnostics.parseDetectedCityJson("""not json"""))
    }
}
