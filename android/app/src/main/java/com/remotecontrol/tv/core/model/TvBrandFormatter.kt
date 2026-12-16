package com.remotecontrol.tv.core.model

/**
 * Normalizes detected TV brands and builds consistent "<BRAND> Smart TV" display names.
 */
object TvBrandFormatter {

    private val NON_BRAND_VALUES = setOf(
        "unknown",
        "none",
        "null",
        "n/a",
        "webos",
        "webos tv",
        "smart tv",
        "tv",
        "lge-com",
        "generic",
        "default"
    )

    private val TRAILING_SUFFIX_REGEX = Regex(
        "(?:,|\\s)+(?:electronics|inc\\.?|corp\\.?|corporation|co\\.?,?\\s*ltd\\.?|ltd\\.?)$",
        RegexOption.IGNORE_CASE
    )

    private val IP_ADDRESS_REGEX = Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$")

    fun normalizeBrand(raw: String?): String? {
        var value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null

        if (value.startsWith("[") && value.endsWith("]") && value.length > 2) {
            value = value.substring(1, value.length - 1).trim()
        }

        while (true) {
            val stripped = value.replace(TRAILING_SUFFIX_REGEX, "").trim().trimEnd(',', '.')
            if (stripped == value) break
            value = stripped
        }

        value = value.replace(Regex("\\s+"), " ").trim()
        if (value.isEmpty() || value.lowercase() in NON_BRAND_VALUES) return null

        val lower = value.lowercase()
        if (lower == "lg" || lower == "lge") {
            return "LG"
        }

        return value
    }

    fun pickPreferredBrand(currentBrand: String?, candidateBrand: String?): String? {
        val current = normalizeBrand(currentBrand)
        val candidate = normalizeBrand(candidateBrand)
        if (candidate == null) return current
        if (current == null) return candidate

        if (current.equals("LG", ignoreCase = true) && !candidate.equals("LG", ignoreCase = true)) {
            return candidate
        }
        if (!current.equals("LG", ignoreCase = true) && candidate.equals("LG", ignoreCase = true)) {
            return current
        }
        return current
    }

    fun formatWebOsDeviceName(brand: String?): String {
        val normalized = normalizeBrand(brand)
        return if (normalized != null) {
            "$normalized Smart TV"
        } else {
            "Smart TV"
        }
    }

    fun shouldAutoRename(currentName: String?, newBrand: String): Boolean {
        val normalizedBrand = normalizeBrand(newBrand) ?: return false
        val trimmed = currentName?.trim().orEmpty()
        if (trimmed.isEmpty()) return true
        if (trimmed.equals(formatWebOsDeviceName(normalizedBrand), ignoreCase = true)) return false
        if (IP_ADDRESS_REGEX.matches(trimmed)) return true

        val lower = trimmed.lowercase()
        if (lower == "webos tv" || lower == "lg webos tv" || lower == "lg tv" || lower == "smart tv") {
            return true
        }
        if (lower.startsWith("[lg]")) return true
        if ((lower.contains("webos") || lower.contains("smart tv")) && !lower.startsWith("${normalizedBrand.lowercase()} ")) {
            return true
        }
        return false
    }

    fun applyDetectedBrand(
        device: TvDevice,
        rawBrand: String?,
        modelName: String? = null,
        serialNumber: String? = null,
        receiverType: String? = null
    ): TvDevice {
        val resolvedBrand = pickPreferredBrand(device.brand, rawBrand)
        val resolvedModel = modelName?.trim()?.takeIf { it.isNotEmpty() } ?: device.modelName
        val resolvedSerial = serialNumber?.trim()?.takeIf { it.isNotEmpty() } ?: device.serialNumber
        val resolvedReceiver = receiverType?.trim()?.takeIf { it.isNotEmpty() } ?: device.receiverType
        val resolvedName = if (resolvedBrand != null && shouldAutoRename(device.name, resolvedBrand)) {
            formatWebOsDeviceName(resolvedBrand)
        } else {
            device.name
        }
        return device.copy(
            brand = resolvedBrand,
            name = resolvedName,
            modelName = resolvedModel,
            serialNumber = resolvedSerial,
            receiverType = resolvedReceiver
        )
    }
}
