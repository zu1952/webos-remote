import XCTest
@testable import SmartTVRemote

final class TvBrandFormatterTests: XCTestCase {
    func testNormalizeBrandCleansCorporateSuffixesAndGenericValues() {
        XCTAssertEqual("LG", TvBrandFormatter.normalizeBrand("LG Electronics"))
        XCTAssertEqual("LG", TvBrandFormatter.normalizeBrand("LGE"))
        XCTAssertEqual("LG", TvBrandFormatter.normalizeBrand("[LG]"))
        XCTAssertEqual("AcmeTV", TvBrandFormatter.normalizeBrand("AcmeTV"))
        XCTAssertEqual("AcmeTV", TvBrandFormatter.normalizeBrand("AcmeTV Electronics Co., Ltd."))
        XCTAssertNil(TvBrandFormatter.normalizeBrand("webOS TV"))
        XCTAssertNil(TvBrandFormatter.normalizeBrand("Unknown"))
        XCTAssertNil(TvBrandFormatter.normalizeBrand("   "))
    }

    func testPickPreferredBrandUpgradesGenericLgToOemBrandAndNeverDowngrades() {
        XCTAssertEqual("AcmeTV", TvBrandFormatter.pickPreferredBrand("LG", "AcmeTV"))
        XCTAssertEqual("AcmeTV", TvBrandFormatter.pickPreferredBrand("LG Electronics", "AcmeTV"))
        XCTAssertEqual("AcmeTV", TvBrandFormatter.pickPreferredBrand("AcmeTV", "LG"))
        XCTAssertEqual("AcmeTV", TvBrandFormatter.pickPreferredBrand("AcmeTV", "LG Electronics"))
        XCTAssertEqual("AcmeTV", TvBrandFormatter.pickPreferredBrand("AcmeTV", nil))
        XCTAssertEqual("LG", TvBrandFormatter.pickPreferredBrand(nil, "LG Electronics"))
    }

    func testFormatWebOsDeviceNameFormatsTrademarkSafeBrandAndFallback() {
        XCTAssertEqual("AcmeTV Smart TV", TvBrandFormatter.formatWebOsDeviceName("AcmeTV"))
        XCTAssertEqual("LG Smart TV", TvBrandFormatter.formatWebOsDeviceName("LG Electronics"))
        XCTAssertEqual("Smart TV", TvBrandFormatter.formatWebOsDeviceName(nil))
    }

    func testApplyDetectedBrandRenamesGenericNamesAndPreservesCustomNames() {
        let generic = TvDevice(
            id: "lg_192.168.8.35",
            name: "Smart TV 65HUB1",
            ip: "192.168.8.35"
        )
        let updatedGeneric = TvBrandFormatter.applyDetectedBrand(
            device: generic,
            rawBrand: "AcmeTV",
            modelName: "65HUB1",
            serialNumber: "SKJY107",
            receiverType: "DVB"
        )
        XCTAssertEqual("AcmeTV", updatedGeneric.brand)
        XCTAssertEqual("AcmeTV Smart TV", updatedGeneric.name)
        XCTAssertEqual("65HUB1", updatedGeneric.modelName)
        XCTAssertEqual("SKJY107", updatedGeneric.serialNumber)
        XCTAssertEqual("DVB", updatedGeneric.receiverType)

        let oldLgGeneric = TvDevice(
            id: "lg_192.168.8.35",
            name: "LG webOS TV",
            brand: "LG",
            ip: "192.168.8.35"
        )
        let upgradedOem = TvBrandFormatter.applyDetectedBrand(device: oldLgGeneric, rawBrand: "AcmeTV")
        XCTAssertEqual("AcmeTV", upgradedOem.brand)
        XCTAssertEqual("AcmeTV Smart TV", upgradedOem.name)

        let customNamed = TvDevice(
            id: "lg_192.168.8.35",
            name: "Гостиная",
            ip: "192.168.8.35"
        )
        XCTAssertFalse(TvBrandFormatter.shouldAutoRename(customNamed.name, newBrand: "AcmeTV"))
        let updatedCustom = TvBrandFormatter.applyDetectedBrand(device: customNamed, rawBrand: "AcmeTV", modelName: "65HUB1")
        XCTAssertEqual("AcmeTV", updatedCustom.brand)
        XCTAssertEqual("Гостиная", updatedCustom.name)
        XCTAssertEqual("65HUB1", updatedCustom.modelName)
        XCTAssertTrue(TvBrandFormatter.shouldAutoRename("192.168.8.35", newBrand: "AcmeTV"))
    }
}
