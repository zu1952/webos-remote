package com.remotecontrol.tv.core.brand

import com.remotecontrol.tv.BuildConfig
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import java.net.URLEncoder

object BrandConfig {
    val brandName: String get() = BuildConfig.BRAND_NAME
    val appDisplayName: String get() = BuildConfig.APP_DISPLAY_NAME
    val webOsAppId: String get() = BuildConfig.WEBOS_APP_ID
    val webOsVendorId: String get() = BuildConfig.WEBOS_VENDOR_ID
    val supportWhatsAppPhone: String get() = BuildConfig.SUPPORT_WHATSAPP_PHONE
    val supportWebsiteUrl: String get() = BuildConfig.SUPPORT_WEBSITE_URL
    val warrantyUrl: String get() = BuildConfig.WARRANTY_URL
    val privacyPolicyUrl: String get() = BuildConfig.PRIVACY_POLICY_URL
    val supportedSeries: String get() = BuildConfig.SUPPORTED_SERIES
    val isBrandedOem: Boolean get() = BuildConfig.IS_BRANDED_OEM
    val primaryAccentHex: Long get() = BuildConfig.PRIMARY_ACCENT_HEX
    val secondaryAccentHex: Long get() = BuildConfig.SECONDARY_ACCENT_HEX
    val versionName: String get() = BuildConfig.VERSION_NAME
    val versionCode: Int get() = BuildConfig.VERSION_CODE
    val fullVersionLabel: String get() = "$versionName ($versionCode)"
    val defaultSupportCity: String
        get() = if (isBrandedOem) {
            AppLocaleManager.tr(
                ru = "Алматы",
                en = "Almaty",
                fr = "Almaty",
                es = "Almaty",
                de = "Almaty",
                ar = "ألماتي",
                zhHant = "阿拉木圖",
                ko = "알마티",
                ja = "アルマトイ"
            )
        } else {
            ""
        }

    fun buildSupportWhatsAppUri(
        modelName: String?,
        serialNumber: String?,
        diagnosticsSummary: String? = null,
        problemDescription: String? = null,
        city: String? = null,
        macAddress: String? = null,
        tvSwVersion: String? = null,
        tvActivitySummary: String? = null,
        appVersionSummary: String? = null,
        issueCategory: String? = null,
        phone: String = supportWhatsAppPhone,
        brand: String = brandName.ifBlank { appDisplayName }
    ): String? {
        val cleanPhone = phone.filter { it.isDigit() }
        if (cleanPhone.isEmpty()) return null

        val lines = buildList {
            add(
                AppLocaleManager.tr(
                    ru = "Здравствуйте! Нужна поддержка по ТВ $brand.",
                    en = "Hello! I need support for my $brand TV.",
                    fr = "Bonjour ! J'ai besoin d'assistance pour mon téléviseur $brand.",
                    es = "¡Hola! Necesito soporte para mi televisor $brand.",
                    de = "Hallo! Ich brauche Unterstützung für meinen $brand-Fernseher.",
                    ar = "مرحباً! أحتاج إلى دعم لتلفاز $brand الخاص بي.",
                    zhHant = "您好！我需要 $brand 電視的支援。",
                    ko = "안녕하세요! $brand TV 지원이 필요합니다.",
                    ja = "こんにちは！$brand テレビのサポートが必要です。"
                )
            )
            city?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Город: $it",
                        en = "City: $it",
                        fr = "Ville : $it",
                        es = "Ciudad: $it",
                        de = "Stadt: $it",
                        ar = "المدينة: $it",
                        zhHant = "城市：$it",
                        ko = "도시: $it",
                        ja = "都市：$it"
                    )
                )
            }
            modelName?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Модель: $it",
                        en = "Model: $it",
                        fr = "Modèle : $it",
                        es = "Modelo: $it",
                        de = "Modell: $it",
                        ar = "الطراز: $it",
                        zhHant = "型號：$it",
                        ko = "모델: $it",
                        ja = "モデル：$it"
                    )
                )
            }
            serialNumber?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Серийный номер (S/N): $it",
                        en = "Serial Number (S/N): $it",
                        fr = "Numéro de série (S/N) : $it",
                        es = "Número de serie (S/N): $it",
                        de = "Seriennummer (S/N): $it",
                        ar = "الرقم التسلسلي (S/N): $it",
                        zhHant = "序號 (S/N)：$it",
                        ko = "일련번호 (S/N): $it",
                        ja = "シリアル番号 (S/N)：$it"
                    )
                )
            }
            macAddress?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add("MAC: $it")
            }
            tvSwVersion?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Версия ПО: $it",
                        en = "TV Software: $it",
                        fr = "Logiciel TV : $it",
                        es = "Software del TV: $it",
                        de = "TV-Software: $it",
                        ar = "برنامج التلفاز: $it",
                        zhHant = "電視軟體：$it",
                        ko = "TV 소프트웨어: $it",
                        ja = "TVソフトウェア：$it"
                    )
                )
            }
            diagnosticsSummary?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Сеть: $it",
                        en = "Network: $it",
                        fr = "Réseau : $it",
                        es = "Red: $it",
                        de = "Netzwerk: $it",
                        ar = "الشبكة: $it",
                        zhHant = "網路：$it",
                        ko = "네트워크: $it",
                        ja = "ネットワーク：$it"
                    )
                )
            }
            tvActivitySummary?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Сейчас на ТВ: $it",
                        en = "On TV now: $it",
                        fr = "Sur la TV actuellement : $it",
                        es = "Ahora en el TV: $it",
                        de = "Aktuell auf dem TV: $it",
                        ar = "على التلفاز الآن: $it",
                        zhHant = "電視目前內容：$it",
                        ko = "현재 TV 화면: $it",
                        ja = "現在のテレビ画面：$it"
                    )
                )
            }
            appVersionSummary?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Приложение: $it",
                        en = "App: $it",
                        fr = "Application : $it",
                        es = "Aplicación: $it",
                        de = "App: $it",
                        ar = "التطبيق: $it",
                        zhHant = "應用程式：$it",
                        ko = "앱: $it",
                        ja = "アプリ：$it"
                    )
                )
            }
            issueCategory?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Тема: $it",
                        en = "Topic: $it",
                        fr = "Sujet : $it",
                        es = "Tema: $it",
                        de = "Thema: $it",
                        ar = "الموضوع: $it",
                        zhHant = "主題：$it",
                        ko = "주제: $it",
                        ja = "トピック：$it"
                    )
                )
            }
            val problemLabel = AppLocaleManager.tr(
                ru = "Описание проблемы:",
                en = "Problem description:",
                fr = "Description du problème :",
                es = "Descripción del problema:",
                de = "Problembeschreibung:",
                ar = "وصف المشكلة:",
                zhHant = "問題描述：",
                ko = "문제 설명:",
                ja = "問題の説明："
            )
            add("")
            val cleanProblem = problemDescription?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanProblem != null) {
                add(problemLabel)
                add(cleanProblem)
            } else {
                add("$problemLabel ")
            }
        }
        val text = URLEncoder.encode(lines.joinToString("\n"), "UTF-8")
            .replace("+", "%20")
        return "https://wa.me/$cleanPhone?text=$text"
    }
}
