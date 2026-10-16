// 苹果端学年、文件名与导出体检：目标学年显式传入，过滤口径只有一份。
import Foundation

enum AcademicYear {
    static func date(_ text: String) -> Date? {
        guard text.range(of: #"^\d{4}-\d{2}-\d{2}$"#, options: .regularExpression) != nil else { return nil }
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.calendar = Calendar(identifier: .gregorian)
        formatter.timeZone = TimeZone(secondsFromGMT: 0)
        formatter.dateFormat = "yyyy-MM-dd"
        formatter.isLenient = false
        guard let value = formatter.date(from: text), formatter.string(from: value) == text else { return nil }
        return value
    }

    static func label(for text: String) -> String? {
        guard date(text) != nil,
              let year = Int(text.prefix(4)), let month = Int(text.dropFirst(5).prefix(2)) else { return nil }
        let start = month >= 9 ? year : year - 1
        return "\(start)-\(start + 1)"
    }

    static func today(at date: Date) -> String {
        text(for: date, timeZone: .current)
    }

    static func text(for date: Date, timeZone: TimeZone) -> String {
        let formatter = DateFormatter()
        formatter.calendar = Calendar(identifier: .gregorian)
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.timeZone = timeZone
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter.string(from: date)
    }

    static func current(at date: Date) -> String {
        // 日期来自明确传入的时刻；规则不通过默认参数悄悄切换学年。
        label(for: today(at: date))!
    }

    static func years(in records: [AwardRecord], currentYear: String) -> [String] {
        Array(Set(records.compactMap { label(for: $0.awardDate) } + [currentYear])).sorted(by: >)
    }

    static func isBoundary(_ text: String) -> Bool {
        date(text) != nil && (text.hasSuffix("-09-01") || text.hasSuffix("-08-31"))
    }

    static func isValidLabel(_ text: String) -> Bool {
        let parts = text.split(separator: "-")
        guard parts.count == 2, parts.allSatisfy({ $0.count == 4 }),
              let start = Int(parts[0]), let end = Int(parts[1]) else { return false }
        return (1...9998).contains(start) && end == start + 1
    }
}

enum FileNameRule {
    static func sanitize(_ text: String) -> String {
        let invalid = CharacterSet(charactersIn: "\\/:*?\"<>|")
            .union(.controlCharacters)
        let replaced = text.unicodeScalars.map { scalar -> String in
            if invalid.contains(scalar) { return "-" }
            return CharacterSet.whitespacesAndNewlines.contains(scalar) ? "" : String(scalar)
        }.joined()
        return replaced.trimmingCharacters(in: CharacterSet(charactersIn: "-"))
    }

    static func base(for record: AwardRecord) -> String {
        let name = String(sanitize(record.awardName).prefix(20))
        let grade = String(sanitize(record.grade).prefix(10))
        let date = record.awardDate.replacingOccurrences(of: "-", with: "")
        let components = [date, name.isEmpty ? "未命名" : name] + (grade.isEmpty ? [] : [grade])
        return String(components.joined(separator: "_").prefix(36))
    }

    static func withSuffix(_ base: String, index: Int) -> String {
        let suffix = index > 1 ? "_\(index)" : ""
        return String(base.prefix(max(0, 36 - suffix.count))) + suffix
    }
}

struct ExportIssue: Identifiable, Sendable {
    enum Level: Sendable { case block, warning }
    let id = UUID()
    let level: Level
    let recordID: UUID?
    let message: String
}

enum ExportCheck {
    static func targetItems(_ records: [AwardRecord], targetYear: String) -> [AwardRecord] {
        records.filter {
            guard let year = AcademicYear.label(for: $0.awardDate) else { return true }
            return year == targetYear
        }
    }

    static func excludedCount(_ records: [AwardRecord], targetYear: String) -> Int {
        records.count - targetItems(records, targetYear: targetYear).count
    }

    static func run(_ records: [AwardRecord], targetYear: String,
                    photoExists: (String) -> Bool) -> [ExportIssue] {
        guard AcademicYear.isValidLabel(targetYear) else {
            return [ExportIssue(level: .block, recordID: nil, message: "请选择有效的目标学年。")]
        }
        let targets = targetItems(records, targetYear: targetYear)
        guard !targets.isEmpty else {
            return [ExportIssue(level: .block, recordID: nil, message: "这个学年还没有可以导出的记录。")]
        }
        var issues: [ExportIssue] = []
        for record in targets {
            let name = record.awardName.isEmpty ? "未命名记录" : record.awardName
            func block(_ text: String) {
                issues.append(ExportIssue(level: .block, recordID: record.id, message: "\(name)：\(text)"))
            }
            if record.awardName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { block("缺少获奖名称。") }
            if AcademicYear.date(record.awardDate) == nil { block("请填写有效的获奖日期（yyyy-MM-dd）。") }
            if Wuyu(rawValue: record.wuyu) == nil { block("尚未选择五育归属。") }
            if record.photoFileNames.isEmpty { block("没有证明照片，请先添加。") }
            if record.photoFileNames.contains(where: { !photoExists($0) }) { block("证明照片文件缺失，请重新导入。") }
            if !record.missingFields.isEmpty {
                issues.append(ExportIssue(level: .warning, recordID: record.id,
                                          message: "\(name)：\(record.missingFields.joined(separator: "、"))待补充。"))
            }
            if AcademicYear.isBoundary(record.awardDate) {
                issues.append(ExportIssue(level: .warning, recordID: record.id,
                                          message: "\(name)：获奖时间位于学年首尾，请对照证书确认。"))
            }
        }
        let excluded = excludedCount(records, targetYear: targetYear)
        if excluded > 0 {
            issues.append(ExportIssue(level: .warning, recordID: nil,
                                      message: "其他学年的 \(excluded) 条记录不包含在本次导出中。"))
        }
        return issues
    }
}
