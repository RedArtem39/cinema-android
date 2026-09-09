package red.artem.cinema.i18n

/** Язык интерфейса. Хранится в SharedPreferences ("cinema", ключ "lang"). */
enum class Lang(val code: String, val label: String) {
    RU("ru", "Русский"),
    EN("en", "English"),
    UK("uk", "Українська");

    companion object {
        fun byCode(code: String?): Lang =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: RU
    }
}

/** Словарь: язык → (ключ → строка). */
private val strings: Map<Lang, Map<String, String>> = mapOf(
    Lang.RU to mapOf(
        "appName" to "CINEMA",
        "settings" to "Настройки",
        "settingsTitle" to "НАСТРОЙКИ",
        "back" to "Назад",
        "library" to "Библиотека",
        "connect" to "ПОДКЛЮЧИТЬСЯ",
        "serverHint" to "адрес твоего сервера",
        "serverPlaceholder" to "IP:порт или http://…",
        "findServer" to "НАЙТИ СЕРВЕР В СЕТИ",
        "scanning" to "СКАНИРУЮ СЕТЬ…",
        "serversFound" to "НАЙДЕНО СЕРВЕРОВ:",
        "connectFailed" to "Не удалось подключиться:",
        "noServerFound" to "Ничего не найдено. Проверь, что сервер включён и ты в той же Wi-Fi сети.",
        "noNetwork" to "Не удалось определить сеть. Подключись к Wi-Fi.",
        "libraryEmpty" to "Библиотека пуста",
        "loadError" to "Ошибка загрузки",
        "watch" to "СМОТРЕТЬ",
        "resumeAt" to "продолжишь с",
        "description" to "ОПИСАНИЕ",
        "audioMode" to "Аудио режим",
        "connectHint" to "Wi-Fi · порт 5000 · анонимно",
        "language" to "ЯЗЫК",
        "done" to "ГОТОВО",
    ),
    Lang.EN to mapOf(
        "appName" to "CINEMA",
        "settings" to "Settings",
        "settingsTitle" to "SETTINGS",
        "back" to "Back",
        "library" to "Library",
        "connect" to "CONNECT",
        "serverHint" to "your server address",
        "serverPlaceholder" to "IP:port or http://…",
        "findServer" to "FIND SERVER ON NETWORK",
        "scanning" to "SCANNING NETWORK…",
        "serversFound" to "SERVERS FOUND:",
        "connectFailed" to "Connection failed:",
        "noServerFound" to "Nothing found. Make sure the server is on and you're on the same Wi-Fi.",
        "noNetwork" to "Couldn't detect network. Connect to Wi-Fi.",
        "libraryEmpty" to "Library is empty",
        "loadError" to "Load error",
        "watch" to "WATCH",
        "resumeAt" to "resume at",
        "description" to "DESCRIPTION",
        "audioMode" to "Audio mode",
        "connectHint" to "Wi-Fi · port 5000 · anonymous",
        "language" to "LANGUAGE",
        "done" to "DONE",
    ),
    Lang.UK to mapOf(
        "appName" to "CINEMA",
        "settings" to "Налаштування",
        "settingsTitle" to "НАЛАШТУВАННЯ",
        "back" to "Назад",
        "library" to "Бібліотека",
        "connect" to "ПІДКЛЮЧИТИСЯ",
        "serverHint" to "адрес твого сервера",
        "serverPlaceholder" to "IP:порт або http://…",
        "findServer" to "ЗНАЙТИ СЕРВЕР У МЕРЕЖІ",
        "scanning" to "СКАНУЮ МЕРЕЖУ…",
        "serversFound" to "ЗНАЙДЕНО СЕРВЕРІВ:",
        "connectFailed" to "Не вдалося підключитись:",
        "noServerFound" to "Нічого не знайдено. Перевір, що сервер увімкнено і ти в тій же Wi-Fi мережі.",
        "noNetwork" to "Не вдалося визначити мережу. Підключись до Wi-Fi.",
        "libraryEmpty" to "Бібліотека порожня",
        "loadError" to "Помилка завантаження",
        "watch" to "ДИВИТИСЯ",
        "resumeAt" to "продовжиш з",
        "description" to "ОПИС",
        "audioMode" to "Аудіо режим",
        "connectHint" to "Wi-Fi · порт 5000 · анонимно",
        "language" to "МОВА",
        "done" to "ГОТОВО",
    ),
)

/** Перевод ключа на нужный язык. Неизвестный ключ возвращается как есть. */
fun tr(lang: Lang, key: String): String =
    strings[lang]?.get(key) ?: key