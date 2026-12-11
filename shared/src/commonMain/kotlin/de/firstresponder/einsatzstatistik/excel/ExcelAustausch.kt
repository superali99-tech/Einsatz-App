package de.firstresponder.einsatzstatistik.excel

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Stichwort
import de.firstresponder.einsatzstatistik.excel.Xlsx.Stil
import de.firstresponder.einsatzstatistik.excel.Xlsx.Zelle
import de.firstresponder.einsatzstatistik.logik.Auswertung
import de.firstresponder.einsatzstatistik.logik.Statistik
import de.firstresponder.einsatzstatistik.logik.WOCHENTAGE
import de.firstresponder.einsatzstatistik.logik.Zeile
import de.firstresponder.einsatzstatistik.logik.alarmstunde
import de.firstresponder.einsatzstatistik.logik.anfahrtMin
import de.firstresponder.einsatzstatistik.logik.ausrueckenMin
import de.firstresponder.einsatzstatistik.logik.datumAusText
import de.firstresponder.einsatzstatistik.logik.datumWert
import de.firstresponder.einsatzstatistik.logik.gesamtMin
import de.firstresponder.einsatzstatistik.logik.isoJahr
import de.firstresponder.einsatzstatistik.logik.jahr
import de.firstresponder.einsatzstatistik.logik.kw
import de.firstresponder.einsatzstatistik.logik.monat
import de.firstresponder.einsatzstatistik.logik.qualifikation
import de.firstresponder.einsatzstatistik.logik.sortierSchluessel
import de.firstresponder.einsatzstatistik.logik.wochenart
import de.firstresponder.einsatzstatistik.logik.wochentag
import de.firstresponder.einsatzstatistik.logik.zahlAusText
import de.firstresponder.einsatzstatistik.logik.zeitAus
import de.firstresponder.einsatzstatistik.logik.zeitpunktAus
import de.firstresponder.einsatzstatistik.logik.dauerMin
import de.firstresponder.einsatzstatistik.logik.umfasst
import de.firstresponder.einsatzstatistik.logik.alsDeutsch
import de.firstresponder.einsatzstatistik.logik.alsIso
import de.firstresponder.einsatzstatistik.logik.alsText
import de.firstresponder.einsatzstatistik.logik.jetztMillis
import de.firstresponder.einsatzstatistik.logik.plusTage
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.daysUntil
import de.firstresponder.einsatzstatistik.logik.heute as heutigesDatum
import kotlin.math.floor
import kotlin.math.roundToInt

/** Spaltenköpfe der Excel-Tabelle "EinsatzLog" (A bis AM) in Originalreihenfolge. */
val EINSATZ_SPALTEN = listOf(
    "Einsatznummer", "Datum", "Alarmzeit", "Status 3", "Status 4", "Ende", "Alarmierung", "Einsatzart",
    "Sonderrechte", "Geschlecht", "Altersgruppe", "Eigenes Fahrzeug", "Übergabe Fahrzeug", "Weiteres Fahrzeug",
    "Ort", "Adresse optional", "Kilometer", "Person 1", "Person 2", "Person 3", "Person 4", "Transport",
    "Krankenhaus", "Ausrücken min", "Anfahrt min", "Gesamt min", "Jahr", "Monat", "ISO Jahr", "KW",
    "Wochentag", "Alarmstunde", "Wochenart", "Qualifikation 1", "Qualifikation 2", "Qualifikation 3",
    "Qualifikation 4", "RTH / ITH", "Einsatzstichwort", "Notiz",
)

private val EXCEL_NULL: LocalDate = LocalDate(1899, 12, 30)

object ExcelExport {

    fun schreiben(daten: AppDaten, heute: LocalDate = heutigesDatum()): ByteArray {
        val auswertung = Statistik.auswerten(daten.einsaetze, daten)
        return Xlsx.schreiben(
            listOf(
                einsaetzeBlatt(daten),
                statistikBlatt(auswertung, heute),
                besatzungBlatt(daten, auswertung),
                stammdatenBlatt(daten),
                stichwortBlatt(daten),
            ) + listOfNotNull(dienstBlatt(daten)),
        )
    }

    private fun kopf(namen: List<String>) = namen.map { Zelle.Text(it, Stil.KOPF) }
    private fun t(s: String): Zelle = if (s.isEmpty()) Zelle.Leer else Zelle.Text(s)
    private fun n(d: Double?, stil: Stil = Stil.STANDARD): Zelle = if (d == null) Zelle.Leer else Zelle.Zahl(d, stil)
    private fun n(i: Int?): Zelle = if (i == null) Zelle.Leer else Zelle.Zahl(i.toDouble())

    private fun datum(iso: String): Zelle {
        val d = de.firstresponder.einsatzstatistik.logik.datumAus(iso) ?: return t(iso)
        return Zelle.Zahl(EXCEL_NULL.daysUntil(d).toDouble(), Stil.DATUM)
    }

    private fun zeit(text: String): Zelle {
        val z = zeitAus(text) ?: return t(text)
        return Zelle.Zahl(z.toSecondOfDay() / 86400.0, Stil.ZEIT)
    }

    /** Rein numerische Nummern ohne führende Null als Zahl, sonst als Text (wie in Excel eingegeben). */
    private fun nummer(s: String): Zelle =
        if (Regex("""^[1-9]\d{0,14}$""").matches(s)) Zelle.Zahl(s.toDouble()) else t(s)

    private fun einsaetzeBlatt(daten: AppDaten): Xlsx.Blatt {
        val quali = daten.qualifikationen()
        val zeilen = mutableListOf<List<Zelle>>(kopf(EINSATZ_SPALTEN))
        daten.einsaetze.sortedBy { it.sortierSchluessel() }.forEach { e ->
            zeilen += listOf(
                nummer(e.nummer), datum(e.datum), zeit(e.alarmzeit), zeit(e.status3), zeit(e.status4), zeit(e.ende),
                t(e.alarmierung), t(e.einsatzart), t(e.sonderrechte), t(e.geschlecht), t(e.altersgruppe),
                t(e.eigenesFahrzeug), t(e.uebergabeFahrzeug), t(e.weiteresFahrzeug), t(e.ort), t(e.adresse),
                n(e.kilometer), t(e.person1), t(e.person2), t(e.person3), t(e.person4), t(e.transport),
                t(e.krankenhaus),
                n(e.ausrueckenMin()?.toDouble(), Stil.DEZIMAL), n(e.anfahrtMin()?.toDouble(), Stil.DEZIMAL),
                n(e.gesamtMin()?.toDouble(), Stil.DEZIMAL),
                n(e.jahr()), n(e.monat()), n(e.isoJahr()), n(e.kw()), n(e.wochentag()), n(e.alarmstunde()),
                t(e.wochenart().orEmpty()),
                t(e.qualifikation(0, quali)), t(e.qualifikation(1, quali)), t(e.qualifikation(2, quali)),
                t(e.qualifikation(3, quali)),
                t(e.rth), t(e.stichwort), t(e.notiz),
            )
        }
        val breiten = EINSATZ_SPALTEN.map { maxOf(12.0, it.length + 4.0) }.toMutableList().apply {
            this[6] = 18.0; this[11] = 22.0; this[12] = 26.0; this[13] = 26.0; this[14] = 18.0; this[15] = 24.0
            this[22] = 22.0; this[37] = 34.0; this[38] = 30.0; this[39] = 40.0
        }
        return Xlsx.Blatt("Einsätze", zeilen, breiten)
    }

    private fun stammdatenBlatt(daten: AppDaten): Xlsx.Blatt {
        val typen = ListenTyp.entries
        val zeilen = mutableListOf<List<Zelle>>(kopf(typen.map { it.spalte }))
        val laenge = typen.maxOf { daten.liste(it).size }
        for (i in 0 until laenge) zeilen += typen.map { t(daten.liste(it).getOrElse(i) { "" }) }
        return Xlsx.Blatt("Stammdaten", zeilen, typen.map { 32.0 })
    }

    private fun besatzungBlatt(daten: AppDaten, a: Auswertung): Xlsx.Blatt {
        val gemeinsam = a.besatzung.associate { it.kategorie to it.anzahl }
        val zeilen = mutableListOf<List<Zelle>>(kopf(listOf("Name", "Qualifikation", "Gemeinsame Einsätze")))
        daten.besatzung.forEach { zeilen += listOf(t(it.name), t(it.qualifikation), n(gemeinsam[it.name] ?: 0)) }
        return Xlsx.Blatt("Besatzung", zeilen, listOf(28.0, 22.0, 20.0))
    }

    /** Reiter "Dienste" – nur, wenn Dienste eingetragen sind. */
    private fun dienstBlatt(daten: AppDaten): Xlsx.Blatt? {
        if (daten.dienste.isEmpty()) return null
        val zeilen = mutableListOf<List<Zelle>>(kopf(DIENST_SPALTEN))
        daten.dienste.sortedBy { it.beginn }.forEach { d ->
            val einsaetze = daten.einsaetze.count { e -> e.nummer.isNotBlank() && d.umfasst(e) }
            zeilen += listOf(
                datum(d.beginn.take(10)), zeit(d.beginn.drop(11)),
                datum(d.ende.take(10)), zeit(d.ende.drop(11)),
                n(if (d.laeuft) null else d.dauerMin()?.let { it / 60.0 }, Stil.DEZIMAL),
                n(einsaetze), t(d.fahrzeug), t(d.besatzung.joinToString(", ")), t(d.notiz),
            )
        }
        return Xlsx.Blatt("Dienste", zeilen, listOf(14.0, 12.0, 14.0, 12.0, 12.0, 18.0, 26.0, 40.0, 40.0))
    }

    private fun stichwortBlatt(daten: AppDaten): Xlsx.Blatt {
        val zeilen = mutableListOf<List<Zelle>>(kopf(listOf("Einsatzstichwort", "Themengruppe", "Herkunft", "Hinweis")))
        daten.stichworte.forEach { zeilen += listOf(t(it.stichwort), t(it.gruppe), t(it.herkunft), t(it.hinweis)) }
        return Xlsx.Blatt("Stichwortkatalog", zeilen, listOf(36.0, 26.0, 28.0, 60.0))
    }

    private fun statistikBlatt(a: Auswertung, heute: LocalDate): Xlsx.Blatt {
        val z = mutableListOf<List<Zelle>>()
        z += listOf(Zelle.Text("FIRST RESPONDER / EINSATZSTATISTIK", Stil.TITEL))
        z += listOf(t("Stand: " + heute.alsDeutsch() + " • alle Jahre"))
        z += emptyList<Zelle>()
        z += kopf(listOf("Kennzahl", "Wert"))
        z += listOf(t("Einsätze gesamt"), n(a.anzahl))
        z += listOf(t("Ø Ausrücken (min)"), n(a.mittelAusruecken, Stil.DEZIMAL))
        z += listOf(t("Ø Anfahrt (min)"), n(a.mittelAnfahrt, Stil.DEZIMAL))
        z += listOf(t("Ø Gesamtdauer (min)"), n(a.mittelGesamt, Stil.DEZIMAL))
        z += listOf(t("Kilometer gesamt"), n(a.kilometer, Stil.DEZIMAL))
        z += listOf(t("Häufigster Wochentag"), t(a.haeufigsterWochentag.orEmpty()))
        z += listOf(t("Häufigste Alarmstunde"), n(a.haeufigsteStunde))
        z += listOf(t("Häufigste Alarmierung"), t(a.haeufigsteAlarmierung.orEmpty()))
        z += listOf(
            t("Häufigster Tag + Stunde"),
            t(a.spitze?.let { "${WOCHENTAGE[it.wochentag - 1]}, ${it.stunde} Uhr (${it.anzahl})" }.orEmpty()),
        )
        fun abschnitt(titel: String, zeilen: List<Zeile>, anteilTitel: String = "Anteil") {
            z += emptyList<Zelle>()
            z += kopf(listOf(titel, "Anzahl", anteilTitel))
            zeilen.forEach { r -> z += listOf(t(r.kategorie), n(r.anzahl), n(r.anteil, Stil.PROZENT)) }
        }
        abschnitt("Geschlecht", a.geschlecht)
        abschnitt("Altersgruppe", a.altersgruppe)
        abschnitt("Wochentag", a.wochentage)
        abschnitt("Alarmstunde", a.stunden)
        abschnitt("Wochenart (KW)", a.wochenart)
        abschnitt("Einsatzart", a.einsatzart)
        abschnitt("Sonderrechte", a.sonderrechte)
        abschnitt("Alarmierung", a.alarmierung)
        abschnitt("Eigenes Fahrzeug", a.eigenesFahrzeug)
        abschnitt("Hauptamtliche Nennungen", a.hauptamtlich)
        abschnitt("Einsatzort", a.orte)
        abschnitt("Besatzung (gemeinsame Einsätze)", a.besatzung, "Anteil an Einsätzen")
        abschnitt("Qualifikation (Nennungen)", a.qualifikationen)
        abschnitt("Transport", a.transport)
        abschnitt("Krankenhaus", a.krankenhaeuser)
        abschnitt("RTH / ITH", a.luftrettung)
        abschnitt("Einsatzstichwort", a.stichworte, "Anteil / Erfahrungswert")
        abschnitt("Themengruppe", a.themengruppen)
        return Xlsx.Blatt("Statistik", z, listOf(40.0, 12.0, 22.0), kopfZeile = 0, autoFilter = false)
    }
}

/** Ergebnis eines Excel-Imports, bevor es übernommen wird. */
/** Spalten des Reiters "Dienste" (Export und Import). */
val DIENST_SPALTEN = listOf(
    "Beginn Datum", "Beginn Uhrzeit", "Ende Datum", "Ende Uhrzeit", "Stunden", "Einsätze im Dienst",
    "Fahrzeug", "Besatzung", "Notiz",
)

data class ImportPaket(
    val einsaetze: List<Einsatz>,
    val listen: Map<ListenTyp, List<String>>,
    val besatzung: List<Person>,
    val stichworte: List<Stichwort>,
    val ohneNummer: Int,
    val dienste: List<Dienst> = emptyList(),
) {
    val leer: Boolean
        get() = einsaetze.isEmpty() && listen.values.all { it.isEmpty() } && besatzung.isEmpty() &&
            stichworte.isEmpty() && dienste.isEmpty()
}

/**
 * Liest die Original-Excel-Vorlage (Kopfzeile in Zeile 4) ebenso wie eine Datei aus dem
 * App-Export (Kopfzeile in Zeile 1). Spalten werden über ihre Überschrift erkannt.
 */
object ExcelImport {

    fun lesen(daten: ByteArray): ImportPaket {
        val blaetter = Xlsx.lesen(daten)
        val (einsaetze, ohneNummer) = einsaetzeLesen(blaetter)
        return ImportPaket(
            einsaetze = einsaetze,
            listen = stammdatenLesen(blaetter),
            besatzung = besatzungLesen(blaetter),
            stichworte = stichworteLesen(blaetter),
            ohneNummer = ohneNummer,
            dienste = diensteLesen(blaetter),
        )
    }

    private fun norm(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    /** Sucht in den ersten Zeilen eine Kopfzeile, die alle [pflicht]-Spalten enthält. */
    private fun kopfzeile(blatt: Xlsx.GelesenesBlatt, pflicht: List<String>): Pair<Int, Map<String, Int>>? {
        for (r in 1..minOf(15, blatt.letzteZeile)) {
            val zeile = blatt.zellen[r] ?: continue
            val spalten = LinkedHashMap<String, Int>()
            zeile.entries.sortedBy { it.key }.forEach { (c, w) ->
                if (!w.istZahl) norm(w.text).let { n -> if (n !in spalten) spalten[n] = c }
            }
            if (pflicht.all { norm(it) in spalten }) return r to spalten
        }
        return null
    }

    private fun blattMit(
        blaetter: List<Xlsx.GelesenesBlatt>,
        bevorzugt: String,
        pflicht: List<String>,
    ): Triple<Xlsx.GelesenesBlatt, Int, Map<String, Int>>? {
        val sortiert = blaetter.sortedByDescending { norm(it.name) == norm(bevorzugt) }
        for (b in sortiert) {
            val k = kopfzeile(b, pflicht) ?: continue
            return Triple(b, k.first, k.second)
        }
        return null
    }

    private fun text(w: Xlsx.Wert?): String {
        if (w == null) return ""
        if (!w.istZahl) return w.text.trim()
        return dezimalOhneNullen(w.text.trim()) ?: w.text.trim()
    }

    private fun datum(w: Xlsx.Wert?): String {
        if (w == null) return ""
        val z = w.zahl
        if (z != null) {
            if (z < 1 || z > 2_958_465) return ""
            return EXCEL_NULL.plusTage(floor(z).toInt()).alsIso()
        }
        return datumAusText(w.text)?.alsIso() ?: ""
    }

    private fun zeit(w: Xlsx.Wert?): String {
        if (w == null) return ""
        val z = w.zahl
        if (z != null) {
            val anteil = z - floor(z)
            val minuten = (anteil * 1440.0).roundToInt() % 1440
            return LocalTime(minuten / 60, minuten % 60).alsText()
        }
        return zeitAus(w.text)?.alsText() ?: ""
    }

    private fun zahl(w: Xlsx.Wert?): Double? {
        if (w == null) return null
        return w.zahl ?: zahlAusText(w.text)
    }

    private fun einsaetzeLesen(blaetter: List<Xlsx.GelesenesBlatt>): Pair<List<Einsatz>, Int> {
        val (blatt, kopf, spalten) = blattMit(blaetter, "Einsätze", listOf("Einsatznummer", "Datum", "Alarmzeit"))
            ?: return emptyList<Einsatz>() to 0
        fun spalte(vararg namen: String): Int? = namen.firstNotNullOfOrNull { spalten[norm(it)] }
        val c = mapOf(
            "nummer" to spalte("Einsatznummer"),
            "datum" to spalte("Datum"),
            "alarm" to spalte("Alarmzeit"),
            "s3" to spalte("Status 3"),
            "s4" to spalte("Status 4"),
            "ende" to spalte("Ende"),
            "alarmierung" to spalte("Alarmierung"),
            "einsatzart" to spalte("Einsatzart"),
            "sonderrechte" to spalte("Sonderrechte"),
            "geschlecht" to spalte("Geschlecht"),
            "altersgruppe" to spalte("Altersgruppe"),
            "eigenes" to spalte("Eigenes Fahrzeug"),
            "uebergabe" to spalte("Übergabe Fahrzeug"),
            "weiteres" to spalte("Weiteres Fahrzeug"),
            "ort" to spalte("Ort"),
            "adresse" to spalte("Adresse optional", "Adresse"),
            "km" to spalte("Kilometer"),
            "p1" to spalte("Person 1"),
            "p2" to spalte("Person 2"),
            "p3" to spalte("Person 3"),
            "p4" to spalte("Person 4"),
            "transport" to spalte("Transport"),
            "krankenhaus" to spalte("Krankenhaus"),
            "rth" to spalte("RTH / ITH", "RTH", "Luftrettung"),
            "stichwort" to spalte("Einsatzstichwort", "Stichwort"),
            "notiz" to spalte("Notiz", "Bemerkung", "Bemerkungen", "Notizen"),
        )
        val eingabeSpalten = c.values.filterNotNull()
        val start = jetztMillis()
        val liste = mutableListOf<Einsatz>()
        var ohneNummer = 0
        for (r in (kopf + 1)..blatt.letzteZeile) {
            val zeile = blatt.zellen[r] ?: continue
            if (eingabeSpalten.none { zeile.containsKey(it) }) continue
            fun w(k: String): Xlsx.Wert? = c[k]?.let { zeile[it] }
            val nummer = text(w("nummer"))
            if (nummer.isEmpty()) {
                ohneNummer++
                continue
            }
            liste += Einsatz(
                nummer = nummer,
                datum = datum(w("datum")),
                alarmzeit = zeit(w("alarm")),
                status3 = zeit(w("s3")),
                status4 = zeit(w("s4")),
                ende = zeit(w("ende")),
                alarmierung = text(w("alarmierung")),
                einsatzart = text(w("einsatzart")),
                sonderrechte = text(w("sonderrechte")),
                geschlecht = text(w("geschlecht")),
                altersgruppe = text(w("altersgruppe")),
                eigenesFahrzeug = text(w("eigenes")),
                uebergabeFahrzeug = text(w("uebergabe")),
                weiteresFahrzeug = text(w("weiteres")),
                ort = text(w("ort")),
                adresse = text(w("adresse")),
                kilometer = zahl(w("km")),
                person1 = text(w("p1")),
                person2 = text(w("p2")),
                person3 = text(w("p3")),
                person4 = text(w("p4")),
                transport = text(w("transport")),
                krankenhaus = text(w("krankenhaus")),
                rth = text(w("rth")),
                stichwort = text(w("stichwort")),
                notiz = text(w("notiz")),
                erstellt = start + liste.size,
                geaendert = start + liste.size,
            )
        }
        return liste to ohneNummer
    }

    private fun stammdatenLesen(blaetter: List<Xlsx.GelesenesBlatt>): Map<ListenTyp, List<String>> {
        val leer = ListenTyp.entries.associateWith { emptyList<String>() }
        // Mindestens eine eindeutige Stammdaten-Spalte muss vorhanden sein.
        val kandidat = listOf("DRK Fahrzeug", "HLR Fahrzeug", "Alarmierungsart").firstNotNullOfOrNull {
            blattMit(blaetter, "Stammdaten", listOf(it))
        } ?: return leer
        val (blatt, kopf, spalten) = kandidat
        return ListenTyp.entries.associateWith { typ ->
            val spalte = spalten[norm(typ.spalte)] ?: return@associateWith emptyList()
            (kopf + 1..blatt.letzteZeile)
                .mapNotNull { r -> text(blatt.wert(r, spalte)).takeIf { it.isNotEmpty() } }
                .distinct()
        }
    }

    private fun besatzungLesen(blaetter: List<Xlsx.GelesenesBlatt>): List<Person> {
        val original = blattMit(blaetter, "Besatzung", listOf("Name (Eingabe)", "Qualifikation (Auswahl)"))
        val export = original ?: blattMit(blaetter, "Besatzung", listOf("Name", "Qualifikation"))
        val (blatt, kopf, spalten) = export ?: return emptyList()
        val nameSpalte = spalten[norm("Name (Eingabe)")] ?: spalten[norm("Name")] ?: return emptyList()
        val qualiSpalte = spalten[norm("Qualifikation (Auswahl)")] ?: spalten[norm("Qualifikation")]
        return (kopf + 1..blatt.letzteZeile).mapNotNull { r ->
            val name = text(blatt.wert(r, nameSpalte))
            if (name.isEmpty()) null else Person(name, qualiSpalte?.let { text(blatt.wert(r, it)) }.orEmpty())
        }.distinctBy { it.name }
    }

    /** Reiter "Dienste" aus einem App-Export (Beginn und Ende als Datum + Uhrzeit). */
    private fun diensteLesen(blaetter: List<Xlsx.GelesenesBlatt>): List<Dienst> {
        val (blatt, kopf, spalten) = blattMit(blaetter, "Dienste", listOf("Beginn Datum", "Beginn Uhrzeit"))
            ?: return emptyList()
        fun s(name: String): Int? = spalten[norm(name)]
        val start = jetztMillis()
        return (kopf + 1..blatt.letzteZeile).mapNotNull { r ->
            fun w(name: String): Xlsx.Wert? = s(name)?.let { blatt.wert(r, it) }
            val beginnDatum = datum(w("Beginn Datum"))
            val beginnZeit = zeit(w("Beginn Uhrzeit"))
            val beginn = zeitpunktAus("${beginnDatum}T$beginnZeit") ?: return@mapNotNull null
            val endeDatum = datum(w("Ende Datum"))
            val endeZeit = zeit(w("Ende Uhrzeit"))
            val ende = zeitpunktAus("${endeDatum}T$endeZeit")
            Dienst(
                beginn = "${beginnDatum}T$beginnZeit",
                ende = if (ende != null) "${endeDatum}T$endeZeit" else "",
                fahrzeug = text(w("Fahrzeug")),
                besatzung = text(w("Besatzung")).split(',').map { it.trim() }.filter { it.isNotEmpty() },
                notiz = text(w("Notiz")),
                erstellt = start + r,
                geaendert = start + r,
            ).takeIf { beginn.year > 1900 }
        }.distinctBy { it.beginn }
    }

    private fun stichworteLesen(blaetter: List<Xlsx.GelesenesBlatt>): List<Stichwort> {
        val (blatt, kopf, spalten) = blattMit(
            blaetter, "Stichwortkatalog", listOf("Einsatzstichwort", "Themengruppe", "Herkunft"),
        ) ?: return emptyList()
        val sw = spalten.getValue(norm("Einsatzstichwort"))
        val gr = spalten.getValue(norm("Themengruppe"))
        val he = spalten.getValue(norm("Herkunft"))
        val hi = spalten[norm("Hinweis")]
        return (kopf + 1..blatt.letzteZeile).mapNotNull { r ->
            val s = text(blatt.wert(r, sw))
            if (s.isEmpty()) null else Stichwort(
                s, text(blatt.wert(r, gr)), text(blatt.wert(r, he)), hi?.let { text(blatt.wert(r, it)) }.orEmpty(),
            )
        }.distinctBy { it.stichwort.lowercase() }
    }
}

/**
 * Zahl aus einer Excel-Zelle als schlichter Text ohne überflüssige Nullen:
 * "123.0" → "123", "1.5E3" → "1500", "0.10" → "0.1". Null bei ungültigem Text.
 */
fun dezimalOhneNullen(text: String): String? {
    val m = Regex("""^([+-]?)(\d*)(?:\.(\d*))?(?:[eE]([+-]?\d{1,4}))?$""").find(text) ?: return null
    val ganz = m.groupValues[2]
    val bruch = m.groupValues[3]
    if (ganz.isEmpty() && bruch.isEmpty()) return null
    var ziffern = (ganz + bruch).trimStart('0')
    var exponent = (m.groupValues[4].ifEmpty { "0" }.toInt()) - bruch.length
    if (ziffern.isEmpty()) return "0"
    val ohneEnde = ziffern.trimEnd('0')
    exponent += ziffern.length - ohneEnde.length
    ziffern = ohneEnde
    if (exponent > 400 || exponent < -400) return null
    val betrag = when {
        exponent >= 0 -> ziffern + "0".repeat(exponent)
        ziffern.length > -exponent -> ziffern.substring(0, ziffern.length + exponent) + "." + ziffern.substring(ziffern.length + exponent)
        else -> "0." + "0".repeat(-exponent - ziffern.length) + ziffern
    }
    return (if (m.groupValues[1] == "-") "-" else "") + betrag
}
