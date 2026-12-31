package de.firstresponder.einsatzstatistik

import org.junit.Assert.assertFalse
import de.firstresponder.einsatzstatistik.logik.sprachBeispiel
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Stichwort
import de.firstresponder.einsatzstatistik.logik.spracheErkennen
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Einsatz per Sprache: Was aus einem gesprochenen Satz erkannt wird. */
class SpracheTest {

    private val heute = LocalDate(2026, 12, 10)
    private val daten = AppDaten(
        besatzung = listOf(Person("Anna Beispiel"), Person("Ben Muster"), Person("Carla Fremd"), Person("Max Mustermann"), Person("Anna Fremd")),
        stichworte = listOf(Stichwort("Atemnot"), Stichwort("Sturz"), Stichwort("Sturz aus Höhe"), Stichwort("PKW VU")),
    )
        .mitListe(ListenTyp.DRK, listOf("RTW 1", "RTW 11", "KTW 2"))
        .mitListe(ListenTyp.HLR, listOf("NEF 3", "RTW 7"))
        .mitListe(ListenTyp.ORTE, listOf("Musterstadt", "Neudorf", "Altdorf"))
        .mitListe(ListenTyp.KLINIKEN, listOf("Klinikum Musterstadt"))
        .mitListe(ListenTyp.ALARMIERUNG, listOf("NOTF 11", "NOTF 11 INF"))
        .mitListe(ListenTyp.RTH, listOf("Christoph 1"))

    private fun sagen(text: String, e: Einsatz = Einsatz(datum = "2026-12-10")) = spracheErkennen(text, daten, heute).anwenden(e)

    @Test
    fun beispielAusDerApp() {
        val e = sagen("RTW 1, Atemnot, Alarm 14 Uhr 20")
        assertEquals("RTW 1", e.eigenesFahrzeug)
        assertEquals("Atemnot", e.stichwort)
        assertEquals("14:20", e.alarmzeit)
        assertEquals("", e.status3)
        assertEquals("2026-12-10", e.datum)
    }

    @Test
    fun ganzerEinsatzInEinemSatz() {
        val e = sagen(
            "Einsatznummer 4711 gestern mit dem RTW eins und Anna Beispiel und Ben nach Neudorf, Sturz aus Höhe, NOTF 11 INF, " +
                "Alarm 14:20 Uhr, ausgerückt 14:22, angekommen um 14 Uhr 30, Ende 15 Uhr, 12 Komma 5 Kilometer, " +
                "mit Blaulicht, traumatologisch, männlich, 45 Jahre alt, Übergabe an NEF drei, Transport ins Klinikum Musterstadt",
        )
        assertEquals("4711", e.nummer)
        assertEquals("2026-12-09", e.datum)
        assertEquals("RTW 1", e.eigenesFahrzeug)
        assertEquals("NEF 3", e.uebergabeFahrzeug)
        assertEquals("Anna Beispiel", e.person1)
        assertEquals("Ben Muster", e.person2)
        assertEquals("Neudorf", e.ort)
        assertEquals("Sturz aus Höhe", e.stichwort)
        assertEquals("NOTF 11 INF", e.alarmierung)
        assertEquals(listOf("14:20", "14:22", "14:30", "15:00"), listOf(e.alarmzeit, e.status3, e.status4, e.ende))
        assertEquals(12.5, e.kilometer!!, 0.001)
        assertEquals("Ja", e.sonderrechte)
        assertEquals("Traumatologisch", e.einsatzart)
        assertEquals("männlich", e.geschlecht)
        assertEquals("Erwachsen", e.altersgruppe)
        assertEquals("Ja", e.transport)
        assertEquals("Klinikum Musterstadt", e.krankenhaus)
    }

    @Test
    fun uhrzeitenAufVerschiedeneArten() {
        fun zeiten(t: String) = sagen(t).let { listOf(it.alarmzeit, it.status3, it.status4, it.ende) }
        assertEquals(listOf("14:20", "14:22", "14:30", "15:10"), zeiten("14:20, 14:22, 14:30, 15:10"))
        assertEquals(listOf("14:20", "14:22", "", ""), zeiten("um 14 Uhr 20 alarmiert, 14 Uhr 22 ausgerückt"))
        assertEquals(listOf("14:20", "14:23", "14:31", ""), zeiten("Alarm 14.20 Uhr Status 3 14:23 Status 4 14 Uhr 31"))
        assertEquals(listOf("", "", "", "08:05"), zeiten("Ende 8 Uhr 5"))
        assertEquals(listOf("09:00", "", "", ""), zeiten("Alarm 9 Uhr"))
        assertEquals(listOf("", "", "", ""), zeiten("Alarm 25 Uhr 70"))
        // Kilometer sind keine Minuten.
        val e = sagen("Alarm 14 Uhr 12 Kilometer")
        assertEquals("14:00", e.alarmzeit)
        assertEquals(12.0, e.kilometer!!, 0.0)
    }

    @Test
    fun datumMitUndOhneJahr() {
        assertEquals("2026-12-05", sagen("am 5.12. Sturz Alarm 14:20").datum)
        assertEquals("14:20", sagen("am 5.12. Sturz Alarm 14:20").alarmzeit)
        assertEquals("2026-12-05", sagen("5. Dezember 2026").datum)
        assertEquals("2025-12-24", sagen("am 24. Dezember").datum) // in der Zukunft → letztes Jahr
        assertEquals("2026-12-08", sagen("vorgestern").datum)
        assertEquals("2026-12-10", sagen("am 31.2. Sturz").datum) // gibt es nicht → bleibt
    }

    @Test
    fun nurEindeutigeNamen() {
        val e = sagen("mit Anna und Max")
        assertEquals("Max Mustermann", e.person1) // „Anna“ gibt es zweimal
        assertEquals("", e.person2)
        assertEquals(listOf("Carla Fremd", "Anna Fremd"), sagen("Carla Fremd und Anna Fremd").personen.take(2))
        assertEquals("Neudorf", sagen("Sturz in Neudorf").ort)
        assertEquals("", sagen("Sturz in Neudorfhausen").ort)
        assertEquals("RTW 11", sagen("RTW 11").eigenesFahrzeug)
    }

    @Test
    fun verneinungenUndKinder() {
        val e = sagen("Kind, 8 Jahre alt, Mädchen, ohne Blaulicht, kein Transport")
        assertEquals("Kind", e.altersgruppe)
        assertEquals("weiblich", e.geschlecht)
        assertEquals("Nein", e.sonderrechte)
        assertEquals("Nein", e.transport)
    }

    @Test
    fun notizIstFreierText() {
        val e = sagen("RTW 1 Sturz Notiz Zufahrt über Neudorf, Alarm war um 14:20", Einsatz(datum = "2026-12-10", notiz = "Alt"))
        assertEquals("Alt\nZufahrt über Neudorf, Alarm war um 14:20", e.notiz)
        assertEquals("", e.ort)
        assertEquals("", e.alarmzeit)
        assertEquals("Sturz", e.stichwort)
    }

    /** Listen, wie sie in echt aussehen: Funkkennung, Strich und Bezeichnung. */
    private val echt = AppDaten(stichworte = listOf(Stichwort("COPD-Exazerbation"), Stichwort("Thoraxschmerz"), Stichwort("PKW VU")))
        .mitListe(ListenTyp.DRK, listOf("40-83-03 | RTW", "40-18-02 | MTW Vito", "40-18-01 | MTW"))
        .mitListe(ListenTyp.HLR, listOf("60-82-01 | NEF Neudorf", "60-83-01 | RTW Neudorf", "60-83-02 | RTW Neudorf", "KTW Altdorf | Funkkennung offen"))
        .mitListe(ListenTyp.ORTE, listOf("Musterstadt / Altdorf", "Reindorf"))
        .mitListe(ListenTyp.KLINIKEN, listOf("KH Reindorf St. Anna Stift", "Klinikum Musterstadt"))
        .mitListe(ListenTyp.ALARMIERUNG, listOf("NOTF 01", "NOTF 11", "NOTF 01 INF", "NOTF VERL"))
        .mitListe(ListenTyp.RTH, listOf("Christoph 12 | Musterstadt (RTH)", "Christoph 1 | Neudorf (RTH)"))

    @Test
    fun fahrzeugeWieManSieSpricht() {
        fun eigenes(t: String) = spracheErkennen(t, echt, heute).anwenden(Einsatz()).eigenesFahrzeug
        listOf("40-83-03", "40 83 3", "40/83/3", "4083 03", "mit dem RTW", "40-83-03 RTW").forEach { assertEquals(it, "40-83-03 | RTW", eigenes(it)) }
        assertEquals("40-18-02 | MTW Vito", eigenes("MTW Vito"))
        assertEquals("40-18-01 | MTW", eigenes("MTW, Alarm 14 Uhr 20"))
        // „RTW Neudorf“ gibt es zweimal – dann lieber nichts als das falsche (und nicht den eigenen RTW).
        val e = spracheErkennen("40 18 1 Alarm 14:20 übergeben an RTW Neudorf", echt, heute).anwenden(Einsatz())
        assertEquals("40-18-01 | MTW" to "", e.eigenesFahrzeug to e.uebergabeFahrzeug)
        assertEquals("14:20", e.alarmzeit)
        val zwei = spracheErkennen("RTW, übergeben an 60 83 2, dazu NEF Neudorf", echt, heute).anwenden(Einsatz())
        assertEquals(listOf("40-83-03 | RTW", "60-83-02 | RTW Neudorf", "60-82-01 | NEF Neudorf"), listOf(zwei.eigenesFahrzeug, zwei.uebergabeFahrzeug, zwei.weiteresFahrzeug))
        assertEquals("4711", spracheErkennen("Einsatznummer 4711 40 83 3", echt, heute).anwenden(Einsatz()).nummer)
    }

    @Test
    fun listenEintraegeWieManSieSpricht() {
        fun e(t: String) = spracheErkennen(t, echt, heute).anwenden(Einsatz())
        assertEquals("NOTF 01", e("Notfall 1").alarmierung)
        assertEquals("NOTF 11", e("Not F 11").alarmierung)
        assertEquals("NOTF 01 INF", e("Notfall 01 Infektion").alarmierung)
        assertEquals("NOTF VERL", e("Notfall Verlegung").alarmierung)
        assertEquals("Musterstadt / Altdorf", e("in Altdorf").ort)
        assertEquals("COPD-Exazerbation", e("COPD Exazerbation").stichwort)
        assertEquals("Thoraxschmerz", e("Thoraxschmerzen").stichwort)
        assertEquals("PKW VU", e("PKW Unfall").stichwort)
        assertEquals("Christoph 12 | Musterstadt (RTH)", e("mit Christoph 12").rth)
        // Der Ortsname allein ist der Ort, mit „Krankenhaus“ die Klinik.
        assertEquals("Reindorf" to "", e("nach Reindorf").let { it.ort to it.krankenhaus })
        assertEquals("KH Reindorf St. Anna Stift", e("Transport ins Krankenhaus Reindorf").krankenhaus)
        assertEquals("KH Reindorf St. Anna Stift", e("Krankenhaus Reindorf Sankt Anna Stift").krankenhaus)
    }

    @Test
    fun beispielsatzWirdVerstanden() {
        for (d in listOf(daten, echt)) {
            val k = spracheErkennen(sprachBeispiel(d), d, heute)
            assertEquals(listOf("Eigenes Fahrzeug", "Stichwort", "Alarmzeit", "Status 4", "Kilometer"), k.zeilen.map { it.first })
        }
        assertEquals("RTW, COPD-Exazerbation, Alarm 14 Uhr 20, angekommen 14 Uhr 31, 8 Kilometer", sprachBeispiel(echt))
        assertFalse(spracheErkennen(sprachBeispiel(AppDaten()), AppDaten(), heute).leer)
    }

    @Test
    fun nichtErkanntesAendertNichts() {
        val vorher = Einsatz(datum = "2026-12-01", stichwort = "Sturz", ort = "Altdorf")
        val k = spracheErkennen("Hallo wie geht es dir", daten, heute)
        assertTrue(k.leer)
        assertEquals(vorher, k.anwenden(vorher))
        assertTrue(spracheErkennen("", daten, heute).leer)
    }
}
