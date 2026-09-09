package red.artem.cinema.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import red.artem.cinema.data.CinemaApi
import red.artem.cinema.data.MovieItem
import red.artem.cinema.i18n.Lang
import red.artem.cinema.i18n.tr
import red.artem.cinema.ui.theme.Accent
import red.artem.cinema.ui.theme.Bg
import red.artem.cinema.ui.theme.Danger
import red.artem.cinema.ui.theme.Surface
import red.artem.cinema.ui.theme.SurfaceHi
import red.artem.cinema.ui.theme.TextMain
import red.artem.cinema.ui.theme.TextSecondary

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

    LaunchedEffect(folder, api) {
        try {
            items = api.movies(folder)
        } catch (e: Exception) {
            error = "${tr(lang, "loadError")}: ${e.message ?: e::class.simpleName}"
        }
    }

    // системный back: в папке — назад, в корне — на экран сервера
    BackHandler {
        if (folder.isEmpty()) {
            nav.navigate("server") {
                popUpTo(nav.graph.findStartDestination().id) { inclusive = true }
            }
        } else {
            nav.popBackStack()
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Bg)) {
        // Шапка
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                if (folder.isEmpty()) {
                    // корень библиотеки: возвращаемся на экран сервера (он был выпилен из стека при коннекте)
                    nav.navigate("server") {
                        popUpTo(nav.graph.findStartDestination().id) { inclusive = true }
                    }
                } else {
                    nav.popBackStack()
                }
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr(lang, "back"), tint = TextSecondary)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (folder.isEmpty()) tr(lang, "library").uppercase() else folder.uppercase(),
                    color = TextMain, fontSize = 18.sp, letterSpacing = 2.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(server.removePrefix("http://").removePrefix("https://"), color = TextSecondary, fontSize = 11.sp, maxLines = 1)
            }
            IconButton(onClick = { nav.navigate("settings") }) {
                Icon(Icons.Filled.Settings, contentDescription = tr(lang, "settings"), tint = TextSecondary)
            }
        }

        when {
            error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(error.orEmpty(), color = Danger, fontSize = 14.sp)
            }
            items == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent, strokeWidth = 2.dp)
            }
            items!!.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(tr(lang, "libraryEmpty"), color = TextSecondary)
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items.orEmpty(), key = { it.id }) { item ->
                    LibraryCard(item, api) {
                        if (item.type == "folder") {
                            nav.navigate("library?server=${CinemaApi.enc(server)}&folder=${CinemaApi.enc(item.filename)}")
                        } else {
                            nav.navigate(
                                "detail?server=${CinemaApi.enc(server)}" +
                                    "&filename=${CinemaApi.enc(item.filename)}" +
                                    "&title=${CinemaApi.enc(item.title)}" +
                                    "&folder=${CinemaApi.enc(folder)}"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryCard(item: MovieItem, api: CinemaApi, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(Surface),
            contentAlignment = Alignment.Center,
        ) {
            if (item.type == "folder") {
                Icon(
                    Icons.AutoMirrored.Filled.List, contentDescription = null,
                    tint = TextSecondary, modifier = Modifier.size(36.dp),
                )
            } else if (item.poster.startsWith("http")) {
                AsyncImage(
                    model = coil.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                        .data(item.poster)
                        .crossfade(true)
                        .size(512)
                        .build(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    Icons.Default.PlayArrow, contentDescription = null,
                    tint = Accent.copy(alpha = 0.35f), modifier = Modifier.size(44.dp),
                )
            }

            // прогресс
            val p = item.progress
            if (item.type == "video" && p != null && p.duration > 0 && p.time > 0) {
                val frac = (p.time / p.duration).toFloat().coerceIn(0f, 1f)
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.Black.copy(alpha = 0.6f))
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(frac)
                            .height(3.dp)
                            .background(Accent)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            item.title,
            color = TextMain,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}