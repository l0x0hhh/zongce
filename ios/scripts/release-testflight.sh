#!/usr/bin/env bash
# 云端苹果发布：安装临时签名、核对描述文件，Archive / 导出 / 验证 / 上传后清理私钥。
set -euo pipefail
umask 077

: "${RUNNER_TEMP:?}"
: "${GITHUB_WORKSPACE:?}"
: "${IOS_TEAM_ID:?}"
: "${IOS_BUNDLE_ID:?}"
: "${IOS_VERSION:?}"
: "${IOS_BUILD_NUMBER:?}"
: "${IOS_DISTRIBUTION_P12_BASE64:?}"
: "${IOS_DISTRIBUTION_P12_PASSWORD:?}"
: "${IOS_APP_STORE_PROFILE_BASE64:?}"
: "${ASC_KEY_ID:?}"
: "${ASC_ISSUER_ID:?}"
: "${ASC_PRIVATE_KEY:?}"

SIGNING_ROOT=$(mktemp -d "${RUNNER_TEMP%/}/jicun-ios-signing-XXXXXX")
export SIGNING_ROOT
KEYCHAIN="$SIGNING_ROOT/signing.keychain-db"
PROFILE_UUID=''
cleanup() {
  local result=$?
  set +e
  security delete-keychain "$KEYCHAIN" >/dev/null 2>&1
  if [[ "$PROFILE_UUID" =~ ^[A-Fa-f0-9-]{36}$ ]]; then
    rm -f -- "$HOME/Library/MobileDevice/Provisioning Profiles/$PROFILE_UUID.mobileprovision"
    rm -f -- "$HOME/Library/Developer/Xcode/UserData/Provisioning Profiles/$PROFILE_UUID.mobileprovision"
  fi
  case "$SIGNING_ROOT" in
    "${RUNNER_TEMP%/}"/jicun-ios-signing-*) rm -rf -- "$SIGNING_ROOT" ;;
  esac
  exit "$result"
}
trap cleanup EXIT

xcodebuild -version
python3 - <<'PY'
import base64, os, pathlib
root = pathlib.Path(os.environ['SIGNING_ROOT'])
(root / 'private_keys').mkdir()
for name, file in [('IOS_DISTRIBUTION_P12_BASE64', 'distribution.p12'),
                   ('IOS_APP_STORE_PROFILE_BASE64', 'profile.mobileprovision')]:
    (root / file).write_bytes(base64.b64decode(''.join(os.environ[name].split()), validate=True))
key = os.environ['ASC_PRIVATE_KEY'].replace('\r\n', '\n').strip() + '\n'
(root / 'private_keys' / ('AuthKey_' + os.environ['ASC_KEY_ID'] + '.p8')).write_text(key)
PY
openssl pkey -in "$SIGNING_ROOT/private_keys/AuthKey_${ASC_KEY_ID}.p8" -noout >/dev/null
security cms -D -i "$SIGNING_ROOT/profile.mobileprovision" > "$SIGNING_ROOT/profile.plist"
KEYCHAIN_PASSWORD=$(openssl rand -hex 24)
echo "::add-mask::$KEYCHAIN_PASSWORD"
security create-keychain -p "$KEYCHAIN_PASSWORD" "$KEYCHAIN"
security set-keychain-settings -lut 21600 "$KEYCHAIN"
security unlock-keychain -p "$KEYCHAIN_PASSWORD" "$KEYCHAIN"
security import "$SIGNING_ROOT/distribution.p12" -P "$IOS_DISTRIBUTION_P12_PASSWORD" \
  -t cert -f pkcs12 -k "$KEYCHAIN" -T /usr/bin/codesign -T /usr/bin/security >/dev/null
security set-key-partition-list -S apple-tool:,apple:,codesign: -k "$KEYCHAIN_PASSWORD" "$KEYCHAIN" >/dev/null
security list-keychains -d user -s "$KEYCHAIN" "$HOME/Library/Keychains/login.keychain-db"
security find-identity -v -p codesigning "$KEYCHAIN" > "$SIGNING_ROOT/identities.txt"

python3 - <<'PY'
import datetime, hashlib, os, pathlib, plistlib, re, shlex, uuid
root = pathlib.Path(os.environ['SIGNING_ROOT'])
profile = plistlib.loads((root / 'profile.plist').read_bytes())
team = os.environ['IOS_TEAM_ID']
bundle = os.environ['IOS_BUNDLE_ID']
entitlements = profile.get('Entitlements', {})
prefixes = profile.get('ApplicationIdentifierPrefix', [])
if team not in profile.get('TeamIdentifier', []):
    raise SystemExit('描述文件不属于 IOS_TEAM_ID 指定的团队。')
if not prefixes or entitlements.get('application-identifier') != prefixes[0] + '.' + bundle:
    raise SystemExit('描述文件与 IOS_BUNDLE_ID 不匹配，需要显式 App ID 的 App Store Connect 描述文件。')
if profile.get('ProvisionedDevices') is not None or profile.get('ProvisionsAllDevices') or entitlements.get('get-task-allow'):
    raise SystemExit('描述文件是开发、Ad Hoc 或企业分发类型，不能用于 TestFlight。')
if entitlements.get('beta-reports-active') is not True:
    raise SystemExit('描述文件未启用 TestFlight，请重新创建 App Store Connect 类型的描述文件。')
expiry = profile.get('ExpirationDate')
if not isinstance(expiry, datetime.datetime) or expiry.replace(tzinfo=datetime.timezone.utc) <= datetime.datetime.now(datetime.timezone.utc):
    raise SystemExit('描述文件已过期或缺少有效的到期时间。')
profile_id = str(uuid.UUID(profile['UUID'])).upper()
allowed = {hashlib.sha1(cert).hexdigest().upper() for cert in profile.get('DeveloperCertificates', [])}
identities = (root / 'identities.txt').read_text()
matches = [value for value in re.findall(r'\b[0-9A-F]{40}\b', identities) if value in allowed]
if not matches:
    raise SystemExit('P12 没有包含描述文件对应的有效签名私钥，或分发证书已过期。')
with (root / 'profile-settings.sh').open('w') as output:
    output.write('PROFILE_UUID=' + shlex.quote(profile_id) + '\n')
    output.write('SIGNING_IDENTITY=' + shlex.quote(matches[0]) + '\n')
options = {
    'method': 'app-store-connect', 'destination': 'export', 'teamID': team,
    'signingStyle': 'manual', 'signingCertificate': matches[0],
    'provisioningProfiles': {bundle: profile_id},
    'manageAppVersionAndBuildNumber': False, 'stripSwiftSymbols': True,
}
(root / 'ExportOptions.plist').write_bytes(plistlib.dumps(options))
print('描述文件类型、团队、App ID、有效期与分发私钥匹配检查通过。')
PY
source "$SIGNING_ROOT/profile-settings.sh"
for profile_directory in "$HOME/Library/MobileDevice/Provisioning Profiles" \
                         "$HOME/Library/Developer/Xcode/UserData/Provisioning Profiles"; do
  mkdir -p "$profile_directory"
  cp "$SIGNING_ROOT/profile.mobileprovision" "$profile_directory/$PROFILE_UUID.mobileprovision"
done

ARCHIVE_ROOT="$RUNNER_TEMP/jicun-ios-archive"
EXPORT_ROOT="$RUNNER_TEMP/jicun-ios-export"
mkdir -p "$ARCHIVE_ROOT" "$EXPORT_ROOT"
xcodebuild -project "$GITHUB_WORKSPACE/ios/Jicun.xcodeproj" -scheme Jicun \
  -configuration Release -destination 'generic/platform=iOS' \
  -archivePath "$ARCHIVE_ROOT/Jicun.xcarchive" \
  -derivedDataPath "$RUNNER_TEMP/jicun-ios-derived-data" \
  archive CODE_SIGN_STYLE=Manual DEVELOPMENT_TEAM="$IOS_TEAM_ID" \
  PRODUCT_BUNDLE_IDENTIFIER="$IOS_BUNDLE_ID" PROVISIONING_PROFILE_SPECIFIER="$PROFILE_UUID" \
  CODE_SIGN_IDENTITY="$SIGNING_IDENTITY" OTHER_CODE_SIGN_FLAGS="--keychain $KEYCHAIN" \
  MARKETING_VERSION="$IOS_VERSION" CURRENT_PROJECT_VERSION="$IOS_BUILD_NUMBER"
xcodebuild -exportArchive -archivePath "$ARCHIVE_ROOT/Jicun.xcarchive" \
  -exportPath "$EXPORT_ROOT" -exportOptionsPlist "$SIGNING_ROOT/ExportOptions.plist"

export EXPORT_ROOT
IPA_PATH=$(python3 - <<'PY'
import os, pathlib
files = list(pathlib.Path(os.environ['EXPORT_ROOT']).glob('*.ipa'))
if len(files) != 1:
    raise SystemExit('导出目录没有唯一的 IPA 文件。')
print(files[0])
PY
)
mkdir -p "$SIGNING_ROOT/verified-ipa"
unzip -q "$IPA_PATH" -d "$SIGNING_ROOT/verified-ipa"
python3 - <<'PY'
import os, pathlib, plistlib, subprocess
apps = list((pathlib.Path(os.environ['SIGNING_ROOT']) / 'verified-ipa' / 'Payload').glob('*.app'))
if len(apps) != 1:
    raise SystemExit('IPA 内没有唯一的应用。')
info = plistlib.loads((apps[0] / 'Info.plist').read_bytes())
for key, env in [('CFBundleIdentifier', 'IOS_BUNDLE_ID'), ('CFBundleShortVersionString', 'IOS_VERSION'),
                 ('CFBundleVersion', 'IOS_BUILD_NUMBER')]:
    if info.get(key) != os.environ[env]:
        raise SystemExit('IPA 的应用标识、版本或构建号不符合本次发布输入。')
subprocess.run(['codesign', '--verify', '--deep', '--strict', str(apps[0])], check=True)
print('IPA 内容、版本与代码签名检查通过。')
PY

# altool 从当前工作目录的 private_keys 读取 .p8；私钥不会进入产物或仓库。
(
  cd "$SIGNING_ROOT"
  xcrun altool --validate-app --file "$IPA_PATH" --type ios \
    --apiKey "$ASC_KEY_ID" --apiIssuer "$ASC_ISSUER_ID" --output-format json
  xcrun altool --upload-app --file "$IPA_PATH" --type ios \
    --apiKey "$ASC_KEY_ID" --apiIssuer "$ASC_ISSUER_ID" --output-format json
)
{
  echo '## 已提交 App Store Connect'
  echo ''
  echo "版本：${IOS_VERSION} / ${IOS_BUILD_NUMBER}"
  echo ''
  echo '上传请求成功。Apple 仍需处理构建；外部 TestFlight 测试还需创建测试组并通过相应审核。'
  echo '本步骤不代表公开邀请已开放，也不会自动启用官网 iPhone 安装按钮。'
} >> "$GITHUB_STEP_SUMMARY"
