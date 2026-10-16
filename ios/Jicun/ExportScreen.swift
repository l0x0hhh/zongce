// 原生导出流程：先体检，确认提醒后打包；记录或学年变化会使旧体检结果失效。
import SwiftUI

@MainActor
struct ExportScreen: View {
    @EnvironmentObject private var store: RecordStore
    @State private var selectedYear = AcademicYear.current(at: Date())
    @State private var issues: [ExportIssue]?
    @State private var checkedRevision: Int?
    @State private var checking = false
    @State private var exporting = false
    @State private var progress = 0.0
    @State private var confirmWarnings = false
    @State private var result: ExportResult?
    @State private var sharing: ExportResult?
    @State private var errorMessage: String?

    private var years: [String] { AcademicYear.years(in: store.records, currentYear: AcademicYear.current(at: Date())) }
    private var targets: [AwardRecord] { ExportCheck.targetItems(store.records, targetYear: selectedYear) }
    private var busy: Bool { checking || exporting || store.isWorking }
    private var hasBlocks: Bool { issues?.contains { $0.level == .block } ?? true }
    private var hasWarnings: Bool { issues?.contains { $0.level == .warning } ?? false }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker("目标学年", selection: $selectedYear) {
                        ForEach(years, id: \.self) { Text($0 + " 学年").tag($0) }
                    }.disabled(busy)
                    LabeledContent("本次范围", value: "\(targets.count) 条记录")
                    LabeledContent("证明照片", value: "\(targets.flatMap(\.photoFileNames).count) 张")
                } footer: {
                    Text("每次导出一个学年。日期缺失或格式错误的记录也会进入检查，以免遗漏。")
                }

                Section {
                    Button { check() } label: {
                        Label(issues == nil ? "检查导出材料" : "重新检查", systemImage: "checkmark.shield")
                    }.disabled(busy)
                    if checking { ProgressView("正在检查记录与照片…") }
                }

                if let issues {
                    Section("检查结果") {
                        if issues.isEmpty {
                            Label("材料检查通过", systemImage: "checkmark.circle.fill").foregroundStyle(.green)
                        }
                        ForEach(issues) { issue in
                            Label(issue.message,
                                  systemImage: issue.level == .block ? "xmark.octagon" : "exclamationmark.circle")
                                .foregroundStyle(issue.level == .block ? Color.red : Color.orange)
                        }
                        if hasBlocks {
                            Text("请到「记录」页补齐上述问题，再回来重新检查。")
                                .font(.footnote).foregroundStyle(.secondary)
                        } else {
                            Button {
                                if hasWarnings { confirmWarnings = true } else { startExport() }
                            } label: { Label("生成材料包", systemImage: "archivebox") }
                                .disabled(busy || checkedRevision != store.revision)
                        }
                    }
                }

                if exporting {
                    Section {
                        ProgressView(value: progress) { Text("正在处理照片与打包…") }
                        Text("\(Int(progress * 100))% · 请保持应用在前台")
                            .font(.footnote).foregroundStyle(.secondary)
                    }
                }

                if let result {
                    Section("材料包已生成") {
                        Label(result.targetYear + " 学年", systemImage: "checkmark.seal.fill").foregroundStyle(.green)
                        Text("\(result.recordCount) 条记录 · \(result.photoCount) 张照片 · \(ByteCountFormatter.string(fromByteCount: result.sizeBytes, countStyle: .file))")
                            .foregroundStyle(.secondary)
                        Button { sharing = result } label: {
                            Label("存储到「文件」或分享", systemImage: "square.and.arrow.up")
                        }
                        Text("请在分享面板中明确选择保存位置，或发送给需要的应用。关闭或取消分享不会删除原始材料。")
                            .font(.footnote).foregroundStyle(.secondary)
                    }
                }

                Section("导出内容") {
                    Label("按德、智、体、美、劳整理的五个文件夹", systemImage: "folder")
                    Label("照片统一转为 JPG，每张不超过 3.5MB", systemImage: "photo")
                    Label("附带「填报核对.txt」，可逐项勾选", systemImage: "checklist")
                    Text("原图保留在本机。导出材料包不包含私人备注，也不是可恢复完整应用数据的备份。")
                        .font(.footnote).foregroundStyle(.secondary)
                }
            }
            .navigationTitle("导出材料")
            .confirmationDialog("有需要核对的提醒", isPresented: $confirmWarnings, titleVisibility: .visible) {
                Button("已核对，继续生成材料包") { startExport() }
            } message: { Text("请确认上方的待补充字段和学年边界日期。提醒不阻止导出。") }
            .sheet(item: $sharing) { SharePanel(url: $0.url) }
            .alert("导出未完成", isPresented: errorPresented) {
                Button("知道了", role: .cancel) { errorMessage = nil }
            } message: { Text(errorMessage ?? "") }
            .onChange(of: selectedYear) { _, _ in resetCheck() }
            .onChange(of: store.revision) { _, _ in
                if !exporting { resetCheck() }
                if !years.contains(selectedYear) { selectedYear = AcademicYear.current(at: Date()) }
            }
        }
    }

    private var errorPresented: Binding<Bool> {
        Binding(get: { errorMessage != nil }, set: { if !$0 { errorMessage = nil } })
    }

    private func resetCheck() {
        issues = nil
        checkedRevision = nil
        result = nil
    }

    private func check() {
        guard let photos = store.photos else { return }
        let records = store.records
        let year = selectedYear
        let revision = store.revision
        checking = true
        result = nil
        Task {
            let checked = await Task.detached(priority: .userInitiated) {
                ExportCheck.run(records, targetYear: year, photoExists: photos.exists)
            }.value
            checking = false
            guard revision == store.revision, year == selectedYear else { resetCheck(); return }
            issues = checked
            checkedRevision = revision
        }
    }

    private func startExport() {
        guard checkedRevision == store.revision, !hasBlocks, !busy else {
            errorMessage = "材料已变化，请重新检查后再导出。"
            return
        }
        exporting = true
        progress = 0
        result = nil
        let year = selectedYear
        Task {
            do {
                result = try await store.export(targetYear: year) { value in
                    Task { @MainActor in progress = value }
                }
            } catch {
                errorMessage = error.localizedDescription
                issues = nil
                checkedRevision = nil
            }
            exporting = false
        }
    }
}
