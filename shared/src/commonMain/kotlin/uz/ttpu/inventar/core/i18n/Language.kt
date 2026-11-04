package uz.ttpu.inventar.core.i18n

/** NFT-4.1: interface languages. Uzbek (Latin) is the default. */
enum class Language(val tag: String) {
    UZ("uz"),
    RU("ru"),
    EN("en"),
    ;

    companion object {
        /** Maps a BCP-47 tag like "ru-RU" to a supported language; anything unknown falls back to Uzbek. */
        fun fromTag(tag: String?): Language =
            entries.firstOrNull { tag?.lowercase()?.startsWith(it.tag) == true } ?: UZ
    }
}
