package de.firstresponder.einsatzstatistik.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.ExtraSeite
import de.firstresponder.einsatzstatistik.MehrKarte
import de.firstresponder.einsatzstatistik.MehrSeite
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Quelle
import de.firstresponder.einsatzstatistik.data.Vorgaben
import de.firstresponder.einsatzstatistik.logik.alsIso
import de.firstresponder.einsatzstatistik.logik.funktionenSuchen
import de.firstresponder.einsatzstatistik.logik.heute as heutigesDatum
import de.firstresponder.einsatzstatistik.logik.jahr
import de.firstresponder.einsatzstatistik.logik.zeitpunktDeutsch
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste
import de.firstresponder.einsatzstatistik.plattform.rememberBenachrichtigungsErlaubnis
import de.firstresponder.einsatzstatistik.plattform.rememberDateiOeffnen
import de.firstresponder.einsatzstatistik.plattform.rememberSpeichernUnter
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.delay

private const val XLSX_TYP = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

/** Name der Kachel und der Seite. */
internal val MehrSeite.titel: String
    get() = when (this) {
        MehrSeite.PROFIL -> "Dein Profil"
        MehrSeite.KOLLEGEN -> "Kollegen"
        MehrSeite.DIENST -> "Dienst & Fristen"
        MehrSeite.BERICHTE -> "Berichte"
        MehrSeite.EINSATZ -> "Im Einsatz"
        MehrSeite.HANDY -> "Alarm, GPS, Kalender"
        MehrSeite.DATEN -> "Daten & Backup"
        MehrSeite.CLOUD -> "Cloud & KI"
        MehrSeite.AUSSEHEN -> "Aussehen"
        MehrSeite.SICHERHEIT -> "Sicherheit"
        MehrSeite.UPDATES -> "Updates"
        MehrSeite.HILFE -> "Hilfe & Infos"
    }

/** Was auf der Seite zu finden ist – steht auf der Kachel und unter dem Titel. */
private fun untertitel(s: MehrSeite, vm: AppViewModel): String = when (s) {
    MehrSeite.PROFIL -> vm.konto?.name ?: "Name, Abmelden"
    MehrSeite.KOLLEGEN -> "Einladen, Code eingeben"
    MehrSeite.DIENST -> "Stunden, Listen, Material"
    MehrSeite.BERICHTE -> "PDF, Bild, Erfolge, Ziele"
    MehrSeite.EINSATZ -> "Erfassen, Status, Widget"
    MehrSeite.HANDY -> listOfNotNull("Alarm-App".takeIf { vm.alarmMoeglich }, "Strecke".takeIf { vm.gpsMoeglich }, "Termine".takeIf { vm.kalenderMoeglich }).joinToString(", ")
    MehrSeite.DATEN -> "Excel, Sichern, Papierkorb"
    MehrSeite.CLOUD -> if (vm.cloud.zugang != null) "Verbunden" else "Abgleich, ChatGPT, Claude"
    MehrSeite.AUSSEHEN -> "Dunkel, Farbe, Schrift"
    MehrSeite.SICHERHEIT -> "App-Sperre, Datenschutz"
    MehrSeite.UPDATES -> updateKurz(vm)
    MehrSeite.HILFE -> "Tipps, Quellen, Version"
}

private fun updateKurz(vm: AppViewModel): String {
    val u = vm.update
    return when {
        u == null -> "Version ${vm.versionName}"
        vm.updateLaedt -> "Wird geladen " + ladeanzeige(vm).prozent
        vm.updateBereit -> "${u.version} ist bereit"
        else -> "Neu: Version ${u.version}"
    }
}

private fun symbol(s: MehrSeite): ImageVector = when (s) {
    MehrSeite.PROFIL -> Icons.Filled.Person
    MehrSeite.KOLLEGEN -> Icons.Filled.Group
    MehrSeite.DIENST -> Icons.Filled.WorkHistory
    MehrSeite.BERICHTE -> Icons.Filled.Assessment
    MehrSeite.EINSATZ -> Icons.Filled.MedicalServices
    MehrSeite.HANDY -> Icons.Filled.PhoneAndroid
    MehrSeite.DATEN -> Icons.Filled.Backup
    MehrSeite.CLOUD -> Icons.Filled.Cloud
    MehrSeite.AUSSEHEN -> Icons.Filled.Palette
    MehrSeite.SICHERHEIT -> Icons.Filled.Shield
    MehrSeite.UPDATES -> Icons.Filled.SystemUpdate
    MehrSeite.HILFE -> Icons.Filled.Lightbulb
}

/**
 * Reiter „Mehr“: eine Übersicht mit Kacheln und Funktionssuche. Jede Kachel öffnet ihre eigene, kurze
 * Seite; „Mehr“ in der unteren Leiste führt immer zurück zur Übersicht.
 */
@Composable
fun MehrScreen(
    vm: AppViewModel,
    daten: AppDaten,
    snackbar: SnackbarHostState,
    onBereich: (Bereich) -> Unit = {},
    onZiele: () -> Unit = {},
    onRueckblick: (Int) -> Unit = {},
) {
    var berichtOffen by rememberSaveable { mutableStateOf(false) }
    BerichtWahl(vm, daten, berichtOffen) { berichtOffen = false }
    val wege = MehrWege(
        vm = vm,
        bereich = onBereich,
        ziele = onZiele,
        rueckblick = {
            val jahr = daten.einsaetze.mapNotNull { it.jahr() }.filter { it <= heutigesDatum().year }.maxOrNull()
            if (jahr == null) vm.meldung("Dafür braucht es mindestens einen Einsatz") else onRueckblick(jahr)
        },
        bericht = { berichtOffen = true },
    )
    val uebersichtScroll = rememberScrollState()
    AnimatedContent(targetState = vm.mehrSeite, transitionSpec = { seitenWechsel() }, label = "Mehr") { s ->
        if (s == null) {
            MehrUebersicht(vm, snackbar, wege, uebersichtScroll)
        } else {
            MehrUnterseite(s, vm, daten, snackbar, wege)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MehrUebersicht(vm: AppViewModel, snackbar: SnackbarHostState, wege: MehrWege, scroll: ScrollState) {
    val fokus = LocalFocusManager.current
    val suche = vm.mehrSuche
    if (suche.isNotEmpty()) ZurueckTaste { vm.mehrSuche = "" }
    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = { Text("Mehr", fontWeight = FontWeight.SemiBold) })
                SuchFeld(
                    suche,
                    onWert = { vm.mehrSuche = it },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                )
                if (vm.arbeitet) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (suche.isNotBlank()) {
            val alle = remember(vm) { funktionen(vm) }
            val treffer = remember(alle, suche) { funktionenSuchen(alle, suche) }
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(key(suche) { rememberScrollState() })
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SuchTreffer(suche, treffer) {
                    fokus.clearFocus()
                    it.oeffnen(wege)
                }
            }
            return@Scaffold
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            vm.update?.let { UpdateStreifen(vm, it) }
            val seiten = MehrSeite.entries.filter { it != MehrSeite.HANDY || vm.alarmMoeglich || vm.gpsMoeglich || vm.kalenderMoeglich }
            BoxWithConstraints {
                val spalten = when {
                    // Sehr große Schrift: lieber untereinander als abgeschnitten.
                    LocalDensity.current.fontScale >= 1.6f -> 1
                    maxWidth >= 840.dp -> 4
                    maxWidth >= 560.dp -> 3
                    else -> 2
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    seiten.chunked(spalten).forEach { reihe ->
                        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            reihe.forEach { s ->
                                Kachel(
                                    icon = symbol(s),
                                    titel = s.titel,
                                    text = untertitel(s, vm),
                                    punkt = s == MehrSeite.UPDATES && vm.update != null,
                                    onClick = { vm.mehrSeiteOeffnen(s) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                )
                            }
                            repeat(spalten - reihe.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

/** Kachel der Übersicht: Symbol, Name und in einer kleinen Zeile, was drin ist. */
@Composable
private fun Kachel(icon: ImageVector, titel: String, text: String, punkt: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BadgedBox(badge = { if (punkt) Badge() }) {
                Box(
                    Modifier
                        .size(36.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
                }
            }
            Column {
                Text(titel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Neue Version da: gleich oben auf der Übersicht, beim Laden mit Balken. */
@Composable
private fun UpdateStreifen(vm: AppViewModel, u: VerfuegbaresUpdate) {
    val farbe = MaterialTheme.colorScheme.onTertiaryContainer
    Card(
        onClick = { vm.mehrSeiteOeffnen(MehrSeite.UPDATES) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer, contentColor = farbe),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (vm.updateLaedt) {
            UpdateBalken(ladeanzeige(vm), Modifier.padding(16.dp), farbe)
        } else {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(Icons.Filled.SystemUpdate, contentDescription = null)
                Column(Modifier.weight(1f)) {
                    Text(
                        if (vm.updateBereit) "Version ${u.version} ist bereit" else "Neue Version ${u.version}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text("Antippen, um zu sehen, was neu ist", style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.Filled.ChevronRight, contentDescription = null)
            }
        }
    }
}

@Composable
private fun MehrUnterseite(s: MehrSeite, vm: AppViewModel, daten: AppDaten, snackbar: SnackbarHostState, wege: MehrWege) {
    val gesucht = vm.mehrKarte
    SeitenRahmen(s.titel, untertitel(s, vm), snackbar, onZurueck = vm::mehrSeiteSchliessen) { padding ->
        Column(Modifier.padding(padding)) {
            if (vm.arbeitet) LinearProgressIndicator(Modifier.fillMaxWidth())
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MehrKarte.entries.filter { it.seite == s && vorhanden(it, vm) }.forEach { k ->
                    Hervorgehoben(k == gesucht) { KartenInhalt(k, vm, daten, wege) }
                }
            }
        }
    }
}

/** Gibt es die Karte auf diesem Handy? */
private fun vorhanden(k: MehrKarte, vm: AppViewModel): Boolean = when (k) {
    MehrKarte.ALARM -> vm.alarmMoeglich
    MehrKarte.GPS -> vm.gpsMoeglich
    MehrKarte.KALENDER -> vm.kalenderMoeglich
    else -> true
}

@Composable
private fun KartenInhalt(k: MehrKarte, vm: AppViewModel, daten: AppDaten, wege: MehrWege) {
    when (k) {
        MehrKarte.PROFIL -> KontoKarte(vm)
        MehrKarte.KOLLEGEN -> KollegenKarte(vm, daten)
        MehrKarte.DIENSTE -> AbschnittKarte("Dienste") {
            Aktion(
                icon = Icons.Filled.WorkHistory,
                titel = "Dienste & Stunden",
                text = "Bereitschaftsdienste beginnen, beenden oder nachtragen – mit Stunden im Jahr.",
                aktiv = true,
            ) { vm.dienstSeiteOeffnen() }
        }
        MehrKarte.AUSRUESTUNG -> AbschnittKarte("Fahrzeug & Material") {
            Aktion(
                icon = Icons.Filled.Checklist,
                titel = "Checklisten",
                text = "Fahrzeugcheck, Desinfektion und eigene Listen zum Abhaken",
                aktiv = true,
            ) { vm.extraSeiteOeffnen(ExtraSeite.CHECKLISTEN) }
            Aktion(
                icon = Icons.Filled.Inventory2,
                titel = "Auffüllen",
                text = "Was bei Einsätzen verbraucht und noch nicht ersetzt wurde",
                aktiv = true,
            ) { vm.extraSeiteOeffnen(ExtraSeite.MATERIAL) }
        }
        MehrKarte.NACHWEISE -> AbschnittKarte("Nachweise") {
            Aktion(
                icon = Icons.Filled.School,
                titel = "Fortbildungen & Fristen",
                text = "Stunden sammeln und rechtzeitig an ablaufende Nachweise erinnert werden",
                aktiv = true,
            ) { vm.extraSeiteOeffnen(ExtraSeite.FRISTEN) }
        }
        MehrKarte.WEITERGEBEN -> AbschnittKarte("Zum Weitergeben") {
            Aktion(
                icon = Icons.Filled.PictureAsPdf,
                titel = "Bericht als PDF",
                text = "Monats- oder Jahresbericht mit Kennzahlen, Diagrammen und Einsatzliste – zum Ausdrucken oder Weitergeben.",
                aktiv = !vm.arbeitet,
            ) { wege.bericht() }
            Aktion(
                icon = Icons.Filled.Image,
                titel = "Statistik als Bild",
                text = "Nur Zahlen, für WhatsApp und den Status",
                aktiv = true,
            ) { vm.extraSeiteOeffnen(ExtraSeite.BILD) }
        }
        MehrKarte.RUECKBLICK -> AbschnittKarte("Für dich") {
            Aktion(
                icon = Icons.Filled.EmojiEvents,
                titel = "Erfolge",
                text = "Abzeichen in Bronze, Silber und Gold",
                aktiv = true,
            ) { vm.extraSeiteOeffnen(ExtraSeite.ERFOLGE) }
            Aktion(
                icon = Icons.Filled.Flag,
                titel = "Eigene Ziele",
                text = "Zum Beispiel 40 Dienststunden im Monat",
                aktiv = true,
            ) { wege.ziele() }
            Aktion(
                icon = Icons.Filled.Replay,
                titel = "Jahresrückblick",
                text = "Dein Jahr zum Durchwischen",
                aktiv = daten.einsaetze.isNotEmpty(),
            ) { wege.rueckblick() }
        }
        MehrKarte.ERFASSEN -> ErfassenKarte(vm)
        MehrKarte.BENACHRICHTIGUNG -> BenachrichtigungKarte(vm.system)
        MehrKarte.SCHNELLSTART -> SchnellstartKarte(vm)
        MehrKarte.ALARM -> AlarmKarte(vm)
        MehrKarte.GPS -> GpsKarte(vm)
        MehrKarte.KALENDER -> KalenderKarte(vm, daten)
        MehrKarte.AUSTAUSCH -> AustauschKarte(vm, daten)
        MehrKarte.SICHERUNG -> SicherungKarte(vm)
        MehrKarte.PFLEGE -> DatenPflegeKarte(vm, daten)
        MehrKarte.HELL_DUNKEL -> HellDunkelKarte(vm)
        MehrKarte.FARBE -> FarbeKarte(vm)
        MehrKarte.GROESSE -> GroesseKarte(vm)
        MehrKarte.SPERRE -> SperreKarte(vm)
        MehrKarte.RECHTLICHES -> RechtlichesKarte(vm)
        MehrKarte.UPDATES -> UpdateKarte(vm)
        MehrKarte.HINWEISE -> HinweiseKarte()
        MehrKarte.QUELLEN -> QuellenKarte()
        MehrKarte.UEBER -> UeberKarte(vm)
    }
}

/** Kommt man über die Suche: zur Karte scrollen und ihren Rand kurz leuchten lassen (nichts bewegt sich). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Hervorgehoben(gesucht: Boolean, inhalt: @Composable () -> Unit) {
    val stelle = remember { BringIntoViewRequester() }
    var leuchtet by remember { mutableStateOf(gesucht) }
    LaunchedEffect(gesucht) {
        leuchtet = gesucht
        if (gesucht) {
            delay(SEITE_EIN_MS + SEITE_AUS_MS.toLong())
            // Höher als jeder Bildschirm: So steht der Anfang der Karte oben.
            stelle.bringIntoView(Rect(0f, 0f, 1f, 100_000f))
            delay(LEUCHTEN_MS)
            leuchtet = false
        }
    }
    val rand by animateColorAsState(
        if (leuchtet) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0f),
        tween(500),
        label = "Rand",
    )
    Box(
        Modifier
            .bringIntoViewRequester(stelle)
            .border(2.dp, rand, RoundedCornerShape(20.dp)),
    ) { inhalt() }
}

private const val LEUCHTEN_MS = 1_800L

/** Excel, Backup und Einladungen: hinaus und wieder hinein. */
@Composable
private fun AustauschKarte(vm: AppViewModel, daten: AppDaten) {
    val exportStarten = rememberSpeichernUnter(XLSX_TYP) { vm.excelExportieren(it) }
    val backupStarten = rememberSpeichernUnter("application/json") { vm.backupSpeichern(it) }
    val importStarten = rememberDateiOeffnen { vm.dateiPruefen(it) }
    val heute = heutigesDatum().alsIso()
    AbschnittKarte("Daten sichern & austauschen") {
        Text(
            "${daten.einsaetze.size} Einsätze · ${daten.besatzung.size} Personen · ${daten.stichworte.size} Stichwörter",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Aktion(
            icon = Icons.Filled.FileDownload,
            titel = "Als Excel-Datei exportieren",
            text = "Alle Einsätze mit berechneten Spalten, Statistik, Besatzung, Stammdaten und Stichwortkatalog.",
            aktiv = !vm.arbeitet,
        ) { exportStarten("Einsatzstatistik_$heute.xlsx") }
        Aktion(
            icon = Icons.Filled.FileUpload,
            titel = "Excel, Backup oder Einladung öffnen",
            text = "Die bisherige Excel-Vorlage (.xlsx), ein Backup dieser App (.json), die Einladung " +
                "eines Kollegen oder Einsätze, die dir jemand geschickt hat. Vor dem Übernehmen wird eine Vorschau gezeigt.",
            aktiv = !vm.arbeitet,
        ) { importStarten() }
        Aktion(
            icon = Icons.Filled.Backup,
            titel = "Backup speichern",
            text = "Komplette Sicherung als Datei, z. B. in der Cloud oder auf dem PC. Damit lässt sich alles auf einem neuen Handy wiederherstellen.",
            aktiv = !vm.arbeitet,
        ) { backupStarten("Einsatz-App-Backup_$heute.json") }
        BackupPasswortZeilen(vm)
    }
}

@Composable
private fun HinweiseKarte() {
    AbschnittKarte("Hinweise") {
        Vorgaben.HINWEISE.forEach { h ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    if (h.startsWith("Keine Patientennamen")) Icons.Filled.Shield else Icons.Filled.Lightbulb,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp),
                )
                Text(h, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun QuellenKarte() {
    AbschnittKarte("Quellen") {
        Text(
            "Öffentlich recherchierte Angaben aus der Excel-Vorlage. Örtliche Alarm- und Ausrückeordnung ist maßgeblich.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column {
            QuellenGruppe("Allgemeine Quellen", "Fahrzeuge, Rettungswachen und Codes", Vorgaben.QUELLEN_ALLGEMEIN)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            QuellenGruppe("Funkrufnamen", "Quellen der einzelnen Funkkennungen", Vorgaben.QUELLEN_FUNKRUFNAMEN)
        }
    }
}

/** Eine zugeklappte Liste – so bleibt die Seite kurz. */
@Composable
private fun QuellenGruppe(titel: String, text: String, quellen: List<Quelle>) {
    var offen by rememberSaveable { mutableStateOf(false) }
    Zeile(
        onClick = { offen = !offen },
        rechts = { Icon(if (offen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null) },
    ) {
        Text("$titel (${quellen.size})", style = MaterialTheme.typography.bodyLarge)
        Text(
            if (offen) "Zum Einklappen antippen" else text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (offen) {
        quellen.forEach { q ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            QuellenZeile(q)
        }
    }
}

@Composable
private fun UeberKarte(vm: AppViewModel) {
    AbschnittKarte("Über die App") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Einsatz-App ${vm.versionName}", style = MaterialTheme.typography.titleSmall)
                Text(
                    "First Responder · Einsatzstatistik. Umsetzung der Excel-Vorlage als App: Einsätze erfassen, " +
                        "Stammdaten pflegen, alle Auswertungen automatisch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Alle Einsatzdaten bleiben auf diesem Gerät, auch dein Konto – außer du richtest „Cloud & KI“ " +
                        "ein: Dann liegt eine Kopie auf dem Server (bei Cloudflare in der EU), und verbundene " +
                        "KI-Assistenten können damit arbeiten. Die App funktioniert komplett ohne Internet; Internet " +
                        "wird sonst nur für Updates (automatische Updates abschaltbar) und, wenn GPS an ist, für den " +
                        "Ortsnamen genutzt. Regelmäßig ein Backup speichern oder die automatische Sicherung " +
                        "einschalten, damit beim Handywechsel nichts verloren geht – der Abgleich ersetzt keine Sicherung.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Update-Suche: oben der Stand mit großem Symbol. Ist eine neue Version da, stehen dort „Aktualisieren“
 * und ihre Neuerungen; beim Laden zeigt der Balken, wie weit sie ist. Auf Android kommt sie auch von selbst.
 */
@Composable
private fun UpdateKarte(vm: AppViewModel) {
    val uri = LocalUriHandler.current
    val android = vm.system != "ios"
    val u = vm.update
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (u != null) {
            val farbe = MaterialTheme.colorScheme.onTertiaryContainer
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer, contentColor = farbe),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StandZeile(
                        if (vm.updateBereit) Icons.Filled.CheckCircle else Icons.Filled.SystemUpdate,
                        "Version ${u.version}" + if (vm.updateBereit) " ist bereit" else " ist da",
                        "Installiert: ${vm.versionName}",
                        farbe,
                    )
                    updateZustand(vm)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    vm.updateFehler?.let { f ->
                        Text(f, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                    if (vm.updateLaedt) {
                        UpdateBalken(ladeanzeige(vm), farbe = farbe)
                    } else {
                        Button(
                            onClick = { if (vm.updateDirekt) vm.aktualisieren() else runCatching { uri.openUri(u.seite) } },
                            enabled = !vm.updateWirdInstalliert,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(if (vm.updateDirekt && vm.updateBereit) "Jetzt installieren" else "Aktualisieren") }
                    }
                    HorizontalDivider(color = farbe.copy(alpha = 0.18f))
                    Text("Neuerungen", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    UpdateNeuerungen(u.hinweise, farbe = farbe)
                    Text(
                        updateHinweis(vm.updateDirekt, vm.system, vonSelbst = vm.updateBereit && vm.updateOhneNachfrage),
                        style = MaterialTheme.typography.bodySmall,
                        color = farbe.copy(alpha = 0.8f),
                    )
                }
            }
        }
        AbschnittKarte(if (u == null) "Deine Version" else "Einstellungen") {
            val stand = vm.updateStatus ?: if (vm.updateZuletztGeprueft > 0) {
                "Zuletzt nachgesehen: " + zeitpunktDeutsch(vm.updateZuletztGeprueft)
            } else {
                "Noch nicht nachgesehen"
            }
            if (u == null) {
                StandZeile(Icons.Filled.CheckCircle, "Version ${vm.versionName}", stand, MaterialTheme.colorScheme.primary)
            } else {
                Text(stand, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = { vm.updatePruefen() }, enabled = !vm.updateSucht, modifier = Modifier.fillMaxWidth()) {
                if (vm.updateSucht) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(if (vm.updateSucht) "Suche läuft …" else "Nach Updates suchen")
            }
            Text(
                "Fragt auf GitHub nach einer neueren Version. Einsatzdaten werden dabei nicht gesendet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SchalterZeile(
                icon = Icons.Filled.Autorenew,
                titel = if (android) "Automatisch aktualisieren" else "Automatisch nachsehen",
                text = if (android) {
                    "Neue Versionen lädt die App selbst und installiert sie, sobald du sie verlässt – nie während eines Einsatzes."
                } else {
                    "Beim Öffnen der App, höchstens einmal pro Stunde"
                },
                an = vm.automatischeUpdates,
                onAendern = vm::automatischeUpdatesSetzen,
            )
            if (vm.updateErlaubnisZeigen) {
                Aktion(
                    icon = Icons.Filled.VerifiedUser,
                    titel = "Einmal erlauben: Apps installieren",
                    text = "Dann kommen Updates ganz von selbst, ohne Nachfrage. Die App installiert damit nur ihre eigenen Updates.",
                    aktiv = true,
                ) { vm.updateErlaubnisOeffnen() }
            }
            Aktion(
                icon = Icons.Filled.AutoAwesome,
                titel = "Was ist neu?",
                text = "Die Neuerungen der installierten Version ${vm.versionName}",
                aktiv = true,
            ) { vm.neuigkeitenOeffnen() }
        }
    }
}

/** Großes rundes Symbol mit Version und Stand daneben. */
@Composable
private fun StandZeile(icon: ImageVector, titel: String, text: String, farbe: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier
                .size(48.dp)
                .background(farbe.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = farbe, modifier = Modifier.size(28.dp)) }
        Column {
            Text(titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Was mit der gefundenen Version gerade passiert (nur Android); null = nichts Besonderes. */
private fun updateZustand(vm: AppViewModel): String? = when {
    !vm.updateDirekt || vm.updateLaedt -> null
    vm.updateWirdInstalliert -> "Wird gerade installiert …"
    !vm.updateBereit -> null
    vm.updateOhneNachfrage -> "Geladen. Wird installiert, sobald du die App verlässt."
    else -> "Geladen und bereit zur Installation."
}

/** Erklärt die Einsatz-Benachrichtigung und zeigt, ob sie erlaubt ist. */
@Composable
private fun BenachrichtigungKarte(system: String) {
    val erlaubnis = rememberBenachrichtigungsErlaubnis()
    val erlaubt = erlaubnis.erlaubt
    AbschnittKarte("Benachrichtigung im Einsatz", icon = Icons.Filled.NotificationsActive) {
        Text(
            "Bei einem neuen Einsatz bei der Alarmzeit auf „Jetzt“ tippen (oder „Laufender Einsatz“ einschalten). " +
                "Dann zeigt eine Benachrichtigung Datum, Alarmzeit, Fahrzeug und die Dauer. Status 3, Status 4 und " +
                "Einsatzende lassen sich direkt dort antippen. Nach dem Ende steht dort „von … bis …“, bis der Einsatz " +
                "gespeichert ist.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Aktion(
            icon = if (erlaubt) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
            titel = if (erlaubt) "Benachrichtigungen sind erlaubt" else "Benachrichtigungen sind ausgeschaltet",
            text = if (system == "ios") "In den iPhone-Einstellungen ändern" else "In den Android-Einstellungen ändern",
            aktiv = true,
        ) {
            if (erlaubt) erlaubnis.einstellungenOeffnen() else erlaubnis.anfragen { }
        }
    }
}

@Composable
internal fun Zeile(
    onClick: (() -> Unit)?,
    aktiv: Boolean = true,
    links: (@Composable () -> Unit)? = null,
    rechts: (@Composable () -> Unit)? = null,
    inhalt: @Composable ColumnScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(enabled = aktiv, onClick = onClick) else Modifier)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        links?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp), content = inhalt)
        rechts?.invoke()
    }
}

/** Antippbare Zeile mit Symbol, Titel und Erklärung. [gefahr]: rot, z. B. für Löschen. */
@Composable
internal fun Aktion(icon: ImageVector, titel: String, text: String, aktiv: Boolean, gefahr: Boolean = false, onClick: () -> Unit) {
    val farbe = when {
        !aktiv -> MaterialTheme.colorScheme.outline
        gefahr -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Zeile(
        onClick = onClick,
        aktiv = aktiv,
        links = { Icon(icon, contentDescription = null, tint = farbe) },
    ) {
        Text(
            titel,
            style = MaterialTheme.typography.bodyLarge,
            color = if (gefahr && aktiv) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun QuellenZeile(q: Quelle) {
    val uri = LocalUriHandler.current
    val hatLink = q.link.isNotBlank()
    Zeile(
        onClick = if (hatLink) ({ runCatching { uri.openUri(q.link) } }) else null,
        rechts = if (hatLink) ({ Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Link öffnen", modifier = Modifier.size(18.dp)) }) else null,
    ) {
        Text(q.thema, style = MaterialTheme.typography.bodyLarge)
        Text(q.information, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (hatLink) {
            Text(
                q.link.removePrefix("https://").removePrefix("http://").removePrefix("www."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
