@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package de.firstresponder.einsatzstatistik.plattform

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import okio.FileSystem
import platform.Foundation.NSData
import platform.Foundation.NSRecursiveLock
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.memcpy

actual val DATEISYSTEM: FileSystem = FileSystem.SYSTEM

actual class Sperre actual constructor() {
    private val lock = NSRecursiveLock()

    actual fun <T> mit(block: () -> T): T {
        lock.lock()
        try {
            return block()
        } finally {
            lock.unlock()
        }
    }
}

/** Auf dem iPhone gibt es keine Installationsdatei zum Mitsenden. */
actual val KANN_APP_MITSENDEN: Boolean = false

/** Einstellungen in den NSUserDefaults der App. */
class IosEinstellungen(private val d: NSUserDefaults = NSUserDefaults.standardUserDefaults) : Einstellungen {
    override fun text(name: String, sonst: String): String = d.stringForKey(name) ?: sonst

    override fun zahl(name: String, sonst: Long): Long =
        if (d.objectForKey(name) == null) sonst else d.integerForKey(name)

    override fun wahr(name: String, sonst: Boolean): Boolean =
        if (d.objectForKey(name) == null) sonst else d.boolForKey(name)

    override fun setzen(werte: Map<String, Any?>) {
        werte.forEach { (k, v) ->
            when (v) {
                null -> d.removeObjectForKey(k)
                is String -> d.setObject(v, forKey = k)
                is Boolean -> d.setBool(v, forKey = k)
                is Int -> d.setInteger(v.toLong(), forKey = k)
                is Long -> d.setInteger(v, forKey = k)
                else -> d.setObject(v.toString(), forKey = k)
            }
        }
    }
}

fun NSData.zuBytes(): ByteArray {
    val n = length.toInt()
    val b = ByteArray(n)
    if (n > 0) b.usePinned { memcpy(it.addressOf(0), bytes, length) }
    return b
}

fun ByteArray.zuNSData(): NSData =
    if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }

/** Führt [block] auf dem Hauptthread aus (Oberfläche). */
fun aufHauptthread(block: () -> Unit) {
    dispatch_async(dispatch_get_main_queue()) { block() }
}

/** Der oberste sichtbare ViewController – darauf werden Teilen- und Datei-Dialoge gezeigt. */
@Suppress("DEPRECATION")
internal fun obersterController(): UIViewController? {
    val app = UIApplication.sharedApplication
    val fenster: UIWindow? = app.keyWindow
        ?: app.windows.firstOrNull { (it as? UIWindow)?.isKeyWindow() == true } as? UIWindow
        ?: app.windows.firstOrNull() as? UIWindow
    var vc = fenster?.rootViewController
    while (vc?.presentedViewController != null) vc = vc.presentedViewController
    return vc
}
