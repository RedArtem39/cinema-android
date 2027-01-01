# Cinema — Android-клиент

Android-приложение для стриминга с локального [Cinema-сервера](https://github.com/artembabenko259-ai/cinema-server).

- **Kotlin + Compose** (Android UI toolkit) + Media3 (ExoPlayer)
- Стриминг видео/аудио с локального сервера по Wi-Fi
- Аудио-режим, фоновое воспроизведение, перемотка, скорость, повтор
- Плеер — копия веб-плеера Cinema-сервера

## Сборка

```bash
./gradlew assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Нужен Android SDK + JDK 21.

## Установка на телефон

```bash
adb install -r cinema.apk
```

или скачать APK из [Releases](https://github.com/RedArtem39/cinema-android/releases).

## Версии

- `v1.2` — Material 3 Expressive, надёжное сохранение таймингов (в том числе без связи), поиск и загрузка с YouTube на сервер, новый плеер
- `v0.6.7` — мгновенный выход из плеера, фикс фонового воспроизведения, прогресс не теряется

## Лицензия

GPLv3 — см. [LICENSE](LICENSE).