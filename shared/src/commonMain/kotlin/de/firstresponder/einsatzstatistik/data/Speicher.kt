package de.firstresponder.einsatzstatistik.data

import de.firstresponder.einsatzstatistik.logik.jetztMillis
import de.firstresponder.einsatzstatistik.plattform.DATEISYSTEM
import de.firstresponder.einsatzstatistik.plattform.Sperre
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.use

/**
 * Speichert den Datenbestand als JSON-Datei im privaten App-Speicher.
 * Schreiben erfolgt atomar (temporäre Datei + Umbenennen), die vorige Fassung
 * bleibt als Sicherung erhalten.
 */
class Speicher(private val ordner: Path, private val fs: FileSystem = DATEISYSTEM) {
    private val datei = ordner / "einsatzdaten.json"
    private val sicherung = ordner / "einsatzdaten.vorher.json"
    private val entwurfDatei = ordner / "entwurf.json"
    private val sperre = Sperre()

    /** Lädt die Daten; beim ersten Start mit den Vorgaben aus der Excel-Vorlage. */
    fun laden(): AppDaten {
        for (f in listOf(datei, sicherung)) {
            if (!fs.exists(f)) continue
            try {
                return JsonFormat.lesen(textLesen(f))
            } catch (_: Exception) {
                // beschädigte Datei aufbewahren und nächste Quelle versuchen
                runCatching { fs.copy(f, ordner / (f.name + ".defekt-" + jetztMillis())) }
            }
        }
        return AppDaten.mitVorgaben()
    }

    /** Gibt es schon gespeicherte Daten (oder ist das der erste Start)? */
    fun vorhanden(): Boolean = fs.exists(datei) || fs.exists(sicherung)

    fun speichern(daten: AppDaten) = sperre.mit {
        schreibeAtomar(datei, JsonFormat.schreiben(daten, mitKennung = false), sicherung)
    }

    fun entwurfLaden(): Entwurf? {
        if (!fs.exists(entwurfDatei)) return null
        return try {
            val o = jsonObjekt(textLesen(entwurfDatei))
            Entwurf(
                einsatz = JsonFormat.einsatzAus(o.objekt("einsatz") ?: return null),
                neu = o.wahr("neu", true),
                laufend = o.wahr("laufend", false),
                gps = o.objekt("gps")?.let { g ->
                    GpsStand(
                        meter = g.zahlDouble("meter") ?: 0.0,
                        ort = g.text("ort"),
                        adresse = g.text("adresse"),
                        fertig = g.wahr("fertig", false),
                    )
                },
            )
        } catch (_: Exception) {
            null
        }
    }

    fun entwurfSpeichern(entwurf: Entwurf) = sperre.mit {
        val o = buildJsonObject {
            put("einsatz", JsonFormat.einsatzJson(entwurf.einsatz))
            put("neu", entwurf.neu)
            put("laufend", entwurf.laufend)
            entwurf.gps?.let { g ->
                put(
                    "gps",
                    buildJsonObject {
                        put("meter", g.meter)
                        put("ort", g.ort)
                        put("adresse", g.adresse)
                        put("fertig", g.fertig)
                    },
                )
            }
        }
        schreibeAtomar(entwurfDatei, o.toString(), null)
    }

    fun entwurfLoeschen() = sperre.mit {
        fs.delete(entwurfDatei, mustExist = false)
    }

    /** Löscht alle Daten dieser App im Ordner – auch die Sicherungskopie und aufbewahrte beschädigte Dateien. */
    fun allesLoeschen() = sperre.mit {
        if (fs.exists(ordner)) {
            fs.list(ordner)
                .filter { it.name.startsWith("einsatzdaten") || it.name.startsWith("entwurf") }
                .forEach { fs.delete(it, mustExist = false) }
        }
    }

    private fun textLesen(f: Path): String = fs.read(f) { readUtf8() }

    private fun schreibeAtomar(ziel: Path, inhalt: String, vorher: Path?) =
        dateiAtomarSchreiben(fs, ziel, inhalt.encodeToByteArray(), vorher)
}

/**
 * Schreibt [inhalt] sicher nach [ziel]: erst in eine temporäre Datei (auf den Datenträger
 * gezwungen), dann umbenennen. Die vorige Fassung landet, falls gewünscht, in [vorher].
 */
fun dateiAtomarSchreiben(fs: FileSystem, ziel: Path, inhalt: ByteArray, vorher: Path? = null) {
    val ordner = ziel.parent
    if (ordner != null) fs.createDirectories(ordner)
    val tmp = ordner?.div(ziel.name + ".tmp") ?: (ziel.name + ".tmp").toPath()
    fs.openReadWrite(tmp, mustCreate = false, mustExist = false).use { h ->
        h.resize(0)
        h.sink().buffer().use { it.write(inhalt) }
        h.flush()
    }
    if (vorher != null && fs.exists(ziel)) {
        fs.copy(ziel, vorher)
    }
    fs.atomicMove(tmp, ziel)
}
