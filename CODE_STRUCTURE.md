<!-- 代码定位说明：安卓模块、独立 iOS 工程，以及 Windows 发起的苹果云端发布入口。 -->
# 代码结构说明

本文档用于快速定位 `zongce-android` 的代码模块。修改功能前，建议先根据下表找到对应层级，再检查相关测试和调用链。

每次开发会话开始前，请先阅读根目录的 `VERSION_HISTORY.md`，确认当前版本、已有更新、验证状态和未提交改动。

## iPhone 原生工程（ios/）

`ios/Jicun.xcodeproj` 是独立的 SwiftUI 工程，最低部署 iOS 17，Swift 5 语言模式，无第三方依赖。安卓 Gradle 模块与发布配置未改动。当前只交付开发源码，按用户要求未运行编译、模拟器或测试。

调用关系：`JicunApp` → `CaptureScreen` / `RecordBrowser` / `EntryScreen` / `ExportScreen` → 共享的 `RecordStore`。记录和原图落在本机 Application Support；写入、删除和导出通过同一修改闸门串行处理。

| 文件 | 职责 |
|---|---|
| `ios/Jicun/AwardRecord.swift` | 与安卓对应的获奖字段、五育、照片暂存模型 |
| `ios/Jicun/RecordStore.swift` | 本地 JSON 原子提交、坏数据保护、提交后按引用删图、导出锁 |
| `ios/Jicun/PhotoStore.swift` | 原件哈希、备份排除、ImageIO 缩略图、EXIF 与 JPG 转码 |
| `ios/Jicun/PhotoPicker.swift` | 系统相册、相机、Quick Look 与系统分享桥接 |
| `ios/Jicun/JicunApp.swift` | 应用入口、四个标签页、数据加载失败保护 |
| `ios/Jicun/RecordScreens.swift` | 存证首页、记录筛选、成果统计、多选删除 |
| `ios/Jicun/EntryScreen.swift` | 录入 / 编辑、日期确认和未保存照片生命周期 |
| `ios/Jicun/ExportScreen.swift` | 体检、提醒确认、导出进度和分享；记录变化使体检失效 |
| `ios/Jicun/ExportRules.swift` | 日期 / 学年、文件名和唯一导出范围判定 |
| `ios/Jicun/ZipExporter.swift` | 照片落位、重名去重、清单、.part 完成后改名 |
| `ios/Jicun/ZipWriter.swift` | UTF-8 ZIP32 / STORE 写入、CRC32、目录和容量保护 |
| `ios/JicunTests/JicunTests.swift` | 固定学年、导出格式和文件删除安全的回归源码，未执行 |

工程、资源、隐私配置与全部文件清单见 [ios/README.md](ios/README.md)。Windows 端通过 `.github/workflows/ios-testflight.yml` 手动发起 macOS 云端发布：`ios/scripts/check-release-config.py` 做不编译的前置检查，`ios/scripts/release-testflight.sh` 负责临时签名、归档、导出、验证与上传。操作步骤见 [ios/WINDOWS_RELEASE.md](ios/WINDOWS_RELEASE.md)。

当前尚未开通苹果开发者计划，因此没有签名上传或有效 TestFlight 安装链接；官网独立仓库的 `public/downloads/ios.json` 保持筹备状态。无需本地 Mac，实际苹果编译与签名由具备凭证的云端 macOS 执行。

## 整体调用关系（Android）

```text
MainActivity
    ├── WidgetActions           桌面组件入口协议（动作常量 + 是否为入口动作的判断）
    └── App / Compose Navigation
          ├── CaptureScreen     拍摄、导入、最近记录与更新入口
          ├── EntryScreen       新增或编辑获奖记录
          ├── ListScreen        查看、筛选和管理记录
          ├── AchievementScreen 按学年回看成果，支持多选删除
          └── ExportScreen      校验并导出材料包
    ├── UpdateDialog            更新检查、下载进度和安装入口
    └── YearDeleteDialog        导出并分享后询问「是否删除这一学年」

JicunWidgetReceiver（系统广播）
    └── JicunWidget             Glance 组件界面：发 Intent 给 MainActivity，不碰数据库

RecordViewModel（记录域：记录流 / 照片 / 多选 / 删除 / 学年偏好 / 删除询问闸门）
    ├── AwardDao               读写 Room 数据库
    ├── PhotoStore             管理本地证明照片
    ├── RecordDeletion         删除的唯一入口（先删库 → 重查引用 → 只删 0 引用文件）
    ├── AchievementYearStore   成果页学年偏好（SharedPreferences）
    └── YearDeletePromptGate   导出后「是否删除这一学年」的闸门

ExportViewModel（导出域：体检 → 确认 → 打包 → 完成/失败）
    ├── ExportCheck            导出前校验
    └── ZipExporter            生成 ZIP 材料包

UpdateViewModel（更新域：检查 / 下载 / 节流 / 手动·静默并发保护）
    └── UpdateChecker          读取更新清单并下载 APK

三个 ViewModel 在 MainActivity 作为组合根接线；跨域协作（分享 → 删除询问、
重置导出 → 重置删除闸门）只发生在 MainActivity 的组合处。
```

## 入口与导航

| 文件 | 职责 |
| --- | --- |
| `app/src/main/java/com/zongce/app/MainActivity.kt` | Android Activity、Compose 根入口、页面导航和组件入口路由 |
| `app/src/main/java/com/zongce/app/ZongceApp.kt` | Application 类 |
| `app/src/main/java/com/zongce/app/WidgetActions.kt` | 桌面组件与主页面之间的入口协议（动作常量 + `isEntryAction`）。组件只发 action 字符串，业务一律由主 Activity 承接。**注：`OPEN_ACHIEVEMENT` 在成果概览组件（v1.4.0）移除后已无发送方，但按 PRD §7.3 保留常量与路由**——改它要动 `isWidgetAction` 协议，收益不抵风险 |

新增页面、调整页面路由，或接收新的外部入口动作时，优先检查 `MainActivity.kt`。

## 桌面小组件

| 文件 | 职责 |
| --- | --- |
| `app/src/main/java/com/zongce/app/widget/JicunWidget.kt` | 组件界面（Glance）：标题行 + 「拍照 / 相册」两个入口。只构造带 action 的显式 Intent，不加 NEW_TASK 会另起实例，故已加 |
| `app/src/main/java/com/zongce/app/widget/JicunWidgetReceiver.kt` | `GlanceAppWidgetReceiver`，把组件挂到系统的 `APPWIDGET_UPDATE` 广播上 |
| `app/src/main/res/xml/jicun_widget_info.xml` | 组件规格：3×2 格（约 180×110dp）、可伸缩、`updatePeriodMillis=0`（内容是静态入口，无需轮询） |

改组件外观、尺寸或入口按钮时只动 `JicunWidget.kt` 与 `jicun_widget_info.xml`；改点击后的行为一律回到 `MainActivity.kt` + `CaptureScreen.kt`——不要在组件里复制拍照/相册逻辑（见 ADR-0001）。

组件用的两枚图标是自带填色的矢量图（`ic_widget_camera.xml` 白色、`ic_widget_gallery.xml` 主色）；`drawable-xxhdpi/widget_logo.png` 是 logo 的 72px 缩小版，专门给组件标题行用——**别直接引用 `drawable/logo.png`**（1254×1254 / 1.1MB，桌面渲染时会按原图解码，白吃几 MB 内存）。

## 核心规则与图片处理

| 文件 | 职责 |
| --- | --- |
| `core/AcademicYear.kt` | 学年归属、边界日确认和日期格式校验（只有格式错误才阻塞录入） |
| `core/FileNameRule.kt` | 导出图片文件名生成、非法字符清理和长度限制 |
| `core/ImageTools.kt` | JPEG 转换、EXIF 旋转、导出压缩和缩略图生成 |

修改学年窗口或文件名格式时，必须同步检查对应单元测试和导出逻辑。

## 数据层

| 文件 | 职责 |
| --- | --- |
| `data/AwardRecord.kt` | 获奖记录、照片实体、五育分类和字段选项 |
| `data/AwardDao.kt` | Room 查询、增删改和照片关联操作 |
| `data/AppDatabase.kt` | Room 数据库单例及数据库配置 |
| `data/PhotoStore.kt` | 应用私有目录中的照片导入、保存、读取和删除 |
| `data/RecordDeletion.kt` | **删除的唯一入口**：单条 / 多选 / 整个学年三条路径都经过它。强制「先 DB 事务 → 按删除后的库态重查引用 → 只删 0 引用文件」，纯 Kotlin 可单测 |
| `data/AchievementYearStore.kt` | 成果页学年偏好（SharedPreferences `jicun_achievement_widget` / `selected_year`）。由已移除的成果组件学年存储下沉而来，键名刻意不改 |
| `data/YearDeletePromptGate.kt` | 导出后「要不要问一句：删除这一学年」的闸门（纯 Kotlin）。三个状态只活在内存里，进程被杀则冷启动不弹不删；`markShared` / `onReturnedFromShare` / `dismiss` / `allowRetry` / `reset` |

修改实体字段时，需要同时检查数据库版本、DAO 查询、ViewModel 和新增/编辑页面。

删除相关改动必须走 `RecordDeletion.delete()`，**不要在任何地方手写 `if (photoReferenceCount(...) <= 1) photoStore.delete(...)`**：跨学年可以共用同一张照片，"先删文件后删库"或"用删除前的快照计数"都会造成不可逆的丢照片。

## 导出层

| 文件 | 职责 |
| --- | --- |
| `export/ExportCheck.kt` | 导出前体检：阻断项（缺字段、照片丢失）与提醒项（待补充字段、边界日、跨学年）。`targetItems()` / `excludedCount()` 是学年过滤的唯一实现，UI 与导出都必须调它们 |
| `export/ZipExporter.kt` | 按五育生成目录、生成清单和写出 ZIP 文件 |

导出流程的主要顺序是：运行 `ExportCheck` → 有阻断项则先修；只有提醒项则过确认页 → 用 `ExportCheck.targetItems()` 取本次范围 → `ZipExporter` → 生成并分享 ZIP。

`ExportCheck.run()`、`ZipExporter.export()`、`ExportViewModel.checkBeforeExport()` 的 `targetYear` 都是必填参数：这类"档位"参数一旦带默认值就会随系统日期静默滑动，调用方（尤其是测试）会在不自知的情况下换一个学年。

## 更新层

| 文件 | 职责 |
| --- | --- |
| `update/UpdateChecker.kt` | 并发查询镜像清单与 GitHub Release、取版本更高者、比较版本号、下载 APK 并提供安装用 Uri |

更新源策略：镜像清单（`BuildConfig.UPDATE_MANIFEST_URL`，构建时由 Gradle 属性 `updateManifestUrl` 写入）与 GitHub Release **并发请求、取版本号更高者**；镜像只是国内更快的下载源而非唯一权威，只有一边可达也照样能检查更新，两边都失败才报错。改动更新逻辑时，注意同时检查下载临时文件（`.part`）与 FileProvider 路径（`res/xml/file_paths.xml`）。

## UI 与业务编排

| 文件 | 职责 |
| --- | --- |
| `ui/RecordViewModel.kt` | 记录域编排：记录流、照片导入、保存/删除、多选态与删除执行、学年偏好、导出后删除的 pending 状态机与闸门。同文件定义 `YearDeletePrompt` / `ImportFailure` 类型 |
| `ui/ExportViewModel.kt` | 导出域编排：导出状态机（Idle / Blocked / Confirm / Exporting / Done / Error）。同文件定义 `ExportState` 类型；只依赖 ExportCheck / ZipExporter，不摸删除域 |
| `ui/UpdateViewModel.kt` | 更新域编排：检查、下载、节流与手动/静默并发保护（epoch）。`UpdateUiState` 定义在 `UpdateDialog.kt`（UI 状态跟随弹窗） |
| `ui/CaptureScreen.kt` | 相机拍摄、系统图片选择和最近记录展示 |
| `ui/EntryScreen.kt` | 新增、编辑获奖记录和表单校验 |
| `ui/ListScreen.kt` | 记录列表、五育筛选、预览和删除入口 |
| `ui/AchievementScreen.kt` | 按学年回看成果：学年 chip、学年概览、多选删除（选择态在 ViewModel，页面用 `Box` + 底部操作条承载，不自带 `Scaffold`） |
| `ui/ExportScreen.kt` | 目标学年选择（仅在可重新体检的状态下开放）、校验反馈、提醒确认页、导出进度和分享（分享走 `ActivityResultLauncher`，回来才问是否删除） |
| `ui/YearDeleteDialog.kt` | 导出并分享后询问「是否删除这一学年」，与 `UpdateDialog` 同级渲染在 `MainActivity.App()` |
| `ui/UpdateDialog.kt` | 更新检查、下载进度和系统安装入口 |
| `ui/GlassNavigationBar.kt` | 液态玻璃底部导航栏（半透明、细描边、选中态） |
| `ui/Theme.kt` | 颜色、字体与圆角等视觉主题定义 |
| `ui/UiKit.kt` | 公共 Compose 控件和照片缩略图 |

页面显示问题优先查对应 Screen；记录/删除问题优先查 `RecordViewModel`，导出流程问题优先查 `ExportViewModel`，更新问题优先查 `UpdateViewModel`；跨域接线（分享 → 删除询问、重置导出 → 重置删除闸门）在 `MainActivity`；整体视觉调整优先查 `Theme.kt` 与 `GlassNavigationBar.kt`。

## 测试位置

| 文件 | 覆盖内容 |
| --- | --- |
| `app/src/test/java/com/zongce/app/core/AcademicYearTest.kt` | 学年归属、边界和日期格式 |
| `app/src/test/java/com/zongce/app/core/AcademicYearYearScopeTest.kt` | 严格学年过滤 `AcademicYear.inYear()`：删除口径比导出口径严一格 |
| `app/src/test/java/com/zongce/app/core/FileNameRuleTest.kt` | 文件名格式、清理和长度限制 |
| `app/src/test/java/com/zongce/app/data/RecordDeletionTest.kt` | 删除顺序铁律与跨学年引用保护（含"共用照片的文件不能被删"） |
| `app/src/test/java/com/zongce/app/data/YearDeletePromptGateTest.kt` | 导出后询问的时序规则：三条回来路径各弹一次且仅一次、点保留后不再追问、失败可重试但需重新分享、闸门无持久化出口 |
| `app/src/test/java/com/zongce/app/export/ExportCheckTest.kt` | 导出前体检：照片丢失阻塞、选填字段只提醒、跨学年只提示 |

运行测试：

```powershell
.\gradlew.bat test
```

相机、图片选择器、图片导入、ZIP 分享、更新安装和不同 Android 版本兼容性仍需要在真机或模拟器上验证。

## 构建配置与流水线

| 文件 | 职责 |
| --- | --- |
| `settings.gradle.kts` | 项目名称、模块和依赖仓库配置 |
| `build.gradle.kts` | Android、Kotlin、Compose 和 KSP 插件版本 |
| `app/build.gradle.kts` | Android 模块配置、SDK、签名、依赖和测试配置 |
| `gradle.properties` | Gradle 参数；本地签名与 `updateManifestUrl` 也通过 Gradle 属性注入 |
| `gradle/wrapper/` | Gradle Wrapper |
| `.github/workflows/ci.yml` | push `main` / PR：跑测试、构建 debug APK 并上传产物 |
| `.github/workflows/release.yml` | 标签 `v*.*.*` 或手动触发：注入签名、构建并发布 GitHub Release |

## 架构决策记录

| 文件 | 内容 |
| --- | --- |
| `docs/adr/0001-widget-entry-routing.md` | 桌面组件入口统一由主 Activity 承接，以及液态玻璃导航不引入大型动效框架 |

新增影响面较大的技术选择时，在本目录追加 ADR。

## 常见修改定位

- 修改获奖记录字段：`AwardRecord.kt` → `AwardDao.kt` → `RecordViewModel.kt` → `EntryScreen.kt` / `ListScreen.kt`。
- 修改拍照或导入照片：`CaptureScreen.kt` → `RecordViewModel.kt` → `PhotoStore.kt`。
- 修改学年判断：`AcademicYear.kt` → `AcademicYearTest.kt` → `ExportCheck.kt`。
- 修改导出目录、文件名或 ZIP 内容：`FileNameRule.kt` / `ZipExporter.kt` → `ExportCheck.kt` → `ExportViewModel.kt` → `ExportScreen.kt`。
- 修改更新逻辑或安装流程：`UpdateChecker.kt` → `UpdateViewModel.kt` → `UpdateDialog.kt`。
- 修改桌面小组件：`widget/JicunWidget.kt` / `res/xml/jicun_widget_info.xml`（外观与尺寸）→ `MainActivity.kt` / `CaptureScreen.kt`（点击后的行为）→ `docs/adr/0001-widget-entry-routing.md`。
- 修改页面路由或外部入口：`MainActivity.kt`。
- 修改通用 UI 控件或主题：`UiKit.kt` / `Theme.kt` / `GlassNavigationBar.kt`。
