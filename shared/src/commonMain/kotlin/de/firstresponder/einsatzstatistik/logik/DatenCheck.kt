package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Stichwort
import kotlinx.datetime.LocalDate

/**
 * Schlüssel, an denen ein doppelter Einsatz erkannt wird: gleiche Nummer am gleichen Tag – oder
 * gleicher Tag mit gleicher Alarmzeit (falls die Nummer einmal anders geschrieben ist).
 */
fun einsatzSchluessel(e: Einsatz): List<String> = buildList {
    val nummer = e.nummer.trim()
    if (nummer.isNotEmpty()) add("n|$nummer|${e.datum}")
    val zeit = e.alarmzeit.trim()
    if (e.datum.isNotBlank() && zeit.isNotEmpty()) add("z|${e.datum}|$zeit")
}

/** Felder mit Stammdaten, deren Werte der Daten-Check abgleicht. */
enum class Stammfeld(val titel: String, val liste: ListenTyp?) {
    DRK("Eigene Fahrzeuge", ListenTyp.DRK),
    HLR("Hauptamtliche Fahrzeuge", ListenTyp.HLR),
    KLINIKEN("Krankenhäuser", ListenTyp.KLINIKEN),
    ORTE("Orte", ListenTyp.ORTE),
    ALARMIERUNG("Alarmierungsarten", ListenTyp.ALARMIERUNG),
    RTH("RTH / ITH", ListenTyp.RTH),
    STICHWORT("Stichwörter", null),
    BESATZUNG("Besatzung", null),
    ;

    fun werte(e: Einsatz): List<String> = liste?.werte(e) ?: if (this == STICHWORT) listOf(e.stichwort) else e.personen

    fun bekannt(d: AppDaten): List<String> =
        liste?.let { d.liste(it) } ?: if (this == STICHWORT) d.stichworte.map { it.stichwort } else d.besatzung.map { it.name }

    fun ersetze(e: Einsatz, alt: String, neu: String): Einsatz = liste?.ersetze(e, alt, neu) ?: when (this) {
        STICHWORT -> if (e.stichwort == alt) e.copy(stichwort = neu) else e
        else -> (0..3).fold(e) { x, i -> if (x.personen[i] == alt) x.mitPerson(i, neu) else x }
    }
}

/** Ein Einsatz mit dem, was an ihm auffällt. */
data class Auffaellig(val einsatz: Einsatz, val grund: String)

/** Wert in Einsätzen, der fast wie ein Stammdaten-Eintrag geschrieben ist (Groß/klein, Leerzeichen). */
data class Schreibweise(val feld: Stammfeld, val von: String, val nach: String, val anzahl: Int)

/** Werte aus Einsätzen, die in den Stammdaten fehlen. */
data class Unbekannt(val feld: Stammfeld, val werte: List<String>)

data class Pruefung(
    /** Gruppen doppelter Einsätze; der erste bleibt, die anderen können in den Papierkorb. */
    val doppelte: List<List<Einsatz>>,
    /** Zeiten, die nicht zusammenpassen (z. B. Status 4 vor Status 3). */
    val zeiten: List<Auffaellig>,
    /** Kein oder ungültiges Datum, Datum in der Zukunft. */
    val datum: List<Auffaellig>,
    /** Einsätze, bei denen wichtige Angaben fehlen (älter als ein Tag). */
    val unvollstaendig: List<Einsatz>,
    val schreibweisen: List<Schreibweise>,
    val unbekannt: List<Unbekannt>,
) {
    val anzahl: Int
        get() = doppelte.sumOf { it.size - 1 } + zeiten.size + datum.size + unvollstaendig.size +
            schreibweisen.sumOf { it.anzahl } + unbekannt.sumOf { it.werte.size }

    val allesGut: Boolean get() = anzahl == 0
}

/** Prüft alle Einsätze auf Doppelte, unlogische Zeiten, fehlende Angaben und Schreibweisen. */
fun datenPruefen(d: AppDaten, heute: LocalDate): Pruefung {
    val liste = d.einsaetze.nachZeit(absteigend = true)

    // ---------------- Doppelte: Einsätze, die sich einen Schlüssel teilen, bilden eine Gruppe
    val gruppeVon = HashMap<String, Int>()
    val gruppen = mutableListOf<MutableList<Einsatz>>()
    for (e in liste) {
        val schluessel = einsatzSchluessel(e)
        val g = schluessel.firstNotNullOfOrNull { gruppeVon[it] }
        val index = g ?: gruppen.size.also { gruppen += mutableListOf<Einsatz>() }
        gruppen[index] += e
        schluessel.forEach { gruppeVon.getOrPut(it) { index } }
    }
    // Der vollständigste (dann zuletzt geänderte) bleibt.
    val doppelte = gruppen.filter { it.size > 1 }.map { g ->
        g.sortedWith(compareBy<Einsatz> { it.fehlendeAngaben().size }.thenByDescending { it.geaendert })
    }

    // ---------------- Zeiten
    val zeiten = mutableListOf<Auffaellig>()
    for (e in liste) {
        val gruende = mutableListOf<String>()
        fun pruefe(von: String, bis: String, vorText: String, langText: String, lang: Int) {
            val m = minutenZwischen(von, bis) ?: return
            when {
                m > 12 * 60 -> gruende += vorText
                m > lang -> gruende += "$langText (${dauerText(m.toLong())})"
            }
        }
        pruefe(e.alarmzeit, e.status3, "Status 3 vor der Alarmzeit?", "Status 3 sehr spät nach dem Alarm", 120)
        pruefe(e.status3, e.status4, "Status 4 vor Status 3?", "Sehr lange Anfahrt", 180)
        if (e.status4.isNotBlank()) {
            pruefe(e.status4, e.ende, "Einsatzende vor Status 4?", "Sehr lange vor Ort", 8 * 60)
        } else {
            pruefe(e.alarmzeit, e.ende, "Einsatzende vor der Alarmzeit?", "Sehr langer Einsatz", 10 * 60)
        }
        if (gruende.isNotEmpty()) zeiten += Auffaellig(e, gruende.joinToString(" · "))
    }

    // ---------------- Datum
    val datum = liste.mapNotNull { e ->
        val wert = e.datumWert()
        when {
            e.datum.isBlank() -> Auffaellig(e, "Kein Datum")
            wert == null -> Auffaellig(e, "Ungültiges Datum „${e.datum}“")
            wert > heute -> Auffaellig(e, "Datum in der Zukunft (${wert.alsDeutsch()})")
            else -> null
        }
    }

    // ---------------- Fehlende Angaben (der laufende Tag zählt noch nicht)
    val gestern = heute.plusTage(-1).alsIso()
    val unvollstaendig = liste.filter { it.datum.isNotBlank() && it.datum <= gestern && it.fehlendeAngaben().isNotEmpty() }

    // ---------------- Schreibweisen und unbekannte Werte
    val schreibweisen = mutableListOf<Schreibweise>()
    val unbekannt = mutableListOf<Unbekannt>()
    for (feld in Stammfeld.entries) {
        val bekannt = feld.bekannt(d)
        val genau = bekannt.toHashSet()
        val ohneGross = bekannt.associateBy { it.trim().lowercase() }
        val zaehler = LinkedHashMap<String, Int>()
        liste.forEach { e -> feld.werte(e).filter { it.isNotBlank() }.forEach { zaehler[it] = (zaehler[it] ?: 0) + 1 } }
        val fremd = mutableListOf<String>()
        for ((wert, n) in zaehler) {
            if (wert in genau) continue
            val treffer = ohneGross[wert.trim().lowercase()]
            if (treffer != null) schreibweisen += Schreibweise(feld, wert, treffer, n)
            else if (fremd.none { it.trim().equals(wert.trim(), ignoreCase = true) }) fremd += wert.trim()
        }
        // Wer aus der Besatzung entfernt wurde, bleibt draußen („nicht mehr in der Besatzung“).
        if (fremd.isNotEmpty() && feld != Stammfeld.BESATZUNG) unbekannt += Unbekannt(feld, fremd.sortedBy { it.lowercase() })
    }

    return Pruefung(doppelte, zeiten, datum, unvollstaendig, schreibweisen, unbekannt)
}

/** Alle außer dem ersten Einsatz jeder Gruppe – die kommen in den Papierkorb. */
fun Pruefung.doppelteIds(): Set<String> = doppelte.flatMap { it.drop(1) }.map { it.id }.toSet()

/** Schreibt alle Werte so, wie sie in den Stammdaten stehen. */
fun AppDaten.schreibweisenAngleichen(liste: List<Schreibweise>): AppDaten {
    if (liste.isEmpty()) return this
    val jetzt = jetztMillis()
    return copy(
        einsaetze = einsaetze.map { e ->
            val neu = liste.fold(e) { x, s -> s.feld.ersetze(x, s.von, s.nach) }
            if (neu == e) e else neu.copy(geaendert = jetzt)
        },
    )
}

/** Nimmt die unbekannten Werte in die Stammdaten auf. */
fun AppDaten.unbekannteAufnehmen(liste: List<Unbekannt>): AppDaten {
    var neu = this
    for (u in liste) {
        neu = when (u.feld) {
            Stammfeld.STICHWORT -> neu.copy(
                stichworte = neu.stichworte + u.werte.filter { w -> neu.stichworte.none { it.stichwort.equals(w, ignoreCase = true) } }
                    .map { Stichwort(it, herkunft = "Aus dem Daten-Check") },
            )
            Stammfeld.BESATZUNG -> neu.copy(
                besatzung = neu.besatzung + u.werte.filter { w -> neu.besatzung.none { it.name.equals(w, ignoreCase = true) } }
                    .map { Person(it) },
            )
            else -> {
                val typ = u.feld.liste!!
                val werte = neu.liste(typ).toMutableList()
                u.werte.forEach { w -> if (werte.none { it.equals(w, ignoreCase = true) }) werte += w }
                neu.mitListe(typ, werte)
            }
        }
    }
    return neu
}
