@file:OptIn(ExperimentalForeignApi::class)

package de.firstresponder.einsatzstatistik.sicherheit

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault

actual fun sichereZufallsBytes(anzahl: Int): ByteArray {
    val bytes = ByteArray(anzahl)
    if (anzahl == 0) return bytes
    val status = bytes.usePinned { SecRandomCopyBytes(kSecRandomDefault, anzahl.toULong(), it.addressOf(0)) }
    check(status == errSecSuccess) { "Kein sicherer Zufall verfügbar" }
    return bytes
}
