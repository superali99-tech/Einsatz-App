package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Verbrauch
import de.firstresponder.einsatzstatistik.data.gleichWie

/** Vorschläge, solange noch kein eigenes Material eingetragen ist. */
val MATERIAL_VORGABEN = listOf(
    "Handschuhe (Paar)", "Kompressen", "Verbandpäckchen", "Mullbinde", "Pflaster", "Dreiecktuch",
    "Rettungsdecke", "Kühlkompresse", "Sauerstoffmaske", "AED-Pads", "EKG-Elektroden", "Blutzucker-Teststreifen",
    "Absaugkatheter", "FFP2-Maske", "Desinfektionstücher", "Spuckbeutel",
)

/** Ein Artikel zum Auffüllen: Summe aller Einsätze, bei denen er noch nicht ersetzt ist. */
data class Auffuellen(val name: String, val menge: Int, val einsaetze: List<Einsatz>)

private fun schluessel(name: String) = name.trim().lowercase()

/** Alles, was noch fehlt – das zuletzt Verbrauchte zuerst. */
fun auffuellListe(einsaetze: List<Einsatz>): List<Auffuellen> {
    class Posten(val name: String) {
        var menge = 0
        val einsaetze = ArrayList<Einsatz>()
    }
    val posten = LinkedHashMap<String, Posten>()
    for (e in einsaetze.filter { x -> x.material.any { !it.aufgefuellt } }.nachZeit(absteigend = true)) {
        for (v in e.material) {
            if (v.aufgefuellt) continue
            val p = posten.getOrPut(schluessel(v.name)) { Posten(v.name.trim()) }
            p.menge += v.menge
            if (p.einsaetze.lastOrNull() !== e) p.einsaetze += e
        }
    }
    return posten.values.map { Auffuellen(it.name, it.menge, it.einsaetze) }
}

/**
 * Markiert [name] (null = alles) in allen Einsätzen als aufgefüllt. Nur geänderte Einsätze bekommen
 * einen neuen Änderungszeitpunkt.
 */
fun AppDaten.aufgefuellt(name: String?, jetzt: Long): AppDaten = copy(
    einsaetze = einsaetze.map { e ->
        val m = e.material.aufgefuellt(name)
        if (m == e.material) e else e.copy(material = m, geaendert = jetzt)
    },
)

fun List<Verbrauch>.aufgefuellt(name: String?): List<Verbrauch> =
    map { if (name == null || schluessel(it.name) == schluessel(name)) it.copy(aufgefuellt = true) else it }

/** Fügt [name] zum Material hinzu – ist der Artikel schon offen eingetragen, steigt die Menge. */
fun List<Verbrauch>.plusMaterial(name: String, menge: Int = 1): List<Verbrauch> {
    val n = name.trim().take(Verbrauch.MAX_NAME)
    if (n.isEmpty()) return this
    val i = indexOfFirst { !it.aufgefuellt && it.name.gleichWie(n) }
    return if (i < 0) {
        this + Verbrauch(n, menge.coerceIn(1, Verbrauch.HOECHSTENS))
    } else {
        mapIndexed { j, v -> if (j == i) v.copy(menge = (v.menge + menge).coerceIn(1, Verbrauch.HOECHSTENS)) else v }
    }
}

/** Vorschläge zum Antippen: das meistbenutzte eigene Material, dann die Vorgaben – ohne schon Eingetragenes. */
fun materialVorschlaege(einsaetze: List<Einsatz>, schonDa: List<Verbrauch>, n: Int = 10): List<String> {
    val eigene = haeufigste(einsaetze, n = n) { e -> e.material.map { it.name } }
    return (eigene + MATERIAL_VORGABEN)
        .distinctBy(::schluessel)
        .filter { v -> schonDa.none { it.name.gleichWie(v) } }
        .take(n)
}

/** Verbrauch insgesamt in einem Jahr, das meiste zuerst. */
fun materialImJahr(einsaetze: List<Einsatz>, jahr: Int): List<Pair<String, Int>> {
    val summe = LinkedHashMap<String, Pair<String, Int>>()
    for (e in einsaetze) {
        if (e.jahr() != jahr) continue
        for (v in e.material) {
            val alt = summe[schluessel(v.name)]
            summe[schluessel(v.name)] = (alt?.first ?: v.name.trim()) to (alt?.second ?: 0) + v.menge
        }
    }
    return summe.values.sortedByDescending { it.second }
}

/** Liste zum Verschicken, z. B. an die Materialwartung. */
fun auffuellText(liste: List<Auffuellen>): String =
    "Bitte auffüllen:\n" + liste.joinToString("\n") { "• ${it.menge} × ${it.name}" }
