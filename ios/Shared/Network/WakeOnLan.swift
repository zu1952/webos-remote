import Darwin
import Foundation

enum WakeOnLanError: Error {
    case invalidMacAddress(String)
    case socketCreationFailed
}

enum WakeOnLan {
    static func parseMacAddress(_ mac: String) throws -> [UInt8] {
        let clean = mac
            .replacingOccurrences(of: ":", with: "")
            .replacingOccurrences(of: "-", with: "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
        guard clean.count == 12 else {
            throw WakeOnLanError.invalidMacAddress(mac)
        }
        var bytes: [UInt8] = []
        bytes.reserveCapacity(6)
        var idx = clean.startIndex
        for _ in 0..<6 {
            let nextIdx = clean.index(idx, offsetBy: 2)
            let hexSlice = clean[idx..<nextIdx]
            guard let byte = UInt8(hexSlice, radix: 16) else {
                throw WakeOnLanError.invalidMacAddress(mac)
            }
            bytes.append(byte)
            idx = nextIdx
        }
        return bytes
    }

    static func buildMagicPacket(mac: String) throws -> Data {
        let macBytes = try parseMacAddress(mac)
        var packet = Data(repeating: 0xFF, count: 6)
        packet.reserveCapacity(6 + 16 * 6)
        for _ in 0..<16 {
            packet.append(contentsOf: macBytes)
        }
        return packet
    }

    static func subnetBroadcast(for ip: String) -> String? {
        let parts = ip.trimmingCharacters(in: .whitespacesAndNewlines).split(separator: ".", omittingEmptySubsequences: false)
        guard parts.count == 4 else { return nil }
        var nums: [Int] = []
        nums.reserveCapacity(4)
        for part in parts {
            guard let value = Int(part), (0...255).contains(value) else { return nil }
            nums.append(value)
        }
        return "\(nums[0]).\(nums[1]).\(nums[2]).255"
    }

    static func wake(mac: String, broadcastIp: String = "255.255.255.255", port: UInt16 = 9) async throws {
        let payload = try buildMagicPacket(mac: mac)
        try await Task.detached(priority: .utility) {
            let fd = Darwin.socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
            guard fd >= 0 else { throw WakeOnLanError.socketCreationFailed }
            defer { Darwin.close(fd) }

            var broadcastEnable: Int32 = 1
            Darwin.setsockopt(fd, SOL_SOCKET, SO_BROADCAST, &broadcastEnable, socklen_t(MemoryLayout<Int32>.size))
            sendPacket(fd: fd, payload: payload, host: broadcastIp, port: port)
        }.value
    }

    static func wakeDevice(mac: String, targetIp: String?) async {
        guard let payload = try? buildMagicPacket(mac: mac) else { return }
        var targets: [String] = []
        if let subnet = targetIp.flatMap(subnetBroadcast(for:)) {
            targets.append(subnet)
        }
        if !targets.contains("255.255.255.255") {
            targets.append("255.255.255.255")
        }
        let ports: [UInt16] = [9, 7]

        let fd = Darwin.socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
        guard fd >= 0 else { return }
        var broadcastEnable: Int32 = 1
        Darwin.setsockopt(fd, SOL_SOCKET, SO_BROADCAST, &broadcastEnable, socklen_t(MemoryLayout<Int32>.size))

        for wave in 0..<4 {
            for host in targets {
                for port in ports {
                    sendPacket(fd: fd, payload: payload, host: host, port: port)
                }
            }
            if wave < 3 {
                try? await Task.sleep(nanoseconds: 120_000_000)
            }
        }
        Darwin.close(fd)
    }

    private static func sendPacket(fd: Int32, payload: Data, host: String, port: UInt16) {
        var addr = sockaddr_in()
        addr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
        addr.sin_family = sa_family_t(AF_INET)
        addr.sin_port = port.bigEndian
        guard inet_pton(AF_INET, host, &addr.sin_addr) == 1 else { return }

        payload.withUnsafeBytes { rawBuf in
            guard let base = rawBuf.baseAddress else { return }
            withUnsafePointer(to: &addr) { addrPtr in
                addrPtr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sockPtr in
                    _ = Darwin.sendto(fd, base, payload.count, 0, sockPtr, socklen_t(MemoryLayout<sockaddr_in>.size))
                }
            }
        }
    }
}
