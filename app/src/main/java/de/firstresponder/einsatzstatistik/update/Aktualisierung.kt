package de.firstresponder.einsatzstatistik.update

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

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

    /** Liest die Antwort von /releases/latest. */
    fun ausReleaseJson(text: String): VerfuegbaresUpdate? = try {
        val o = JSONObject(text)
        val tag = o.text("tag_name").trim()
        val seite = o.text("html_url").trim()
        if (tag.isEmpty() || teile(tag).isEmpty() || seite.isEmpty()) {
            null
        } else {
            val assets = o.optJSONArray("assets")
            var apk: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    if (a.text("name").endsWith(".apk", ignoreCase = true)) {
                        apk = a.text("browser_download_url").trim().ifEmpty { null }
                        if (apk != null) break
                    }
                }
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

    fun alsJson(u: VerfuegbaresUpdate): String = JSONObject()
        .put("version", u.version)
        .put("titel", u.titel)
        .put("hinweise", u.hinweise)
        .put("seite", u.seite)
        .put("download", u.download ?: "")
        .toString()

    fun ausGespeichert(text: String): VerfuegbaresUpdate? = try {
        val o = JSONObject(text)
        VerfuegbaresUpdate(
            version = o.getString("version"),
            titel = o.text("titel"),
            hinweise = o.text("hinweise"),
            seite = o.getString("seite"),
            download = o.text("download").ifEmpty { null },
        )
    } catch (_: Exception) {
        null
    }

    /** Text eines Felds; fehlend oder null ergibt "" (Android liefert sonst den Text "null"). */
    private fun JSONObject.text(name: String): String = if (isNull(name)) "" else optString(name, "")

    /** Fragt GitHub nach dem neuesten Release (blockiert – im Hintergrund aufrufen). */
    fun abrufen(repo: String, aktuelleVersion: String): Pruefergebnis {
        if (repo.isBlank()) return Pruefergebnis.Fehler("Keine Update-Quelle eingestellt")
        val verbindung = try {
            URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection
        } catch (_: IOException) {
            return Pruefergebnis.Fehler("Keine Internetverbindung")
        }
        return try {
            verbindung.connectTimeout = 10_000
            verbindung.readTimeout = 10_000
            verbindung.setRequestProperty("Accept", "application/vnd.github+json")
            verbindung.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            verbindung.setRequestProperty("User-Agent", "Einsatz-App/$aktuelleVersion")
            when (val code = verbindung.responseCode) {
                200 -> {
                    val text = verbindung.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val u = ausReleaseJson(text) ?: return Pruefergebnis.Fehler("Antwort von GitHub nicht lesbar")
                    if (istNeuer(u.version, aktuelleVersion)) Pruefergebnis.Neu(u) else Pruefergebnis.Aktuell
                }
                // Noch keine Version veröffentlicht
                404 -> Pruefergebnis.Aktuell
                403, 429 -> Pruefergebnis.Fehler("GitHub ist gerade ausgelastet – bitte später noch einmal versuchen")
                else -> Pruefergebnis.Fehler("Update-Suche fehlgeschlagen (Code $code)")
            }
        } catch (_: IOException) {
            Pruefergebnis.Fehler("Keine Internetverbindung")
        } finally {
            verbindung.disconnect()
        }
    }
}
