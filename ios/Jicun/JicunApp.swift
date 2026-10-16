// 苹果端入口：四个原生标签页共享本地仓库，读取失败时阻止覆盖原有数据。
import SwiftUI

@main
@MainActor
struct JicunApp: App {
    @StateObject private var store = RecordStore()

    var body: some Scene {
        WindowGroup {
            Group {
                if let message = store.loadError {
                    ContentUnavailableView {
                        Label("材料暂时无法读取", systemImage: "externaldrive.badge.exclamationmark")
                    } description: {
                        Text(message)
                    } actions: {
                        Button("重新读取") { store.reload() }.buttonStyle(.borderedProminent)
                    }
                } else {
                    TabView {
                        CaptureScreen().tabItem { Label("存证", systemImage: "camera") }
                        RecordBrowser(achievementsOnly: false).tabItem { Label("记录", systemImage: "tray.full") }
                        RecordBrowser(achievementsOnly: true).tabItem { Label("成果", systemImage: "rosette") }
                        ExportScreen().tabItem { Label("导出", systemImage: "square.and.arrow.up") }
                    }
                }
            }
            .environmentObject(store)
            .tint(Color("AccentColor"))
            .environment(\.locale, Locale(identifier: "zh_CN"))
        }
    }
}
