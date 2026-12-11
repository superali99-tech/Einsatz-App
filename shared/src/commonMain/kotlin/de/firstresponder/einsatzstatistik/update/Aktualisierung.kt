package de.firstresponder.einsatzstatistik.update

import de.firstresponder.einsatzstatistik.data.jsonObjekt
import de.firstresponder.einsatzstatistik.data.liste
import de.firstresponder.einsatzstatistik.data.objekt
import de.firstresponder.einsatzstatistik.data.objekte
import de.firstresponder.einsatzstatistik.data.text
import de.firstresponder.einsatzstatistik.data.texte
import de.firstresponder.einsatzstatistik.data.zahlLong
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Eine neuere Version der App (aus dem Ordner „updates“ im GitHub-Projekt oder einem GitHub-Release). */
data class VerfuegbaresUpdate(
    val version: String,
    val titel: String,
    /** Was ist neu – als einfacher Text aufbereitet. */
    val hinweise: String,
    /** Seite zum Herunterladen im Browser. */
    val seite: String,
    /** Direkter Download der App-Datei (Android: APK), falls vorhanden. */
    val download: String?,
    /** SHA-256-Prüfsumme der Datei (klein geschrieben); null = unbekannt. */
    val sha256: String? = null,
    /** Größe der Datei in Bytes; null = unbekannt. */
    val groesse: Long? = null,
) {
    /** Wohin "Herunterladen" führt: die Datei, sonst die Download-Seite. */
    val ziel: String get() = download ?: seite
}

sealed interface Pruefergebnis {
    data class Neu(val update: VerfuegbaresUpdate) : Pruefergebnis
    data object Aktuell : Pruefergebnis
    data class Fehler(val text: String) : Pruefergebnis
}

/**
 * Namen der Einstellungen rund um das stille Update. Sie werden auch außerhalb des ViewModels
 * gelesen und geschrieben (Android: Rückmeldung der Installation, Hinweis nach dem Update).
 */
object UpdateSchluessel {
    /** Version, für die eine Installation ohne Nachfrage gestartet wurde. */
    const val STILL = "update_still"

    /** Wann sie gestartet wurde (Millisekunden). */
    const val STILL_ZEIT = "update_still_zeit"

    /** "version|Grund", wenn die Installation ohne Nachfrage nicht geklappt hat. */
    const val STILL_FEHLER = "update_still_fehler"
}

/**
 * Sucht nach einer neueren Version. Gesendet wird nur die Anfrage nach der Datei mit der
 * neuesten Versionsnummer – keine Einsatzdaten.
 *
 * Neue Versionen liegen im GitHub-Projekt im Ordner „updates“: `neueste.json` beschreibt sie,
 * daneben liegen die App-Dateien. Gibt es den Ordner nicht, fragt die App wie früher nach dem
 * neuesten GitHub-Release.
 */
object Aktualisierung {

    /** Datei mit der neuesten Version im GitHub-Projekt (immer vom Standard-Zweig). */
    fun manifestAdresse(repo: String): String = "https://raw.githubusercontent.com/$repo/HEAD/updates/neueste.json"

    /** Der Ordner „updates“ auf GitHub – dort lassen sich die Dateien auch im Browser laden. */
    fun ordnerSeite(repo: String): String = "https://github.com/$repo/tree/HEAD/updates"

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
     * Liest `updates/neueste.json` und gibt den Eintrag für dieses Gerät zurück
     * ([system] "android" → "android", "ios" → "iphone"); null = für dieses Gerät gibt es nichts.
     * [ordner]: Adresse des Ordners, an die Dateinamen gehängt werden. [dateiEndung]: Datei für den
     * direkten Download (".apk"); null = nur die Download-Seite (iPhone).
     * Wirft [IllegalArgumentException], wenn die Datei nicht lesbar ist.
     */
    fun ausManifest(text: String, system: String, ordner: String, seite: String, dateiEndung: String?): VerfuegbaresUpdate? {
        val o = try {
            jsonObjekt(text)
        } catch (ex: Exception) {
            throw IllegalArgumentException("Update-Datei nicht lesbar", ex)
        }
        val eintrag = o.objekt(if (system == "ios") "iphone" else "android") ?: return null
        val version = eintrag.text("version").trim().removePrefix("v").removePrefix("V")
        require(version.isNotEmpty() && teile(version).isNotEmpty()) { "Update-Datei ohne gültige Version" }
        val datei = eintrag.text("datei").trim()
        val adresse = when {
            dateiEndung == null || datei.isEmpty() -> null
            !datei.endsWith(dateiEndung, ignoreCase = true) -> null
            datei.startsWith("https://") -> datei
            else -> ordner.trimEnd('/') + "/" + datei
        }
        val neuerungen = when (val n = eintrag["neuerungen"]) {
            is JsonArray -> n.texte().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n") { "• $it" }
            else -> hinweiseAufbereiten(eintrag.text("neuerungen"))
        }
        val pruefsumme = eintrag.text("sha256").trim().lowercase()
        return VerfuegbaresUpdate(
            version = version,
            titel = eintrag.text("titel").trim().ifEmpty { "Version $version" },
            hinweise = neuerungen,
            seite = o.text("seite").trim().ifEmpty { seite },
            download = adresse,
            sha256 = pruefsumme.takeIf { adresse != null && it.matches(Regex("[0-9a-f]{64}")) },
            groesse = eintrag.zahlLong("groesse", -1L).takeIf { adresse != null && it > 0 },
        )
    }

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
        put("sha256", u.sha256 ?: "")
        put("groesse", u.groesse ?: 0L)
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
                sha256 = o.text("sha256").ifEmpty { null },
                groesse = o.zahlLong("groesse", 0L).takeIf { it > 0 },
            )
        }
    } catch (_: Exception) {
        null
    }

    /**
     * Fragt nach der neuesten Version: zuerst `updates/neueste.json` im GitHub-Projekt, gibt es die
     * nicht, das neueste GitHub-Release. [laden] holt eine Internetadresse (vom Gerät
     * bereitgestellt) und wirft bei Verbindungsfehlern.
     */
    suspend fun abrufen(
        repo: String,
        aktuelleVersion: String,
        system: String = "android",
        dateiEndung: String? = ".apk",
        laden: suspend (url: String, kopfzeilen: Map<String, String>) -> HttpAntwort,
    ): Pruefergebnis {
        if (repo.isBlank()) return Pruefergebnis.Fehler("Keine Update-Quelle eingestellt")
        val adresse = manifestAdresse(repo)
        val antwort = holen(laden, adresse, mapOf("User-Agent" to "Einsatz-App/$aktuelleVersion"))
            ?: return Pruefergebnis.Fehler("Keine Internetverbindung")
        return when (val code = antwort.status) {
            200 -> {
                val u = try {
                    ausManifest(antwort.text, system, adresse.substringBeforeLast('/'), ordnerSeite(repo), dateiEndung)
                } catch (_: IllegalArgumentException) {
                    return Pruefergebnis.Fehler("Update-Informationen nicht lesbar")
                }
                if (u != null && istNeuer(u.version, aktuelleVersion)) Pruefergebnis.Neu(u) else Pruefergebnis.Aktuell
            }
            // Noch kein Ordner „updates“: wie früher nach dem neuesten GitHub-Release fragen.
            404 -> ausRelease(repo, aktuelleVersion, dateiEndung, laden)
            403, 429 -> Pruefergebnis.Fehler(AUSGELASTET)
            else -> Pruefergebnis.Fehler("Update-Suche fehlgeschlagen (Code $code)")
        }
    }

    private suspend fun ausRelease(
        repo: String,
        aktuelleVersion: String,
        dateiEndung: String?,
        laden: suspend (url: String, kopfzeilen: Map<String, String>) -> HttpAntwort,
    ): Pruefergebnis {
        val antwort = holen(
            laden,
            "https://api.github.com/repos/$repo/releases/latest",
            mapOf(
                "Accept" to "application/vnd.github+json",
                "X-GitHub-Api-Version" to "2022-11-28",
                "User-Agent" to "Einsatz-App/$aktuelleVersion",
            ),
        ) ?: return Pruefergebnis.Fehler("Keine Internetverbindung")
        return when (val code = antwort.status) {
            200 -> {
                val u = ausReleaseJson(antwort.text, dateiEndung)
                    ?: return Pruefergebnis.Fehler("Antwort von GitHub nicht lesbar")
                if (istNeuer(u.version, aktuelleVersion)) Pruefergebnis.Neu(u) else Pruefergebnis.Aktuell
            }
            // Noch keine Version veröffentlicht
            404 -> Pruefergebnis.Aktuell
            403, 429 -> Pruefergebnis.Fehler(AUSGELASTET)
            else -> Pruefergebnis.Fehler("Update-Suche fehlgeschlagen (Code $code)")
        }
    }

    /** null = keine Verbindung. */
    private suspend fun holen(
        laden: suspend (url: String, kopfzeilen: Map<String, String>) -> HttpAntwort,
        url: String,
        kopfzeilen: Map<String, String>,
    ): HttpAntwort? = try {
        laden(url, kopfzeilen)
    } catch (ex: CancellationException) {
        throw ex
    } catch (_: Exception) {
        null
    }

    private const val AUSGELASTET = "GitHub ist gerade ausgelastet – bitte später noch einmal versuchen"
}
