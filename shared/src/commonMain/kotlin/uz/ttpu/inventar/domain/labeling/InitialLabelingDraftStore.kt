package uz.ttpu.inventar.domain.labeling

/** Where the one open initial-labeling room is kept between app launches (D37). */
interface InitialLabelingDraftStore {
    fun load(): InitialLabelingDraft?
    fun save(draft: InitialLabelingDraft)
    fun clear()
}

