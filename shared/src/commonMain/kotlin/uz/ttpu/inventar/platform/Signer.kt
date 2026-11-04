package uz.ttpu.inventar.platform

/**
 * K5.1: hands a signing request to the E-IMZO app on the phone.
 * Android: opens E-IMZO Mobile with the deep link. iOS: `UIApplication.open(url)` from Swift.
 */
interface Signer {
    /** Is an app that can handle E-IMZO links installed? */
    fun isAvailable(): Boolean

    /** @return false if nothing could open the link. */
    fun open(deepLink: String): Boolean
}

/** Default when the platform supplies none (tests, or a build without E-IMZO support). */
object NoSigner : Signer {
    override fun isAvailable() = false
    override fun open(deepLink: String) = false
}
