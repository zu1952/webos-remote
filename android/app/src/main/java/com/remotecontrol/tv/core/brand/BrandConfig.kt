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
                kk = "Алматы",
                ky = "Алматы",
                uz = "Almati"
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
                    kk = "Сәлеметсіз бе! $brand теледидары бойынша қолдау қажет.",
                    ky = "Саламатсызбы! $brand сыналгысы боюнча колдоо керек.",
                    uz = "Assalomu alaykum! $brand televizori böyiça yordam kerak."
                )
            )
            city?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Город: $it",
                        en = "City: $it",
                        kk = "Қала: $it",
                        ky = "Шаар: $it",
                        uz = "Şahar: $it"
                    )
                )
            }
            modelName?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Модель: $it",
                        en = "Model: $it",
                        kk = "Модель: $it",
                        ky = "Модели: $it",
                        uz = "Model: $it"
                    )
                )
            }
            serialNumber?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Серийный номер (S/N): $it",
                        en = "Serial Number (S/N): $it",
                        kk = "Сериялық нөмір (S/N): $it",
                        ky = "Сериялык номери (S/N): $it",
                        uz = "Seriya raqami (S/N): $it"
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
                        kk = "БҚ нұсқасы: $it",
                        ky = "ПТ версиясы: $it",
                        uz = "Dastur versiyasi: $it"
                    )
                )
            }
            diagnosticsSummary?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Сеть: $it",
                        en = "Network: $it",
                        kk = "Желі: $it",
                        ky = "Тармак: $it",
                        uz = "Tarmoq: $it"
                    )
                )
            }
            tvActivitySummary?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Сейчас на ТВ: $it",
                        en = "On TV now: $it",
                        kk = "Қазір ТД-да: $it",
                        ky = "Азыр ТВда: $it",
                        uz = "Hozir TVda: $it"
                    )
                )
            }
            appVersionSummary?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Приложение: $it",
                        en = "App: $it",
                        kk = "Қосымша: $it",
                        ky = "Тиркеме: $it",
                        uz = "Ilova: $it"
                    )
                )
            }
            issueCategory?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(
                    AppLocaleManager.tr(
                        ru = "Тема: $it",
                        en = "Topic: $it",
                        kk = "Тақырып: $it",
                        ky = "Темасы: $it",
                        uz = "Mavzu: $it"
                    )
                )
            }
            val problemLabel = AppLocaleManager.tr(
                ru = "Описание проблемы:",
                en = "Problem description:",
                kk = "Мәселе сипаттамасы:",
                ky = "Көйгөйдүн сүрөттөмөсү:",
                uz = "Muammo tavsifi:"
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
