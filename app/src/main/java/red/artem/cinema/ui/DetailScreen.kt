@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package red.artem.cinema.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import kotlinx.coroutines.CancellationException
import red.artem.cinema.data.CinemaApi
import red.artem.cinema.data.MovieItem
import red.artem.cinema.i18n.Lang
import red.artem.cinema.i18n.tr

@Composable
fun DetailScreen(
    nav: NavHostController,
    api: CinemaApi,
    server: String,
    filename: String,
    title: String,
    folder: String,
    lang: Lang,
) {
    var item by remember { mutableStateOf<MovieItem?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(filename, api, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                item = api.movies(folder).firstOrNull { it.filename == filename }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // смотреть всё равно можно: точку и ошибки связи разбирает сам плеер
            }
        }
    }

    // Точку продолжения плеер берёт сам перед стартом, поэтому кнопку
    // безопасно нажать и до того, как эта карточка загрузилась.
    fun play(restart: Boolean) {
        nav.navigate(playerRoute(server, filename, title, folder, restart)) { launchSingleTop = true }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = {}, navigationIcon = { BackButton(lang) { nav.popBackStack() } })
        },
    ) { pad ->
        val movie = item
        val progress = movie?.progress
        val canResume = progress != null && progress.resumeSec > 0
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(pad)
                .padding(horizontal = 16.dp),
        ) {
            Poster(
                movie,
                Modifier.fillMaxWidth().height(340.dp).clip(MaterialTheme.shapes.extraExtraLarge),
                iconSize = 128.dp,
            )
            Spacer(Modifier.height(24.dp))
            Text(title, style = MaterialTheme.typography.headlineMediumEmphasized)
            if (!movie?.uploader.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    movie.uploader,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (progress != null && canResume) {
                Spacer(Modifier.height(20.dp))
                LinearWavyProgressIndicator(
                    progress = { progress.fraction },
                    waveSpeed = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween) {
                    val style = MaterialTheme.typography.labelLarge
                    val color = MaterialTheme.colorScheme.onSurfaceVariant
                    Text(fmtTime(progress.time), style = style, color = color)
                    Text("${tr(lang, "left")} ${fmtTime(progress.duration - progress.time)}", style = style, color = color)
                }
            }
            Spacer(Modifier.height(20.dp))

            val h = ButtonDefaults.MediumContainerHeight
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { play(restart = false) },
                    shapes = ButtonDefaults.shapesFor(h),
                    contentPadding = ButtonDefaults.contentPaddingFor(h),
                    modifier = Modifier.weight(1f).heightIn(min = h),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(ButtonDefaults.iconSizeFor(h)))
                    Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(h)))
                    Text(
                        tr(lang, if (canResume) "resume" else "watch"),
                        style = ButtonDefaults.textStyleFor(h),
                        maxLines = 1,
                    )
                }
                if (canResume) {
                    FilledTonalIconButton(
                        onClick = { play(restart = true) },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(h),
                    ) { Icon(Icons.Rounded.Replay, tr(lang, "fromStart")) }
                }
            }

            if (!movie?.synopsis.isNullOrBlank()) {
                Spacer(Modifier.height(24.dp))
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(20.dp)) {
                        SectionTitle(tr(lang, "description"))
                        Text(movie.synopsis, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
