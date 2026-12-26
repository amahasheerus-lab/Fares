#!/usr/bin/env bash
# تشغيل على محاكي حقيقي بلا شبكة: اختبارات الأجهزة، فتح بارد، تحديث فوق النسخة، ولقطات.
set -euo pipefail
name="$1"
pkg=com.amahasheeruslab.hurooffares.demo
act=com.amahasheeruslab.hurooffares.MainActivity
mkdir -p device-out
apk=$(ls app/build/outputs/apk/demo/debug/*.apk)
test_apk=$(ls app/build/outputs/apk/androidTest/demo/debug/*.apk)

adb shell cmd connectivity airplane-mode enable
adb shell getprop ro.product.model | tee device-out/info.txt
adb shell getprop ro.build.version.release >> device-out/info.txt
adb shell wm size >> device-out/info.txt
adb install -r "$apk"
adb install -r "$test_apk"

adb shell am instrument -w "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee device-out/instrumentation.txt
# قبل الحكم وقبل pm clear الذي يمسح اللقطات.
adb pull "/sdcard/Android/data/$pkg/files/shots" device-out/shots || true
adb logcat -d -s AndroidRuntime:E Fares:W > device-out/errors.txt
grep -q '^OK (' device-out/instrumentation.txt

adb shell pm clear "$pkg"
for i in 1 2 3 4 5; do
  adb shell am force-stop "$pkg"
  adb shell am start -W -n "$pkg/$act" | grep -E 'TotalTime|LaunchState' | tee -a device-out/cold-start.txt
  sleep 2
done
adb exec-out screencap -p > "device-out/$name-home.png"

# التحديث فوق النسخة يحفظ الملف المحلي.
adb shell run-as "$pkg" ls no_backup > device-out/files-before.txt || true
adb install -r "$apk"
adb shell run-as "$pkg" ls no_backup > device-out/files-after.txt || true
diff device-out/files-before.txt device-out/files-after.txt
adb logcat -d -s AndroidRuntime:E Fares:W > device-out/errors.txt
! grep -q 'FATAL EXCEPTION' device-out/errors.txt
