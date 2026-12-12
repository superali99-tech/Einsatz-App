package de.firstresponder.einsatzstatistik

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.firstresponder.einsatzstatistik.abgleich.AbgleichAblage
import de.firstresponder.einsatzstatistik.abgleich.AbgleichErgebnis
import de.firstresponder.einsatzstatistik.abgleich.AbgleichStand
import de.firstresponder.einsatzstatistik.abgleich.Abgleicher
import de.firstresponder.einsatzstatistik.abgleich.CloudApi
import de.firstresponder.einsatzstatistik.abgleich.CloudFehler
import de.firstresponder.einsatzstatistik.abgleich.CloudKonto
import de.firstresponder.einsatzstatistik.abgleich.CloudZugang
import de.firstresponder.einsatzstatistik.abgleich.Http
import de.firstresponder.einsatzstatistik.abgleich.KiEintrag
import de.firstresponder.einsatzstatistik.abgleich.KiVerbindung
import de.firstresponder.einsatzstatistik.abgleich.Kopplungscode
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.logik.jetztMillis
import de.firstresponder.einsatzstatistik.plattform.Plattform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone

/**
 * „Cloud & KI“ (ab 1.8.0): Verbindung mit dem eigenen Server, automatischer Abgleich und alles rund
 * um verbundene KI-Assistenten. Gehört zum [AppViewModel]; ohne Verbindung passiert hier nichts.
 *
 * Abgeglichen wird nach jeder Änderung (kurz gewartet), beim Öffnen der App und jede Minute, solange
 * die App zu sehen ist.
 */
class CloudSteuerung(
    private val plattform: Plattform,
    private val scope: CoroutineScope,
    private val daten: () -> AppDaten,
    /** Ändert den Datenbestand wie jede andere Änderung der App (speichern, Sicherung), ohne neuen Abgleich. */
    private val aendern: ((AppDaten) -> AppDaten) -> Unit,
    private val meldung: (String) -> Unit,
    /** Sind die Daten geladen? Vorher darf nie abgeglichen werden. */
    private val bereit: () -> Boolean,
    private val jetzt: () -> Long = { jetztMillis() },
) {
    private val http: Http = { m, u, k, i -> plattform.http(m, u, k, i) }
    private val ablage = AbgleichAblage(plattform.datenOrdner)

    private val abgleicher = Abgleicher(
        ablage = ablage,
        http = http,
        daten = daten,
        uebernehmen = { f ->
            withContext(Dispatchers.Main) {
                // Inzwischen getrennt (z. B. „Alle Daten löschen“): nichts mehr übernehmen.
                if (zugang == null) throw IllegalStateException("Nicht mehr verbunden")
                aendern(f)
            }
        },
        zeitzone = { TimeZone.currentSystemDefault().id },
    )

    /** Verbunden mit diesem Konto; null = kein Cloud-Abgleich. */
    var zugang by mutableStateOf<CloudZugang?>(null)
        private set

    var stand by mutableStateOf(AbgleichStand(verbunden = false))
        private set

    /** Gerade läuft ein Abgleich. */
    var laeuft by mutableStateOf(false)
        private set

    /** „Verbinden“ wurde getippt und läuft noch. */
    var verbindet by mutableStateOf(false)
        private set
    var verbindenFehler by mutableStateOf<String?>(null)
        private set

    /** Konto auf dem Server (u. a. ob die KI Patientendaten sehen darf); null = noch nicht geladen. */
    var konto by mutableStateOf<CloudKonto?>(null)
        private set

    var kiCode by mutableStateOf<Kopplungscode?>(null)
        private set
    var kiVerbindungen by mutableStateOf<List<KiVerbindung>?>(null)
        private set
    var kiProtokoll by mutableStateOf<List<KiEintrag>?>(null)
        private set

    /** Eine Anfrage an den Server läuft (Code, Verbindungen, Einstellung …). */
    var arbeitet by mutableStateOf(false)
        private set

    private var sichtbar = false
    private var warten: Job? = null
    private var schleife: Job? = null
    private var codeWarten: Job? = null
    private var nachholen: Job? = null

    val mcpAdresse: String? get() = zugang?.let { CloudApi.mcpAdresse(it.server) }

    /** Nach dem Laden der Daten: gespeicherte Verbindung lesen und gleich abgleichen. */
    suspend fun laden() {
        zugang = abgleicher.zugang()
        stand = abgleicher.stand()
        if (zugang != null) {
            if (sichtbar) schleifeStarten() else anstossen(0)
        }
        loeschenNachholen()
    }

    /** Nach jeder Änderung auf dem Handy: kurz warten (mehrere Änderungen → ein Abgleich). */
    fun geaendert() = anstossen(WARTEN_MS)

    fun sichtbar() {
        sichtbar = true
        schleifeStarten()
        loeschenNachholen()
    }

    fun verlassen() {
        sichtbar = false
        schleife?.cancel()
        schleife = null
        anstossen(0)
    }

    fun jetztAbgleichen() {
        if (zugang == null) return
        scope.launch {
            val r = ausfuehren()
            if (r != null) meldung(if (r.ok) "Abgeglichen" else r.fehler?.meldung ?: "Abgleich fehlgeschlagen")
        }
    }

    private fun anstossen(nach: Long) {
        if (zugang == null || !bereit()) return
        warten?.cancel()
        warten = scope.launch {
            delay(nach)
            // Der Abgleich selbst läuft unabhängig weiter, auch wenn gleich die nächste Änderung kommt.
            scope.launch { ausfuehren() }
        }
    }

    private fun schleifeStarten() {
        schleife?.cancel()
        schleife = null
        if (zugang == null) return
        schleife = scope.launch {
            while (true) {
                ausfuehren()
                delay(ABSTAND_MS)
            }
        }
    }

    private suspend fun ausfuehren(): AbgleichErgebnis? {
        if (zugang == null || !bereit()) return null
        laeuft = true
        val r = try {
            abgleicher.abgleichen()
        } finally {
            laeuft = false
        }
        stand = abgleicher.stand()
        if (r.fehler?.art == CloudFehler.Art.ZUGANG) {
            // Konto auf dem Server gelöscht oder Zugang ungültig: nicht ständig weiter versuchen.
            schleife?.cancel()
            schleife = null
        }
        return r
    }

    // ------------------------------------------------------------ Verbinden und trennen

    /**
     * Verbinden mit einem Verbindungslink („https://server/#schlüssel“) oder mit Adresse und
     * Einrichtungsschlüssel. Ein Link mit Gerätezugang verbindet mit einem vorhandenen Konto.
     */
    fun verbinden(eingabe: String, schluessel: String = "") {
        if (verbindet) return
        verbindenFehler = null
        val link = CloudApi.verbindungslink(eingabe)
        val server = link?.server ?: CloudApi.serverAdresse(eingabe)
        val key = link?.schluessel ?: schluessel.trim().takeIf { it.isNotEmpty() && link == null }
        val token = link?.token ?: schluessel.trim().takeIf { CloudApi.istToken(it) }
        if (server == null) {
            verbindenFehler = "Bitte den Verbindungslink einfügen (beginnt mit https://)."
            return
        }
        if (key == null && token == null) {
            verbindenFehler = "Im Link fehlt der Schlüssel (der Teil nach #)."
            return
        }
        verbindet = true
        scope.launch {
            try {
                val neu = if (token != null) {
                    CloudApi.anmelden(http, server, token)
                } else {
                    CloudApi.registrieren(http, server, key!!, TimeZone.currentSystemDefault().id)
                }
                abgleicher.verbinden(neu)
                zugang = neu
                konto = null
                kiVerbindungen = null
                kiProtokoll = null
                val r = ausfuehren()
                meldung(
                    when {
                        r == null -> "Mit dem Server verbunden"
                        r.ok -> "Mit dem Server verbunden – alle Daten sind abgeglichen"
                        else -> "Verbunden, aber der Abgleich klappte noch nicht: ${r.fehler?.meldung.orEmpty()}"
                    },
                )
                if (sichtbar) schleifeStarten()
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: CloudFehler) {
                verbindenFehler = when (ex.code) {
                    "falscher_schluessel" -> "Der Schlüssel im Link stimmt nicht."
                    "voll" -> "Auf diesem Server sind keine weiteren Konten möglich."
                    "zu_viele_versuche" -> "Zu viele Versuche – bitte in 15 Minuten noch einmal."
                    "nicht_eingerichtet" -> "Der Server ist noch nicht fertig eingerichtet (Schlüssel fehlt)."
                    else -> ex.meldung
                }
            } catch (ex: Exception) {
                verbindenFehler = "Verbinden fehlgeschlagen: ${ex.message ?: ex::class.simpleName}"
            } finally {
                verbindet = false
            }
        }
    }

    fun verbindenFehlerAusblenden() {
        verbindenFehler = null
    }

    /**
     * Trennt dieses Handy vom Server. [kontoLoeschen]: zusätzlich das Konto mit allen Daten auf dem
     * Server löschen und alle KI-Verbindungen trennen. Die Daten auf dem Handy bleiben.
     */
    fun trennen(kontoLoeschen: Boolean) {
        val z = zugang ?: return
        scope.launch {
            arbeitet = true
            try {
                if (kontoLoeschen) CloudApi(http, z).kontoLoeschen()
                vergessen()
                meldung(if (kontoLoeschen) "Konto und Daten auf dem Server gelöscht" else "Vom Server getrennt")
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: CloudFehler) {
                if (ex.art == CloudFehler.Art.ZUGANG) {
                    // Das Konto gibt es auf dem Server schon nicht mehr.
                    vergessen()
                    meldung("Vom Server getrennt")
                } else {
                    meldung("Löschen auf dem Server fehlgeschlagen: ${ex.meldung}")
                }
            } finally {
                arbeitet = false
            }
        }
    }

    /** „Alle Daten löschen“: sofort nichts mehr abgleichen, dann (wenn möglich) auch auf dem Server löschen. */
    fun allesLoeschen() {
        val z = zugang ?: return
        zugang = null
        warten?.cancel()
        schleife?.cancel()
        scope.launch {
            if (!serverKontoLoeschen(z)) {
                // Ohne Internet: merken und beim nächsten Start bzw. Öffnen der App nachholen.
                ablage.loeschenVormerken(z)
                meldung("Keine Verbindung zum Server – das Konto dort wird gelöscht, sobald das Handy wieder online ist")
            }
            vergessen()
        }
    }

    /** Löscht das Konto auf dem Server. true = gelöscht (oder gab es schon nicht mehr). */
    private suspend fun serverKontoLoeschen(z: CloudZugang): Boolean = try {
        CloudApi(http, z).kontoLoeschen()
        true
    } catch (ex: CancellationException) {
        throw ex
    } catch (ex: CloudFehler) {
        ex.art == CloudFehler.Art.ZUGANG
    } catch (_: Exception) {
        false
    }

    /** Ein vorgemerktes Löschen auf dem Server (siehe [allesLoeschen]) noch einmal versuchen. */
    private fun loeschenNachholen() {
        if (nachholen?.isActive == true) return
        nachholen = scope.launch {
            val z = withContext(Dispatchers.Default) { ablage.vorgemerktesLoeschen() } ?: return@launch
            if (serverKontoLoeschen(z)) ablage.loeschenErledigt()
        }
    }

    private suspend fun vergessen() {
        zugang = null
        warten?.cancel()
        schleife?.cancel()
        schleife = null
        abgleicher.trennen()
        stand = abgleicher.stand()
        konto = null
        kiCodeAusblenden()
        kiVerbindungen = null
        kiProtokoll = null
    }

    /** Link für ein weiteres eigenes Gerät (enthält den Zugang zum Konto!). */
    fun geraetelink(): String? = zugang?.let { CloudApi.geraetelink(it) }

    // ------------------------------------------------------------ KI

    /**
     * Kopplungscode für eine KI anzeigen (gilt 10 Minuten, einmal). Solange er zu sehen ist, schaut
     * die App nach, ob sich damit eine KI verbunden hat, und meldet das sofort.
     */
    fun kiCodeAnfordern() = mitServer("Code konnte nicht geholt werden") { api ->
        val vorher = api.verbindungen()
        kiVerbindungen = vorher
        val code = api.kopplungscode()
        kiCode = code
        codeBeobachten(api, code, vorher.map { it.id }.toSet())
    }

    fun kiCodeAusblenden() {
        kiCode = null
        codeWarten?.cancel()
        codeWarten = null
    }

    private fun codeBeobachten(api: CloudApi, code: Kopplungscode, vorher: Set<String>) {
        codeWarten?.cancel()
        codeWarten = scope.launch {
            while (kiCode == code && jetzt() < code.gueltigBis) {
                delay(CODE_PRUEFEN_MS)
                val liste = try {
                    api.verbindungen()
                } catch (ex: CancellationException) {
                    throw ex
                } catch (_: Exception) {
                    continue
                }
                val dazu = liste.filter { it.id !in vorher }
                if (dazu.isNotEmpty() && kiCode == code) {
                    kiVerbindungen = liste
                    kiCode = null
                    meldung("„${dazu.first().name}“ ist jetzt verbunden")
                    return@launch
                }
            }
            if (kiCode == code) {
                kiCode = null
                meldung("Der Kopplungscode ist abgelaufen – bei Bedarf einen neuen anzeigen")
            }
        }
    }

    /** Konto, verbundene KI-Assistenten und Protokoll neu laden. */
    fun kiLaden() = mitServer("Laden fehlgeschlagen") { api ->
        konto = api.konto()
        kiVerbindungen = api.verbindungen()
        kiProtokoll = api.protokoll()
    }

    fun kiVerbindungTrennen(id: String) = mitServer("Trennen fehlgeschlagen") { api ->
        api.verbindungTrennen(id)
        kiVerbindungen = api.verbindungen()
        meldung("KI-Verbindung getrennt")
    }

    /** Darf die KI Patientendaten (Geschlecht, Altersgruppe), Adresse und Notiz sehen? */
    fun kiSensibelSetzen(an: Boolean) = mitServer("Ändern fehlgeschlagen") { api -> konto = api.kiSensibelSetzen(an) }

    private fun mitServer(fehlerText: String, block: suspend (CloudApi) -> Unit) {
        val z = zugang ?: return
        scope.launch {
            arbeitet = true
            try {
                block(CloudApi(http, z))
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: CloudFehler) {
                meldung("$fehlerText: ${ex.meldung}")
            } catch (ex: Exception) {
                meldung("$fehlerText: ${ex.message ?: ex::class.simpleName}")
            } finally {
                arbeitet = false
            }
        }
    }

    companion object {
        /** So lange nach einer Änderung wird gewartet, bevor abgeglichen wird. */
        const val WARTEN_MS = 2_000L

        /** So oft wird abgeglichen, solange die App zu sehen ist. */
        const val ABSTAND_MS = 60_000L

        /** So oft wird nachgesehen, ob der angezeigte Kopplungscode benutzt wurde. */
        const val CODE_PRUEFEN_MS = 4_000L
    }
}
