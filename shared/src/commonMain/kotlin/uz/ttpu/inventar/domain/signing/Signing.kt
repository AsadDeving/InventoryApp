package uz.ttpu.inventar.domain.signing

import kotlinx.coroutines.delay
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.platform.Signer
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** What is being signed. The server knows the document behind each purpose + ID. */
enum class SignPurpose {
    /** FT-5.3: acceptance of an issued / transferred item (alternative to the one-time code). */
    ACCEPTANCE,

    /** FT-11.2: the MJSh's write-off application. */
    WRITE_OFF,

    /** FT-2.4 / FT-14.2: an approval step. */
    APPROVAL,
}

/** The server prepared a document to sign; [deepLink] opens E-IMZO Mobile with it. */
data class SignChallenge(val id: String, val deepLink: String, val expiresInSeconds: Int)

enum class SignStatus { PENDING, SIGNED, REJECTED, EXPIRED }

/** K5.1: the backend talks to the E-IMZO server; the phone only starts and watches the signing. */
interface SigningRepository {
    suspend fun start(purpose: SignPurpose, documentId: String, clientId: String): Result<SignChallenge>
    suspend fun status(challengeId: String): Result<SignStatus>
}

sealed class SignOutcome {
    data object Signed : SignOutcome()

    /** The user cancelled in E-IMZO or the key was refused. */
    data object Rejected : SignOutcome()
    data object Expired : SignOutcome()

    /** E-IMZO Mobile is not installed: the screen offers the one-time code instead. */
    data object AppMissing : SignOutcome()
    data class Failed(val error: AppError) : SignOutcome()
}

/**
 * K5.1 E-IMZO mobile signing (TZ: "ERI (E-IMZO)", FT-5.3 "code or ERI"):
 * 1. ask the server for a challenge for this document;
 * 2. hand its deep link to the platform [Signer] (Android: opens E-IMZO Mobile);
 * 3. the user signs there; E-IMZO sends the signature to our backend, which verifies it;
 * 4. we poll the challenge status until SIGNED / REJECTED / EXPIRED.
 * The private key never touches this app. Network errors while polling are retried until the
 * challenge expires, because the user may come back from E-IMZO before the network does.
 */
class SigningFlow(
    private val repo: SigningRepository,
    private val signer: Signer,
    private val pollEvery: Duration = 2.seconds,
    private val timeSource: TimeSource = TimeSource.Monotonic,
) {
    fun available(): Boolean = signer.isAvailable()

    suspend fun sign(purpose: SignPurpose, documentId: String, clientId: String): SignOutcome {
        if (!signer.isAvailable()) return SignOutcome.AppMissing
        val challenge = repo.start(purpose, documentId, clientId).getOrElse { return SignOutcome.Failed(it.asAppError()) }
        if (!signer.open(challenge.deepLink)) return SignOutcome.AppMissing
        val deadline = timeSource.markNow() + challenge.expiresInSeconds.seconds
        while (deadline.hasNotPassedNow()) {
            delay(pollEvery)
            when (repo.status(challenge.id).getOrNull()) {
                SignStatus.SIGNED -> return SignOutcome.Signed
                SignStatus.REJECTED -> return SignOutcome.Rejected
                SignStatus.EXPIRED -> return SignOutcome.Expired
                SignStatus.PENDING, null -> Unit
            }
        }
        return SignOutcome.Expired
    }
}
