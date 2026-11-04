package uz.ttpu.inventar.domain.scan

/**
 * Turns scanned text into a [ScanTarget], or null for foreign codes.
 *
 * FT-4.2: our QR codes contain ONLY a link `[domain]/a/{ID}` — no price, no person. So anything
 * that is not a link to one of [domains] is rejected, which also stops someone sticking a
 * look-alike label from another system on university property.
 */
class QrParser(domains: Set<String>) {

    private val domains = domains.map { it.lowercase().removePrefix("www.") }.toSet()

    fun parse(text: String): ScanTarget? {
        val match = LINK.matchEntire(text.trim()) ?: return null
        val (host, kind, id) = match.destructured
        if (host.lowercase().removePrefix("www.") !in domains) return null
        return when (kind.lowercase()) {
            "a" -> ScanTarget.Item(id)
            "r" -> ScanTarget.Room(id)
            else -> null
        }
    }

    /**
     * Manual entry (FT-9.6): a pasted link is parsed like a scan; anything else is an inventory
     * or serial number to search for. Blank or absurdly long input is ignored.
     */
    fun parseManual(text: String): ScanTarget? {
        val value = text.trim()
        if (value.isEmpty() || value.length > MAX_MANUAL_LENGTH) return null
        if (value.contains("://")) return parse(value)
        return ScanTarget.InventoryNumber(value.uppercase())
    }

    private companion object {
        const val MAX_MANUAL_LENGTH = 64

        // scheme://host[:port]/a|r/ID[/][?query][#fragment]; ID = letters, digits, dash, underscore.
        val LINK = Regex("""(?i)https?://([a-z0-9.-]+)(?::\d+)?/([ar])/([A-Za-z0-9_-]{1,64})/?(?:[?#].*)?""")
    }
}
