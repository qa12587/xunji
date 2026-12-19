#!/bin/sh
# 寻记 XunJi —— 在 ARM64 Linux（含 proot 环境）上构建 APK。
#
# 用法：
#   ./build-apk.sh                    # 构建 debug APK
#   ./build-apk.sh :app:assembleRelease
#
# 依赖：
#   1. Android SDK（platform-36 + build-tools 36.0.0），路径写在 local.properties
#   2. Gradle 9.5.1 发行包（GRADLE_BIN 指定 gradle 可执行文件）
#   3. aarch64 版 aapt2 包装器（见 tools/aarch64-aapt2/），路径默认 /workspace/tools/aapt2
#
# 说明：Google 只发布 x86_64 的 aapt2，ARM64 机器通过 qemu-user-static 转译执行，
#       包装器文件名必须以 aapt2 结尾（AGP 会校验该后缀）。
set -e

ROOT="$(cd "$(dirname "$0")" && pwd)"
GRADLE_BIN="${GRADLE_BIN:-/workspace/gradle-home/gradle-9.5.1/bin/gradle}"
export GRADLE_USER_HOME="${GRADLE_USER_HOME:-/workspace/gradle-home}"
AAPT2_OVERRIDE="${AAPT2_OVERRIDE:-/workspace/tools/aapt2}"

TASK="${1:-:app:assembleDebug}"
[ $# -gt 0 ] && shift

cd "$ROOT"
exec "$GRADLE_BIN" --no-daemon --console=plain \
    -Pandroid.aapt2FromMavenOverride="$AAPT2_OVERRIDE" \
    "$TASK" "$@"
