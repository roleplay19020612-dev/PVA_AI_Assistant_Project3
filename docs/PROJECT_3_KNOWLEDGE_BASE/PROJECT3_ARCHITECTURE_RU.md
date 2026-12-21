# PROJECT 3 — ARCHITECTURE AND CONFIGURATION

Проект: PVA_AI_Assistant_Project3_v1.2.7

## Android configuration
AGP: 8.7.3
Kotlin: 2.0.21
Java: 17
compileSdk: 35
targetSdk: 35
minSdk: 26
versionCode: 19
versionName: 1.2.7-dev

## Native runtime requirements
ABI: arm64-v8a
NDK: 27.1.12297006
CMake: 3.22.1
llama.cpp: b4510
JNI library: pva_llama_jni

ВНИМАНИЕ:
Это требования архитектуры, а не доказательство готовности.
В предыдущей проверке NDK/CMake/Ninja/clang++ не были
найдены в проверенных стандартных каталогах и PATH.
Работающий JNI и GGUF inference не подтверждены.

## Intelligence architecture
KnowledgeStore:
- локальные знания загружаются через all();
- передаются в ReasoningEngine.assess();
- ручное сохранение через save(title, body);
- документы можно сохранять с источником document:<имя>;
- автоматическое извлечение из личных сообщений не подтверждено;
- автоматическое обучение весов модели не реализовано/не подтверждено.

UnavailableInferenceEngine ранее обнаружен как заглушка.
Импорт GGUF не доказывает загрузку модели и генерацию ответов.

## Document pipeline
FileTypeDetector:
- DOCX/XLSX/PPTX -> OfficeDocumentReader
- TEXT/CSV/RTF -> FileContentReader
- ZIP -> отдельная ветка
- сохранение -> FileVault.importFile

PDF/OCR/ImageOcrReader/DocumentSearchIndex
не обнаружены в проверенной цепочке MainActivity.
Это не доказательство их отсутствия во всём проекте.

## KnowledgeStore limitations
- не обнаружены миграции после схемы версии 1;
- не подтверждены редактирование и удаление одной записи;
- ограничение размера записи не установлено;
- отдельные тесты не обнаружены в проверенной выборке.

Перед изменениями создавать резервную копию.
