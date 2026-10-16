<!-- Windows 发起苹果云端发布：账号准备、GitHub Secrets、人工上传操作与官网开放条件。 -->
# Windows → GitHub macOS → TestFlight → iPhone

日常在 Windows 修改代码，GitHub Actions 的 macOS runner 负责苹果编译、签名和上传。你不需要拥有一台本地 Mac，但仍需要有效的 Apple Developer Program 会员、应用记录和签名材料。

**2026-10-16 当前状态：用户尚未开通苹果开发者计划。** 工作流和官网入口已编写，尚未签名上传；官网苹果配置应保持 `preparing`，不能宣称已有可安装的测试版。

## 1. 开通账号并创建应用

1. 在 Windows 浏览器中前往 [Apple Developer Program](https://developer.apple.com/programs/enroll/) 完成注册与审核。
2. 在 [Certificates, Identifiers & Profiles](https://developer.apple.com/account/resources/) 注册显式 App ID。工程默认 `com.zongce.jicun.ios`，以你的账号实际可用标识为准；后续所有配置必须相同。
3. 在 [App Store Connect](https://appstoreconnect.apple.com/) 创建暨存应用，选择对应的 Bundle ID、名称、主语言和自己的 SKU。
4. 准备应用资料、反馈联系方式与隐私说明。官网的公开隐私地址为 `https://l0x0hhh.github.io/JICUN/ios-privacy.html`；正式使用前打开确认已部署。

## 2. 在 Windows 生成签名请求与 P12

如果已有包含私钥的 Apple Distribution P12，可以直接使用它。只有 `.cer` 文件没有私钥，无法完成签名。

没有 P12 时，可使用 **Git for Windows 的 Git Bash / OpenSSL** 在本机生成加密私钥和标准 CSR。以下目录已被 `ios/.gitignore` 排除；不要提交、上传到公共附件或发送到聊天。

```bash
cd ios
mkdir -p signing
cd signing
openssl genrsa -aes256 -out distribution.key 2048
openssl req -new -key distribution.key -out distribution.certSigningRequest -subj '/CN=Jicun Distribution'
```

按提示设置并保管私钥口令。然后在苹果开发者后台的 Certificates 中创建 **Apple Distribution** 证书，上传 CSR，下载证书到此目录并命名为 `distribution.cer`。再转换并导出含私钥的 P12：

```bash
openssl x509 -inform DER -in distribution.cer -out distribution.pem
openssl pkcs12 -export -inkey distribution.key -in distribution.pem -out distribution.p12 \
  -keypbe PBE-SHA1-3DES -certpbe PBE-SHA1-3DES -macalg sha1
```

后一个命令会要求私钥口令和新 P12 的导出口令；GitHub Secret 使用 **P12 导出口令**。此格式选择用于兼容 macOS 钥匙串导入。私钥和口令均在你本机操作，仓库与工作流不需要保存原始密钥文件。

接着在苹果后台 Profiles 中创建 **App Store Connect / App Store 分发**描述文件，选择同一个显式 App ID 和这张分发证书，下载保存为 `ios/signing/Jicun.mobileprovision`。不要选择 Development、Ad Hoc 或 Enterprise。

## 3. 配置 GitHub Variables 与 Secrets

在 [zongce → Settings → Secrets and variables → Actions](https://github.com/l0x0hhh/zongce/settings/secrets/actions) 配置。不要放在官网仓库，不要把密码或密钥写进 YAML。

| 类型 | 名称 | 值 |
|---|---|---|
| Variable | `IOS_TEAM_ID` | 苹果团队的 10 位 Team ID |
| Variable | `IOS_BUNDLE_ID` | 与应用记录、显式 App ID 和描述文件一致；默认 `com.zongce.jicun.ios` |
| Secret | `IOS_DISTRIBUTION_P12_BASE64` | 含分发私钥的 `.p12` 完整文件的 Base64 |
| Secret | `IOS_DISTRIBUTION_P12_PASSWORD` | P12 导出口令 |
| Secret | `IOS_APP_STORE_PROFILE_BASE64` | `.mobileprovision` 完整文件的 Base64 |
| Secret | `ASC_KEY_ID` | App Store Connect 团队 API Key 的 10 位 Key ID |
| Secret | `ASC_ISSUER_ID` | 对应的 Issuer UUID |
| Secret | `ASC_PRIVATE_KEY` | 对应 `.p8` 完整内容，保留实际换行 |

团队 API Key 在 App Store Connect 的 **Users and Access → Integrations → App Store Connect API** 中创建；需要具有上传构建权限的角色（例如 App Manager）。这里使用团队 API Key，不使用没有 Issuer ID 的个人 API Key。

可以在 PowerShell 将文件内容复制到剪贴板，再粘贴到对应 Secret 输入框，避免打印到终端：

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path 'ios/signing/distribution.p12'))) | Set-Clipboard
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path 'ios/signing/Jicun.mobileprovision'))) | Set-Clipboard
Get-Content -LiteralPath 'ios/signing/AuthKey_你的KeyID.p8' -Raw | Set-Clipboard
```

每次只执行需要的那一行，粘贴后再复制下一项。不要将这些命令的内容改成直接输出密钥。

## 4. 从 Windows 发起工作流

打开 [Actions → iOS TestFlight](https://github.com/l0x0hhh/zongce/actions/workflows/ios-testflight.yml)：

1. 先选择 `check_configuration`。这只在 Ubuntu 上检查配置格式和缺失项，不编译、不签名、不上传；摘要会明确列出尚缺的项。绿色完成仅表示检查步骤执行完毕，必须看摘要的准备状态。
2. 配置齐全后，选择 `upload_testflight`，输入苹果版本号（例如 `0.1.0`）。构建号可以留空，自动取该工作流的 `运行序号.重试次数`，例如 `3.1`；也可以填写尚未上传过的构建号。
3. 工作流在 `macos-15` 镜像内选择已安装的正式版 Xcode 26 或更新版本。原生工程最低部署目标仍为 iOS 17。不会在 Windows 上执行苹果编译。
4. 工作流核对描述文件类型、团队、显式 App ID、有效期及证书私钥是否匹配，再 Archive、导出签名 IPA、核对包内版本和代码签名，最后使用 API Key 提交 App Store Connect。
5. 每次结束都会清理临时 P12、描述文件、API 私钥与钥匙串。成功上传的 IPA 和调试符号保留为该次运行的 artifact，保留 7 天；artifact 不是官网安装入口。

工作流仅支持手动触发，不因日常提交自动运行苹果构建。它不会自动购买会员、注册应用、提交外部内测审核或发布 App Store 正式版。若 Apple 的最低 SDK 要求提高，需要相应更新 runner / Xcode 选择策略。

## 5. 处理完成后开放 TestFlight

上传成功后，Apple 还需要处理构建；这不等于 iPhone 已可安装。

在 App Store Connect 的 TestFlight 中补全测试资料、创建测试组并添加构建。外部测试首次开放通常需要 TestFlight App Review；通过相应审核后启用公开邀请链接，用 iPhone 的 TestFlight 实际接受邀请并安装。

记录 **实际构建的到期时间**。TestFlight 构建有有效期；公开邀请链接存在不代表其中一定有可用构建。规则参见 [TestFlight overview](https://developer.apple.com/help/app-store-connect/test-a-beta-version/testflight-overview/)。

## 6. 将真实邀请接到官网

官网仓库是 `l0x0hhh/JICUN`，本地目录为 `zongce-landing`。在实际可以通过公开邀请安装后，更新它的 `public/downloads/ios.json`：

- `status` 改为 `testflight`。
- `testFlightUrl` 填写从 App Store Connect 取得并验证的官方 `https://testflight.apple.com/join/…` 公开链接。
- `version`、`build` 填写已开放的真实构建，例如 `0.1.0`、`3.1`。
- `expiresAt` 填写该构建在 App Store Connect 显示的到期时间，转换为 UTC，使用 `YYYY-MM-DDTHH:mm:ssZ` 格式。
- `minimumIOS` 与真实应用最低系统版本一致，目前为 `17.0`。

提交官网仓库后，现有 Pages 工作流会部署。前端与部署校验共用同一解析器：没有真实配置时显示筹备状态，配置无效时不跳转，实际构建过期后隐藏安装链接。紧急暂停可以把 `status` 改为 `paused`。

苹果上传成功不会自动把官网切为“可安装”，必须完成处理、测试组、审核和公开邀请验证。官网不提供 IPA 直接安装，也不将 iPhone 用户引向安卓 APK。

## 本轮文件改动清单

在此前已有的 iOS 原生源码基础上，本轮涉及以下发布和官网文件；原生应用的完整文件列表仍见 [README.md](README.md)。

App 仓库 `zongce`：

| 文件 | 本轮改动 |
|---|---|
| `.github/workflows/ios-testflight.yml` | 新增手动配置检查和 macOS 签名上传流程 |
| `ios/scripts/check-release-config.py` | 新增不编译的配置检查 |
| `ios/scripts/release-testflight.sh` | 新增临时签名、归档、验证、上传和清理脚本 |
| `ios/WINDOWS_RELEASE.md` | 新增本操作说明与文件清单 |
| `ios/.gitignore` | 排除 Windows 生成的签名私钥和证书文件 |
| `ios/README.md` | 补充 Windows 云端路线和新脚本定位 |
| `README.md` | 补充 Windows 发布说明入口 |
| `CODE_STRUCTURE.md` | 补充工作流与发布脚本职责 |
| `VERSION_HISTORY.md` | 记录账号、云端流程和官网实际交付边界 |

官网仓库 `JICUN`：

| 文件 | 本轮改动 |
|---|---|
| `src/App.tsx` | 双平台入口、苹果状态读取、到期后禁用邀请 |
| `src/i18n.ts` | 中英文平台和内测状态文案 |
| `src/styles.css` | 两个平台卡片、按钮与窄屏布局 |
| `src/ios-release.mjs` | 新增网站和部署共用的元数据解析器 |
| `src/ios-release.d.mts` | 新增解析器类型声明 |
| `public/downloads/ios.json` | 新增苹果发布状态；当前保持筹备 |
| `public/ios-privacy.html` | 新增中英文公开苹果隐私页 |
| `scripts/validate-ios-config.mjs` | 新增部署前苹果配置校验 |
| `.github/workflows/deploy-pages.yml` | 部署前校验，以及线上 JSON / 隐私页精确哈希验证 |
| `scripts/subset-fonts.py` | 新增不启动网站的源码收字模式 |
| `public/fonts/noto-sans-sc.woff2` | 补齐中英文新文案的自托管字体 |
| `README.md` | 补充苹果状态配置、字体生成和上线说明 |

## 当前执行边界

本次用户要求不做本地编译验证；当前还没有苹果开发者会员，因此没有运行苹果签名 / 上传、没有产生有效 TestFlight 邀请。工作流已推送到 GitHub 并启用，签名发布仍需账号与凭证；真实交付应以 Actions、App Store Connect 和 iPhone 安装结果分别记录。

App 源码与云端发布配置已通过提交 `7ed0318` 推送。已手动执行 [配置检查 38886814883](https://github.com/l0x0hhh/zongce/actions/runs/38886814883)：`configuration` 任务成功，`release` 任务跳过。本次没有执行苹果编译、签名或上传；配置检查的绿色状态不表示已具备苹果分发资格。

官网改动提交为 `fcec51d`，GitHub Pages [部署 38886443053](https://github.com/l0x0hhh/JICUN/actions/runs/38886443053) 已成功完成；已回读线上主页资源、苹果 JSON 与公开隐私页。官网当前显示苹果内测准备状态，未开放安装邀请。

参考：[GitHub macOS 签名](https://docs.github.com/en/actions/how-tos/deploy/deploy-to-third-party-platforms/sign-xcode-applications)、[Apple 上传构建](https://developer.apple.com/help/app-store-connect/manage-builds/upload-builds/)、[Apple 代码签名证书](https://developer.apple.com/documentation/technotes/tn3161-inside-code-signing-certificates)。
