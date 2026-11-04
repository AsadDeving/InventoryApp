package uz.ttpu.inventar.domain.label

/** What goes on a label. FT-4.2: the QR holds only the link; the text is for people. */
data class LabelContent(val itemId: String, val inventoryNumber: String, val name: String)

/**
 * K5.2 label layout in ZPL II (Zebra and most portable thermal printers understand it).
 * 50 × 30 mm at 203 dpi: QR on the left, inventory number and short name on the right.
 *
 * QR error correction level **Q** (25 %), as the plan asks for field labels (K6.2: damaged labels);
 * `^FDQA,` = level Q, automatic input mode.
 */
class LabelTemplate(private val qrDomain: String) {
    fun qrUrl(itemId: String) = "https://$qrDomain/a/$itemId"

    fun zpl(c: LabelContent): String = buildString {
        append("^XA")
        append("^CI28") // UTF-8, for o', g' and Cyrillic names
        append("^PW400^LL240")
        append("^FO16,16^BQN,2,5^FDQA,").append(qrUrl(c.itemId)).append("^FS")
        append("^FO200,40^A0N,28,28^FD").append(escape(c.inventoryNumber)).append("^FS")
        append("^FO200,80^A0N,22,22^FB190,4,0,L^FD").append(escape(c.name.take(MAX_NAME))).append("^FS")
        append("^XZ")
    }

    /** `^` and `~` are ZPL command prefixes; they must not appear inside field data. */
    private fun escape(text: String) = text.replace('^', ' ').replace('~', ' ')

    private companion object {
        const val MAX_NAME = 60
    }
}

/** FT-9.6: why a label was reprinted (sent to the backend; the item ID never changes). */
data class ReprintRequest(val itemId: String, val reason: String)
