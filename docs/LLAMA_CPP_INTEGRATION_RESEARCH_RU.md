# Исследование интеграции llama.cpp для PVA

Дата исследования: 20.12.2026.

## Вывод
Официальный репозиторий `ggml-org/llama.cpp` содержит Android GUI пример `examples/llama.android`. В нём есть Kotlin `InferenceEngine`, потоковая генерация через `Flow`, состояния движка, GGUF metadata reader и JNI/C++ bridge. Это наиболее подходящая основа для PVA по формату модели и ARM64.

Официальная Android-документация: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
Исходный пример: https://github.com/ggml-org/llama.cpp/tree/master/examples/llama.android

## Совместимость, которую нельзя игнорировать
Проверенная на дату исследования версия upstream-примера использует compileSdk 36, minSdk 33, NDK 29.0.13113456 и CMake 3.31.6. PVA baseline сейчас compileSdk 35, minSdk 26 и AGP 8.7.3/Kotlin 2.0.21. Поэтому копировать upstream-модуль целиком без адаптации нельзя: могут конфликтовать Android Gradle Plugin, Kotlin, SDK, NDK, CMake и минимальная версия Android.

Официальная документация для NDK arm64-v8a рекомендует portable cross-build с `GGML_NATIVE=OFF`, `GGML_OPENMP=OFF`, `GGML_LLAMAFILE=OFF`, `LLAMA_OPENSSL=OFF`; для ARM KleidiAI предусмотрен отдельный флаг в актуальном build guide. Не задавать глобальный `-march` без подтверждённой причины.

## Что следует реализовать дальше
1. Получить точную версию NDK/CMake, доступную в AndroidIDE на устройстве.
2. Зафиксировать конкретный commit llama.cpp и лицензионные notices.
3. Адаптировать JNI bridge под PVA namespace и модельный lifecycle.
4. Установить реалистичный context length и число потоков по фактической RAM/SoC, а не копировать 8192/4 потока из демонстрационного примера.
5. Подключить GGUF metadata parsing и `ContentResolver`/private-file workflow.
6. Провести нагрузочный тест на телефоне, отслеживая память, температуру, скорость и аварийные завершения.

## Ограничения
Текущая PVA версия только импортирует и валидирует GGUF заголовок. Она не читает полную metadata GGUF, не загружает модель и не генерирует токены. Не заявлять локальный ИИ готовым до сборки JNI-библиотеки и реального теста на устройстве.
