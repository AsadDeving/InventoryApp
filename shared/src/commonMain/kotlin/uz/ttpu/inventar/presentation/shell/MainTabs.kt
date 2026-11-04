package uz.ttpu.inventar.presentation.shell

import uz.ttpu.inventar.domain.auth.Role

/**
 * Bottom-navigation tabs (K1.4, "bottom navigation by role").
 * Figma 16:1184 shows the default set: Asosiy · Skaner · Mulkim · Vazifalar · Profil.
 */
enum class MainTab {
    HOME,

    /** FT-14.3 / FT-8.1: scan a QR to open an item card. */
    SCAN,

    /** FT-9.5: inventory counting, for commission members during a session. */
    COUNTING,

    /** FT-6.5: security gate check at the exit. */
    GATE,

    /** FT-14.1 "Mening mulkim". */
    MY_PROPERTY,

    /** FT-14.2 approvals and tasks in one list. */
    TASKS,
    PROFILE,
}

/**
 * Which tabs a user sees. Max 5 (Material guideline; NFT-4.3 keeps main actions ≤ 3 taps).
 *
 * Rules (ASSUMPTION — confirm with the team/designer):
 * - everyone: Home, Scan, My property, Tasks, Profile (Figma default)
 * - commission member: Counting replaces My property (it stays reachable from Home)
 * - security without other duties: Gate replaces Scan, because the gate check *is* their scan
 */
fun tabsFor(roles: Set<Role>): List<MainTab> {
    val securityOnly = Role.SECURITY in roles && roles.none { it != Role.SECURITY && it != Role.RESPONSIBLE_PERSON }
    return buildList {
        add(MainTab.HOME)
        add(if (securityOnly) MainTab.GATE else MainTab.SCAN)
        add(if (Role.COMMISSION_MEMBER in roles) MainTab.COUNTING else MainTab.MY_PROPERTY)
        add(MainTab.TASKS)
        add(MainTab.PROFILE)
    }
}
