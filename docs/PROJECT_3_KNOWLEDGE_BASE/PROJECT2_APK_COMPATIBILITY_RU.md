# PROJECT 2 — APK COMPATIBILITY AND BUILD EXPERIENCE
Дата переноса: 20.12.2026

## Подтверждённая среда Project 2
AndroidIDE: 2.7.1 ARM64
JDK: 17
Gradle: 8.9
AGP: 8.7.3
Kotlin: 2.0.21
Android SDK: 35
Build Tools: 34.0.4
ARM64 AAPT2: 35.0.2

## Совместимость AAPT2
Использовался ARM64-совместимый AAPT2.
Gradle property:
android.aapt2FromMavenOverride

SHA-256 AAPT2:
db737b3bbee99dd8a9e56108cc05d032597874d3f8ac557a69f3c5de5efaf57f

## Подтверждённый результат Project 2
assembleDebug успешно выполнен.
APK подписан, установлен и запущен.
Размер около 16 MiB.

SHA-256 APK Project 2:
1ba34c43807b2c0bad1b917deb84013ebf9bb176a74671c2853eab625da0d7d5

Эта контрольная сумма не относится к Project 3.

## Известные ошибки и решения
1. gradlew: Permission denied.
   Решение: bash ./gradlew ...

2. Проблема определения OpenGL ES.
   Исправление было выполнено в Project 2.
   Точные исходные параметры исправления требуют сверки с исходными материалами.

3. Проблемы доступа к файлам Winlator.
4. Ошибки установки ZIP/APK в Winlator.
5. Интеграция запуска Winlator осталась неподтверждённой.

## Правила переноса
Не копировать слепо конфигурацию Project 2.
Проверять ABI, SDK, зависимости, подпись, JNI и нативные библиотеки.
ARM64 AndroidIDE не доказывает автоматически, что APK
содержит только arm64-v8a.
Проверять фактическое содержимое APK через unzip -l.

## Недостающие сведения
Полные журналы ошибок Project 2 пока не восстановлены.
Нужна сверка с исходным архивом Project 2.
