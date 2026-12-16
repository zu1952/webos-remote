import Foundation

enum TvBrandFormatter {
    private static let nonBrandValues: Set<String> = [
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
    ]

    private static let trailingSuffixRegex = try! NSRegularExpression(
        pattern: "(?:,|\\s)+(?:electronics|inc\\.?|corp\\.?|corporation|co\\.?,?\\s*ltd\\.?|ltd\\.?)$",
        options: [.caseInsensitive]
    )

    private static let ipAddressRegex = try! NSRegularExpression(
        pattern: "^\\d{1,3}(?:\\.\\d{1,3}){3}$",
        options: []
    )

    private static let whitespaceRegex = try! NSRegularExpression(
        pattern: "\\s+",
        options: []
    )

    static func normalizeBrand(_ raw: String?) -> String? {
        var value = (raw ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        guard !value.isEmpty else { return nil }

        if value.hasPrefix("[") && value.hasSuffix("]") && value.count > 2 {
            value = String(value.dropFirst().dropLast()).trimmingCharacters(in: .whitespacesAndNewlines)
        }

        while true {
            let range = NSRange(value.startIndex..<value.endIndex, in: value)
            let stripped = trailingSuffixRegex.stringByReplacingMatches(in: value, options: [], range: range, withTemplate: "")
                .trimmingCharacters(in: .whitespacesAndNewlines)
                .trimmingCharacters(in: CharacterSet(charactersIn: ",."))
            if stripped == value { break }
            value = stripped
        }

        let wsRange = NSRange(value.startIndex..<value.endIndex, in: value)
        value = whitespaceRegex.stringByReplacingMatches(in: value, options: [], range: wsRange, withTemplate: " ")
            .trimmingCharacters(in: .whitespacesAndNewlines)

        let lower = value.lowercased()
        if value.isEmpty || nonBrandValues.contains(lower) {
            return nil
        }
        if lower == "lg" || lower == "lge" {
            return "LG"
        }
        return value
    }

    static func pickPreferredBrand(_ currentBrand: String?, _ candidateBrand: String?) -> String? {
        let current = normalizeBrand(currentBrand)
        let candidate = normalizeBrand(candidateBrand)
        guard let cand = candidate else { return current }
        guard let curr = current else { return cand }

        if curr.caseInsensitiveCompare("LG") == .orderedSame && cand.caseInsensitiveCompare("LG") != .orderedSame {
            return cand
        }
        if curr.caseInsensitiveCompare("LG") != .orderedSame && cand.caseInsensitiveCompare("LG") == .orderedSame {
            return curr
        }
        return curr
    }

    static func formatWebOsDeviceName(_ brand: String?) -> String {
        if let normalized = normalizeBrand(brand) {
            return "\(normalized) Smart TV"
        }
        return "Smart TV"
    }

    static func shouldAutoRename(_ currentName: String?, newBrand: String) -> Bool {
        guard let normalizedBrand = normalizeBrand(newBrand) else { return false }
        let trimmed = (currentName ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return true }
        if trimmed.caseInsensitiveCompare(formatWebOsDeviceName(normalizedBrand)) == .orderedSame {
            return false
        }
        let range = NSRange(trimmed.startIndex..<trimmed.endIndex, in: trimmed)
        if ipAddressRegex.firstMatch(in: trimmed, options: [], range: range) != nil {
            return true
        }

        let lower = trimmed.lowercased()
        if lower == "webos tv" || lower == "lg webos tv" || lower == "lg tv" || lower == "smart tv" {
            return true
        }
        if lower.hasPrefix("[lg]") { return true }
        if (lower.contains("webos") || lower.contains("smart tv")) && !lower.hasPrefix("\(normalizedBrand.lowercased()) ") {
            return true
        }
        return false
    }

    static func applyDetectedBrand(
        device: TvDevice,
        rawBrand: String?,
        modelName: String? = nil,
        serialNumber: String? = nil,
        receiverType: String? = nil
    ) -> TvDevice {
        let resolvedBrand = pickPreferredBrand(device.brand, rawBrand)
        let cleanModel = modelName?.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedModel = (cleanModel?.isEmpty == false) ? cleanModel! : device.modelName
        let cleanSerial = serialNumber?.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedSerial = (cleanSerial?.isEmpty == false) ? cleanSerial : device.serialNumber
        let cleanReceiver = receiverType?.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedReceiver = (cleanReceiver?.isEmpty == false) ? cleanReceiver : device.receiverType

        let resolvedName: String
        if let brand = resolvedBrand, shouldAutoRename(device.name, newBrand: brand) {
            resolvedName = formatWebOsDeviceName(brand)
        } else {
            resolvedName = device.name
        }

        var copy = device
        copy.brand = resolvedBrand
        copy.name = resolvedName
        copy.modelName = resolvedModel
        copy.serialNumber = resolvedSerial
        copy.receiverType = resolvedReceiver
        return copy
    }
}
