package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Geloescht
import de.firstresponder.einsatzstatistik.data.PAPIERKORB_TAGE
import de.firstresponder.einsatzstatistik.data.Vorlage
import kotlinx.datetime.LocalDate

// ------------------------------------------------------------------ Vorlagen

/** Nur die Felder, die eine Vorlage ausfüllen darf (siehe [Vorlage]). */
fun vorlagenWerte(e: Einsatz): Einsatz = Einsatz(
    id = "",
    alarmierung = e.alarmierung.trim(),
    einsatzart = e.einsatzart.trim(),
    sonderrechte = e.sonderrechte.trim(),
    eigenesFahrzeug = e.eigenesFahrzeug.trim(),
    uebergabeFahrzeug = e.uebergabeFahrzeug.trim(),
    weiteresFahrzeug = e.weiteresFahrzeug.trim(),
    ort = e.ort.trim(),
    person1 = e.person1.trim(),
    person2 = e.person2.trim(),
    person3 = e.person3.trim(),
    person4 = e.person4.trim(),
    transport = e.transport.trim(),
    krankenhaus = e.krankenhaus.trim(),
    rth = e.rth.trim(),
    stichwort = e.stichwort.trim(),
    erstellt = 0L,
    geaendert = 0L,
)

fun vorlageAus(e: Einsatz, name: String): Vorlage = Vorlage(name = name.trim(), werte = vorlagenWerte(e))

/** Hat die Vorlage überhaupt etwas zum Ausfüllen? */
fun vorlageLeer(e: Einsatz): Boolean = vorlagenWerte(e) == Einsatz(id = "", erstellt = 0L, geaendert = 0L)

/** Füllt den Einsatz mit der Vorlage: Was die Vorlage hat, wird eingetragen; der Rest bleibt. */
fun Vorlage.anwenden(e: Einsatz): Einsatz {
    val v = werte
    fun w(neu: String, alt: String) = neu.trim().ifEmpty { alt }
    // Besatzung nur als Ganzes: Hat die Vorlage eine, ersetzt sie die bisherige.
    val mitBesatzung = v.personen.any { it.isNotBlank() }
    return e.copy(
        alarmierung = w(v.alarmierung, e.alarmierung),
        einsatzart = w(v.einsatzart, e.einsatzart),
        sonderrechte = w(v.sonderrechte, e.sonderrechte),
        eigenesFahrzeug = w(v.eigenesFahrzeug, e.eigenesFahrzeug),
        uebergabeFahrzeug = w(v.uebergabeFahrzeug, e.uebergabeFahrzeug),
        weiteresFahrzeug = w(v.weiteresFahrzeug, e.weiteresFahrzeug),
        ort = w(v.ort, e.ort),
        person1 = if (mitBesatzung) v.person1 else e.person1,
        person2 = if (mitBesatzung) v.person2 else e.person2,
        person3 = if (mitBesatzung) v.person3 else e.person3,
        person4 = if (mitBesatzung) v.person4 else e.person4,
        transport = w(v.transport, e.transport),
        krankenhaus = w(v.krankenhaus, e.krankenhaus),
        rth = w(v.rth, e.rth),
        stichwort = w(v.stichwort, e.stichwort),
    )
}

/** Kurz, was die Vorlage ausfüllt: „Atemnot · Musterstadt · RTW 1 · 2 Personen“. */
fun Vorlage.beschreibung(): String {
    val v = werte
    val personen = v.personen.count { it.isNotBlank() }
    return listOfNotNull(
        v.stichwort.ifBlank { null },
        v.einsatzart.ifBlank { null },
        v.ort.ifBlank { null },
        v.eigenesFahrzeug.ifBlank { null },
        when (personen) {
            0 -> null
            1 -> "1 Person"
            else -> "$personen Personen"
        },
    ).joinToString(" · ").ifEmpty { "leer" }
}

/**
 * „Kopieren“ (in der Liste nach rechts wischen): neuer Einsatz mit den Angaben eines vorhandenen –
 * wie eine Vorlage. Datum heute, nächste Nummer; Zeiten, Patient, Adresse und Notiz bleiben leer.
 */
fun kopieVon(vorbild: Einsatz, daten: AppDaten, heute: LocalDate): Einsatz =
    Vorlage(name = "", werte = vorlagenWerte(vorbild)).anwenden(
        Einsatz(nummer = naechsteEinsatznummer(daten.einsaetze), datum = heute.alsIso()),
    )

// ------------------------------------------------------------------ Papierkorb

/** Legt die Einsätze in den Papierkorb (sie verschwinden aus Liste und Statistik). */
fun AppDaten.inPapierkorb(ids: Set<String>, jetzt: Long): AppDaten {
    val weg = einsaetze.filter { it.id in ids }
    if (weg.isEmpty()) return this
    return copy(
        einsaetze = einsaetze.filterNot { it.id in ids },
        papierkorb = papierkorb.filterNot { g -> g.einsatz.id in ids } + weg.map { Geloescht(it, jetzt) },
    )
}

/** Holt Einsätze aus dem Papierkorb zurück. Ist einer schon wieder da (z. B. per Backup), bleibt er einmal. */
fun AppDaten.zurueckholen(ids: Set<String>): AppDaten {
    val vorhanden = einsaetze.map { it.id }.toHashSet()
    val zurueck = papierkorb.filter { it.einsatz.id in ids && it.einsatz.id !in vorhanden }.map { it.einsatz }
    return copy(
        einsaetze = einsaetze + zurueck,
        papierkorb = papierkorb.filterNot { it.einsatz.id in ids },
    )
}

/** Entfernt, was länger als [PAPIERKORB_TAGE] Tage im Papierkorb liegt. */
fun AppDaten.papierkorbAufraeumen(jetzt: Long): AppDaten {
    val grenze = jetzt - PAPIERKORB_TAGE * 24L * 60 * 60 * 1000
    val bleibt = papierkorb.filter { it.geloescht >= grenze }
    return if (bleibt.size == papierkorb.size) this else copy(papierkorb = bleibt)
}

/**
 * Tage, bis der Einsatz endgültig gelöscht wird, aufgerundet: direkt nach dem Löschen
 * [PAPIERKORB_TAGE], am letzten Tag 1, danach 0.
 */
fun Geloescht.restTage(jetzt: Long): Int {
    val tag = 24L * 60 * 60 * 1000
    val rest = geloescht + PAPIERKORB_TAGE * tag - jetzt
    return if (rest <= 0) 0 else ((rest + tag - 1) / tag).toInt()
}
