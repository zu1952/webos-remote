import XCTest
@testable import SmartTVRemote

final class WakeOnLanTests: XCTestCase {
    func testBuildsValidMagicPacket() throws {
        let packet = try WakeOnLan.buildMagicPacket(mac: "AA:BB:CC:11:22:33")
        XCTAssertEqual(102, packet.count)
        for i in 0..<6 {
            XCTAssertEqual(0xFF, packet[i])
        }
        let expectedMac: [UInt8] = [0xAA, 0xBB, 0xCC, 0x11, 0x22, 0x33]
        for rep in 0..<16 {
            let offset = 6 + rep * 6
            let slice = Array(packet[offset..<(offset + 6)])
            XCTAssertEqual(expectedMac, slice)
        }
    }

    func testComputesSubnetBroadcast() {
        XCTAssertEqual("192.168.8.255", WakeOnLan.subnetBroadcast(for: "192.168.8.35"))
        XCTAssertNil(WakeOnLan.subnetBroadcast(for: "not-an-ip"))
    }
}
