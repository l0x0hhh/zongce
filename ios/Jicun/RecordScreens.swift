// 存证、记录和成果页面：照片先暂存，明确保存后落库；所有删除都通过 RecordStore。
import AVFoundation
import SwiftUI

enum PhotoSource: String, Identifiable {
    case camera, library
    var id: String { rawValue }
}

struct EditorRequest: Identifiable {
    let record: AwardRecord
    let isNew: Bool
    let initialSource: PhotoSource?
    var id: UUID { record.id }
}

@MainActor
struct CaptureScreen: View {
    @EnvironmentObject private var store: RecordStore
    @State private var editor: EditorRequest?

    private var currentYear: String { AcademicYear.current(at: Date()) }
    private var currentRecords: [AwardRecord] {
        store.records.filter { AcademicYear.label(for: $0.awardDate) == currentYear }
    }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    VStack(alignment: .leading, spacing: 12) {
                        Text("把每一份努力存下来。")
                            .font(.title2.bold())
                        Text("证书还在手上的时候存好，需要填报的时候一键导出。")
                            .foregroundStyle(.secondary)
                        HStack(spacing: 12) {
                            Button { begin(.camera) } label: {
                                Label("拍照存证", systemImage: "camera.fill").frame(maxWidth: .infinity)
                            }.buttonStyle(.borderedProminent)
                            Button { begin(.library) } label: {
                                Label("从相册选", systemImage: "photo.on.rectangle").frame(maxWidth: .infinity)
                            }.buttonStyle(.bordered)
                        }.controlSize(.large).disabled(store.isWorking)
                    }.padding(.vertical, 12)
                }
                Section("\(currentYear) 学年") {
                    LabeledContent("已经存好的成果", value: "\(currentRecords.count) 条")
                    LabeledContent("覆盖五育", value: "\(Set(currentRecords.map(\.wuyu)).count) / 5")
                }
                Section("最近存证") {
                    if store.records.isEmpty {
                        ContentUnavailableView("从第一份证明开始", systemImage: "doc.badge.plus",
                                               description: Text("拍一张证书，或从相册选择照片。"))
                    } else {
                        ForEach(Array(store.records.prefix(5))) { record in
                            Button { editor = EditorRequest(record: record, isNew: false, initialSource: nil) } label: {
                                RecordRow(record: record)
                            }.buttonStyle(.plain).disabled(store.isWorking)
                        }
                    }
                }
                Section("材料只保存在这台设备") {
                    Label("无需账号，日常存证与导出可离线使用。", systemImage: "lock.shield")
                    Text("原图保存在应用私有目录，并排除系统云备份。卸载应用会删除本机材料，请定期导出并存储到「文件」或其他安全位置。")
                        .font(.footnote).foregroundStyle(.secondary)
                    Text("暨存是个人独立项目；填报规则以学校与学院官方通知为准。")
                        .font(.footnote).foregroundStyle(.secondary)
                }
            }
            .navigationTitle("暨存")
            .sheet(item: $editor) { EntryScreen(request: $0) }
        }
    }

    private func begin(_ source: PhotoSource) {
        editor = EditorRequest(record: AwardRecord(), isNew: true, initialSource: source)
    }
}

@MainActor
struct RecordRow: View {
    @EnvironmentObject private var store: RecordStore
    let record: AwardRecord

    var body: some View {
        HStack(spacing: 12) {
            PhotoThumbnail(url: record.photoFileNames.first.flatMap { try? store.photos?.url(for: $0) })
            VStack(alignment: .leading, spacing: 5) {
                Text(record.awardName.isEmpty ? "未命名记录" : record.awardName)
                    .font(.headline).foregroundStyle(.primary).lineLimit(2)
                Text("\(record.wuyu) · \(record.awardDate)")
                    .font(.subheadline).foregroundStyle(.secondary)
                if !record.missingFields.isEmpty {
                    Label("\(record.missingFields.joined(separator: "、"))待补充", systemImage: "circle.dotted")
                        .font(.caption).foregroundStyle(.orange)
                }
            }
            Spacer(minLength: 0)
            Image(systemName: "chevron.right").font(.caption.bold()).foregroundStyle(.tertiary)
        }.padding(.vertical, 4).contentShape(Rectangle())
    }
}

@MainActor
struct RecordBrowser: View {
    @EnvironmentObject private var store: RecordStore
    let achievementsOnly: Bool
    @AppStorage("jicun.achievementYear") private var selectedYear = ""
    @State private var category = ""
    @State private var search = ""
    @State private var incompleteOnly = false
    @State private var selecting = false
    @State private var selected = Set<UUID>()
    @State private var pendingDeletion = Set<UUID>()
    @State private var showDeletion = false
    @State private var editor: EditorRequest?
    @State private var errorMessage: String?

    private var years: [String] { AcademicYear.years(in: store.records, currentYear: AcademicYear.current(at: Date())) }
    private var yearRecords: [AwardRecord] {
        achievementsOnly ? store.records.filter { AcademicYear.label(for: $0.awardDate) == selectedYear } : store.records
    }
    private var visible: [AwardRecord] {
        yearRecords.filter { record in
            (category.isEmpty || record.wuyu == category) &&
            (!incompleteOnly || !record.missingFields.isEmpty) &&
            (search.isEmpty || [record.awardName, record.issuer, record.note].contains {
                $0.localizedCaseInsensitiveContains(search)
            })
        }
    }
    private var visibleIDs: Set<UUID> { Set(visible.map(\.id)) }

    var body: some View {
        NavigationStack {
            List {
                if achievementsOnly {
                    Section {
                        Picker("评价学年", selection: $selectedYear) {
                            ForEach(years, id: \.self) { Text($0 + " 学年").tag($0) }
                        }
                        LabeledContent("存下的成果", value: "\(yearRecords.count) 条")
                        LabeledContent("证明照片", value: "\(yearRecords.flatMap(\.photoFileNames).count) 张")
                        ForEach(Wuyu.allCases) { item in
                            LabeledContent(item.rawValue, value: "\(yearRecords.filter { $0.wuyu == item.rawValue }.count) 条")
                        }
                    }
                }
                Section {
                    Picker("五育归属", selection: $category) {
                        Text("全部").tag("")
                        ForEach(Wuyu.allCases) { Text($0.rawValue).tag($0.rawValue) }
                    }
                    Toggle("只看待补充", isOn: $incompleteOnly)
                }
                Section("\(visible.count) 条记录") {
                    if visible.isEmpty {
                        ContentUnavailableView("还没有符合条件的记录", systemImage: "tray",
                                               description: Text("可以调整筛选，或到「存证」页添加材料。"))
                    }
                    ForEach(visible) { record in
                        Button {
                            if selecting {
                                if !selected.insert(record.id).inserted { selected.remove(record.id) }
                            } else { editor = EditorRequest(record: record, isNew: false, initialSource: nil) }
                        } label: {
                            HStack(spacing: 10) {
                                if selecting {
                                    Image(systemName: selected.contains(record.id) ? "checkmark.circle.fill" : "circle")
                                        .foregroundStyle(selected.contains(record.id) ? Color.accentColor : .secondary)
                                        .accessibilityLabel(selected.contains(record.id) ? "已选中" : "未选中")
                                }
                                RecordRow(record: record)
                            }
                        }
                        .buttonStyle(.plain)
                        .disabled(store.isWorking)
                        .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                            if !selecting {
                                Button("删除", role: .destructive) {
                                    pendingDeletion = [record.id]
                                    showDeletion = true
                                }.disabled(store.isWorking)
                            }
                        }
                    }
                }
            }
            .navigationTitle(achievementsOnly ? "我的成果" : "全部记录")
            .searchable(text: $search, prompt: "搜索名称、单位或备注")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(selecting ? "完成" : "多选") {
                        selecting.toggle()
                        selected.removeAll()
                    }.disabled(store.isWorking || (visible.isEmpty && !selecting))
                }
            }
            .safeAreaInset(edge: .bottom) {
                if selecting {
                    HStack {
                        Button(selected == visibleIDs ? "取消全选" : "全选") {
                            selected = selected == visibleIDs ? [] : visibleIDs
                        }
                        Spacer()
                        Button("删除 \(selected.count) 条", role: .destructive) {
                            pendingDeletion = selected
                            showDeletion = true
                        }.disabled(selected.isEmpty)
                    }
                    .padding().background(.regularMaterial).disabled(store.isWorking)
                }
            }
            .confirmationDialog("删除选中的 \(pendingDeletion.count) 条记录？", isPresented: $showDeletion,
                                titleVisibility: .visible) {
                Button("删除记录与不再使用的照片", role: .destructive) { deletePending() }
            } message: { Text("此操作无法撤销。其他记录仍在使用的照片会保留。") }
            .sheet(item: $editor) { EntryScreen(request: $0) }
            .alert("操作未完成", isPresented: errorPresented) {
                Button("知道了", role: .cancel) { errorMessage = nil }
            } message: { Text(errorMessage ?? "") }
            .onAppear { if !years.contains(selectedYear) { selectedYear = AcademicYear.current(at: Date()) } }
            .onChange(of: years) { _, choices in
                if !choices.contains(selectedYear) { selectedYear = AcademicYear.current(at: Date()) }
            }
            .onChange(of: visibleIDs) { _, ids in selected.formIntersection(ids) }
        }
    }

    private var errorPresented: Binding<Bool> {
        Binding(get: { errorMessage != nil }, set: { if !$0 { errorMessage = nil } })
    }

    private func deletePending() {
        let ids = pendingDeletion
        Task {
            do {
                try await store.delete(ids: ids)
                selected.subtract(ids)
            } catch { errorMessage = error.localizedDescription }
        }
    }
}
