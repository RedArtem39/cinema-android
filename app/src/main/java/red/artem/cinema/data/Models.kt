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
)

@Serializable
data class OkResp(
    val success: Boolean = false,
)

@Serializable
data class ProgressReq(
    val filename: String,
    val time: Double,
    val duration: Double,
)

@Serializable
data class ErrorResp(
    val error: String = "",
)