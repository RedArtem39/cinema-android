package red.artem.cinema.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Точка просмотра, которая ещё не подтверждена сервером (или подтверждена только что). */
@Serializable
data class LocalProgress(
    val server: String,
    val filename: String,
    val time: Double,
    val duration: Double,
    val savedAt: Long,
    val pending: Boolean = true,
)

/**
 * Единственное место, через которое тайминги уходят на сервер.
 *
 * Точка сначала пишется на диск телефона, потом отправляется. Если сервер
 * недоступен — остаётся в очереди и уходит, когда связь вернётся (в том числе
 * после перезапуска приложения). Пока она не доставлена, [merge] показывает
 * её поверх устаревших данных сервера.
 */
object ProgressStore {
    private const val RETRY_MIN_MS = 3_000L
    private const val RETRY_MAX_MS = 60_000L

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val entries = LinkedHashMap<String, LocalProgress>()
    private lateinit var prefs: SharedPreferences

    private fun key(server: String, filename: String) = "$server|$filename"

    fun init(context: Context) {
        prefs = context.getSharedPreferences("progress_queue", Context.MODE_PRIVATE)
        synchronized(entries) {
            prefs.all.forEach { (k, v) ->
                runCatching { entries[k] = json.decodeFromString<LocalProgress>(v as String) }
            }
        }
        scope.launch { sendLoop() }
        wake.trySend(Unit)
    }

    fun save(server: String, filename: String, time: Double, duration: Double) {
        val base = server.trimEnd('/')
        val entry = LocalProgress(base, filename, time, duration, System.currentTimeMillis())
        synchronized(entries) { entries[key(base, filename)] = entry }
        prefs.edit().putString(key(base, filename), json.encodeToString(entry)).apply()
        wake.trySend(Unit)
    }

    /**
     * Накладывает локальные точки на ответ сервера.
     * @param requestedAt когда ушёл запрос: всё, что сохранено позже, сервер мог ещё не знать.
     */
    fun merge(server: String, items: List<MovieItem>, requestedAt: Long): List<MovieItem> {
        val base = server.trimEnd('/')
        return synchronized(entries) {
            items.map { item ->
                val local = entries[key(base, item.filename)]
                if (local != null && (local.pending || local.savedAt >= requestedAt)) {
                    item.copy(progress = Progress(local.time, local.duration, local.savedAt))
                } else {
                    item
                }
            }
        }
    }

    /** Одна отправка за раз: более старая точка не может обогнать более новую. */
    private suspend fun sendLoop() {
        var backoff = RETRY_MIN_MS
        for (signal in wake) {
            while (true) {
                val batch = synchronized(entries) { entries.values.filter { it.pending } }
                if (batch.isEmpty()) break
                var failed = false
                for (entry in batch) {
                    val delivered = runCatching {
                        CinemaApi(entry.server).postProgress(
                            entry.filename, entry.time, entry.duration,
                            ageMs = (System.currentTimeMillis() - entry.savedAt).coerceAtLeast(0),
                        )
                    }.isSuccess
                    if (delivered) markSent(entry) else failed = true
                }
                if (failed) {
                    // новая точка будит раньше таймера
                    withTimeoutOrNull(backoff) { wake.receive() }
                    backoff = (backoff * 2).coerceAtMost(RETRY_MAX_MS)
                } else {
                    backoff = RETRY_MIN_MS
                }
            }
        }
    }

    private fun markSent(entry: LocalProgress) {
        val k = key(entry.server, entry.filename)
        synchronized(entries) {
            // пока отправляли, могла появиться точка новее — её не трогаем
            if (entries[k] !== entry) return
            entries[k] = entry.copy(pending = false)
            prefs.edit().remove(k).apply()
        }
    }
}
