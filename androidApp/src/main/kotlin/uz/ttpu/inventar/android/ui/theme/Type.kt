package uz.ttpu.inventar.android.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import uz.ttpu.inventar.android.R

/** Geist (SIL Open Font License), bundled so text looks the same on cheap phones without Google Play fonts. */
val Geist = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal),
    Font(R.font.geist_medium, FontWeight.Medium),
    Font(R.font.geist_semibold, FontWeight.SemiBold),
)

/** Inventory numbers (TTPU-AV-004311) are shown in Geist Mono in the design. */
val GeistMono = FontFamily(Font(R.font.geist_mono_medium, FontWeight.Medium))

private fun style(size: Int, line: Int, weight: FontWeight) =
    TextStyle(fontFamily = Geist, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = 0.sp)

/** Figma text styles → Material 3 slots. Comment = Figma style name. */
val InventarTypography = Typography(
    headlineLarge = style(30, 36, FontWeight.Normal), // Heading 4
    headlineMedium = style(24, 32, FontWeight.Normal), // Heading 5
    headlineSmall = style(20, 28, FontWeight.Normal), // Heading 6
    titleLarge = style(18, 28, FontWeight.Medium), // Title 2
    titleMedium = style(16, 24, FontWeight.Medium), // Title 3
    titleSmall = style(14, 20, FontWeight.Medium), // Title 4
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal), // Body 6 / Caption 2
    bodySmall = style(12, 16, FontWeight.Normal), // Caption 5
    labelLarge = style(14, 20, FontWeight.SemiBold), // Button-sm / Body 4
    labelMedium = style(12, 16, FontWeight.Medium), // Caption 4
    labelSmall = style(12, 16, FontWeight.SemiBold), // Caption 3
)

/** Figma "Caption Mono" for inventory numbers. */
val InventoryNumberStyle = TextStyle(fontFamily = GeistMono, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
