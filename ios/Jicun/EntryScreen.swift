// 原生录入表单：获奖日期显式填写，照片原件暂存，取消编辑不修改已保存的数据。
import AVFoundation
import SwiftUI

@MainActor
struct EntryScreen: View {
    @EnvironmentObject private var store: RecordStore
    @Environment(\.dismiss) private var dismiss
    let request: EditorRequest
    @State private var draft: AwardRecord
    @State private var staged: [StagedPhoto] = []
    @State private var picker: PhotoSource?
    @State private var preview: PhotoPreviewItem?
    @State private var importing = false
    @State private var saving = false
    @State private var started = false
    @State private var isClosed = false
    @State private var showDate = false
    @State private var chosenDate = Date()
    @State private var confirmBoundary = false
    @State private var confirmDiscard = false
    @State private var cameraDenied = false
    @State private var errorMessage: String?

    init(request: EditorRequest) {
        self.request = request
        _draft = State(initialValue: request.record)
    }

    private var busy: Bool { importing || saving || store.isWorking }
    private var hasChanges: Bool { draft != request.record || !staged.isEmpty }
    private var canSave: Bool {
        !draft.awardName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
        AcademicYear.date(draft.awardDate) != nil && Wuyu(rawValue: draft.wuyu) != nil &&
        (!draft.photoFileNames.isEmpty || !staged.isEmpty)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    if !draft.photoFileNames.isEmpty || !staged.isEmpty {
                        ScrollView(.horizontal) {
                            HStack(alignment: .top, spacing: 16) {
                                ForEach(draft.photoFileNames, id: \.self) { name in
                                    VStack {
                                        Button {
                                            if let photos = store.photos, photos.exists(name), let url = try? photos.url(for: name) {
                                                preview = PhotoPreviewItem(url: url)
                                            } else { errorMessage = "这张照片的原文件缺失，请移除后重新导入。" }
                                        } label: { PhotoThumbnail(url: try? store.photos?.url(for: name), edge: 104) }
                                        Button("移除", role: .destructive) { draft.photoFileNames.removeAll { $0 == name } }
                                            .font(.caption).padding(.vertical, 6)
                                    }
                                }
                                ForEach(staged) { photo in
                                    VStack {
                                        Button { preview = PhotoPreviewItem(url: photo.url) } label: {
                                            PhotoThumbnail(url: photo.url, edge: 104)
                                        }
                                        Button("移除", role: .destructive) {
                                            PhotoStore.discard([photo])
                                            staged.removeAll { $0.id == photo.id }
                                        }.font(.caption).padding(.vertical, 6)
                                    }
                                }
                            }.padding(.vertical, 8)
                        }
                    }
                    HStack {
                        Button { choose(.camera) } label: { Label("拍照", systemImage: "camera") }
                        Spacer()
                        Button { choose(.library) } label: { Label("从相册添加", systemImage: "photo.on.rectangle") }
                    }.buttonStyle(.borderless)
                    if importing { ProgressView("正在准备照片，请稍候…") }
                } header: { Text("证明照片 · 至少一张") } footer: {
                    Text("支持多张证明；每次可从相册选取最多 20 张。导出会转换副本，已保存的原图保留。")
                }

                Section("基本信息 · 必填") {
                    TextField("获奖名称", text: $draft.awardName, axis: .vertical)
                    Picker("五育归属", selection: $draft.wuyu) {
                        Text("请选择").tag("")
                        ForEach(Wuyu.allCases) { Text($0.rawValue).tag($0.rawValue) }
                    }
                    HStack {
                        TextField("获奖时间 yyyy-MM-dd", text: $draft.awardDate)
                            .keyboardType(.numbersAndPunctuation)
                            .textInputAutocapitalization(.never)
                        Button {
                            chosenDate = AcademicYear.date(draft.awardDate) ?? Date()
                            showDate = true
                        } label: { Image(systemName: "calendar") }
                            .accessibilityLabel("选择获奖日期").buttonStyle(.borderless)
                    }
                    if let year = AcademicYear.label(for: draft.awardDate) {
                        Label("归入 \(year) 学年", systemImage: "calendar.badge.checkmark")
                            .foregroundStyle(.secondary)
                    } else if !draft.awardDate.isEmpty {
                        Text("请填写有效日期，例如 2025-11-23。")
                            .font(.footnote).foregroundStyle(.red)
                    }
                    if AcademicYear.isBoundary(draft.awardDate) {
                        Text("此日期处于学年首尾，保存前请对照证书确认。")
                            .font(.footnote).foregroundStyle(.orange)
                    }
                    Text("请填写证书上的获奖时间，拍摄日期不等于获奖日期。")
                        .font(.footnote).foregroundStyle(.secondary)
                }

                Section {
                    ChoiceField(title: "获奖级别", text: $draft.level, options: AwardRecord.levels)
                    ChoiceField(title: "等级或名次", text: $draft.grade, options: AwardRecord.grades)
                    ChoiceField(title: "本人角色", text: $draft.role, options: AwardRecord.roles)
                    TextField("发证或主办单位", text: $draft.issuer, axis: .vertical)
                    TextField("备注", text: $draft.note, axis: .vertical).lineLimit(3...6)
                } header: { Text("补充信息 · 可以稍后完善") } footer: {
                    Text("级别、等级和角色未填写时，导出前会提醒；私人备注不进入填报核对清单。")
                }
                if saving { Section { ProgressView("正在保存原图与记录…") } }
            }
            .disabled(busy)
            .navigationTitle(request.isNew ? "存一份证明" : "编辑记录")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") {
                        if hasChanges { confirmDiscard = true } else { close() }
                    }.disabled(busy)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("保存") {
                        if AcademicYear.isBoundary(draft.awardDate) { confirmBoundary = true } else { save() }
                    }.disabled(busy || !canSave)
                }
            }
            .sheet(item: $picker) { source in
                Group {
                    switch source {
                    case .camera: CameraPicker(completion: receive)
                    case .library: LibraryPicker(completion: receive)
                    }
                }.interactiveDismissDisabled()
            }
            .sheet(item: $preview) { item in
                NavigationStack {
                    PhotoPreview(url: item.url)
                        .navigationTitle("证明照片").navigationBarTitleDisplayMode(.inline)
                        .toolbar { ToolbarItem(placement: .confirmationAction) { Button("完成") { preview = nil } } }
                }
            }
            .sheet(isPresented: $showDate) {
                NavigationStack {
                    DatePicker("获奖日期", selection: $chosenDate, displayedComponents: .date)
                        .datePickerStyle(.graphical).padding()
                        .environment(\.calendar, Calendar(identifier: .gregorian))
                        .environment(\.timeZone, TimeZone(secondsFromGMT: 0)!)
                        .navigationTitle("证书上的获奖日期").navigationBarTitleDisplayMode(.inline)
                        .toolbar {
                            ToolbarItem(placement: .cancellationAction) { Button("取消") { showDate = false } }
                            ToolbarItem(placement: .confirmationAction) {
                                Button("确定") {
                                    draft.awardDate = AcademicYear.text(for: chosenDate, timeZone: TimeZone(secondsFromGMT: 0)!)
                                    showDate = false
                                }
                            }
                        }
                }.presentationDetents([.medium, .large])
            }
            .confirmationDialog("请确认学年边界日期", isPresented: $confirmBoundary, titleVisibility: .visible) {
                Button("日期无误，保存记录") { save() }
            } message: { Text("获奖时间为 \(draft.awardDate)，归入 \(AcademicYear.label(for: draft.awardDate) ?? "") 学年。") }
            .confirmationDialog("放弃尚未保存的修改？", isPresented: $confirmDiscard, titleVisibility: .visible) {
                Button("放弃修改", role: .destructive) { close() }
            } message: { Text("已保存的记录和原图不受影响。") }
            .alert("相机暂不可用", isPresented: $cameraDenied) {
                Button("打开设置") {
                    if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
                }
                Button("取消", role: .cancel) {}
            } message: { Text("请在系统设置中允许暨存使用相机，也可以从相册选择证明照片。") }
            .alert("操作未完成", isPresented: errorPresented) {
                Button("知道了", role: .cancel) { errorMessage = nil }
            } message: { Text(errorMessage ?? "") }
        }
        .interactiveDismissDisabled(busy || hasChanges)
        .task {
            guard !started, !Task.isCancelled else { return }
            started = true
            if let source = request.initialSource { choose(source) }
        }
    }

    private var errorPresented: Binding<Bool> {
        Binding(get: { errorMessage != nil }, set: { if !$0 { errorMessage = nil } })
    }

    private func choose(_ source: PhotoSource) {
        guard !busy else { return }
        importing = true
        if source == .library { picker = .library; return }
        guard UIImagePickerController.isSourceTypeAvailable(.camera) else {
            importing = false
            errorMessage = "这台设备暂时无法拍照，请从相册选择证明照片。"
            return
        }
        Task {
            let status = AVCaptureDevice.authorizationStatus(for: .video)
            let allowed: Bool
            if status == .notDetermined { allowed = await AVCaptureDevice.requestAccess(for: .video) }
            else { allowed = status == .authorized }
            guard !isClosed else { importing = false; return }
            if allowed { picker = .camera }
            else { importing = false; cameraDenied = true }
        }
    }

    private func receive(_ result: Result<[StagedPhoto], Error>) {
        picker = nil
        importing = false
        switch result {
        case .success(let photos):
            if !isClosed { staged.append(contentsOf: photos) } else { PhotoStore.discard(photos) }
        case .failure(let error):
            if !isClosed { errorMessage = "导入未完成，已选照片未保存：\(error.localizedDescription)" }
        }
    }

    private func save() {
        saving = true
        Task {
            do {
                try await store.save(draft, staged: staged, isNew: request.isNew)
                close()
            } catch { errorMessage = error.localizedDescription }
            saving = false
        }
    }

    private func close() {
        isClosed = true
        PhotoStore.discard(staged)
        staged.removeAll()
        dismiss()
    }
}

@MainActor
private struct ChoiceField: View {
    let title: String
    @Binding var text: String
    let options: [String]

    var body: some View {
        HStack {
            TextField(title, text: $text, axis: .vertical)
            Menu {
                Button("暂不填写") { text = "" }
                ForEach(options, id: \.self) { option in Button(option) { text = option } }
            } label: { Image(systemName: "chevron.up.chevron.down").padding(.vertical, 8) }
                .accessibilityLabel("选择\(title)")
        }
    }
}
