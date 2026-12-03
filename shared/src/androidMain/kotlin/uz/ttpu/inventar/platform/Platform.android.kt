package uz.ttpu.inventar.platform

import android.os.Build

private object AndroidPlatform : Platform {
    override val kind = PlatformKind.ANDROID
    override val name: String = "Android"
    override val osVersion: String = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    override val model: String = "${Build.MANUFACTURER} ${Build.MODEL}"
}

actual fun currentPlatform(): Platform = AndroidPlatform
