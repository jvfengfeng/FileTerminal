#!/usr/bin/env bash
# 模拟器冒烟测试（GitHub Actions android-emulator-runner 内运行）：
# 安装 debug APK -> 启动主界面 -> 检查进程存活且 logcat 无 FATAL/ANR -> 截图留档。
# 保险箱内操作（建暗码/导入 zip 漫画）需 UI 自动化，后续再扩展；本脚本先守住「装得上、打得开、不崩」。
set -euo pipefail

APK=app/build/outputs/apk/debug/app-debug.apk
PKG=com.files.explorer

adb wait-for-device
adb install -r "$APK"
adb shell pm clear "$PKG" || true
adb logcat -c
adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1
sleep 8

if ! adb shell pidof "$PKG" >/dev/null; then
  echo "FAIL: $PKG process not running after launch"
  adb logcat -d | tail -100
  exit 1
fi

# 造一个测试 zip 漫画放进 Download，验证文件可达（后续 UI 自动化导入保险箱用）
python3 - <<'PY'
import zipfile, struct, zlib
def png(w=64, h=64, rgb=(200, 80, 80)):
    def chunk(tag, data):
        c = struct.pack(">I", len(data)) + tag + data
        return c + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)
    raw = b"".join(b"\x00" + bytes(rgb) * w for _ in range(h))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
            + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))
with zipfile.ZipFile("/tmp/smoke-manga.zip", "w") as z:
    for i in range(1, 6):
        z.writestr(f"{i:03d}.png", png(rgb=(i * 40 % 256, 80, 160)))
print("smoke-manga.zip created")
PY
adb push /tmp/smoke-manga.zip /sdcard/Download/smoke-manga.zip
adb shell ls -l /sdcard/Download/smoke-manga.zip

adb exec-out screencap -p > /tmp/emulator-smoke.png || true

if adb logcat -d | grep -E "FATAL EXCEPTION|ANR in $PKG" | grep -v uiautomator; then
  echo "FAIL: crash/ANR found in logcat"
  exit 1
fi

echo "PASS: $PKG launched, process alive, no FATAL/ANR"
