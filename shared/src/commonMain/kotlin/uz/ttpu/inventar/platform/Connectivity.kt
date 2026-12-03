package uz.ttpu.inventar.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** K4.3: is there a usable network right now? Android: ConnectivityManager; iOS: NWPathMonitor (Swift side). */
interface Connectivity {
    val online: Flow<Boolean>
}

/** Fallback when the platform gives no signal: assume online and let failed uploads back off and retry. */
object AssumeOnline : Connectivity {
    override val online: Flow<Boolean> = flowOf(true)
}
