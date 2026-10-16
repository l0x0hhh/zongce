// 苹果端照片仓库：哈希保存原件，导出时才转 JPG；永久目录排除系统云备份。
import CryptoKit
import Foundation
import ImageIO
import UniformTypeIdentifiers
import UIKit

struct PhotoStore: Sendable {
    let directory: URL

    init(root: URL) throws {
        directory = root.appendingPathComponent("photos", isDirectory: true)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        try Self.excludeFromBackup(directory)
    }

    static func excludeFromBackup(_ source: URL) throws {
        var url = source
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try url.setResourceValues(values)
    }

    func url(for name: String) throws -> URL {
        guard !name.isEmpty, name == (name as NSString).lastPathComponent,
              name != ".", name != "..", !name.contains("\\"), !name.contains("\0") else {
            throw JicunError.message("照片路径无效，请重新导入照片。")
        }
        return directory.appendingPathComponent(name, isDirectory: false)
    }

    func exists(_ name: String) -> Bool {
        guard let url = try? url(for: name),
              let values = try? url.resourceValues(forKeys: [.isRegularFileKey, .isSymbolicLinkKey]) else { return false }
        return values.isRegularFile == true && values.isSymbolicLink != true
    }

    func importOriginal(from staged: URL) throws -> String {
        guard let source = CGImageSourceCreateWithURL(staged as CFURL, nil),
              CGImageSourceGetCount(source) > 0,
              let identifier = CGImageSourceGetType(source),
              let imageType = UTType(identifier as String), imageType.conforms(to: .image) else {
            throw JicunError.message("这份文件无法作为照片读取，请选择 JPG、PNG 或 HEIC 图片。")
        }
        let handle = try FileHandle(forReadingFrom: staged)
        defer { try? handle.close() }
        var hash = SHA256()
        while let data = try handle.read(upToCount: 1_048_576), !data.isEmpty { hash.update(data: data) }
        let digest = hash.finalize().map { String(format: "%02x", $0) }.joined()
        let ext = imageType.preferredFilenameExtension ?? "img"
        let name = "\(digest).\(ext)"
        let target = try url(for: name)
        if !exists(name) {
            // 同目录临时文件完成后再移动；保存记录失败时最多留下孤儿原图，不删其他记录的照片。
            let temporary = directory.appendingPathComponent("\(UUID().uuidString).part")
            defer { try? FileManager.default.removeItem(at: temporary) }
            try FileManager.default.copyItem(at: staged, to: temporary)
            try FileManager.default.setAttributes([.protectionKey: FileProtectionType.completeUntilFirstUserAuthentication],
                                                  ofItemAtPath: temporary.path)
            try Self.excludeFromBackup(temporary)
            try FileManager.default.moveItem(at: temporary, to: target)
        }
        return name
    }

    static func stage(source: URL) throws -> StagedPhoto {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent("JicunImports", isDirectory: true)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        let id = UUID()
        let target = directory.appendingPathComponent(id.uuidString).appendingPathExtension(source.pathExtension)
        try FileManager.default.copyItem(at: source, to: target)
        return StagedPhoto(id: id, url: target)
    }

    static func stage(jpeg: Data) throws -> StagedPhoto {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent("JicunImports", isDirectory: true)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        let id = UUID()
        let target = directory.appendingPathComponent(id.uuidString).appendingPathExtension("jpg")
        try jpeg.write(to: target, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
        return StagedPhoto(id: id, url: target)
    }

    static func discard(_ photos: [StagedPhoto]) {
        for photo in photos { try? FileManager.default.removeItem(at: photo.url) }
    }

    static func thumbnail(at url: URL, edge: Int) -> CGImage? {
        guard let source = CGImageSourceCreateWithURL(url as CFURL, [kCGImageSourceShouldCache: false] as CFDictionary) else { return nil }
        return CGImageSourceCreateThumbnailAtIndex(source, 0, [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceThumbnailMaxPixelSize: edge,
            kCGImageSourceShouldCacheImmediately: true
        ] as CFDictionary)
    }

    static func jpegForExport(at url: URL) throws -> Data {
        // ImageIO 先按目标尺寸解码并处理 EXIF（含镜像），避免 HEIC 原图占满内存。
        let qualities: [CGFloat] = [0.88, 0.80, 0.70, 0.60]
        for edge in [2400, 2000, 1600, 1280, 960] {
            guard let cgImage = thumbnail(at: url, edge: edge) else {
                throw JicunError.message("照片无法解码，请回到记录中重新导入。")
            }
            let image = UIImage(cgImage: cgImage)
            for quality in qualities {
                if let data = image.jpegData(compressionQuality: quality), data.count <= 3_500_000 { return data }
            }
        }
        throw JicunError.message("照片压缩后仍超过 3.5MB，未生成不符合要求的材料包。")
    }
}
