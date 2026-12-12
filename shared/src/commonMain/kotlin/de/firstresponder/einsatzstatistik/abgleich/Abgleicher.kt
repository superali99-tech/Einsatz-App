package de.firstresponder.einsatzstatistik.abgleich

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.liste
import de.firstresponder.einsatzstatistik.data.objekte
import de.firstresponder.einsatzstatistik.data.text
import de.firstresponder.einsatzstatistik.data.wahr
import de.firstresponder.einsatzstatistik.data.zahlLong
import de.firstresponder.einsatzstatistik.logik.jetztMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** Eine eigene Änderung, die zum Server geht. [daten] null = endgültig gelöscht. */
class Aenderung(
    val schluessel: String,
    val daten: JsonObject?,
    val geaendert: Long,
    val geloescht: Long,
    val basis: Long,
    val pruefsumme: String,
)

/** Wie der letzte Abgleich ausgegangen ist. */
data class AbgleichErgebnis(
    val ok: Boolean,
    /** Vom Server übernommene Datensätze (z. B. Änderungen der KI). */
    val geholt: Int = 0,
    /** Zum Server geschickte Änderungen. */
    val geschickt: Int = 0,
    val fehler: CloudFehler? = null,
)

/** Kurzer Stand für die Anzeige. */
data class AbgleichStand(
    val verbunden: Boolean,
    val server: String = "",
    val zuletzt: Long = 0L,
    val fehler: String? = null,
    /** Änderungen auf dem Handy, die noch nicht auf dem Server sind. */
    val ausstehend: Int = 0,
    /** Einträge, die der Server dauerhaft abgelehnt hat. */
    val abgelehnt: Int = 0,
)

/**
 * Gleicht den Datenbestand der App mit dem eigenen Server ab (siehe server/README.md).
 *
 * Ablauf: Erst alles holen, was auf dem Server neu ist, und übernehmen; dann die eigenen Änderungen
 * schicken. Eigene Änderungen erkennt der Abgleicher am Vergleich mit dem Stand, den er zuletzt vom
 * Server kannte ([Basis]) – die App muss dafür nichts mitschreiben. Haben beide Seiten denselben
 * Datensatz geändert, gewinnt bei Einsätzen, Diensten und Vorlagen die neuere Änderung; Listen,
 * Besatzung und Stichwörter werden zusammengeführt.
 *
 * [daten] liefert den aktuellen Datenbestand, [uebernehmen] ändert ihn (auf dem Hauptthread, wie
 * jede andere Änderung der App) und speichert ihn.
 */
class Abgleicher(
    private val ablage: AbgleichAblage,
    private val http: Http,
    private val daten: () -> AppDaten,
    private val uebernehmen: suspend (aenderung: (AppDaten) -> AppDaten) -> Unit,
    private val zeitzone: () -> String,
    private val jetzt: () -> Long = { jetztMillis() },
) {
    private val sperre = Mutex()
    private var z: AbgleichZustand? = null

    /** Der Server kannte unseren Stand nicht: Basis verworfen, alles wird neu zusammengeführt. */
    private var neuBegonnen = false

    private suspend fun zustand(): AbgleichZustand = z ?: withContext(Dispatchers.Default) { ablage.laden() }.also { z = it }

    suspend fun zugang(): CloudZugang? = sperre.withLock { zustand().zugang }

    suspend fun stand(): AbgleichStand = sperre.withLock { standVon(zustand()) }

    private fun standVon(z: AbgleichZustand): AbgleichStand {
        val zugang = z.zugang ?: return AbgleichStand(verbunden = false)
        return AbgleichStand(true, zugang.server, z.zuletzt, z.fehler, z.ausstehend.size, z.abgelehnt.size)
    }

    /** Neuer Zugang (Konto angelegt oder Gerät hinzugefügt): Beim nächsten Abgleich wird alles zusammengeführt. */
    suspend fun verbinden(zugang: CloudZugang) = sperre.withLock {
        val z = zustand()
        z.zuruecksetzen()
        z.zugang = zugang
        ablage.speichern(z.alsJson())
    }

    /** Vergisst den Server auf diesem Gerät (die Daten auf dem Handy bleiben). */
    suspend fun trennen() = sperre.withLock {
        val z = zustand()
        z.zuruecksetzen()
        z.zugang = null
        ablage.loeschen()
    }

    /** Ein vollständiger Abgleich. Wirft nicht – Fehler stehen im Ergebnis und im [stand]. */
    suspend fun abgleichen(): AbgleichErgebnis = sperre.withLock {
        val z = zustand()
        val zugang = z.zugang ?: return@withLock AbgleichErgebnis(false)
        val api = CloudApi(http, zugang)
        var geholt = 0
        var geschickt = 0
        val vorher = z.alsJson()
        try {
            // Zuerst eigene Änderungen erkennen und ihren Zeitpunkt merken – auch ohne Internet.
            val anfangsDaten = daten()
            val anfangsListe = withContext(Dispatchers.Default) { aenderungen(z, anfangsDaten) }
            neuBegonnen = false
            geholt += holen(api, z)
            // Eigene Änderungen schicken. Mehrere Runden, falls Listen zusammengeführt werden mussten
            // oder während des Abgleichs etwas geändert wurde.
            for (runde in 1..RUNDEN) {
                val d = daten()
                val liste = if (runde == 1 && geholt == 0 && d === anfangsDaten && !neuBegonnen) {
                    anfangsListe
                } else {
                    withContext(Dispatchers.Default) { aenderungen(z, d) }
                }
                if (liste.isEmpty()) break
                for (portion in liste.chunked(PORTION)) {
                    val antwort = api.abgleich(anfrage(z, portion))
                    geschickt += verarbeiten(z, antwort, portion)
                    geholt += antwortUebernehmen(z, antwort)
                    if (antwort.wahr("mehr", false)) geholt += holen(api, z)
                }
            }
            z.zuletzt = jetzt()
            z.fehler = null
            AbgleichErgebnis(true, geholt, geschickt)
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: CloudFehler) {
            z.fehler = ex.meldung
            AbgleichErgebnis(false, geholt, geschickt, ex)
        } catch (ex: Exception) {
            val f = CloudFehler(CloudFehler.Art.SERVER, "Abgleich fehlgeschlagen: ${ex.message ?: ex::class.simpleName}")
            z.fehler = f.meldung
            AbgleichErgebnis(false, geholt, geschickt, f)
        } finally {
            val nachher = z.alsJson()
            if (nachher != vorher) ablage.speichern(nachher)
        }
    }

    /** Holt alles, was neuer ist als der bekannte Stand (in Seiten). */
    private suspend fun holen(api: CloudApi, z: AbgleichZustand): Int {
        var anzahl = 0
        for (seite in 1..MAX_SEITEN) {
            val bekannt = z.stand
            val antwort = api.abgleich(anfrage(z, emptyList()))
            if (antwort.wahr("vollstaendig", false) && bekannt > 0) {
                // Der Server kennt unseren Stand nicht (neu aufgesetzt?): alles neu zusammenführen.
                z.zuruecksetzen()
                neuBegonnen = true
            }
            anzahl += antwortUebernehmen(z, antwort)
            if (!antwort.wahr("mehr", false)) break
        }
        return anzahl
    }

    private fun anfrage(z: AbgleichZustand, aenderungen: List<Aenderung>): JsonObject = buildJsonObject {
        put("stand", z.stand)
        put("zeitzone", zeitzone())
        putJsonArray("aenderungen") {
            for (a in aenderungen) {
                addJsonObject {
                    put("schluessel", a.schluessel)
                    put("daten", a.daten ?: JsonNull)
                    put("geaendert", a.geaendert)
                    put("geloescht", a.geloescht)
                    put("basis", a.basis)
                    if (Datensaetze.zusammenfuehrbar(a.schluessel)) put("streng", true)
                }
            }
        }
    }

    /**
     * Was hier anders ist als beim letzten Abgleich. Merkt sich für jede Änderung, seit wann es sie
     * gibt (zählt, wenn beide Seiten denselben Einsatz geändert haben).
     */
    internal fun aenderungen(z: AbgleichZustand, d: AppDaten): List<Aenderung> {
        val lokal = Datensaetze.alle(d)
        val zeit = jetzt()
        val liste = ArrayList<Aenderung>()
        fun stempel(k: String, pruef: String): Stempel {
            val s = z.ausstehend[k]
            if (s != null && s.pruefsumme == pruef) return s
            return Stempel(zeit, pruef).also { z.ausstehend[k] = it }
        }
        for ((k, s) in lokal) {
            val b = z.basis[k]
            val pruef = s.pruefsumme
            if (b != null && b.pruefsumme == pruef) {
                z.ausstehend.remove(k)
                continue
            }
            val st = stempel(k, pruef)
            if (z.abgelehnt[k]?.pruefsumme == pruef) continue
            val wann = aenderungsZeit(k, s, b, st)
            liste += Aenderung(k, s.daten, wann, s.geloescht, b?.version ?: 0L, pruef)
        }
        for ((k, b) in z.basis) {
            if (k in lokal || b.pruefsumme == ABWESEND || !Datensaetze.loeschbar(k)) continue
            val st = stempel(k, ABWESEND)
            if (z.abgelehnt[k]?.pruefsumme == ABWESEND) continue
            liste += Aenderung(k, null, st.zeit, if (b.geloescht > 0) b.geloescht else st.zeit, b.version, ABWESEND)
        }
        // Was es weder hier noch als Änderung gibt, braucht keinen Stempel mehr.
        z.ausstehend.keys.retainAll { k -> k in lokal || (z.basis[k]?.pruefsumme ?: ABWESEND) != ABWESEND }
        return liste
    }

    /**
     * Seit wann gilt die Änderung? Kennt der Server den Datensatz noch nicht von diesem Gerät (erster
     * Abgleich), zählt der eigene Änderungszeitpunkt des Einsatzes bzw. Dienstes – sonst der Moment,
     * in dem die App die Änderung bemerkt hat.
     */
    private fun aenderungsZeit(k: String, s: Satz?, b: Basis?, st: Stempel): Long =
        if (b == null && s != null) Datensaetze.eigeneZeit(k, s) ?: st.zeit else st.zeit

    /** Angenommene und abgelehnte eigene Änderungen. Liefert die Zahl der angenommenen. */
    private fun verarbeiten(z: AbgleichZustand, antwort: JsonObject, gesendet: List<Aenderung>): Int {
        val nach = gesendet.associateBy { it.schluessel }
        var anzahl = 0
        for (a in antwort.liste("angenommen").objekte()) {
            val g = nach[a.text("schluessel")] ?: continue
            val inhalt = if (Datensaetze.zusammenfuehrbar(g.schluessel)) g.daten else null
            z.basis[g.schluessel] = Basis(a.zahlLong("version", 0L), g.pruefsumme, g.geloescht, inhalt)
            z.abgelehnt.remove(g.schluessel)
            if (z.ausstehend[g.schluessel]?.pruefsumme == g.pruefsumme) z.ausstehend.remove(g.schluessel)
            anzahl++
        }
        for (a in antwort.liste("abgelehnt").objekte()) {
            val g = nach[a.text("schluessel")] ?: continue
            val grund = a.text("grund")
            // „neuer_auf_server“: Der Stand des Servers kommt mit und wird gleich übernommen.
            if (grund != "neuer_auf_server") z.abgelehnt[g.schluessel] = Abgelehnt(g.pruefsumme, grund)
        }
        return anzahl
    }

    /** Übernimmt die Datensätze einer Antwort und merkt sich den neuen Stand. */
    private suspend fun antwortUebernehmen(z: AbgleichZustand, antwort: JsonObject): Int {
        val saetze = antwort.liste("datensaetze").objekte()
        if (saetze.isNotEmpty()) {
            // Auf dem Hauptthread mit dem aktuellen Datenbestand – auch Änderungen, die während der
            // Anfrage gemacht wurden, gehen so nicht verloren.
            uebernehmen { d -> einarbeiten(z, d, saetze) }
        }
        z.stand = antwort.zahlLong("stand", z.stand)
        return saetze.size
    }

    /** Arbeitet Datensätze vom Server ein (Konflikte: siehe Klassenbeschreibung). */
    internal fun einarbeiten(z: AbgleichZustand, d: AppDaten, saetze: List<JsonObject>): AppDaten {
        val lokal = Datensaetze.auswahl(d, saetze.map { it.text("schluessel") })
        val neu = LinkedHashMap<String, Satz?>()
        val zeit = jetzt()
        for (o in saetze) {
            val k = o.text("schluessel")
            if (k.isEmpty()) continue
            val geloescht = o.zahlLong("geloescht", 0L)
            val serverZeit = o.zahlLong("geaendert", 0L)
            val r = Datensaetze.ausServer(k, o["daten"] as? JsonObject, geloescht)
            val rPruef = r?.pruefsumme ?: ABWESEND
            val basisNeu = Basis(
                version = o.zahlLong("version", 0L),
                pruefsumme = rPruef,
                geloescht = geloescht,
                inhalt = if (Datensaetze.zusammenfuehrbar(k)) r?.daten else null,
            )
            val l = neu[k] ?: lokal[k]
            val lPruef = l?.pruefsumme ?: ABWESEND
            val b = z.basis[k]
            z.abgelehnt.remove(k)
            if (lPruef == rPruef) {
                z.basis[k] = basisNeu
                z.ausstehend.remove(k)
                continue
            }
            val hierGeaendert = if (b == null) l != null else lPruef != b.pruefsumme
            if (!hierGeaendert) {
                neu[k] = r
                z.basis[k] = basisNeu
                z.ausstehend.remove(k)
                continue
            }
            // Beide Seiten haben geändert.
            if (Datensaetze.zusammenfuehrbar(k) && l != null && r != null) {
                val m = Satz(Zusammenfuehren.satz(k, b?.inhalt, l.daten, r.daten))
                neu[k] = m
                z.basis[k] = basisNeu
                if (m.pruefsumme == rPruef) z.ausstehend.remove(k) else z.ausstehend[k] = Stempel(zeit, m.pruefsumme)
                continue
            }
            val st = z.ausstehend[k]?.takeIf { it.pruefsumme == lPruef } ?: Stempel(zeit, lPruef)
            val hierZeit = aenderungsZeit(k, l, b, st)
            if (serverZeit >= hierZeit) {
                neu[k] = r
                z.ausstehend.remove(k)
            } else {
                // Die Änderung hier ist neuer: bleibt und geht mit der Version des Servers als Basis hin.
                z.ausstehend[k] = st
            }
            z.basis[k] = basisNeu
        }
        return Datensaetze.uebernehmen(d, neu)
    }

    companion object {
        /** Höchstens so viele Änderungen je Anfrage. */
        const val PORTION = 400
        private const val RUNDEN = 4
        private const val MAX_SEITEN = 200
    }
}
