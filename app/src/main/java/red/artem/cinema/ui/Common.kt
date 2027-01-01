@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package red.artem.cinema.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import red.artem.cinema.data.MovieItem
import red.artem.cinema.i18n.Lang
import red.artem.cinema.i18n.tr

/** 0:14, 12:05, 1:02:55 */
fun fmtTime(ms: Long): String {
    val s = ms.coerceAtLeast(0L) / 1000L
    val h = s / 3600
    val m = (s % 3600) / 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s % 60) else "%d:%02d".format(m, s % 60)
}

fun fmtTime(sec: Double): String = fmtTime((sec * 1000).toLong())

/** Обложка; пока грузится или если её нет — иконка в фигуре M3. */
@Composable
fun Poster(item: MovieItem?, modifier: Modifier = Modifier, iconSize: Dp = 72.dp) {
    val isFolder = item?.type == "folder"
    Box(
        modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        ShapedIcon(if (isFolder) Icons.Rounded.Folder else Icons.Rounded.Movie, iconSize, isFolder)
        if (item != null && item.poster.startsWith("http")) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(item.poster)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun ShapedIcon(icon: ImageVector, size: Dp, folder: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(size)
            .background(
                if (folder) colors.tertiaryContainer else colors.secondaryContainer,
                if (folder) MaterialShapes.Cookie4Sided.toShape() else MaterialShapes.Cookie9Sided.toShape(),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon, null,
            tint = if (folder) colors.onTertiaryContainer else colors.onSecondaryContainer,
            modifier = Modifier.size(size * 0.45f),
        )
    }
}

@Composable
fun BackButton(lang: Lang, onClick: () -> Unit) {
    FilledTonalIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        modifier = Modifier.padding(start = 8.dp, end = 4.dp),
    ) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr(lang, "back"))
    }
}

@Composable
fun LoadingPane(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        ContainedLoadingIndicator(Modifier.size(72.dp))
    }
}

@Composable
fun MessagePane(
    icon: ImageVector,
    title: String,
    details: String? = null,
    action: String? = null,
    modifier: Modifier = Modifier,
    onAction: () -> Unit = {},
) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        ShapedIcon(icon, 112.dp)
        Text(title, style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
        if (details != null) {
            Text(
                details,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Button(onClick = onAction, shapes = ButtonDefaults.shapes()) { Text(action) }
        }
    }
}

@Composable
fun Modifier.clipLarge(): Modifier = clip(MaterialTheme.shapes.largeIncreased)

/** Светлый вариант акцента — для рисования поверх тёмной обложки в любой теме. */
@Composable
fun lightPrimary(): Color = with(MaterialTheme.colorScheme) {
    if (surface.luminance() < 0.5f) primary else inversePrimary
}
