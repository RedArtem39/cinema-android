@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package red.artem.cinema.ui

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import red.artem.cinema.data.CinemaApi
import red.artem.cinema.data.LocalNetworkScanner
import red.artem.cinema.i18n.Lang
import red.artem.cinema.i18n.tr

@Composable
fun ServerScreen(nav: NavHostController, ctx: Context, lang: Lang) {
    val prefs = remember { ctx.getSharedPreferences("cinema", Context.MODE_PRIVATE) }
    val savedServer = prefs.getString("server", "").orEmpty()
    var server by remember { mutableStateOf(savedServer) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    // автоскан
    var scanning by remember { mutableStateOf(false) }
    var scanProgress by remember { mutableIntStateOf(0) }
    var foundServers by remember { mutableStateOf<List<String>>(emptyList()) }
    var scanError by remember { mutableStateOf<String?>(null) }

    fun connect() {
        val url = server.trim().let { if (it.startsWith("http")) it else "http://$it" }
        busy = true
        error = null
        scope.launch {
            try {
                val api = CinemaApi(url)
                val items = withContext(Dispatchers.IO) { api.movies() }
                items.size // сервер жив — пускаем даже если библиотека пустая
                prefs.edit().putString("server", url).apply()
                nav.navigate("library?server=${CinemaApi.enc(url)}") {
                    popUpTo("server") { inclusive = true }
                }
            } catch (e: Exception) {
                error = "${tr(lang, "connectFailed")}: ${e.message ?: e::class.simpleName}"
            } finally {
                busy = false
            }
        }
    }

    fun startScan() {
        if (scanning) return
        scanning = true
        scanError = null
        foundServers = emptyList()
        scope.launch {
            val local = withContext(Dispatchers.IO) {
                LocalNetworkScanner.localIpv4()
            }
            if (local == null) {
                scanError = tr(lang, "noNetwork")
                scanning = false
                return@launch
            }
            val results = withContext(Dispatchers.IO) {
                LocalNetworkScanner.scan(
                    onProgress = { c, _ -> scanProgress = c }
                )
            }
            foundServers = results
            if (results.isEmpty()) {
                scanError = tr(lang, "noServerFound")
            } else if (results.size == 1) {
                // один сервер — подключаемся сразу
                server = results.first()
                connect()
            }
            scanning = false
        }
    }

    val h = ButtonDefaults.MediumContainerHeight
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier
                .align(Alignment.Center)
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Logo()
            Spacer(Modifier.height(24.dp))
            Text("Cinema", style = MaterialTheme.typography.displayMediumEmphasized)
            Text(
                tr(lang, "serverHint"),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))

            OutlinedTextField(
                value = server,
                onValueChange = { server = it; error = null },
                singleLine = true,
                isError = error != null,
                label = { Text(tr(lang, "serverPlaceholder")) },
                placeholder = { Text("192.168.0.10:5000") },
                supportingText = error?.let { { Text(it) } },
                leadingIcon = { Icon(Icons.Rounded.Dns, null) },
                shape = MaterialTheme.shapes.largeIncreased,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { connect() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))

            Button(
                onClick = ::connect,
                enabled = !busy && server.isNotBlank(),
                shapes = ButtonDefaults.shapesFor(h),
                contentPadding = ButtonDefaults.contentPaddingFor(h),
                modifier = Modifier.fillMaxWidth().heightIn(min = h),
            ) {
                if (busy) LoadingIndicator(Modifier.size(28.dp))
                else Text(tr(lang, "connect"), style = ButtonDefaults.textStyleFor(h))
            }
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = ::startScan,
                enabled = !scanning && !busy,
                shapes = ButtonDefaults.shapesFor(h),
                contentPadding = ButtonDefaults.contentPaddingFor(h),
                modifier = Modifier.fillMaxWidth().heightIn(min = h),
            ) {
                if (scanning) LoadingIndicator(Modifier.size(28.dp))
                else Icon(Icons.Rounded.WifiFind, null, Modifier.size(ButtonDefaults.iconSizeFor(h)))
                Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(h)))
                Text(
                    if (scanning) "${tr(lang, "scanning")} $scanProgress/254" else tr(lang, "findServer"),
                    style = ButtonDefaults.textStyleFor(h),
                )
            }

            AnimatedVisibility(scanError != null) {
                Text(
                    scanError.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            if (foundServers.size > 1) {
                SectionTitle(tr(lang, "serversFound"), Modifier.fillMaxWidth().padding(top = 24.dp))
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    foundServers.forEachIndexed { i, addr ->
                        SegmentedListItem(
                            onClick = { server = addr; connect() },
                            shapes = ListItemDefaults.segmentedShapes(i, foundServers.size),
                            leadingContent = { Icon(Icons.Rounded.Dns, null) },
                        ) { Text(addr.removePrefix("http://")) }
                    }
                }
            }
        }
        IconButton(
            onClick = { nav.navigate("settings") },
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
        ) { Icon(Icons.Rounded.Settings, tr(lang, "settings")) }
    }
}

/** Медленно вращающаяся «печенька» — катушка плёнки. */
@Composable
private fun Logo() {
    val angle by rememberInfiniteTransition(label = "logo").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing)),
        label = "angle",
    )
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(136.dp)
                .graphicsLayer { rotationZ = angle }
                .background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Cookie9Sided.toShape()),
        )
        Icon(
            Icons.Rounded.PlayArrow, null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(64.dp),
        )
    }
}
