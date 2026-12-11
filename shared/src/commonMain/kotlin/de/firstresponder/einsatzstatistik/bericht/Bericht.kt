package de.firstresponder.einsatzstatistik.bericht

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.logik.MONATE
import de.firstresponder.einsatzstatistik.logik.MONATE_KURZ
import de.firstresponder.einsatzstatistik.logik.Statistik
import de.firstresponder.einsatzstatistik.logik.Zeile
import de.firstresponder.einsatzstatistik.logik.alsDeutsch
import de.firstresponder.einsatzstatistik.logik.beginnZeit
import de.firstresponder.einsatzstatistik.logik.bestwerte
import de.firstresponder.einsatzstatistik.logik.datumDeutsch
import de.firstresponder.einsatzstatistik.logik.datumWert
import de.firstresponder.einsatzstatistik.logik.dauerMin
import de.firstresponder.einsatzstatistik.logik.gesamtMin
import de.firstresponder.einsatzstatistik.logik.jahr
import de.firstresponder.einsatzstatistik.logik.monat
import de.firstresponder.einsatzstatistik.logik.prozentDeutsch
import de.firstresponder.einsatzstatistik.logik.sortierSchluessel
import de.firstresponder.einsatzstatistik.logik.stundenText
import de.firstresponder.einsatzstatistik.logik.umfasst
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/** Zeitraum eines Berichts: ein Monat oder ein ganzes Jahr ([monat] = null). */
data class BerichtZeitraum(val jahr: Int, val monat: Int? = null) {
    val titel: String
        get() = if (monat == null) "Jahresbericht $jahr" else "Einsatzbericht ${MONATE[monat - 1]} $jahr"

    val kurz: String get() = if (monat == null) "Jahr $jahr" else "${MONATE[monat - 1]} $jahr"

    val dateiname: String
        get() = if (monat == null) "Einsatzbericht_$jahr.pdf" else "Einsatzbericht_$jahr-${monat.toString().padStart(2, '0')}.pdf"

    fun umfasst(e: Einsatz): Boolean = e.jahr() == jahr && (monat == null || e.monat() == monat)
}

/**
 * Einsatzbericht als PDF: Kennzahlen, Diagramme, Ranglisten, Bestwerte, Dienste und die Liste der
 * Einsätze – ohne Adressen und Notizen, also ohne Angaben, die auf Patienten schließen lassen.
 */
object Bericht {

    /** Auswahl für den Dialog: dieser und letzter Monat, dieses und letztes Jahr, dazu Zeiträume mit Einsätzen. */
    fun zeitraeume(daten: AppDaten, heute: LocalDate): List<BerichtZeitraum> {
        val monat = heute.month.number
        val vorMonat = if (monat == 1) BerichtZeitraum(heute.year - 1, 12) else BerichtZeitraum(heute.year, monat - 1)
        val feste = listOf(
            BerichtZeitraum(heute.year, monat),
            vorMonat,
            BerichtZeitraum(heute.year),
            BerichtZeitraum(heute.year - 1),
        )
        val mitDaten = daten.einsaetze.mapNotNull { e ->
            val d = e.datumWert() ?: return@mapNotNull null
            BerichtZeitraum(d.year, d.month.number)
        }.distinct().sortedWith(compareByDescending<BerichtZeitraum> { it.jahr }.thenByDescending { it.monat ?: 0 })
        val jahre = daten.einsaetze.mapNotNull { it.jahr() }.distinct().sortedDescending().map { BerichtZeitraum(it) }
        return (feste + jahre + mitDaten).distinct()
    }

    fun erstellen(daten: AppDaten, zeitraum: BerichtZeitraum, name: String, heute: LocalDate): ByteArray {
        val einsaetze = daten.einsaetze.filter { it.nummer.isNotBlank() && zeitraum.umfasst(it) }
            .sortedBy { it.sortierSchluessel() }
        val a = Statistik.auswerten(einsaetze, daten)
        val dok = PdfDokument()
        val l = Layout(dok)
        l.neueSeite()

        // ---------------------------------------------------------------- Kopf
        val s = l.s
        s.rechteck(0.0, 0.0, dok.breite, 78.0, fuellung = DUNKEL)
        s.text(RAND, 40.0, zeitraum.titel, 21.0, fett = true, farbe = WEISS)
        val unter = listOf("First Responder · Einsatzstatistik", name.trim()).filter { it.isNotEmpty() }.joinToString(" · ")
        s.text(RAND, 60.0, unter, 10.0, farbe = HELLBLAU)
        s.text(dok.breite - RAND, 40.0, "Erstellt am ${heute.alsDeutsch()}", 9.0, farbe = WEISS, ausrichtung = 1)
        s.text(dok.breite - RAND, 60.0, if (einsaetze.size == 1) "1 Einsatz" else "${einsaetze.size} Einsätze", 9.0, farbe = HELLBLAU, ausrichtung = 1)
        l.y = 104.0

        if (einsaetze.isEmpty()) {
            l.ueberschrift("Keine Einsätze")
            l.absatz("Für ${zeitraum.kurz} sind keine Einsätze eingetragen.")
        } else {
            // ------------------------------------------------------------ Kennzahlen
            l.ueberschrift("Kennzahlen")
            val dienstMin = daten.dienste.filter { d ->
                val b = d.beginnZeit() ?: return@filter false
                b.year == zeitraum.jahr && (zeitraum.monat == null || b.date.month.number == zeitraum.monat)
            }.sumOf { it.dauerMin() ?: 0L }
            val kacheln = listOf(
                "Einsätze" to einsaetze.size.toString(),
                "Ø Ausrücken" to minuten(a.mittelAusruecken),
                "Ø Anfahrt" to minuten(a.mittelAnfahrt),
                "Ø Einsatzdauer" to minuten(a.mittelGesamt),
                "Mit Sonderrechten" to anteilVon(a.sonderrechte, "Ja"),
                "Transport ins KH" to anteilVon(a.transport, "Ja"),
                "Kilometer gesamt" to (if (a.kilometer > 0) zahlDeutsch(a.kilometer, 1) else "–"),
                if (dienstMin > 0) "Dienststunden" to stundenText(dienstMin)
                else "Häufigster Tag" to (a.haeufigsterWochentag ?: "–"),
            )
            l.kacheln(kacheln)

            // ------------------------------------------------------------ Diagramme
            if (zeitraum.monat == null) {
                val jeMonat = IntArray(12)
                einsaetze.forEach { e -> e.monat()?.let { jeMonat[it - 1]++ } }
                l.saeulen("Einsätze je Monat", MONATE_KURZ, jeMonat.toList(), 120.0)
            } else {
                val tage = tageImMonat(zeitraum.jahr, zeitraum.monat)
                val jeTag = IntArray(tage)
                einsaetze.forEach { e -> e.datumWert()?.let { jeTag[it.day - 1]++ } }
                l.saeulen("Einsätze je Tag", (1..tage).map { if (it == 1 || it % 5 == 0) it.toString() else "" }, jeTag.toList(), 100.0)
            }
            l.saeulen(
                "Uhrzeit der Alarmierung",
                (0..23).map { if (it % 3 == 0) it.toString() else "" },
                a.stunden.map { it.anzahl },
                80.0,
            )

            // ------------------------------------------------------------ Ranglisten (zweispaltig)
            val listen = listOf(
                "Einsatzarten" to a.einsatzart,
                "Alarmierung" to a.alarmierung,
                "Orte" to a.orte,
                "Stichwörter" to a.stichworte,
                "Krankenhäuser" to a.krankenhaeuser,
                "Besatzung (gemeinsame Einsätze)" to a.besatzung,
            ).map { (t, z) -> t to z.filter { it.anzahl > 0 }.sortedByDescending { it.anzahl }.take(5) }
                .filter { it.second.isNotEmpty() }
            listen.chunked(2).forEach { paar -> l.ranglistenPaar(paar, einsaetze.size) }

            // ------------------------------------------------------------ Bestwerte
            // Im Monatsbericht sagt „Meiste Einsätze in einem Monat“ nichts aus.
            val besten = bestwerte(einsaetze).filter { zeitraum.monat == null || it.titel != "Meiste Einsätze in einem Monat" }
            if (besten.isNotEmpty()) {
                l.platz(28.0 + besten.size * 17.0 + 6.0)
                l.ueberschrift("Bestwerte")
                besten.forEach { b -> l.dreispaltig(b.titel, b.wert, b.detail) }
                l.y += 6.0
            }

            // ------------------------------------------------------------ Dienste
            val dienste = daten.dienste.filter { d ->
                val b = d.beginnZeit() ?: return@filter false
                b.year == zeitraum.jahr && (zeitraum.monat == null || b.date.month.number == zeitraum.monat)
            }
            if (dienste.isNotEmpty()) {
                val imDienst = einsaetze.count { e -> dienste.any { it.umfasst(e) } }
                l.platz(28.0 + 4 * 17.0 + 6.0)
                l.ueberschrift("Dienste")
                l.dreispaltig("Bereitschaftsdienste", dienste.size.toString(), "")
                l.dreispaltig("Dienststunden", stundenText(dienstMin) + " h", "")
                l.dreispaltig("Einsätze im Dienst", "$imDienst von ${einsaetze.size}", "")
                if (dienstMin > 0) {
                    l.dreispaltig("Einsätze je 24 h Dienst", zahlDeutsch(imDienst * 1440.0 / dienstMin, 2), "")
                }
                l.y += 6.0
            }

            // ------------------------------------------------------------ Einsatzliste
            l.einsatzliste(einsaetze)
        }

        l.fusszeilen(zeitraum.titel)
        return dok.bytes(zeitraum.titel)
    }

    private fun minuten(wert: Double?): String = if (wert == null) "–" else zahlDeutsch(wert, 1) + " min"

    private fun anteilVon(zeilen: List<Zeile>, kategorie: String): String {
        val summe = zeilen.sumOf { it.anzahl }
        if (summe == 0) return "–"
        val n = zeilen.firstOrNull { it.kategorie == kategorie }?.anzahl ?: 0
        return prozentDeutsch(n.toDouble() / summe)
    }

    private fun tageImMonat(jahr: Int, monat: Int): Int {
        val erster = LocalDate(jahr, monat, 1)
        val naechster = if (monat == 12) LocalDate(jahr + 1, 1, 1) else LocalDate(jahr, monat + 1, 1)
        return (naechster.toEpochDays() - erster.toEpochDays()).toInt()
    }
}

// ------------------------------------------------------------------------- Gestaltung

private const val RAND = 40.0
private val DUNKEL = PdfFarbe.hex(0x273B49)
private val AKZENT = PdfFarbe.hex(0x00677E)
private val AKZENT_HELL = PdfFarbe.hex(0xCDEFFA)
private val HELLBLAU = PdfFarbe.hex(0xCFF5FF)
private val WEISS = PdfFarbe.hex(0xFFFFFF)
private val TEXT = PdfFarbe.hex(0x1A1F26)
private val GRAU = PdfFarbe.hex(0x5E6C7A)
private val LINIE = PdfFarbe.hex(0xD5DDE4)
private val KACHEL = PdfFarbe.hex(0xEEF3F6)
private val ZEBRA = PdfFarbe.hex(0xF4F7F9)

/** Schreibt von oben nach unten und beginnt bei Bedarf eine neue Seite. */
private class Layout(val dok: PdfDokument) {
    val seiten = mutableListOf<PdfSeite>()
    lateinit var s: PdfSeite
    var y = 0.0
    val breite = dok.breite - 2 * RAND
    private val unten = dok.hoehe - 56.0

    fun neueSeite() {
        s = dok.neueSeite()
        seiten += s
        y = 48.0
    }

    /** Sorgt dafür, dass [hoehe] Punkt auf die Seite passen. */
    fun platz(hoehe: Double) {
        if (y + hoehe > unten) neueSeite()
    }

    fun ueberschrift(text: String) {
        platz(40.0)
        s.text(RAND, y + 12.0, text, 12.5, fett = true, farbe = DUNKEL)
        s.linie(RAND, y + 18.0, RAND + breite, y + 18.0, LINIE, 0.8)
        y += 28.0
    }

    fun absatz(text: String) {
        s.umbrechen(text, 10.0, breite).forEach { zeile ->
            platz(14.0)
            s.text(RAND, y + 10.0, zeile, 10.0, farbe = TEXT)
            y += 14.0
        }
        y += 6.0
    }

    fun kacheln(werte: List<Pair<String, String>>) {
        val proZeile = 4
        val abstand = 8.0
        val b = (breite - abstand * (proZeile - 1)) / proZeile
        val h = 50.0
        werte.chunked(proZeile).forEach { reihe ->
            platz(h + abstand)
            reihe.forEachIndexed { i, (titel, wert) ->
                val x = RAND + i * (b + abstand)
                s.rechteck(x, y, b, h, fuellung = KACHEL)
                s.rechteck(x, y, 3.0, h, fuellung = AKZENT)
                s.text(x + 12.0, y + 24.0, s.kuerzen(wert, 16.0, b - 18.0, fett = true), 16.0, fett = true, farbe = AKZENT)
                s.text(x + 12.0, y + 40.0, s.kuerzen(titel, 8.5, b - 18.0), 8.5, farbe = GRAU)
            }
            y += h + abstand
        }
        y += 8.0
    }

    /** Säulendiagramm mit Werten über den Säulen. */
    fun saeulen(titel: String, beschriftung: List<String>, werte: List<Int>, hoehe: Double) {
        platz(hoehe + 52.0)
        s.text(RAND, y + 10.0, titel, 10.5, fett = true, farbe = DUNKEL)
        y += 20.0
        val max = (werte.maxOrNull() ?: 0).coerceAtLeast(1)
        val n = werte.size
        val schritt = breite / n
        val saeule = (schritt * 0.7).coerceAtMost(28.0)
        val boden = y + hoehe
        s.linie(RAND, boden, RAND + breite, boden, LINIE, 0.8)
        werte.forEachIndexed { i, w ->
            val x = RAND + i * schritt + (schritt - saeule) / 2
            if (w > 0) {
                val h = (hoehe - 12.0) * w / max
                s.rechteck(x, boden - h, saeule, h, fuellung = AKZENT)
                s.text(x + saeule / 2, boden - h - 3.0, w.toString(), 7.0, farbe = TEXT, ausrichtung = 0)
            }
            val text = beschriftung.getOrElse(i) { "" }
            if (text.isNotEmpty()) s.text(x + saeule / 2, boden + 10.0, text, 7.0, farbe = GRAU, ausrichtung = 0)
        }
        y = boden + 24.0
    }

    /** Zwei Ranglisten nebeneinander (Top 5 mit Balken und Anzahl). */
    fun ranglistenPaar(paar: List<Pair<String, List<Zeile>>>, gesamt: Int) {
        val spalte = (breite - 20.0) / 2
        val zeilen = paar.maxOf { it.second.size }
        val h = 22.0 + zeilen * 17.0 + 10.0
        platz(h)
        paar.forEachIndexed { i, (titel, liste) ->
            val x = RAND + i * (spalte + 20.0)
            s.text(x, y + 10.0, titel, 10.5, fett = true, farbe = DUNKEL)
            val max = (liste.maxOfOrNull { it.anzahl } ?: 1).coerceAtLeast(1)
            liste.forEachIndexed { j, z ->
                val zy = y + 22.0 + j * 17.0
                val textBreite = spalte * 0.52
                s.text(x, zy + 9.0, s.kuerzen(z.kategorie, 8.5, textBreite - 4.0), 8.5, farbe = TEXT)
                val balkenX = x + textBreite
                val balkenMax = spalte - textBreite - 30.0
                s.rechteck(balkenX, zy + 2.0, balkenMax, 9.0, fuellung = AKZENT_HELL)
                s.rechteck(balkenX, zy + 2.0, balkenMax * z.anzahl / max, 9.0, fuellung = AKZENT)
                s.text(x + spalte, zy + 9.5, z.anzahl.toString(), 8.5, fett = true, farbe = TEXT, ausrichtung = 1)
            }
        }
        y += h
    }

    fun dreispaltig(a: String, b: String, c: String) {
        platz(17.0)
        s.text(RAND, y + 10.0, s.kuerzen(a, 9.0, 170.0), 9.0, farbe = TEXT)
        s.text(RAND + 175.0, y + 10.0, s.kuerzen(b, 9.0, 110.0, fett = true), 9.0, fett = true, farbe = AKZENT)
        s.text(RAND + 290.0, y + 10.0, s.kuerzen(c, 9.0, breite - 290.0), 9.0, farbe = GRAU)
        s.linie(RAND, y + 15.0, RAND + breite, y + 15.0, ZEBRA, 0.6)
        y += 17.0
    }

    fun einsatzliste(einsaetze: List<Einsatz>) {
        val spalten = listOf(
            "Nr." to 58.0, "Datum" to 50.0, "Alarm" to 30.0, "Dauer" to 34.0, "Alarmierung" to 72.0,
            "Einsatzart" to 70.0, "Ort" to 96.0, "Stichwort" to 105.28,
        )
        fun kopf() {
            s.rechteck(RAND, y, breite, 16.0, fuellung = DUNKEL)
            var x = RAND
            spalten.forEach { (t, b) ->
                s.text(x + 4.0, y + 11.0, t, 8.0, fett = true, farbe = WEISS)
                x += b
            }
            y += 16.0
        }
        platz(80.0)
        s.text(RAND, y + 12.0, "Einsätze", 12.5, fett = true, farbe = DUNKEL)
        y += 22.0
        kopf()
        einsaetze.forEachIndexed { i, e ->
            if (y + 14.0 > dok.hoehe - 56.0) {
                neueSeite()
                kopf()
            }
            if (i % 2 == 1) s.rechteck(RAND, y, breite, 14.0, fuellung = ZEBRA)
            val werte = listOf(
                e.nummer, datumDeutsch(e.datum), e.alarmzeit, e.gesamtMin()?.let { "$it min" }.orEmpty(),
                e.alarmierung, e.einsatzart, e.ort, e.stichwort,
            )
            var x = RAND
            spalten.forEachIndexed { j, (_, b) ->
                s.text(x + 4.0, y + 10.0, s.kuerzen(werte[j].trim(), 7.8, b - 6.0), 7.8, farbe = TEXT)
                x += b
            }
            y += 14.0
        }
        y += 10.0
        platz(20.0)
        s.text(RAND, y + 8.0, "Ohne Adressen, Notizen und Patientendaten.", 7.5, farbe = GRAU)
        y += 14.0
    }

    fun fusszeilen(titel: String) {
        seiten.forEachIndexed { i, seite ->
            val fy = dok.hoehe - 30.0
            seite.linie(RAND, fy - 10.0, dok.breite - RAND, fy - 10.0, LINIE, 0.6)
            seite.text(RAND, fy, "Einsatz-App · $titel", 7.5, farbe = GRAU)
            seite.text(dok.breite - RAND, fy, "Seite ${i + 1} von ${seiten.size}", 7.5, farbe = GRAU, ausrichtung = 1)
        }
    }
}
