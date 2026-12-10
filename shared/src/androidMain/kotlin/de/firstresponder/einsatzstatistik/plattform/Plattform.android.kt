package de.firstresponder.einsatzstatistik.plattform

import android.content.SharedPreferences
import okio.FileSystem
import java.util.concurrent.locks.ReentrantLock

actual val DATEISYSTEM: FileSystem = FileSystem.SYSTEM

actual class Sperre actual constructor() {
    private val lock = ReentrantLock()

    actual fun <T> mit(block: () -> T): T {
        lock.lock()
        try {
            return block()
        } finally {
            lock.unlock()
        }
    }
}

actual val KANN_APP_MITSENDEN: Boolean = true

/** Einstellungen in den SharedPreferences der App. */
class AndroidEinstellungen(private val prefs: SharedPreferences) : Einstellungen {
    override fun text(name: String, sonst: String): String = (prefs.all[name] as? String) ?: sonst

    override fun zahl(name: String, sonst: Long): Long = when (val v = prefs.all[name]) {
        is Long -> v
        is Int -> v.toLong()
        is String -> v.toLongOrNull() ?: sonst
        else -> sonst
    }

    override fun wahr(name: String, sonst: Boolean): Boolean = (prefs.all[name] as? Boolean) ?: sonst

    override fun setzen(werte: Map<String, Any?>) {
        val e = prefs.edit()
        werte.forEach { (k, v) ->
            when (v) {
                null -> e.remove(k)
                is String -> e.putString(k, v)
                is Boolean -> e.putBoolean(k, v)
                is Int -> e.putInt(k, v)
                is Long -> e.putLong(k, v)
                else -> e.putString(k, v.toString())
            }
        }
        e.apply()
    }
}
