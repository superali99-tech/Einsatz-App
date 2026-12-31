package de.firstresponder.einsatzstatistik.abgleich

import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Stichwort
import de.firstresponder.einsatzstatistik.data.Ziele
import kotlinx.serialization.json.JsonObject

/**
 * Führt Listen, Besatzung und Stichwörter zusammen, wenn sie hier und auf dem Server (z. B. durch
 * die KI oder ein anderes Gerät) geändert wurden: Grundlage ist der Stand des Servers; was hier
 * seit dem letzten Abgleich ([basis]) hinzugekommen oder geändert ist, kommt dazu, was hier entfernt
 * wurde, fällt weg. Groß-/Kleinschreibung und Leerzeichen am Rand zählen beim Vergleich nicht.
 */
object Zusammenfuehren {

    fun satz(schluessel: String, basis: JsonObject?, hier: JsonObject, server: JsonObject): JsonObject = when (schluessel) {
        Datensaetze.BESATZUNG -> Datensaetze.besatzungJson(
            nachSchluessel(basis?.let(Datensaetze::besatzungAus).orEmpty(), Datensaetze.besatzungAus(hier), Datensaetze.besatzungAus(server), Person::name),
        )
        Datensaetze.STICHWORTE -> Datensaetze.stichworteJson(
            nachSchluessel(basis?.let(Datensaetze::stichworteAus).orEmpty(), Datensaetze.stichworteAus(hier), Datensaetze.stichworteAus(server), Stichwort::stichwort),
        )
        Datensaetze.ZIELE -> JsonFormat.zieleJson(
            ziele(basis?.let(JsonFormat::zieleAus) ?: Ziele(), JsonFormat.zieleAus(hier), JsonFormat.zieleAus(server)),
        )
        else -> Datensaetze.listeJson(
            nachSchluessel(basis?.let(Datensaetze::listeAus).orEmpty(), Datensaetze.listeAus(hier), Datensaetze.listeAus(server)) { it },
        )
    }

    /** Je Ziel: hier geändert → die Fassung von hier, sonst die vom Server. */
    fun ziele(basis: Ziele, hier: Ziele, server: Ziele): Ziele {
        fun wahl(wert: (Ziele) -> Int) = if (wert(hier) != wert(basis)) wert(hier) else wert(server)
        return Ziele(wahl(Ziele::stundenMonat), wahl(Ziele::einsaetzeMonat), wahl(Ziele::stundenJahr), wahl(Ziele::einsaetzeJahr))
    }

    fun <T> nachSchluessel(basis: List<T>, hier: List<T>, server: List<T>, schluessel: (T) -> String): List<T> {
        fun k(x: T) = schluessel(x).trim().lowercase()
        fun index(l: List<T>) = HashMap<String, T>().apply { for (x in l) getOrPut(k(x)) { x } }
        val vorher = index(basis)
        val jetzt = index(hier)
        val ergebnis = ArrayList<T>(server.size + hier.size)
        val drin = HashSet<String>()
        for (s in server) {
            val key = k(s)
            // Hier entfernt → fällt weg (auch wenn der Server ihn geändert hat).
            if ((key in vorher && key !in jetzt) || !drin.add(key)) continue
            val lokal = jetzt[key]
            // Hier geändert (oder auf beiden Seiten neu) → die Fassung von hier.
            ergebnis += if (lokal != null && lokal != vorher[key]) lokal else s
        }
        // Hier neu und auf dem Server (noch) nicht vorhanden → hinten anhängen.
        for (x in hier) {
            val key = k(x)
            if (key !in vorher && drin.add(key)) ergebnis += x
        }
        return ergebnis
    }
}
