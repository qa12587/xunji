#!/bin/sh
# 寻记 XunJi —— 一键打包：构建 APK + 生成源码包，一起复制到手机 Download 目录。
#
# 用法：
#   ./package.sh            # 默认构建 release（R8 精简，体积小）+ 源码包
#   ./package.sh debug      # 构建 debug（便于排查）+ 源码包
#   OUT_DIR=/tmp ./package.sh
#
# 依赖见 README 的「在 ARM64 上构建」一节。
set -e

ROOT="$(cd "$(dirname "$0")" && pwd)"
GRADLE_BIN="${GRADLE_BIN:-/workspace/gradle-home/gradle-9.9.4/bin/gradle}"
export GRADLE_USER_HOME="${GRADLE_USER_HOME:-/workspace/gradle-home}"
AAPT2_OVERRIDE="${AAPT2_OVERRIDE:-/workspace/tools/aapt2}"
OUT_DIR="${OUT_DIR:-/storage/emulated/0/Download}"
VERSION=1.0
STAMP="$(date +%Y%m%d-%H%M%S)"

# 产物名直接取「工作目录名」当前缀：
#   /workspace/xunji   → xunji-1.0-release.apk      （主目录，名字和以前一样）
#   /workspace/xunji-b → xunji-b-1.0-release.apk    （副本）
# 这样两个会话（两个工作目录）同时打包也不会互相覆盖同一个文件。
BASE="$(basename "$ROOT")"

VARiant="${1:-release}"
case "$VARiant" in
    debug)
        TASK=":app:assembleDebug"
        APK_PATH="$ROOT/app/build/outputs/apk/debug/app-debug.apk"
        APK_NAME="$BASE-$VERSION-debug.apk"
        ;;
    *)
        TASK=":app:assembleRelease"
        APK_PATH="$ROOT/app/build/outputs/apk/release/app-release.apk"
        APK_NAME="$BASE-$VERSION-release.apk"
        ;;
esac

cd "$ROOT"

# —— [0/3] 打包前日志体检 ——
# 把设备上「能读到的」日志扫一遍：崩溃 / 启动失败、ERROR、绘制异常、备份与分享对账。
# 看的是**设备上正在跑的那个包**的账，用来避免把「已经修过的问题」当成新问题发出去。
# 只提示、不阻断打包（跳过：`SCAN=0 sh package.sh`）。
if [ "${SCAN:-1}" = "1" ] && [ -f "$ROOT/tools/scan_log.py" ]; then
    echo "==> [0/3] 打包前日志体检（tools/scan_log.py；连历史导出：加 --all；跳过：SCAN=0）"
    if command -v python3 >/dev/null 2>&1; then
        if python3 "$ROOT/tools/scan_log.py"; then
            echo "     体检结果：无 ERROR / 无真崩溃"
        else
            echo "     ⚠️ 体检扫到 ERROR 或真崩溃（见上）—— 打包继续，但先确认是不是旧包的账"
        fi
    else
        echo "     跳过：没有 python3"
    fi
    echo
fi

echo "==> [1/3] 构建 $TASK"
"$GRADLE_BIN" --no-daemon --console=plain \
    -Pandroid.aapt2FromMavenOverride="$AAPT2_OVERRIDE" \
    "$TASK"

if [ ! -f "$APK_PATH" ]; then
    echo "构建失败：找不到 $APK_PATH"
    exit 1
fi

echo "==> [2/3] 生成源码包（排除构建产物与本地配置）"
SRC_ZIP="$ROOT/app/build/outputs/xunji-src-$VERSION.zip"
mkdir -p "$(dirname "$SRC_ZIP")"
python3 - "$ROOT" "$SRC_ZIP" <<'PY'
import os
import sys
import zipfile

root, out = sys.argv[1], sys.argv[2]
EXCLUDE_DIRS = {"build", ".gradle", ".idea", ".git", "outputs", "daemon"}
EXCLUDE_FILES = {"local.properties"}
EXCLUDE_EXT = (".apk", ".log", ".zip")

count = 0
total = 0
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    for base, dirs, files in os.walk(root):
        dirs[:] = [d for d in dirs if d not in EXCLUDE_DIRS]
        for name in files:
            if name in EXCLUDE_FILES or name.endswith(EXCLUDE_EXT):
                continue
            path = os.path.join(base, name)
            rel = os.path.relpath(path, root)
            z.write(path, os.path.join("xunji", rel))
            count += 1
            total += os.path.getsize(path)
print(f"源码包：{count} 个文件，{total // 1024} KB")
PY

echo "==> [3/3] 复制到 $OUT_DIR"
mkdir -p "$OUT_DIR"
cp -f "$APK_PATH" "$OUT_DIR/$APK_NAME"
# 固定文件名覆盖上一个版本；**只清自己那一种**，别把另一份工作目录的源码包删了
SRC_NAME="$BASE-src-$VERSION.zip"
rm -f "$OUT_DIR/$SRC_NAME" 2>/dev/null || true
cp -f "$SRC_ZIP" "$OUT_DIR/$SRC_NAME"

ls -la "$OUT_DIR" | grep -i xunji || true
echo "==> 完成："
echo "    APK    : $OUT_DIR/$APK_NAME（$(du -h "$APK_PATH" | cut -f1)）"
echo "    源码包 : $OUT_DIR/$SRC_NAME"
