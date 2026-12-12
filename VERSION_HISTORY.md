<!-- Android 1.6.0 更新说明供发布流程提取，交付结果按签名、下载和更新提示分别记录。 -->
# 版本记录卡

> 每次开始新的开发会话前，先阅读本文件。完成代码修改后，在提交前同步更新本文件。

## 当前版本

| 项目 | 内容 |
| --- | --- |
| 版本号 | `1.6.0` |
| 版本状态 | [Android 正式版已发布](https://github.com/l0x0hhh/zongce/releases/tag/v1.6.0)，官网与 App 内 GitHub 更新已验证 |
| 最近更新 | 2026-12-12 |
| Android 应用版本 | `versionName 1.6.0` / `versionCode 1000023` |
| iOS 开发状态 | `0.1.0` / build `1`，最低 iOS 17；已接入手动云端发布配置，开发者资格待开通，未签名分发 |
| Git 分支 | `main` |
| 远端 | `https://github.com/l0x0hhh/zongce.git` |
| 功能提交 | `2125470`，本地 148 项单元测试通过 |
| 线上交付状态 | GitHub 和 Pages 均为 `1.6.0`，Gitee 备用清单仍为 `1.5.0` |

## v1.6.0 更新（离线识别与本地备份）

- 拍照或从相册选图后，暨存会在手机上识别证书，尝试填入获奖名称、日期、五育分类等信息。保存前请核对证书原文。
- 识别时可以继续填写。点缩略图可换一页识别，点「撤销」可清除建议，手动修改的内容会保留。
- 在「导出 → 备份与恢复」保存所有学年的记录、原图和备注。恢复前可预览新增数量，重复记录会跳过。备份文件未加密，请妥善保管。
- 优化记录搜索、照片导入、学年筛选和导出检查，调整录入页、大字体显示和桌面组件刷新。
- 中文模型随安装包提供，首次使用也支持离线识别。升级请直接覆盖安装，保留手机上的已有材料。

## v1.6.0 发布验收（2026-12-12）

- 标签 `v1.6.0` 指向 `17c6c2c`。[CI](https://github.com/l0x0hhh/zongce/actions/runs/48933997660) 与 [Release](https://github.com/l0x0hhh/zongce/actions/runs/48933997607) 已通过。
- 正式包保留应用标识 `com.zongce.app`，版本码从 `1000022` 升至 `1000023`。已用 apksigner 验证正式包签名，证书 SHA-256 与 v1.5.7 一致。
- [官网部署](https://github.com/l0x0hhh/JICUN/actions/runs/48935341958) 已完成。GitHub 正式包和官网 APK 均为 47,223,296 字节，SHA-256 为 `4ca7e8e4920d189cc4c6db4c870c82cac57b12afa8ea20cf854a8c1757288388`。
- Android 14 模拟器里的 1.5.7 独立预览包通过 GitHub 检测到 1.6.0，显示本次更新说明，下载完成后停在安装确认前。未在用户手机上执行覆盖安装。
- Gitee 备用镜像三次上传均超时，公开 APK 返回 HTTP 404，清单发布步骤跳过。仅可达该镜像的用户可改用[官网](https://l0x0hhh.github.io/JICUN/)或 GitHub 下载正式包覆盖安装。

## iOS 0.1.0 开发记录（2026-10-16，未发布）

### Windows 云端发布与官网入口

- 用户确认 Windows 开发、GitHub macOS 签名打包、TestFlight 分发路线，并要求官网展示苹果版本；用户同时确认尚未开通 Apple Developer Program。
- 新增手动工作流 `ios-testflight.yml`，默认 `check_configuration` 只检查缺失配置。`upload_testflight` 才选择 Xcode 26+、核对证书 / 团队 / 显式 App ID / 描述文件有效期与类型、归档签名、验证包内版本并提交 App Store Connect。
- 私钥、P12 和描述文件来自仓库 Secrets，仅临时写入云端 runner，任务结束时清理；成功产物保留 7 天。没有在本机生成或保存真实签名材料。
- 新增 `ios/WINDOWS_RELEASE.md`，补齐从 Windows 生成加密私钥 / CSR / P12、设置 Variables / Secrets、上传后等待处理 / 外部测试审核及真实官网邀请配置的步骤。
- 官网仓库新增独立苹果配置、双平台卡片、TestFlight 官方链接限制、到期隐藏和中英隐私页；当前是“内测准备中”，不会把 iPhone 用户带到 APK。公开邀请审核并验证安装之后才启用苹果安装入口。
- 当前没有开发者资格、有效分发凭证或公开邀请，因此没有执行苹果签名上传或宣称 TestFlight 已交付。本地仍不运行应用编译和测试；官网上线所需构建由现有 Pages 部署工作流执行。

### 云端与官网交付结果

- App 源码与手动云端发布流程已推送，提交 `7ed0318`；工作流在 GitHub 处于 active 状态。
- 手动配置检查 run `38886814883` 已完成：`configuration` 成功、`release` 跳过。没有执行苹果编译、签名、IPA 导出或 TestFlight 上传。
- 官网提交 `fcec51d` 的 Pages run `38886443053` 已成功完成，部署过程中的网站构建与线上哈希检查通过。
- 匿名回读官网主页资源，确认包含苹果入口与 TestFlight 状态加载逻辑；线上 `downloads/ios.json` 为 `preparing`，公开 `ios-privacy.html` 可访问。
- 本轮发布 / 官网文件改动清单见 `ios/WINDOWS_RELEASE.md`；下一步由用户开通 Apple Developer Program，并在自己的 GitHub Secrets 中配置签名材料。当前没有可安装的 iPhone 内测版本。

### 原生源码

- 用户已同意新增独立 iPhone App；在现有仓库的 `ios/` 中创建 SwiftUI 原生工程，安卓运行代码、Gradle 配置和版本号保持原状。
- 编写存证、系统拍照 / 多选照片、记录编辑 / 筛选 / 搜索 / 多选删除、学年成果统计、导出体检、ZIP 生成与系统分享流程。
- 对齐每年 9 月 1 日滚动的学年口径、五育目录、长度不超过 40 字符的 JPG 文件名、3.5MB 图片上限和核对清单；边界日保存与导出需明确确认。
- 记录采用版本化 JSON 原子写入，照片按完整 SHA-256 保存；排除系统云备份。删除先提交记录，再依据提交后的引用清理原图；导出持有修改闸门。
- 新增无第三方依赖的 ZIP32 / STORE 写入器，含 UTF-8 路径、CRC32、空目录与容量限制；导出先写 `.part`，完整结束后才改成可分享的 ZIP。
- 新增应用信息、相机用途、隐私清单、复用现有 Logo 的不透明 1024px 苹果图标、共享 Xcode scheme，以及规则 / 导出 / 删除安全测试源码。
- 更新中文 README、代码结构说明，并新增 `ios/README.md` 和 `ios/PRIVACY.md`。完整新增文件见苹果端说明；保留会话开始前已有的中英文 README 内容。
- **验证边界**：按用户要求没有编译、运行模拟器、真机调试或执行测试；仅做源码和工程配置的静态检查。测试源码存在不代表测试已通过。
- 静态配置检查通过：3 份 JSON、3 份 XML、55 个 Xcode 对象、12 份 Swift 文件及 scheme 引用一致；应用图标为不透明 1024px PNG；文档差异无空白错误。
- **分发状态**：未配置签名团队 / 凭证，未生成 IPA、未上传 TestFlight、未提交 App Store。实际安装与相机 / HEIC / ZIP 分享兼容性待在苹果开发环境验收。
- 两端各自本地保存；没有自动同步、安卓历史记录迁移、完整备份恢复、iOS 桌面组件、分享后清学年或应用内更新。

## v1.5.7 更新（系统选择器组件预览）

- 快速录入 PNG 预览移除旧版标题和应用图标，按现有组件还原拍照、相册按钮的尺寸与布局。
- 我的成果补齐 PNG 预览与 `previewImage` 配置，兼容不渲染 `previewLayout` 的「原子组件」选择器；展示学年、示例成果与底部统计入口。
- 新增 `tools/gen_widget_previews.py`，从组件色板读取颜色并生成两张预览；使用固定示例内容，不访问用户数据。
- 只更新选择器预览，桌面组件的点击、学年切换与数据刷新逻辑保持原有行为。
- 验证状态：`:app:assembleDebug --no-daemon --offline` 通过；两张 PNG 的尺寸、透明圆角和资源引用检查通过，APK 内图片像素与源文件一致，编译后的成果配置同时包含 `previewImage` 和 `previewLayout`。
- 发布前将默认版本改为 `1.5.7`，重新构建并运行 `:app:testDebugUnitTest`，现有 102 项单元测试全部通过。
- 目标手机选择器的显示效果仍需用正式签名的新包覆盖安装后人工验收。

## v1.5.7 发布验收（2026-10-10）

- 修复提交 `26a1dbb` 与版本标签已原子推送；Release run `38032032121`、CI run `38032032239` 均完成，云端测试和签名构建通过。
- GitHub 正式 APK 与 Pages 下载文件均为 13,832,996 字节，SHA-256 为 `cbf5ed3316bb126b0ea509857e7eb3c7544262276abdf9cdf19d44062a2a108d`。
- 应用标识保留 `com.zongce.app`；正式版本码为 `1000022`，签名证书 SHA-256 为 `7a1eeb88f00c11464a659e632cd18222194a85e710b4436fd9e215805e855fdf`，与上一正式版一致。
- 从已发布 APK 回读两张 PNG，像素与修复源文件一致；成果组件编译配置包含 `previewImage` 和 `previewLayout`。
- Pages 线上清单版本、大小、SHA-256 与正式包一致，实际安装包完整下载后哈希一致。
- Gitee 附件步骤虽显示 success，但清单步骤 skipped；公开清单仍为 `1.5.0`，`v1.5.7` APK 地址返回 404，因此不能认定 Gitee 更新交付成功。本次可从 GitHub 或 Pages 下载覆盖安装。
- 目标手机的组件选择器显示效果仍待用户覆盖安装后验收；无需卸载应用。

## v1.5.6 更新（学年选择与点击刷新）

- 桌面成果组件点击学年即可展开列表，直接选中目标学年后收起；标明已选学年，多个组件分别保存选择。
- 移除点击后的额外延迟，修复状态改变后画面仍显示旧内容的问题；保存、编辑和删除成果后更新桌面内容。
- “查看全部”进入组件当前学年的成果页，兼容 App 冷启动和已经打开的页面；成果行继续打开对应记录。
- 标题与底部入口扩大为 48dp 点击区域，统计和查看全部合并，给小尺寸组件留出列表空间；修复系统选择器预览加载问题。
- 增加 Gitee 备用更新源支持，官网使用 GitHub Pages；正式包、备用源和官网下载分别校验交付结果。

## v1.5.6 发布验收

- 本地构建及 102 项现有单元测试通过；模拟器验证学年展开、收起、重复选择、实例隔离、冷/热启动跳转、保存刷新与历史学年删空回落。
- Gitee 发布脚本已通过 23 个离线场景及 Bash 语法检查；本次 CI 继续验证实际上传权限、匿名 APK SHA-256 和清单字段。
- 目标手机的点击速度、快速连点、旋转及精确最小尺寸仍待人工验收；不承诺桌面组件逐帧响应。
- 发布前匿名检查：GitHub Pages 为 `1.5.5`，Gitee 为 `1.5.0`。最终发布状态以 CI 分发结果及线上回读为准。

## v1.5.6 发布结果（2026-10-10）

- 正式发布 run `37961363797` 完成。APK 为 13,772,736 字节，SHA-256 为 `54c767396674f9182e4900caffae994efd1fb56ef8c7025edf13769e87cea47c`。
- `applicationId` 保持 `com.zongce.app`，版本码 `1000020` 高于前版；新旧 APK 签名证书 SHA-256 均为 `7a1eeb88f00c11464a659e632cd18222194a85e710b4436fd9e215805e855fdf`。
- 官网 Pages 部署 run `37961888248` 成功。线上清单为 `1.5.6`，实际 APK 哈希与正式包一致，下载类型为 `application/vnd.android.package-archive`。
- Gitee 附件步骤失败，清单保持 `1.5.0`。根因是缺失发行版返回 `HTTP 200` / JSON `null`，原脚本仅将 `404` 视为缺失，读取发行版 ID 时退出。
- 修复只将 `200/null` 和 `404` 视为缺失，鉴权失败或其他异常仍停止；新增手动复用已发布 APK 的补同步模式，校验 GitHub 资产哈希、大小和文件结构，不重新构建或覆盖正式附件。
- 发布脚本 28 项离线检查通过，包括缺失发行版回归、原包复用、损坏文件拦截和说明段落边界。
- 更新说明提取在找到对应版本后遇到下一个二级标题即停止，避免相同版本号的验收段进入用户更新文案。

## 交付事故与修复：线上更新端点停在旧版本（2026-10-08）

> 以下保留 10 月 8 日的 Netlify 方案记录。10 月 9 日的新方案已将 App 更新源改为独立的 APP_UPDATE_MANIFEST_URL；未恢复 Netlify 的旧用户也可经已验证的新包手动覆盖安装过渡，详见上节与迁移说明。

- **现象**：v1.5.5 于 2026-10-06 发布，Release 流水线 `37407521856` 全绿（GitHub Release ✅、落地页同步 ✅、Gitee 两步按设计 skipped）。五天后的 2026-10-08 实测线上：
  - `https://jicun.netlify.app/downloads/latest.json` 返回 **`1.5.2`**，且 `Content-Type: application/vnd.android.package-archive`；
  - `https://jicun.netlify.app/downloads/jicun.apk` 是 **13,753,292 字节 = v1.5.2 的包**（v1.5.5 是 13,753,088）；
  - 而落地页仓库 `main` 里 `latest.json` 已经是 `1.5.5`，每日兜底 workflow 也天天 success。
- **根因**：「仓库 → 站点」这一段**没有任何人校验**。流水线把"推成功了"当成"发布成功了"，兜底 workflow 也只兜了仓库那一半。后果有两个，都不是"慢一点"那么轻：
  - 产品页的下载按钮发的是**三个版本前**的包，新用户装到 1.5.2；
  - 国内镜像永远报 1.5.2 —— GitHub 可达时用户被带去 GitHub 慢链下载（镜像的加速价值归零），**GitHub 不可达时用户被判成"已是最新"、永久卡在旧版**。这正是双源设计当初要防的坑，被镜像过期重新引入了。
- **修复**（本批改动）：
  1. `release.yml` 新增 `Verify the live update endpoint`：回读线上清单版本与线上 APK 字节数，对不上整个 run 变红。**"发布成功"从此定义为"用户端能拿到"，而不是"我推了"。**
  2. `release.yml` 新增 `Trigger the site deploy`：配 `SITE_DEPLOY_HOOK` 后主动踢一次站点构建 —— 站点没接 Git 自动部署时的唯一抓手。**这个 Secret 刻意不叫 Netlify 什么**：换托管时不用改代码。
  3. 落地页 `sync-apk.yml` 的每日兜底补上同一套校验：线上不对就触发部署再回读，修不好就报错（兜底不能只兜一半）。
  4. `release.yml` 的 Release 说明改为从本文件 `## v<版本>` 段落抽取，不再写死（此前那段文案从 v1.5.2 起一字未改，1.5.5 的用户在更新弹窗里看到的还是 1.5.2 的说明）。
  5. `LIVE_MANIFEST_URL` / `LIVE_APK_URL` 在 workflow 里只定义一次，**编译进包的 `-PupdateManifestUrl` 与校验读的是同一个地址**。
- **根因已确认（2026-10-08，Netlify 后台）**：站点**确实连着** `l0x0hhh/JICUN` 自动部署 —— 推送到达后 Activity 里会新增一条 Production 部署记录，但随即被标成 **Skipped**；站点因此停在最后一次成功的部署（**Published on Oct 3** = v1.5.2）。Netlify 顶部横幅写明：账号运行在 operational credits 上，**生产部署与 Agent Runner 已暂停**，需升级团队或等下一个计费周期恢复。
  - 也就是说：**代码、仓库、站点连接都没问题，卡在 Netlify 的额度/计费**。额度恢复之前 `SITE_DEPLOY_HOOK` 同样无效（它触发的还是生产部署）。
  - 恢复后的动作：在 Netlify 的 Deploys 面板 **Retry deploy**（那条 Skipped 不会自动补跑），或配好 `SITE_DEPLOY_HOOK` 后手动跑一次落地页的 `Sync APK` workflow —— 它会发现线上端点过期并主动触发部署。
  - **⚠️ 换托管救不到已装机用户（上一版这条写错了，此处更正）**：`BuildConfig.UPDATE_MANIFEST_URL` 是**构建期编译进包**的，所以新地址**只对之后构建的包生效**；已装机的包（例如 v1.5.2 那批）只会查 **Netlify + GitHub**，永远不知道新址存在。而最需要镜像的恰恰是 GitHub 不通的那批人 —— 他们**只**认 Netlify。因此换托管的正确含义是「**下一版起不再依赖 Netlify**」，不是「马上摘掉 Netlify」；顺序必须是「先让 Netlify 恢复并成功部署一次 → 发一版把用户带上来 → 再切新托管」。
  - 候选托管、备案/403 限制、割接与回滚清单：见 [`docs/operations/update-mirror.md`](docs/operations/update-mirror.md)。

## v1.5.3 更新（组件独立学年与删除同步）

- 桌面“我的成果”组件使用独立学年偏好，App 成果页与组件切换互不覆盖。
- 组件内增加左右箭头，可直接切换学年；当前学年记录被删空后自动回落。
- 删除成果后继续主动刷新组件，并补充刷新日志，便于定位桌面启动器缓存问题。
- 两个桌面组件及选择器预览移除 logo 和“暨存”头部；成果组件学年改为居中大字号。
- 本地验证：`:app:testDebugUnitTest`、`:app:assembleDebug` 均通过。

## v1.5.4 更新（组件交互优化）

- 学年箭头改为只刷新当前组件实例，避免连续点击时刷新所有实例造成卡顿。
- 学年切换动作增加串行保护，连续点击按顺序生效。
- 点击“我的成果”中的任意成果，直接进入对应成果的编辑页面。
- 本地验证：`:app:testDebugUnitTest`、`:app:assembleDebug` 均通过。

## v1.5.5 更新（组件状态缓存）

- 年份切换改为读取组件缓存，不再在每次点击时查询 Room。
- 使用每个组件实例的 Preferences 状态保存当前学年，并以原子更新处理连续点击。
- 成果保存、编辑、删除后重建组件缓存，继续保持数据实时同步。
- 本地验证：`:app:testDebugUnitTest`、`:app:assembleDebug` 均通过。

## 本版本更新（v1.4.0）

> 对应 PRD：`docs/prd/prd-删除与组件精简-v1.4.0-2026-09-23.md`；实现方案与任务分解：`docs/design/system_design.md`。

### 一、删除能力：多选删除 + 导出后清学年

- **删除管线收口到 `data/RecordDeletion.kt`（纯 Kotlin、零 Android 依赖）**，单条 / 多选 / 整个学年三条路径都只经过它。顺序铁律写死在它内部：**① 先删库（一个 Room 事务，先 `award_photos` 后 `award_records`，反序撞外键 CASCADE+ABORT）→ ② 事务提交成功后按"删除后的库态"重新查 `photoReferenceCount` → ③ 只有计数 == 0 才删文件**。
  - 旧实现是**「先删文件、后删库」**：DB 一旦失败就变成"记录还在、照片没了"——**永久缺图且不可逆**。反转后最坏结果只是残留几个孤儿文件（无害）。失败方向必须是"残留孤儿"，绝不能是"丢照片"。
  - 引用计数必须用删除后的库态：A（2025-2026）与 B（2024-2025）共用同一张 `ab12.jpg` 时，删掉 A 所属范围后计数为 1，**用删除前的快照或"先删 photo 行再统计"都会误删 B 的照片**。
  - 抽成纯类是被测出来的：本项目 JVM 单测是纯 JUnit4、没有 Robolectric，`AndroidViewModel` / Room 在 JVM 上跑不起来——只有把铁律抽成可注入端口的纯类，这条不可逆风险才能真正被单测覆盖。
- **`AwardDao` 新增 `@Transaction deleteRecordsAndPhotos()`**（`deletePhotosOfRecords` + `deleteRecordsByIds`，`chunked(500)` 规避 SQLite 999 变量上限）。KSP 产物已确认整个 chunked 循环被包进**同一个** `withTransaction`，不是每块一个事务。
- **成果页多选删除**：标题行「选择」进入选择态，行首出 `Checkbox`、收起 `ChevronRight`，底部 `Box` 覆盖层放操作条（全选 / 删除 N）。选择态与选择集**都在 ViewModel**（`RecordWithPhotos` 不可序列化，进 `SavedStateHandle` 还要转换）；返回键 `BackHandler` 优先退出选择态；切学年清空选择集。确认弹窗必须报出「N 条记录 + M 张照片」。
- **导出后删除闭环**：点「分享材料包」→ `markShared(year)` 只记内存 → `ActivityResultLauncher` 起 chooser → 回到 App 弹「删除这一学年？」。launcher 回调与 `ON_RESUME` 兜底**共用同一个幂等消费函数**（部分 ROM 的 chooser 不回填 ActivityResult，只用 launcher 就永远不弹）。`pendingDeleteYear` / `shareLaunched` / `promptConsumed` **只存内存**，进程被杀则冷启动不弹不删。
- **学年判定保持两份、各管一件事**：严格口径（展示 / 删除）= `AcademicYear.inYear()`；导出口径（打包 / 体检）= `ExportCheck.targetItems()`。删除口径**更严一格**：日期空 / 非法的记录导出会收进来（交给体检阻断），删除绝不收——删除不可逆，只认明确归属。
- **编辑记录时移除照片的路径修过一次顺序竞态**（QA 二轮独立验证挖出的真缺陷，未发布即自纠）：初版把「按 photoId 反查 fileName」留在了 `dao.deletePhotos()` 之后，而它读的是 `items.value`（`stateIn` 缓存）—— Room 的失效通知一到名字就取不到，被移除的照片**永远不从磁盘删、孤儿文件永久泄漏**，而且是靠竞态侥幸工作。修法是新增 `AwardDao.photoFileName()` 直接问库、删掉读缓存的 `currentPhotoName()`。边界一句话：**fileName 属于「DELETE 之前的事实」，`photoReferenceCount` 属于「DELETE 之后的状态」**，两侧不能混。
- 验证：`:app:testDebugUnitTest --rerun` **97 个用例全绿**（`failures=0 errors=0 skipped=0`）。新增 `RecordDeletionTest` 8 条（含"跨学年共用照片的文件不能被删"、DB 失败时文件与计数查询一次都不触发、顺序铁律 rows→count→files）、`AcademicYearYearScopeTest` 6 条，QA 补 `YearDeletePromptGateTest` 15 条 / `RecordDeletionYearScopeTest` 5 条 / `AchievementYearStoreContractTest` 3 条。**删除与跨进程/生命周期行为本地单测覆盖不到，必须真机验证**：① 跨学年共用照片时只删记录不删文件；② 连点 3 次「删除」只放行 1 次；③ 真分享 / 取消分享 / 按 Home 再回三种方式各弹一次且仅一次；④ 分享面板里划掉 App 冷启动不弹不删；⑤ 点「保留」后再分享一次不再追问；⑥ 删除后 `cacheDir/exports/*.zip` 仍在；⑦ **编辑已有记录 → 删掉其中一张照片 → 保存 → `adb shell run-as com.zongce.app ls files/photos` 确认该文件已消失**（BUG-1 的修复路径，必须重跑）。

### 二、桌面组件精简：移除「成果概览」

- **「成果概览」组件（RemoteViews 版）整体移除**：`widget/AchievementListWidget.kt`、`res/xml/jicun_achievement_widget_info.xml`、`res/layout/widget_achievement_list.xml`、`res/layout/widget_preview_achievement.xml`、`res/drawable/widget_achievement_bg.xml`、`res/drawable-nodpi/widget_preview_achievement_img.png`、Manifest 的 receiver 与两条 string，**共 7 项删除**。配套的 `refreshWidget()` 及其两处调用一并摘掉。
- **共用资源一律保留**：`widget_logo.png`、`widget_preview_bg.xml`、`widget_preview_tile_*`、快速录入组件全套（`JicunWidget.kt` / `JicunWidgetReceiver.kt` / `jicun_widget_info.xml` / `widget_preview_entry.*`）——删了会连带弄坏仍在用的快速录入组件。`tmp/gen_widget_previews.py` 的 achievement 分支同步清掉。
- **学年偏好下沉为 `data/AchievementYearStore.kt`**：组件没了，但"成果页记住上次选的学年"要留下。SharedPreferences 名 `jicun_achievement_widget` 与键 `selected_year` **一字未改**（老用户升级不丢学年），`commit()` 同步落盘保留；`shift()`（组件箭头专用）随组件废弃不迁移。**学年写入仍走单消费者 Channel 串行队列**（v1.3.6 修过的并发坑：连点 chip 时 `Dispatchers.IO` 是多线程池，裸 launch 会让"最后点的学年"不一定最后落盘）。
- **`WidgetActions.OPEN_ACHIEVEMENT` 已无发送方**，但按 PRD §7.3 保留常量与 `MainActivity` 路由（改它要动 `isWidgetAction` 协议，收益不抵风险），已在 `CODE_STRUCTURE.md` 注明。ADR-0002 标为 Deprecated（历史正文保留）。

### 三、已知待办（本期刻意不处理）

| # | 事项 | 为什么不本期做 |
| --- | --- | --- |
| 1 | `AcademicYear.targetLabel(dateText: String = today())` 带了由当前日期推导的默认值，与 `AGENTS.md` 的禁令冲突；`AchievementYearStore.current()` 的回落依赖它 | 改它要动 `yearsOf()`「当前学年永远在列」的兜底语义，牵扯成果页 / 导出页 / 组件三处；与 v1.4.0 无关，单独开一轮 |
| 2 | `LocalLifecycleOwner`（`androidx.compose.ui.platform`）已 deprecated，替代实现在 `lifecycle-runtime-compose` | 引它等于新增依赖，而 `docs/design/system_design.md` §6 明确「不新增任何第三方依赖」；目前只是编译告警，行为正常 |
| 3 | 删除链路与组件移除的真机验证 | 本机无签名口令，构建不了可安装验证包；发布后按上文「必须真机验证」六条清单回归 |

## v1.5.2 更新（Netlify 更新镜像）

- App 正式包将更新清单固定指向 Netlify 产品页，国内网络不再依赖 Gitee Release 附件。
- 产品页同步 APK 时同时生成 `latest.json`，更新版本、说明和下载地址保持一致。
- Gitee 附件上传步骤停用，避免镜像上传失败导致正式发布链路失败。

## v1.5.1 更新（组件刷新与更新说明）

- 修复新增、编辑、删除成果后“我的成果”桌面组件不主动刷新的问题。
- 修复切换成果页学年后组件仍显示旧学年的问题。
- 更新弹窗完整展示 Release 更新说明，长内容可滚动，无说明时提供兜底文案。
- 为“我的成果”组件增加系统选择器预览布局，添加组件时显示真实样式而非应用 logo。
- 本地验证：`testDebugUnitTest` 和 `assembleDebug` 均通过。

## v1.5.0 更新（成果桌面小组件）

- 新增成果桌面小组件：按学年展示成果数量、五育覆盖统计和成果摘要，点击可进入成果页面。
- 新增组件 Receiver、Loader、Glance UI、布局规格和配色资源，并在 Manifest 注册。
- 将主界面状态拆分为 `RecordViewModel`、`ExportViewModel`、`UpdateViewModel`。
- 本地验证：`testDebugUnitTest` 89 个测试全部通过；`assembleDebug` 构建成功。

## v1.3.6 更新（历史）

### 成果小组件：修「在 App 内选完学年，回桌面组件不刷新」

- **根因不是刷新时机 / 生命周期，是状态源分裂**。
  - `AchievementScreen` 的 `selectedYear` 是 `remember { mutableStateOf(...) }` 的 Compose 本地状态，点 chip 只改内存；
  - 组件读的是 `WidgetYearStore`（SharedPreferences）；
  - 全仓 grep 证实 `WidgetYearStore` **只有组件自己读写**（渲染时 `current()` 读、桌面箭头 `shift()` 写），**App 内代码零写入点**。
  - 于是「在桌面点箭头」一直正常，而「在 App 内选学年」这条路径从来没接上 —— 渲染层做得再正确，读到的仍是旧学年。
- **为什么 v1.3.3 / v1.3.4 / v1.3.5 三轮修复全部无效**（可复用的判断规则）：v1.3.3 修 `apply()→commit()`（写盘时序）、v1.3.4 修 `setRemoteAdapter` Intent 唯一化（RemoteViews 缓存）、v1.3.5 整包返工渲染方案 —— **三次都在渲染层打转，断点在状态层**。一个 bug 跨多版、换了实现依旧存在时，几乎可以断定它不在被反复改动的那一层，应先查「数据来源 / 状态归属 / 谁读谁写」。
- **修复四处（缺一不可）**：
  1. `widget/WidgetYearStore.kt` 新增 `set(context, year)`：与 `shift()` 一样用 **`commit()` 同步落盘** —— 调用方写完立刻要推送组件重渲染，必须当场读到刚写的值，`apply()` 的异步写盘做不到。
  2. `ui/AchievementScreen.kt` chip `onClick` 调 `vm.syncWidgetYear(year)`：写盘 + 主动推送所有成果组件重渲染。放在点击回调里、不在重组路径上，一次点击只触发一次。
  3. `ui/AppViewModel.kt` 新增 `initialWidgetYear()`：成果页初值以组件存储为准（打开就选中桌面组件正在显示的学年），且**自己查一次库**算学年列表再回落 —— 不能复用 UI 的 `items`，Room `StateFlow` 首帧是空列表、`yearsOf()` 又永远包含当前学年，会把存储里的学年误判成「已不存在」而错误回落。`selectedYear` 改 `String?`（null = 初值未读回），`LaunchedEffect(Unit)` 仅在为 null 时应用初值（防用户先点 chip 被覆盖），`LaunchedEffect(years)` 的回落改为 null 时直接 return。
  4. **串行化写入队列**（QA 二轮独立验证挖出的并发缺口）：`syncWidgetYear` 原为「每次点击起一个 `Dispatchers.IO` 协程」，而 `Dispatchers.IO` 是多线程池 —— **连点两个 chip 时两次「写盘 + 推送」执行顺序无保证**，坏交错下最终落盘的是先点的学年，表现为「明明选的是最后点的，组件却停在之前那个」（低概率、高混淆）。改为**单消费者 `Channel(UNLIMITED)` + 一个常驻 IO 协程**：严格按入队顺序（= 点击顺序）执行，最后一次点击最后生效；容量 UNLIMITED 防连点溢出丢事件；挂在 `viewModelScope` 下随 ViewModel 销毁自动取消。未用 `Dispatchers.IO.limitedParallelism(1)`（项目 coroutines 缓存最高 1.7.3，该 API 当时仍是实验性，会留下多余 `@OptIn` 警告）。
- 验证：`:app:testDebugUnitTest --rerun` **60 个用例全绿**（`failures=0 errors=0`），但本修复属**跨进程状态同步，本地单测覆盖不到，必须真机验证**。真机清单：① 首屏默认选中 = 组件当前学年；② App 内点 chip 回桌面组件**立刻**变；③ 桌面箭头切学年后重开 App 读回一致；④ 快速连点两 chip 终态 = 最后点的；⑤ 删光所选学年记录后两边回落一致；⑥ 保存/删除记录后组件刷新且学年不跳；⑦ 回归导出与启动自动检查更新。
- 诊断与修复报告：`成果组件学年同步-诊断与修复.md`（仓库根 `Jicun/`，与方案文档平铺）。

## v1.3.5 更新（历史）

### 一、启动时静默自动检查更新

- 背景：更新检查的主体（双源检查、更新弹窗、下载安装、权限、FileProvider、`UpdateCheckerTest`）早已就位，**唯一缺口是启动时没有自动触发** —— 此前必须用户自己点录入页右上角的「检查更新」。本版补上这一环。
- **新增 `update/UpdateThrottle.kt`**：节流纯函数 `shouldAutoCheck(lastCheckedDate, today)` + SharedPreferences 读写（`update_prefs` / `last_auto_update_check_date`，存 `yyyy-MM-dd`）。**只记「成功完成」的日期，失败不记** —— 否则今天断网失败一次，用户一整天都不会再自动检查；只记成功才能让失败在下次启动自然重试。抽成不依赖 Android 的纯函数是为了能被 JVM 单测直接覆盖。
- **`ui/AppViewModel.kt` 新增 `autoCheckForUpdate()`**，三条语义：
  1. **静默**：不置 `Checking`（否则启动瞬间会弹出一个转圈的「正在检查更新」弹窗）；无新版、检查失败、断网、更新源未配置一律保持 `Idle`、只打一条 `Log.i`；仅确实有新版本时才置 `Available`，复用已有 `UpdateDialog` 弹出。
  2. **每天最多一次**：今天已自动查过就直接跳过、不发网络请求。理由是 GitHub 未认证接口限流 60 次/小时/IP，App 面向全校学生，高峰冷启动容易被整段打满。
  3. **并发保护**：正在检查/下载时直接跳过，不打断用户操作。
  - 同时抽出 `private suspend fun runUpdateCheck()` 让手动与自动两条路径共用，避免逻辑各自漂移。
- **`MainActivity.kt`** 在 `App()` 内、`Scaffold` 之前加 `LaunchedEffect(Unit) { vm.autoCheckForUpdate() }`。**手动入口「检查更新」行为一字未改**：照常显示 `Checking`、照常提示「已经是最新版本」、失败照常报错，且**不受每天一次限制**；手动成功后也刷新日期，避免用户刚手动查完、紧接着重开 App 又自动查一遍。
- **竞态修复（QA 独立验证挖出的真缺陷）**：静默检查还在飞的时候用户手动点「检查更新」——手动守卫只看状态（此刻是 `Idle`）所以放行、置 `Checking`、发起第二条请求，两条协程并发写同一状态。后果是用户点了「稍后」把弹窗关掉之后，**晚到的静默结果又把弹窗弹回来**，现象像"关不掉"；或静默的 `Available` 覆盖掉手动检查正在显示的结果，用户看到自相矛盾的两次结论。
  - 修法：新增 `manualCheckEpoch`，**手动检查开始时自增**；静默检查开始时记下快照，完成时若 epoch 已变则**整个静默结果作废**（连「今天已查」的日期也不记）。另加一道 `is Idle` 双保险。
  - 为什么作废时也不记日期（看起来反直觉）：被作废必然意味着用户手动查过 —— 手动**成功**时手动路径自己已经记过日期（不会白查）；手动**失败**时才不记，而那正是「下次启动应当重查」的情形（那个已发现新版的静默结果被丢弃了，必须补一次）。所以这个取舍零回归。
  - **关键认知：只判断「当前是否空闲」挡不住这个缺陷** —— 用户点「稍后」关掉弹窗后状态正好回到 `Idle`，晚到的静默结果照样判定通过、弹窗复活。**必须靠序号（epoch）**，`is Idle` 只是防御性补充。
- 验证：`:app:testDebugUnitTest --rerun` **60 个用例全绿**（`failures=0 errors=0`），含新增 `UpdateThrottleTest` 8 条与 `UpdateThrottleBoundaryTest` 9 条边界用例。QA 两轮独立验证结论：`silentCheckRunning` 三条路径（正常/异常/取消）均复位、无用户可见泄漏；`runCatching` 会连带吞掉 `CancellationException`，但当前无用户可见后果（归类代码债，刻意不改为避免手动路径停在 `Checking`）；跨 00:00 完成才多查一次（窗口 <23 秒）与长期离线每次启动重试均判可接受。
- **更新源线上实测（2026-09-23）**：Gitee 镜像 `latest.json` **1.2s**、GitHub Release API **7.1s**（贴近代码里 `CONNECT_TIMEOUT_MS = 8_000`，属危险边缘）。扫描线上 v1.3.4 APK 的三个 dex，确认镜像地址与 GitHub 地址**都已编译进包**，国内用户走镜像快链路。

### 二、成果概览小组件改用固定摘要填充

- **改为由 Provider 一次性填充固定三行摘要（`MAX_SUMMARY_ROWS = 3`），不再依赖 `RemoteViewsService`**，以规避不同桌面（尤其 ColorOS）对集合视图的兼容差异。这是对 v1.3.4「可滑动列表」路线的回退 —— 取舍是**兼容性优先于滚动**。
- 具体改动：**删除** `widget/AchievementListService.kt` 与 `res/layout/widget_achievement_item.xml`；`widget_achievement_list.xml` 重写为「头部品牌行 + 学年 `‹ ›` 箭头 + 三行固定摘要 + 空态」；`AndroidManifest.xml` 移除 `BIND_REMOTEVIEWS_SERVICE` 的 service 注册、receiver 的 `exported` 改为 `true`；`widget_preview_achievement.xml` 与 `res/xml/jicun_achievement_widget_info.xml` 同步更新。
- 学年切换仍走「箭头广播回 Provider 就地重渲染」，不出桌面；`WidgetYearStore` 的 `commit()` 同步写盘保持不变。
- 验证：编译通过（包含在本次 60 用例测试的编译链路内）；**真机上的渲染、拉伸与切学年行为待装包确认**。

## v1.3.4 更新（历史）

- **成果概览小组件从 Glance 迁移到传统 RemoteViews：主体改为可滑动的成果列表**（本次改动的直接动机是用户三个诉求：① 组件内切学年不要再"跳进 App"；② 修复"选完学年组件不刷新"；③ 想把成果拉下来、显示不全就滑动。其中 ③ 是硬约束——**Glance 不支持滚动列表**，要把 ListView 映射进桌面小组件只有传统 RemoteViews 的集合视图一条路，故成果组件整体迁移；快速录入组件 `JicunWidget` 是纯入口无列表，留在 Glance 不动，仓库内自此两套小组件技术并存）。
  - **新增 `widget/AchievementListWidget.kt`**（`AppWidgetProvider`）：头部 `‹ 学年 ›` 箭头点击发广播回自身（`FLAG_IMMUTABLE`，targetSdk 35 强制），`WidgetYearStore.shift` 落盘后就地重渲染——全程不出桌面，`YearPickerActivity` 透明壳时代结束；到头方向的箭头置灰提示（仍可点、原地不动）。`setRemoteAdapter` 的 Intent 带 `System.nanoTime()` 唯一 Uri——**Intent 相等时系统复用旧 Adapter，`onDataSetChanged` 不跑、列表不刷新，这是 RemoteViews 经典坑**；三参重载（`appWidgetId` 版）API 31+ 才有，低版本走旧签名。列表挂 `setEmptyView` 空态、`setPendingIntentTemplate` + 条目 fill-in Intent 点开成果 tab。提供 `pushUpdate()` 供 `AppViewModel.refreshWidget()` 调用（切 `Dispatchers.IO`，内部查库）。
  - **新增 `widget/AchievementListService.kt`**（`RemoteViewsService`）：`onDataSetChanged` 查全量记录 → `AcademicYear.yearsOf` 算学年 → 按 `WidgetYearStore` 选中学年过滤、获奖日期倒序；条目为五育色点 + 名称 + "五育 · 日期" 副信息。**小组件由桌面（launcher）进程渲染，拿不到 Compose 主题，五育色值只能显式写死**（与 Theme.kt 浅色版一致）。`onDataSetChanged`/`getViewAt` 在主线程回调里 `runBlocking` 查库：个人记录几十条以内（<10ms），不值得异步桥。Manifest 注册 `BIND_REMOTEVIEWS_SERVICE` 签名权限——只有系统能绑定，第三方 App 拉不到用户数据。
  - **新增 `widget/WidgetYearStore.kt`**：从旧 Glance 版的 `internal object AchievementYearStore` 迁为顶层 public（Provider 与 Service 两个使用方）。**关键修复：写盘 `apply()`（异步）→ `commit()`（同步）**——旧版选完学年立刻刷新组件时，另一处可能还读到磁盘旧值，这正是"选完学年组件没变化"的根因；SharedPreferences 名与 key 原样保留，老用户已选学年不丢。存的学年因删记录而不存在时回落当前学年，避免永远停在空学年。
  - **删除 3 个文件**：`JicunAchievementWidget.kt`（Glance 版）、`JicunAchievementWidgetReceiver.kt`、`YearPickerActivity.kt`。Manifest 的 receiver 换成 `AchievementListWidget`。
  - 布局三件套：`widget_achievement_list.xml`（头部品牌行 + ListView + 空态）、`widget_achievement_item.xml`（色点 + 名称 + 副信息）、`drawable/widget_achievement_bg.xml`（白色圆角卡）。`jicun_achievement_widget_info.xml` 的 `initialLayout` 直接指向真实列表布局；`previewLayout`（API 31+ 启动器）与 `previewImage` 位图（ColorOS「原子组件」选择器只认位图，见 v1.3.3）同步改为列表版示意（由 `tmp/gen_widget_previews.py` 重新生成）。
  - 列表数据变化仍走 `updatePeriodMillis=0` + App 保存/删除记录后主动推送，不轮询。验证：`testDebugUnitTest --rerun` 43 用例全绿 + `assembleDebug` 通过；RemoteViews 组件无独立可单测逻辑，真机行为（滑动、切学年、拉伸）待装包确认。

## v1.3.3 更新（历史）

> v1.3.0–v1.3.2（设计系统重构、「成果」板块、小组件箭头切换与 previewLayout）由并行会话交付，详见 git log `e7ec6ba..3d82a23`。

- **成果概览小组件四项修复**（`554fde9`）：
  - 布局重排：头部置顶 + 纵向 `defaultWeight()` 弹性空隙均匀分布，组件拉大后内容不再堆在左上角。defaultWeight 只用于 Column 纵向（v1.2.1 的 Row 权重坑不复发）。
  - 学年成为视觉焦点：11sp 灰字 → 22sp 加粗主色，右侧加 "▾" 提示可点；条成果数字 26sp → 18sp 让位。
  - 交互改造：删除左右箭头切换（`SwitchYearAction` / `YearArrow` / `DIRECTION` / `shift` 全部移除），改为点击学年弹透明壳 `YearPickerActivity` 单选对话框——选完写回存储、`updateAll()` 刷新组件即关闭，不进 App；学年不足 2 个时提示「无需切换」。Manifest 注册 `exported=false` + `excludeFromRecents` + `Theme.Translucent.NoTitleBar`。
  - 预览修复根因：**ColorOS「原子组件」选择器不渲染 `previewLayout`，直接回落成应用图标**。补两张 540×330 `previewImage` 位图（`drawable-nodpi/`）兜底，previewLayout 同步新设计共存；位图由 `tmp/gen_widget_previews.py`（Pillow + msyh.ttc）生成——微软雅黑缺 U+25BE 字形，"▾" 需画多边形而非字符。
- **架构评审 P1 修复**（`84dd7c7`，评审结论见 `docs/` 与 2026-09-22 会话记录）：
  - `allowBackup=false`：证书照片属个人隐私材料，不再参与系统云备份（推翻 v1.2.1 时「local-first 唯一兜底」的旧决策）。
  - `AwardDao.insertRecord` 弃用 `REPLACE`：REPLACE 是先删后插，主键撞上会经 `ON DELETE CASCADE` 静默清空该记录全部照片；回归默认 ABORT。
  - Room 导出 schema 基线到 `app/schemas/`（`exportSchema=true` + ksp arg），为将来写迁移做准备（此前 version=1 无基线，首改字段即启动崩溃）。
  - `checkBeforeExport` 移入协程、磁盘 stat 切 IO 线程（此前主线程逐张 stat 卡帧，是全仓唯一真实主线程磁盘 IO）。
  - `ExportState.Confirm` 直接携带导出范围，删除裸字段 `pendingExport`；Entry/List/Export 三屏不再自建 `PhotoStore`（统一走 `vm.photoFile`）；导出学年列表与范围计数与打包同源（`AcademicYear.yearsOf` / `ExportCheck.targetItems`）。
  - `file_paths.xml` 移除无引用的 photos files-path，收窄 FileProvider 共享面。

## v1.2.1 更新（历史）

- **修掉桌面小组件只显示「拍照」、看不到「相册」**：`JicunWidget.EntryTile` 内部把调用方传进来的 `defaultWeight()`（= `layout_weight = 1`）又叠了一个 `fillMaxSize()`，而后者会把宽度设成 `MATCH_PARENT`；同一个子项上"权重"和"宽度撑满"打架，LinearLayout 会让第一个子项独占整行、第二个被挤成 0 宽 —— 桌面上就只剩「拍照」一个。改为 `fillMaxHeight()`（宽度交给 weight 分配，这里只管高度）。**这是 Glance/RemoteViews 下的经典陷阱：权重必须与"高度撑满"配对，不能与"宽度撑满"配对。**（两个入口的接线本身没问题，`MainActivity` → `CaptureScreen` 的 `CAPTURE` / `PICK_PHOTOS` 分派一直是通的。）

- **实现桌面小组件本体**（此前只有入口协议，见「已知未完成」）：新增 `widget/JicunWidget.kt`（Glance 界面）+ `widget/JicunWidgetReceiver.kt` + `res/xml/jicun_widget_info.xml`，在 `AndroidManifest.xml` 注册 `exported="false"` 的 receiver。组件是一张 3×2 的白色卡片：标题行（logo + 「暨存」）点开正常启动 App，「拍照」直接进系统相机、「相册」直接进图片选择器。点击只发带 action 的显式 Intent（`WIDGET_CAPTURE` / `WIDGET_PICK_PHOTOS`），拍照与相册逻辑仍由 `MainActivity` + `CaptureScreen` 处理，组件不碰数据库、不保存照片——与 ADR-0001 的约定一致。
  - 两处必须注意的实现细节：**入口 Intent 必须带 `FLAG_ACTIVITY_NEW_TASK`**（否则从桌面点开会另起一个 App 实例，而不是走 `singleTop` 的 `onNewIntent`）；**两个 action 必须是不同的字符串**（`PendingIntent` 的相等性只看 action/组件/requestCode，不看 extras，action 相同会互相覆盖，两个按钮就都变成同一个入口）。
  - 组件里**不要直接引用 `drawable/logo.png`**（1254×1254 / 1.1MB）：桌面渲染由 launcher 进程解码，会白吃几 MB 内存。新增 `drawable-xxhdpi/widget_logo.png`（72px / 7.5KB）专供组件标题行。两枚按钮图标是自带填色的矢量图（`ic_widget_camera.xml` 白、`ic_widget_gallery.xml` 主色）。
  - **release 包里 `res/xml/jicun_widget_info.xml` 会被改名**：`optimizeReleaseResources` 把资源路径缩短成 `res/4R.xml`（debug 包仍是原名）。manifest 的 meta-data 用的是资源 id `0x7f0f0001`，不受影响；但去 release 包里找这个文件名会扑空——用 `aapt2 dump resources | grep jicun_widget_info` 按 id 反查。
  - 新增依赖 `androidx.glance:glance-appwidget:1.1.0`。**体积代价实测约 +1.5MB**：未混淆的 release 包 11.41MB → 12.87MB（+1.46MB / +13%，对比线上 `jicun-1.1.0.apk`）；debug 包同向 +1.7MB 左右（约 19.1MB → 20.78MB，旧值为按同一压缩率推算）。两种构建的结论一致，代价可接受，故沿用 Glance 而不是手写 RemoteViews。
  - ⚠️ **别拿 CI artifact 的 `size_in_bytes` 当 APK 体积**：artifact 是 zip，本地实测整包压缩率约 15%（20.78MB 的 APK → 17.63MB 的 zip，与 CI 的 17.65MB 吻合）。本次就踩了：用「本地 APK 20.78MB」对比「旧 artifact 16.19MB」，得出「debug 涨了 5.6MB」的错误结论，差点据此放弃 Glance。**比体积必须同口径**（APK 对 APK，或 zip 对 zip）。
  - 验证方式：`:app:testDebugUnitTest --rerun` **24 个用例全绿**（6+3+3+12）；`assembleDebug` / `assembleRelease` 均 `BUILD SUCCESSFUL`；用 `aapt2 dump xmltree` 反查 APK，确认 `JicunWidgetReceiver`（`exported=false` + `APPWIDGET_UPDATE` + `android.appwidget.provider` meta-data）与 `res/xml/jicun_widget_info.xml`（180×110dp、3×2 格、`updatePeriodMillis=0`）都正确进包。推送后 **CI #10 / #11 均 success**（`Run unit tests` + `Assemble debug APK` + 上传产物）。**仍未做的是真机/模拟器上把组件真正拖到桌面看渲染效果**。

- 新增 MIT 许可证（`LICENSE`，Copyright (c) 2026 l0x0hhh），README 的 License 章节同步改为 MIT；落地页底栏的「许可证」入口指向该文件。
- 重写 `README.md` 与 `README.en.md`：按代码事实校正表述，补齐导出包结构、文件名约束、权限清单、更新流程、CI/Release 流水线、项目结构和已知未完成项。
  - 校正项：应用显示名为「暨存」，仓库/包名为 `zongce`（`com.zongce.app`）；学年校验只在日期格式错误时阻塞，合法的跨学年记录在导出时过滤并提示；隐私表述改为如实说明系统云备份（`allowBackup="true"`）可能带走数据库与照片副本。
  - 新增章节：导出的材料包长什么样、已知未完成（桌面组件未实现、无真机验证、未开 R8）。
- 增加 GitHub Actions CI、标签发布和签名 Release 工作流。
- 增加国内镜像更新清单优先、GitHub Release 回退的更新源逻辑。
- 明确「仓库完整路径必须全 ASCII」的硬性要求（`AGENTS.md` 与中英文 README 同步说明）：路径含中文时 Gradle worker 进程无法启动（`ClassNotFoundException: GradleWorkerMain`），`assembleDebug` 可能照过但 `testDebugUnitTest` 必挂；修法是搬移或改名仓库，而不是改 `GRADLE_USER_HOME`。仓库已迁至纯 ASCII 路径 `E:\AIstudy\project\Jicun`。
- `.gitignore` 增加 `.gradle-user/`（工作区自带的预热 Gradle 缓存）、`worker-info.log` 与 `hs_err_pid*.log`（Gradle/JVM 崩溃诊断，机器相关，不入库）。
- 修正 `ExportCheckTest.missingPhotoFileBlocksExport` 的时间依赖：原本依赖 `ExportCheck.run` 的默认目标学年（随系统日期滚动），导致该用例长期为红；改为显式传入与获奖日期一致的 `targetYear`。
- 把导出体检的「提醒项」接进用户流程：无阻断项但存在提醒项时先显示确认页（边界日「请对照证书确认」、选填字段「待补充」、跨学年过滤条数），点「继续导出」才打包。此前这三条提醒会被整体丢弃 —— 无阻断项时状态直接置 `Idle` 并开始导出，而 `ExportState.Done` 不携带 issues，界面永远收不到。
- 学年判定收敛为 `ExportCheck.targetItems()` / `excludedCount()` 一份实现，界面与导出共用。这同时修掉「另有 N 条记录属于其他评价学年」因调用方先过滤一遍而永远算成 0、从不显示的问题。
- `ExportCheck.run()`、`ZipExporter.export()`、`AppViewModel.checkBeforeExport()` 的 `targetYear` 改为必填参数，根除「默认值随系统日期静默滑动」这一类缺陷；`AGENTS.md` 补入对应规范（档位参数不得有默认值、学年过滤只保留一份实现、测试必须显式钉住学年）。
- 导出流程中锁定学年下拉（仅 `Idle` / `Blocked` 状态可改），避免确认之后改档位导致显示范围与实际打包范围不一致。
- `ExportCheckTest` 新增 2 个用例（总数 12）：选填字段只提醒不阻塞、跨学年记录只提示且过滤计数正确。
- 修掉 release 流水线的**签名路径缺陷**：`app/build.gradle.kts` 读 `signingStoreFile` 用的是模块级 `file()`，**相对路径按 `app/` 模块目录解析**，而 `.github/workflows/release.yml` 是把解出来的 keystore 放在**仓库根**的 → CI 必然报 `.../app/release.keystore not found`。改用 `rootProject.file()`：相对路径=仓库根、绝对路径原样使用，两种写法都对，本地与 CI 语义一致。已做修复前/修复后的对照复现（修复前同一命令失败、修复后通过）。
- 更新检查改为**双源取较新版本**：同时问镜像与 GitHub，取版本号更高的那个。此前是"镜像可达即权威"，镜像一旦忘了同步，用户会被**永久卡在旧版本**、再也收不到更新；现在镜像退化成"可选加速"，两边只要有一边通就能检查（两边都失败才报错，并把两边原因都带上）。同时：`apkUrl` 强制 **HTTPS**（targetSdk 35 禁明文，否则下载会被系统拦掉、报错还很难懂）；`openConnection` 的报错文案改用调用方标签（此前读**镜像**失败也报「GitHub 返回 HTTP xxx」，会把排查带偏）。新增 `UpdateCheckerTest` 12 个用例覆盖版本比较（含 `1.10 > 1.9` 这种字符串比较会判反的情况）、双源择优与 HTTPS 校验；本地 `:app:testDebugUnitTest` 共 **24 个用例全绿**。
- **国内镜像自动化（Gitee）已写进 `release.yml`**，三步：① 解析镜像分支、算出清单地址写进 `$GITHUB_ENV`（**任何问题只警告不失败**，镜像不该拦住正式发布）；② 把 APK 作为 Gitee Release 附件上传（先按 tag 复用已有 release、同名附件先删 → 可重复执行；multipart 字段名固定为 `file`）；③ 用 `git push` 更新镜像仓库的 `latest.json`，并**回读校验**确认匿名可读且版本号正确。构建时用 `-PupdateManifestUrl` 把清单地址编译进 APK（未配镜像时为空串 → 走 GitHub 回退）。
  - **镜像三步刻意排在 `Create GitHub Release` 之后**：镜像失败只表现为"GitHub 成功、镜像没同步"，看得见，且不会丢正式包。
  - 需要 1 个 Secret（`GITEE_TOKEN`）+ 2 个 Variables（`GITEE_OWNER` / `GITEE_REPO`），**缺任一项整段自动跳过**，下一次发版行为与 v1.1.0 完全一致。
  - `latest.json` 用 `git push` 更新而不是 contents API：语义明确，没有"新建还是更新、要不要 sha"的歧义，镜像仓库只有一个 JSON，克隆成本可忽略。
  - **已做的静态校验**：YAML 解析通过、9 个 `run` 脚本逐个过 `bash -n`、5 个 jq 表达式用样本数据实测（含空仓库 / release 不存在 / 同名附件三个边界）。**未在真实 Gitee 上跑过**——需要镜像仓库先有分支 + 令牌到位。
  - 为什么清单必须放 raw 固定路径：该 URL 会被**编译进 APK**，而 release 附件 URL 带 tag、每版都变，所以清单不能放附件。

- 初始化 Android 项目 Git 仓库并推送到 GitHub。
- 增加中英文项目说明：`README.md`、`README.en.md`。
- 增加代码结构说明：`CODE_STRUCTURE.md`。
- 增加本版本记录卡，统一记录后续会话的开发上下文。
- 已忽略 `.agents/`、构建产物、IDE 配置和本地配置文件。

## 当前功能基线

- 按五育分类管理获奖记录（德育 / 智育 / 体育 / 美育 / 劳育）。
- 拍摄或导入证书照片，并在设备本地保存；原图永久保留，按内容哈希命名。
- 使用 Room 保存获奖记录和照片关联信息。
- 校验获奖时间所属学年、必填字段和证明材料完整性（阻断项 + 提醒项）。
- 导出前提醒确认页：存在提醒项（边界日、待补充字段、跨学年过滤）时先过目确认，再生成材料包。
- 按五育目录导出 ZIP 材料包，生成规范化文件名与 `填报核对.txt` 清单。
- 应用内检查更新：镜像 `latest.json` 优先，GitHub Release 回退。
- 支持记录查看、编辑和删除。

## 验证状态

- [x] Git 仓库初始化完成。
- [x] `main` 分支已推送到 GitHub。
- [x] README、英文 README 和代码结构文档已完成。
- [x] MIT 许可证与中英文 README 已同步到远端。
- [x] 文档执行 `git diff --check` 通过。
- [x] 仓库路径已迁至纯 ASCII（`E:\AIstudy\project\Jicun`），Gradle worker 启动失败（`ClassNotFoundException: GradleWorkerMain`）问题消除。
- [x] **JVM 单元测试验证（本批改动）：12 个用例全部通过**（`AcademicYearTest` 6 + `FileNameRuleTest` 3 + `ExportCheckTest` 3），0 失败 0 错误 0 跳过。命令：
  ```
  export GRADLE_USER_HOME='E:\AIstudy\project\Jicun\.gradle-user'
  ./gradlew :app:testDebugUnitTest --rerun --console=plain --no-daemon \
      -Dorg.gradle.jvmargs="-Xmx1536m -Dfile.encoding=UTF-8" --max-workers=1 \
      -Pkotlin.compiler.execution.strategy=in-process
  ```
  结果：`BUILD SUCCESSFUL in 2m 27s`，`26 actionable tasks: 7 executed, 19 up-to-date`（`7 executed` 说明 `compileDebugKotlin`、`compileDebugUnitTestKotlin`、`testDebugUnitTest` 确为真实执行，非 UP-TO-DATE 假绿）；证据在 `app/build/test-results/testDebugUnitTest/TEST-*.xml`，时间戳 `2026-09-21T04:17:39Z`。
- [x] Android Debug APK 构建验证（CI）：GitHub Actions `CI #5` 对提交 `70b296a` 的 `verify` 作业全部通过，含 `Assemble debug APK` 与 `Upload debug APK`，产物 `jicun-debug-70b296a…`（16.2 MB）。这是本仓库 **CI 首次转绿** —— 此前 `CI #1`～`#4` 全部失败，且失败步骤恒为 `Run unit tests`，APK 步骤因此每次都被跳过（根因即上面那条时间依赖的红测试，修好后连带消失）。
- [x] **正式签名链路验证（本机实签）**：用重新生成的 keystore 执行 `./gradlew :app:assembleRelease -PsigningStoreFile=release.keystore …`（刻意用**相对路径**，与 CI 的 `gradle.properties` 写法一致）→ `BUILD SUCCESSFUL`，产出 **`app-release.apk`（不是 `-unsigned`）**，`apksigner verify` 报 **`Verifies`**（v2 方案、1 个签名者、RSA 2048）。同一命令在修复签名路径前会报 `app/release.keystore not found`。
- [x] **正式 Release 已发布（2026-09-21）**：`暨存 v1.1.0` —— https://github.com/l0x0hhh/zongce/releases/tag/v1.1.0 ，资产 `jicun-1.1.0.apk`（11.41 MB）。Release 流水线 `#2`（提交 `0be3016`）10 个步骤全绿。**这是本仓库第一个 Release**：落地页所有下载入口、以及 App 内「检查更新」的 GitHub Release 回退路径，此前都指向一个空列表，现在有真实目标了。线上包已下载回来复验：`apksigner verify` 报 `Verifies`，证书与本机 keystore 一致，包信息 `com.zongce.app` / versionCode 1000002 / versionName 1.1.0。
- [x] **正式 Release 已发布（2026-09-21）**：`暨存 v1.2.0` —— https://github.com/l0x0hhh/zongce/releases/tag/v1.2.0 ，资产 `jicun-1.2.0.apk`（12.88 MB）。Release 流水线 `#3`（提交 `dd78f45`）10 个步骤全绿。**versionCode `1000003` > 线上 v1.1.0 的 `1000002`，可直接覆盖升级**（本地构建的 `versionCode` 默认是 2，装不上去，别再拿本地包做真机测试）。线上包已下载回来复验：`apksigner verify` 报 `Verifies`，证书 SHA-256 `7a1eeb88…` 与本机 keystore 一致；`aapt2 dump badging` 得 `com.zongce.app` / versionCode 1000003 / versionName 1.2.0 / label 暨存；小组件 receiver 与组件规格（180×110dp、3×2 格、`updatePeriodMillis=0`）都在包里。相比 v1.1.0 的 11.41 MB，体积 +1.47 MB（即 Glance 的代价）。
  - ⚠️ **该 tag 指向 `dd78f45`，正好是 `2513123`（Gitee 镜像自动化）的父提交** —— 两者只差 5 分钟（打 tag 15:24，那次提交 15:29）。所以**这个已发布 APK 的 `UPDATE_MANIFEST_URL` 是空串：应用内更新仍然只走 GitHub Release 回退**，`release.yml` 里的三步 Gitee 同步也不在它里面（Release #3 的步骤表只有 10 步可证）。这不是缺陷（v1.1.0 同样如此），但**镜像要真正生效，得等 Gitee 仓库有分支且 `GITEE_TOKEN` / `GITEE_OWNER` / `GITEE_REPO` 配好之后重新发一版**（重指 tag 重跑，或出 v1.2.1）。配好之前重发没有意义——清单地址仍是空串，产物一模一样。
- [x] **JVM 单元测试（v1.3.5 批次）：60 个用例全部通过**（`failures=0 errors=0`），含更新检查节流 17 条（`UpdateThrottleTest` 8 + `UpdateThrottleBoundaryTest` 9）。命令：`GRADLE_USER_HOME='E:\AIstudy\project\Jicun\zongce-android\.gradle-user' ./gradlew :app:testDebugUnitTest --rerun --console=plain --no-daemon -Dorg.gradle.jvmargs="-Xmx1536m -Dfile.encoding=UTF-8" --max-workers=1 -Pkotlin.compiler.execution.strategy=in-process`；结果看 `app/build/test-results/testDebugUnitTest/TEST-*.xml`。
- [x] **编译 / 资源 / Manifest 处理通过**：`assembleDebug` 与 `assembleRelease` 的 `compileDebugKotlin`、`processDebugMainManifest`、`processDebugResources` 均为 executed 且成功（非 UP-TO-DATE），确认小组件返工删除 `AchievementListService` 与 `widget_achievement_item.xml` 后无悬空引用。另做全仓 grep 复核：`AchievementListService` / `widget_achievement_item` / `REMOTEVIEWS_SERVICE` 仅剩两处说明性注释，无任何代码或资源引用。
- [x] **JVM 单元测试（v1.3.6 批次）：60 个用例全部通过**（`AcademicYearTest` 8 + `FileNameRuleTest` 3 + `ExportCheckTest` 3 + `ExportPlanTest` 17 + `UpdateCheckerTest` 12 + `UpdateThrottleBoundaryTest` 9 + `UpdateThrottleTest` 8，`failures=0 errors=0 skipped=0`），命令同上，结果 `BUILD SUCCESSFUL in 2m 29s`、`26 actionable tasks: 7 executed, 19 up-to-date`（`7 executed` 说明是真跑，非 UP-TO-DATE 假绿）。注：这 60 条覆盖的是纯逻辑，**跨进程同步不在覆盖范围内，需真机验证**。
- [x] **正式 Release 已发布（2026-09-23）**：`暨存 v1.3.6` —— https://github.com/l0x0hhh/zongce/releases/tag/v1.3.6 ，资产 `jicun-1.3.6.apk`（13,600,034 字节），Release 流水线 run `35843994511` **14 步全绿**（含 Gitee 镜像上传与清单发布）。线上包已下载回来复验：`aapt2 dump badging` 得 `com.zongce.app` / **versionCode `1000012`（> v1.3.5 的 `1000011`，可直接覆盖升级）** / versionName `1.3.6` / label 暨存；`apksigner verify` 通过，证书 SHA-256 `7a1eeb88…` 与本机 keystore 一致。Gitee 镜像 `latest.json` 已同步 `1.3.6`（apkUrl 指向镜像同名附件）；落地页 `https://jicun.netlify.app/downloads/jicun.apk` 已同步为同一体积、`Content-Type: application/vnd.android.package-archive` 正确。**注：v1.3.5 那次 Release 的 GitHub 附件上传失败（assets 为空）确属偶发，本次正常。**
- [x] **线上交付端点实测（2026-10-08）**：用 `curl -D -` 实测线上 `latest.json` 与 `jicun.apk`，确认线上停在 `1.5.2`、仓库已是 `1.5.5`；并逐条核对了 v1.5.5 Release run `37407521856` 的步骤（Gitee 两步 skipped，其余 success）。据此在 `release.yml` 与落地页 `sync-apk.yml` 加入线上端点校验（见上文「交付事故与修复」）。
- [ ] **线上端点仍未恢复（阻塞在 Netlify 计费）**：截至 2026-10-08，`https://jicun.netlify.app/downloads/latest.json` 依旧是 `1.5.2`。根因已确认是 **Netlify 生产部署被暂停（额度/计费）**，不是配置问题 —— 见上节。额度恢复后在 Deploys 面板 Retry 一次即可，**不必重新打 tag**。
- [ ] **额度恢复前，每次发版的 Release run 都会红**：这是刻意行为 —— 新加的 `Verify the live update endpoint` 会把"用户拿不到新版本"如实报出来，而不是像 v1.5.5 那样全绿五天。GitHub Release 与正式 APK 仍照常发出，不受影响。
- [ ] 真机或模拟器功能验证（含成果小组件学年同步：App 内选完学年回桌面组件是否立刻刷新，以及固定摘要渲染、拉伸、桌面箭头切学年）。
- [ ] **本地整包打包未跑通（环境问题，非代码问题）**：`mergeDebugGlobalSynthetics` 与 `mergeExtDexRelease` 两次分别失败，错误同为 `Could not move temporary workspace … .gradle-user/caches/transforms-4/<hash>-<uuid>` —— Windows 文件系统层的原子重命名被卡住，`--max-workers=1` 也规避不掉（同一根因在 v1.3.4 会话中已出现过一次）。已清理缓存里残留的临时目录后重跑。**dex 合并与 release 变体的最终打包以 CI（Linux）为准。**

## 最近一次提交

`59fe94d` `perf: cache achievement widget data and state (v1.5.5)` —— 已推送至 `origin/main`，对应 tag `v1.5.5`（2026-10-06 打 tag 走 CI 发布）。工作区在此之后另有两处未提交的组件改动。

> 本批「交付事故与修复」的改动（`.github/workflows/release.yml`、落地页 `.github/workflows/sync-apk.yml`、`README.md`、`.gitignore`、本文件）见紧接其后的那次提交。

> 本版修复的 bug 自 v1.3.3 起横跨三个版本、换了三种实现都无效。根因是**状态源分裂**（详见本版本更新一节），诊断报告见仓库根 `Jicun/成果组件学年同步-诊断与修复.md`。

> v1.3.5 的提交把**两批独立改动并入一次提交**（启动自动检查更新 + 成果小组件返工），提交信息里分别说明；版本记录卡本文件也在同一提交中更新。之所以合并而不是拆两个提交：两批改动各自都能独立编译，但同属一个版本、共用一个 tag，拆开只会让发版流程多一次推送与 CI 触发。

### 已知待处理

- 两处既有的编译告警（非本批引入，`compileDebugKotlin` 输出）：`ExportScreen.kt` 的 `LinearProgressIndicator(progress = …)` 已废弃（应改用接收 lambda 的重载）；`GlassNavigationBar.kt` 的 `Icons.Filled.List` 已废弃（应改用 `Icons.AutoMirrored.Filled.List`）。
- `ExportScreen` 顶部的「$targetYear · $selectedCount 条记录」仍用 `belongsTo` 计数，与 `ExportCheck.targetItems()` 的判定在「日期缺失或非法」时不一致。这类记录会被体检阻断，所以目前只影响显示，待统一。
- `gradle.properties` 的 `android.overridePathCheck=true` 是当年中文路径时期的产物，AGP 每次构建都会警告它「experimental」。路径已是纯 ASCII，这项可以删掉。
- 界面新增的提醒确认页还没上真机/模拟器过一遍（CI 只做到构建与单测）。
- **Release 已跑通（2026-09-21）**，两次失败的根因都已定位并修掉：第一次＝4 个签名 Secret 未配好（keystore 口令遗失，已重新生成）；第二次＝`signingStoreFile` 相对路径被按 `app/` 解析（已改用 `rootProject.file()`）。签名口令**不入库、不进记忆**，由刘总存在自己的密码管理器；丢了就再生成一把（发新版本时换 key 会让老安装升级失败，届时需先卸载——目前只有 1.1.0 一个版本，尚无此负担）。
- ~~GitHub Release 的发行说明只有一行 `Full Changelog` 链接~~ → **已修（2026-10-08）**：说明改由 `release.yml` 从本文件 `## v<版本>` 段落生成；历史那几个 Release 想补说明的话，去 Release 页面点编辑。
- ~~**release.yml 没传 `-PupdateManifestUrl`** → 镜像清单形同虚设~~ → **已修**：10 月 8 日曾使用 `LIVE_MANIFEST_URL`，10 月 9 日改为独立的 `APP_UPDATE_MANIFEST_URL`，同时用于编译和 Gitee 清单回读。官网暂停与旧用户过渡分别处理，见上节。

早先的记录卡曾把 `MainActivity.kt`、`ExportCheck.kt`、`AppViewModel.kt`、`CaptureScreen.kt`、`EntryScreen.kt`、`ListScreen.kt`、`UpdateDialog.kt` 和 `update/` 列为未提交改动，这些文件已在提交 `9e8686d` 中入库。

## 后续会话规则

1. 开始工作前读取本文件，并执行 `git status --short --branch`。
2. 先确认当前版本号和未提交改动，再分析用户的新需求。
3. 完成一个功能阶段后更新“本版本更新”和“验证状态”。
4. 提交代码前更新最近更新日期、版本号和提交说明。
5. 不把不属于当前功能的已有改动混入提交。
6. 推送后补充远端提交号，并保留未验证事项。
7. **发版前**：在本文件加一条 `## v<新版本> 更新（<主题>）` 段落 —— Release 说明就是从它抽取的（`release.yml` 的 `Extract the release notes`）。缺条目只会 warning + 退化文案，不至于拦住发布，但用户就看不到更新内容。
8. **发版后**：看 Release run 的 summary 表，**只有「线上更新端点」是“已同步”，用户才真的能更新**；若显示跳过（没配 `LANDING_TOKEN`），就得等落地页仓库每天 09:17 的兜底。然后把 tag、Release run 号与上表「线上交付状态」回填。

## 版本号约定

- `主版本号`：重大架构或产品方向变化。
- `次版本号`：新增完整功能或较大的用户流程。
- `修订号`：Bug 修复、文档更新和小范围优化。
- `-dev`：正在开发，尚未完成完整验证。
- `-verified`：已完成项目约定的构建、测试和必要的设备验证。
