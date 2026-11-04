package uz.ttpu.inventar.android

import android.content.Context
import android.content.pm.ApplicationInfo

/** Reads the debuggable flag from the manifest, so we don't need to enable BuildConfig generation. */
internal object BuildConfigFlags {
    fun isDebuggable(context: Context): Boolean =
        context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
}
