// 本地记录仓库：JSON 原子提交、串行修改；删除先提交记录，再按提交后的引用清照片。
import Combine
import Foundation

private struct RecordSnapshot: Codable {
    let schemaVersion: Int
    let records: [AwardRecord]
}

enum RecordDisk {
    static func read(from url: URL) throws -> [AwardRecord] {
        guard FileManager.default.fileExists(atPath: url.path) else { return [] }
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .millisecondsSince1970
        let snapshot = try decoder.decode(RecordSnapshot.self, from: Data(contentsOf: url))
        guard snapshot.schemaVersion == 1,
              Set(snapshot.records.map(\.id)).count == snapshot.records.count else {
            throw JicunError.message("本地数据格式无法识别，已停止写入以保护原有材料。")
        }
        return snapshot.records
    }

    static func write(_ records: [AwardRecord], to url: URL) throws {
        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .millisecondsSince1970
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        let data = try encoder.encode(RecordSnapshot(schemaVersion: 1, records: records))
        // 目录已排除备份；原子替换完成之后不再执行可能抛错的操作。
        try data.write(to: url, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
    }

    static func delete(_ ids: Set<UUID>, from records: [AwardRecord], at url: URL,
                       photoStore: PhotoStore) throws -> [AwardRecord] {
        let remaining = records.filter { !ids.contains($0.id) }
        let candidates = Set(records.filter { ids.contains($0.id) }.flatMap(\.photoFileNames))
        try write(remaining, to: url)
        // 调用方持有修改闸门；remaining 就是已原子提交的库态，不使用删除前的引用数。
        let referenced = Set(remaining.flatMap(\.photoFileNames))
        for name in candidates.subtracting(referenced) {
            if photoStore.exists(name), let file = try? photoStore.url(for: name) {
                // 文件清理失败允许残留，绝不能回滚记录再造成记录指向缺失照片。
                try? FileManager.default.removeItem(at: file)
            }
        }
        return remaining
    }
}

@MainActor
final class RecordStore: ObservableObject {
    @Published private(set) var records: [AwardRecord] = []
    @Published private(set) var isWorking = false
    @Published private(set) var loadError: String?
    @Published private(set) var revision = 0

    private(set) var photos: PhotoStore?
    private var recordsURL: URL?

    init() { reload() }

    func reload() {
        guard !isWorking else { return }
        do {
            let support = try FileManager.default.url(for: .applicationSupportDirectory,
                                                      in: .userDomainMask, appropriateFor: nil, create: true)
            let root = support.appendingPathComponent("Jicun", isDirectory: true)
            try FileManager.default.createDirectory(at: root, withIntermediateDirectories: true,
                                                     attributes: [.protectionKey: FileProtectionType.completeUntilFirstUserAuthentication])
            try PhotoStore.excludeFromBackup(root)
            let photoStore = try PhotoStore(root: root)
            let file = root.appendingPathComponent("records-v1.json")
            let loaded = try RecordDisk.read(from: file)
            photos = photoStore
            recordsURL = file
            records = sorted(loaded)
            loadError = nil
            revision += 1
        } catch {
            loadError = "无法读取本地材料：\(error.localizedDescription)\n原文件已保留，请勿卸载应用。"
        }
    }

    func save(_ draft: AwardRecord, staged: [StagedPhoto], isNew: Bool) async throws {
        guard loadError == nil, let file = recordsURL, let photoStore = photos else {
            throw JicunError.message("本地材料尚未正常加载，暂时不能保存。")
        }
        guard !isWorking else { throw JicunError.message("正在处理材料，请稍后重试。") }
        guard !draft.awardName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
              AcademicYear.date(draft.awardDate) != nil, Wuyu(rawValue: draft.wuyu) != nil else {
            throw JicunError.message("请填写获奖名称、有效日期，并选择五育归属。")
        }
        guard isNew || records.contains(where: { $0.id == draft.id }) else {
            throw JicunError.message("这条记录已经不存在，请关闭后重新打开。")
        }
        isWorking = true
        defer { isWorking = false }
        let snapshot = records
        let updated = try await Task.detached(priority: .userInitiated) {
            var record = draft
            var names = record.photoFileNames
            for photo in staged {
                let name = try photoStore.importOriginal(from: photo.url)
                if !names.contains(name) { names.append(name) }
            }
            guard !names.isEmpty else { throw JicunError.message("请至少添加一张证明照片。") }
            guard names.allSatisfy({ photoStore.exists($0) }) else {
                throw JicunError.message("有照片文件缺失，请移除缺失照片并重新导入。")
            }
            record.photoFileNames = names
            record.awardName = record.awardName.trimmingCharacters(in: .whitespacesAndNewlines)
            record.updatedAt = Date()
            var next = snapshot.filter { $0.id != record.id }
            next.append(record)
            try RecordDisk.write(next, to: file)
            // 编辑中移除的旧照片也只在提交后、确认没有任何记录引用时清理。
            let before = Set(snapshot.first(where: { $0.id == record.id })?.photoFileNames ?? [])
            let referenced = Set(next.flatMap(\.photoFileNames))
            for name in before.subtracting(referenced) {
                if photoStore.exists(name), let url = try? photoStore.url(for: name) {
                    try? FileManager.default.removeItem(at: url)
                }
            }
            return next
        }.value
        records = sorted(updated)
        revision += 1
    }

    func delete(ids: Set<UUID>) async throws {
        guard loadError == nil, let file = recordsURL, let photoStore = photos else {
            throw JicunError.message("本地材料尚未正常加载，暂时不能删除。")
        }
        guard !isWorking else { throw JicunError.message("正在处理材料，请稍后重试。") }
        guard !ids.isEmpty else { return }
        isWorking = true
        defer { isWorking = false }
        let snapshot = records
        let next = try await Task.detached(priority: .userInitiated) {
            try RecordDisk.delete(ids, from: snapshot, at: file, photoStore: photoStore)
        }.value
        records = sorted(next)
        revision += 1
    }

    func export(targetYear: String, progress: @escaping @Sendable (Double) -> Void) async throws -> ExportResult {
        guard loadError == nil, let photoStore = photos else {
            throw JicunError.message("本地材料尚未正常加载，暂时不能导出。")
        }
        guard !isWorking else { throw JicunError.message("正在处理材料，请稍后重试。") }
        // 导出也持有修改闸门，避免后台读照片期间另一页面删掉原图。
        isWorking = true
        defer { isWorking = false }
        let snapshot = records
        return try await Task.detached(priority: .userInitiated) {
            try ZipExporter.export(snapshot, targetYear: targetYear, photos: photoStore, progress: progress)
        }.value
    }

    private func sorted(_ records: [AwardRecord]) -> [AwardRecord] {
        records.sorted {
            if $0.awardDate != $1.awardDate { return $0.awardDate > $1.awardDate }
            return $0.createdAt > $1.createdAt
        }
    }
}
