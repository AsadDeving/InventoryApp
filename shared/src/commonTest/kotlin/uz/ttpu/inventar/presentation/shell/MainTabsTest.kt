package uz.ttpu.inventar.presentation.shell

import uz.ttpu.inventar.domain.auth.Role
import uz.ttpu.inventar.presentation.shell.MainTab.COUNTING
import uz.ttpu.inventar.presentation.shell.MainTab.GATE
import uz.ttpu.inventar.presentation.shell.MainTab.HOME
import uz.ttpu.inventar.presentation.shell.MainTab.MY_PROPERTY
import uz.ttpu.inventar.presentation.shell.MainTab.PROFILE
import uz.ttpu.inventar.presentation.shell.MainTab.SCAN
import uz.ttpu.inventar.presentation.shell.MainTab.TASKS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MainTabsTest {

    @Test
    fun responsiblePersonGetsFigmaDefaultTabs() {
        assertEquals(listOf(HOME, SCAN, MY_PROPERTY, TASKS, PROFILE), tabsFor(setOf(Role.RESPONSIBLE_PERSON)))
    }

    @Test
    fun commissionMemberGetsCounting() {
        assertEquals(
            listOf(HOME, SCAN, COUNTING, TASKS, PROFILE),
            tabsFor(setOf(Role.RESPONSIBLE_PERSON, Role.COMMISSION_MEMBER)),
        )
    }

    @Test
    fun securityGuardGetsGateInsteadOfScan() {
        assertEquals(listOf(HOME, GATE, MY_PROPERTY, TASKS, PROFILE), tabsFor(setOf(Role.SECURITY)))
        assertEquals(SCAN, tabsFor(setOf(Role.SECURITY, Role.WAREHOUSE_MANAGER))[1], "other duties need the full scanner")
    }

    @Test
    fun everyRoleCombinationHasAtMostFiveTabsWithHomeAndProfile() {
        val roles = Role.entries
        for (mask in 0 until (1 shl roles.size)) {
            val set = roles.filterIndexed { i, _ -> mask and (1 shl i) != 0 }.toSet()
            val tabs = tabsFor(set)
            assertTrue(tabs.size <= 5 && tabs.first() == HOME && tabs.last() == PROFILE, "$set -> $tabs")
            assertEquals(tabs.size, tabs.toSet().size, "duplicate tab for $set")
        }
    }
}
