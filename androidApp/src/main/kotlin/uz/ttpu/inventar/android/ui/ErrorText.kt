package uz.ttpu.inventar.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.i18n.Language
import uz.ttpu.inventar.core.i18n.message

/** Current UI language, following the per-app locale the user picked (NFT-4.1). */
@Composable
@ReadOnlyComposable
fun currentLanguage(): Language = Language.fromTag(LocalConfiguration.current.locales[0].toLanguageTag())

/** Shared, translated error text (same wording as iOS). */
@Composable
@ReadOnlyComposable
fun AppError.text(): String = message(currentLanguage())
