package uz.ttpu.inventar.domain.labeling

import kotlinx.serialization.Serializable
import uz.ttpu.inventar.domain.item.ItemSummary

@Serializable
data class RoomInfo(val id: String, val name: String, val building: String? = null)

/** A record imported from 1C that is expected in this room (FT-1.4), with whether it already has a label. */
@Serializable
data class ExpectedItem(val item: ItemSummary, val alreadyLabeled: Boolean = false)

/** "Joyida bor-u ro'yxatda yo'q": a physical object with a new label but no matching record (FT-1.5). */
@Serializable
data class ExtraObject(val labelId: String, val description: String)

@Serializable
data class LabelLink(val labelId: String, val item: ItemSummary)

/**
 * D37 fix: everything needed to resume an unsent room after the app is killed or the phone
 * restarts. [clientId] is kept so a resend after restore is still idempotent.
 */
@Serializable
data class InitialLabelingDraft(
    val room: RoomInfo,
    val expected: List<ExpectedItem>,
    val links: List<LabelLink>,
    val extras: List<ExtraObject>,
    val clientId: String? = null,
)

sealed class LinkResult {
    data class Linked(val labelId: String, val item: ItemSummary) : LinkResult()

    /** One record gets exactly one label. */
    data class ItemAlreadyLinked(val item: ItemSummary, val toLabel: String) : LinkResult()

    /** That label sticker was already used for another object in this room. */
    data class LabelAlreadyUsed(val labelId: String) : LinkResult()
}

/**
 * K2.4 / FT-1.5 / TZ §12.2 step 3: initial inventory of one room.
 *
 * The commission walks the room; for each object it sticks a new (pre-printed) label, scans it,
 * and links it to the imported record found by inventory or serial number. At the end we have:
 * - links (label → record),
 * - extras: objects here but not in the list,
 * - missing: records in the list but not found here.
 *
 * Pure in-memory logic, so the rules are identical on Android and iOS and fully unit-tested.
 */
class InitialLabelingSession(val room: RoomInfo, expected: List<ExpectedItem>) {

    val expected: List<ExpectedItem> = expected.toList()
    private val links = LinkedHashMap<String, ItemSummary>() // labelId → record
    private val extras = LinkedHashMap<String, ExtraObject>() // labelId → object

    val linked: Map<String, ItemSummary> get() = links.toMap()
    val extraObjects: List<ExtraObject> get() = extras.values.toList()

    fun isLabelUsed(labelId: String): Boolean = labelId.lowercase() in usedLabels()

    /** Records still waiting for a label (candidates to link). Already-labeled records are not offered again. */
    fun unlinkedExpected(): List<ItemSummary> {
        val linkedIds = links.values.map { it.id }.toSet()
        return expected.filter { !it.alreadyLabeled && it.item.id !in linkedIds }.map { it.item }
    }

    /** Local search by inventory or serial number among this room's records (FT-9.6). */
    fun search(query: String): List<ItemSummary> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return unlinkedExpected().filter { item ->
            item.inventoryNumber.lowercase().contains(q) || item.serialNumber?.lowercase()?.contains(q) == true
        }
    }

    /** [item] may come from this room's list or, if the object was moved, from a server search. */
    fun link(labelId: String, item: ItemSummary): LinkResult {
        if (isLabelUsed(labelId)) return LinkResult.LabelAlreadyUsed(labelId)
        links.entries.firstOrNull { it.value.id == item.id }?.let { return LinkResult.ItemAlreadyLinked(item, it.key) }
        links[labelId] = item
        return LinkResult.Linked(labelId, item)
    }

    fun addExtra(labelId: String, description: String): LinkResult? {
        if (isLabelUsed(labelId)) return LinkResult.LabelAlreadyUsed(labelId)
        extras[labelId] = ExtraObject(labelId, description.trim())
        return null
    }

    /** Undo a mistaken link or extra. */
    fun undo(labelId: String) {
        links.remove(labelId)
        extras.remove(labelId)
    }

    fun toDraft(clientId: String?) = InitialLabelingDraft(
        room = room,
        expected = expected,
        links = links.map { (label, item) -> LabelLink(label, item) },
        extras = extras.values.toList(),
        clientId = clientId,
    )

    companion object {
        fun fromDraft(draft: InitialLabelingDraft) = InitialLabelingSession(draft.room, draft.expected).apply {
            draft.links.forEach { links[it.labelId] = it.item }
            draft.extras.forEach { extras[it.labelId] = it }
        }
    }

    /** "Ro'yxatda bor-u joyida yo'q": unlabeled records nobody found. Only meaningful when the room is finished. */
    fun missing(): List<ItemSummary> = unlinkedExpected()

    private fun usedLabels(): Set<String> = (links.keys + extras.keys).map { it.lowercase() }.toSet()
}
