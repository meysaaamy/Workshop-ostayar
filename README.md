# استایار (Stayar) v3.0.0 — نسخهٔ اندروید

نرم‌افزار حسابداری/دفترچهٔ کارگاه «اوستاغلام» برای اندروید (Kotlin + Jetpack Compose + Room).
این مخزن شامل همهٔ فایل‌های لازم برای ساخت پروژه است.

## پیش‌نیازها

- **JDK 21** (مثلاً Temurin 21) — پروژه با `JavaVersion.VERSION_21` و `jvmToolchain(21)` تنظیم شده است.
- **Android SDK** با:
  - Platform `android-36` (`compileSdk = 36`)
  - Build-Tools `36.0.0`
  - Platform-Tools
- Gradle لازم نیست نصب باشد؛ **Gradle Wrapper** (`gradlew` / `gradlew.bat`) نسخهٔ `9.3.1` را در اولین اجرا دانلود می‌کند.
- مسیر Android SDK یکی از دو راه:
  - متغیر محیطی `ANDROID_HOME` (یا `ANDROID_SDK_ROOT`) تنظیم شود، یا
  - فایل `local.properties` در ریشهٔ پروژه ساخته شود: `sdk.dir=/path/to/Android/Sdk` (ویندوز: `sdk.dir=C\:\\Android\\Sdk`). این فایل در `.gitignore` است و نباید Commit شود.

## ساخت پروژه

```bash
# ویندوز
gradlew.bat :app:assembleDebug
gradlew.bat :app:assembleRelease

# لینوکس / مک
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

خروجی‌ها:
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release (R8 + shrinkResources): `app/build/outputs/apk/release/app-release.apk`

نسخهٔ Release با `isMinifyEnabled = true`، `isShrinkResources = true` و `proguard-rules.pro` ساخته می‌شود.
اگر در اولین اجرا وابستگی‌ها دانلود شوند، به اینترنت نیاز است؛ پس از آن می‌توان از `--offline` استفاده کرد.

## تست‌ها

```bash
gradlew.bat :domain:test :data:testDebugUnitTest :app:testDebugUnitTest
```

- `:domain` تست‌های خالص JVM (ریاضیات مالی، تقویم شمسی، هم‌ارزی golden) — بدون اندروید.
- `:data` تست‌های Room/مهاجرت اسکیما و بکاپ رمزنگاری‌شده (PBKDF2 + AES-256-GCM؛ ممکن است چند دقیقه طول بکشد).
- `:app` تست‌های Robolectric برای UI/ViewModel.

## امضای نسخه‌ها

فایل `debug.keystore` در ریشهٔ مخزن قرار دارد و در `app/build.gradle.kts` برای هر دو بیلد `debug` و `release` استفاده می‌شود:

| فیلد | مقدار |
|---|---|
| Keystore | `debug.keystore` (JKS) |
| Store / Key password | `android` |
| Key alias | `androiddebugkey` |

این کلید فقط یک کلید **debug** برای تست و ساخت محلی است؛ برای انتشار در Google Play باید کلید انتشار اختصاصی خودتان را جایگزین کنید.

## ساختار ماژول‌ها

| مسیر | توضیح |
|---|---|
| `domain/` | ماژول Kotlin/JVM خالص: موتور محاسبات مالی دقیق (بدون `Float`/`Double`)، تقویم جلالی، دستمزد، حضور، بکاپ JSON. |
| `data/` | ماژول Room (نسخهٔ اسکیما ۶)، Repository، DataStore، ذخیره‌سازی پیوست‌ها، بکاپ رمزنگاری‌شده و CSV. اسکیمای Room در `data/schemas/com.workshop.ledger.data.StayarDatabase/` (فایل‌های `3.json` تا `6.json`) نگهداری می‌شود و باید Commit بماند. |
| `app/` | اپلیکیشن Compose (UI فارسی راست‌چین)، ViewModel، ناوبری، تم، خروجی PDF/CSV، پروفایل‌های ART. |

## پروفایل‌های Baseline و Startup (ART)

- `app/src/main/baseline-prof.txt` و `app/src/main/startup-prof.txt` از اجرای واقعی اپ استخراج شده‌اند و در بیلد Release با R8 ادغام/بازنویسی می‌شوند و به‌صورت `assets/dexopt/baseline.prof` در APK قرار می‌گیرند.
- نکتهٔ مهم برای تست اثر پروفایل روی دستگاه/شبیه‌ساز: نصب ساده با `adb install` معمولاً `compilerFilter=verify` می‌ماند. برای فعال شدن واقعی AOT مبتنی بر پروفایل، یک بار اپ را اجرا کنید تا `primary.prof` ساخته شود و سپس:
  ```bash
  adb shell cmd package compile -m speed-profile -f com.workshop.ledger
  adb shell dumpsys package com.workshop.ledger | grep compilerFilter
  ```
  در گوشی واقعی، `androidx.profileinstaller` (که در وابستگی‌ها هست) و Background Dexopt این کار را خودکار انجام می‌دهند.

## CI

ورک‌فلو `.github/workflows/android-build.yml` در هر Push روی `main` و Pull Request تست‌های واحد و `:app:assembleDebug` را روی JDK 21 اجرا می‌کند.

## پوشه‌های نسخهٔ قدیمی

پوشه‌های `docs/`، `parity/` و فایل‌های `Stayar-v1_16.apk` / `Stayar-v1_16.zip` مربوط به نسخهٔ اولیهٔ (v1) بازنویسی هستند و برای بیلد نسخهٔ فعلی (v3.0.0) استفاده نمی‌شوند؛ برای حفظ تاریخچه در مخزن باقی مانده‌اند.
