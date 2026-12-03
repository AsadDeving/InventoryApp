package uz.ttpu.inventar.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Status colours Material doesn't have slots for (chips like "Foydalanishda", "Ta'mirda"). */
@Immutable
data class StatusColors(
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val errorContainer: Color = LightTokens.SurfaceErrorSubtle,
    val onErrorContainer: Color = LightTokens.TextErrorInverted,
    val warningBorder: Color = LightTokens.BorderWarning,
    val infoBorder: Color = LightTokens.BorderActionPrimary,
    val borderAccent: Color = LightTokens.BorderActionPrimary,
    val successBorder: Color = LightTokens.BorderSuccess,
    val secondaryBorder: Color = LightTokens.BorderSecondary,
    val accent: Color = LightTokens.SurfaceAccent,
    val textSecondary: Color = LightTokens.TextSecondary,
)

internal val LightColors: ColorScheme = with(LightTokens) {
    lightColorScheme(
        primary = ActionPrimary,
        onPrimary = OnAction,
        primaryContainer = SurfaceInfoSubtle,
        onPrimaryContainer = TextInfo,
        secondaryContainer = ActionSecondary,
        onSecondaryContainer = TextPrimary,
        background = SurfaceSecondary,
        onBackground = TextPrimary,
        surface = SurfacePrimary,
        onSurface = TextPrimary,
        surfaceVariant = SurfaceSecondarySubtle,
        onSurfaceVariant = TextTertiary,
        surfaceContainer = SurfacePrimary,
        outline = BorderTertiary,
        outlineVariant = BorderPrimary,
        error = TextError,
        onError = OnAction,
        errorContainer = SurfaceErrorSubtle,
    )
}

internal val DarkColors: ColorScheme = with(DarkTokens) {
    darkColorScheme(
        primary = ActionPrimary,
        onPrimary = OnAction,
        primaryContainer = SurfaceInfoSubtle,
        onPrimaryContainer = TextInfoInverted,
        secondaryContainer = ActionSecondary,
        onSecondaryContainer = TextPrimary,
        background = SurfaceSecondary,
        onBackground = TextPrimary,
        surface = SurfacePrimary,
        onSurface = TextPrimary,
        surfaceVariant = SurfaceSecondarySubtle,
        onSurfaceVariant = TextTertiary,
        surfaceContainer = SurfacePrimarySubtle,
        outline = BorderPrimaryLight,
        outlineVariant = BorderPrimary,
        error = TextError,
        onError = OnAction,
        errorContainer = SurfaceErrorSubtle,
        onErrorContainer = TextErrorInverted,
    )
}

private val LightStatus = with(LightTokens) {
    StatusColors(
        successContainer = SurfaceSuccessSubtle,
        onSuccessContainer = TextSuccessInverted,
        warningContainer = SurfaceWarningSubtle,
        onWarningContainer = TextWarningInverted,
        infoContainer = SurfaceInfoSubtle,
        onInfoContainer = TextInfo,
        errorContainer = SurfaceErrorSubtle,
        onErrorContainer = TextErrorInverted,
        warningBorder = BorderWarning,
        infoBorder = BorderActionPrimary,
        successBorder = BorderSuccess,
        secondaryBorder = BorderSecondary,
        accent = SurfaceAccent,
        textSecondary = TextSecondary,
    )
}
private val DarkStatus = with(DarkTokens) {
    StatusColors(
        successContainer = SurfaceSuccess,
        onSuccessContainer = OnAction,
        warningContainer = SurfaceWarningSubtle,
        onWarningContainer = TextWarningInverted,
        infoContainer = SurfaceInfoSubtle,
        onInfoContainer = TextInfoInverted,
        errorContainer = SurfaceErrorSubtle,
        onErrorContainer = TextErrorInverted,
        warningBorder = BorderWarning,
        infoBorder = ActionPrimary,
        successBorder = BorderSuccess,
        secondaryBorder = BorderSecondary,
        accent = SurfaceAccent,
        textSecondary = TextSecondary,
    )
}

private val LocalStatusColors = staticCompositionLocalOf { LightStatus }

private val InventarShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.r4),
    small = RoundedCornerShape(Radius.r8),
    medium = RoundedCornerShape(Radius.r12),
    large = RoundedCornerShape(Radius.r16),
)

/** App theme built from the Figma tokens (K1.4). Contrast checked against WCAG AA in ThemeContrastTest (NFT-4.4). */
@Composable
fun InventarTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStatusColors provides if (darkTheme) DarkStatus else LightStatus) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = InventarTypography,
            shapes = InventarShapes,
            content = content,
        )
    }
}

object InventarThemeExtras {
    val status: StatusColors
        @Composable @ReadOnlyComposable
        get() = LocalStatusColors.current
}
