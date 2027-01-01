@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package red.artem.cinema.ui

import android.app.Activity
import android.content.ComponentName
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.concurrent.futures.await
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import red.artem.cinema.PlaybackService
import red.artem.cinema.cinemaMediaItem
import red.artem.cinema.data.CinemaApi
import red.artem.cinema.data.MovieItem
import red.artem.cinema.i18n.Lang
import red.artem.cinema.i18n.tr

private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
private const val COMPACT_HEIGHT_DP = 480
private const val CONTROLS_TIMEOUT_MS = 3_500L

/**
 * Плеер. Сам только показывает и управляет: играет и сохраняет тайминги [PlaybackService].
 *
 * Порядок старта важен: сначала узнаём у сервера свежую точку, потом запускаем
 * видео сразу с неё. Если сервер не ответил — показываем ошибку, а не играем
 * с нуля, иначе ноль затёр бы сохранённую точку.
 */
@Composable
fun PlayerScreen(
    api: CinemaApi,
    filename: String,
    title: String,
    folder: String,
    restart: Boolean,
    lang: Lang,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var item by remember { mutableStateOf<MovieItem?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }

    var audioOnly by rememberSaveable { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var showSpeed by remember { mutableStateOf(false) }
    var touches by remember { mutableIntStateOf(0) } // каждое действие продлевает показ контролов

    var playing by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var muted by remember { mutableStateOf(false) }
    var repeatOn by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }

    // подключение к сервису живёт ровно столько, сколько экран
    LaunchedEffect(Unit) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        try {
            controller = future.await()
        } catch (e: CancellationException) {
            MediaController.releaseFuture(future)
            throw e
        } catch (e: Exception) {
            error = e.message ?: e::class.simpleName
        }
    }
    // Экран закрыли — стоп. Свернули приложение — экран жив, звук продолжает играть.
    DisposableEffect(controller) {
        val c = controller
        onDispose {
            c?.pause() // сервис на паузе сам сохранит точку
            c?.release()
        }
    }

    // запуск: свежая точка с сервера → видео сразу с неё
    LaunchedEffect(controller, attempt) {
        val c = controller ?: return@LaunchedEffect
        try {
            val found = api.movies(folder).firstOrNull { it.filename == filename }
            item = found
            // В сервисе могло остаться это же видео на паузе с прошлого раза. Его позиции
            // не верим: с тех пор могли посмотреть дальше на другом устройстве.
            val alreadyPlaying = c.currentMediaItem?.mediaId == filename && c.isPlaying
            if (!alreadyPlaying) {
                val start = if (restart && attempt == 0) 0L else ((found?.progress?.resumeSec ?: 0.0) * 1000).toLong()
                c.setMediaItem(cinemaMediaItem(api.base, filename, title, api.streamUrl(filename)), start)
                c.prepare()
            }
            c.play()
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: e::class.simpleName
        }
    }

    DisposableEffect(controller) {
        val c = controller ?: return@DisposableEffect onDispose {}
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                // playWhenReady, а не isPlaying: во время буферизации кнопка не должна мигать
                playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED
                buffering = player.playbackState == Player.STATE_BUFFERING
                muted = player.volume == 0f
                repeatOn = player.repeatMode == Player.REPEAT_MODE_ONE
                speed = player.playbackParameters.speed
            }

            override fun onPlayerError(e: PlaybackException) {
                error = e.cause?.message ?: e.errorCodeName
            }
        }
        c.addListener(listener)
        onDispose { c.removeListener(listener) }
    }
    LaunchedEffect(controlsVisible, audioOnly, playing, showSpeed, touches, dragging) {
        if (controlsVisible && !audioOnly && playing && !showSpeed && !dragging) {
            delay(CONTROLS_TIMEOUT_MS)
            controlsVisible = false
        }
    }

    ImmersiveMode(LocalActivity.current, keepScreenOn = !audioOnly && playing)
    var leaving by remember { mutableStateOf(false) }
    fun exit() {
        if (leaving) return // двойное нажатие не должно закрыть и карточку фильма
        leaving = true
        controller?.pause() // звук стихает сразу, не дожидаясь закрытия экрана
        onBack()
    }
    BackHandler { if (showSpeed) showSpeed = false else exit() }

    fun act(block: (MediaController) -> Unit) {
        touches++
        controller?.let(block)
    }

    fun seekBy(ms: Long) = act { c ->
        val max = c.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        c.seekTo((c.currentPosition + ms).coerceIn(0L, max))
    }

    val compact = LocalConfiguration.current.screenHeightDp < COMPACT_HEIGHT_DP

    Box(Modifier.fillMaxSize().background(Color.Black)) {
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
            update = { it.player = controller },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize(),
        )

        if (audioOnly) {
            // видеодорожку не трогаем, просто закрываем: переключение мгновенное
            AudioCover(item, title, lang, playing, compact)
        } else {
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (showSpeed) showSpeed = false else controlsVisible = !controlsVisible
                        },
                        onDoubleTap = { p -> seekBy(if (p.x < size.width / 2) -10_000L else 10_000L) },
                    )
                },
            )
        }

        if (error != null) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                MessagePane(Icons.Rounded.CloudOff, tr(lang, "playError"), error, tr(lang, "retry")) {
                    error = null
                    attempt++
                }
            }
        } else if (buffering) {
            LoadingIndicator(Modifier.align(Alignment.Center).size(96.dp))
        }

        val motion = MaterialTheme.motionScheme
        AnimatedVisibility(
            visible = error == null && (controlsVisible || audioOnly),
            enter = fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { it / 3 },
            exit = fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.fastSpatialSpec()) { it / 3 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    // без верхнего отступа: он добавлял сюда высоту статус-бара
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedVisibility(showSpeed) {
                    SpeedPicker(speed) { s -> act { it.setPlaybackSpeed(s) } }
                }
                val seekRow = @Composable { modifier: Modifier ->
                    SeekRow(
                        controller = controller,
                        playing = playing && !buffering,
                        label = tr(lang, "position"),
                        onDragging = { dragging = it },
                        onSeek = { ms -> act { it.seekTo(ms) } },
                        modifier = modifier,
                    )
                }
                if (!compact) seekRow(Modifier.fillMaxWidth().padding(horizontal = 4.dp))
                val transport = @Composable {
                    Transport(
                        playing = playing,
                        lang = lang,
                        onToggle = {
                            act { c ->
                                when {
                                    playing -> c.pause()
                                    c.playbackState == Player.STATE_ENDED -> { c.seekTo(0); c.play() }
                                    else -> c.play()
                                }
                            }
                        },
                        onSeek = ::seekBy,
                    )
                }
                val soundToggles = @Composable {
                    Toggle(
                        if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        tr(lang, "mute"), muted,
                    ) { act { it.volume = if (muted) 1f else 0f } }
                    Toggle(Icons.Rounded.Repeat, tr(lang, "repeat"), repeatOn) {
                        act { it.repeatMode = if (repeatOn) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE }
                    }
                }
                val modeToggles = @Composable {
                    Toggle(Icons.Rounded.Headphones, tr(lang, "audioMode"), audioOnly) {
                        audioOnly = !audioOnly
                        controlsVisible = true
                    }
                    Toggle(Icons.Rounded.Speed, tr(lang, "speed"), speed != 1f || showSpeed) { showSpeed = !showSpeed }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    if (compact) {
                        // альбомная ориентация: вся панель — одна строка
                        transport()
                        seekRow(Modifier.weight(1f).padding(horizontal = 12.dp))
                        soundToggles()
                        modeToggles()
                    } else {
                        Row { soundToggles() }
                        transport()
                        Row { modeToggles() }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible || audioOnly || error != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            val overVideo = !audioOnly && error == null
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(if (overVideo) Color.Black.copy(alpha = 0.6f) else Color.Transparent, Color.Transparent),
                        ),
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                    .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (overVideo) title else "",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                PlainButton(Icons.Rounded.Close, tr(lang, "close"), ::exit)
            }
        }
    }
}

/** Полный экран: панели скрыты, свайп показывает их на время. */
@Composable
private fun ImmersiveMode(activity: Activity?, keepScreenOn: Boolean) {
    DisposableEffect(activity) {
        val window = activity?.window ?: return@DisposableEffect onDispose {}
        val insets = WindowInsetsControllerCompat(window, window.decorView)
        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets.hide(WindowInsetsCompat.Type.systemBars())
        // нижняя панель скрыта во всём приложении, возвращаем только верхнюю
        onDispose { insets.show(WindowInsetsCompat.Type.statusBars()) }
    }
    DisposableEffect(activity, keepScreenOn) {
        if (keepScreenOn) activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

/**
 * Время и полоска. Позиция живёт только здесь: 4 раза в секунду перерисовывается
 * одна эта строка, а не весь плеер. Панель скрыта — опроса нет совсем.
 */
@Composable
private fun SeekRow(
    controller: MediaController?,
    playing: Boolean,
    label: String,
    onDragging: (Boolean) -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier,
) {
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var drag by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(controller) {
        val c = controller ?: return@LaunchedEffect
        while (true) {
            positionMs = c.currentPosition
            durationMs = c.duration.coerceAtLeast(0L)
            delay(250)
        }
    }
    val now = drag?.let { (durationMs * it.toDouble()).toLong() } ?: positionMs
    val style = MaterialTheme.typography.labelMedium
    Row(modifier, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Text(fmtTime(now), style = style, color = Color.White)
        SeekBar(
            modifier = Modifier.weight(1f),
            fraction = if (durationMs > 0) (now.toFloat() / durationMs).coerceIn(0f, 1f) else 0f,
            playing = playing,
            enabled = durationMs > 0,
            label = label,
            onDrag = {
                if (drag == null) onDragging(true)
                drag = it
            },
            onDone = {
                // перематываем один раз, когда палец отпущен, — без шквала Range-запросов
                drag?.let { f ->
                    positionMs = (durationMs * f.toDouble()).toLong()
                    onSeek(positionMs)
                }
                drag = null
                onDragging(false)
            },
        )
        Text(fmtTime(durationMs), style = style, color = Color.White.copy(alpha = 0.7f))
    }
}

/** Волна бежит, пока играет, и распрямляется на паузе. */
@Composable
private fun SeekBar(
    modifier: Modifier,
    fraction: Float,
    playing: Boolean,
    enabled: Boolean,
    label: String,
    onDrag: (Float) -> Unit,
    onDone: () -> Unit,
) {
    val wave by animateFloatAsState(
        if (playing) 1f else 0f, MaterialTheme.motionScheme.slowEffectsSpec(), label = "wave",
    )
    val state = rememberSliderState(fraction)
    val interaction = remember { MutableInteractionSource() }
    LaunchedEffect(fraction) { state.value = fraction }
    Slider(
        state = state,
        onValueChange = { state.value = it; onDrag(it) },
        onValueChangeFinished = onDone,
        enabled = enabled,
        interactionSource = interaction,
        thumb = {
            SliderDefaults.Thumb(interaction, enabled = enabled, thumbSize = DpSize(4.dp, 20.dp))
        },
        track = {
            LinearWavyProgressIndicator(
                progress = { fraction },
                amplitude = { wave },
                trackColor = Color.White.copy(alpha = 0.25f),
                stopSize = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        modifier = modifier.semantics { contentDescription = label },
    )
}

@Composable
private fun Transport(playing: Boolean, lang: Lang, onToggle: () -> Unit, onSeek: (Long) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        PlainButton(Icons.Rounded.Replay10, tr(lang, "rewind")) { onSeek(-10_000L) }
        // главная кнопка меняет форму: круг на паузе, скруглённый квадрат во время игры
        FilledIconToggleButton(
            checked = playing,
            onCheckedChange = { onToggle() },
            shapes = IconButtonDefaults.toggleableShapes(),
            colors = IconButtonDefaults.filledIconToggleButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                checkedContainerColor = MaterialTheme.colorScheme.primary,
                checkedContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.size(width = 56.dp, height = 44.dp),
        ) {
            Icon(
                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                tr(lang, if (playing) "pause" else "play"),
                Modifier.size(26.dp),
            )
        }
        PlainButton(Icons.Rounded.Forward10, tr(lang, "forward")) { onSeek(10_000L) }
    }
}

@Composable
private fun PlainButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
        modifier = Modifier.size(44.dp),
    ) { Icon(icon, label) }
}

@Composable
private fun Toggle(icon: ImageVector, label: String, checked: Boolean, onClick: () -> Unit) {
    IconToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        shapes = IconButtonDefaults.toggleableShapes(),
        colors = IconButtonDefaults.iconToggleButtonColors(
            contentColor = Color.White,
            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = Modifier.size(44.dp),
    ) { Icon(icon, label, Modifier.size(22.dp)) }
}

@Composable
private fun SpeedPicker(current: Float, onPick: (Float) -> Unit) {
    Row(
        Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        SPEEDS.forEachIndexed { i, s ->
            ToggleButton(
                checked = s == current,
                onCheckedChange = { onPick(s) },
                shapes = connectedShapes(i, SPEEDS.lastIndex),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.weight(1f),
            ) { Text(s.toString().removeSuffix(".0"), maxLines = 1) }
        }
    }
}

@Composable
private fun BoxScope.AudioCover(
    item: MovieItem?,
    title: String,
    lang: Lang,
    playing: Boolean,
    compact: Boolean,
) {
    val scale by animateFloatAsState(
        if (playing) 1f else 0.88f, MaterialTheme.motionScheme.slowSpatialSpec(), label = "cover",
    )
    val cover = @Composable { modifier: Modifier, iconSize: Dp ->
        Poster(
            item,
            modifier
                .aspectRatio(1f)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(if (compact) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.extraExtraLarge),
            iconSize = iconSize,
        )
    }
    val caption = @Composable { align: TextAlign ->
        Text(
            title,
            style = MaterialTheme.typography.headlineSmallEmphasized,
            textAlign = align,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            item?.uploader?.takeIf { it.isNotBlank() } ?: tr(lang, "audioMode"),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {}
    // отступ снизу — место под контролы
    if (compact) {
        Row(
            Modifier.fillMaxSize().safeDrawingPadding().padding(start = 24.dp, end = 88.dp, top = 16.dp, bottom = 72.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            cover(Modifier.fillMaxHeight(), 72.dp)
            Column { caption(TextAlign.Start) }
        }
    } else {
        Column(
            Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(start = 32.dp, end = 32.dp, top = 72.dp, bottom = 140.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            cover(Modifier.weight(1f, fill = false), 160.dp)
            Spacer(Modifier.height(24.dp))
            caption(TextAlign.Center)
        }
    }
}
