package red.artem.cinema

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Фоновый плеер. Живёт в сервисе, поэтому звук продолжает играть,
 * когда приложение свёрнуто или экран выключен. Уведомление с
 * контролами позволяет управлять (пауза/плей) и вернуться в приложение.
 *
 * Всё создание обёрнуто в try/catch: если система не даёт поднять
 * сессию (старое Android, нет прав) — сервис просто не работает,
 * но приложение не падает.
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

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