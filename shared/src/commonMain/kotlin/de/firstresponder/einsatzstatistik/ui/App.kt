package de.firstresponder.einsatzstatistik.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.ImportVorschau
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.launch
import de.firstresponder.einsatzstatistik.logik.zeitpunktDeutsch

enum class Bereich(val titel: String, val icon: ImageVector, val iconAktiv: ImageVector) {
    EINSAETZE("Einsätze", Icons.AutoMirrored.Outlined.ListAlt, Icons.AutoMirrored.Filled.ListAlt),
    STATISTIK("Statistik", Icons.Outlined.BarChart, Icons.Filled.BarChart),
    STAMMDATEN("Stammdaten", Icons.Outlined.Tune, Icons.Filled.Tune),
    MEHR("Mehr", Icons.Outlined.MoreHoriz, Icons.Filled.MoreHoriz),
}

@Composable
fun EinsatzApp(vm: AppViewModel) {
    val daten by vm.daten.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var bereich by rememberSaveable { mutableStateOf(Bereich.EINSAETZE) }

    LaunchedEffect(vm) {
        vm.meldungen.collect { text ->
            snackbar.currentSnackbarData?.dismiss()
            launch { snackbar.showSnackbar(text, withDismissAction = true) }
        }
    }

    val phase = when {
        !vm.geladen -> Phase.LADEN
        !vm.angemeldet -> Phase.ANMELDEN
        vm.listeWaehlen -> Phase.LISTE
        else -> Phase.APP
    }
    AnimatedContent(
        targetState = phase,
        transitionSpec = {
            if (initialState == Phase.LADEN) {
                // Ladebildschirm: kurz und schnell ausblenden
                fadeIn(tween(220)).togetherWith(fadeOut(tween(160)) + scaleOut(tween(220), targetScale = 1.08f))
            } else {
                (fadeIn(tween(240)) + scaleIn(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.96f))
                    .togetherWith(fadeOut(tween(160)))
            }
        },
        label = "Phase",
    ) { p ->
        when (p) {
            Phase.LADEN -> LadeBildschirm()
            Phase.ANMELDEN -> AnmeldeBereich(vm, snackbar)
            Phase.LISTE -> ListeWaehlenScreen(vm, snackbar)
            Phase.APP -> HauptBereich(vm, daten, snackbar, bereich, onBereich = { bereich = it })
        }
    }

    if (phase == Phase.APP || phase == Phase.LISTE) {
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
    // Während das Formular hinausgleitet, ist der Entwurf schon weg – dann den letzten Stand zeigen.
    val letzterEntwurf = remember { arrayOfNulls<Einsatz>(1) }
    if (entwurf != null) letzterEntwurf[0] = entwurf

    Box(Modifier.fillMaxSize()) {
        AppGeruest(
            bereich = bereich,
            onBereich = onBereich,
            mehrPunkt = vm.update != null,
            modifier = if (editorZeigen) Modifier.clearAndSetSemantics { } else Modifier,
        ) { b ->
            when (b) {
                Bereich.EINSAETZE -> EinsaetzeScreen(
                    daten = daten,
                    onNeu = vm::neuerEinsatz,
                    onOeffnen = vm::bearbeiten,
                    snackbar = snackbar,
                    laeuftEinsatz = entwurf != null && !vm.editorSichtbar,
                    einsatzBeendet = entwurf != null && entwurf.ende.isNotBlank(),
                    kopf = { EinsaetzeKopf(vm) },
                )
                Bereich.STATISTIK -> StatistikScreen(daten)
                Bereich.STAMMDATEN -> StammdatenScreen(vm, daten, snackbar)
                Bereich.MEHR -> MehrScreen(vm, daten, snackbar)
            }
        }
        AnimatedVisibility(
            visible = editorZeigen,
            enter = slideInVertically(
                spring(dampingRatio = 0.78f, stiffness = 380f, visibilityThreshold = IntOffset.VisibilityThreshold),
            ) { it / 7 } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(220, easing = FastOutLinearInEasing)) { it / 7 } + fadeOut(tween(180)),
        ) {
            val e = vm.entwurf ?: letzterEntwurf[0]
            if (e != null) EinsatzEditor(vm, daten, e, snackbar)
        }
    }

    if (editorZeigen && vm.entwurfWiederhergestellt) {
        WiederhergestelltHinweis(vm)
    }

    val update = vm.update
    if (update != null && vm.updateDialogOffen) UpdateDialog(update, vm::updateDialogSchliessen)
    if (vm.neuigkeitenZeigen) NeuigkeitenDialog(vm.versionName, vm::neuigkeitenGesehen)
    if (vm.laufendHinweis) LaufendHinweisDialog(onZumEinsatz = vm::editorOeffnen, onSchliessen = vm::laufendHinweisSchliessen)
}

/** Laufender Einsatz und Update-Hinweis über der Einsatzliste. */
@Composable
private fun EinsaetzeKopf(vm: AppViewModel) {
    val e = vm.entwurf
    val geparkt = e != null && !vm.editorSichtbar
    val u = vm.update
    val bannerZeigen = u != null && vm.updateAusgeblendet != u.version
    val merkerEinsatz = remember { arrayOfNulls<Einsatz>(1) }
    val merkerUpdate = remember { arrayOfNulls<VerfuegbaresUpdate>(1) }
    if (e != null) merkerEinsatz[0] = e
    if (u != null) merkerUpdate[0] = u
    val rein = expandVertically(spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(200))
    val raus = shrinkVertically(tween(220)) + fadeOut(tween(160))
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimatedVisibility(visible = geparkt, enter = rein, exit = raus) {
            merkerEinsatz[0]?.let { LaufenderEinsatzKarte(it, onFortsetzen = vm::neuerEinsatz, modifier = Modifier.padding(top = 4.dp)) }
        }
        AnimatedVisibility(visible = bannerZeigen, enter = rein, exit = raus) {
            merkerUpdate[0]?.let { UpdateBanner(it, onAnsehen = vm::updateAnsehen, onSpaeter = vm::updateAusblenden, modifier = Modifier.padding(top = 4.dp)) }
        }
    }
}

/**
 * Grundgerüst der App: untere Leiste und die vier Bereiche mit weichem, leicht federndem
 * Übergang. Jeder Bereich behält beim Wechseln seinen Zustand (z. B. die Scrollposition).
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

/** Neuer Bereich gleitet aus der Tipp-Richtung herein und federt leicht nach. */
private fun AnimatedContentTransitionScope<Bereich>.bereichsWechsel(): ContentTransform {
    val richtung = if (targetState.ordinal > initialState.ordinal) 1 else -1
    val rein = slideInHorizontally(
        spring(dampingRatio = 0.62f, stiffness = 320f, visibilityThreshold = IntOffset.VisibilityThreshold),
    ) { breite -> richtung * breite / 5 } +
        fadeIn(tween(200, delayMillis = 30)) +
        scaleIn(spring(dampingRatio = 0.55f, stiffness = 320f), initialScale = 0.95f)
    val raus = slideOutHorizontally(tween(180, easing = FastOutLinearInEasing)) { breite -> -richtung * breite / 7 } +
        fadeOut(tween(140))
    return (rein togetherWith raus).using(SizeTransform(clip = false))
}

@Composable
private fun UntereLeiste(aktiv: Bereich, onWahl: (Bereich) -> Unit, mehrPunkt: Boolean) {
    val haptik = LocalHapticFeedback.current
    NavigationBar {
        Bereich.entries.forEach { b ->
            val gewaehlt = aktiv == b
            var stupser by remember { mutableIntStateOf(0) }
            NavigationBarItem(
                selected = gewaehlt,
                onClick = {
                    stupser++
                    haptik.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    if (!gewaehlt) onWahl(b)
                },
                icon = {
                    WackelSymbol(
                        icon = if (gewaehlt) b.iconAktiv else b.icon,
                        stupser = stupser,
                        punkt = b == Bereich.MEHR && mehrPunkt,
                    )
                },
                label = { Text(b.titel, fontWeight = if (gewaehlt) FontWeight.SemiBold else null) },
            )
        }
    }
}

/** Symbol, das beim Antippen kurz hüpft und hin- und herwackelt. */
@Composable
private fun WackelSymbol(icon: ImageVector, stupser: Int, punkt: Boolean) {
    val drehung = remember { Animatable(0f) }
    val groesse = remember { Animatable(1f) }
    LaunchedEffect(stupser) {
        if (stupser == 0) return@LaunchedEffect
        launch {
            drehung.animateTo(
                0f,
                keyframes {
                    durationMillis = 560
                    -15f at 70
                    12f at 160
                    -8f at 260
                    4f at 360
                    -1.5f at 460
                },
            )
        }
        groesse.snapTo(0.75f)
        groesse.animateTo(1f, spring(dampingRatio = 0.3f, stiffness = 420f))
    }
    BadgedBox(badge = { if (punkt) Badge() }) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.graphicsLayer {
                rotationZ = drehung.value
                scaleX = groesse.value
                scaleY = groesse.value
            },
        )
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
                vorschau.neuePersonen > 0 || vorschau.neueStichworte > 0
            AlertDialog(
                onDismissRequest = onAbbrechen,
                title = { Text("Excel-Datei übernehmen?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ZahlZeile(vorschau.neueEinsaetze.size, "neue Einsätze", "neuer Einsatz", hervorheben = true)
                        if (vorschau.doppelte > 0) {
                            ZahlZeile(vorschau.doppelte, "Einsätze schon vorhanden (gleiche Nummer und Datum) – werden übersprungen", "Einsatz schon vorhanden – wird übersprungen")
                        }
                        if (p.ohneNummer > 0) {
                            ZahlZeile(p.ohneNummer, "Zeilen ohne Einsatznummer – werden übersprungen", "Zeile ohne Einsatznummer – wird übersprungen")
                        }
                        if (vorschau.neueListenEintraege > 0) ZahlZeile(vorschau.neueListenEintraege, "neue Stammdaten-Einträge", "neuer Stammdaten-Eintrag")
                        if (vorschau.neuePersonen > 0) ZahlZeile(vorschau.neuePersonen, "neue Personen in der Besatzung", "neue Person in der Besatzung")
                        if (vorschau.neueStichworte > 0) ZahlZeile(vorschau.neueStichworte, "neue Stichwörter", "neues Stichwort")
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
