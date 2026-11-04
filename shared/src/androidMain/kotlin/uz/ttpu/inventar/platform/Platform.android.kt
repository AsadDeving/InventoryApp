package uz.ttpu.inventar.platform

import android.os.Build

private object AndroidPlatform : Platform {
    override val name: String = "Android"
    override val osVersion: String = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
}

actual fun currentPlatform(): Platform = AndroidPlatform
