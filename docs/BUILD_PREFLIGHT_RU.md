# Предварительная проверка сборки — этап 39

## Зафиксированный профиль
- AndroidIDE 2.7.1; Samsung Galaxy A16 5G; ARM64.
- JDK 17 (проверенный профиль Project 2).
- Gradle Wrapper 8.9; Android Gradle Plugin 8.7.3.
- Kotlin 2.0.21; compileSdk/targetSdk 35; minSdk 26.
- Build Tools 35.x; для ARM64 AAPT2 override использовать только если среда AndroidIDE действительно требует его, как в Project 2.
- NDK/CMake потребуются при включении реального нативного llama.cpp. Сейчас JNI-контракт есть, полноценный native runtime не включён.

## Проверка перед сборкой
Из корня проекта запустить:

```bash
bash ./scripts-pva-preflight.sh
```

Затем проверить версию wrapper:

```bash
bash ./gradlew --version
```

Первая команда wrapper может потребовать загрузку Gradle 8.9 и подключения к сети. Не подменять ошибку загрузки сообщением об успешной сборке.

## Первая сборка в AndroidIDE
1. Распаковать ZIP в отдельную папку `PVA_AI_Assistant_Project3_v1.2.7`.
2. Открыть именно корневую папку с `settings.gradle.kts`.
3. Выбрать JDK 17 и SDK Platform 35; дождаться разрешения зависимостей.
4. Выполнить `bash ./gradlew --no-daemon assembleDebug` (или эквивалентную задачу AndroidIDE).
5. При успехе проверить `app/build/outputs/apk/debug/app-debug.apk`.
6. Проверить подпись: `apksigner verify --verbose app/build/outputs/apk/debug/app-debug.apk`.
7. Установить на Galaxy A16 5G и пройти `docs/PHONE_TEST_CHECKLIST_RU.md`.

## Termux
Termux — вспомогательная среда для проверки файлов, контрольных сумм, распаковки, Git и журналов. Основную первую Android-сборку выполняем в AndroidIDE по проверенному профилю Project 2. Не считать наличие Termux равным наличию Android SDK/NDK.

## Если сборка не проходит
Сохранить полный вывод Gradle, выполнить `bash ./gradlew --stacktrace --info assembleDebug`, проверить JDK/SDK/Build Tools и устранять первую первопричину. Не удалять исходные файлы и не менять версии сразу несколькими пакетами.
