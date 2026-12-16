import XCTest
@testable import SmartTVRemote

final class LocalTlsClientTests: XCTestCase {
    func testRecognizesPrivateLanIps() {
        XCTAssertTrue(LocalTlsClient.isPrivateLanIp("192.168.8.33"))
        XCTAssertTrue(LocalTlsClient.isPrivateLanIp("10.0.0.12"))
        XCTAssertTrue(LocalTlsClient.isPrivateLanIp("172.16.5.4"))
        XCTAssertTrue(LocalTlsClient.isPrivateLanIp("127.0.0.1"))
        XCTAssertFalse(LocalTlsClient.isPrivateLanIp("8.8.8.8"))
        XCTAssertFalse(LocalTlsClient.isPrivateLanIp("172.32.0.1"))
        XCTAssertFalse(LocalTlsClient.isPrivateLanIp("example.com"))
    }

    func testTofuPinsLanCertificateOnFirstUseAndRejectsMismatch() {
        let pinStore = InMemoryCertPinStore()
        let certA = Data([1, 2, 3, 4])
        let certB = Data([5, 6, 7, 8])

        let first = LocalTlsClient.verifyLeafCertificate(host: "192.168.8.33", leafCertificateData: certA, pinStore: pinStore)
        let expectedHex = LocalTlsClient.computeSha256Hex(certData: certA)
        XCTAssertEqual(.trustedWithPin(expectedHex), first)
        XCTAssertEqual(expectedHex, pinStore.getTlsCertPin(host: "192.168.8.33"))

        let repeatSame = LocalTlsClient.verifyLeafCertificate(host: "192.168.8.33", leafCertificateData: certA, pinStore: pinStore)
        XCTAssertEqual(.trustedWithPin(expectedHex), repeatSame)

        let mismatch = LocalTlsClient.verifyLeafCertificate(host: "192.168.8.33", leafCertificateData: certB, pinStore: pinStore)
        if case .rejected = mismatch {
            // expected
        } else {
            XCTFail("Expected .rejected for pin mismatch")
        }

        let publicHost = LocalTlsClient.verifyLeafCertificate(host: "8.8.8.8", leafCertificateData: certA, pinStore: pinStore)
        XCTAssertEqual(.delegateToSystem, publicHost)
    }

    func testWebSocketSessionUsesLongResourceTimeout() {
        let httpSession = LocalTlsClient.createSession()
        XCTAssertEqual(30, httpSession.configuration.timeoutIntervalForResource, accuracy: 0.01)

        let wsSession = LocalTlsClient.createWebSocketSession()
        XCTAssertGreaterThanOrEqual(wsSession.configuration.timeoutIntervalForResource, 86400)
        XCTAssertEqual(60, wsSession.configuration.timeoutIntervalForRequest, accuracy: 0.01)
    }

    func testSelectPreferredLanIpv4SkipsVpnAndPrefersEn0() {
        let onlyVpn = NetworkDiagnostics.selectPreferredLanIpv4([
            (name: "utun3", ip: "10.8.0.2"),
            (name: "pdp_ip0", ip: "10.10.0.5")
        ])
        XCTAssertNil(onlyVpn)

        let wifiAndVpn = NetworkDiagnostics.selectPreferredLanIpv4([
            (name: "utun2", ip: "10.8.0.2"),
            (name: "en0", ip: "192.168.1.42")
        ])
        XCTAssertEqual("192.168.1.42", wifiAndVpn)

        let usbEthernetFallback = NetworkDiagnostics.selectPreferredLanIpv4([
            (name: "utun2", ip: "10.8.0.2"),
            (name: "en4", ip: "192.168.50.10")
        ])
        XCTAssertEqual("192.168.50.10", usbEthernetFallback)
    }
}
