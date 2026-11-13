package uz.ttpu.inventar.android.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Design tokens copied from Figma variables (file aTxyqccHeit5KUx563mPn4):
 * light = mobile frame 16:1184, dark = frame 18:1405. Names match Figma so designers and
 * developers talk about the same thing. Change values here, not in screens.
 */
internal object LightTokens {
    val TextPrimary = Color(0xFF121212)
    val TextSecondary = Color(0xFF3A3A3F)
    val TextTertiary = Color(0xFF64646B)
    val TextInfo = Color(0xFF1F49A4)
    val TextSuccessInverted = Color(0xFF116435)
    val TextWarningInverted = Color(0xFF745506)
    val TextError = Color(0xFFD92D20)
    val TextErrorInverted = Color(0xFF922119)
    val ActionPrimary = Color(0xFF2457C5)
    val ActionSecondary = Color(0xFFEFEFF1)
    val OnAction = Color(0xFFFFFFFF)
    val SurfacePrimary = Color(0xFFFFFFFF)
    val SurfaceSecondary = Color(0xFFF7F7F8)
    val SurfaceSecondarySubtle = Color(0xFFEFEFF1)
    val SurfaceInfoSubtle = Color(0xFFF0F3FB)
    val SurfaceSuccessSubtle = Color(0xFFEFF7F2)
    val SurfaceWarningSubtle = Color(0xFFFDF8ED)
    val SurfaceErrorSubtle = Color(0xFFFCF0EF)
    val SurfaceAccent = Color(0xFF1C9C83)
    val BorderPrimary = Color(0xFFE4E4E7)
    val BorderSecondary = Color(0xFFD4D4D8)
    val BorderTertiary = Color(0xFFA9A9B1)
    val BorderActionPrimary = Color(0xFF2457C5)
    val BorderWarning = Color(0xFFB98602)
    val BorderSuccess = Color(0xFF1E874C)
}

internal object DarkTokens {
    val TextPrimary = Color(0xFFF7F7F8)
    val TextSecondary = Color(0xFFD4D4D8)
    val TextTertiary = Color(0xFF8B8B93)
    val TextInfo = Color(0xFF7C9ADC)
    val TextSuccess = Color(0xFF137A3F)
    // Figma dark uses #D92D20, which is only 3.7:1 on #181818 (fails WCAG AA, NFT-4.4).
    // Lighter red until the designer updates the token; ThemeContrastTest guards it.
    val TextError = Color(0xFFF97066)
    val ActionPrimary = Color(0xFF2457C5)
    val ActionSecondary = Color(0xFF4B4B51)
    val OnAction = Color(0xFFFFFFFF)
    val SurfacePrimary = Color(0xFF181818)
    val SurfacePrimarySubtle = Color(0xFF1F1F1F)
    val SurfaceSecondary = Color(0xFF000000)
    val SurfaceSecondarySubtle = Color(0xFF313131)
    val SurfaceInfoSubtle = Color(0xFFCFDAF2)
    val SurfaceWarningSubtle = Color(0xFFFBF2DB)
    val SurfaceErrorSubtle = Color(0xFFFAE2E0)
    val SurfaceAccent = Color(0xFF1C9C83)
    val TextInfoInverted = Color(0xFF1A3C86)
    val TextWarningInverted = Color(0xFF745506)
    val TextErrorInverted = Color(0xFF701B16)
    val BorderPrimary = Color(0xFF313131)
    val BorderSecondary = Color(0xFF3A3A3F)
    val BorderPrimaryLight = Color(0xFF3A3A3F)
    val BorderWarning = Color(0xFFB98602)
    val BorderSuccess = Color(0xFF16934A)
    val SurfaceSuccess = Color(0xFF16934A)
}

/** Figma "spacing" tokens (the number is the token name, value in dp). */
object Spacing {
    val s25 = 2.dp
    val s50 = 4.dp
    val s60 = 6.dp
    val s75 = 8.dp
    val s80 = 10.dp
    val s100 = 12.dp
    val s150 = 14.dp
    val s200 = 16.dp
    val s250 = 20.dp
    val s300 = 24.dp
    val s400 = 32.dp
    val s500 = 40.dp
}

/** Figma "radius" tokens. */
object Radius {
    val r2 = 2.dp
    val r4 = 4.dp
    val r6 = 6.dp
    val r8 = 8.dp
    val r12 = 12.dp
    val r16 = 16.dp
    val r24 = 24.dp
    val full = 999.dp
}
