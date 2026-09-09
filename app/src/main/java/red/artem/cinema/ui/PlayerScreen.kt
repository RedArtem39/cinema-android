package red.artem.cinema.ui

import android.app.Activity
import android.content.ComponentName
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import red.artem.cinema.PlaybackService
import red.artem.cinema.data.CinemaApi
import red.artem.cinema.i18n.Lang
import red.artem.cinema.i18n.tr
import red.artem.cinema.ui.theme.Accent

/** формат как на сайте: 0:14 / 2:55 */
private fun fmtTime(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val s = (ms + 500L) / 1000L
    return "%d:%02d".format(s / 60L, s % 60L)
}

/**
 * Плеер — копия веб-плеера Cinema-сервера.
 * Всё управление внизу: прогресс-бар + ряд кнопок.
 * Сверху только мелкий крестик закрытия (как на сайте).
 * Аудио-режим: постер по центру + название + контролы внизу.
 */
@Composable
fun PlayerScreen(
    api: CinemaApi,
    filename: String,
    title: String,
    folder: String = "",
    resumeMs: Long,
    lang: Lang,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val saveScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    // media3 привязан к главному потоку: pause/release только через Main.
    // UI успевает уйти, т.к. вызов отложен на 100мс.
    val releaseScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    val mediaId = filename

    var disposed by remember { mutableStateOf(false) }

    var controller by remember { mutableStateOf<MediaController?>(null) }
    var audioOnly by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var repeatOn by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var poster by remember { mutableStateOf<String?>(null) }
    var uploader by remember { mutableStateOf<String?>(null) }
    var showSpeed by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var seekWidth by remember { mutableIntStateOf(0) }

    // обложка/автор из API (ищем в той же папке — иначе постер пустой и прогресс не найдёт)
    LaunchedEffect(api, filename, folder) {
        try {
            val item = api.movies(folder).firstOrNull { it.filename == filename }
            poster = item?.poster?.takeIf { it.startsWith("http") }
            uploader = item?.uploader
        } catch (_: Exception) {
        }
    }

    // подключение к фоновому сервису
    LaunchedEffect(Unit) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                if (disposed) {
                    // экран уже закрыт до подключения — освобождаем сразу,
                    // чтобы звук не остался играть в фоне
                    releaseScope.launch {
                        try {
                            c.release()
                        } catch (_: Exception) {
                        }
                    }
                } else {
                    if (c.mediaItemCount == 0 || c.currentMediaItem?.mediaId != mediaId) {
                        c.setMediaItem(
                            MediaItem.fromUri(api.streamUrl(filename))
                                .buildUpon()
                                .setMediaId(mediaId)
                                .build()
                        )
                        c.prepare()
                        if (resumeMs > 0) c.seekTo(resumeMs)
                    }
                    c.playWhenReady = true
                    controller = c
                }
            } catch (_: Exception) {
                controller = null
            }
        }, ContextCompat.getMainExecutor(context))
    }

    // поллинг позиции
    LaunchedEffect(controller) {
        val c = controller ?: return@LaunchedEffect
        while (isActive) {
            positionMs = c.currentPosition
            durationMs = c.duration
            isPlaying = c.isPlaying
            delay(250)
        }
    }

    // аудио-режим: НЕ трогаем видеодорожку — просто прячем картинку.
    // Так свап мгновенный (как на сайте: video opacity:0), без чёрного экрана и ре-буферизации.

    // автоскрытие контролов: только в видео, когда играет
    LaunchedEffect(controlsVisible, audioOnly, isPlaying) {
        if (!audioOnly && controlsVisible && isPlaying) {
            delay(3200)
            controlsVisible = false
        }
    }

    // полноэкранный режим: панели скрыты всегда, свайп — показать на время
    DisposableEffect(activity) {
        val a = activity ?: return@DisposableEffect onDispose {}
        val w = a.window
        val deco = try { w.decorView } catch (_: Exception) { null }
        try {
            w.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (deco != null) {
                WindowInsetsControllerCompat(w, deco).apply {
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.systemBars())
                }
            }
        } catch (_: Exception) {
        }
        onDispose {
            try {
                w.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                if (deco != null) {
                    WindowInsetsControllerCompat(w, deco).show(WindowInsetsCompat.Type.systemBars())
                }
            } catch (_: Exception) {
            }
        }
    }
    LaunchedEffect(audioOnly, activity) {
        val a = activity ?: return@LaunchedEffect
        val w = a.window
        if (audioOnly) w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    // автосохранение прогресса
    LaunchedEffect(controller) {
        val c = controller ?: return@LaunchedEffect
        while (isActive) {
            delay(5000)
            val pos = c.currentPosition
            val dur = c.duration
            if (c.isPlaying && pos > 0 && dur > 0) {
                try {
                    api.postProgress(filename, pos / 1000.0, dur / 1000.0)
                } catch (_: Exception) {
                }
            }
        }
    }

    // При выходе из плеера (не при сворачивании!):
    //  - сохраняем прогресс (из контроллера или из последнего известного state)
    //  - ставим паузу и отпускаем контроллер — звук останавливается.
    //    Фоновая игра остаётся только если приложение просто свернули,
    //    тогда этот код не вызывается (экрана плеера в композиции).
    DisposableEffect(Unit) {
        onDispose {
            disposed = true
            val c = controller
            val pos = if (c != null) c.currentPosition else positionMs
            val dur = if (c != null) c.duration else durationMs
            if (c != null) {
                if (pos > 0 && dur > 0) {
                    saveScope.launch {
                        try {
                            api.postProgress(filename, pos / 1000.0, dur / 1000.0)
                        } catch (_: Exception) {
                        }
                    }
                }
                releaseScope.launch {
                    delay(100)
                    try {
                        c.pause()
                    } catch (_: Exception) {
                    }
                    try {
                        c.release()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }
    fun seekBy(ms: Long) {
        val c = controller ?: return
        val d = c.duration
        val target = (c.currentPosition + ms).coerceIn(0L, if (d > 0) d else Long.MAX_VALUE)
        c.seekTo(target)
    }
    fun seekAt(x: Float) {
        val c = controller ?: return
        if (seekWidth <= 0) return
        val d = c.duration
        if (d <= 0) return
        c.seekTo((d * (x / seekWidth).coerceIn(0f, 1f)).toLong())
    }
    fun toggleMute() {
        val c = controller ?: return
        c.volume = if (isMuted) 1f else 0f
        isMuted = !isMuted
    }
    fun toggleRepeat() {
        val c = controller ?: return
        c.repeatMode = if (!repeatOn) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        repeatOn = !repeatOn
    }
    fun setSpeed(r: Float) {
        val c = controller ?: return
        c.setPlaybackSpeed(r)
        speed = r
    }
    fun exit() {
        val c = controller
        val pos = c?.currentPosition ?: positionMs
        val dur = c?.duration ?: durationMs
        disposed = true
        // мгновенный уход с экрана — не блокируем UI
        controller = null
        onBack()
        if (c != null) {
            if (pos > 0 && dur > 0) {
                saveScope.launch {
                    try {
                        api.postProgress(filename, pos / 1000.0, dur / 1000.0)
                    } catch (_: Exception) {
                    }
                }
            }
            releaseScope.launch {
                delay(100) // дать UI-переходу стартовать, не дёргая фрейм
                try {
                    c.pause()
                } catch (_: Exception) {
                }
                try {
                    c.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    // системный back (стрелка/свайп) = выход из плеера с остановкой
    BackHandler {
        exit()
    }

    val frac: Float = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    var lastSeekAt by remember { mutableLongStateOf(0L) }

    // ================= ПРОГРЕСС-БАР =================
    @Composable
    fun ProgressBar() {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .onSizeChanged { seekWidth = it.width }
                .pointerInput(Unit) {
                    detectTapGestures { p -> seekAt(p.x) }
                    detectDragGestures { change, _ ->
                        // троттлинг: не спамим seekTo на каждый пиксель драга,
                        // иначе забиваем IPC и Range-запросами сервер -> фризы
                        val now = System.currentTimeMillis()
                        if (now - lastSeekAt > 250L) {
                            lastSeekAt = now
                            seekAt(change.position.x)
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.25f)),
            )
            Box(
                Modifier
                    .fillMaxWidth(frac)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Accent),
            )
            // кружок на конце заполнения — прижат через fillMaxWidth(frac), без ручных px
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .height(4.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                )
            }
        }
    }

    // ================= КНОПКА =================
    @Composable
    fun CtlBtn(
        icon: ImageVector,
        size: Dp = 24.dp,
        tint: Color = Color.White,
        active: Boolean = false,
        onClick: () -> Unit,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (active) Accent else Color.Transparent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (active) Color.Black else tint, modifier = Modifier.size(size))
        }
    }

    // ================= КОНТРОЛЫ (как на сайте: low bar) =================
    @Composable
    fun ControlBar() {
        Column(Modifier.fillMaxWidth()) {
            ProgressBar()
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // левая группа: play, -10, +10, mute, время
                CtlBtn(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, 30.dp) { togglePlay() }
                CtlBtn(Icons.Filled.Replay10) { seekBy(-10_000L) }
                CtlBtn(Icons.Filled.Forward10) { seekBy(10_000L) }
                CtlBtn(if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp) { toggleMute() }
                Text(
                    "${fmtTime(positionMs)} / ${fmtTime(durationMs)}",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 6.dp),
                )
                Spacer(Modifier.weight(1f))
                // правая группа: repeat (аудио), аудио-режим, скорость
                if (audioOnly) {
                    CtlBtn(
                        Icons.Filled.Repeat,
                        22.dp,
                        active = repeatOn,
                        onClick = ::toggleRepeat,
                    )
                }
                CtlBtn(
                    if (audioOnly) Icons.Filled.GraphicEq else Icons.Filled.Headphones,
                    22.dp,
                    active = audioOnly,
                    onClick = { audioOnly = !audioOnly },
                )
                CtlBtn(
                    Icons.Filled.Speed,
                    22.dp,
                    active = speed != 1f,
                    onClick = { showSpeed = !showSpeed },
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // видео
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { pv -> pv.player = controller },
            modifier = Modifier.fillMaxSize(),
        )

        if (audioOnly) {
            // ============ АУДИО-РЕЖИМ (как на сайте: постер 2:3 + название) ============
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF201826), Color(0xFF0E0A12), Color.Black),
                            center = androidx.compose.ui.geometry.Offset(0.5f, 0.42f),
                        )
                    ),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                ) {
                    Spacer(Modifier.height(56.dp))
                    // постер (портрет, как на сайте 180x260)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.46f)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { controlsVisible = !controlsVisible },
                            ),
                    ) {
                        if (poster != null) {
                            AsyncImage(
                                model = coil.request.ImageRequest.Builder(context)
                                    .data(poster)
                                    .crossfade(true)
                                    .size(600)
                                    .build(),
                                contentDescription = title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                Icons.Filled.Headphones,
                                null,
                                tint = Color.White.copy(alpha = 0.3f),
                                modifier = Modifier.size(72.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Text(
                        title,
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val up = uploader
                    if (!up.isNullOrBlank()) {
                        Spacer(Modifier.height(5.dp))
                        Text(up, color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Headphones, null, tint = Accent, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(tr(lang, "audioMode"), color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    ControlBar()
                    Spacer(Modifier.height(10.dp))
                }
            }
        } else {
            // ============ ВИДЕО ============
            // тап по видео — показать/скрыть контролы (как сайт на тач)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { controlsVisible = !controlsVisible }
                    }
            )

            // крестик закрытия (как на сайте: вверху справа, мелкий)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::exit,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Cancel, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(22.dp))
            }

            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Box(Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                )
                            )
                    )
                    ControlBar()
                    Spacer(Modifier.height(6.dp))
                }
            }

            // панель скорости (как настройки на сайте — снизу)
            AnimatedVisibility(
                visible = showSpeed,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 92.dp),
            ) {
                SpeedPanel(speed) { setSpeed(it) }
            }
        }

        // в аудио-режиме крестик тоже есть (сверху справа)
        if (audioOnly) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::exit,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Cancel, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** Панель выбора скорости — круглые кнопки, как остальные контролы. */
@Composable
private fun SpeedPanel(current: Float, onPick: (Float) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black.copy(alpha = 0.85f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        val rates = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
        rates.forEach { r ->
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (r == current) Accent else Color.White.copy(alpha = 0.1f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onPick(r) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (r == 1f) "1" else "${r}",
                    color = if (r == current) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = if (r == current) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}