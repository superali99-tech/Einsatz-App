@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package de.firstresponder.einsatzstatistik.plattform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.EventKit.EKAuthorizationStatusFullAccess
import platform.EventKit.EKAuthorizationStatusNotDetermined
import platform.EventKit.EKEntityType
import platform.EventKit.EKEventStore
import platform.LocalAuthentication.LABiometryTypeFaceID
import platform.LocalAuthentication.LABiometryTypeOpticID
import platform.LocalAuthentication.LABiometryTypeTouchID
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthenticationWithBiometrics
import platform.Foundation.NSSelectorFromString

// ------------------------------------------------------------------ App-Sperre (Face ID, Touch ID, Code)

@Composable
actual fun rememberEntsperren(): Entsperren = remember {
    object : Entsperren {
        override val moeglich: Boolean
            get() = LAContext().canEvaluatePolicy(LAPolicyDeviceOwnerAuthentication, error = null)

        override val art: String
            get() {
                val k = LAContext()
                k.canEvaluatePolicy(LAPolicyDeviceOwnerAuthenticationWithBiometrics, error = null)
                return when (k.biometryType) {
                    LABiometryTypeFaceID -> "Face ID oder Code"
                    LABiometryTypeTouchID -> "Touch ID oder Code"
                    LABiometryTypeOpticID -> "Optic ID oder Code"
                    else -> "Gerätecode"
                }
            }

        override fun starten(ergebnis: (Boolean, String?) -> Unit) {
            val k = LAContext()
            k.localizedFallbackTitle = "Code eingeben"
            k.evaluatePolicy(LAPolicyDeviceOwnerAuthentication, localizedReason = "Einsatz-App entsperren") { ok, fehler ->
                aufHauptthread { ergebnis(ok, if (ok) null else fehler?.localizedDescription) }
            }
        }
    }
}

// ------------------------------------------------------------------ Standort

/** Gemeinsamer Standort-Dienst der App (Erlaubnis und GPS-Messung). Nur auf dem Hauptthread benutzen. */
val STANDORT: IosStandort by lazy { IosStandort() }

fun standortErlaubt(status: Int): Boolean =
    status == kCLAuthorizationStatusAuthorizedWhenInUse || status == kCLAuthorizationStatusAuthorizedAlways

@Composable
actual fun rememberStandortErlaubnis(): Erlaubnis {
    val zustand = remember { mutableStateOf(standortErlaubt(STANDORT.status)) }
    LifecycleResumeEffect(Unit) {
        zustand.value = standortErlaubt(STANDORT.status)
        onPauseOrDispose { }
    }
    return remember {
        object : Erlaubnis {
            override val erteilt: Boolean get() = zustand.value

            override fun anfragen(ergebnis: (Boolean) -> Unit) {
                val s = STANDORT.status
                when {
                    standortErlaubt(s) -> {
                        zustand.value = true
                        ergebnis(true)
                    }
                    s == kCLAuthorizationStatusNotDetermined -> STANDORT.erlaubnisAnfragen { ok ->
                        zustand.value = ok
                        ergebnis(ok)
                    }
                    else -> {
                        // Einmal abgelehnt: iOS fragt nicht erneut.
                        benachrichtigungsEinstellungenOeffnen()
                        ergebnis(false)
                    }
                }
            }

            override fun einstellungenOeffnen() = benachrichtigungsEinstellungenOeffnen()
        }
    }
}

// ------------------------------------------------------------------ Kalender

/** Ein EKEventStore für die ganze App (Apple empfiehlt genau einen). */
val KALENDER_SPEICHER: EKEventStore by lazy { EKEventStore() }

fun kalenderErlaubt(): Boolean =
    EKEventStore.authorizationStatusForEntityType(EKEntityType.EKEntityTypeEvent) == EKAuthorizationStatusFullAccess

private fun kalenderAnfragen(ergebnis: (Boolean) -> Unit) {
    val s = KALENDER_SPEICHER
    val fertig: (Boolean, platform.Foundation.NSError?) -> Unit = { ok, _ -> aufHauptthread { ergebnis(ok && kalenderErlaubt()) } }
    if (s.respondsToSelector(NSSelectorFromString("requestFullAccessToEventsWithCompletion:"))) {
        s.requestFullAccessToEventsWithCompletion(fertig)
    } else {
        s.requestAccessToEntityType(EKEntityType.EKEntityTypeEvent, fertig)
    }
}

@Composable
actual fun rememberKalenderErlaubnis(): Erlaubnis {
    val zustand = remember { mutableStateOf(kalenderErlaubt()) }
    LifecycleResumeEffect(Unit) {
        zustand.value = kalenderErlaubt()
        onPauseOrDispose { }
    }
    return remember {
        object : Erlaubnis {
            override val erteilt: Boolean get() = zustand.value

            override fun anfragen(ergebnis: (Boolean) -> Unit) {
                when {
                    kalenderErlaubt() -> {
                        zustand.value = true
                        ergebnis(true)
                    }
                    EKEventStore.authorizationStatusForEntityType(EKEntityType.EKEntityTypeEvent) == EKAuthorizationStatusNotDetermined ->
                        kalenderAnfragen { ok ->
                            zustand.value = ok
                            ergebnis(ok)
                        }
                    else -> {
                        benachrichtigungsEinstellungenOeffnen()
                        ergebnis(false)
                    }
                }
            }

            override fun einstellungenOeffnen() = benachrichtigungsEinstellungenOeffnen()
        }
    }
}

// ------------------------------------------------------------------ Sicherung

/** Auf dem iPhone landet die Sicherung immer im Ordner der App (sichtbar in der Dateien-App). */
@Composable
actual fun rememberSicherungsDateiWaehlen(gewaehlt: (ziel: String, name: String) -> Unit): (() -> Unit)? = null
