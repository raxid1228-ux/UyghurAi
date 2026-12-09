#!/usr/bin/env bash
# UyghurAI Static Security & Zero-Telemetry Audit Script for Uchqur
set -euo pipefail

SRC_DIR="app/src/main"
GRADLE_FILE="app/build.gradle.kts"

FORBIDDEN_PATTERNS=(
  "aliyun"
  "aliyuncs"
  "tencent"
  "qcloud"
  "baidu"
  "bytedance"
  "huaweicloud"
  "deepseek"
  "dashscope"
  "tongyi"
  "erniebot"
  "moonshot"
  "minimax"
  "zhipuai"
  "google-analytics"
  "crashlytics"
  "mixpanel"
  "com.amplitude"
  "amplitude.com"
  "eval("
  "Runtime.getRuntime().exec"
)

FAIL=0
for pat in "${FORBIDDEN_PATTERNS[@]}"; do
  if grep -rnIi --fixed-strings "$pat" "$SRC_DIR" 2>/dev/null; then
    echo "FAIL: Forbidden pattern found: $pat"
    FAIL=1
  fi
done

# Verify no active Firebase/Retrofit/OkHttp telemetry dependencies in build.gradle.kts
if grep -E '^\s*implementation\(libs\.(firebase|retrofit|okhttp)' "$GRADLE_FILE" 2>/dev/null; then
  echo "FAIL: Active external cloud/network dependency found in $GRADLE_FILE"
  FAIL=1
fi

if [ "$FAIL" -eq 0 ]; then
  echo "PASS: Zero Chinese APIs/AI, zero telemetry, zero forbidden patterns detected."
else
  exit 1
fi
