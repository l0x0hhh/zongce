<!-- 苹果端交付说明：Windows 开发、GitHub macOS 云端发布，区分源码 / 配置与实际签名分发。 -->
# 暨存 · iPhone 版

独立 SwiftUI 原生工程，最低部署版本 **iOS 17.0**，应用界面为简体中文。与安卓端沿用同一套获奖字段、五育分类、学年归属和导出规则。

**当前为 0.1.0 开发源码，尚未编译、安装或上架。** 按本次用户要求，没有运行构建、模拟器或测试，也没有生成 IPA、上传 TestFlight、配置证书或购买开发者会员。

## 已编写的功能

- **存证**：系统相机拍照，或从系统相册每次选择最多 20 张照片；支持多次添加和同一记录多张证明。
- **录入**：五育、获奖名称、获奖时间、级别、等级或名次、本人角色、发证单位和私人备注。获奖日期由用户明确填写，学年边界日需再次确认。
- **记录**：查看、编辑、按五育筛选、搜索名称 / 单位 / 备注、只看待补充，以及单条和批量删除。
- **成果**：选择学年，查看记录数、照片数与五育分布，记住上次选择。
- **导出**：先体检，提醒确认后按学年导出 ZIP；包含五育目录、规范 JPG 文件名与 UTF-8 BOM / CRLF 的 `填报核对.txt`。
- **图片处理**：ImageIO 按需解码，修正 EXIF 方向（含镜像），将 HEIC 等图片副本转 JPG，确保每张导出图片不超过 3.5MB。
- **系统分享**：完成的 ZIP 通过原生分享面板存到「文件」或交给其他应用。取消分享会保留本机材料。

## 从 Windows 发起云端发布

已新增 `.github/workflows/ios-testflight.yml` 手动工作流：默认只检查配置，选择上传后才在 GitHub 的 macOS runner 上编译、签名并提交 App Store Connect。无需本地 Mac；仍需 Apple Developer Program 会员、应用记录、分发证书 / 私钥、描述文件和团队 API Key。

**当前用户尚未开通开发者计划，苹果签名上传未执行。** 账号准备、在 Windows 生成签名材料、六项 Secrets 与两项 Variables、TestFlight 审核和官网邀请开放步骤见 [WINDOWS_RELEASE.md](WINDOWS_RELEASE.md)。官网先展示“内测准备中”，拿到真实可安装的邀请后再启用入口。

## 可选：在 Mac 上打开工程

1. 将仓库复制或拉取到 Mac，安装带 iOS SDK 的 Xcode。
2. 打开 `ios/Jicun.xcodeproj`，选择共享方案 **Jicun**。
3. 在 **Jicun → Signing & Capabilities** 中选择自己的 Team；将默认 Bundle Identifier `com.zongce.jicun.ios` 改为该团队可用的标识。需要运行测试时，为 **JicunTests** 选择同一团队，并同步其独立的 Bundle Identifier。
4. 连接 iPhone，完成开发者模式与信任设置。后续自行运行或打包前，应先进行下方人工验收。

工程使用 Swift 5 语言模式，不依赖 CocoaPods、Swift Package 或第三方 ZIP / 图片库。iOS 工程独立于 Gradle，现有安卓构建和发布流程不包含苹果端。

**从源码到用户可安装还需要签名和分发。** 通过 TestFlight 测试和 App Store 发布需要 Apple Developer Program 会员；签名、Archive、上传和审核应在具备相应权限的 Mac / 苹果开发环境中完成。当前仓库没有签名凭证，也没有公开的 iPhone 安装链接。参见 [Apple 的分发说明](https://developer.apple.com/tutorials/develop-in-swift/welcome-to-app-distribution)。

## 本地数据与原图保护

- 记录保存在 `Application Support/Jicun/records-v1.json`，带独立的 `schemaVersion = 1`；采用原子替换写入，读取失败时停止修改并显示恢复提示，不把坏文件当空数据覆盖。
- 照片保存在同目录下的 `photos/`，按完整 SHA-256 和实际图片类型命名。复制系统提供的当前图片表示并保存其字节；导出只处理副本。
- 记录与原图所在目录排除系统云备份。照片导入与记录写入失败时，可能保留尚未引用的原图，避免误删现有材料。
- 保存、删除、导出共用修改闸门。删除先提交剩余记录，再依据已提交记录的照片引用清理文件；跨记录、跨学年共用的照片会保留。
- 取消编辑只清理本次尚未保存的暂存照片。照片预览、选图和日期弹层切换不会清理已保存的材料。
- 私人备注不写入填报清单。导出的 ZIP 用于填报与照片副本保存，不含全部数据库字段，也没有应用数据恢复入口。
- 文件使用系统文件保护。应用自身没有服务器、账号、统计 SDK、广告、跟踪或材料上传逻辑；详见 [PRIVACY.md](PRIVACY.md)。

**卸载应用会删除本机材料。** 请将重要材料包明确存到「文件」或自己的其他安全位置。苹果与安卓设备之间不会自动同步；当前也没有安卓历史记录迁移、完整备份恢复、iOS 桌面小组件、分享后清学年或应用内更新功能。

## 文件定位

| 文件 | 职责 |
|---|---|
| `Jicun.xcodeproj/project.pbxproj` | 应用 / 测试目标、iOS 17、资源和版本配置 |
| `Jicun.xcodeproj/xcshareddata/xcschemes/Jicun.xcscheme` | 共享运行、测试和 Archive 方案 |
| `Jicun/JicunApp.swift` | 应用入口、四个标签页、数据读取失败保护 |
| `Jicun/AwardRecord.swift` | 五育、记录、暂存照片和错误模型 |
| `Jicun/RecordStore.swift` | 本地 JSON、原子保存、删除与导出修改闸门 |
| `Jicun/PhotoStore.swift` | 原图、哈希、暂存、缩略图、JPEG 转换 |
| `Jicun/PhotoPicker.swift` | 系统相册、相机、Quick Look 预览和系统分享 |
| `Jicun/RecordScreens.swift` | 存证首页、记录筛选、成果统计和批量删除 |
| `Jicun/EntryScreen.swift` | 录入 / 编辑表单、明确选择日期和照片暂存 |
| `Jicun/ExportRules.swift` | 学年、文件名、导出范围和体检 |
| `Jicun/ZipExporter.swift` | 落包规划、清单、进度、最终文件提交 |
| `Jicun/ZipWriter.swift` | ZIP32 / STORE、UTF-8 路径、CRC32、空目录 |
| `Jicun/Info.plist` | 显示名称、启动信息、相机用途说明 |
| `Jicun/PrivacyInfo.xcprivacy` | 无跟踪、无收集，UserDefaults 记忆偏好的用途 |
| `Jicun/Assets.xcassets/Contents.json` | 资源目录元数据 |
| `Jicun/Assets.xcassets/AccentColor.colorset/Contents.json` | 品牌深蓝的浅 / 深色强调色 |
| `Jicun/Assets.xcassets/AppIcon.appiconset/Contents.json` | 苹果应用图标配置 |
| `Jicun/Assets.xcassets/AppIcon.appiconset/AppIcon.png` | 复用现有 Logo 的不透明 1024px 图标 |
| `JicunTests/JicunTests.swift` | 规则、打包格式和删除安全回归源码 |
| `.gitignore` | 排除本机 Xcode 设置、签名材料和构建产物 |
| `README.md` | 本说明、文件清单与后续验收步骤 |
| `PRIVACY.md` | 当前苹果端源码的数据流与隐私说明 |
| `WINDOWS_RELEASE.md` | Windows 发起云端发布和官网邀请开放的操作步骤 |
| `scripts/check-release-config.py` | 不编译地检查发布输入、缺失凭证与格式 |
| `scripts/release-testflight.sh` | macOS 临时签名安装、归档、包验证与上传、凭证清理 |

对应仓库工作流：`../.github/workflows/ios-testflight.yml`，只支持手动触发，不因提交自动运行苹果构建。

## 后续验收（本次未执行）

规则测试源码已覆盖固定学年的 9 月 1 日 / 8 月 31 日、闰日、非法日期、跨学年过滤、缺图阻断、选填字段提醒、重名文件长度、备注排除、跨学年共图删除保护、提交失败保图、路径限制、损坏 JSON 保护和 ZIP 的 UTF-8 / CRC32 / 结束记录。

静态检查已确认：3 份 JSON 与 3 份 XML 可解析、55 个 Xcode 对象引用完整、共享 scheme 指向已声明目标、12 份 Swift 文件均纳入工程且有开头注释，图标为不含透明通道的 1024 × 1024 PNG。静态配置检查不能证明 Swift 源码可编译或功能可运行。

后续在 Mac / iPhone 上验收时，请至少检查：

1. 首次启动、后台返回、重启应用后记录和原图仍在；空状态及深色模式可读。
2. 相机允许 / 拒绝 / 取消；相册多选、iCloud 图片下载、取消、混合 HEIC / JPG / PNG，以及大尺寸图片。
3. 编辑过程中预览照片、增删照片、切换日期弹层、放弃修改；确认已有原图不受影响。
4. 边界日保存确认，历史学年筛选，搜索与多选，删除一条引用共享照片的记录后另一条仍可查看与导出。
5. 导出前阻断项 / 提醒项、打包时切换标签页、磁盘空间不足的错误提示；失败时不提供半成品 ZIP。
6. 将 ZIP 存入「文件」并拷到 Windows 解压：五个目录、中文名、重名去重、每张 JPG 的方向与大小、核对清单和照片对应关系。
7. 分享面板取消 / 成功返回后原始记录仍保留；卸载风险提示明确；大字号、横屏与 VoiceOver 的主要操作可达。

只有完成相应构建与真机验收后，才能把“源码已实现”更新为“可安装 / 已验证”；TestFlight 和 App Store 的交付状态应分别记录。
