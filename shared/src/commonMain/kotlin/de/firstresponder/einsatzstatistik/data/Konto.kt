package de.firstresponder.einsatzstatistik.data

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random

/**
 * Das Konto auf diesem Handy. Registrierung und Anmeldung finden nur auf dem Gerät statt, der
 * Bestätigungscode wird in der App angezeigt. Das Profil kommt auch mit „Cloud & KI“ nie auf den Server.
 */
data class Konto(
    val vorname: String,
    val nachname: String,
    val email: String,
    val telefon: String,
    val registriert: Long,
    /** Stand der Datenschutzerklärung und Nutzungsbedingungen, denen zugestimmt wurde ("" = noch nicht). */
    val rechtsstand: String = "",
    /** Zeitpunkt der Zustimmung (Millisekunden), 0 = noch nicht. */
    val zugestimmt: Long = 0L,
) {
    val name: String get() = listOf(vorname, nachname).filter { it.isNotBlank() }.joinToString(" ")

    fun alsJson(): String = buildJsonObject {
        put("vorname", vorname)
        put("nachname", nachname)
        put("email", email)
        put("telefon", telefon)
        put("registriert", registriert)
        put("rechtsstand", rechtsstand)
        put("zugestimmt", zugestimmt)
    }.toString()

    companion object {
        fun ausJson(text: String): Konto? = try {
            val o = jsonObjekt(text)
            Konto(
                o.text("vorname"), o.text("nachname"), o.text("email"), o.text("telefon"), o.zahlLong("registriert", 0L),
                rechtsstand = o.text("rechtsstand"),
                zugestimmt = o.zahlLong("zugestimmt", 0L),
            ).takeIf { it.telefon.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }
}

object KontoRegeln {
    /** Nur Ziffern; "+49 …" und "0049 …" werden zu "0…" (für den Vergleich). */
    fun telefonNormal(t: String): String {
        val ziffern = t.filter { it.isDigit() || it == '+' }
        val ohnePlus = when {
            ziffern.startsWith("+49") -> "0" + ziffern.drop(3)
            ziffern.startsWith("0049") -> "0" + ziffern.drop(4)
            ziffern.startsWith("+") -> "00" + ziffern.drop(1)
            else -> ziffern
        }
        return ohnePlus.filter { it.isDigit() }
    }

    fun telefonGleich(a: String, b: String): Boolean {
        val x = telefonNormal(a)
        return x.isNotEmpty() && x == telefonNormal(b)
    }

    fun telefonPruefen(t: String): String? {
        val z = telefonNormal(t)
        return when {
            t.isBlank() -> "Bitte die Telefonnummer eingeben."
            t.any { !(it.isDigit() || it in " +-/()") } -> "Die Telefonnummer darf nur Ziffern enthalten."
            z.length < 6 -> "Die Telefonnummer ist zu kurz."
            z.length > 16 -> "Die Telefonnummer ist zu lang."
            else -> null
        }
    }

    fun emailPruefen(e: String): String? {
        val t = e.trim()
        return when {
            t.isEmpty() -> "Bitte die E-Mail-Adresse eingeben."
            !Regex("""^[^@\s]+@[^@\s]+\.[^@\s]{2,}$""").matches(t) -> "Die E-Mail-Adresse sieht nicht richtig aus."
            else -> null
        }
    }

    fun namePruefen(n: String, feld: String): String? =
        if (n.isBlank()) "Bitte den $feld eingeben." else null

    /** Sechsstelliger Bestätigungscode (ohne führende Null, damit er immer 6 Ziffern hat). */
    fun neuerCode(zufall: Random = Random.Default): String = (100_000 + zufall.nextInt(900_000)).toString()

    /** "123456" → "123 456" */
    fun codeAnzeige(code: String): String = if (code.length == 6) code.take(3) + " " + code.drop(3) else code
}
