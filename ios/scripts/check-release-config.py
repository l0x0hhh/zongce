#!/usr/bin/env python3
"""检查苹果云端发布输入和 Secrets 是否齐全；只输出缺失项，绝不输出凭证内容。"""
import base64
import binascii
import os
import re
import sys
import uuid
from pathlib import Path


def main() -> int:
    operation = os.environ.get("IOS_OPERATION", "check_configuration")
    version = os.environ.get("IOS_VERSION", "0.1.0")
    build = os.environ.get("IOS_BUILD_NUMBER") or (
        os.environ.get("GITHUB_RUN_NUMBER", "1") + "." + os.environ.get("GITHUB_RUN_ATTEMPT", "1")
    )
    if operation not in {"check_configuration", "upload_testflight"}:
        raise SystemExit("不支持的发布操作。")
    if not re.fullmatch(r"\d{1,4}\.\d{1,2}\.\d{1,2}", version):
        raise SystemExit("苹果版本号必须为三段数字，例如 0.1.0。")
    if not re.fullmatch(r"[1-9]\d{0,3}(?:\.\d{1,2}){0,2}", build):
        raise SystemExit("构建号格式无效，请使用例如 1.1 或 100.2.1，并确保未上传过。")

    required = [
        "IOS_TEAM_ID", "IOS_DISTRIBUTION_P12_BASE64", "IOS_DISTRIBUTION_P12_PASSWORD",
        "IOS_APP_STORE_PROFILE_BASE64", "ASC_KEY_ID", "ASC_ISSUER_ID", "ASC_PRIVATE_KEY",
    ]
    missing = [name for name in required if not os.environ.get(name)]
    errors = []
    bundle = os.environ.get("IOS_BUNDLE_ID", "com.zongce.jicun.ios")
    if not re.fullmatch(r"[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+", bundle):
        errors.append("IOS_BUNDLE_ID 不是有效的显式应用标识。")
    for name in ["IOS_TEAM_ID", "ASC_KEY_ID"]:
        if os.environ.get(name) and not re.fullmatch(r"[A-Z0-9]{10}", os.environ[name]):
            errors.append(name + " 应为 10 位大写字母或数字。")
    if os.environ.get("ASC_ISSUER_ID"):
        try:
            uuid.UUID(os.environ["ASC_ISSUER_ID"])
        except ValueError:
            errors.append("ASC_ISSUER_ID 应为团队 API Key 的 Issuer UUID。")
    for name in ["IOS_DISTRIBUTION_P12_BASE64", "IOS_APP_STORE_PROFILE_BASE64"]:
        if os.environ.get(name):
            try:
                decoded = base64.b64decode("".join(os.environ[name].split()), validate=True)
                if not decoded:
                    errors.append(name + " 解码后为空。")
            except (binascii.Error, ValueError):
                errors.append(name + " 不是有效的 Base64。")
    private_key = os.environ.get("ASC_PRIVATE_KEY", "")
    if private_key and not (
        "-----BEGIN PRIVATE KEY-----" in private_key and "-----END PRIVATE KEY-----" in private_key
    ):
        errors.append("ASC_PRIVATE_KEY 应为完整的 .p8 内容，并保留实际换行。")

    ready = not missing and not errors
    outputs = {"ready": str(ready).lower(), "version": version, "build_number": build}
    if os.environ.get("GITHUB_OUTPUT"):
        with Path(os.environ["GITHUB_OUTPUT"]).open("a", encoding="utf-8") as output:
            for key, value in outputs.items():
                output.write(f"{key}={value}\n")
    lines = ["## iOS 发布配置", "", f"目标版本：{version} / {build}", ""]
    if missing:
        lines += ["尚缺少下列仓库 Variables / Secrets：", ""] + [f"- `{name}`" for name in missing]
    if errors:
        lines += ["", "格式问题：", ""] + [f"- {error}" for error in errors]
    if ready:
        lines += ["输入已齐全。证书有效性、描述文件和签名匹配仍须由 macOS 发布步骤确认。"]
    else:
        lines += ["", "当前未具备签名上传条件；没有生成或提交安装包。见 ios/WINDOWS_RELEASE.md。"]
    if operation == "check_configuration":
        lines += ["", "本次仅检查配置，没有编译、签名或上传。"]
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with Path(os.environ["GITHUB_STEP_SUMMARY"]).open("a", encoding="utf-8") as summary:
            summary.write("\n".join(lines) + "\n")
    print("发布配置已齐全。" if ready else "发布配置尚未齐全，详情见工作流摘要。")
    return 1 if operation == "upload_testflight" and not ready else 0


if __name__ == "__main__":
    sys.exit(main())
