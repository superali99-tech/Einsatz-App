package de.firstresponder.einsatzstatistik.update

import de.firstresponder.einsatzstatistik.data.jsonObjekt
import de.firstresponder.einsatzstatistik.data.liste
import de.firstresponder.einsatzstatistik.data.objekte
import de.firstresponder.einsatzstatistik.data.text
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Eine neuere Version der App, veröffentlicht als GitHub-Release. */
data class VerfuegbaresUpdate(
    val version: String,
    val titel: String,
    /** Was ist neu – als einfacher Text aufbereitet. */
    val hinweise: String,
    /** Release-Seite auf GitHub. */
    val seite: String,
    /** Direkter Download der APK-Datei, falls angehängt. */
    val download: String?,
) {
    /** Wohin "Herunterladen" führt: die APK, sonst die Release-Seite. */
    val ziel: String get() = download ?: seite
}

sealed interface Pruefergebnis {
    data class Neu(val update: VerfuegbaresUpdate) : Pruefergebnis
    data object Aktuell : Pruefergebnis
    data class Fehler(val text: String) : Pruefergebnis
}

/**
 * Sucht auf GitHub nach einer neueren Version. Gesendet wird nur die Anfrage nach dem
 * neuesten Release – keine Einsatzdaten.
 */
object Aktualisierung {

    /** Vergleicht Versionsnummern wie "1.10.0" und "v1.9.3"; Zusätze wie "-debug" zählen nicht. */
    fun versionVergleichen(a: String, b: String): Int {
        val x = teile(a)
        val y = teile(b)
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 })
            if (d != 0) return d
        }
        return 0
    }

    fun istNeuer(version: String, aktuell: String): Boolean = versionVergleichen(version, aktuell) > 0

    private fun teile(v: String): List<Int> = v.trim()
        .removePrefix("v").removePrefix("V")
        .takeWhile { it.isDigit() || it == '.' }
        .split('.')
        .filter { it.isNotEmpty() }
        .map { it.toIntOrNull() ?: 0 }

    /**
     * Liest die Antwort von /releases/latest. [dateiEndung]: angehängte Datei für den direkten
     * Download (".apk" auf Android); null = immer die Release-Seite öffnen (iPhone).
     */
    fun ausReleaseJson(text: String, dateiEndung: String? = ".apk"): VerfuegbaresUpdate? = try {
        val o = jsonObjekt(text)
        val tag = o.text("tag_name").trim()
        val seite = o.text("html_url").trim()
        if (tag.isEmpty() || teile(tag).isEmpty() || seite.isEmpty()) {
            null
        } else {
            val apk: String? = if (dateiEndung == null) {
                null
            } else {
                o.liste("assets").objekte()
                    .filter { it.text("name").endsWith(dateiEndung, ignoreCase = true) }
                    .firstNotNullOfOrNull { it.text("browser_download_url").trim().ifEmpty { null } }
            }
            VerfuegbaresUpdate(
                version = tag.removePrefix("v").removePrefix("V"),
                titel = o.text("name").trim().ifEmpty { "Version ${tag.removePrefix("v").removePrefix("V")}" },
                hinweise = hinweiseAufbereiten(o.text("body")),
                seite = seite,
                download = apk,
            )
        }
    } catch (_: Exception) {
        null
    }

    /** Markdown der Release-Notizen als schlichter Text: Überschriften ohne #, Listen mit •. */
    fun hinweiseAufbereiten(markdown: String): String = markdown
        .replace("\r\n", "\n")
        .lines()
        .map { zeile ->
            val z = zeile.trim()
            when {
                z.startsWith("#") -> z.trimStart('#').trim()
                z.startsWith("- ") || z.startsWith("* ") -> "• " + z.drop(2).trim()
                else -> z
            }.replace("**", "").replace("__", "").replace("`", "")
        }
        .joinToString("\n")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()

    fun alsJson(u: VerfuegbaresUpdate): String = buildJsonObject {
        put("version", u.version)
        put("titel", u.titel)
        put("hinweise", u.hinweise)
        put("seite", u.seite)
        put("download", u.download ?: "")
    }.toString()

    fun ausGespeichert(text: String): VerfuegbaresUpdate? = try {
        val o = jsonObjekt(text)
        val version = o.text("version")
        val seite = o.text("seite")
        if (version.isEmpty() || seite.isEmpty()) {
            null
        } else {
            VerfuegbaresUpdate(
                version = version,
                titel = o.text("titel"),
                hinweise = o.text("hinweise"),
                seite = seite,
                download = o.text("download").ifEmpty { null },
            )
        }
    } catch (_: Exception) {
        null
    }

    /**
     * Fragt GitHub nach dem neuesten Release. [laden] holt eine Internetadresse
     * (vom Gerät bereitgestellt) und wirft bei Verbindungsfehlern.
     */
    suspend fun abrufen(
        repo: String,
        aktuelleVersion: String,
        dateiEndung: String? = ".apk",
        laden: suspend (url: String, kopfzeilen: Map<String, String>) -> HttpAntwort,
    ): Pruefergebnis {
        if (repo.isBlank()) return Pruefergebnis.Fehler("Keine Update-Quelle eingestellt")
        val antwort = try {
            laden(
                "https://api.github.com/repos/$repo/releases/latest",
                mapOf(
                    "Accept" to "application/vnd.github+json",
                    "X-GitHub-Api-Version" to "2022-11-28",
                    "User-Agent" to "Einsatz-App/$aktuelleVersion",
                ),
            )
        } catch (ex: CancellationException) {
            throw ex
        } catch (_: Exception) {
            return Pruefergebnis.Fehler("Keine Internetverbindung")
        }
        return when (val code = antwort.status) {
            200 -> {
                val u = ausReleaseJson(antwort.text, dateiEndung)
                    ?: return Pruefergebnis.Fehler("Antwort von GitHub nicht lesbar")
                if (istNeuer(u.version, aktuelleVersion)) Pruefergebnis.Neu(u) else Pruefergebnis.Aktuell
            }
            // Noch keine Version veröffentlicht
            404 -> Pruefergebnis.Aktuell
            403, 429 -> Pruefergebnis.Fehler("GitHub ist gerade ausgelastet – bitte später noch einmal versuchen")
            else -> Pruefergebnis.Fehler("Update-Suche fehlgeschlagen (Code $code)")
        }
    }
}
