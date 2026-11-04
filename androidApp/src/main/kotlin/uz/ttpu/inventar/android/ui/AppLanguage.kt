package uz.ttpu.inventar.android.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import uz.ttpu.inventar.core.i18n.Language

/**
 * NFT-4.1: the user picks uz / ru / en inside the app, independent of the phone's language.
 * AppCompat stores the choice and recreates the activity, so every string updates at once.
 */
object AppLanguage {
    fun set(language: Language) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
    }
}
