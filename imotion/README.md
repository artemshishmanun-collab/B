# iMotion

[![Build iMotion APK](../../actions/workflows/imotion-build.yml/badge.svg)](../../actions/workflows/imotion-build.yml)

**iMotion** — Android-приложение с панелью настроек и заготовкой LSPosed-модуля. Интерфейс поддерживает **5 языков: русский, English, Deutsch, Français и Español**. Нажатие на переключатель языка циклически меняет язык.

> **Текущий статус:** это безопасная базовая версия интерфейса и модуля, а не готовый системный движок анимаций. Переключатель, скорость и стиль сохраняются локально, но пока не меняют системные переходы. Системные процессы не входят в scope.

## Скриншоты интерфейса

Это **концептуальные макеты**, а не фотографии запущенного приложения.

| Русский | English |
|---|---|
| ![iMotion RU](docs/screenshots/imotion-ru.svg) | ![iMotion EN](docs/screenshots/imotion-en.svg) |

## Возможности
- Одна APK: Android-панель и LSPosed metadata.
- RU / EN / DE / FR / ES.
- Локальное сохранение включения, скорости и стиля.
- Диагностический код с копированием в буфер обмена.
- Ограниченный scope: только `app.imotion`, без SystemUI и system_server.

## APK и исходники
- Открой [последний workflow](../../actions/workflows/imotion-build.yml) и скачай артефакт **iMotion-release**: внутри APK и ZIP исходников.
- Исходники также находятся в этой папке репозитория.
- При публикации тега `v*` workflow автоматически создаст GitHub Release с APK и ZIP исходников.

## Сборка
Требования: JDK 17, Gradle 8.13, Android SDK Platform 36, Build Tools 36.0.0.

```bash
cd imotion
gradle --no-daemon assembleDebug
```

## Безопасность
LSPosed загружает код внутрь процессов Android. Неудачный hook может вызвать сбой приложения или системы даже без изменения системного раздела. Поэтому текущий scope ограничен самим iMotion. Системные процессы нельзя включать до отдельной проверки на конкретной версии One UI.

## Стек
- Android Gradle Plugin 8.13.2
- Gradle 8.13 / Java 17
- compileSdk 36 / targetSdk 35
- libxposed API 102
