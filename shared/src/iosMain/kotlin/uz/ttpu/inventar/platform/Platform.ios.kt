package uz.ttpu.inventar.platform

import platform.UIKit.UIDevice

private object IosPlatform : Platform {
    override val name: String = UIDevice.currentDevice.systemName()
    override val osVersion: String = UIDevice.currentDevice.systemVersion
}

actual fun currentPlatform(): Platform = IosPlatform
