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

/** HTTP-клиент к cinema-server. Ничего на сервере не меняет — только читает API. */
class CinemaApi(private val base: String) {

    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun url(path: String) =
        base.trimEnd('/') + path

    private suspend fun get(path: String): Response = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url(path)).get().build()).execute()
    }

    suspend fun movies(folder: String = ""): List<MovieItem> = withContext(Dispatchers.IO) {
        val q = if (folder.isNotEmpty()) "?folder=" + enc(folder) else ""
        get("/api/movies$q").use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw RuntimeException("HTTP ${resp.code}: $body")
            json.decodeFromString<List<MovieItem>>(body)
        }
    }

    suspend fun postProgress(filename: String, time: Double, duration: Double) {
        val payload = json.encodeToString(ProgressReq(filename, time, duration))
        val body = payload.toRequestBody("application/json".toMediaType())
        withContext(Dispatchers.IO) {
            client.newCall(
                Request.Builder().url(url("/api/progress")).post(body).build()
            ).execute().close()
        }
    }

    /** Готовый URL стрима для ExoPlayer (Range-запросы поддерживаются сервером). */
    fun streamUrl(filename: String): String = url("/api/stream/" + enc(filename))

    companion object {
        fun enc(s: String): String =
            URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    }
}