package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.abgleich.Datensaetze
import de.firstresponder.einsatzstatistik.abgleich.Zusammenfuehren
import de.firstresponder.einsatzstatistik.bericht.BerichtZeitraum
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.data.Ziele
import de.firstresponder.einsatzstatistik.logik.ErfolgArt
import de.firstresponder.einsatzstatistik.logik.alsIso
import de.firstresponder.einsatzstatistik.logik.erfolge
import de.firstresponder.einsatzstatistik.logik.neueErfolge
import de.firstresponder.einsatzstatistik.logik.plusTage
import de.firstresponder.einsatzstatistik.logik.statistikBild
import de.firstresponder.einsatzstatistik.logik.zielStaende
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Erfolge, Ziele, Jahreskalender und Statistik als Bild (1.10.0). */
class Version110Test {

    private val jetzt = LocalDateTime(2026, 12, 10, 12, 0)

    private fun e(nr: Int, datum: String, alarm: String = "10:00", ort: String = "Musterstadt", person: String = "Anna Beispiel", km: Double? = null, rth: String = "") =
        Einsatz(nummer = nr.toString(), datum = datum, alarmzeit = alarm, ort = ort, person1 = "Max Mustermann", person2 = person, kilometer = km, rth = rth)

    private fun wert(d: AppDaten, art: ErfolgArt) = erfolge(d, "Max Mustermann", jetzt).first { it.art == art }

    @Test
    fun abzeichenBekommenDenTagAnDemSieGeschafftSind() {
        val start = LocalDate(2026, 1, 1)
        // Absichtlich durcheinander gespeichert: gezählt wird nach Datum.
        val daten = AppDaten(einsaetze = (0 until 12).map { e(it, start.plusTage(it).alsIso()) }.reversed())
        val einsaetze = wert(daten, ErfolgArt.EINSAETZE)
        assertEquals(12, einsaetze.wert)
        assertEquals(listOf(1, 10), einsaetze.erreicht.map { it.stufe })
        assertEquals(LocalDate(2026, 1, 1), einsaetze.erreicht[0].datum)
        assertEquals(LocalDate(2026, 1, 10), einsaetze.erreicht[1].datum)
        assertEquals(25, einsaetze.naechste)
        assertEquals(12f / 25f, einsaetze.anteil, 0.001f)
        assertEquals(1, wert(daten, ErfolgArt.FEIERTAGE).wert)
    }

    @Test
    fun abzeichenZaehlenNurWasPasst() {
        val daten = AppDaten(
            einsaetze = listOf(
                e(1, "2026-12-05", "22:00", km = 60.0), // Samstag, nachts
                e(2, "2026-12-07", "05:59", ort = "musterstadt ", person = "anna beispiel", km = 40.5), // Montag, nachts
                e(3, "2026-12-08", "06:00", ort = "Neudorf", person = "Ben Muster", rth = "Christoph 1"),
                e(4, "2025-12-24", "12:00", ort = "", person = ""),
                Einsatz(datum = "2026-12-09"), // ohne Nummer zählt nicht
            ),
            dienste = listOf(
                Dienst(beginn = "2026-12-01T08:00", ende = "2026-12-01T20:00"),
                Dienst(beginn = "2026-12-05T08:00", ende = "2026-12-05T20:00"),
            ),
        )
        assertEquals(4, wert(daten, ErfolgArt.EINSAETZE).wert)
        assertEquals(2, wert(daten, ErfolgArt.NACHT).wert)
        assertEquals(1, wert(daten, ErfolgArt.WOCHENENDE).wert)
        assertEquals(1, wert(daten, ErfolgArt.FEIERTAGE).wert)
        assertEquals(2, wert(daten, ErfolgArt.ORTE).wert)
        assertEquals(2, wert(daten, ErfolgArt.KOLLEGEN).wert) // ohne den eigenen Namen
        assertEquals(1, wert(daten, ErfolgArt.HUBSCHRAUBER).wert)
        assertEquals(2, wert(daten, ErfolgArt.JAHRE).wert)
        assertEquals(100, wert(daten, ErfolgArt.KILOMETER).erreicht.single().stufe)
        val stunden = wert(daten, ErfolgArt.STUNDEN)
        assertEquals(24, stunden.wert)
        assertEquals(LocalDate(2026, 12, 5), stunden.erreicht.single().datum)
    }

    @Test
    fun ohneDatenGibtEsKeineAbzeichen() {
        val liste = erfolge(AppDaten(), null, jetzt)
        assertEquals(ErfolgArt.entries.size, liste.size)
        assertTrue(liste.all { it.erreicht.isEmpty() && it.wert == 0 && it.anteil == 0f })
    }

    @Test
    fun nurNeueStufenWerdenGemeldet() {
        val neun = AppDaten(einsaetze = (1..9).map { e(it, "2026-03-0$it") })
        val zehn = neun.copy(einsaetze = neun.einsaetze + e(10, "2026-03-10"))
        val vorher = erfolge(neun, null, jetzt)
        val nachher = erfolge(zehn, null, jetzt)
        assertEquals(listOf(ErfolgArt.EINSAETZE to 10), neueErfolge(vorher, nachher))
        assertTrue(neueErfolge(nachher, nachher).isEmpty())
        assertTrue(neueErfolge(nachher, vorher).isEmpty())
    }

    @Test
    fun zieleZaehlenMonatUndJahr() {
        val daten = AppDaten(
            einsaetze = listOf(e(1, "2026-12-01"), e(2, "2026-11-30"), e(3, "2025-12-05")),
            dienste = listOf(
                Dienst(beginn = "2026-12-01T08:00", ende = "2026-12-01T20:30"),
                Dienst(beginn = "2026-01-01T08:00", ende = "2026-01-01T20:00"),
                Dienst(beginn = "2025-12-01T08:00", ende = "2025-12-01T20:00"),
            ),
            ziele = Ziele(stundenMonat = 40, einsaetzeMonat = 1, stundenJahr = 100, einsaetzeJahr = 3),
        )
        val (stundenMonat, einsaetzeMonat, stundenJahr, einsaetzeJahr) = zielStaende(daten, jetzt)
        assertEquals(12.5, stundenMonat.ist, 0.001)
        assertEquals("Noch 27,5 Stunden in 22 Tagen", stundenMonat.rest)
        assertTrue(einsaetzeMonat.geschafft)
        assertEquals("Geschafft!", einsaetzeMonat.rest)
        assertEquals(24.5, stundenJahr.ist, 0.001)
        assertEquals("Noch 1 Einsatz in 22 Tagen", einsaetzeJahr.rest)
        assertTrue(zielStaende(daten.copy(ziele = Ziele()), jetzt).isEmpty())
        // Letzter Tag des Jahres
        assertEquals(1, zielStaende(daten, LocalDateTime(2026, 12, 31, 9, 0)).first().tageUebrig)
    }

    @Test
    fun zieleBleibenImBackupUndUngueltigesWirdBegrenzt() {
        val daten = AppDaten(ziele = Ziele(stundenMonat = 40, einsaetzeJahr = 120))
        assertEquals(daten.ziele, JsonFormat.lesen(JsonFormat.schreiben(daten)).ziele)
        // Alte Backups kennen keine Ziele.
        assertFalse(JsonFormat.schreiben(AppDaten()).contains("ziele"))
        assertEquals(Ziele(), JsonFormat.lesen(JsonFormat.schreiben(AppDaten())).ziele)
        val kaputt = JsonFormat.schreiben(daten).replace("\"stundenMonat\":40", "\"stundenMonat\":-5").replace("\"einsaetzeJahr\":120", "\"einsaetzeJahr\":999999")
        assertEquals(Ziele(einsaetzeJahr = Ziele.HOECHSTENS), JsonFormat.lesen(kaputt).ziele)
    }

    @Test
    fun zieleGleichenSichJeZielAb() {
        val basis = Ziele(stundenMonat = 40, einsaetzeMonat = 5)
        val hier = basis.copy(stundenMonat = 50)
        val server = basis.copy(einsaetzeMonat = 8, einsaetzeJahr = 100)
        assertEquals(Ziele(stundenMonat = 50, einsaetzeMonat = 8, einsaetzeJahr = 100), Zusammenfuehren.ziele(basis, hier, server))
        // Neues Gerät ohne Ziele übernimmt die vom Server.
        val satz = Zusammenfuehren.satz(Datensaetze.ZIELE, null, JsonFormat.zieleJson(Ziele()), JsonFormat.zieleJson(server))
        assertEquals(server, JsonFormat.zieleAus(satz))
        val d = Datensaetze.uebernehmen(AppDaten(), mapOf(Datensaetze.ZIELE to Datensaetze.ausServer(Datensaetze.ZIELE, satz, 0)))
        assertEquals(server, d.ziele)
    }

    @Test
    fun aufDemBildStehenNurZahlen() {
        val daten = AppDaten(
            einsaetze = listOf(
                e(1, "2026-12-05", "23:10", km = 12.0).copy(status3 = "23:12", status4 = "23:20", adresse = "Musterweg", stichwort = "Atemnot", notiz = "geheim", krankenhaus = "Klinik Musterstadt"),
                e(2, "2026-12-05"),
                e(3, "2026-11-01"),
            ),
            dienste = listOf(Dienst(beginn = "2026-12-05T18:00", ende = "2026-12-06T06:00")),
        )
        val monat = statistikBild(daten, BerichtZeitraum(2026, 12), jetzt)
        assertEquals("Mein Dezember 2026", monat.titel)
        assertEquals(2, monat.einsaetze)
        assertEquals("Einsatz-App_2026-12.png", monat.dateiname)
        assertEquals(mapOf("Dienststunden" to "12", "Einsatztage" to "1", "Nachts" to "1", "Am Wochenende" to "2", "Kilometer" to "12", "Ø Anfahrt" to "8 min"), monat.zahlen.toMap())
        val jahr = statistikBild(daten, BerichtZeitraum(2026), jetzt)
        assertEquals(3, jahr.einsaetze)
        assertEquals(2, jahr.jeMonat[11])
        val alles = monat.toString() + jahr
        listOf("Musterstadt", "Musterweg", "Atemnot", "geheim", "Klinik", "Anna", "Max").forEach { assertFalse(it, it in alles) }
        assertNull(statistikBild(AppDaten(), BerichtZeitraum(2026), jetzt).zahlen.firstOrNull())
    }
}
