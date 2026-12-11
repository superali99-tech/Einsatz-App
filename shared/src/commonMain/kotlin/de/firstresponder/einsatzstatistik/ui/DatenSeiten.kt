package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.PasswortAbfrage
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.PAPIERKORB_TAGE
import de.firstresponder.einsatzstatistik.logik.Auffaellig
import de.firstresponder.einsatzstatistik.logik.Pruefung
import de.firstresponder.einsatzstatistik.logik.aufzaehlung
import de.firstresponder.einsatzstatistik.logik.datenPruefen
import de.firstresponder.einsatzstatistik.logik.datumDeutsch
import de.firstresponder.einsatzstatistik.logik.fehlendeAngaben
import de.firstresponder.einsatzstatistik.logik.heute
import de.firstresponder.einsatzstatistik.logik.jetztMillis
import de.firstresponder.einsatzstatistik.logik.restTage
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.logik.zeitpunktDeutsch
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste
import de.firstresponder.einsatzstatistik.sicherheit.Verschluesselung
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Ab so vielen Einsätzen rechnen Daten-Check und Statistik im Hintergrund (die Oberfläche bleibt flüssig). */
internal const val HINTERGRUND_AB = 1500

/**
 * Rechnet [berechnen] neu, sobald sich [schluessel] ändert – bei [imHintergrund] auf einem
 * Hintergrund-Thread; bis zum ersten Ergebnis ist der Wert dann null, danach bleibt der alte Stand
 * sichtbar, bis der neue fertig ist (kein Flackern).
 */
@Composable
internal fun <T : Any> rememberBerechnung(schluessel: Any?, imHintergrund: Boolean, berechnen: () -> T): T? {
    val sofort = if (!imHintergrund) remember(schluessel) { berechnen() } else null
    val spaeter by produceState<T?>(null, schluessel, imHintergrund) {
        if (imHintergrund) value = withContext(Dispatchers.Default) { berechnen() }
    }
    return sofort ?: spaeter
}

// ------------------------------------------------------------------ Papierkorb

/** Gelöschte Einsätze der letzten 30 Tage: zurückholen oder endgültig löschen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PapierkorbSeite(vm: AppViewModel, daten: AppDaten, snackbar: SnackbarHostState, onZurueck: () -> Unit) {
    var leerenFragen by remember { mutableStateOf(false) }
    var endgueltig by remember { mutableStateOf<Einsatz?>(null) }
    val jetzt = remember(daten.papierkorb) { jetztMillis() }
    val liste = remember(daten.papierkorb) { daten.papierkorb.sortedByDescending { it.geloescht } }

    ZurueckTaste(aktiv = !leerenFragen && endgueltig == null) { onZurueck() }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onZurueck) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                },
                title = {
                    Column {
                        Text("Papierkorb", fontWeight = FontWeight.SemiBold)
                        Text(
                            when (liste.size) {
                                0 -> "Leer"
                                1 -> "1 Einsatz"
                                else -> "${zahlDeutsch(liste.size)} Einsätze"
                            } + " · bleiben $PAPIERKORB_TAGE Tage",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (liste.isNotEmpty()) {
                        TextButton(onClick = { leerenFragen = true }) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Leeren")
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (liste.isEmpty()) {
            LeerZustand(
                icon = Icons.Filled.RestoreFromTrash,
                titel = "Der Papierkorb ist leer",
                text = "Gelöschte Einsätze bleiben hier $PAPIERKORB_TAGE Tage. In dieser Zeit lassen sie sich mit einem Tipp zurückholen.",
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(liste, key = { it.einsatz.id + "-" + it.geloescht }) { g ->
                val e = g.einsatz
                val rest = g.restTage(jetzt)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(),
                ) {
                    Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "#${e.nummer} · ${datumDeutsch(e.datum)}" + if (e.alarmzeit.isNotBlank()) " · ${e.alarmzeit}" else "",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            e.stichwort.ifBlank { "Kein Stichwort" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "Gelöscht am ${zeitpunktDeutsch(g.geloescht)} · " +
                                when (rest) {
                                    0 -> "wird gleich endgültig gelöscht"
                                    1 -> "noch 1 Tag"
                                    else -> "noch $rest Tage"
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (rest <= 3) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { endgueltig = e }) {
                                Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Endgültig löschen")
                            }
                            TextButton(onClick = { vm.zurueckholen(setOf(e.id)) }) {
                                Icon(Icons.Filled.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Zurückholen")
                            }
                        }
                    }
                }
            }
        }
    }

    if (leerenFragen) {
        BestaetigenDialog(
            titel = "Papierkorb leeren?",
            text = "${if (liste.size == 1) "Der Einsatz wird" else "Alle ${zahlDeutsch(liste.size)} Einsätze werden"} endgültig gelöscht. " +
                "Das lässt sich nicht rückgängig machen.",
            bestaetigen = "Endgültig löschen",
            gefaehrlich = true,
            onOk = {
                leerenFragen = false
                vm.papierkorbLeeren()
            },
            onAbbrechen = { leerenFragen = false },
        )
    }
    endgueltig?.let { e ->
        BestaetigenDialog(
            titel = "Einsatz ${e.nummer} endgültig löschen?",
            text = "Das lässt sich nicht rückgängig machen.",
            bestaetigen = "Endgültig löschen",
            gefaehrlich = true,
            onOk = {
                endgueltig = null
                vm.endgueltigLoeschen(e.id)
            },
            onAbbrechen = { endgueltig = null },
        )
    }
}

// ------------------------------------------------------------------ Daten-Check

/**
 * Prüft alle Einsätze: doppelte, unmögliche Zeiten, fehlendes Datum, Unvollständiges,
 * abweichende Schreibweisen und Werte, die nicht in den Stammdaten stehen – je mit einem Knopf zum Beheben.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatenCheckSeite(
    vm: AppViewModel,
    daten: AppDaten,
    snackbar: SnackbarHostState,
    onZurueck: () -> Unit,
    /** Zeigt die unvollständigen Einsätze in der Einsatzliste (mit Filter). */
    onUnvollstaendigeZeigen: () -> Unit,
) {
    val heute = heute()
    val pruefung = rememberBerechnung(daten, daten.einsaetze.size > HINTERGRUND_AB) { datenPruefen(daten, heute) }

    ZurueckTaste { onZurueck() }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onZurueck) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                },
                title = {
                    Column {
                        Text("Daten-Check", fontWeight = FontWeight.SemiBold)
                        Text(
                            when {
                                pruefung == null -> "Wird geprüft …"
                                pruefung.allesGut -> "${zahlDeutsch(daten.einsaetze.size)} Einsätze geprüft · alles in Ordnung"
                                else -> "${zahlDeutsch(daten.einsaetze.size)} Einsätze geprüft · ${zahlDeutsch(pruefung.anzahl)} Hinweise"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when {
            pruefung == null -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            pruefung.allesGut -> LeerZustand(
                icon = Icons.Filled.CheckCircle,
                titel = "Alles in Ordnung",
                text = "Keine doppelten Einsätze, keine auffälligen Zeiten, alles einheitlich geschrieben und in den Stammdaten.",
                modifier = Modifier.padding(padding),
            )
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                checkAbschnitte(pruefung, vm, onUnvollstaendigeZeigen)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.checkAbschnitte(
    p: Pruefung,
    vm: AppViewModel,
    onUnvollstaendigeZeigen: () -> Unit,
) {
    if (p.doppelte.isNotEmpty()) {
        val ueberzaehlig = p.doppelte.sumOf { it.size - 1 }
        item(key = "doppelt") {
            CheckKarte(
                icon = Icons.Filled.ContentCopy,
                titel = if (ueberzaehlig == 1) "1 Einsatz doppelt" else "${zahlDeutsch(ueberzaehlig)} Einsätze doppelt",
                text = "Gleicher Tag mit gleicher Nummer oder Alarmzeit. Der vollständigste bleibt, die anderen kommen in den Papierkorb.",
                knopf = "Doppelte entfernen",
                onKnopf = vm::doppelteEntfernen,
            ) {
                p.doppelte.take(MAX_ZEILEN).forEach { gruppe ->
                    val e = gruppe.first()
                    CheckZeile("#${e.nummer} · ${datumDeutsch(e.datum)}", "${gruppe.size}× vorhanden") { vm.bearbeiten(e.id) }
                }
                MehrZeile(p.doppelte.size)
            }
        }
    }
    if (p.zeiten.isNotEmpty()) {
        item(key = "zeiten") {
            CheckKarte(
                icon = Icons.Filled.Schedule,
                titel = if (p.zeiten.size == 1) "1 auffällige Zeit" else "${zahlDeutsch(p.zeiten.size)} auffällige Zeiten",
                text = "Zum Beispiel ein Tippfehler bei der Uhrzeit. Antippen öffnet den Einsatz.",
            ) { AuffaelligListe(p.zeiten, vm) }
        }
    }
    if (p.datum.isNotEmpty()) {
        item(key = "datum") {
            CheckKarte(
                icon = Icons.Filled.Event,
                titel = if (p.datum.size == 1) "1 Einsatz mit Datumsfehler" else "${zahlDeutsch(p.datum.size)} Einsätze mit Datumsfehler",
                text = "Datum fehlt, ist ungültig oder liegt in der Zukunft. Antippen öffnet den Einsatz.",
            ) { AuffaelligListe(p.datum, vm) }
        }
    }
    if (p.unvollstaendig.isNotEmpty()) {
        item(key = "unvollstaendig") {
            CheckKarte(
                icon = Icons.Filled.PendingActions,
                titel = if (p.unvollstaendig.size == 1) "1 unvollständiger Einsatz" else "${zahlDeutsch(p.unvollstaendig.size)} unvollständige Einsätze",
                text = "Es fehlen Angaben wie Alarmierung, Einsatzart oder Zeiten.",
                knopf = "In der Liste zeigen",
                onKnopf = onUnvollstaendigeZeigen,
            ) {
                p.unvollstaendig.take(MAX_ZEILEN).forEach { e ->
                    CheckZeile(
                        "#${e.nummer} · ${datumDeutsch(e.datum)}" + if (e.stichwort.isNotBlank()) " · ${e.stichwort}" else "",
                        "Fehlt: " + aufzaehlung(e.fehlendeAngaben()),
                    ) { vm.bearbeiten(e.id) }
                }
                MehrZeile(p.unvollstaendig.size)
            }
        }
    }
    if (p.schreibweisen.isNotEmpty()) {
        val n = p.schreibweisen.sumOf { it.anzahl }
        item(key = "schreibweisen") {
            CheckKarte(
                icon = Icons.Filled.Spellcheck,
                titel = if (n == 1) "1 Eintrag anders geschrieben" else "${zahlDeutsch(n)} Einträge anders geschrieben",
                text = "Werte, die sich nur in Groß-/Kleinschreibung oder Leerzeichen von den Stammdaten unterscheiden. " +
                    "Angleichen macht die Statistik genauer.",
                knopf = "Alle angleichen",
                onKnopf = vm::schreibweisenAngleichen,
            ) {
                p.schreibweisen.take(MAX_ZEILEN).forEach { s ->
                    CheckZeile("„${s.von}“ → „${s.nach}“", "${s.feld.titel} · ${s.anzahl}×")
                }
                MehrZeile(p.schreibweisen.size)
            }
        }
    }
    if (p.unbekannt.isNotEmpty()) {
        val n = p.unbekannt.sumOf { it.werte.size }
        item(key = "unbekannt") {
            CheckKarte(
                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                titel = if (n == 1) "1 Wert nicht in den Stammdaten" else "${zahlDeutsch(n)} Werte nicht in den Stammdaten",
                text = "Kommen in Einsätzen vor, stehen aber in keiner Liste. Aufnehmen macht sie bei neuen Einsätzen auswählbar.",
                knopf = "In Stammdaten aufnehmen",
                onKnopf = vm::unbekannteAufnehmen,
            ) {
                p.unbekannt.forEach { u ->
                    CheckZeile(u.feld.titel, u.werte.take(8).joinToString(", ") + if (u.werte.size > 8) " …" else "")
                }
            }
        }
    }
}

private const val MAX_ZEILEN = 6

@Composable
private fun AuffaelligListe(liste: List<Auffaellig>, vm: AppViewModel) {
    liste.take(MAX_ZEILEN).forEach { a ->
        CheckZeile("#${a.einsatz.nummer} · ${datumDeutsch(a.einsatz.datum).ifBlank { "ohne Datum" }}", a.grund) { vm.bearbeiten(a.einsatz.id) }
    }
    MehrZeile(liste.size)
}

@Composable
private fun MehrZeile(gesamt: Int) {
    if (gesamt > MAX_ZEILEN) {
        Text(
            "… und ${zahlDeutsch(gesamt - MAX_ZEILEN)} weitere",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun CheckKarte(
    icon: ImageVector,
    titel: String,
    text: String,
    knopf: String? = null,
    onKnopf: () -> Unit = {},
    zeilen: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(
                    titel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            zeilen()
            if (knopf != null) {
                FilledTonalButton(
                    onClick = onKnopf,
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                        .fillMaxWidth(),
                ) { Text(knopf) }
            }
        }
    }
}

@Composable
private fun CheckZeile(titel: String, text: String, onClick: (() -> Unit)? = null) {
    Column(
        Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClickLabel = "Einsatz öffnen", onClick = onClick) else it }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(titel, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

// ------------------------------------------------------------------ Passwort

/** Passwortfeld mit Auge zum Anzeigen. */
@Composable
private fun PasswortFeld(
    wert: String,
    onAendern: (String) -> Unit,
    label: String,
    fehler: Boolean = false,
    letztes: Boolean = false,
    onFertig: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var zeigen by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = wert,
        onValueChange = onAendern,
        label = { Text(label) },
        singleLine = true,
        isError = fehler,
        visualTransformation = if (zeigen) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = if (letztes) ImeAction.Done else ImeAction.Next,
            autoCorrectEnabled = false,
        ),
        keyboardActions = KeyboardActions(onDone = { onFertig() }),
        trailingIcon = {
            IconButton(onClick = { zeigen = !zeigen }) {
                Icon(
                    if (zeigen) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (zeigen) "Passwort verbergen" else "Passwort anzeigen",
                )
            }
        },
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * Backup-Passwort setzen oder ändern. [onOk] liefert eine Fehlermeldung oder null (dann schließt
 * der Aufrufer den Dialog).
 */
@Composable
fun BackupPasswortDialog(aendern: Boolean, onOk: (String, String) -> String?, onAbbrechen: () -> Unit) {
    var passwort by remember { mutableStateOf("") }
    var wiederholung by remember { mutableStateOf("") }
    var fehler by remember { mutableStateOf<String?>(null) }
    val fokus = remember { FocusRequester() }
    val bestaetigen = { fehler = onOk(passwort, wiederholung) }
    AlertDialog(
        onDismissRequest = onAbbrechen,
        icon = { Icon(Icons.Filled.Lock, contentDescription = null) },
        title = { Text(if (aendern) "Backup-Passwort ändern" else "Backups mit Passwort") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Gespeicherte und automatische Backups werden mit AES-256 verschlüsselt. " +
                        "Die App merkt sich das Passwort nicht selbst, sondern nur einen daraus berechneten Schlüssel.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Wichtig: Ohne das Passwort lässt sich ein solches Backup nicht öffnen – auch nicht auf einem neuen Handy. Bitte gut merken.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                PasswortFeld(
                    passwort,
                    { passwort = it; fehler = null },
                    "Passwort (mind. ${Verschluesselung.MINDESTLAENGE} Zeichen)",
                    fehler = fehler != null,
                    modifier = Modifier.focusRequester(fokus),
                )
                PasswortFeld(
                    wiederholung,
                    { wiederholung = it; fehler = null },
                    "Passwort wiederholen",
                    fehler = fehler != null,
                    letztes = true,
                    onFertig = bestaetigen,
                )
                fehler?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = bestaetigen) { Text(if (aendern) "Ändern" else "Einschalten") } },
        dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(150)
        runCatching { fokus.requestFocus() }
    }
}

/** Abfrage beim Öffnen einer verschlüsselten Datei (Backup oder Einsätze). */
@Composable
fun PasswortAbfrageDialog(abfrage: PasswortAbfrage, arbeitet: Boolean, onOk: (String) -> Unit, onAbbrechen: () -> Unit) {
    var passwort by remember { mutableStateOf("") }
    val fokus = remember { FocusRequester() }
    val oeffnen = { if (passwort.isNotEmpty() && !arbeitet) onOk(passwort) }
    AlertDialog(
        onDismissRequest = { if (!arbeitet) onAbbrechen() },
        icon = { Icon(Icons.Filled.Lock, contentDescription = null) },
        title = { Text("Passwort eingeben") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Diese Datei ist mit einem Passwort geschützt.", style = MaterialTheme.typography.bodyMedium)
                PasswortFeld(
                    passwort,
                    { passwort = it },
                    "Passwort",
                    fehler = abfrage.fehler != null,
                    letztes = true,
                    onFertig = oeffnen,
                    modifier = Modifier.focusRequester(fokus),
                )
                abfrage.fehler?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (arbeitet) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = oeffnen, enabled = passwort.isNotEmpty() && !arbeitet) { Text("Öffnen") } },
        dismissButton = { TextButton(onClick = onAbbrechen, enabled = !arbeitet) { Text("Abbrechen") } },
    )
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(150)
        runCatching { fokus.requestFocus() }
    }
}
