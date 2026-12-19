# ماشین‌حساب اقساط وام

اپلیکیشن اندرویدی فارسی برای محاسبه اقساط مساوی وام.

## فناوری‌ها
- Kotlin
- Jetpack Compose
- Material 3
- SharedPreferences برای نگهداری محاسبات ذخیره‌شده

## ساخت
پروژه با Android Gradle Plugin 8.8.2 و JDK 17 تنظیم شده است.
پس از فراهم بودن Gradle 8.10.2:
`gradle assembleDebug`

خروجی آزمایشی:
`app/build/outputs/apk/debug/app-debug.apk`

محاسبات بر اساس فرمول اقساط مساوی است و کارمزد، بیمه و هزینه‌های جانبی بانکی را شامل نمی‌شود.
