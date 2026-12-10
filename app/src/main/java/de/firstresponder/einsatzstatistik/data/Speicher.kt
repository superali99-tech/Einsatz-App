package de.firstresponder.einsatzstatistik.data

import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Speichert den Datenbestand als JSON-Datei im privaten App-Speicher.
 * Schreiben erfolgt atomar (temporäre Datei + Umbenennen), die vorige Fassung
 * bleibt als Sicherung erhalten.
 */
class Speicher(private val ordner: File) {
    private val datei = File(ordner, "einsatzdaten.json")
    private val sicherung = File(ordner, "einsatzdaten.vorher.json")
    private val entwurfDatei = File(ordner, "entwurf.json")

    /** Lädt die Daten; beim ersten Start mit den Vorgaben aus der Excel-Vorlage. */
    fun laden(): AppDaten {
        for (f in listOf(datei, sicherung)) {
            if (!f.exists()) continue
            try {
                return JsonFormat.lesen(f.readText(Charsets.UTF_8))
            } catch (_: Exception) {
                // beschädigte Datei aufbewahren und nächste Quelle versuchen
                f.copyTo(File(ordner, f.name + ".defekt-" + System.currentTimeMillis()), overwrite = true)
            }
        }
        return AppDaten.mitVorgaben()
    }

    @Synchronized
    fun speichern(daten: AppDaten) {
        schreibeAtomar(datei, JsonFormat.schreiben(daten, mitKennung = false), sicherung)
    }

    fun entwurfLaden(): Entwurf? {
        if (!entwurfDatei.exists()) return null
        return try {
            val o = JSONObject(entwurfDatei.readText(Charsets.UTF_8))
            Entwurf(
                einsatz = JsonFormat.einsatzAus(o.getJSONObject("einsatz")),
                neu = o.optBoolean("neu", true),
                laufend = o.optBoolean("laufend", false),
            )
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun entwurfSpeichern(entwurf: Entwurf) {
        val o = JSONObject()
            .put("einsatz", JsonFormat.einsatzJson(entwurf.einsatz))
            .put("neu", entwurf.neu)
            .put("laufend", entwurf.laufend)
        schreibeAtomar(entwurfDatei, o.toString(), null)
    }

    @Synchronized
    fun entwurfLoeschen() {
        entwurfDatei.delete()
    }

    private fun schreibeAtomar(ziel: File, inhalt: String, vorher: File?) {
        ordner.mkdirs()
        val tmp = File(ordner, ziel.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(inhalt.toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        if (vorher != null && ziel.exists()) {
            ziel.copyTo(vorher, overwrite = true)
        }
        if (!tmp.renameTo(ziel)) {
            tmp.copyTo(ziel, overwrite = true)
            tmp.delete()
        }
    }
}
