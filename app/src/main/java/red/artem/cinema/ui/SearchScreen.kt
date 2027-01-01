@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package red.artem.cinema.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import red.artem.cinema.data.CinemaApi
import red.artem.cinema.data.DownloadItem
import red.artem.cinema.data.MovieItem
import red.artem.cinema.data.YtVideo
import red.artem.cinema.i18n.Lang
import red.artem.cinema.i18n.tr

/** null — без ограничения */
private val QUALITIES = listOf(null, 1080, 720, 480)
private const val LIBRARY_LIMIT = 8
private const val DOWNLOADS_POLL_MS = 2_000L

/** Поиск по своей библиотеке (сразу) и по YouTube (по кнопке), загрузка на сервер. */
@Composable
fun SearchScreen(nav: NavHostController, api: CinemaApi, server: String, lang: Lang) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("cinema", Context.MODE_PRIVATE) }
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var query by rememberSaveable { mutableStateOf("") }
    var library by remember { mutableStateOf<List<MovieItem>>(emptyList()) }
    var results by remember { mutableStateOf<List<YtVideo>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var downloads by remember { mutableStateOf<List<DownloadItem>>(emptyList()) }
    var started by remember { mutableStateOf(emptySet<String>()) }
    var quality by remember { mutableStateOf(prefs.getInt("quality", 0).takeIf { it > 0 }) }

    val text = query.trim()
    val isLink = text.startsWith("http://") || text.startsWith("https://")
    val matches = remember(text, library) {
        if (text.isEmpty() || isLink) emptyList()
        else library.filter { it.title.contains(text, true) || it.uploader.contains(text, true) }.take(LIBRARY_LIMIT)
    }

    fun search() {
        if (text.isEmpty() || isLink) return
        focus.clearFocus()
        searchJob?.cancel()
        searchJob = scope.launch {
            searching = true
            failed = false
            results = null
            try {
                results = api.searchYoutube(text)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
            searching = false
        }
    }

    fun download(url: String, title: String?) {
        if (url in started) return
        started = started + url
        scope.launch {
            val ok = try {
                api.startDownload(url, title, quality)
                downloads = api.downloads()
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                started = started - url
                false
            }
            snackbar.showSnackbar(tr(lang, if (ok) "downloadStarted" else "downloadFailed"))
        }
    }

    // следим за загрузками, пока экран виден; закончилась — обновляем библиотеку
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(api, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var active = -1
            while (true) {
                try {
                    val now = api.downloads()
                    if (active == -1 || now.size < active) library = api.allVideos()
                    active = now.size
                    downloads = now
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // связь пропала — попробуем на следующем круге
                }
                delay(DOWNLOADS_POLL_MS)
            }
        }
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (query.isEmpty()) focusRequester.requestFocus() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar, Modifier.imePadding()) },
        topBar = {
            TopAppBar(
                navigationIcon = { BackButton(lang) { nav.popBackStack() } },
                title = {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text(tr(lang, "searchHint"), maxLines = 1) },
                        textStyle = MaterialTheme.typography.bodyLarge,
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = ""; results = null; failed = false }) {
                                    Icon(Icons.Rounded.Close, tr(lang, "clear"))
                                }
                            }
                        },
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { search() }),
                        modifier = Modifier.fillMaxWidth().padding(end = 12.dp).focusRequester(focusRequester),
                    )
                },
            )
        },
    ) { pad ->
        if (text.isEmpty() && downloads.isEmpty() && results == null) {
            MessagePane(Icons.Rounded.Search, tr(lang, "searchEmpty"), modifier = Modifier.padding(pad).imePadding())
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            if (downloads.isNotEmpty()) {
                item(key = "#downloads") { SectionTitle(tr(lang, "downloads")) }
                itemsIndexed(downloads, key = { _, d -> "d/${d.id}" }) { i, d ->
                    DownloadRow(d, i, downloads.size, lang) {
                        scope.launch {
                            runCatching { api.cancelDownload(d.id) }
                            downloads = downloads.filter { it.id != d.id }
                            started = started - setOfNotNull(d.url)
                        }
                    }
                }
                item(key = "#downloads-end") { Spacer(Modifier.size(16.dp)) }
            }

            if (matches.isNotEmpty()) {
                item(key = "#library") { SectionTitle(tr(lang, "inLibrary")) }
                itemsIndexed(matches, key = { _, m -> "m/${m.filename}" }) { i, m ->
                    SegmentedListItem(
                        onClick = {
                            val folder = m.filename.substringBeforeLast('/', "")
                            nav.navigate(detailRoute(server, m.filename, m.title, folder)) { launchSingleTop = true }
                        },
                        shapes = ListItemDefaults.segmentedShapes(i, matches.size),
                        leadingContent = {
                            Poster(m, Modifier.size(56.dp).clip(MaterialTheme.shapes.medium), iconSize = 36.dp)
                        },
                        supportingContent = if (m.uploader.isBlank()) null else {
                            { Text(m.uploader, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        },
                    ) { Text(m.title, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
                item(key = "#library-end") { Spacer(Modifier.size(16.dp)) }
            }

            if (text.isNotEmpty()) {
                item(key = "#youtube") {
                    QualityPicker(quality, lang) {
                        quality = it
                        prefs.edit().putInt("quality", it ?: 0).apply()
                    }
                }
                item(key = "#action") {
                    val h = ButtonDefaults.MediumContainerHeight
                    Button(
                        onClick = { if (isLink) { focus.clearFocus(); download(text, null) } else search() },
                        enabled = if (isLink) text !in started else !searching,
                        shapes = ButtonDefaults.shapesFor(h),
                        contentPadding = ButtonDefaults.contentPaddingFor(h),
                        modifier = Modifier.fillMaxWidth().heightIn(min = h),
                    ) {
                        if (searching) LoadingIndicator(Modifier.size(28.dp))
                        else Icon(
                            if (isLink) Icons.Rounded.Download else Icons.Rounded.Search, null,
                            Modifier.size(ButtonDefaults.iconSizeFor(h)),
                        )
                        Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(h)))
                        Text(tr(lang, if (isLink) "downloadLink" else "searchYoutube"), maxLines = 1)
                    }
                }
                item(key = "#action-end") { Spacer(Modifier.size(16.dp)) }
            }

            val found = results
            when {
                failed -> item(key = "#failed") { Note(tr(lang, "searchFailed"), true) }
                found != null && found.isEmpty() -> item(key = "#none") { Note(tr(lang, "nothingFound"), false) }
                found != null -> itemsIndexed(found, key = { i, v -> "y/$i/${v.id}" }) { i, v ->
                    YoutubeRow(v, i, found.size, v.url in started, lang) { download(v.url, v.title) }
                }
            }
        }
    }
}

@Composable
private fun Note(text: String, error: Boolean) {
    Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.Center, Alignment.CenterVertically) {
        if (error) Icon(Icons.Rounded.CloudOff, null, Modifier.padding(end = 12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun QualityPicker(current: Int?, lang: Lang, onPick: (Int?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        QUALITIES.forEachIndexed { i, q ->
            ToggleButton(
                checked = q == current,
                onCheckedChange = { onPick(q) },
                shapes = connectedShapes(i, QUALITIES.lastIndex),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.weight(1f),
            ) { Text(if (q == null) tr(lang, "qualityMax") else "${q}p", maxLines = 1) }
        }
    }
}

@Composable
private fun YoutubeRow(v: YtVideo, index: Int, count: Int, started: Boolean, lang: Lang, onDownload: () -> Unit) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index, count),
        leadingContent = {
            AsyncImage(
                model = v.thumbnails?.firstOrNull()?.url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 104.dp, height = 60.dp).clip(MaterialTheme.shapes.medium),
            )
        },
        supportingContent = {
            val time = v.duration?.let { fmtTime(it) }
            Text(listOfNotNull(time, v.channel).joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        trailingContent = {
            FilledTonalIconButton(onClick = onDownload, shapes = IconButtonDefaults.shapes(), enabled = !started) {
                Icon(if (started) Icons.Rounded.Check else Icons.Rounded.Download, tr(lang, "download"))
            }
        },
    ) { Text(v.title ?: v.url, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall) }
}

@Composable
private fun DownloadRow(d: DownloadItem, index: Int, count: Int, lang: Lang, onCancel: () -> Unit) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index, count),
        supportingContent = {
            val fraction = d.fraction
            Box(Modifier.padding(top = 8.dp)) {
                if (fraction != null) LinearWavyProgressIndicator({ fraction }, Modifier.fillMaxWidth())
                else LinearWavyProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        trailingContent = {
            IconButton(onClick = onCancel, shapes = IconButtonDefaults.shapes()) {
                Icon(Icons.Rounded.Close, tr(lang, "cancel"))
            }
        },
    ) { Text(d.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}
