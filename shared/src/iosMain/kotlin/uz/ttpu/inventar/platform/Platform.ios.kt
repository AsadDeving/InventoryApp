package uz.ttpu.inventar.platform

import platform.UIKit.UIDevice

private object IosPlatform : Platform {
    override val kind = PlatformKind.IOS
    override val name: String = UIDevice.currentDevice.systemName()
    override val osVersion: String = UIDevice.currentDevice.systemVersion
    override val model: String = UIDevice.currentDevice.model
}

actual fun currentPlatform(): Platform = IosPlatform
