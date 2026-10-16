// 苹果端规则回归：固定学年，覆盖日期边界、重名打包和跨记录共用照片保护；本次未执行。
import Foundation
import XCTest
@testable import Jicun

final class JicunTests: XCTestCase {
    func testAcademicYearBoundaryAndLeapDay() {
        XCTAssertEqual(AcademicYear.label(for: "2025-08-31"), "2024-2025")
        XCTAssertEqual(AcademicYear.label(for: "2025-09-01"), "2025-2026")
        XCTAssertTrue(AcademicYear.isBoundary("2026-08-31"))
        XCTAssertNotNil(AcademicYear.date("2024-02-29"))
        XCTAssertNil(AcademicYear.date("2025-02-29"))
        XCTAssertNil(AcademicYear.date("2025-2-01"))
        XCTAssertNil(AcademicYear.date("2025-13-01"))
    }

    func testYearChoicesAlwaysContainExplicitCurrentYear() {
        let record = makeRecord(date: "2024-03-01")
        XCTAssertEqual(AcademicYear.years(in: [record], currentYear: "2025-2026"), ["2025-2026", "2023-2024"])
    }

    func testExportIncludesInvalidDatesForBlockingButExcludesOtherYears() {
        let current = makeRecord(date: "2025-11-23")
        let other = makeRecord(date: "2024-11-23")
        let invalid = makeRecord(date: "2025-02-30")
        let records = [current, other, invalid]
        let targets = ExportCheck.targetItems(records, targetYear: "2025-2026")
        XCTAssertEqual(Set(targets.map(\.id)), [current.id, invalid.id])
        XCTAssertEqual(ExportCheck.excludedCount(records, targetYear: "2025-2026"), 1)
        let issues = ExportCheck.run(records, targetYear: "2025-2026", photoExists: { _ in true })
        XCTAssertTrue(issues.contains { $0.level == .block && $0.recordID == invalid.id })
        XCTAssertFalse(issues.contains { $0.level == .block && $0.recordID == other.id })
    }

    func testMissingPhotoBlocksAndOptionalFieldsOnlyWarn() {
        var record = makeRecord(date: "2025-11-23")
        record.level = ""
        let warnings = ExportCheck.run([record], targetYear: "2025-2026", photoExists: { _ in true })
        XCTAssertFalse(warnings.contains { $0.level == .block })
        XCTAssertTrue(warnings.contains { $0.level == .warning })
        let missing = ExportCheck.run([record], targetYear: "2025-2026", photoExists: { _ in false })
        XCTAssertTrue(missing.contains { $0.level == .block })
    }

    func testLongDuplicateNamesStayWithinFortyCharacters() {
        var first = makeRecord(date: "2025-11-23")
        first.awardName = String(repeating: "全国大学生竞赛", count: 8) + "/\\:*?\"<>|\n"
        first.grade = String(repeating: "一等奖", count: 8)
        first.photoFileNames = ["a.jpg", "b.jpg"]
        var second = first
        second.id = UUID()
        let entries = ZipExporter.plan([first, second])
        XCTAssertEqual(Set(entries.map(\.zipPath)).count, 4)
        for entry in entries {
            let file = (entry.zipPath as NSString).lastPathComponent
            XCTAssertLessThanOrEqual(file.count, 40)
            XCTAssertTrue(file.hasPrefix("20251123_"))
            XCTAssertFalse(file.contains("\\"))
            XCTAssertTrue(file.hasSuffix(".jpg"))
        }
    }

    func testChecklistHasPhotoPathsAndExcludesPrivateNote() {
        var record = makeRecord(date: "2025-11-23")
        record.note = "PRIVATE-NOTE-SHOULD-NOT-EXPORT"
        let entries = ZipExporter.plan([record])
        let text = ZipExporter.checklist([record], entries: entries, targetYear: "2025-2026",
                                         createdAt: Date(timeIntervalSince1970: 0))
        XCTAssertTrue(text.contains(entries[0].zipPath))
        XCTAssertTrue(text.contains("已填报：☐"))
        XCTAssertTrue(text.contains("\r\n"))
        XCTAssertFalse(text.contains(record.note))
    }

    func testDeletingOneRecordPreservesSharedPhotoInAnotherYear() throws {
        let root = try temporaryDirectory()
        defer { try? FileManager.default.removeItem(at: root) }
        let photos = try PhotoStore(root: root)
        let shared = try photos.url(for: "shared.jpg")
        try Data([1, 2, 3]).write(to: shared)
        var first = makeRecord(date: "2025-11-23")
        first.photoFileNames = ["shared.jpg"]
        var second = makeRecord(date: "2024-11-23")
        second.photoFileNames = ["shared.jpg"]
        let json = root.appendingPathComponent("records.json")
        try RecordDisk.write([first, second], to: json)
        let kept = try RecordDisk.delete([first.id], from: [first, second], at: json, photoStore: photos)
        XCTAssertEqual(kept.map(\.id), [second.id])
        XCTAssertTrue(photos.exists("shared.jpg"))
        XCTAssertEqual(try RecordDisk.read(from: json).map(\.id), [second.id])
        _ = try RecordDisk.delete([second.id], from: kept, at: json, photoStore: photos)
        XCTAssertFalse(photos.exists("shared.jpg"))
    }

    func testFailedRecordCommitNeverDeletesPhoto() throws {
        let root = try temporaryDirectory()
        defer { try? FileManager.default.removeItem(at: root) }
        let photos = try PhotoStore(root: root)
        var record = makeRecord(date: "2025-11-23")
        record.photoFileNames = ["proof.jpg"]
        try Data([1]).write(to: photos.url(for: "proof.jpg"))
        let missingParent = root.appendingPathComponent("not-created/records.json")
        XCTAssertThrowsError(try RecordDisk.delete([record.id], from: [record], at: missingParent, photoStore: photos))
        XCTAssertTrue(photos.exists("proof.jpg"))
    }

    func testPhotoPathsCannotEscapePrivateDirectory() throws {
        let root = try temporaryDirectory()
        defer { try? FileManager.default.removeItem(at: root) }
        let photos = try PhotoStore(root: root)
        XCTAssertThrowsError(try photos.url(for: "../records.json"))
        XCTAssertThrowsError(try photos.url(for: "..\\records.json"))
        XCTAssertFalse(photos.exists("../records.json"))
    }

    func testCorruptDataFailsInsteadOfReturningEmptyRecords() throws {
        let root = try temporaryDirectory()
        defer { try? FileManager.default.removeItem(at: root) }
        let json = root.appendingPathComponent("records.json")
        try Data("broken-json".utf8).write(to: json)
        XCTAssertThrowsError(try RecordDisk.read(from: json))
        XCTAssertEqual(try Data(contentsOf: json), Data("broken-json".utf8))
    }

    func testZipHasUtf8FlagCrcAndEndOfCentralDirectory() throws {
        let root = try temporaryDirectory()
        defer { try? FileManager.default.removeItem(at: root) }
        let url = root.appendingPathComponent("proof.zip")
        let writer = try ZipWriter(url: url, createdAt: Date(timeIntervalSince1970: 0))
        try writer.add(path: "德育/", isDirectory: true)
        try writer.add(path: "德育/证明.txt", data: Data("123456789".utf8))
        try writer.finish()
        let data = try Data(contentsOf: url)
        XCTAssertEqual(ZipWriter.crc32(Data("123456789".utf8)), 0xcbf43926)
        XCTAssertEqual(Array(data.prefix(4)), [0x50, 0x4b, 0x03, 0x04])
        XCTAssertEqual(Array(data[6..<8]), [0x00, 0x08])
        XCTAssertNotNil(data.range(of: Data("德育/证明.txt".utf8)))
        XCTAssertEqual(Array(data.suffix(22).prefix(4)), [0x50, 0x4b, 0x05, 0x06])
        XCTAssertEqual(Array(data.suffix(22).dropFirst(10).prefix(2)), [0x02, 0x00])
    }

    private func makeRecord(date: String) -> AwardRecord {
        var record = AwardRecord()
        record.wuyu = "智育"
        record.awardName = "竞赛证明"
        record.awardDate = date
        record.level = "国家级"
        record.grade = "第1等级"
        record.role = "个人项目"
        record.photoFileNames = ["proof.jpg"]
        return record
    }

    private func temporaryDirectory() throws -> URL {
        let root = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
        try FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
        return root
    }
}
