#!/usr/bin/env bash
# Uji smoke emulator: pasang APK debug, luncurkan, pastikan tidak crash.
# Dipanggil dari quality-gate.yml. Berupa berkas sendiri karena android-emulator-runner
# menjalankan tiap baris `script:` secara terpisah (blok if multi-baris rusak).
set -euo pipefail
APP_PACKAGE="${APP_PACKAGE:-runee.fun.runeesync}"

adb wait-for-device
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell monkey -p "$APP_PACKAGE" -c android.intent.category.LAUNCHER 1
sleep 20
if ! adb shell pidof "$APP_PACKAGE" >/dev/null; then
  echo "::error::Aplikasi tidak berjalan setelah diluncurkan"
  adb logcat -d | tail -n 200
  exit 1
fi
if adb logcat -d | grep -q "Process: $APP_PACKAGE"; then
  echo "::error::Crash terdeteksi di logcat"
  adb logcat -d | grep -A 20 "FATAL EXCEPTION" | head -n 80
  exit 1
fi
adb exec-out screencap -p > smoke-screenshot.png
adb shell pidof "$APP_PACKAGE" || true
