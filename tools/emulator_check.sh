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

run="$pkg.test/androidx.test.runner.AndroidJUnitRunner"

# عند العلوق: ما الذي ينتظره كل خيط؟ تُطبع في السجل نفسه لأن المهلة وحدها لا تشرح السبب.
explain_hang() {
  echo "HANG: $1"
  adb logcat -d -t 150 > device-out/hang-logcat.txt || true
  adb root > /dev/null 2>&1 || true
  timeout 20 adb wait-for-device || true
  # قد تكون العملية انتهت، فلا يمنع ذلك طباعة السجل.
  local pid
  pid=$(adb shell pidof "$pkg" 2> /dev/null | tr -d '\r' || true)
  if [ -n "$pid" ]; then
    timeout 40 adb shell debuggerd -j "$pid" > device-out/hang-threads.txt 2>&1 || true
  else
    echo "لا توجد عملية للتطبيق" | tee device-out/hang-threads.txt
  fi
  for t in main Instr; do grep -m1 -A45 "^\"$t" device-out/hang-threads.txt || true; done
  tail -60 device-out/hang-logcat.txt || true
}

# device_test ملف الناتج، عدد الاختبارات المتوقع، المهلة بالثواني، ثم خيارات التشغيل.
device_test() {
  local out="$1" expected="$2" limit="$3" status=0; shift 3
  adb shell am instrument -w "$@" "$run" > "$out" 2>&1 &
  local job=$! waited=0
  while kill -0 "$job" 2> /dev/null; do
    if [ "$waited" -ge "$limit" ]; then
      cat "$out"
      explain_hang "$out بعد $limit ثانية" || true
      kill "$job" 2> /dev/null || true
      return 1
    fi
    sleep 1
    waited=$((waited + 1))
  done
  wait "$job" || status=$?
  cat "$out"
  # صفر اختبارات يطبع OK أيضًا، فالعدد جزء من الحكم.
  if [ "$status" -ne 0 ] || ! grep -qE "^OK \($expected tests?\)" "$out"; then
    echo "FAILED: $out، المتوقع $expected، حالة الخروج $status"
    return 1
  fi
}

suite=0
device_test device-out/instrumentation.txt 3 180 || suite=1
# قبل الحكم وقبل pm clear الذي يمسح اللقطات.
adb pull "/sdcard/Android/data/$pkg/files/shots" device-out/shots || true
adb logcat -d -s AndroidRuntime:E Fares:W > device-out/errors.txt
[ "$suite" -eq 0 ]

# الدوران أهم حالة لحفظ عمل الطفل وقد علق مرتين على التابلت، فيُكرر للتأكد من ثباته.
for i in 1 2 3 4 5 6; do
  device_test "device-out/rotation-$i.txt" 1 60 -e class com.amahasheeruslab.hurooffares.DeviceTest#rotationKeepsHalfStrokeAndDoesNotDoubleCredit
done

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
