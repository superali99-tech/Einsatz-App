package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Auswahl
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Vorgaben
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.random.Random

/** Frei erfundene, aber realistisch verteilte Einsätze für Oberflächentests. */
object Beispieldaten {
    val ORTE = listOf("Büchen", "Müssen", "Siebeneichen", "Pötrau", "Bröthen", "Fitzen", "Gudow", "Klein Pampau")
    val KLINIKEN = listOf("Klinik Nord", "Klinik Süd", "Kreiskrankenhaus", "Unfallklinik")
    val BESATZUNG = listOf(
        Person("Alex K.", "Notfallsanitäter"),
        Person("Sam B.", "Rettungssanitäter"),
        Person("Robin M.", "Sanitäter"),
        Person("Kim S.", "Sanitäter"),
        Person("Jo P.", "Arzt"),
        Person("Charlie D.", ""),
    )

    fun erzeugen(anzahl: Int = 160, bis: LocalDate = LocalDate.of(2026, 12, 9)): AppDaten {
        val r = Random(7)
        val stichworte = Vorgaben.STICHWORTKATALOG.map { it.stichwort }.shuffled(r).take(25)
        val start = bis.minusYears(2).plusDays(3)
        val tage = ChronoUnit.DAYS.between(start, bis).toInt()
        fun <T> gewichtet(werte: List<T>, gewichte: List<Int>): T {
            var x = r.nextInt(gewichte.sum())
            werte.forEachIndexed { i, w ->
                x -= gewichte[i]
                if (x < 0) return w
            }
            return werte.last()
        }
        fun t(z: LocalTime) = "%02d:%02d".format(z.hour, z.minute)
        val roh = (0 until anzahl).map {
            val datum = start.plusDays(r.nextInt(tage + 1).toLong())
            val stunde = gewichtet((0..23).toList(), listOf(1, 1, 1, 1, 1, 2, 3, 5, 6, 6, 6, 5, 5, 5, 5, 6, 6, 6, 5, 4, 4, 3, 2, 1))
            val alarm = LocalTime.of(stunde, r.nextInt(60))
            val s3 = alarm.plusMinutes(1L + r.nextInt(5))
            val s4 = s3.plusMinutes(3L + r.nextInt(12))
            val ende = alarm.plusMinutes(25L + r.nextInt(70))
            val personen = BESATZUNG.shuffled(r).take(1 + r.nextInt(3)).map { it.name }
            Einsatz(
                datum = datum.toString(),
                alarmzeit = t(alarm),
                status3 = if (r.nextInt(10) < 9) t(s3) else "",
                status4 = if (r.nextInt(10) < 8) t(s4) else "",
                ende = if (r.nextInt(10) < 9) t(ende) else "",
                alarmierung = gewichtet(Vorgaben.ALARMIERUNGSARTEN.take(6), listOf(8, 5, 4, 3, 2, 1)),
                einsatzart = gewichtet(Auswahl.EINSATZART, listOf(50, 18, 27, 5)),
                sonderrechte = gewichtet(listOf("Ja", "Nein", ""), listOf(6, 3, 1)),
                geschlecht = gewichtet(Auswahl.GESCHLECHT, listOf(10, 9, 1, 2)),
                altersgruppe = gewichtet(Auswahl.ALTERSGRUPPE, listOf(2, 12, 1)),
                eigenesFahrzeug = gewichtet(Vorgaben.DRK_FAHRZEUGE.take(3), listOf(10, 3, 1)),
                uebergabeFahrzeug = gewichtet(Vorgaben.HLR_FAHRZEUGE.take(8), listOf(3, 2, 9, 6, 4, 2, 2, 1)),
                weiteresFahrzeug = if (r.nextInt(10) < 3) Vorgaben.HLR_FAHRZEUGE[r.nextInt(2)] else "",
                ort = gewichtet(ORTE, listOf(14, 6, 5, 4, 3, 2, 2, 1)),
                kilometer = (2 + r.nextInt(230)) / 10.0,
                person1 = personen.getOrElse(0) { "" },
                person2 = personen.getOrElse(1) { "" },
                person3 = personen.getOrElse(2) { "" },
                transport = gewichtet(Auswahl.TRANSPORT, listOf(7, 3, 1)),
                krankenhaus = if (r.nextInt(10) < 6) gewichtet(KLINIKEN, listOf(6, 4, 3, 1)) else "",
                rth = if (r.nextInt(100) < 7) Vorgaben.RTH_ITH[r.nextInt(3)] else "",
                stichwort = if (r.nextInt(10) < 9) {
                    stichworte[minOf(stichworte.lastIndex, (r.nextDouble().let { it * it } * stichworte.size).toInt())]
                } else {
                    ""
                },
            )
        }
        val einsaetze = roh.sortedBy { it.datum + it.alarmzeit }
            .mapIndexed { i, e -> e.copy(nummer = (i + 1).toString().padStart(3, '0')) }
        return AppDaten.mitVorgaben()
            .mitListe(ListenTyp.ORTE, ORTE)
            .mitListe(ListenTyp.KLINIKEN, KLINIKEN)
            .copy(einsaetze = einsaetze, besatzung = BESATZUNG)
    }
}
