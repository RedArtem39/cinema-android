package red.artem.cinema.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import red.artem.cinema.data.CinemaApi
import red.artem.cinema.data.MovieItem
import red.artem.cinema.i18n.Lang
import red.artem.cinema.i18n.tr
import red.artem.cinema.ui.theme.Accent
import red.artem.cinema.ui.theme.Bg
import red.artem.cinema.ui.theme.Surface
import red.artem.cinema.ui.theme.TextMain
import red.artem.cinema.ui.theme.TextSecondary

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

    LaunchedEffect(filename, api) {
        try {
            val list = api.movies(folder)
            item = list.firstOrNull { it.filename == filename }
                ?: list.firstOrNull { it.id == filename }
        } catch (_: Exception) {
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { nav.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr(lang, "back"), tint = TextSecondary)
            }
            Text(title, color = TextMain, fontSize = 18.sp, letterSpacing = 1.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        val movie = item
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            // Постер
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Surface),
                contentAlignment = Alignment.Center,
            ) {
                if (movie != null && movie.poster.startsWith("http")) {
                    AsyncImage(
                        model = coil.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                            .data(movie.poster)
                            .crossfade(true)
                            .size(800)
                            .build(),
                        contentDescription = movie.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Accent.copy(alpha = 0.35f), modifier = Modifier.size(64.dp))
                }
            }
            Spacer(Modifier.height(20.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
            if (movie?.uploader != null && movie.uploader.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(movie.uploader, color = TextSecondary, fontSize = 13.sp)
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = {
                    val resume = movie?.progress?.time?.times(1000)?.toLong() ?: 0L
                    nav.navigate(
                        "player?server=${CinemaApi.enc(server)}" +
                            "&filename=${CinemaApi.enc(filename)}" +
                            "&title=${CinemaApi.enc(title)}" +
                            "&folder=${CinemaApi.enc(folder)}" +
                            "&resume=$resume"
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(tr(lang, "watch"), fontSize = 14.sp, letterSpacing = 2.sp)
            }

            if (movie?.progress?.time != null && movie.progress.time > 0) {
                Spacer(Modifier.height(10.dp))
                Text("${tr(lang, "resumeAt")} ${fmtTime(movie.progress.time)}", color = TextSecondary, fontSize = 12.sp)
            }

            if (movie?.synopsis != null && movie.synopsis.isNotBlank()) {
                Spacer(Modifier.height(24.dp))
                Text(tr(lang, "description"), color = TextSecondary, fontSize = 12.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(8.dp))
                Text(movie.synopsis, color = TextMain.copy(alpha = 0.85f), fontSize = 14.sp, lineHeight = 21.sp)
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

private fun fmtTime(sec: Double): String {
    val s = sec.toLong()
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec2 = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec2) else "%d:%02d".format(m, sec2)
}