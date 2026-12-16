package io.github.professorengineergit.tentako.ui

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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import io.github.professorengineergit.tentako.core.ItemState
import io.github.professorengineergit.tentako.data.Palette
import io.github.professorengineergit.tentako.data.Settings
import io.github.professorengineergit.tentako.data.ThemeMode

/** GitHub's state colours, so open, merged and closed read the same as on the website. */
data class StateColors(val open: Color, val merged: Color, val closed: Color, val neutral: Color) {
    fun of(state: ItemState) = when (state) {
        ItemState.OPEN -> open
        ItemState.MERGED -> merged
        ItemState.CLOSED -> closed
        ItemState.DRAFT, ItemState.NOT_PLANNED, ItemState.UNKNOWN -> neutral
    }
}

private val LightStates = StateColors(Color(0xFF1A7F37), Color(0xFF8250DF), Color(0xFFCF222E), Color(0xFF59636E))
private val DarkStates = StateColors(Color(0xFF3FB950), Color(0xFFAB7DF8), Color(0xFFF85149), Color(0xFF9198A1))

val LocalStateColors = staticCompositionLocalOf { LightStates }
val LocalSettings = staticCompositionLocalOf { Settings() }

private val GitHubLight = lightColorScheme(
    primary = Color(0xFF0969DA), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF4FF), onPrimaryContainer = Color(0xFF0A3069),
    secondary = Color(0xFF59636E), onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAEEF2), onSecondaryContainer = Color(0xFF1F2328),
    tertiary = Color(0xFF8250DF), tertiaryContainer = Color(0xFFFBEFFF), onTertiaryContainer = Color(0xFF3E1F79),
    background = Color.White, onBackground = Color(0xFF1F2328),
    surface = Color.White, onSurface = Color(0xFF1F2328), onSurfaceVariant = Color(0xFF59636E),
    surfaceVariant = Color(0xFFF0F3F6),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF6F8FA),
    surfaceContainer = Color(0xFFF0F3F6), surfaceContainerHigh = Color(0xFFEAEEF2), surfaceContainerHighest = Color(0xFFE6EAEF),
    outline = Color(0xFFD1D9E0), outlineVariant = Color(0xFFE1E6EB),
    error = Color(0xFFCF222E),
)

private val GitHubDark = darkColorScheme(
    primary = Color(0xFF4493F8), onPrimary = Color(0xFF051D4D),
    primaryContainer = Color(0xFF0C2D6B), onPrimaryContainer = Color(0xFFCAE8FF),
    secondary = Color(0xFF9198A1), onSecondary = Color(0xFF0D1117),
    secondaryContainer = Color(0xFF262C36), onSecondaryContainer = Color(0xFFF0F6FC),
    tertiary = Color(0xFFAB7DF8), tertiaryContainer = Color(0xFF3C1E70), onTertiaryContainer = Color(0xFFEBDCFF),
    background = Color(0xFF0D1117), onBackground = Color(0xFFF0F6FC),
    surface = Color(0xFF0D1117), onSurface = Color(0xFFF0F6FC), onSurfaceVariant = Color(0xFF9198A1),
    surfaceVariant = Color(0xFF212830),
    surfaceContainerLowest = Color(0xFF010409), surfaceContainerLow = Color(0xFF151B23),
    surfaceContainer = Color(0xFF1A2029), surfaceContainerHigh = Color(0xFF212830), surfaceContainerHighest = Color(0xFF262C36),
    outline = Color(0xFF3D444D), outlineVariant = Color(0xFF2F353D),
    error = Color(0xFFF85149),
)

private val TentakoLight = lightColorScheme(
    primary = Color(0xFF4B3FBF), primaryContainer = Color(0xFFE3DFFF), onPrimaryContainer = Color(0xFF140067),
    secondary = Color(0xFF00696E), secondaryContainer = Color(0xFF9CF0F5), onSecondaryContainer = Color(0xFF002022),
    tertiary = Color(0xFF7D5260), tertiaryContainer = Color(0xFFFFD8E4), onTertiaryContainer = Color(0xFF31111D),
)

private val TentakoDark = darkColorScheme(
    primary = Color(0xFFC4BFFF), onPrimary = Color(0xFF25129A), primaryContainer = Color(0xFF3A2DA8),
    onPrimaryContainer = Color(0xFFE3DFFF), secondary = Color(0xFF4CD9E0), secondaryContainer = Color(0xFF004F53),
    tertiary = Color(0xFFEFB8C8), tertiaryContainer = Color(0xFF633B48),
)

fun isDark(settings: Settings, system: Boolean) = when (settings.theme) {
    ThemeMode.SYSTEM -> system
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TentakoTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = isDark(settings, isSystemInDarkTheme())
    val context = LocalContext.current
    var colors: ColorScheme = when {
        settings.palette == Palette.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        settings.palette == Palette.TENTAKO -> if (dark) TentakoDark else TentakoLight
        else -> if (dark) GitHubDark else GitHubLight
    }
    if (dark && settings.pureBlack) {
        colors = colors.copy(
            background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0B0B0B), surfaceContainer = Color(0xFF121212),
            surfaceContainerHigh = Color(0xFF1A1A1A), surfaceContainerHighest = Color(0xFF222222),
        )
    }
    MaterialExpressiveTheme(colorScheme = colors, motionScheme = MotionScheme.expressive()) {
        CompositionLocalProvider(
            LocalStateColors provides if (dark) DarkStates else LightStates,
            LocalSettings provides settings,
            content = content,
        )
    }
}
