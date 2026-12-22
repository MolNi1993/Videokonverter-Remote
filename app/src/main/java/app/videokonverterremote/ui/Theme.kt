package app.videokonverterremote.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Bernstein des Videokonverters: Fortschritt. */
val Amber = Color(0xFFF0941F)
val Done = Color(0xFF2FA36B)

// Graphitblau, Bernstein und Petrol wie im Videokonverter
private val Light = lightColorScheme(
    primary = Color(0xFF2F3A5C), onPrimary = Color.White, primaryContainer = Color(0xFFFFE6C2), onPrimaryContainer = Color(0xFF2B1A00),
    secondary = Color(0xFF0B7A75), onSecondary = Color.White, secondaryContainer = Color(0xFFD3EFEC), onSecondaryContainer = Color(0xFF00302D),
    tertiary = Color(0xFF8A5300), background = Color(0xFFF3F5F9), surface = Color(0xFFF3F5F9), onSurface = Color(0xFF1A1F2B),
    onSurfaceVariant = Color(0xFF545C70), surfaceVariant = Color(0xFFDDE2EB), outline = Color(0xFF788096), outlineVariant = Color(0xFFCCD2DE),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color(0xFFEAEDF4),
    surfaceContainerHigh = Color(0xFFE3E7EF), surfaceContainerHighest = Color(0xFFDDE2EB),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFFFB74D), onPrimary = Color(0xFF2B1A00), primaryContainer = Color(0xFF2F3854), onPrimaryContainer = Color(0xFFF5F1E8),
    secondary = Color(0xFF5FD4CC), onSecondary = Color(0xFF00302D), secondaryContainer = Color(0xFF1F4A4B), onSecondaryContainer = Color(0xFFD3EFEC),
    tertiary = Color(0xFFFFC56B), background = Color(0xFF141822), surface = Color(0xFF141822), onSurface = Color(0xFFE8E6E1),
    onSurfaceVariant = Color(0xFFA9B0C2), surfaceVariant = Color(0xFF363E55), outline = Color(0xFF858DA3), outlineVariant = Color(0xFF363E55),
    surfaceContainerLowest = Color(0xFF0F131B), surfaceContainerLow = Color(0xFF1D2230), surfaceContainer = Color(0xFF202637),
    surfaceContainerHigh = Color(0xFF283044), surfaceContainerHighest = Color(0xFF323B52),
)

@Composable
fun RemoteTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
