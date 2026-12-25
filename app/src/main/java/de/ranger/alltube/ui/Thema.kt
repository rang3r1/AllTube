package de.ranger.alltube.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val HELL = lightColorScheme(
    primary = Color(0xFF006D77), onPrimary = Color.White, primaryContainer = Color(0xFFD5EAEC), onPrimaryContainer = Color(0xFF00363B),
    secondary = Color(0xFF006D77), onSecondary = Color.White, secondaryContainer = Color(0xFFD5EAEC), onSecondaryContainer = Color(0xFF00363B),
    background = Color.White, onBackground = Color(0xFF0F1213), surface = Color.White, onSurface = Color(0xFF0F1213),
    surfaceVariant = Color(0xFFEEF1F2), onSurfaceVariant = Color(0xFF5C6568), outlineVariant = Color(0xFFDFE4E6),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEEF1F2), surfaceContainerHighest = Color(0xFFEEF1F2),
)
private val DUNKEL = darkColorScheme(
    primary = Color(0xFF5AD1DB), onPrimary = Color(0xFF00363B), primaryContainer = Color(0xFF17464B), onPrimaryContainer = Color(0xFFD5EAEC),
    secondary = Color(0xFF5AD1DB), onSecondary = Color(0xFF00363B), secondaryContainer = Color(0xFF17464B), onSecondaryContainer = Color(0xFFD5EAEC),
    background = Color(0xFF0E1213), onBackground = Color(0xFFF0F4F5), surface = Color(0xFF0E1213), onSurface = Color(0xFFF0F4F5),
    surfaceVariant = Color(0xFF252C2E), onSurfaceVariant = Color(0xFFA3ADB0), outlineVariant = Color(0xFF2D3537),
    surfaceContainerLowest = Color(0xFF0E1213), surfaceContainerLow = Color(0xFF161B1D), surfaceContainer = Color(0xFF0E1213),
    surfaceContainerHigh = Color(0xFF252C2E), surfaceContainerHighest = Color(0xFF252C2E),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AllTubeThema(dunkel: Boolean = isSystemInDarkTheme(), inhalt: @Composable () -> Unit) =
    MaterialExpressiveTheme(colorScheme = if (dunkel) DUNKEL else HELL, motionScheme = MotionScheme.expressive(), content = inhalt)
