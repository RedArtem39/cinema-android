package red.artem.cinema.data

import kotlinx.serialization.Serializable

/** Элемент библиотеки: папка или видео (контракт /api/movies). */
@Serializable
data class MovieItem(
    val type: String,          // "folder" | "video"
    val id: String,
    val title: String,
    val filename: String,
    val poster: String = "",
    val synopsis: String = "",
    val uploader: String = "",
    val progress: Progress? = null,
    val episode: Int? = null,
    val episodeSource: String? = null,
)

@Serializable
data class Progress(
    val time: Double = 0.0,
    val duration: Double = 0.0,
    val updatedAt: Long = 0,   // отдаёт только обновлённый сервер
) {
    val fraction: Float
        get() = if (duration > 0) (time / duration).toFloat().coerceIn(0f, 1f) else 0f

    /** Досмотрено: осталось меньше 10 секунд (то же правило, что в веб-плеере). */
    val finished: Boolean
        get() = duration > 0 && time >= duration - END_MARGIN_SEC

    val started: Boolean
        get() = duration > 0 && time > 0

    /** Откуда продолжать. Досмотренное начинается сначала. */
    val resumeSec: Double
        get() = if (started && !finished) time else 0.0

    private companion object {
        const val END_MARGIN_SEC = 10.0
    }
}

@Serializable
data class OkResp(
    val success: Boolean = false,
)

@Serializable
data class ProgressReq(
    val filename: String,
    val time: Double,
    val duration: Double,
    val ageMs: Long,
)

@Serializable
data class ErrorResp(
    val error: String = "",
)

/** Ролик из поиска по YouTube (то, что отдаёт yt-dlp, лишнее опущено). */
@Serializable
data class YtVideo(
    val id: String = "",
    val url: String = "",
    val title: String? = null,
    val channel: String? = null,
    val duration: Double? = null,
    val thumbnails: List<YtThumb>? = null,
)

@Serializable
data class YtThumb(val url: String = "")

@Serializable
data class DownloadReq(
    val url: String,
    val type: String,
    @kotlinx.serialization.SerialName("format_id") val formatId: String? = null,
    val title: String? = null,
)

@Serializable
data class CancelReq(val downloadId: String)

/** Загрузка, которая сейчас идёт на сервере. */
@Serializable
data class DownloadItem(
    val id: String,
    val title: String = "",
    val url: String? = null,
    val progress: String = "",
    val speed: String? = null,
) {
    /** "45.0%" у yt-dlp, "Серия 2/12 (16%)" у аниме. null — ещё неизвестно. */
    val fraction: Float?
        get() = Regex("""([\d.]+)%""").find(progress)?.groupValues?.get(1)?.toFloatOrNull()
            ?.takeIf { it > 0f }?.let { (it / 100f).coerceIn(0f, 1f) }
}
