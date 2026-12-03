package uz.ttpu.inventar.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import uz.ttpu.inventar.android.push.PushSetup
import uz.ttpu.inventar.domain.push.PushInbox
import uz.ttpu.inventar.android.ui.root.RootRoute
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.presentation.root.RootViewModel

/** AppCompatActivity (not ComponentActivity) so per-app language switching works on Android 10–12 (NFT-4.1). */
class MainActivity : AppCompatActivity() {

    private val root: RootViewModel by viewModel()
    private val pushInbox: PushInbox by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // K3.6: opened from a notification tap (cold start) — the shell navigates after login.
        if (savedInstanceState == null) pushInbox.open(PushSetup.dataOf(intent.extras))
        enableEdgeToEdge()
        setContent {
            InventarTheme { RootRoute(root) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pushInbox.open(PushSetup.dataOf(intent.extras))
    }

    /** Every touch counts as activity for the NFT-3.6 inactivity timeout. */
    override fun onUserInteraction() {
        super.onUserInteraction()
        root.onUserInteraction()
    }
}
