package uz.ttpu.inventar.domain.label

import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.domain.scan.ScanTarget

/** Result of scanning a freshly stuck label (FT-4.5). */
sealed class LabelCheck {
    /** The label carries the ID of the item being labeled: mark it "Markirovka qilingan". */
    data object Match : LabelCheck()

    /** A valid TTPU label, but for a different item: labels were swapped. Nothing is saved. */
    data class WrongItem(val scannedId: String) : LabelCheck()

    /** A room plate was scanned instead of the item label. */
    data object RoomCode : LabelCheck()

    /** Not a TTPU code at all (or unreadable). */
    data object Foreign : LabelCheck()
}

/**
 * FT-4.5: "Yopishtirilgan yorliq darhol skanerlab tekshiriladi". Pure logic, so the rule is the
 * same on Android and iOS and is unit-tested without a camera.
 */
class LabelVerifier(private val parser: QrParser) {
    fun check(expectedItemId: String, scannedText: String): LabelCheck =
        when (val target = parser.parse(scannedText)) {
            is ScanTarget.Item -> if (target.id.equals(expectedItemId, ignoreCase = true)) LabelCheck.Match else LabelCheck.WrongItem(target.id)
            is ScanTarget.Room -> LabelCheck.RoomCode
            is ScanTarget.InventoryNumber, null -> LabelCheck.Foreign
        }

    /** Item ID inside a label, or null for room plates and foreign codes. */
    fun itemId(scannedText: String): String? = (parser.parse(scannedText) as? ScanTarget.Item)?.id
}
