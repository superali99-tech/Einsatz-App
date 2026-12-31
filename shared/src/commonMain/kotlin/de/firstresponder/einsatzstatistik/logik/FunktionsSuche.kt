package de.firstresponder.einsatzstatistik.logik

/** Was die Funktionssuche unter „Mehr“ finden kann. */
interface Suchbar {
    val titel: String

    /** Andere Wörter, unter denen man die Funktion sucht (durch Leerzeichen getrennt). */
    val worte: String
    val text: String
}

/** Klein, ohne Umlaute und Zeichen: „Große Knöpfe“ → grosse, knoepfe. */
private fun suchWoerter(text: String): List<String> = text.lowercase()
    .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
    .split(Regex("[^\\p{L}\\p{N}]+"))
    .filter { it.isNotEmpty() }

/** Zählen nicht mit, wenn noch ein anderes Wort dabei ist („wie mache ich ein backup“). */
private val FUELLWOERTER = setOf(
    "wie", "wo", "was", "kann", "ich", "man", "ist", "der", "die", "das", "den", "dem", "ein", "eine", "einen", "mein",
    "meine", "meinen", "und", "oder", "in", "im", "am", "auf", "mit", "von", "zu", "zum", "fuer", "bei", "mache",
    "machen", "finde", "finden", "app", "bitte",
)

/** Höchstens ein Tippfehler: Buchstabe falsch, zu viel, zu wenig oder zwei Nachbarn vertauscht. */
internal fun fastGleich(a: String, b: String): Boolean {
    if (a == b) return true
    val (k, l) = if (a.length <= b.length) a to b else b to a
    if (l.length - k.length > 1) return false
    val i = k.indices.firstOrNull { k[it] != l[it] } ?: k.length
    if (k.length < l.length) return k.substring(i) == l.substring(i + 1)
    if (k.substring(i + 1) == l.substring(i + 1)) return true
    return i + 1 < k.length && k[i] == l[i + 1] && k[i + 1] == l[i] && k.substring(i + 2) == l.substring(i + 2)
}

private class Eintrag<T : Suchbar>(val wert: T) {
    val titel = suchWoerter(wert.titel)
    val worte = suchWoerter(wert.worte)
    val text = suchWoerter(wert.text)

    /** Wie gut passt [w]? 0 = gar nicht. */
    fun punkte(w: String): Int = when {
        titel.firstOrNull()?.startsWith(w) == true -> 110
        titel.any { it.startsWith(w) } -> 100
        worte.any { it == w } -> 80
        worte.any { it.startsWith(w) } -> 60
        // Zusammengesetzte Wörter: „sicherung“ steckt in „Datensicherung“.
        w.length >= 3 && titel.any { w in it } -> 50
        w.length >= 3 && worte.any { w in it } -> 40
        w.length >= 3 && text.any { it.startsWith(w) } -> 20
        // Vertippt: „bakcup“ – auch wenn das Wort noch nicht fertig geschrieben ist.
        w.length >= 4 && (titel + worte).any { vertippt(w, it) } -> 10
        else -> 0
    }

    private fun vertippt(w: String, wort: String): Boolean =
        fastGleich(w, wort) || (w.length >= 5 && wort.length > w.length && fastGleich(w, wort.take(w.length)))
}

/**
 * Sucht in [liste]: Jedes eingegebene Wort muss passen – im Titel, in den Suchwörtern oder in der
 * Beschreibung. Groß/klein und Umlaute sind egal, ein Tippfehler je Wort ist erlaubt. Beste Treffer zuerst.
 */
fun <T : Suchbar> funktionenSuchen(liste: List<T>, eingabe: String): List<T> {
    val alle = suchWoerter(eingabe)
    if (alle.isEmpty()) return emptyList()
    val woerter = alle.filter { it !in FUELLWOERTER }.ifEmpty { alle }
    return liste.mapNotNull { wert ->
        val e = Eintrag(wert)
        var summe = 0
        for (w in woerter) {
            val p = e.punkte(w)
            if (p == 0) return@mapNotNull null
            summe += p
        }
        wert to summe
    }.sortedByDescending { it.second }.map { it.first }
}
