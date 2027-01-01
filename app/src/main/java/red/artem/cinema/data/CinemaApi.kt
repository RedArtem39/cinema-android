package red.artem.cinema.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** HTTP-клиент к cinema-server: читает библиотеку и отправляет точки просмотра. */
class CinemaApi(val base: String) {

    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        /** один общий HTTP-клиент на все экраны — без лишних пулов потоков */
        private val shared = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .build()

        /** поиск через yt-dlp занимает секунды, на слабом сервере — десятки секунд */
        private val slow = shared.newBuilder()
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .build()

        private const val MAX_FOLDERS = 60

        fun enc(s: String): String =
            URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    }

    private val client = shared

    private fun url(path: String) =
        base.trimEnd('/') + path

    private suspend fun get(path: String): Response = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url(path)).get().build()).execute()
    }

    /** Содержимое папки. Тайминги — свежие: с учётом ещё не доставленных на сервер. */
    suspend fun movies(folder: String = ""): List<MovieItem> = withContext(Dispatchers.IO) {
        val requestedAt = System.currentTimeMillis()
        val q = if (folder.isNotEmpty()) "?folder=" + enc(folder) else ""
        get("/api/movies$q").use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw RuntimeException("HTTP ${resp.code}: $body")
            ProgressStore.merge(base, json.decodeFromString(body), requestedAt)
        }
    }

    /**
     * Вызывается только из [ProgressStore]. Бросает исключение, если точку стоит отправить ещё раз.
     * @param ageMs сколько точка пролежала в очереди — новый сервер не даст ей затереть более свежую.
     */
    suspend fun postProgress(filename: String, time: Double, duration: Double, ageMs: Long) {
        val payload = json.encodeToString(ProgressReq(filename, time, duration, ageMs))
        val body = payload.toRequestBody("application/json".toMediaType())
        withContext(Dispatchers.IO) {
            client.newCall(
                Request.Builder().url(url("/api/progress")).post(body).build()
            ).execute().use { resp ->
                // 4xx повторять бессмысленно — запрос не станет правильнее
                if (resp.code >= 500) throw RuntimeException("HTTP ${resp.code}")
            }
        }
    }

    /** Все видео со всех папок — для поиска. */
    suspend fun allVideos(): List<MovieItem> {
        val result = mutableListOf<MovieItem>()
        val queue = ArrayDeque(listOf(""))
        var visited = 0
        while (queue.isNotEmpty() && visited++ < MAX_FOLDERS) {
            val folder = queue.removeFirst()
            for (item in movies(folder)) {
                if (item.type != "folder") result += item
                else queue += if (folder.isEmpty()) item.filename else "$folder/${item.filename}"
            }
        }
        return result
    }

    private suspend fun body(request: Request.Builder, http: OkHttpClient = client): String =
        withContext(Dispatchers.IO) {
            http.newCall(request.build()).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw RuntimeException("HTTP ${resp.code}")
                text
            }
        }

    private fun post(path: String, payload: String) =
        Request.Builder().url(url(path)).post(payload.toRequestBody("application/json".toMediaType()))

    suspend fun searchYoutube(query: String): List<YtVideo> {
        // старые версии сервера подставляют запрос в команду терминала — спецсимволы убираем
        val safe = query.replace(Regex("""["`$\\]"""), " ").trim()
        return json.decodeFromString<List<YtVideo>>(
            body(Request.Builder().url(url("/api/youtube/search?q=" + enc(safe))), slow)
        ).filter { it.url.startsWith("http") }
    }

    /** Скачать на сервер. @param maxHeight ограничение качества, null — лучшее из доступных. */
    suspend fun startDownload(videoUrl: String, title: String?, maxHeight: Int?) {
        val req = if (maxHeight == null) DownloadReq(videoUrl, "best", title = title)
        else DownloadReq(videoUrl, "video", "bestvideo[height<=$maxHeight]", title)
        body(post("/api/download", json.encodeToString(req)))
    }

    suspend fun downloads(): List<DownloadItem> =
        json.decodeFromString(body(Request.Builder().url(url("/api/downloads"))))

    suspend fun cancelDownload(id: String) {
        body(post("/api/download/cancel", json.encodeToString(CancelReq(id))))
    }

    /** Готовый URL стрима для ExoPlayer (Range-запросы поддерживаются сервером). */
    fun streamUrl(filename: String): String = url("/api/stream/" + enc(filename))
}
