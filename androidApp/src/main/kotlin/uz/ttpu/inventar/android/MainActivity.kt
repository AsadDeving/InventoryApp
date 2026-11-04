package uz.ttpu.inventar.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import uz.ttpu.inventar.android.ui.home.HomeRoute
import uz.ttpu.inventar.android.ui.theme.InventarTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            InventarTheme { HomeRoute() }
        }
    }
}
