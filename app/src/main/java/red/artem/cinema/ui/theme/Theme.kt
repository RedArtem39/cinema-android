package red.artem.cinema.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class ThemeMode(val code: String, val labelKey: String) {
    SYSTEM("system", "themeSystem"),
    LIGHT("light", "themeLight"),
    DARK("dark", "themeDark");

    companion object {
        fun byCode(code: String?): ThemeMode = entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

val dynamicColorSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

// Своя палитра: тёплый свет проектора. Работает, когда цвета обоев выключены или недоступны.
private val CinemaDark = darkColorScheme(
    primary = Color(0xFFFFB59B),
    onPrimary = Color(0xFF5B1B02),
    primaryContainer = Color(0xFF7D3013),
    onPrimaryContainer = Color(0xFFFFDBCF),
    secondary = Color(0xFFF0BE6D),
    onSecondary = Color(0xFF432C00),
    secondaryContainer = Color(0xFF5F4100),
    onSecondaryContainer = Color(0xFFFFDEAA),
    tertiary = Color(0xFFE5B6F2),
    onTertiary = Color(0xFF452153),
    tertiaryContainer = Color(0xFF5E386B),
    onTertiaryContainer = Color(0xFFF9D8FF),
    background = Color(0xFF17110F),
    onBackground = Color(0xFFEFDFDA),
    surface = Color(0xFF17110F),
    onSurface = Color(0xFFEFDFDA),
    surfaceVariant = Color(0xFF53433E),
    onSurfaceVariant = Color(0xFFD8C2BB),
    surfaceContainerLowest = Color(0xFF110C0A),
    surfaceContainerLow = Color(0xFF201A17),
    surfaceContainer = Color(0xFF251E1B),
    surfaceContainerHigh = Color(0xFF302825),
    surfaceContainerHighest = Color(0xFF3B332F),
    outline = Color(0xFFA08D86),
    outlineVariant = Color(0xFF53433E),
)

private val CinemaLight = lightColorScheme(
    primary = Color(0xFF9B4528),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCF),
    onPrimaryContainer = Color(0xFF7D3013),
    secondary = Color(0xFF7D5700),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDEAA),
    onSecondaryContainer = Color(0xFF5F4100),
    tertiary = Color(0xFF775084),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF9D8FF),
    onTertiaryContainer = Color(0xFF5E386B),
    background = Color(0xFFFFF8F6),
    onBackground = Color(0xFF231917),
    surface = Color(0xFFFFF8F6),
    onSurface = Color(0xFF231917),
    surfaceVariant = Color(0xFFF5DED6),
    onSurfaceVariant = Color(0xFF53433E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFF1EC),
    surfaceContainer = Color(0xFFFCEAE4),
    surfaceContainerHigh = Color(0xFFF7E4DE),
    surfaceContainerHighest = Color(0xFFF1DFD9),
    outline = Color(0xFF85736D),
    outlineVariant = Color(0xFFD8C2BB),
)

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
private fun scheme(dark: Boolean, dynamic: Boolean): ColorScheme {
    if (dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val ctx = LocalContext.current
        return if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    }
    return if (dark) CinemaDark else CinemaLight
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CinemaTheme(dark: Boolean, dynamic: Boolean, content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = scheme(dark, dynamic),
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
