package com.dimsotis.forgedesk.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.dimsotis.forgedesk.data.AccordeeAccent
import com.dimsotis.forgedesk.data.AccordeeMode

@Composable
fun ForgeDeskTheme(
    mode: AccordeeMode,
    accent: AccordeeAccent,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        AccordeeMode.DARK -> true
        AccordeeMode.LIGHT -> false
        AccordeeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val scheme = if (dark) {
        darkColorScheme(
            primary = accent.dark,
            onPrimary = Color(0xFF061611),
            background = Color(0xFF0D1412),
            surface = Color(0xFF141D1A),
            surfaceVariant = Color(0xFF1E2926),
            onSurface = Color(0xFFEDF4F1),
            onSurfaceVariant = Color(0xFF9FB0AA),
        )
    } else {
        lightColorScheme(
            primary = accent.light,
            onPrimary = Color.White,
            background = Color(0xFFF5F7F5),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFE7EDE9),
            onSurface = Color(0xFF13201B),
            onSurfaceVariant = Color(0xFF4F6059),
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        content = content,
    )
}
