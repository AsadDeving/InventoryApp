package uz.ttpu.inventar.domain.labeling

import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InitialLabelingSessionTest {
    private fun item(id: String, inv: String, serial: String? = null) = ItemSummary(id, "Item $id", inv, serial, AccountStatus.IN_USE)

    private val monitor = item("R1", "TTPU-AV-0001", "SN-MON")
    private val desk = item("R2", "TTPU-KB-0002")
    private val oldLabeled = item("R3", "TTPU-AV-0003")
    private fun session() = InitialLabelingSession(
        RoomInfo("B-105", "105-xona", "B blok"),
        listOf(ExpectedItem(monitor), ExpectedItem(desk), ExpectedItem(oldLabeled, alreadyLabeled = true)),
    )

    @Test
    fun linksLabelsAndComputesMissingAndExtras() {
        val s = session()
        assertIs<LinkResult.Linked>(s.link("L-1", monitor))
        assertNull(s.addExtra("L-2", "  Kreslo, qora  "))

        assertEquals(mapOf("L-1" to monitor), s.linked)
        assertEquals(listOf(ExtraObject("L-2", "Kreslo, qora")), s.extraObjects)
        assertEquals(listOf(desk), s.missing(), "already-labeled records are not reported missing")
    }

    @Test
    fun oneRecordOneLabelAndOneLabelOneObject() {
        val s = session()
        s.link("L-1", monitor)
        assertEquals(LinkResult.ItemAlreadyLinked(monitor, "L-1"), s.link("L-9", monitor))
        assertEquals(LinkResult.LabelAlreadyUsed("l-1"), s.link("l-1", desk), "label IDs compare case-insensitively")
        assertEquals(LinkResult.LabelAlreadyUsed("L-1"), s.addExtra("L-1", "x"))
    }

    @Test
    fun searchByInventoryOrSerialSkipsLinkedAndLabeled() {
        val s = session()
        assertEquals(listOf(monitor), s.search("sn-mon"))
        assertEquals(listOf(desk), s.search("kb-0002"))
        assertTrue(s.search("0003").isEmpty(), "already labeled record is not offered")
        s.link("L-1", monitor)
        assertTrue(s.search("AV-0001").isEmpty(), "linked record is not offered again")
    }

    @Test
    fun undoReturnsRecordToMissing() {
        val s = session()
        s.link("L-1", monitor)
        s.undo("L-1")
        assertEquals(listOf(monitor, desk), s.missing())
        assertTrue(!s.isLabelUsed("L-1"))
    }

    @Test
    fun movedObjectFromAnotherRoomCanBeLinked() {
        val s = session()
        val fromElsewhere = item("R9", "TTPU-AV-0099")
        assertIs<LinkResult.Linked>(s.link("L-5", fromElsewhere))
        assertEquals(listOf(monitor, desk), s.missing(), "other room's record never counts as missing here")
    }
}
