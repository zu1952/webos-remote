package com.remotecontrol.tv.network

import com.remotecontrol.tv.core.i18n.AppLanguage
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTestServerTest {

    @After
    fun tearDown() {
        AppLocaleManager.updateCurrent(AppLanguage.SYSTEM)
    }

    @Test
    fun buildsValidHtmlPageForEveryPattern() {
        AppLocaleManager.updateCurrent(AppLanguage.EN)
        for (pattern in ScreenTestPattern.entries) {
            val html = ScreenTestServer.buildHtmlPage(pattern)
            assertTrue(html.contains("<!DOCTYPE html>"))
            assertTrue(html.contains("<html lang=\"en\">"))
            assertTrue(html.contains("var idx = Math.max(0, order.indexOf('${pattern.key}'))"))
            assertTrue(html.contains("Dead Pixel Test: RED"))
            assertTrue(html.contains("Uniformity / DSE Test"))
            assertTrue(html.contains("/state?ts="))
            assertTrue(html.contains("XMLHttpRequest"))
        }
    }

    @Test
    fun localizesHtmlPageForRussianArabicAndJapanese() {
        AppLocaleManager.updateCurrent(AppLanguage.RU)
        val ruHtml = ScreenTestServer.buildHtmlPage(ScreenTestPattern.DEAD_PIXELS_RED)
        assertTrue(ruHtml.contains("<html lang=\"ru\">"))
        assertTrue(ruHtml.contains("Тест битых пикселей: КРАСНЫЙ"))

        AppLocaleManager.updateCurrent(AppLanguage.AR)
        val arHtml = ScreenTestServer.buildHtmlPage(ScreenTestPattern.DEAD_PIXELS_RED)
        assertTrue(arHtml.contains("<html lang=\"ar-AE\" dir=\"rtl\">"))
        assertTrue(arHtml.contains("اختبار البكسلات الميتة: أحمر"))

        AppLocaleManager.updateCurrent(AppLanguage.JA)
        val jaHtml = ScreenTestServer.buildHtmlPage(ScreenTestPattern.DEAD_PIXELS_RED)
        assertTrue(jaHtml.contains("<html lang=\"ja\">"))
        assertTrue(jaHtml.contains("ドット抜けテスト：赤"))
    }

    @Test
    fun extractsPatternFromHttpRequestLine() {
        assertEquals(
            "gray",
            ScreenTestServer.extractPatternFromRequestLine("GET /?pattern=gray&ts=12345 HTTP/1.1")
        )
        assertEquals(
            ScreenTestPattern.DEAD_PIXELS_BLUE,
            ScreenTestPattern.fromKey(
                ScreenTestServer.extractPatternFromRequestLine("GET /?pattern=blue HTTP/1.1")
            )
        )
        assertEquals(
            ScreenTestPattern.CONTRAST_CALIBRATION,
            ScreenTestPattern.fromKey(
                ScreenTestServer.extractPatternFromRequestLine("GET / HTTP/1.1")
            )
        )
    }

    @Test
    fun extractsPathFromHttpRequestLine() {
        assertEquals(
            "/",
            ScreenTestServer.extractPathFromRequestLine("GET /?pattern=gray&ts=1 HTTP/1.1")
        )
        assertEquals(
            "/state",
            ScreenTestServer.extractPathFromRequestLine("GET /state?ts=123 HTTP/1.1")
        )
        assertEquals(
            "/favicon.ico",
            ScreenTestServer.extractPathFromRequestLine("GET /favicon.ico HTTP/1.1")
        )
    }

    @Test
    fun stepsSolidFillWithWrapAround() {
        assertEquals(
            ScreenTestPattern.DEAD_PIXELS_GREEN,
            ScreenTestPattern.stepSolidFill(ScreenTestPattern.DEAD_PIXELS_RED, 1)
        )
        assertEquals(
            ScreenTestPattern.UNIFORMITY_GRAY,
            ScreenTestPattern.stepSolidFill(ScreenTestPattern.DEAD_PIXELS_RED, -1)
        )
        assertEquals(
            ScreenTestPattern.DEAD_PIXELS_RED,
            ScreenTestPattern.stepSolidFill(ScreenTestPattern.UNIFORMITY_GRAY, 1)
        )
        assertEquals(
            ScreenTestPattern.DEAD_PIXELS_RED,
            ScreenTestPattern.stepSolidFill(ScreenTestPattern.CONTRAST_CALIBRATION, 1)
        )
    }

    @Test
    fun incrementsRevisionAndBuildsStateJsonOnSetPattern() {
        val server = ScreenTestServer()
        val rev1 = server.setPattern(ScreenTestPattern.DEAD_PIXELS_BLUE)
        assertEquals("""{"pattern":"blue","rev":$rev1}""", server.buildStateJson())

        val rev2 = server.setPattern(ScreenTestPattern.CONTRAST_CALIBRATION)
        assertEquals(rev1 + 1L, rev2)
        assertEquals("""{"pattern":"calibration","rev":$rev2}""", server.buildStateJson())
    }
}
