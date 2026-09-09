package red.artem.cinema.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import red.artem.cinema.data.CinemaApi
import red.artem.cinema.i18n.Lang
import red.artem.cinema.i18n.tr
import red.artem.cinema.ui.theme.Accent
import red.artem.cinema.ui.theme.Bg
import red.artem.cinema.ui.theme.Danger
import red.artem.cinema.ui.theme.Surface
import red.artem.cinema.ui.theme.TextMain
import red.artem.cinema.ui.theme.TextSecondary

val CinemaColors = darkColorScheme(
    primary = Accent,
    onPrimary = Bg,
    background = Bg,
    onBackground = TextMain,
    surface = Surface,
    onSurface = TextMain,
    surfaceVariant = Surface,
    onSurfaceVariant = TextSecondary,
    error = Danger,
)

@Composable
fun App() {
    MaterialTheme(colorScheme = CinemaColors) {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val nav = rememberNavController()
        val prefs = remember { ctx.getSharedPreferences("cinema", android.content.Context.MODE_PRIVATE) }
        var lang by remember { mutableStateOf(red.artem.cinema.i18n.Lang.byCode(prefs.getString("lang", "ru"))) }

        NavHost(
            navController = nav,
            startDestination = "server",
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .background(Bg)
        ) {
            composable("server") { ServerScreen(nav, ctx, lang) }
            composable("settings") { SettingsScreen(nav, ctx, lang) { lang = it } }
            composable(
                "library?server={server}&folder={folder}",
                arguments = listOf(
                    navArgument("server") { type = NavType.StringType; defaultValue = "" },
                    navArgument("folder") { type = NavType.StringType; defaultValue = "" },
                )
            ) { backStack ->
                val server = backStack.arguments?.getString("server").orEmpty()
                LibraryScreen(
                    nav = nav,
                    api = rememberApi(server),
                    server = server,
                    folder = backStack.arguments?.getString("folder").orEmpty(),
                    lang = lang,
                )
            }
            composable(
                "detail?server={server}&filename={filename}&title={title}&folder={folder}",
                arguments = listOf(
                    navArgument("server") { type = NavType.StringType; defaultValue = "" },
                    navArgument("filename") { type = NavType.StringType; defaultValue = "" },
                    navArgument("title") { type = NavType.StringType; defaultValue = "" },
                    navArgument("folder") { type = NavType.StringType; defaultValue = "" },
                )
            ) { backStack ->
                val server = backStack.arguments?.getString("server").orEmpty()
                DetailScreen(
                    nav = nav,
                    api = rememberApi(server),
                    server = server,
                    filename = backStack.arguments?.getString("filename").orEmpty(),
                    title = backStack.arguments?.getString("title").orEmpty(),
                    folder = backStack.arguments?.getString("folder").orEmpty(),
                    lang = lang,
                )
            }
            composable(
                "player?server={server}&filename={filename}&title={title}&folder={folder}&resume={resume}",
                arguments = listOf(
                    navArgument("server") { type = NavType.StringType; defaultValue = "" },
                    navArgument("filename") { type = NavType.StringType; defaultValue = "" },
                    navArgument("title") { type = NavType.StringType; defaultValue = "" },
                    navArgument("folder") { type = NavType.StringType; defaultValue = "" },
                    navArgument("resume") { type = NavType.StringType; defaultValue = "0" },
                )
            ) { backStack ->
                val api = rememberApi(backStack.arguments?.getString("server").orEmpty())
                PlayerScreen(
                    api = api,
                    filename = backStack.arguments?.getString("filename").orEmpty(),
                    title = backStack.arguments?.getString("title").orEmpty(),
                    folder = backStack.arguments?.getString("folder").orEmpty(),
                    resumeMs = (backStack.arguments?.getString("resume")?.toLongOrNull() ?: 0L),
                    lang = lang,
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
}

@Composable
fun rememberApi(server: String): CinemaApi {
    val api = remember(server) { CinemaApi(server) }
    DisposableEffect(server) {
        onDispose { }
    }
    return api
}