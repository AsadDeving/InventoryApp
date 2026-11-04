package uz.ttpu.inventar.android

import android.app.Application
import io.github.aakira.napier.DebugAntilog
import io.github.aakira.napier.Napier
import org.koin.android.ext.koin.androidContext
import uz.ttpu.inventar.android.di.androidModule
import uz.ttpu.inventar.di.initKoin

class InventarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Logs only in debug builds: no tokens or personal data may reach release logs (K6.1).
        if (BuildConfig.DEBUG) Napier.base(DebugAntilog())
        initKoin(extraModules = listOf(androidModule)) { androidContext(this@InventarApp) }
    }
}
