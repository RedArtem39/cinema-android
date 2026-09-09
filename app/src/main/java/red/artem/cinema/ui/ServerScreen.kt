package red.artem.cinema.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import red.artem.cinema.data.CinemaApi
import red.artem.cinema.data.LocalNetworkScanner
import red.artem.cinema.i18n.Lang
import red.artem.cinema.i18n.tr
import red.artem.cinema.ui.theme.Accent
import red.artem.cinema.ui.theme.Bg
import red.artem.cinema.ui.theme.Border
import red.artem.cinema.ui.theme.Danger
import red.artem.cinema.ui.theme.Surface
import red.artem.cinema.ui.theme.SurfaceHi
import red.artem.cinema.ui.theme.TextMain
import red.artem.cinema.ui.theme.TextSecondary

@Composable
fun ServerScreen(nav: NavHostController, ctx: Context, lang: Lang) {
    val prefs = remember { ctx.getSharedPreferences("cinema", Context.MODE_PRIVATE) }
    val savedServer = prefs.getString("server", "") ?: "http://192.168."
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
                val items = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { api.movies() }
                items.size // сервер жив — пускаем даже если библиотека пустая
                prefs.edit().putString("server", url).apply()
                nav.navigate("library?server=${CinemaApi.enc(url)}") {
                    popUpTo("server") { inclusive = true }
                }
            } catch (e: Exception) {
                error = "${tr(lang, "connectFailed")} ${e.message ?: e::class.simpleName}"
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
            val local = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                LocalNetworkScanner.localIpv4()
            }
            if (local == null) {
                scanError = tr(lang, "noNetwork")
                scanning = false
                return@launch
            }
            val results = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // шестерёнка настроек — вверху справа (как крестик в плеере)
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd,
        ) {
            IconButton(onClick = { nav.navigate("settings") }) {
                Icon(Icons.Filled.Settings, contentDescription = tr(lang, "settings"), tint = TextSecondary)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("CINEMA", color = Accent, fontSize = 34.sp, letterSpacing = 8.sp)
        Spacer(Modifier.height(8.dp))
        Text(tr(lang, "serverHint"), color = TextSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(28.dp))

        OutlinedTextField(
            value = server,
            onValueChange = { server = it },
            singleLine = true,
            label = { Text(tr(lang, "serverPlaceholder"), color = TextSecondary) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextMain,
                unfocusedTextColor = TextMain,
                focusedBorderColor = Accent,
                unfocusedBorderColor = TextSecondary.copy(alpha = 0.4f),
                focusedContainerColor = Surface,
                unfocusedContainerColor = Surface,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))

        if (error != null) {
            Text(error.orEmpty(), color = Danger, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
        }

        Button(
            onClick = ::connect,
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(
                containerColor = Accent,
                contentColor = Bg,
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            if (busy) {
                CircularProgressIndicator(
                    color = Bg,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .width(20.dp)
                        .height(20.dp),
                )
            } else {
                Text(tr(lang, "connect"), fontSize = 14.sp, letterSpacing = 2.sp)
            }
        }
        Spacer(Modifier.height(12.dp))

        TextButton(
            onClick = ::startScan,
            enabled = !scanning && !busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (scanning) {
                CircularProgressIndicator(
                    color = Accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .width(18.dp)
                        .height(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text("${tr(lang, "scanning")} $scanProgress/254", color = TextSecondary, fontSize = 13.sp)
            } else {
                Text(tr(lang, "findServer"), color = Accent, fontSize = 14.sp, letterSpacing = 1.sp)
            }
        }

        if (scanError != null) {
            Spacer(Modifier.height(6.dp))
            Text(scanError.orEmpty(), color = TextSecondary, fontSize = 12.sp)
        }

        if (foundServers.size > 1) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = Border, thickness = 1.dp)
            Spacer(Modifier.height(10.dp))
            Text("${tr(lang, "serversFound")} ${foundServers.size}", color = TextSecondary, fontSize = 12.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(6.dp))
            LazyColumn {
                items(foundServers) { addr ->
                    Button(
                        onClick = {
                            server = addr
                            connect()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Surface,
                            contentColor = TextMain,
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                    ) {
                        Text(addr.removePrefix("http://"), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(tr(lang, "connectHint"), color = TextSecondary.copy(alpha = 0.7f), fontSize = 12.sp)
    }
}