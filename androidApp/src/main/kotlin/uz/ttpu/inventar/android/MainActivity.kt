package uz.ttpu.inventar.android

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import org.koin.androidx.viewmodel.ext.android.viewModel
import uz.ttpu.inventar.android.ui.root.RootRoute
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.presentation.root.RootViewModel

/** AppCompatActivity (not ComponentActivity) so per-app language switching works on Android 10–12 (NFT-4.1). */
class MainActivity : AppCompatActivity() {

    private val root: RootViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            InventarTheme { RootRoute(root) }
        }
    }

    /** Every touch counts as activity for the NFT-3.6 inactivity timeout. */
    override fun onUserInteraction() {
        super.onUserInteraction()
        root.onUserInteraction()
    }
}
