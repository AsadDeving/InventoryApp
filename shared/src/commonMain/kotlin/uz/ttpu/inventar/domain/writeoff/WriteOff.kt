package uz.ttpu.inventar.domain.writeoff

import uz.ttpu.inventar.domain.item.AccountStatus

/** FT-11.1: grounds for writing an item off. */
enum class WriteOffReason {
    UNUSABLE, // yaroqsizlik
    OBSOLETE, // ma'naviy eskirish
    LOST, // yo'qolish
    STOLEN, // o'g'irlik
    EMERGENCY, // favqulodda hodisa
}

/** FT-11.2, step 1: the MJSh's application. Next steps (expertise, commission act, rector, 1C) are web/back office. */
class WriteOffApplication(
    val clientId: String,
    val itemId: String,
    val reason: WriteOffReason,
    val description: String,
    /** JPEG bytes, up to [WriteOffRules.MAX_PHOTOS]. */
    val photos: List<ByteArray>,
)

/** Pure rules for the application form, shared by Android and iOS. */
object WriteOffRules {
    const val MIN_DESCRIPTION = 10
    const val MAX_PHOTOS = 3

    /**
     * TZ §6.3: the path is "… → Hisobdan chiqarishga tavsiya etilgan → Hisobdan chiqarilgan".
     * An application can start for items in use, in repair or being searched for (lost);
     * not for items already on that path, in transit, or in the warehouse (warehouse write-offs go through the web).
     */
    fun canApply(status: AccountStatus): Boolean =
        status == AccountStatus.IN_USE || status == AccountStatus.IN_REPAIR || status == AccountStatus.SEARCHING

    /** A lost or stolen item can't be photographed; every other reason needs at least one photo as evidence. */
    fun photoRequired(reason: WriteOffReason): Boolean = reason != WriteOffReason.LOST && reason != WriteOffReason.STOLEN

    fun isValid(reason: WriteOffReason?, description: String, photos: Int): Boolean =
        reason != null && description.trim().length >= MIN_DESCRIPTION && photos <= MAX_PHOTOS &&
            (!photoRequired(reason) || photos >= 1)
}

/** K5.3 write-off application. Implemented in the data layer. */
interface WriteOffRepository {
    /** @return the application ID. */
    suspend fun submit(application: WriteOffApplication): Result<String>
}
