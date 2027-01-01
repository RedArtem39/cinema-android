@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package red.artem.cinema.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import red.artem.cinema.data.CinemaApi
import red.artem.cinema.data.MovieItem
import red.artem.cinema.i18n.Lang
import red.artem.cinema.i18n.tr

private const val CONTINUE_LIMIT = 10

@Composable
fun LibraryScreen(
    nav: NavHostController,
    api: CinemaApi,
    server: String,
    folder: String,
    lang: Lang,
) {
    var items by remember { mutableStateOf<List<MovieItem>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun load() {
        try {
            items = api.movies(folder)
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: e::class.simpleName
        }
    }

    // перечитываем при каждом возвращении на экран: пока нас не было, могли смотреть с другого устройства
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(api, folder, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { load() }
    }

    // в папке — назад, в корне — на экран сервера
    fun goBack() {
        if (folder.isEmpty()) {
            nav.navigate("server") {
                popUpTo(nav.graph.id) { inclusive = true }
            }
        } else {
            nav.popBackStack()
        }
    }
    BackHandler { goBack() }

    fun open(item: MovieItem) {
        val path = if (folder.isEmpty()) item.filename else "$folder/${item.filename}"
        nav.navigate(
            if (item.type == "folder") libraryRoute(server, path)
            else detailRoute(server, item.filename, item.title, folder)
        ) { launchSingleTop = item.type != "folder" }
    }

    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        if (folder.isEmpty()) tr(lang, "library") else folder.substringAfterLast('/'),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                },
                subtitle = { Text(server.substringAfter("://"), maxLines = 1) },
                navigationIcon = { BackButton(lang, ::goBack) },
                actions = {
                    IconButton(onClick = { nav.navigate(searchRoute(server)) }, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.Rounded.Search, tr(lang, "search"))
                    }
                    IconButton(onClick = { nav.navigate("settings") }, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.Rounded.Settings, tr(lang, "settings"))
                    }
                },
                scrollBehavior = scroll,
            )
        },
    ) { pad ->
        val list = items
        val refreshState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    load()
                    refreshing = false
                }
            },
            state = refreshState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = refreshState,
                    isRefreshing = refreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
            modifier = Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()),
        ) {
            when {
                list == null && error != null -> MessagePane(
                    Icons.Rounded.CloudOff, tr(lang, "loadError"), error, tr(lang, "retry"),
                ) {
                    error = null
                    scope.launch { load() }
                }
                list == null -> LoadingPane()
                list.isEmpty() -> MessagePane(Icons.Rounded.VideoLibrary, tr(lang, "libraryEmpty"))
                else -> LibraryGrid(list, lang, pad.calculateBottomPadding().value, ::open)
            }
        }
    }
}

@Composable
private fun LibraryGrid(list: List<MovieItem>, lang: Lang, bottomDp: Float, onOpen: (MovieItem) -> Unit) {
    val unfinished = remember(list) {
        list.filter { it.progress?.started == true && !it.progress.finished }
            .sortedByDescending { it.progress?.updatedAt ?: 0L }
            .take(CONTINUE_LIMIT)
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(152.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp + bottomDp.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (unfinished.isNotEmpty()) {
            item(key = "#continue", span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    SectionTitle(tr(lang, "continueWatching"))
                    ContinueCarousel(unfinished, lang, onOpen)
                    SectionTitle(tr(lang, "allItems"), Modifier.padding(top = 24.dp))
                }
            }
        }
        items(list, key = { "${it.type}/${it.id}" }) { item -> LibraryCard(item, lang) { onOpen(item) } }
    }
}

@Composable
private fun ContinueCarousel(items: List<MovieItem>, lang: Lang, onOpen: (MovieItem) -> Unit) {
    HorizontalMultiBrowseCarousel(
        state = rememberCarouselState { items.size },
        preferredItemWidth = 260.dp,
        itemSpacing = 8.dp,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.fillMaxWidth().height(200.dp),
    ) { i ->
        val item = items.getOrNull(i) ?: return@HorizontalMultiBrowseCarousel
        val progress = item.progress ?: return@HorizontalMultiBrowseCarousel
        Box(
            Modifier
                .fillMaxSize()
                .maskClip(MaterialTheme.shapes.extraLarge)
                .clickable { onOpen(item) },
        ) {
            Poster(item, Modifier.fillMaxSize())
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                    // сжатая карточка показывает середину — сдвигаем текст к её видимому краю
                    .graphicsLayer { translationX = carouselItemDrawInfo.maskRect.left }
                    .padding(start = 16.dp, end = 16.dp, top = 40.dp, bottom = 16.dp),
            ) {
                Text(
                    item.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${tr(lang, "left")} ${fmtTime(progress.duration - progress.time)}",
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
                LinearWavyProgressIndicator(
                    progress = { progress.fraction },
                    color = lightPrimary(),
                    trackColor = Color.White.copy(alpha = 0.3f),
                    waveSpeed = 0.dp, // форма волны без вечной анимации
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun LibraryCard(item: MovieItem, lang: Lang, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Poster(item, Modifier.fillMaxWidth().aspectRatio(1f).padding(6.dp).clipLarge())
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 14.dp)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmallEmphasized,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // место под прогресс есть всегда, чтобы карточки в ряду были одной высоты
            val p = item.progress
            Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.BottomStart) {
                when {
                    p == null || !p.started -> Unit
                    p.finished -> Text(
                        tr(lang, "watched"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    // без волны: десятки бегущих волн в сетке отвлекают и тратят батарею
                    else -> LinearWavyProgressIndicator(
                        progress = { p.fraction },
                        amplitude = { 0f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
