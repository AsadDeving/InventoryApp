package uz.ttpu.inventar.domain.auth

import kotlinx.serialization.Serializable

/** TZ §4.2 roles. One person can hold several (e.g. a department head is also an MJSh). */
@Serializable
enum class Role {
    ADMIN,
    WAREHOUSE_MANAGER,
    ACCOUNTANT,
    FINANCE,
    DEPARTMENT_HEAD,
    RESPONSIBLE_PERSON,
    COMMISSION_MEMBER,
    TECHNICIAN,
    SECURITY,
    MANAGEMENT,
    ;

    companion object {
        /** Unknown roles from a newer backend are ignored instead of crashing old app versions. */
        fun parse(raw: String): Role? = entries.firstOrNull { it.name == raw }
    }
}

@Serializable
data class User(
    val id: String,
    val fullName: String,
    val position: String?,
    val department: String?,
    val roles: Set<Role>,
    /** NFT-3.6: inactivity timeout for this user's mobile session, set by the server. */
    val sessionTimeoutMinutes: Int,
    val employeeId: String? = null,
)
