package uz.ttpu.inventar.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.koin.androidx.viewmodel.ext.android.viewModel
import uz.ttpu.inventar.android.ui.root.RootRoute
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.feature.root.RootViewModel

class MainActivity : ComponentActivity() {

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
