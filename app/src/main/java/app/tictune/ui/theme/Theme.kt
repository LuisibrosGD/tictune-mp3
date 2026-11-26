package app.tictune.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import app.tictune.core.model.AppPalette
import app.tictune.core.model.ThemeMode

@Composable
fun TicTuneTheme(
    palette: AppPalette,
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val dark = resolveDarkTheme(themeMode)
    MaterialTheme(
        colorScheme = colorSchemeFor(palette, dark),
        typography = TicTuneTypography,
        content = content,
    )
}

@Composable
fun resolveDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}