package red.artem.cinema

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import red.artem.cinema.data.ProgressStore
import kotlin.math.abs

/**
 * Фоновый плеер. Живёт в сервисе, поэтому звук продолжает играть,
 * когда приложение свёрнуто или экран выключен. Уведомление с
 * контролами позволяет управлять (пауза/плей) и вернуться в приложение.
 *
 * Он же сохраняет точку просмотра: экран плеера может быть закрыт или
 * свёрнут, а сервис знает позицию всегда.
 *
 * Всё создание обёрнуто в try/catch: если система не даёт поднять
 * сессию (старое Android, нет прав) — сервис просто не работает,
 * но приложение не падает.
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var progressSaver: ProgressSaver? = null

    override fun onCreate() {
        try {
            super.onCreate()
            val player = ExoPlayer.Builder(this).build().apply {
                try {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(0) // USAGE_UNKNOWN — без запроса аудио-фокуса
                            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                            .build(),
                        false, // не захватывать аудио-фокус насильно
                    )
                } catch (_: Exception) {
                    // не критично
                }
                try {
                    setHandleAudioBecomingNoisy(true) // пауза при отключении наушников
                } catch (_: Exception) {
                }
            }
            progressSaver = ProgressSaver(player)
            mediaSession = MediaSession.Builder(this, player).build()
        } catch (e: Exception) {
            // сессия не поднялась — лог и спокойное продолжение
            try {
                mediaSession?.release()
            } catch (_: Exception) {
            }
            mediaSession = null
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    // Тап по уведомлению открывает MainActivity (launcher intent по умолчанию).

    override fun onDestroy() {
        progressSaver?.stop()
        progressSaver = null
        try {
            mediaSession?.run {
                try {
                    player.release()
                } catch (_: Exception) {
                }
                try {
                    release()
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
        mediaSession = null
        try {
            super.onDestroy()
        } catch (_: Exception) {
        }
    }
}

/** Кладёт в MediaItem всё, что нужно сервису, чтобы сохранить прогресс без экрана. */
fun cinemaMediaItem(server: String, filename: String, title: String, streamUrl: String): MediaItem =
    MediaItem.Builder()
        .setUri(streamUrl)
        .setMediaId(filename)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setExtras(Bundle().apply { putString(EXTRA_SERVER, server) })
                .build()
        )
        .build()

private const val EXTRA_SERVER = "cinema_server"

/** Сохраняет позицию каждые 5 секунд, а также на паузе, перемотке, конце и закрытии. */
private class ProgressSaver(private val player: Player) : Player.Listener {
    private val handler = Handler(Looper.getMainLooper())
    private var savedId: String? = null
    private var savedPos = 0L

    private val tick = object : Runnable {
        override fun run() {
            save()
            handler.postDelayed(this, 5_000)
        }
    }

    init {
        player.addListener(this)
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        handler.removeCallbacks(tick)
        if (isPlaying) handler.postDelayed(tick, 5_000) else save()
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        if (reason == Player.DISCONTINUITY_REASON_SEEK && oldPosition.mediaItem == newPosition.mediaItem) save()
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        // стартовая позиция пришла с сервера — отправлять её обратно незачем
        savedId = mediaItem?.mediaId
        savedPos = player.currentPosition
    }

    private fun save() {
        val item = player.currentMediaItem ?: return
        val server = item.mediaMetadata.extras?.getString(EXTRA_SERVER) ?: return
        val pos = player.currentPosition
        val dur = player.duration
        if (pos <= 0 || dur <= 0) return
        // Позиция не менялась — молчим. Иначе плеер, забытый на паузе, при закрытии
        // затёр бы то, что за это время досмотрели на другом устройстве.
        if (savedId == item.mediaId && abs(pos - savedPos) < 500) return
        savedId = item.mediaId
        savedPos = pos
        ProgressStore.save(server, item.mediaId, pos / 1000.0, dur / 1000.0)
    }

    fun stop() {
        handler.removeCallbacks(tick)
        save()
        player.removeListener(this)
    }
}
