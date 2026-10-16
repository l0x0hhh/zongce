// 无第三方依赖的 ZIP32 写入器：UTF-8 路径、CRC32、空目录与明确的容量边界。
import Foundation

final class ZipWriter {
    private struct Entry {
        let name: Data
        let checksum: UInt32
        let size: UInt32
        let offset: UInt32
        let isDirectory: Bool
    }

    private let handle: FileHandle
    private var entries: [Entry] = []
    private var offset: UInt64 = 0
    private var finished = false
    private let dosDate: UInt16
    private let dosTime: UInt16

    init(url: URL, createdAt: Date) throws {
        guard FileManager.default.createFile(atPath: url.path, contents: nil,
                                             attributes: [.protectionKey: FileProtectionType.completeUntilFirstUserAuthentication]) else {
            throw JicunError.message("无法创建导出文件，请检查手机剩余空间。")
        }
        handle = try FileHandle(forWritingTo: url)
        let calendar = Calendar(identifier: .gregorian)
        let parts = calendar.dateComponents([.year, .month, .day, .hour, .minute, .second], from: createdAt)
        let year = min(2107, max(1980, parts.year ?? 1980))
        dosDate = UInt16((year - 1980) << 9 | (parts.month ?? 1) << 5 | (parts.day ?? 1))
        dosTime = UInt16((parts.hour ?? 0) << 11 | (parts.minute ?? 0) << 5 | (parts.second ?? 0) / 2)
    }

    deinit { try? handle.close() }

    func add(path: String, data: Data = Data(), isDirectory: Bool = false) throws {
        let name = Data(path.utf8)
        guard !finished, entries.count + 1 < Int(UInt16.max), !name.isEmpty, name.count <= Int(UInt16.max),
              !path.hasPrefix("/"), !path.contains("\\"), !path.contains("\0"),
              !path.split(separator: "/").contains(".."),
              !isDirectory || (path.hasSuffix("/") && data.isEmpty),
              UInt64(data.count) < UInt64(UInt32.max),
              offset + 30 + UInt64(name.count) + UInt64(data.count) < UInt64(UInt32.max) else {
            throw JicunError.message("材料包超过 ZIP32 容量限制，或文件路径无效，请分学年导出。")
        }
        let size = UInt32(data.count)
        let checksum = Self.crc32(data)
        let entry = Entry(name: name, checksum: checksum, size: size,
                          offset: UInt32(offset), isDirectory: isDirectory)
        var header = Data()
        header.appendLE(UInt32(0x04034b50))
        header.appendLE(UInt16(20))
        header.appendLE(UInt16(0x0800)) // bit 11：UTF-8，Windows 解压中文路径不会按旧编码猜测。
        header.appendLE(UInt16(0)) // 照片已经 JPEG 编码，使用 STORE 避免再次压缩和额外依赖。
        header.appendLE(dosTime)
        header.appendLE(dosDate)
        header.appendLE(checksum)
        header.appendLE(size)
        header.appendLE(size)
        header.appendLE(UInt16(name.count))
        header.appendLE(UInt16(0))
        header.append(name)
        try write(header)
        try write(data)
        entries.append(entry)
    }

    func finish() throws {
        guard !finished else { throw JicunError.message("材料包已经完成，不能重复写入。") }
        let start = offset
        var central = Data()
        for entry in entries {
            central.appendLE(UInt32(0x02014b50))
            central.appendLE(UInt16(20))
            central.appendLE(UInt16(20))
            central.appendLE(UInt16(0x0800))
            central.appendLE(UInt16(0))
            central.appendLE(dosTime)
            central.appendLE(dosDate)
            central.appendLE(entry.checksum)
            central.appendLE(entry.size)
            central.appendLE(entry.size)
            central.appendLE(UInt16(entry.name.count))
            central.appendLE(UInt16(0)) // extra length
            central.appendLE(UInt16(0)) // comment length
            central.appendLE(UInt16(0)) // disk number
            central.appendLE(UInt16(0)) // internal attributes
            central.appendLE(UInt32(entry.isDirectory ? 0x10 : 0))
            central.appendLE(entry.offset)
            central.append(entry.name)
        }
        guard start + UInt64(central.count) + 22 < UInt64(UInt32.max) else {
            throw JicunError.message("材料包过大，请减少本次导出的照片数量。")
        }
        try write(central)
        var end = Data()
        end.appendLE(UInt32(0x06054b50))
        end.appendLE(UInt16(0))
        end.appendLE(UInt16(0))
        end.appendLE(UInt16(entries.count))
        end.appendLE(UInt16(entries.count))
        end.appendLE(UInt32(central.count))
        end.appendLE(UInt32(start))
        end.appendLE(UInt16(0))
        try write(end)
        try handle.synchronize()
        try handle.close()
        finished = true
    }

    private func write(_ data: Data) throws {
        try handle.write(contentsOf: data)
        offset += UInt64(data.count)
    }

    private static let crcTable: [UInt32] = (0..<256).map { index in
        var value = UInt32(index)
        for _ in 0..<8 { value = (value & 1) != 0 ? (0xedb88320 ^ (value >> 1)) : (value >> 1) }
        return value
    }

    static func crc32(_ data: Data) -> UInt32 {
        var checksum: UInt32 = 0xffffffff
        for byte in data { checksum = crcTable[Int((checksum ^ UInt32(byte)) & 0xff)] ^ (checksum >> 8) }
        return checksum ^ 0xffffffff
    }
}

private extension Data {
    mutating func appendLE<T: FixedWidthInteger>(_ value: T) {
        var littleEndian = value.littleEndian
        Swift.withUnsafeBytes(of: &littleEndian) { append(contentsOf: $0) }
    }
}
