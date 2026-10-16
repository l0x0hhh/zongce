// 苹果端记录模型：字段与安卓保持一致，照片以私有目录文件名关联。
import Foundation

enum Wuyu: String, CaseIterable, Codable, Identifiable, Sendable {
    case moral = "德育"
    case intellectual = "智育"
    case physical = "体育"
    case aesthetic = "美育"
    case labour = "劳育"

    var id: String { rawValue }
}

struct AwardRecord: Codable, Identifiable, Equatable, Sendable {
    var id = UUID()
    var wuyu = ""
    var awardName = ""
    var awardDate = ""
    var level = ""
    var grade = ""
    var role = ""
    var issuer = ""
    var note = ""
    var photoFileNames: [String] = []
    var createdAt = Date()
    var updatedAt = Date()

    var missingFields: [String] {
        [("级别", level), ("等级", grade), ("角色", role)]
            .filter { $0.1.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
            .map { $0.0 }
    }

    static let levels = ["国际级", "国家级", "省级", "市级", "校级", "院（系）级"]
    static let grades = ["第1等级", "第2等级", "第3等级", "优胜奖", "第1名", "第2名", "第3名"]
    static let roles = [
        "负责人（排名第一）", "主要成员（第二、三）", "一般成员", "主力队员", "一般队员",
        "第一作者", "第二作者", "其他作者", "个人项目"
    ]
}

struct StagedPhoto: Identifiable, Equatable, Sendable {
    let id: UUID
    let url: URL
}

enum JicunError: LocalizedError {
    case message(String)

    var errorDescription: String? {
        switch self {
        case .message(let text): return text
        }
    }
}
