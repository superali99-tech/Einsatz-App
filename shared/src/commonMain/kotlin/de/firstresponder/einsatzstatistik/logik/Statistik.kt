package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Auswahl
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.ListenTyp
import kotlinx.datetime.LocalDate

/** Eine Zeile einer Statistiktabelle: Kategorie | Anzahl | Anteil. */
data class Zeile(
    val kategorie: String,
    val anzahl: Int,
    val anteil: Double?,
    val zusatz: String = "",
)

data class Spitze(val wochentag: Int, val stunde: Int, val anzahl: Int)

/** Alle Kennzahlen der Reiter Übersicht bis Stichwortstatistik für eine Auswahl von Einsätzen. */
data class Auswertung(
    val anzahl: Int,
    val mittelAusruecken: Double?,
    val mittelAnfahrt: Double?,
    val mittelGesamt: Double?,
    val kilometer: Double,
    val haeufigsterWochentag: String?,
    val haeufigsteStunde: Int?,
    val haeufigsteAlarmierung: String?,
    val spitze: Spitze?,
    // Übersicht
    val geschlecht: List<Zeile>,
    val altersgruppe: List<Zeile>,
    // Zeitstatistik
    val wochentage: List<Zeile>,
    val stunden: List<Zeile>,
    val wochenart: List<Zeile>,
    /** [stunde][wochentag-1] */
    val matrix: List<IntArray>,
    // Einsatzarten
    val einsatzart: List<Zeile>,
    val sonderrechte: List<Zeile>,
    val alarmierung: List<Zeile>,
    // Orte und Fahrzeuge
    val eigenesFahrzeug: List<Zeile>,
    val hauptamtlich: List<Zeile>,
    val orte: List<Zeile>,
    // Besatzung
    val besatzung: List<Zeile>,
    val qualifikationen: List<Zeile>,
    // Krankenhäuser
    val transport: List<Zeile>,
    val krankenhaeuser: List<Zeile>,
    // Luftrettung
    val luftrettung: List<Zeile>,
    val mitLuftrettung: Int,
    // Stichwortstatistik
    val stichworte: List<Zeile>,
    val mitStichwort: Int,
    val themengruppen: List<Zeile>,
)

data class JahrZeile(val jahr: Int, val anzahl: Int, val mittelGesamt: Double?, val kilometer: Double)

/** Reiter "Monate und Jahre" (bezogen auf das heutige Datum, unabhängig vom Jahresfilter). */
data class Zeitvergleich(
    val jahr: Int,
    val monateJahr: List<Int>,
    val monateVorjahr: List<Int>,
    val isoJahr: Int,
    val aktuelleKw: Int,
    val kwJahr: List<Int>,
    val kwVorjahr: List<Int>,
    val jahre: List<JahrZeile>,
)

object Statistik {

    fun auswerten(einsaetze: List<Einsatz>, daten: AppDaten): Auswertung {
        val liste = einsaetze.filter { it.nummer.isNotBlank() }
        val quali = daten.qualifikationen()

        // ---------------- Übersicht
        val geschlecht = festeKategorien(Auswahl.GESCHLECHT, liste.map { it.geschlecht })
        val altersgruppe = festeKategorien(Auswahl.ALTERSGRUPPE, liste.map { it.altersgruppe })

        // ---------------- Zeitstatistik
        val tagZaehler = IntArray(7)
        val stundenZaehler = IntArray(24)
        val matrix = List(24) { IntArray(7) }
        for (e in liste) {
            val tag = e.wochentag()
            val stunde = e.alarmstunde()
            if (tag != null) tagZaehler[tag - 1]++
            if (stunde != null) stundenZaehler[stunde]++
            if (tag != null && stunde != null) matrix[stunde][tag - 1]++
        }
        val summeTage = tagZaehler.sum()
        val wochentage = WOCHENTAGE.mapIndexed { i, n -> Zeile(n, tagZaehler[i], anteil(tagZaehler[i], summeTage)) }
        val summeStunden = stundenZaehler.sum()
        val stunden = (0..23).map { h ->
            Zeile(h.toString(), stundenZaehler[h], anteil(stundenZaehler[h], summeStunden))
        }
        val wochenart = festeKategorien(listOf("Gerade", "Ungerade"), liste.map { it.wochenart().orEmpty() })

        var spitze: Spitze? = null
        for (h in 0..23) for (t in 0..6) {
            val n = matrix[h][t]
            if (n > 0 && (spitze == null || n > spitze.anzahl)) spitze = Spitze(t + 1, h, n)
        }

        // ---------------- Einsatzarten
        val einsatzart = festeKategorien(Auswahl.EINSATZART, liste.map { it.einsatzart })
        val sonderrechte = festeKategorien(Auswahl.SONDERRECHTE, liste.map { it.sonderrechte })
        val alarmierung = rangliste(liste.map { it.alarmierung }, daten.liste(ListenTyp.ALARMIERUNG))

        // ---------------- Orte und Fahrzeuge
        val eigenesFahrzeug = rangliste(liste.map { it.eigenesFahrzeug }, daten.liste(ListenTyp.DRK))
        val hauptamtlich = rangliste(
            liste.flatMap { listOf(it.uebergabeFahrzeug, it.weiteresFahrzeug) },
            daten.liste(ListenTyp.HLR),
        )
        val orte = rangliste(liste.map { it.ort }, daten.liste(ListenTyp.ORTE))

        // ---------------- Besatzung: gemeinsame Einsätze je Person (jede Person 1x je Einsatz)
        val proPerson = LinkedHashMap<String, Int>()
        daten.besatzung.forEach { proPerson[it.name] = 0 }
        for (e in liste) {
            e.personen.filter { it.isNotBlank() }.toSet().forEach { proPerson[it] = (proPerson[it] ?: 0) + 1 }
        }
        val reihenfolge = daten.besatzung.mapIndexed { i, p -> p.name to i }.toMap()
        val besatzung = proPerson.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }
                .thenBy { reihenfolge[it.key] ?: Int.MAX_VALUE }
                .thenBy { it.key.lowercase() })
            .map { (name, n) ->
                val q = quali[name]
                Zeile(
                    kategorie = name,
                    anzahl = n,
                    anteil = anteil(n, liste.size),
                    zusatz = when {
                        q == null -> "nicht mehr in der Besatzung"
                        q.isBlank() -> "Qualifikation offen"
                        else -> q
                    },
                )
            }
        val qualiNennungen = liste.flatMap { e -> (0..3).map { e.qualifikation(it, quali) } }
        val qualiKategorien = Auswahl.QUALIFIKATION +
            qualiNennungen.filter { it.isNotBlank() && it !in Auswahl.QUALIFIKATION }.distinct().sorted()
        val qualifikationen = festeKategorien(qualiKategorien, qualiNennungen)

        // ---------------- Krankenhäuser
        val transport = festeKategorien(Auswahl.TRANSPORT, liste.map { it.transport })
        val krankenhaeuser = rangliste(liste.map { it.krankenhaus }, daten.liste(ListenTyp.KLINIKEN))

        // ---------------- Luftrettung
        val luftrettung = rangliste(liste.map { it.rth }, daten.liste(ListenTyp.RTH))
        val mitLuftrettung = liste.count { it.rth.isNotBlank() }

        // ---------------- Stichwortstatistik: Anteil an Einsätzen mit dokumentiertem Stichwort
        val katalog = daten.stichworte
        val mitStichwort = liste.count { it.stichwort.isNotBlank() }
        val gruppeVon = katalog.associate { it.stichwort to it.gruppe }
        val stichworte = rangliste(liste.map { it.stichwort }, katalog.map { it.stichwort })
            .map { z ->
                z.copy(
                    anteil = anteil(z.anzahl, mitStichwort),
                    zusatz = gruppeVon[z.kategorie].orEmpty(),
                )
            }
        val themengruppen = rangliste(
            liste.filter { it.stichwort.isNotBlank() }
                .map { gruppeVon[it.stichwort]?.takeIf { g -> g.isNotBlank() } ?: "Ohne Themengruppe" },
            katalog.map { it.gruppe }.distinct(),
        )

        val haeufigsterTag = if (summeTage == 0) null else WOCHENTAGE[indexDesMaximums(tagZaehler)]
        val haeufigsteStunde = if (summeStunden == 0) null else indexDesMaximums(stundenZaehler)

        return Auswertung(
            anzahl = liste.size,
            mittelAusruecken = mittel(liste.mapNotNull { it.ausrueckenMin() }),
            mittelAnfahrt = mittel(liste.mapNotNull { it.anfahrtMin() }),
            mittelGesamt = mittel(liste.mapNotNull { it.gesamtMin() }),
            kilometer = liste.sumOf { it.kilometer ?: 0.0 },
            haeufigsterWochentag = haeufigsterTag,
            haeufigsteStunde = haeufigsteStunde,
            haeufigsteAlarmierung = alarmierung.firstOrNull()?.kategorie,
            spitze = spitze,
            geschlecht = geschlecht,
            altersgruppe = altersgruppe,
            wochentage = wochentage,
            stunden = stunden,
            wochenart = wochenart,
            matrix = matrix,
            einsatzart = einsatzart,
            sonderrechte = sonderrechte,
            alarmierung = alarmierung,
            eigenesFahrzeug = eigenesFahrzeug,
            hauptamtlich = hauptamtlich,
            orte = orte,
            besatzung = besatzung,
            qualifikationen = qualifikationen,
            transport = transport,
            krankenhaeuser = krankenhaeuser,
            luftrettung = luftrettung,
            mitLuftrettung = mitLuftrettung,
            stichworte = stichworte,
            mitStichwort = mitStichwort,
            themengruppen = themengruppen,
        )
    }

    fun zeitvergleich(einsaetze: List<Einsatz>, heute: LocalDate): Zeitvergleich {
        val liste = einsaetze.filter { it.nummer.isNotBlank() }
        val jahr = heute.year
        val isoJahr = isoJahrVon(heute)
        val monateJahr = IntArray(12)
        val monateVorjahr = IntArray(12)
        val kwJahr = IntArray(53)
        val kwVorjahr = IntArray(53)
        for (e in liste) {
            val d = e.datumWert() ?: continue
            when (d.year) {
                jahr -> monateJahr[d.monatNummer - 1]++
                jahr - 1 -> monateVorjahr[d.monatNummer - 1]++
            }
            val iso = isoJahrVon(d)
            val kw = kwVon(d)
            when (iso) {
                isoJahr -> kwJahr[kw - 1]++
                isoJahr - 1 -> kwVorjahr[kw - 1]++
            }
        }
        val jahre = liste.groupBy { it.jahr() }
            .filterKeys { it != null }
            .map { (j, es) ->
                JahrZeile(
                    jahr = j!!,
                    anzahl = es.size,
                    mittelGesamt = mittel(es.mapNotNull { it.gesamtMin() }),
                    kilometer = es.sumOf { it.kilometer ?: 0.0 },
                )
            }
            .sortedByDescending { it.jahr }
        return Zeitvergleich(
            jahr = jahr,
            monateJahr = monateJahr.toList(),
            monateVorjahr = monateVorjahr.toList(),
            isoJahr = isoJahr,
            aktuelleKw = kwVon(heute),
            kwJahr = kwJahr.toList(),
            kwVorjahr = kwVorjahr.toList(),
            jahre = jahre,
        )
    }

    // ------------------------------------------------------------------ Hilfen

    fun anteil(teil: Int, ganzes: Int): Double? = if (ganzes <= 0) null else teil.toDouble() / ganzes

    private fun mittel(werte: List<Int>): Double? = if (werte.isEmpty()) null else werte.average()

    /** Erster Index mit dem größten Wert (wie INDEX/VERGLEICH auf MAX). */
    private fun indexDesMaximums(werte: IntArray): Int {
        var best = 0
        for (i in werte.indices) if (werte[i] > werte[best]) best = i
        return best
    }

    /** Feste Kategorien in fester Reihenfolge; Anteil bezogen auf die Summe der Kategorien. */
    private fun festeKategorien(kategorien: List<String>, werte: List<String>): List<Zeile> {
        val zaehler = kategorien.associateWith { k -> werte.count { it == k } }
        val summe = zaehler.values.sum()
        return kategorien.map { Zeile(it, zaehler.getValue(it), anteil(zaehler.getValue(it), summe)) }
    }

    /**
     * Häufigkeiten aller vorkommenden Werte, absteigend sortiert. Bei Gleichstand gilt die
     * Reihenfolge der Stammdatenliste (wie in der Excel-Vorlage), danach alphabetisch.
     */
    private fun rangliste(werte: List<String>, reihenfolge: List<String>): List<Zeile> {
        val zaehler = LinkedHashMap<String, Int>()
        for (w in werte) {
            if (w.isBlank()) continue
            zaehler[w] = (zaehler[w] ?: 0) + 1
        }
        val summe = zaehler.values.sum()
        val position = reihenfolge.withIndex().associate { it.value to it.index }
        return zaehler.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }
                .thenBy { position[it.key] ?: Int.MAX_VALUE }
                .thenBy { it.key.lowercase() })
            .map { Zeile(it.key, it.value, anteil(it.value, summe)) }
    }
}
