package uz.ttpu.inventar.domain.label

import uz.ttpu.inventar.domain.item.ItemSummary

/** K2.3 label verification (FT-4.5). */
interface LabelRepository {
    /** Items whose label is printed but not yet verified. */
    suspend fun queue(): Result<List<ItemSummary>>

    /** Marks the item "Markirovka qilingan". [clientId] makes a resend harmless. */
    suspend fun verify(itemId: String, scannedCode: String, clientId: String): Result<Unit>
}
