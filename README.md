# Cinema — Android-клиент

Android-приложение для стриминга с локального [Cinema-сервера](https://github.com/artembabenko259-ai/cinema-server).

- **Kotlin + Compose** (Android UI toolkit) + Media3 (ExoPlayer)
- Стриминг видео/аудио с локального сервера по Wi-Fi
- Аудио-режим, фоновое воспроизведение, перемотка, скорость, повтор
- Плеер — копия веб-плеера Cinema-сервера

## Сборка

```bash
gradle assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Нужен Android SDK + JDK 21.

## Установка на телефон

```bash
adb install -r cinema.apk
```

или скачать APK из [Releases](https://github.com/RedArtem39/cinema-android/releases).

## Версии

- `v0.6.7` — мгновенный выход из плеера, фикс фонового воспроизведения, прогресс не теряется

## Лицензия

GPLv3 — см. [LICENSE](LICENSE).