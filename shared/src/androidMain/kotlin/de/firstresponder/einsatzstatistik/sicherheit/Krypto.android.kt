package de.firstresponder.einsatzstatistik.sicherheit

import java.security.SecureRandom

private val zufall by lazy { SecureRandom() }

actual fun sichereZufallsBytes(anzahl: Int): ByteArray = ByteArray(anzahl).also { zufall.nextBytes(it) }
