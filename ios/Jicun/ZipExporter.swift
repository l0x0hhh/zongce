// 导出材料包：复用体检范围，逐张转 JPG，完成后才把 .part 改成可分享的 ZIP。
import Foundation

struct ExportResult: Identifiable, Sendable {
    let id = UUID()
    let url: URL
    let targetYear: String
    let recordCount: Int
    let photoCount: Int
    let sizeBytes: Int64
}

struct ExportEntry: Sendable {
    let recordID: UUID
    let sourceName: String
    let zipPath: String
}

enum ZipExporter {
    static func plan(_ records: [AwardRecord]) -> [ExportEntry] {
        var entries: [ExportEntry] = []
        var used = Set<String>()
        for record in records {
            let base = FileNameRule.base(for: record)
            for (index, photo) in record.photoFileNames.enumerated() {
                let candidate = FileNameRule.withSuffix(base, index: index + 1)
                var name = candidate + ".jpg"
                var sequence = 1
                // 大小写也去重，便于在 Windows 和常见文件系统解压。
                while !used.insert("\(record.wuyu)/\(name)".lowercased()).inserted {
                    sequence += 1
                    name = FileNameRule.withSuffix(candidate, index: sequence) + ".jpg"
                }
                entries.append(ExportEntry(recordID: record.id, sourceName: photo,
                                           zipPath: "\(record.wuyu)/\(name)"))
            }
        }
        return entries
    }

    static func export(_ records: [AwardRecord], targetYear: String, photos: PhotoStore,
                       progress: @Sendable (Double) -> Void) throws -> ExportResult {
        let issues = ExportCheck.run(records, targetYear: targetYear, photoExists: photos.exists)
        guard !issues.contains(where: { $0.level == .block }) else {
            throw JicunError.message("材料发生变化或仍有问题，请重新进行导出检查。")
        }
        let targets = ExportCheck.targetItems(records, targetYear: targetYear).sorted {
            if $0.awardDate != $1.awardDate { return $0.awardDate < $1.awardDate }
            return $0.id.uuidString < $1.id.uuidString
        }
        let entries = plan(targets)
        let directory = FileManager.default.temporaryDirectory
            .appendingPathComponent("JicunExports", isDirectory: true)
            .appendingPathComponent(UUID().uuidString, isDirectory: true)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        let name = "综测证明材料_\(targetYear)学年.zip"
        let part = directory.appendingPathComponent(name + ".part")
        let completed = directory.appendingPathComponent(name)
        defer { try? FileManager.default.removeItem(at: part) }
        let writer = try ZipWriter(url: part, createdAt: Date())
        for category in Wuyu.allCases { try writer.add(path: category.rawValue + "/", isDirectory: true) }
        for (index, entry) in entries.enumerated() {
            try autoreleasepool {
                let source = try photos.url(for: entry.sourceName)
                let data = try PhotoStore.jpegForExport(at: source)
                try writer.add(path: entry.zipPath, data: data)
            }
            progress(Double(index + 1) / Double(entries.count + 1))
        }
        var text = Data([0xef, 0xbb, 0xbf])
        text.append(Data(checklist(targets, entries: entries, targetYear: targetYear, createdAt: Date()).utf8))
        try writer.add(path: "填报核对.txt", data: text)
        try writer.finish()
        // 在改名之前读大小；一旦最终 ZIP 可见，后面就不再有失败分支。
        let sizeHandle = try FileHandle(forReadingFrom: part)
        let size: Int64
        do {
            size = Int64(try sizeHandle.seekToEnd())
            try sizeHandle.close()
        } catch {
            try? sizeHandle.close()
            throw error
        }
        try FileManager.default.moveItem(at: part, to: completed)
        progress(1)
        return ExportResult(url: completed, targetYear: targetYear, recordCount: targets.count,
                            photoCount: entries.count, sizeBytes: size)
    }

    static func checklist(_ records: [AwardRecord], entries: [ExportEntry], targetYear: String,
                          createdAt: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateFormat = "yyyy-MM-dd HH:mm"
        var lines = ["综测填报核对清单 · \(targetYear) 学年", "生成时间：\(formatter.string(from: createdAt))",
                     "共 \(records.count) 条记录", ""]
        let byRecord = Dictionary(grouping: entries, by: \.recordID)
        func value(_ text: String) -> String {
            let flat = text.components(separatedBy: .newlines).joined(separator: " ")
            return flat.trimmingCharacters(in: .whitespaces).isEmpty ? "待补充" : flat
        }
        for category in Wuyu.allCases {
            let group = records.filter { $0.wuyu == category.rawValue }
            guard !group.isEmpty else { continue }
            lines.append("【\(category.rawValue)】\(group.count) 条")
            for (index, record) in group.enumerated() {
                lines.append(" \(index + 1). \(value(record.awardName))")
                lines.append("    时间：\(record.awardDate)")
                lines.append("    级别：\(value(record.level))    等级：\(value(record.grade))")
                lines.append("    角色：\(value(record.role))    发证单位：\(value(record.issuer))")
                for entry in byRecord[record.id] ?? [] { lines.append("    照片：\(entry.zipPath)") }
                lines += ["    已填报：☐", ""]
            }
        }
        lines += ["照片按五育目录整理，使用文件名查找对应证明。", "每张导出图片为 JPG，大小不超过 3.5MB。",
                  "拍摄日期不等于获奖日期，提交前请核对证书和学校通知。", ""]
        // CRLF + UTF-8 BOM，便于在 Windows 记事本逐项核对；私人备注不进入清单。
        return lines.joined(separator: "\r\n")
    }
}
