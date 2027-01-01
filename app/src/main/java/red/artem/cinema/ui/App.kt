package red.artem.cinema.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import red.artem.cinema.data.CinemaApi
import red.artem.cinema.i18n.Lang
import red.artem.cinema.ui.theme.CinemaTheme
import red.artem.cinema.ui.theme.ThemeMode
import red.artem.cinema.ui.theme.isDark

private const val NAV_FADE_MS = 200

private fun route(name: String, vararg args: Pair<String, String>) =
    "$name?" + args.joinToString("&") { (k, v) -> "$k=${CinemaApi.enc(v)}" }

fun libraryRoute(server: String, folder: String = "") =
    route("library", "server" to server, "folder" to folder)

fun searchRoute(server: String) = route("search", "server" to server)

fun detailRoute(server: String, filename: String, title: String, folder: String) =
    route("detail", "server" to server, "filename" to filename, "title" to title, "folder" to folder)

fun playerRoute(server: String, filename: String, title: String, folder: String, restart: Boolean) =
    route(
        "player", "server" to server, "filename" to filename, "title" to title,
        "folder" to folder, "restart" to restart.toString(),
    )

private fun pattern(name: String, vararg keys: String) =
    "$name?" + keys.joinToString("&") { "$it={$it}" }

private fun args(vararg keys: String) =
    keys.map { navArgument(it) { type = NavType.StringType; defaultValue = "" } }

private fun NavBackStackEntry.str(key: String) = arguments?.getString(key).orEmpty()

@Composable
fun App() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("cinema", Context.MODE_PRIVATE) }
    var lang by remember { mutableStateOf(Lang.byCode(prefs.getString("lang", "ru"))) }
    var themeMode by remember { mutableStateOf(ThemeMode.byCode(prefs.getString("theme", null))) }
    var dynamicColor by remember { mutableStateOf(prefs.getBoolean("dynamicColor", true)) }

    val dark = isDark(themeMode)
    val activity = LocalActivity.current as? ComponentActivity
    LaunchedEffect(dark, activity) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
        activity?.enableEdgeToEdge(style, style)
    }

    CinemaTheme(dark, dynamicColor) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            val nav = rememberNavController()
            NavHost(
                nav,
                startDestination = "server",
                modifier = Modifier.fillMaxSize(),
                // стандартные 700 мс ощущаются как тормоза
                enterTransition = { fadeIn(tween(NAV_FADE_MS)) },
                exitTransition = { fadeOut(tween(NAV_FADE_MS)) },
            ) {
                composable("server") { ServerScreen(nav, ctx, lang) }
                composable("settings") {
                    SettingsScreen(
                        lang = lang,
                        themeMode = themeMode,
                        dynamicColor = dynamicColor,
                        onLang = { lang = it; prefs.edit().putString("lang", it.code).apply() },
                        onTheme = { themeMode = it; prefs.edit().putString("theme", it.code).apply() },
                        onDynamicColor = { dynamicColor = it; prefs.edit().putBoolean("dynamicColor", it).apply() },
                        onBack = { nav.popBackStack() },
                    )
                }
                composable(pattern("library", "server", "folder"), args("server", "folder")) {
                    LibraryScreen(nav, rememberApi(it.str("server")), it.str("server"), it.str("folder"), lang)
                }
                composable(pattern("search", "server"), args("server")) {
                    SearchScreen(nav, rememberApi(it.str("server")), it.str("server"), lang)
                }
                composable(
                    pattern("detail", "server", "filename", "title", "folder"),
                    args("server", "filename", "title", "folder"),
                ) {
                    DetailScreen(
                        nav, rememberApi(it.str("server")), it.str("server"),
                        it.str("filename"), it.str("title"), it.str("folder"), lang,
                    )
                }
                composable(
                    pattern("player", "server", "filename", "title", "folder", "restart"),
                    args("server", "filename", "title", "folder", "restart"),
                    // пока идёт анимация, экран ещё жив — видео висело бы поверх
                    popExitTransition = { ExitTransition.None },
                ) {
                    // плеер всегда тёмный: светлые панели поверх видео слепят
                    CinemaTheme(dark = true, dynamic = dynamicColor) {
                        PlayerScreen(
                            api = rememberApi(it.str("server")),
                            filename = it.str("filename"),
                            title = it.str("title"),
                            folder = it.str("folder"),
                            restart = it.str("restart") == "true",
                            lang = lang,
                            onBack = { nav.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun rememberApi(server: String): CinemaApi = remember(server) { CinemaApi(server) }
