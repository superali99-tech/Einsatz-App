package de.firstresponder.einsatzstatistik.ui

import de.firstresponder.einsatzstatistik.logik.sprachBeispiel
import de.firstresponder.einsatzstatistik.ExtraSeite
import androidx.compose.animation.AnimatedContent
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste
import de.firstresponder.einsatzstatistik.RechtsSeite
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.ImportVorschau
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.logik.EinsatzFilter
import de.firstresponder.einsatzstatistik.logik.alsIso
import de.firstresponder.einsatzstatistik.logik.heute
import de.firstresponder.einsatzstatistik.logik.monatsFilter
import de.firstresponder.einsatzstatistik.logik.plusTage
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.plattform.rememberTeilen
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.launch
import de.firstresponder.einsatzstatistik.logik.zeitpunktDeutsch

enum class Bereich(val titel: String, val icon: ImageVector, val iconAktiv: ImageVector) {
    START("Start", Icons.Outlined.Home, Icons.Filled.Home),
    EINSAETZE("Einsätze", Icons.AutoMirrored.Outlined.ListAlt, Icons.AutoMirrored.Filled.ListAlt),
    STATISTIK("Statistik", Icons.Outlined.BarChart, Icons.Filled.BarChart),
    STAMMDATEN("Stammdaten", Icons.Outlined.Tune, Icons.Filled.Tune),
    MEHR("Mehr", Icons.Outlined.MoreHoriz, Icons.Filled.MoreHoriz),
}

@Composable
fun EinsatzApp(vm: AppViewModel) {
    val daten by vm.daten.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var bereich by rememberSaveable { mutableStateOf(Bereich.START) }

    LaunchedEffect(vm) {
        launch {
            vm.meldungen.collect { text ->
                snackbar.currentSnackbarData?.dismiss()
                launch { snackbar.showSnackbar(text, withDismissAction = true) }
            }
        }
        // Meldungen mit Knopf („Einsatz gelöscht · Rückgängig“) bleiben etwas länger stehen.
        launch {
            vm.aktionsMeldungen.collect { m ->
                snackbar.currentSnackbarData?.dismiss()
                launch {
                    val ergebnis = snackbar.showSnackbar(m.text, actionLabel = m.knopf, withDismissAction = true, duration = SnackbarDuration.Long)
                    if (ergebnis == SnackbarResult.ActionPerformed) m.aktion()
                }
            }
        }
    }

    val phase = when {
        !vm.geladen -> Phase.LADEN
        !vm.angemeldet -> Phase.ANMELDEN
        vm.listeWaehlen -> Phase.LISTE
        else -> Phase.APP
    }
    // Nach dem Abmelden oder Löschen beginnt man wieder auf der Startseite.
    LaunchedEffect(phase) { if (phase == Phase.ANMELDEN) bereich = Bereich.START }

    val rechtsSeite = vm.rechtsSeite
    val letzteRechtsSeite = remember { arrayOfNulls<RechtsSeite>(1) }
    if (rechtsSeite != null) letzteRechtsSeite[0] = rechtsSeite
    // App-Sperre: deckt alles ab (nicht beim Ladebildschirm).
    val gesperrt = vm.gesperrt && phase != Phase.LADEN

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = phase,
            // Ladebildschirm, Anmeldung und App: ruhig überblenden, ohne Zoomen oder Federn.
            transitionSpec = { seitenWechsel() },
            label = "Phase",
            modifier = if (rechtsSeite != null || gesperrt) Modifier.clearAndSetSemantics { } else Modifier,
        ) { p ->
            when (p) {
                Phase.LADEN -> LadeBildschirm()
                Phase.ANMELDEN -> AnmeldeBereich(vm, snackbar)
                Phase.LISTE -> ListeWaehlenScreen(vm, snackbar)
                Phase.APP -> HauptBereich(vm, daten, snackbar, bereich, onBereich = { bereich = it })
            }
        }

        // Datenschutz, Nutzungsbedingungen und Lizenzen: eigene Seite über allem, ruhig eingeblendet.
        AnimatedVisibility(
            visible = rechtsSeite != null,
            enter = seiteRein(),
            exit = seiteRaus(),
        ) {
            letzteRechtsSeite[0]?.let { s ->
                RechtsSeiteAnzeige(s, vm.system, vm.projekt, onZurueck = vm::rechtsSeiteSchliessen)
            }
        }

        if (gesperrt) SperrBildschirm(vm)
    }
    // Erst beim Öffnen dazu: So kommt sie vor der Zurück-Taste der Seite darunter dran.
    if (rechtsSeite != null) ZurueckTaste { vm.rechtsSeiteSchliessen() }
    if (gesperrt) return

    // Nach dem Update auf eine Version mit neuen Texten einmal zustimmen (erst nach „Was ist neu“).
    if (phase == Phase.APP && vm.zustimmungNoetig && rechtsSeite == null && !vm.neuigkeitenZeigen) {
        ZustimmungDialog(erneut = vm.zustimmungErneut, onLesen = vm::rechtsSeiteOeffnen, onZustimmen = vm::zustimmen)
    }

    if (phase == Phase.APP || phase == Phase.LISTE) {
        vm.einladungsCodeDialog?.let { start ->
            EinladungsCodeDialog(
                start = start,
                lesen = vm::einladungsCodeLesen,
                onWeiter = { vm.einladungsCodeUebernehmen(it) },
                onAbbrechen = vm::einladungsCodeSchliessen,
            )
        }
        vm.einladungVorschau?.let { e ->
            EinladungDialog(
                e = e,
                aktuell = if (phase == Phase.LISTE) AppDaten() else daten,
                onUebernehmen = { ersetzen ->
                    vm.einladungUebernehmen(ersetzen || phase == Phase.LISTE)
                    bereich = Bereich.STAMMDATEN
                },
                onAbbrechen = vm::einladungVerwerfen,
            )
        }
        vm.passwortAbfrage?.let { a ->
            PasswortAbfrageDialog(a, vm.arbeitet, onOk = vm::passwortEingeben, onAbbrechen = vm::passwortAbbrechen)
        }
        vm.importVorschau?.let { v ->
            ImportDialog(
                vorschau = v,
                aktuell = daten,
                onOk = {
                    vm.importUebernehmen()
                    bereich = Bereich.EINSAETZE
                },
                onAbbrechen = vm::importVerwerfen,
            )
        }
    }
}

private enum class Phase { LADEN, ANMELDEN, LISTE, APP }

@Composable
private fun HauptBereich(
    vm: AppViewModel,
    daten: AppDaten,
    snackbar: SnackbarHostState,
    bereich: Bereich,
    onBereich: (Bereich) -> Unit,
) {

    val entwurf = vm.entwurf
    val editorZeigen = entwurf != null && vm.editorSichtbar
    val cockpitZeigen = editorZeigen && vm.cockpitOffen
    val diensteZeigen = vm.dienstSeiteOffen
    val papierkorbZeigen = vm.papierkorbOffen
    val checkZeigen = vm.datenCheckOffen
    val cloudZeigen = vm.cloudSeiteOffen
    var rueckblickJahr by rememberSaveable { mutableStateOf<Int?>(null) }
    val rueckblickZeigen = rueckblickJahr != null
    val extraZeigen = vm.extraSeite != null
    val letzteExtraSeite = remember { arrayOfNulls<ExtraSeite>(1) }
    vm.extraSeite?.let { letzteExtraSeite[0] = it }
    var zieleOffen by rememberSaveable { mutableStateOf(false) }
    val letztesRueckblickJahr = remember { IntArray(1) }
    rueckblickJahr?.let { letztesRueckblickJahr[0] = it }
    // Was über den Bereichen liegt, verdeckt sie auch für Bildschirmleser.
    val ueberBereichen = editorZeigen || diensteZeigen || papierkorbZeigen || checkZeigen || rueckblickZeigen || cloudZeigen || extraZeigen
    val teilen = rememberTeilen { vm.meldung(it) }
    // Während das Formular hinausgleitet, ist der Entwurf schon weg – dann den letzten Stand zeigen.
    val letzterEntwurf = remember { arrayOfNulls<Einsatz>(1) }
    if (entwurf != null) letzterEntwurf[0] = entwurf

    Box(Modifier.fillMaxSize()) {
        AppGeruest(
            bereich = bereich,
            onBereich = { b ->
                // „Mehr“ in der Leiste führt immer zur Übersicht – auch von einer Unterseite aus.
                if (b == Bereich.MEHR) vm.mehrUebersicht()
                onBereich(b)
            },
            mehrPunkt = vm.update != null,
            modifier = if (ueberBereichen) Modifier.clearAndSetSemantics { } else Modifier,
        ) { b ->
            when (b) {
                Bereich.START -> StartScreen(
                    daten = daten,
                    vorname = vm.konto?.vorname,
                    snackbar = snackbar,
                    aktionen = StartAktionen(
                        neuerEinsatz = vm::neuerEinsatz,
                        dienste = vm::dienstSeiteOeffnen,
                        alarmText = { vm.alarmTextOeffnen() },
                        einsatzOeffnen = vm::bearbeiten,
                        monatZeigen = {
                            vm.listenFilterSetzen(monatsFilter(heute()))
                            onBereich(Bereich.EINSAETZE)
                        },
                        statistik = { onBereich(Bereich.STATISTIK) },
                        unvollstaendige = {
                            val heute = heute()
                            vm.listenFilterSetzen(EinsatzFilter(von = heute.plusTage(-30).alsIso(), nurUnvollstaendig = true))
                            onBereich(Bereich.EINSAETZE)
                        },
                        rueckblick = { rueckblickJahr = it },
                        ziele = { zieleOffen = true },
                        sprache = vm::spracheOeffnen,
                        seite = vm::extraSeiteOeffnen,
                    ),
                    laeuftEinsatz = entwurf != null && !vm.editorSichtbar,
                    einsatzBeendet = entwurf != null && entwurf.ende.isNotBlank(),
                    kopf = { EinsaetzeKopf(vm, daten) },
                )
                Bereich.EINSAETZE -> EinsaetzeScreen(
                    daten = daten,
                    onNeu = vm::neuerEinsatz,
                    onOeffnen = vm::bearbeiten,
                    snackbar = snackbar,
                    laeuftEinsatz = entwurf != null && !vm.editorSichtbar,
                    einsatzBeendet = entwurf != null && entwurf.ende.isNotBlank(),
                    kopf = { EinsaetzeKopf(vm, daten) },
                    onDienste = vm::dienstSeiteOeffnen,
                    filter = vm.listenFilter,
                    onFilter = vm::listenFilterSetzen,
                    sortierung = vm.sortierung,
                    onSortierung = vm::sortierungSetzen,
                    onKopieren = vm::einsatzKopieren,
                    onLoeschen = vm::einsaetzeLoeschen,
                    onTeilen = { ids -> vm.einsaetzeTeilen(ids)?.let(teilen) },
                    onAlarmText = { vm.alarmTextOeffnen() },
                    vorlagen = daten.vorlagen,
                    onVorlage = vm::neuerEinsatzMitVorlage,
                    onPapierkorb = vm::papierkorbOeffnen,
                )
                Bereich.STATISTIK -> {
                    var berichtOffen by rememberSaveable { mutableStateOf(false) }
                    StatistikScreen(
                        daten,
                        onBericht = { berichtOffen = true },
                        onDienste = vm::dienstSeiteOeffnen,
                        filter = vm.statistikFilter,
                        onFilter = vm::statistikFilterSetzen,
                        onRueckblick = { rueckblickJahr = it },
                        ich = vm.konto?.name,
                        onErfolge = { vm.extraSeiteOeffnen(ExtraSeite.ERFOLGE) },
                        onBild = { vm.extraSeiteOeffnen(ExtraSeite.BILD) },
                        onZiele = { zieleOffen = true },
                        onTag = { tag ->
                            vm.listenFilterSetzen(EinsatzFilter(von = tag.alsIso(), bis = tag.alsIso()))
                            onBereich(Bereich.EINSAETZE)
                        },
                    )
                    BerichtWahl(vm, daten, berichtOffen) { berichtOffen = false }
                }
                Bereich.STAMMDATEN -> StammdatenScreen(vm, daten, snackbar)
                Bereich.MEHR -> MehrScreen(
                    vm,
                    daten,
                    snackbar,
                    onBereich = onBereich,
                    onZiele = { zieleOffen = true },
                    onRueckblick = { rueckblickJahr = it },
                )
            }
        }
        // Dienste & Stunden: eigene Seite über den Bereichen (der Einsatz-Editor liegt darüber).
        AnimatedVisibility(
            visible = diensteZeigen,
            enter = seiteRein(),
            exit = seiteRaus(),
            modifier = if (editorZeigen || papierkorbZeigen || checkZeigen || cloudZeigen) Modifier.clearAndSetSemantics { } else Modifier,
        ) {
            DiensteSeite(vm, daten, snackbar, onZurueck = vm::dienstSeiteSchliessen)
        }
        // Jahresrückblick zum Durchwischen (aus der Statistik).
        AnimatedVisibility(
            visible = rueckblickZeigen,
            enter = seiteRein(),
            exit = seiteRaus(),
            modifier = if (editorZeigen) Modifier.clearAndSetSemantics { } else Modifier,
        ) {
            Jahresrueckblick(daten, letztesRueckblickJahr[0], vm.konto?.name, onZurueck = { rueckblickJahr = null })
        }
        // Erfolge, Statistik als Bild, Checklisten, Auffüllen, Fristen.
        AnimatedVisibility(
            visible = extraZeigen,
            enter = seiteRein(),
            exit = seiteRaus(),
            modifier = if (editorZeigen) Modifier.clearAndSetSemantics { } else Modifier,
        ) {
            when (vm.extraSeite ?: letzteExtraSeite[0]) {
                ExtraSeite.ERFOLGE -> ErfolgeSeite(daten, vm.konto?.name, onZurueck = vm::extraSeiteSchliessen)
                ExtraSeite.BILD -> BildTeilenSeite(vm, daten, snackbar, onZurueck = vm::extraSeiteSchliessen)
                ExtraSeite.CHECKLISTEN -> ChecklistenSeite(vm, daten, snackbar, onZurueck = vm::extraSeiteSchliessen)
                ExtraSeite.MATERIAL -> MaterialSeite(vm, daten, snackbar, onZurueck = vm::extraSeiteSchliessen)
                ExtraSeite.FRISTEN -> FristenSeite(vm, daten, snackbar, onZurueck = vm::extraSeiteSchliessen)
                null -> Unit
            }
        }
        // Papierkorb und Daten-Check (aus „Mehr“ oder der Einsatzliste).
        AnimatedVisibility(
            visible = papierkorbZeigen,
            enter = seiteRein(),
            exit = seiteRaus(),
            modifier = if (editorZeigen || checkZeigen || cloudZeigen) Modifier.clearAndSetSemantics { } else Modifier,
        ) {
            PapierkorbSeite(vm, daten, snackbar, onZurueck = vm::papierkorbSchliessen)
        }
        AnimatedVisibility(
            visible = checkZeigen,
            enter = seiteRein(),
            exit = seiteRaus(),
            modifier = if (editorZeigen || cloudZeigen) Modifier.clearAndSetSemantics { } else Modifier,
        ) {
            DatenCheckSeite(
                vm,
                daten,
                snackbar,
                onZurueck = vm::datenCheckSchliessen,
                onUnvollstaendigeZeigen = {
                    vm.listenFilterSetzen(EinsatzFilter(nurUnvollstaendig = true))
                    vm.datenCheckSchliessen()
                    onBereich(Bereich.EINSAETZE)
                },
            )
        }
        // Cloud & KI (aus „Mehr“).
        AnimatedVisibility(
            visible = cloudZeigen,
            enter = seiteRein(),
            exit = seiteRaus(),
            modifier = if (editorZeigen) Modifier.clearAndSetSemantics { } else Modifier,
        ) {
            CloudSeite(vm, snackbar, onZurueck = vm::cloudSeiteSchliessen)
        }
        // Einsatz-Editor: wie jede Seite ruhig ein- und ausblenden.
        AnimatedVisibility(
            visible = editorZeigen,
            enter = seiteRein(),
            exit = seiteRaus(),
            modifier = if (cockpitZeigen) Modifier.clearAndSetSemantics { } else Modifier,
        ) {
            val e = vm.entwurf ?: letzterEntwurf[0]
            if (e != null) EinsatzEditor(vm, daten, e, snackbar)
        }
        // Einsatz-Cockpit: große Knöpfe über dem Formular, solange der Einsatz läuft.
        AnimatedVisibility(
            visible = cockpitZeigen,
            enter = seiteRein(),
            exit = seiteRaus(),
        ) {
            val e = vm.entwurf ?: letzterEntwurf[0]
            if (e != null) {
                ZurueckTaste { vm.cockpitSchliessen() }
                EinsatzCockpit(
                    e = e,
                    gps = vm.entwurfGps,
                    onAktion = vm::cockpitAktion,
                    onZuruecknehmen = vm::cockpitZuruecknehmen,
                    onSchliessen = vm::cockpitSchliessen,
                )
            }
        }
    }

    if (editorZeigen && vm.entwurfWiederhergestellt) {
        WiederhergestelltHinweis(vm)
    }
    // Gesperrt: keine Dialoge über dem Sperrbildschirm.
    if (vm.gesperrt) return

    val update = vm.update
    if (update != null && vm.updateDialogOffen) {
        UpdateDialog(
            update,
            vm.updateDirekt,
            vm.system,
            onAktualisieren = vm::aktualisieren,
            onSchliessen = vm::updateDialogSchliessen,
            bereit = vm.updateBereit,
        )
    }
    if (update != null && vm.updateBalkenOffen) UpdateLadeDialog(vm)
    if (vm.neuigkeitenZeigen) {
        // Nach dem Update auf eine Version mit automatischen Updates gleich die Erlaubnis anbieten.
        val erlauben = if (vm.updateErlaubnisZeigen) {
            "Updates erlauben" to {
                vm.neuigkeitenGesehen()
                vm.updateErlaubnisOeffnen()
            }
        } else {
            null
        }
        NeuigkeitenDialog(vm.versionName, vm::neuigkeitenGesehen, erlauben)
    }
    if (zieleOffen) {
        ZieleDialog(
            daten.ziele,
            onOk = {
                zieleOffen = false
                if (it != daten.ziele) vm.zieleSetzen(it)
            },
            onAbbrechen = { zieleOffen = false },
        )
    }
    if (vm.laufendHinweis) LaufendHinweisDialog(onZumEinsatz = vm::editorOeffnen, onSchliessen = vm::laufendHinweisSchliessen)
    if (vm.spracheOffen) {
        SpracheDialog(
            einsatzOffen = vm.entwurf != null,
            beispiel = remember(daten) { sprachBeispiel(daten) },
            erkennen = vm::spracheErkennen,
            onUebernehmen = vm::spracheUebernehmen,
            onAbbrechen = vm::spracheSchliessen,
        )
    }
    vm.alarmTextDialog?.let { text ->
        key(text) {
            AlarmTextDialog(
                vorbelegt = text,
                einsatzOffen = vm.entwurf != null,
                erkennen = vm::alarmTextErkennen,
                onUebernehmen = vm::alarmTextUebernehmen,
                onAbbrechen = vm::alarmTextSchliessen,
            )
        }
    }
}

/** Laufender Einsatz, laufender Dienst und Update-Hinweis über der Einsatzliste. */
@Composable
private fun EinsaetzeKopf(vm: AppViewModel, daten: AppDaten) {
    val e = vm.entwurf
    val geparkt = e != null && !vm.editorSichtbar
    val u = vm.update
    val bannerZeigen = u != null && vm.updateAusgeblendet != u.version
    val dienst = daten.laufenderDienst
    val merkerEinsatz = remember { arrayOfNulls<Einsatz>(1) }
    val merkerUpdate = remember { arrayOfNulls<VerfuegbaresUpdate>(1) }
    val merkerDienst = remember { arrayOfNulls<Dienst>(1) }
    if (e != null) merkerEinsatz[0] = e
    if (u != null) merkerUpdate[0] = u
    if (dienst != null) merkerDienst[0] = dienst
    // Ohne Nachfedern: die Liste darunter rutscht nur einmal ruhig nach unten.
    val rein = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(200))
    val raus = shrinkVertically(tween(220)) + fadeOut(tween(160))
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimatedVisibility(visible = geparkt, enter = rein, exit = raus) {
            merkerEinsatz[0]?.let { LaufenderEinsatzKarte(it, onFortsetzen = vm::neuerEinsatz, modifier = Modifier.padding(top = 4.dp)) }
        }
        AnimatedVisibility(visible = dienst != null, enter = rein, exit = raus) {
            merkerDienst[0]?.let {
                DienstLaeuftKarte(
                    it,
                    onBeenden = vm::dienstBeenden,
                    onOeffnen = vm::dienstSeiteOeffnen,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        AnimatedVisibility(visible = bannerZeigen, enter = rein, exit = raus) {
            merkerUpdate[0]?.let {
                val (titel, text) = updateBannerTexte(vm, it)
                UpdateBanner(
                    titel,
                    text,
                    onAnsehen = vm::updateAnsehen,
                    onSpaeter = vm::updateAusblenden,
                    modifier = Modifier.padding(top = 4.dp),
                    laedt = vm.updateLaedt,
                    anteil = vm.updateFortschritt,
                )
            }
        }
    }
}

/** Überschrift und Zeile des Update-Hinweises – je nachdem, wie weit die neue Version ist. */
private fun updateBannerTexte(vm: AppViewModel, u: VerfuegbaresUpdate): Pair<String, String> = when {
    vm.updateLaedt -> "Version ${u.version} wird geladen" to
        ladeanzeige(vm).let { a -> listOf(a.prozent, a.detail).filter { it.isNotEmpty() }.joinToString(" · ") }
    vm.updateWirdInstalliert -> "Version ${u.version} wird installiert" to "Danach die App einfach wieder öffnen"
    vm.updateBereit && vm.updateOhneNachfrage -> "Version ${u.version} ist bereit" to "Wird installiert, sobald du die App verlässt"
    vm.updateBereit -> "Version ${u.version} ist bereit" to "Antippen zum Installieren"
    else -> "Neue Version ${u.version} verfügbar" to "Antippen, um zu sehen, was neu ist"
}

/**
 * Grundgerüst der App: untere Leiste und die fünf Bereiche mit ruhigem Übergang (kurzes
 * Einblenden, nichts wackelt). Jeder Bereich behält beim Wechseln seinen Zustand (z. B. die Scrollposition).
 */
@Composable
fun AppGeruest(
    bereich: Bereich,
    onBereich: (Bereich) -> Unit,
    mehrPunkt: Boolean,
    modifier: Modifier = Modifier,
    inhalt: @Composable (Bereich) -> Unit,
) {
    val zustaende = rememberSaveableStateHolder()
    Scaffold(
        modifier = modifier,
        bottomBar = { UntereLeiste(bereich, onBereich, mehrPunkt) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innen ->
        val unten = PaddingValues(bottom = innen.calculateBottomPadding())
        AnimatedContent(
            targetState = bereich,
            transitionSpec = { bereichsWechsel() },
            contentAlignment = Alignment.TopCenter,
            label = "Bereich",
            modifier = Modifier
                .fillMaxSize()
                .padding(unten)
                .consumeWindowInsets(unten),
        ) { b ->
            zustaende.SaveableStateProvider(b.name) { inhalt(b) }
        }
    }
}

/** Neuer Bereich wird ruhig eingeblendet – nichts schiebt, zoomt oder wackelt; die Leiste bleibt stehen. */
private fun AnimatedContentTransitionScope<Bereich>.bereichsWechsel(): ContentTransform = seitenWechsel()

/** Untere Leiste: bleibt beim Seitenwechsel ruhig stehen – nur die Seiten bewegen sich. */
@Composable
private fun UntereLeiste(aktiv: Bereich, onWahl: (Bereich) -> Unit, mehrPunkt: Boolean) {
    val haptik = LocalHapticFeedback.current
    val gross = LocalGrosseKnoepfe.current
    NavigationBar {
        Bereich.entries.forEach { b ->
            val gewaehlt = aktiv == b
            NavigationBarItem(
                selected = gewaehlt,
                onClick = {
                    if (!gewaehlt) haptik.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onWahl(b)
                },
                icon = {
                    BadgedBox(badge = { if (b == Bereich.MEHR && mehrPunkt) Badge() }) {
                        Icon(
                            if (gewaehlt) b.iconAktiv else b.icon,
                            contentDescription = null,
                            modifier = Modifier.size(if (gross) 30.dp else 24.dp),
                        )
                    }
                },
                label = {
                    Text(
                        b.titel,
                        fontWeight = if (gewaehlt) FontWeight.SemiBold else null,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                    )
                },
            )
        }
    }
}

/** Kurzer Hinweis, wenn nach einem Neustart ein ungespeicherter Entwurf wiederhergestellt wurde. */
@Composable
private fun WiederhergestelltHinweis(vm: AppViewModel) {
    var gezeigt by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!gezeigt) {
            gezeigt = true
            vm.meldung("Nicht gespeicherter Einsatz wiederhergestellt")
        }
    }
}

@Composable
private fun ImportDialog(vorschau: ImportVorschau, aktuell: AppDaten, onOk: () -> Unit, onAbbrechen: () -> Unit) {
    when (vorschau) {
        is ImportVorschau.Excel -> {
            val p = vorschau.paket
            val neues = vorschau.neueEinsaetze.isNotEmpty() || vorschau.neueListenEintraege > 0 ||
                vorschau.neuePersonen > 0 || vorschau.neueStichworte > 0 || vorschau.neueDienste.isNotEmpty()
            AlertDialog(
                onDismissRequest = onAbbrechen,
                title = {
                    Text(
                        when {
                            vorschau.von == null -> "Excel-Datei übernehmen?"
                            vorschau.von.isBlank() -> "Einsätze übernehmen?"
                            else -> "Einsätze von ${vorschau.von} übernehmen?"
                        },
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ZahlZeile(vorschau.neueEinsaetze.size, "neue Einsätze", "neuer Einsatz", hervorheben = true)
                        if (vorschau.doppelte > 0) {
                            ZahlZeile(
                                vorschau.doppelte,
                                "Einsätze schon vorhanden (gleicher Tag mit gleicher Nummer oder Alarmzeit) – werden übersprungen",
                                "Einsatz schon vorhanden (gleicher Tag mit gleicher Nummer oder Alarmzeit) – wird übersprungen",
                            )
                        }
                        if (p.ohneNummer > 0) {
                            ZahlZeile(p.ohneNummer, "Zeilen ohne Einsatznummer – werden übersprungen", "Zeile ohne Einsatznummer – wird übersprungen")
                        }
                        if (vorschau.neueListenEintraege > 0) ZahlZeile(vorschau.neueListenEintraege, "neue Stammdaten-Einträge", "neuer Stammdaten-Eintrag")
                        if (vorschau.neuePersonen > 0) ZahlZeile(vorschau.neuePersonen, "neue Personen in der Besatzung", "neue Person in der Besatzung")
                        if (vorschau.neueStichworte > 0) ZahlZeile(vorschau.neueStichworte, "neue Stichwörter", "neues Stichwort")
                        if (vorschau.neueDienste.isNotEmpty()) ZahlZeile(vorschau.neueDienste.size, "neue Dienste", "neuer Dienst")
                        Text(
                            if (neues) "Vorhandene Daten bleiben erhalten, es wird nur ergänzt."
                            else "Die Datei enthält nichts, was nicht schon in der App ist.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {
                    if (neues) TextButton(onClick = onOk) { Text("Übernehmen") }
                    else TextButton(onClick = onAbbrechen) { Text("Schließen") }
                },
                dismissButton = if (neues) ({ TextButton(onClick = onAbbrechen) { Text("Abbrechen") } }) else null,
            )
        }
        is ImportVorschau.Backup -> {
            val zeit = vorschau.zeitpunkt?.let {
                zeitpunktDeutsch(it)
            }
            val d = vorschau.daten
            AlertDialog(
                onDismissRequest = onAbbrechen,
                title = { Text("Backup wiederherstellen?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (zeit != null) Text("Backup vom $zeit", style = MaterialTheme.typography.titleSmall)
                        ZahlZeile(d.einsaetze.size, "Einsätze", "Einsatz", hervorheben = true)
                        ZahlZeile(d.besatzung.size, "Personen", "Person")
                        ZahlZeile(d.stichworte.size, "Stichwörter", "Stichwort")
                        Text(
                            "Achtung: Alle aktuellen Daten in der App (${zahlDeutsch(aktuell.einsaetze.size)} Einsätze) " +
                                "werden durch das Backup ersetzt. Tipp: Vorher selbst ein Backup speichern.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = onOk) { Text("Wiederherstellen", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
            )
        }
    }
}

@Composable
private fun ZahlZeile(n: Int, mehrzahl: String, einzahl: String, hervorheben: Boolean = false) {
    Text(
        "${zahlDeutsch(n)} ${if (n == 1) einzahl else mehrzahl}",
        style = if (hervorheben) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
        fontWeight = if (hervorheben) FontWeight.SemiBold else null,
    )
}
