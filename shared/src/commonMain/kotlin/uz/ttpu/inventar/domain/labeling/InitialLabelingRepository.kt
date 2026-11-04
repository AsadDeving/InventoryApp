package uz.ttpu.inventar.domain.labeling

/** A room and the imported records expected in it (FT-1.4). */
data class RoomExpected(val room: RoomInfo, val items: List<ExpectedItem>)

/** One finished room (FT-1.5). */
data class InitialLabelingSubmission(
    val clientId: String,
    val links: List<LabelLink>,
    val extras: List<ExtraObject>,
    val missingItemIds: List<String>,
)

/** What the server accepted for a room. */
data class LabelingReceipt(val linked: Int, val extras: Int, val missing: Int)

/** K2.4 initial labeling. */
interface InitialLabelingRepository {
    suspend fun expected(roomId: String): Result<RoomExpected>
    suspend fun submit(roomId: String, submission: InitialLabelingSubmission): Result<LabelingReceipt>
}
