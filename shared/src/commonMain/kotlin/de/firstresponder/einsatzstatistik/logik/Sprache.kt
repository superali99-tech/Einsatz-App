package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.ListenTyp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

/**
 * Was aus einem gesprochenen Satz („RTW 1, Atemnot, Alarm 14 Uhr 20“) erkannt wurde: [zeilen] zum
 * Anzeigen und [anwenden] zum Ausfüllen. Fahrzeuge, Orte, Stichwörter, Kliniken und Namen kommen nur
 * aus den eigenen Listen; der gesprochene Text selbst wird nicht gespeichert.
 */
class SprachErkennung(val zeilen: List<Pair<String, String>>, private val aendern: List<(Einsatz) -> Einsatz>) {
    val leer: Boolean get() = zeilen.isEmpty()

    fun anwenden(e: Einsatz): Einsatz = aendern.fold(e) { x, f -> f(x) }
}

private val ZAHLWOERTER = mapOf(
    "null" to "0", "eins" to "1", "zwei" to "2", "zwo" to "2", "drei" to "3", "vier" to "4", "fünf" to "5", "sechs" to "6",
    "sieben" to "7", "acht" to "8", "neun" to "9", "zehn" to "10", "elf" to "11", "zwölf" to "12",
)

/** „RTW eins“ → „RTW 1“, „12 Komma 5“ → „12,5“, mehrfache Leerzeichen weg. */
private fun vereinfachen(text: String): String =
    text.replace(Regex("\\s+"), " ")
        .replace(Regex("(?i)(?<!\\p{L})(${ZAHLWOERTER.keys.joinToString("|")})(?!\\p{L})")) { ZAHLWOERTER.getValue(it.value.lowercase()) }
        .replace(Regex("(?i)(\\d) komma (\\d)"), "$1,$2")

private const val VOR = "(?i)(?<!\\p{L})"
private const val NACH = "(?!\\p{L})"

private fun wort(ausdruck: String) = Regex("$VOR(?:$ausdruck)$NACH")

/** Notiz am Ende: „… Notiz Patient lag im Garten“. */
private val NOTIZ = Regex("$VOR(?:notiz|bemerkung)$NACH\\s*[:,]?\\s*(.+)$")

private val NUMMER = Regex("$VOR(?:einsatz\\s*-?\\s*)?(?:nummer|nr\\.?)\\s*[:#]?\\s*(\\d[\\d ]{0,16}\\d|\\d)$NACH")

private val DATUM_ZAHL = Regex("(?<![\\d.,:])([0-3]?\\d)\\.\\s?([01]?\\d)\\.(?:\\s?(\\d{4}|\\d{2})(?!\\d))?(?!\\d)")
private val DATUM_WORT = Regex("(?i)(?<!\\d)([0-3]?\\d)\\.? (${MONATE.joinToString("|")})(?: (\\d{4}))?$NACH")

/** „14:20“, „14 Uhr 20“, „14.20 Uhr“, „1420 Uhr“ oder „14 Uhr“. */
private val ZEIT = Regex(
    "(?i)(?<![\\d:,.])(?:(\\d{1,2})\\s?:\\s?(\\d{2})(?!\\d)(?:\\s?uhr)?|(\\d{1,2})\\s?uhr(?:\\s?(\\d{1,2})(?![\\d,.]*\\s?(?:km|kilometer)))?" +
        "|(\\d{1,2})\\.(\\d{2})\\s?uhr|(\\d{2})(\\d{2})\\s?uhr)",
)

private val KILOMETER = Regex("(?i)(?<![\\d,.])(\\d{1,4}(?:[.,]\\d{1,2})?)\\s?(?:km|kilometer)$NACH")
private val ALTER = Regex("(?i)(?<!\\d)(\\d{1,3})(?:\\s?-?\\s?jährig\\p{L}*|\\s?jahre?(?: alt)?$NACH)")

private enum class ZeitArt(val titel: String, val label: Regex, val setzen: (Einsatz, String) -> Einsatz) {
    ALARM("Alarmzeit", wort("alarm|alarmzeit|alarmiert|alarmierung|alarmiert worden|einsatzbeginn"), { e, z -> e.copy(alarmzeit = z) }),
    STATUS3("Status 3", wort("status 3|ausgerückt|ausrücken|losgefahren|abfahrt"), { e, z -> e.copy(status3 = z) }),
    STATUS4("Status 4", wort("status 4|angekommen|ankunft|eingetroffen|vor ort"), { e, z -> e.copy(status4 = z) }),
    ENDE("Ende", wort("ende|einsatzende|beendet|fertig|wieder frei|frei|status 1|status 2|zurück"), { e, z -> e.copy(ende = z) }),
}

/** Erkennt die Angaben in einem gesprochenen Satz. [heute] braucht es für „gestern“ und Daten ohne Jahr. */
fun spracheErkennen(gesprochen: String, daten: AppDaten, heute: LocalDate): SprachErkennung {
    val zeilen = ArrayList<Pair<String, String>>()
    val aendern = ArrayList<(Einsatz) -> Einsatz>()
    fun gefunden(titel: String, wert: String, f: (Einsatz) -> Einsatz) {
        zeilen += titel to wert
        aendern += f
    }

    var t = vereinfachen(gesprochen.trim())
    /** Schneidet einen Treffer heraus, damit nichts doppelt gelesen wird. */
    fun weg(bereich: IntRange) {
        t = t.replaceRange(bereich, " · ")
    }

    // Alles nach „Notiz“ ist freier Text – daraus wird sonst nichts gelesen.
    val notiz = NOTIZ.find(t)
    if (notiz != null) weg(notiz.range)

    // Fahrzeuge zuerst: Funkkennungen wie „40 83 3“ sollen nicht als Nummer oder Uhrzeit gelten.
    val drk = daten.liste(ListenTyp.DRK)
    val fahrzeuge = treffer(t, sprechweisen(drk) { teile(it, '|') } + sprechweisen(daten.liste(ListenTyp.HLR)) { teile(it, '|') }) { weg(it) }
    val eigenes = fahrzeuge.firstOrNull { it in drk }
    val andere = fahrzeuge.filter { it != eigenes }

    NUMMER.find(t)?.let { m ->
        val n = m.groupValues[1].filter { it.isDigit() }
        weg(m.range)
        gefunden("Einsatznummer", n) { it.copy(nummer = n) }
    }

    // ---------------------------------------------------------------- Datum
    val datum = DATUM_ZAHL.find(t)?.let { m ->
        val (tag, monat, jahr) = m.destructured
        datumAusTeilen(tag.toInt(), monat.toInt(), jahr, heute)?.also { weg(m.range) }
    } ?: DATUM_WORT.find(t)?.let { m ->
        val (tag, monat, jahr) = m.destructured
        datumAusTeilen(tag.toInt(), MONATE.indexOfFirst { it.equals(monat, ignoreCase = true) } + 1, jahr, heute)?.also { weg(m.range) }
    } ?: when {
        wort("vorgestern").containsMatchIn(t) -> heute.plusTage(-2)
        wort("gestern").containsMatchIn(t) -> heute.plusTage(-1)
        wort("heute").containsMatchIn(t) -> heute
        else -> null
    }
    datum?.let { d -> gefunden("Datum", d.alsDeutsch()) { it.copy(datum = d.alsIso()) } }

    // ---------------------------------------------------------------- Werte aus den eigenen Listen
    eigenes?.let { w -> gefunden("Eigenes Fahrzeug", w) { it.copy(eigenesFahrzeug = w) } }
    andere.getOrNull(0)?.let { w -> gefunden("Übergabe Fahrzeug", w) { it.copy(uebergabeFahrzeug = w) } }
    andere.getOrNull(1)?.let { w -> gefunden("Weiteres Fahrzeug", w) { it.copy(weiteresFahrzeug = w) } }
    fun ausListe(kandidaten: List<String>, namen: (String) -> List<String> = { emptyList() }): String? =
        treffer(t, sprechweisen(kandidaten, namen), hoechstens = 1) { weg(it) }.firstOrNull()
    ausListe(daten.liste(ListenTyp.ALARMIERUNG))?.let { w -> gefunden("Alarmierung", w) { it.copy(alarmierung = w) } }
    val vomKrankenhaus = KLINIK.containsMatchIn(t)
    ausListe(daten.liste(ListenTyp.KLINIKEN)) { if (vomKrankenhaus) klinikNamen(it) else emptyList() }
        ?.let { w -> gefunden("Krankenhaus", w) { it.copy(krankenhaus = w) } }
    ausListe(daten.liste(ListenTyp.RTH)) { teile(it, '|').take(1) }?.let { w -> gefunden("RTH / ITH", w) { it.copy(rth = w) } }
    ausListe(daten.stichworte.map { it.stichwort })?.let { w -> gefunden("Stichwort", w) { it.copy(stichwort = w) } }
    ausListe(daten.liste(ListenTyp.ORTE)) { teile(it, '/') }?.let { w -> gefunden("Ort", w) { it.copy(ort = w) } }

    // ---------------------------------------------------------------- Uhrzeiten
    val zeiten = ZEIT.findAll(t).mapNotNull { m ->
        val g = m.groupValues.drop(1)
        val paar = when {
            g[0].isNotEmpty() -> g[0] to g[1]
            g[2].isNotEmpty() -> g[2] to g[3].ifEmpty { "0" }
            g[4].isNotEmpty() -> g[4] to g[5]
            else -> g[6] to g[7]
        }
        val (h, min) = paar.first.toInt() to paar.second.toInt()
        if (h in 0..23 && min in 0..59) m.range to "${h.toString().padStart(2, '0')}:${min.toString().padStart(2, '0')}" else null
    }.toList()
    val arten = zeitenZuordnen(t, zeiten.map { it.first })
    ZeitArt.entries.forEach { art ->
        val i = arten.indexOf(art)
        if (i >= 0) gefunden(art.titel, zeiten[i].second) { art.setzen(it, zeiten[i].second) }
    }

    // ---------------------------------------------------------------- Kilometer
    KILOMETER.find(t)?.let { m ->
        zahlAusText(m.groupValues[1])?.let { km ->
            weg(m.range)
            gefunden("Kilometer", "${zahlEingabe(km)} km") { it.copy(kilometer = km) }
        }
    }

    // ---------------------------------------------------------------- Feste Auswahl
    fun auswahl(titel: String, wahl: List<Pair<String, String>>, setzen: (Einsatz, String) -> Einsatz) {
        val wert = wahl.firstOrNull { (_, muster) -> wort(muster).containsMatchIn(t) }?.first ?: return
        gefunden(titel, wert) { setzen(it, wert) }
    }
    auswahl(
        "Einsatzart",
        listOf(
            "Reanimation" to "reanimation|reanimiert|rea", "Internistisch" to "internistisch\\p{L}*",
            "Neurologisch" to "neurologisch\\p{L}*", "Traumatologisch" to "traumatologisch\\p{L}*|trauma",
        ),
    ) { e, w -> e.copy(einsatzart = w) }
    auswahl(
        "Sonderrechte",
        listOf(
            "Nein" to "(?:ohne|keine) (?:sonderrechte\\p{L}*|sondersignal|blaulicht)|sonderrechte nein",
            "Ja" to "sonderrechte\\p{L}*|sondersignal|blaulicht",
        ),
    ) { e, w -> e.copy(sonderrechte = w) }
    auswahl(
        "Geschlecht",
        listOf("weiblich" to "weiblich\\p{L}*|frau|patientin|mädchen", "männlich" to "männlich\\p{L}*|mann|junge", "divers" to "divers"),
    ) { e, w -> e.copy(geschlecht = w) }
    val alter = ALTER.find(t)?.groupValues?.get(1)?.toIntOrNull()
    if (alter != null && alter < 14) {
        gefunden("Altersgruppe", "Kind") { it.copy(altersgruppe = "Kind") }
    } else if (alter != null && alter in 18..120) {
        gefunden("Altersgruppe", "Erwachsen") { it.copy(altersgruppe = "Erwachsen") }
    } else {
        auswahl(
            "Altersgruppe",
            listOf("Kind" to "kind|kleinkind|baby|säugling|mädchen|junge", "Erwachsen" to "erwachsen\\p{L}*|mann|frau"),
        ) { e, w -> e.copy(altersgruppe = w) }
    }
    auswahl(
        "Transport",
        listOf(
            "Nein" to "(?:kein|ohne) transport|nicht transportiert|transport nein|vor ort verblieben",
            "Ja" to "transport|transportiert",
        ),
    ) { e, w -> e.copy(transport = w) }

    // ---------------------------------------------------------------- Besatzung
    val personen = personenIn(t, daten.besatzung.map { it.name })
    if (personen.isNotEmpty()) {
        gefunden("Besatzung", personen.joinToString(", ")) { e -> (0..3).fold(e) { x, i -> x.mitPerson(i, personen.getOrElse(i) { "" }) } }
    }

    notiz?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { n ->
        val schoen = n.replaceFirstChar { it.uppercase() }
        gefunden("Notiz", schoen) { e -> e.copy(notiz = if (e.notiz.isBlank()) schoen else e.notiz.trimEnd() + "\n" + schoen) }
    }
    return SprachErkennung(zeilen, aendern)
}

// ---------------------------------------------------------------- So wird ein Listeneintrag gesprochen

private val KLINIK = wort("krankenhaus|klinik|klinikum|kh|spital|transport|transportiert")

/** Wörter, die in vielen Kliniknamen vorkommen und deshalb allein nichts sagen. */
private val KLINIK_ALLGEMEIN = setOf("krankenhaus", "klinik", "klinikum", "kliniken", "stift", "sankt", "campus", "universitätsklinikum", "zentrum", "standort")

private fun klinikNamen(eintrag: String): List<String> =
    eintrag.split(NICHT_WORT).filter { it.length >= 4 && it.lowercase() !in KLINIK_ALLGEMEIN && it.none { c -> c.isDigit() } }

private val NICHT_WORT = Regex("[^\\p{L}\\p{N}]+")

/** „40-83-03 | RTW“ → „40-83-03“ und „RTW“; Angaben in Klammern fallen weg. */
private fun teile(eintrag: String, trenner: Char): List<String> =
    eintrag.replace(Regex("\\(.*?\\)"), " ").split(trenner).map { it.trim() }.filter { it.length >= 2 }

/** Abkürzungen aus den Listen und wie man sie ausspricht. */
private val AUSGESPROCHEN = mapOf(
    "notf" to "notf|notfall|not f", "verl" to "verl|verlegung", "inf" to "inf|infekt\\p{L}*", "kh" to "kh|krankenhaus",
    "vu" to "vu|verkehrsunfall|unfall", "st" to "st|sankt",
)

/** [wert] ist null, wenn die Sprechweise zu mehreren Einträgen passt („RTW Neudorf“ gibt es zweimal). */
private class Sprechweise(val muster: Regex, val laenge: Int, val wert: String?)

/** Suchmuster: führende Nullen, Striche und Leerzeichen sind egal, bei langen Wörtern auch die Endung. */
private fun sprechMuster(begriff: String): Regex? {
    val woerter = vereinfachen(begriff).split(NICHT_WORT).filter { it.isNotEmpty() }
    if (woerter.isEmpty()) return null
    val kern = woerter.joinToString("[^\\p{L}\\p{N}]*") { w ->
        when {
            w.all { it.isDigit() } -> "0*" + w.trimStart('0').ifEmpty { "0" }
            w.lowercase() in AUSGESPROCHEN -> "(?:${AUSGESPROCHEN.getValue(w.lowercase())})"
            w.length >= 6 && w.all { it.isLetter() } -> Regex.escape(w) + "(?:en|e|n|s)?"
            else -> Regex.escape(w)
        }
    }
    return Regex("(?i)(?<![\\p{L}\\p{N}])$kern(?![\\p{L}\\p{N}])")
}

private fun sprechweisen(eintraege: List<String>, namen: (String) -> List<String>): List<Sprechweise> {
    val zuName = LinkedHashMap<String, MutableSet<String>>()
    for (e in eintraege.map { it.trim() }.filter { it.length >= 2 }.distinct()) {
        for (n in listOf(e) + namen(e)) zuName.getOrPut(n.lowercase()) { LinkedHashSet() } += e
    }
    // Der ganze Name gewinnt immer, auch wenn er zugleich Teil eines anderen Eintrags ist.
    val ganze = eintraege.associateBy { it.trim().lowercase() }
    return zuName.mapNotNull { (n, wer) -> sprechMuster(n)?.let { Sprechweise(it, n.length, ganze[n]?.trim() ?: wer.singleOrNull()) } }
}

/** Findet Einträge im Text, das Genaueste zuerst; Ergebnis in der Reihenfolge, in der sie gesagt wurden. */
private fun treffer(text: String, weisen: List<Sprechweise>, hoechstens: Int = 3, verbraucht: (IntRange) -> Unit): List<String> {
    var rest = text
    val stellen = ArrayList<Pair<Int, String>>()
    val weg = ArrayList<IntRange>()
    for (w in weisen.sortedByDescending { it.laenge }) {
        if (stellen.size >= hoechstens) break
        val m = w.muster.find(rest) ?: continue
        // Gleich lang ersetzen, damit die Fundstellen stimmen.
        rest = rest.replaceRange(m.range, "·".repeat(m.value.length))
        weg += m.range
        if (w.wert != null && stellen.none { it.second == w.wert }) stellen += m.range.first to w.wert
    }
    weg.sortedByDescending { it.first }.forEach(verbraucht)
    return stellen.sortedBy { it.first }.map { it.second }
}

/** Ein Beispielsatz mit eigenem Fahrzeug und Stichwort – so, wie die App ihn versteht. */
fun sprachBeispiel(daten: AppDaten): String {
    val fahrzeuge = daten.liste(ListenTyp.DRK)
    val fahrzeug = haeufigste(daten.einsaetze, n = 1) { listOf(it.eigenesFahrzeug) }.firstOrNull { it in fahrzeuge } ?: fahrzeuge.firstOrNull()
    val kurz = fahrzeug?.let { f -> teile(f, '|').lastOrNull { n -> fahrzeuge.count { n in teile(it, '|') } == 1 } } ?: fahrzeug ?: "Sonderrechte"
    val stichworte = daten.stichworte.map { it.stichwort }
    val stichwort = haeufigste(daten.einsaetze, n = 1) { listOf(it.stichwort) }.firstOrNull { it in stichworte }
        ?: stichworte.firstOrNull { it == "Atemnot" } ?: stichworte.firstOrNull() ?: "Internistisch"
    return "$kurz, $stichwort, Alarm 14 Uhr 20, angekommen 14 Uhr 31, 8 Kilometer"
}

/** Ohne Jahr gilt das letzte passende Datum; Daten in der Zukunft gibt es bei Einsätzen nicht. */
private fun datumAusTeilen(tag: Int, monat: Int, jahr: String, heute: LocalDate): LocalDate? {
    val j = when (jahr.length) {
        4 -> jahr.toInt()
        2 -> 2000 + jahr.toInt()
        else -> null
    }
    if (j != null) return datumOderNull(j, monat, tag)?.takeIf { it <= heute }
    val d = datumOderNull(heute.year, monat, tag)
    return if (d != null && d <= heute) d else datumOderNull(heute.year - 1, monat, tag)
}

/**
 * Welche Uhrzeit ist was? Entscheidend ist das Wort davor („Alarm 14:20“), sonst das danach
 * („14:22 ausgerückt“). Zeiten ganz ohne Wort füllen der Reihe nach Alarm, Status 3, Status 4, Ende.
 */
private fun zeitenZuordnen(t: String, zeiten: List<IntRange>): List<ZeitArt?> {
    class Label(val art: ZeitArt, val bereich: IntRange)
    val labels = ZeitArt.entries.flatMap { a -> a.label.findAll(t).map { Label(a, it.range) } }.toMutableList()
    val ergebnis = arrayOfNulls<ZeitArt>(zeiten.size)
    zeiten.forEachIndexed { i, z ->
        val von = if (i == 0) 0 else zeiten[i - 1].last + 1
        val bis = if (i == zeiten.lastIndex) t.length else zeiten[i + 1].first
        val davor = labels.filter { it.bereich.first >= von && it.bereich.last < z.first && it.art !in ergebnis }.maxByOrNull { it.bereich.first }
        val label = davor ?: labels.filter { it.bereich.first > z.last && it.bereich.last < bis && it.art !in ergebnis }.minByOrNull { it.bereich.first }
        if (label != null) {
            ergebnis[i] = label.art
            labels.remove(label)
        }
    }
    for (i in ergebnis.indices) {
        if (ergebnis[i] != null) continue
        val ab = ergebnis.take(i).filterNotNull().maxOfOrNull { it.ordinal + 1 } ?: 0
        ergebnis[i] = ZeitArt.entries.drop(ab).firstOrNull { it !in ergebnis }
    }
    return ergebnis.toList()
}

/** Namen aus der Besatzungsliste: der ganze Name oder ein Teil, der nur zu einer Person passt. */
private fun personenIn(text: String, namen: List<String>): List<String> {
    val stellen = HashMap<String, Int>()
    var rest = text
    for (n in namen.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sortedByDescending { it.length }) {
        val m = sprechMuster(n)?.find(rest) ?: continue
        stellen[n] = m.range.first
        // Gleich lang ersetzen, damit die Reihenfolge der Fundstellen stimmt.
        rest = rest.replaceRange(m.range, " ".repeat(m.value.length))
    }
    val teile = namen.flatMap { n -> n.split(' ', ',').filter { it.length >= 3 }.map { it.lowercase() to n } }.groupBy({ it.first }, { it.second })
    for ((teil, wer) in teile) {
        val n = wer.distinct().singleOrNull()?.trim() ?: continue
        if (n in stellen) continue
        sprechMuster(teil)?.find(rest)?.let { stellen[n] = it.range.first }
    }
    return stellen.entries.sortedBy { it.value }.map { it.key }.take(4)
}

/**
 * Kurz nach Mitternacht erfasst: „Alarm 23:40“ um 0:15 Uhr war gestern. Nur bei höchstens 12 Stunden
 * Abstand – sonst ist die Uhrzeit wohl falsch verstanden worden und das Datum bleibt.
 */
fun Einsatz.mitAlarmVonGestern(jetzt: LocalDateTime): Einsatz {
    val alarm = zeitAus(alarmzeit) ?: return this
    val vor = jetzt.hour * 60 + jetzt.minute - (alarm.hour * 60 + alarm.minute)
    return if (vor < 0 && vor + 1440 <= 720) copy(datum = jetzt.date.plusTage(-1).alsIso()) else this
}
