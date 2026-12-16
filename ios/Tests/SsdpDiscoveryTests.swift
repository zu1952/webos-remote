import XCTest
@testable import SmartTVRemote

final class SsdpDiscoveryTests: XCTestCase {
    func testParsesSsdpResponseHeaders() throws {
        let raw = "HTTP/1.1 200 OK\r\nLOCATION: http://192.168.1.50:1900/desc.xml\r\nST: urn:lge-com:service:webos-second-screen:1\r\nUSN: uuid:123::lge-com\r\nSERVER: webOS/5.0\r\n\r\n"
        let ad = try XCTUnwrap(SsdpDiscovery.parseSsdpResponse(sourceIp: "192.168.1.50", raw: raw))
        XCTAssertEqual("192.168.1.50", ad.sourceIp)
        XCTAssertEqual("http://192.168.1.50:1900/desc.xml", ad.location)
        XCTAssertEqual("urn:lge-com:service:webos-second-screen:1", ad.st)
        XCTAssertEqual("uuid:123::lge-com", ad.usn)
        XCTAssertEqual("webOS/5.0", ad.server)
    }

    func testExtractsXmlTag() {
        let xml = "<device><friendlyName>AcmeTV TV</friendlyName><modelName>65HUB1</modelName></device>"
        XCTAssertEqual("AcmeTV TV", SsdpDiscovery.extractXmlTag(xml, tag: "friendlyName"))
        XCTAssertEqual("65HUB1", SsdpDiscovery.extractXmlTag(xml, tag: "modelName"))
        XCTAssertNil(SsdpDiscovery.extractXmlTag(xml, tag: "missing"))
    }

    func testLossySavedDevicesDecodingSkipsCorruptEntries() throws {
        let dev1 = TvDevice(id: "lg_1", name: "Living Room TV", ip: "192.168.1.10")
        let dev2 = TvDevice(id: "lg_2", name: "Bedroom TV", ip: "192.168.1.20")

        let obj1 = try JSONSerialization.jsonObject(with: JSONEncoder().encode(dev1))
        let obj2 = try JSONSerialization.jsonObject(with: JSONEncoder().encode(dev2))
        let corrupt: [String: Any] = ["id": "broken_tv", "ip": 12345]

        let combinedData = try JSONSerialization.data(withJSONObject: [obj1, corrupt, obj2])
        let decoded = PairingStore.decodeSavedDevicesLossy(from: combinedData)

        XCTAssertEqual([dev1, dev2], decoded)
    }

    func testRecognizesWebOsUpgradeResponseAndRejectsGenericHttp() {
        let switching = "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n\r\n"
        XCTAssertTrue(SsdpDiscovery.isWebOsUpgradeResponse(switching))

        let webosHeader = "HTTP/1.1 400 Bad Request\r\nServer: WebOS\r\n\r\n"
        XCTAssertTrue(SsdpDiscovery.isWebOsUpgradeResponse(webosHeader))

        let genericNode = "HTTP/1.1 200 OK\r\nContent-Type: text/html\r\n\r\n<html>Vite</html>"
        XCTAssertFalse(SsdpDiscovery.isWebOsUpgradeResponse(genericNode))
    }
}
