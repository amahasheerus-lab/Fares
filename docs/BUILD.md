# البناء والتثبيت

## تثبيت نسخة التجربة على جهاز أندرويد

1. نزّل `huroof-fares-packages` من آخر تشغيل ناجح لـ«Android» في تبويب Actions، وفك الضغط.
2. قارن بصمة ملف `...-demo.apk` بما في `SHA256SUMS.txt`:
   - Windows PowerShell: `Get-FileHash .\اسم-الملف.apk -Algorithm SHA256`
   - macOS أو Linux: `sha256sum اسم-الملف.apk` أو `shasum -a 256 اسم-الملف.apk`
3. فعّل تصحيح USB على جهاز اختبار تملكه، وصِله بالكمبيوتر، ثم نفّذ `adb install -r اسم-الملف.apk`.
4. أوقف تصحيح USB بعد الاختبار.

الحد الأدنى Android 8.0 (API 26). اسم حزمة التجربة ينتهي بـ`.demo`، فتُثبَّت بجانب نسخة المتجر مستقبلًا دون تعارض، ولا ينتقل تقدّمها إليها. نسخة التجربة موقعة بمفتاح تطوير مؤقت يختلف بين جهاز بناء وآخر. إذا رفض الجهاز التحديث بسبب اختلاف التوقيع فاحذف النسخة القديمة أولًا، وسيُحذف تقدّمها.

ملف `...-UNSIGNED.aab` للمتجر فقط ولا يُثبَّت مباشرة.

## البناء من المصدر

المتطلبات: JDK 21، وAndroid SDK Platform 36 وBuild-Tools 36.0.0. أسهل طريق هو Android Studio الحديث، افتح المجلد وانتظر المزامنة.

| المهمة | macOS / Linux | Windows |
|---|---|---|
| اختبارات المحرك | `./gradlew :engine:test` | `gradlew.bat :engine:test` |
| اختبارات الواجهة | `./gradlew :app:testDemoDebugUnitTest` | `gradlew.bat :app:testDemoDebugUnitTest` |
| لقطات الشاشة | `./gradlew :app:recordRoborazziDemoDebug` | `gradlew.bat :app:recordRoborazziDemoDebug` |
| الفحص | `./gradlew :app:lintDemoDebug :app:lintStoreDebug` | `gradlew.bat :app:lintDemoDebug :app:lintStoreDebug` |
| نسخة التجربة | `./gradlew :app:assembleDemoDebug` | `gradlew.bat :app:assembleDemoDebug` |
| حزمة المتجر غير الموقعة | `./gradlew :app:bundleStoreRelease` | `gradlew.bat :app:bundleStoreRelease` |

إن لم يجد Gradle حزمة SDK فأنشئ ملف `local.properties` فيه `sdk.dir=` ومسارها. الملف مستثنى من Git. على Linux مع أسماء اختبارات عربية اضبط `LC_ALL=C.UTF-8`.

## توقيع نسخة المتجر

التوقيع على جهاز المالك فقط: Android Studio ← Build ← Generate Signed App Bundle ← النسخة `storeRelease`. احفظ المفتاح ونسخته الاحتياطية خارج Git، ولا ترسل كلمة السر في محادثة.

## إعادة توليد المواد

- الرسوم: `python3 tools/svg2vd.py` بعد تعديل `art/`، والفحص `--check`.
- نص الصوت: `python3 tools/voice_script.py` بعد تعديل `content/lessons.csv`.
- الصوت: راجع أول `tools/voice_build.py`. التوليد لا يعطي ملفات متطابقة في كل مرة، والمعتمد هو المقاطع المحفوظة في المستودع.
