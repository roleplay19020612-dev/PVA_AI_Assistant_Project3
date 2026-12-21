# Опыт сборки Android APK — Project №2
Дата восстановления: 20.12.2026

## 1. Подтверждённая среда
- AndroidIDE 2.7.1 ARM64
- JDK 17
- Gradle 8.9
- Android Gradle Plugin 8.7.3
- Kotlin 2.0.21
- Android SDK 35
- Build Tools 34.0.4
- ARM64 AAPT2 35.0.2

## 2. Решение проблемы AAPT2
Использовался ARM64-совместимый AAPT2.
Настройка:
android.aapt2FromMavenOverride

SHA-256 AAPT2:
db737b3bbee99dd8a9e56108cc05d032597874d3f8ac557a69f3c5de5efaf57f

## 3. Исправленные проблемы
- gradlew: Permission denied.
  Решение: запускать через bash.
- Проблема определения OpenGL ES.
  Исправление подтверждено в Project 2.
- Проблемы доступа к файлам Winlator.
- Ошибки установки ZIP/APK в Winlator.
- Интеграция запуска Winlator осталась неподтверждённой.

## 4. Подтверждённый результат
- assembleDebug — успешно.
- APK подписан.
- APK установлен.
- APK запущен.
- Размер около 16 MiB.

SHA-256 APK:
1ba34c43807b2c0bad1b917deb84013ebf9bb176a74671c2853eab625da0d7d5

## 5. Диагностические команды
bash ./gradlew --version
sha256sum app/build/outputs/apk/debug/app-debug.apk
grep -R "aapt2FromMavenOverride" .

## 6. Ограничения переноса
Это восстановленные подтверждённые сведения из Project 2.
Полные журналы ошибок и исходный пакет Project 2
не включены в эту запись.
Настройки необходимо повторно проверить в Project 3.
