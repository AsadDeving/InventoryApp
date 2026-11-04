package uz.ttpu.inventar.android

import android.app.Application
import io.github.aakira.napier.DebugAntilog
import io.github.aakira.napier.Napier
import org.koin.android.ext.koin.androidContext
import uz.ttpu.inventar.di.initKoin

class InventarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Logs only in debug builds: no tokens or personal data may reach release logs (K6.1).
        if (BuildConfigFlags.isDebuggable(this)) Napier.base(DebugAntilog())
        initKoin { androidContext(this@InventarApp) }
    }
}
