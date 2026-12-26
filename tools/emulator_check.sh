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
    # عينات متتالية: خيط يعمل باستمرار لا تكشف لقطة واحدة ما يشغله.
    for _ in 1 2 3 4 5 6 7 8; do
      timeout 20 adb shell debuggerd -j "$pid" 2> /dev/null | grep -m1 -A24 '^"main"' | grep '^  at' | head -12 || true
      echo "  --"
    done
    timeout 20 adb shell dumpsys activity "$pkg/$act" 2> /dev/null | grep -A25 'Looper (main' | cut -c1-220 || true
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

# مركز عنصر في الشاشة الحالية حسب وصفه، من شجرة إتاحة الوصول.
center() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
  adb exec-out cat /sdcard/ui.xml 2> /dev/null > device-out/ui.xml || true
  python3 -c '
import re, sys
t = sys.stdin.read()
for n in re.findall(r"<node [^>]*>", t):
    if "content-desc=\"" + sys.argv[1] in n:
        a, b, c, d = map(int, re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", n).groups())
        print((a + c) // 2, (b + d) // 2)
        break
' "$1" < device-out/ui.xml
}

# اتجاه نافذة التطبيق الفعلي في آخر شجرة قرأها center.
shape() {
  python3 -c '
import re, sys
m = re.search(r"<node [^>]*package=\"" + re.escape(sys.argv[1]) + r"\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", sys.stdin.read())
if m:
    a, b, c, d = map(int, m.groups())
    print("wide" if c - a > d - b else "tall")
' "$pkg" < device-out/ui.xml
}

frames() { adb shell dumpsys gfxinfo "$pkg" | tr -d '\r' | sed -n 's/^Total frames rendered: //p' | head -1; }

# التطبيق كما يستعمله الطفل، دون أداة اختبار داخل عمليته: لمسة، نصف ضربة، ثم تدوير متكرر.
# بعد كل تدوير يجب أن تبقى الشاشة وأن يستمر الرسم وأن تبقى العملية نفسها.
# يعزل التجمّد فقط. حفظ الضربة واحتسابها مرة واحدة يحكم عليهما DeviceTest.
plain_rotation() {
  local spot before pid i n was="" is want="لوحة كتابة حرف"
  adb shell pm clear "$pkg" > /dev/null
  adb shell settings put system accelerometer_rotation 0
  adb shell settings put system user_rotation 0
  adb shell am start -W -n "$pkg/$act" > /dev/null
  sleep 3
  spot=$(center "ابدأ بحرف الباء")
  [ -n "$spot" ] || { echo "FAILED: لم يظهر زر البداية"; return 1; }
  # shellcheck disable=SC2086
  adb shell input tap $spot
  sleep 4
  pid=$(adb shell pidof "$pkg" | tr -d '\r')
  for i in $(seq 1 20); do
    if [ "$i" -eq 7 ]; then
      # إكمال الجسم ثم النقطة بزر المساعدة، ليتكرر التدوير والحرف مكتمل ومشهده يتحرك.
      for _ in 1 2; do
        spot=$(center "ساعدني في هذه الخطوة")
        [ -n "$spot" ] || { echo "FAILED: لم يظهر زر المساعدة"; return 1; }
        # shellcheck disable=SC2086
        adb shell input tap $spot
        sleep 1
      done
      want="مرة أخرى"
    fi
    spot=$(center "$want")
    [ -n "$spot" ] || { echo "FAILED: اختفى «$want» قبل التدوير $i"; return 1; }
    is=$(shape)
    # طلب التدوير وحده لا يكفي دليلًا: يجب أن ينقلب شكل النافذة منذ المحاولة السابقة.
    [ -n "$is" ] && [ "$is" != "$was" ] || { echo "FAILED: بقي الاتجاه «$is» قبل التدوير $i"; return 1; }
    was="$is"
    # shellcheck disable=SC2086
    [ "$i" -ge 7 ] || adb shell input swipe $spot ${spot% *} $((${spot#* } + 60)) 200
    adb shell settings put system user_rotation $((i % 2))
    sleep 1
    before=$(frames)
    sleep 2
    n=$(($(frames) - before))
    echo "plain rotation $i: from $was, frames in 2s = $n"
    if [ "$n" -lt 10 ] || [ "$(adb shell pidof "$pkg" | tr -d '\r')" != "$pid" ]; then
      explain_hang "تدوير التطبيق دون أداة اختبار، المحاولة $i" || true
      return 1
    fi
  done
  spot=$(center "$want")
  is=$(shape)
  [ -n "$spot" ] && [ "$is" != "$was" ] || { echo "FAILED: بعد آخر تدوير: الاتجاه «$is» والزر «$spot»"; return 1; }
  echo "PLAIN ROTATION OK, ended $is with «$want»"
}

suite=0
device_test device-out/instrumentation.txt 3 180 || suite=1
# قبل الحكم وقبل pm clear الذي يمسح اللقطات.
adb pull "/sdcard/Android/data/$pkg/files/shots" device-out/shots || true
adb logcat -d -s AndroidRuntime:E Fares:W > device-out/errors.txt

# يُنفَّذ حتى لو فشلت المجموعة أو علقت، فالمقارنة تفرّق بين عيب التطبيق وعيب الأداة.
plain=0
adb shell am force-stop "$pkg"
plain_rotation || plain=1
echo "suite=$suite plain=$plain (0 يعني نجاح)"
if [ $((suite + plain)) -ne 0 ]; then exit 1; fi

# الدوران أهم حالة لحفظ عمل الطفل، وعيوبه تتوقف على التوقيت، فيُكرر بما يكفي ليظهر.
for i in $(seq 1 16); do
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
