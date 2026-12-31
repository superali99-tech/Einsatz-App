package de.firstresponder.einsatzstatistik.data

import de.firstresponder.einsatzstatistik.logik.jetztMillis
import de.firstresponder.einsatzstatistik.logik.neueId

/**
 * Ein Einsatz – entspricht einer Zeile der Excel-Tabelle "EinsatzLog" (Reiter Einsätze).
 * Leere Texte bedeuten "nicht ausgefüllt". Datum im Format yyyy-MM-dd, Zeiten als HH:mm.
 * Die berechneten Spalten (Ausrücken min, KW, Qualifikation 1–4 …) stehen in Berechnung.kt.
 */
data class Einsatz(
    val id: String = neueId(),
    val nummer: String = "",
    val datum: String = "",
    val alarmzeit: String = "",
    val status3: String = "",
    val status4: String = "",
    val ende: String = "",
    val alarmierung: String = "",
    val einsatzart: String = "",
    val sonderrechte: String = "",
    val geschlecht: String = "",
    val altersgruppe: String = "",
    val eigenesFahrzeug: String = "",
    val uebergabeFahrzeug: String = "",
    val weiteresFahrzeug: String = "",
    val ort: String = "",
    val adresse: String = "",
    val kilometer: Double? = null,
    val person1: String = "",
    val person2: String = "",
    val person3: String = "",
    val person4: String = "",
    val transport: String = "",
    val krankenhaus: String = "",
    val rth: String = "",
    val stichwort: String = "",
    /** Freie Notiz zu Besonderheiten – ausdrücklich ohne Patientennamen. */
    val notiz: String = "",
    /** Verbrauchtes Material – daraus entsteht die Liste zum Auffüllen. */
    val material: List<Verbrauch> = emptyList(),
    val erstellt: Long = jetztMillis(),
    val geaendert: Long = jetztMillis(),
) {
    val personen: List<String> get() = listOf(person1, person2, person3, person4)

    fun mitPerson(index: Int, name: String): Einsatz = when (index) {
        0 -> copy(person1 = name)
        1 -> copy(person2 = name)
        2 -> copy(person3 = name)
        else -> copy(person4 = name)
    }
}

/** Bei einem Einsatz verbrauchtes Material. [aufgefuellt]: im Fahrzeug oder Rucksack schon ersetzt. */
data class Verbrauch(val name: String, val menge: Int = 1, val aufgefuellt: Boolean = false) {
    companion object {
        const val HOECHSTENS = 999
        const val MAX_NAME = 100
    }
}

/**
 * Der Einsatz, der gerade erfasst wird. [neu]: noch nie gespeichert.
 * [laufend]: der Einsatz findet gerade statt – dann gibt es eine Benachrichtigung
 * mit Datum, Uhrzeit und Fahrzeug, und der Entwurf darf im Hintergrund weiterlaufen.
 */
data class Entwurf(
    val einsatz: Einsatz,
    val neu: Boolean,
    val laufend: Boolean = false,
    /** GPS-Messung der Anfahrt (nur mit eingeschaltetem „GPS: Kilometer & Ort“). */
    val gps: GpsStand? = null,
)

/**
 * Stand der GPS-Messung eines laufenden Einsatzes: gemessene Meter ab Status 3; bei Status 4
 * die Ortsnamen des Handys als Vorschlag ([ort], [adresse]) und [fertig] = true.
 */
data class GpsStand(
    val meter: Double = 0.0,
    val ort: String = "",
    val adresse: String = "",
    val fertig: Boolean = false,
)

/**
 * Ein Bereitschaftsdienst. [beginn] und [ende] sind Ortszeit im Format "2026-12-05T18:00";
 * ein leeres [ende] heißt: der Dienst läuft gerade. [besatzung] und [fahrzeug] werden bei
 * neuen Einsätzen während des Dienstes vorausgefüllt.
 */
data class Dienst(
    val id: String = neueId(),
    val beginn: String,
    val ende: String = "",
    val fahrzeug: String = "",
    val besatzung: List<String> = emptyList(),
    val notiz: String = "",
    val erstellt: Long = jetztMillis(),
    val geaendert: Long = jetztMillis(),
) {
    val laeuft: Boolean get() = ende.isBlank()
}

/** Reiter "Besatzung": Name und Qualifikation. */
data class Person(val name: String, val qualifikation: String = "")

/** Reiter "Stichwortkatalog". */
data class Stichwort(
    val stichwort: String,
    val gruppe: String = "",
    val herkunft: String = "",
    val hinweis: String = "",
)

/** Reiter "Quellen". */
data class Quelle(val thema: String, val information: String, val link: String)

/** Die einfachen Auswahllisten aus dem Reiter "Stammdaten". */
enum class ListenTyp(
    val schluessel: String,
    val titel: String,
    val einzahl: String,
    /** Spaltenüberschrift wie in der Excel-Vorlage (für Export/Import). */
    val spalte: String,
) {
    DRK("drk", "Eigene Fahrzeuge (DRK)", "Fahrzeug", "DRK Fahrzeug"),
    HLR("hlr", "Hauptamtliche Fahrzeuge (HLR)", "Fahrzeug", "HLR Fahrzeug"),
    KLINIKEN("kliniken", "Krankenhäuser", "Krankenhaus", "Krankenhaus"),
    ORTE("orte", "Orte / Dörfer", "Ort", "Ort / Dorf"),
    ALARMIERUNG("alarmierung", "Alarmierungsarten", "Alarmierungsart", "Alarmierungsart"),
    RTH("rth", "RTH / ITH", "Rettungshubschrauber", "RTH / ITH"),
    ;

    /** Liest den Wert aller Einsatzfelder, die auf diese Liste verweisen. */
    fun werte(e: Einsatz): List<String> = when (this) {
        DRK -> listOf(e.eigenesFahrzeug)
        HLR -> listOf(e.uebergabeFahrzeug, e.weiteresFahrzeug)
        KLINIKEN -> listOf(e.krankenhaus)
        ORTE -> listOf(e.ort)
        ALARMIERUNG -> listOf(e.alarmierung)
        RTH -> listOf(e.rth)
    }

    /** Ersetzt im Einsatz alle Vorkommen von [alt] durch [neu] (beim Umbenennen eines Eintrags). */
    fun ersetze(e: Einsatz, alt: String, neu: String): Einsatz = when (this) {
        DRK -> if (e.eigenesFahrzeug == alt) e.copy(eigenesFahrzeug = neu) else e
        HLR -> e.copy(
            uebergabeFahrzeug = if (e.uebergabeFahrzeug == alt) neu else e.uebergabeFahrzeug,
            weiteresFahrzeug = if (e.weiteresFahrzeug == alt) neu else e.weiteresFahrzeug,
        )
        KLINIKEN -> if (e.krankenhaus == alt) e.copy(krankenhaus = neu) else e
        ORTE -> if (e.ort == alt) e.copy(ort = neu) else e
        ALARMIERUNG -> if (e.alarmierung == alt) e.copy(alarmierung = neu) else e
        RTH -> if (e.rth == alt) e.copy(rth = neu) else e
    }

    companion object {
        fun ausSchluessel(s: String): ListenTyp? = entries.firstOrNull { it.schluessel == s }
    }
}

/** Feste Auswahllisten (Datenüberprüfung in der Excel-Vorlage). */
object Auswahl {
    val EINSATZART = listOf("Internistisch", "Neurologisch", "Traumatologisch", "Reanimation")
    val SONDERRECHTE = listOf("Ja", "Nein")
    val GESCHLECHT = listOf("männlich", "weiblich", "divers", "unbekannt")
    val ALTERSGRUPPE = listOf("Kind", "Erwachsen", "unbekannt")
    val TRANSPORT = listOf("Ja", "Nein", "unbekannt")
    val QUALIFIKATION = listOf("Sanitäter", "Rettungssanitäter", "Notfallsanitäter", "Arzt")
}

/** Gelöschter Einsatz: bleibt [PAPIERKORB_TAGE] Tage im Papierkorb und lässt sich zurückholen. */
data class Geloescht(val einsatz: Einsatz, val geloescht: Long)

/** So lange bleiben gelöschte Einsätze im Papierkorb. */
const val PAPIERKORB_TAGE = 30

/**
 * Vorlage für häufige Einsätze (z. B. „Sanitätsdienst Sportplatz“). [werte] enthält nur, was eine
 * Vorlage ausfüllen darf: Alarmierung, Einsatzart, Sonderrechte, Fahrzeuge, Ort, Besatzung,
 * Transport, Krankenhaus, RTH und Stichwort – nichts zum Patienten, keine Zeiten, Adresse oder Notiz.
 */
data class Vorlage(val id: String = neueId(), val name: String, val werte: Einsatz)

/** Eigene Ziele, z. B. 40 Dienststunden im Monat. 0 = kein Ziel gesetzt. */
data class Ziele(
    val stundenMonat: Int = 0,
    val einsaetzeMonat: Int = 0,
    val stundenJahr: Int = 0,
    val einsaetzeJahr: Int = 0,
) {
    val leer: Boolean get() = this == Ziele()

    companion object {
        /** Größtes sinnvolles Ziel (mehr Stunden hat ein Jahr nicht). */
        const val HOECHSTENS = 8784
    }
}

/** Ein Punkt einer Checkliste; [erledigt] gilt für den laufenden Durchgang. */
data class CheckPunkt(val text: String, val erledigt: Boolean = false)

/**
 * Eine Checkliste zum Abhaken, z. B. „Fahrzeugcheck“. [verlauf]: wann sie zuletzt abgeschlossen wurde
 * (neueste zuerst). [beiDienstbeginn]: Die App erinnert während eines Dienstes daran.
 */
data class Checkliste(
    val id: String = neueId(),
    val name: String,
    val punkte: List<CheckPunkt> = emptyList(),
    val beiDienstbeginn: Boolean = false,
    val verlauf: List<Long> = emptyList(),
    val erstellt: Long = jetztMillis(),
    val geaendert: Long = jetztMillis(),
) {
    companion object {
        /** So viele Durchgänge merkt sich eine Liste. */
        const val MAX_VERLAUF = 50
    }
}

/**
 * Fortbildung oder Nachweis (z. B. Führerschein-Kontrolle, G25, Rettungsdienst-Fortbildung).
 * [datum] und [gueltigBis] im Format yyyy-MM-dd oder leer; [stunden] zählen als Fortbildungsstunden.
 */
data class Nachweis(
    val id: String = neueId(),
    val titel: String,
    val datum: String = "",
    val stunden: Double? = null,
    val gueltigBis: String = "",
    /** So viele Tage vor dem Ablauf erinnert die App (0 = nur am letzten Tag, -1 = gar nicht). */
    val erinnerungTage: Int = 30,
    val notiz: String = "",
    val erstellt: Long = jetztMillis(),
    val geaendert: Long = jetztMillis(),
) {
    companion object {
        const val OHNE_ERINNERUNG = -1
        const val MAX_ERINNERUNG = 365
    }
}

/** Gesamter Datenbestand der App. */
data class AppDaten(
    val einsaetze: List<Einsatz> = emptyList(),
    val listen: Map<ListenTyp, List<String>> = ListenTyp.entries.associateWith { emptyList() },
    val besatzung: List<Person> = emptyList(),
    val stichworte: List<Stichwort> = emptyList(),
    /** Bereitschaftsdienste (persönlich – werden nicht mit Einladungen geteilt). */
    val dienste: List<Dienst> = emptyList(),
    val vorlagen: List<Vorlage> = emptyList(),
    val ziele: Ziele = Ziele(),
    val checklisten: List<Checkliste> = emptyList(),
    val nachweise: List<Nachweis> = emptyList(),
    /** Nur in der App-Datei, nicht in Backups. */
    val papierkorb: List<Geloescht> = emptyList(),
) {
    fun liste(typ: ListenTyp): List<String> = listen[typ].orEmpty()

    /** Der Dienst, der gerade läuft (höchstens einer). */
    val laufenderDienst: Dienst? get() = dienste.lastOrNull { it.laeuft }

    fun mitListe(typ: ListenTyp, werte: List<String>): AppDaten =
        copy(listen = listen.toMutableMap().apply { put(typ, werte) })

    /** Name → Qualifikation (wie SVERWEIS auf Besatzung!A:B). */
    fun qualifikationen(): Map<String, String> =
        besatzung.associate { it.name to it.qualifikation }

    companion object {
        /** Neuer Bestand mit den Vorgaben aus der Excel-Vorlage. */
        fun mitVorgaben(): AppDaten = AppDaten(
            einsaetze = emptyList(),
            listen = mapOf(
                ListenTyp.DRK to Vorgaben.DRK_FAHRZEUGE,
                ListenTyp.HLR to Vorgaben.HLR_FAHRZEUGE,
                ListenTyp.KLINIKEN to Vorgaben.KRANKENHAEUSER,
                ListenTyp.ORTE to Vorgaben.ORTE,
                ListenTyp.ALARMIERUNG to Vorgaben.ALARMIERUNGSARTEN,
                ListenTyp.RTH to Vorgaben.RTH_ITH,
            ),
            besatzung = emptyList(),
            stichworte = Vorgaben.STICHWORTKATALOG,
        )
    }
}

/** Vergleich ohne Groß-/Kleinschreibung und Randleerzeichen (für "keine Duplikate"). */
fun String.gleichWie(other: String): Boolean = trim().equals(other.trim(), ignoreCase = true)

fun List<String>.enthaeltWert(wert: String): Boolean = any { it.gleichWie(wert) }
