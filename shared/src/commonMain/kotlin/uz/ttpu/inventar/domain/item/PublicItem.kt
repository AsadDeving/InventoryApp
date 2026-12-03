package uz.ttpu.inventar.domain.item

import kotlinx.serialization.Serializable

/**
 * Unauthenticated public asset summary shown when scanning a TTPU QR label without signing in
 * (Figma `Mobile / QR ommaviy ko'rinish` 16:1364, FT-8.7 role-safe subset: no values or personal data).
 */
@Serializable
data class PublicItem(
    val id: String,
    val inventoryNumber: String,
    val name: String,
    val category: String? = null,
    val location: String? = null,
    val department: String? = null,
    val contactPhone: String = DEFAULT_SUPPORT_PHONE,
    val contactRoom: String? = null,
    val ownershipLabel: String? = null,
) {
    companion object {
        const val DEFAULT_SUPPORT_PHONE = "+998 71 246-70-82"
    }
}

/** Public QR lookup contract (no auth required). */
interface PublicItemRepository {
    suspend fun lookup(id: String): Result<PublicItem>
}
