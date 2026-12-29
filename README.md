# Pixel Stars OLED

Минималистичные живые обои для Android на Kotlin, WallpaperService и Canvas.
Фон — истинный #000000, обновление около 15 FPS.
Часть звёзд мерцает, часть медленно движется, параллакс следует за наклоном телефона.
Сторонних библиотек нет.

## Сборка в Android Studio

1. Клонируйте репозиторий и откройте его корневую папку в Android Studio.
2. Дождитесь синхронизации Gradle.
3. Выберите `Build > Build Bundle(s) / APK(s) > Build APK(s)`.
4. Установите `app/build/outputs/apk/debug/app-debug.apk` через adb или вручную.
5. На телефоне откройте `Обои и стиль > Живые обои > Pixel Stars OLED`.

## Сборка через GitHub Actions

1. Откройте вкладку `Actions` и выберите workflow `Build debug APK`.
2. Дождитесь завершения сборки.
3. Скачайте артефакт `pixel-stars-debug-apk`; внутри находится `app-debug.apk`.
4. Установите APK на телефон и выберите `Pixel Stars OLED` в живых обоях.

## Подписанная release-сборка

1. Создайте keystore локально и закодируйте его в base64.
2. В GitHub откройте `Settings > Secrets and variables > Actions` и добавьте секреты:
   - `RELEASE_KEYSTORE_BASE64`
   - `RELEASE_STORE_PASSWORD`
   - `RELEASE_KEY_ALIAS`
   - `RELEASE_KEY_PASSWORD`
3. Запустите workflow `Build release APK` вручную.
4. Скачайте артефакт `pixel-stars-release-apk`; внутри находится подписанный `app-release.apk`.

Не отправляйте keystore и пароли в чат и не добавляйте их в репозиторий.

minSdk: Android 8.0 (API 26). Локальная сборка в песочнице не выполнялась, потому что там нет Android SDK.
