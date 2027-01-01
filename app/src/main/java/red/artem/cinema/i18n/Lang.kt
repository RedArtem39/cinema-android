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

/** Словарь: ключ → строки в порядке RU, EN, UK. */
private val strings: Map<String, List<String>> = mapOf(
    "settings" to listOf("Настройки", "Settings", "Налаштування"),
    "back" to listOf("Назад", "Back", "Назад"),
    "library" to listOf("Библиотека", "Library", "Бібліотека"),
    "connect" to listOf("Подключиться", "Connect", "Підключитися"),
    "serverHint" to listOf("Твоё кино с твоего сервера", "Your movies from your server", "Твоє кіно з твого сервера"),
    "serverPlaceholder" to listOf("Адрес сервера", "Server address", "Адреса сервера"),
    "findServer" to listOf("Найти в сети", "Find on network", "Знайти в мережі"),
    "scanning" to listOf("Ищу…", "Searching…", "Шукаю…"),
    "serversFound" to listOf("Найденные серверы", "Servers found", "Знайдені сервери"),
    "connectFailed" to listOf("Не удалось подключиться", "Connection failed", "Не вдалося підключитись"),
    "noServerFound" to listOf(
        "Ничего не найдено. Проверь, что сервер включён и ты в той же Wi-Fi сети.",
        "Nothing found. Make sure the server is on and you're on the same Wi-Fi.",
        "Нічого не знайдено. Перевір, що сервер увімкнено і ти в тій же Wi-Fi мережі.",
    ),
    "noNetwork" to listOf(
        "Не удалось определить сеть. Подключись к Wi-Fi.",
        "Couldn't detect network. Connect to Wi-Fi.",
        "Не вдалося визначити мережу. Підключись до Wi-Fi.",
    ),
    "libraryEmpty" to listOf("Здесь пока пусто", "Nothing here yet", "Тут поки порожньо"),
    "loadError" to listOf("Сервер не отвечает", "Server isn't responding", "Сервер не відповідає"),
    "retry" to listOf("Повторить", "Retry", "Повторити"),
    "continueWatching" to listOf("Продолжить просмотр", "Continue watching", "Продовжити перегляд"),
    "allItems" to listOf("Всё", "Everything", "Усе"),
    "watch" to listOf("Смотреть", "Watch", "Дивитися"),
    "resume" to listOf("Продолжить", "Resume", "Продовжити"),
    "fromStart" to listOf("Сначала", "From start", "Спочатку"),
    "left" to listOf("осталось", "left", "лишилось"),
    "watched" to listOf("Просмотрено", "Watched", "Переглянуто"),
    "description" to listOf("Описание", "Description", "Опис"),
    "audioMode" to listOf("Аудиорежим", "Audio mode", "Аудіорежим"),
    "playError" to listOf("Не удалось воспроизвести", "Couldn't play this", "Не вдалося відтворити"),
    "language" to listOf("Язык", "Language", "Мова"),
    "theme" to listOf("Тема", "Theme", "Тема"),
    "themeSystem" to listOf("Как в системе", "System", "Як у системі"),
    "themeLight" to listOf("Светлая", "Light", "Світла"),
    "themeDark" to listOf("Тёмная", "Dark", "Темна"),
    "dynamicColor" to listOf("Цвета обоев", "Wallpaper colors", "Кольори шпалер"),
    "play" to listOf("Играть", "Play", "Грати"),
    "pause" to listOf("Пауза", "Pause", "Пауза"),
    "rewind" to listOf("Назад на 10 секунд", "Back 10 seconds", "Назад на 10 секунд"),
    "forward" to listOf("Вперёд на 10 секунд", "Forward 10 seconds", "Вперед на 10 секунд"),
    "mute" to listOf("Звук", "Sound", "Звук"),
    "repeat" to listOf("Повтор", "Repeat", "Повтор"),
    "speed" to listOf("Скорость", "Speed", "Швидкість"),
    "position" to listOf("Перемотка", "Seek", "Перемотування"),
    "search" to listOf("Поиск", "Search", "Пошук"),
    "searchHint" to listOf("Название или ссылка", "Title or link", "Назва або посилання"),
    "searchEmpty" to listOf("Найди в библиотеке или на YouTube", "Search your library or YouTube", "Шукай у бібліотеці або на YouTube"),
    "inLibrary" to listOf("В библиотеке", "In your library", "У бібліотеці"),
    "searchYoutube" to listOf("Искать на YouTube", "Search YouTube", "Шукати на YouTube"),
    "downloadLink" to listOf("Скачать по ссылке", "Download this link", "Завантажити за посиланням"),
    "nothingFound" to listOf("Ничего не нашлось", "Nothing found", "Нічого не знайдено"),
    "searchFailed" to listOf("Поиск не удался", "Search failed", "Пошук не вдався"),
    "download" to listOf("Скачать", "Download", "Завантажити"),
    "downloads" to listOf("Скачивается на сервер", "Downloading to server", "Завантажується на сервер"),
    "downloadStarted" to listOf("Загрузка началась", "Download started", "Завантаження почалось"),
    "downloadFailed" to listOf("Не удалось начать загрузку", "Couldn't start download", "Не вдалося почати завантаження"),
    "cancel" to listOf("Отменить", "Cancel", "Скасувати"),
    "clear" to listOf("Очистить", "Clear", "Очистити"),
    "qualityMax" to listOf("Макс.", "Max", "Макс."),
    "close" to listOf("Закрыть", "Close", "Закрити"),
)

/** Перевод ключа на нужный язык. Неизвестный ключ возвращается как есть. */
fun tr(lang: Lang, key: String): String = strings[key]?.get(lang.ordinal) ?: key
