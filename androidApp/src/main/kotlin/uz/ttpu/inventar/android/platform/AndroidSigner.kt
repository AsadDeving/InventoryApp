package uz.ttpu.inventar.android.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import uz.ttpu.inventar.platform.Signer

/**
 * K5.1: opens E-IMZO Mobile with the server's deep link (`eimzo://sign?qc=…`). The signature goes
 * from E-IMZO to our backend; the app only polls the result (SigningFlow).
 * `<queries>` in the manifest makes the `eimzo` scheme visible on Android 11+ package visibility.
 */
class AndroidSigner(private val context: Context) : Signer {
    override fun isAvailable(): Boolean =
        Intent(Intent.ACTION_VIEW, PROBE).resolveActivity(context.packageManager) != null

    override fun open(deepLink: String): Boolean = try {
        context.startActivity(Intent(Intent.ACTION_VIEW, deepLink.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    private companion object {
        val PROBE: Uri = "eimzo://sign".toUri()
    }
}
