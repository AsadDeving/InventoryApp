package uz.ttpu.inventar.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * Placeholder Material 3 theme. K1.4 replaces these with the Figma tokens
 * (file aTxyqccHeit5KUx563mPn4) and checks WCAG AA contrast (NFT-4.4).
 */
@Composable
fun InventarTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}
