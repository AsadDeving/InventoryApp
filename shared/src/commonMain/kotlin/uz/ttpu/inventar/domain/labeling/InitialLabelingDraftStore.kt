package uz.ttpu.inventar.domain.labeling

import uz.ttpu.inventar.network.AppJson
import uz.ttpu.inventar.platform.SecureStore

/** Where the one open initial-labeling room is kept between app launches (D37). */
interface InitialLabelingDraftStore {
    fun load(): InitialLabelingDraft?
    fun save(draft: InitialLabelingDraft)
    fun clear()
}

/**
 * Stored encrypted (Keystore / Keychain) because it lists who is responsible for what.
 * One room is a few KB; the bulk offline database for counting is SQLDelight + SQLCipher (K4.1).
 * A corrupt or incompatible draft is dropped rather than crashing the screen.
 */
class SecureInitialLabelingDraftStore(private val store: SecureStore) : InitialLabelingDraftStore {
    override fun load(): InitialLabelingDraft? =
        store.get(KEY)?.let { raw ->
            runCatching { AppJson.decodeFromString(InitialLabelingDraft.serializer(), raw) }
                .onFailure { store.remove(KEY) }
                .getOrNull()
        }

    override fun save(draft: InitialLabelingDraft) = store.put(KEY, AppJson.encodeToString(InitialLabelingDraft.serializer(), draft))

    override fun clear() = store.remove(KEY)

    private companion object {
        const val KEY = "draft.initialLabeling.v1"
    }
}
