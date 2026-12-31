package de.firstresponder.einsatzstatistik.ui

import de.firstresponder.einsatzstatistik.logik.heute
import de.firstresponder.einsatzstatistik.logik.neujahrsGruss
import androidx.compose.animation.AnimatedContent
import de.firstresponder.einsatzstatistik.ZUSTIMMUNG_FEHLT
import de.firstresponder.einsatzstatistik.RechtsSeite
import androidx.compose.material3.Checkbox
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.ListenStart
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einladung
import de.firstresponder.einsatzstatistik.data.EinladungsCode
import de.firstresponder.einsatzstatistik.data.Konto
import de.firstresponder.einsatzstatistik.data.KontoRegeln
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.plattform.KANN_APP_MITSENDEN
import de.firstresponder.einsatzstatistik.plattform.Teilen
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste
import de.firstresponder.einsatzstatistik.plattform.rememberDateiOeffnen
import de.firstresponder.einsatzstatistik.plattform.rememberTeilen

// ====================================================================== Ladebildschirm

/** Kurzer Startbildschirm, solange die Daten geladen werden (meist nur einen Augenblick). */
@Composable
fun LadeBildschirm(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        val festlich = LocalFestlich.current
        if (festlich) Feuerwerk(Modifier.fillMaxWidth().height(320.dp).align(Alignment.TopCenter), einmalig = false)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            EinsatzLogo(
                stern = MaterialTheme.colorScheme.primary,
                hintergrund = MaterialTheme.colorScheme.background,
                modifier = Modifier.size(132.dp),
            )
            Text(
                "Einsatz-App",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (festlich) {
                neujahrsGruss(heute())?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(20.dp))
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        }
    }
}

// ====================================================================== Registrieren & Anmelden

private enum class KontoSeite { WILLKOMMEN, REGISTRIEREN, ANMELDEN }

/**
 * Willkommen, Registrieren und Anmelden – alles nur auf diesem Handy, ohne Internet.
 * [startSeite] ("registrieren"/"anmelden") und [vorbelegt] sind für Vorschaubilder gedacht.
 */
@Composable
fun AnmeldeBereich(vm: AppViewModel, snackbar: SnackbarHostState, startSeite: String? = null, vorbelegt: Konto? = null) {
    var seite by rememberSaveable {
        mutableStateOf(
            when {
                startSeite == "registrieren" -> KontoSeite.REGISTRIEREN
                startSeite == "anmelden" || vm.konto != null -> KontoSeite.ANMELDEN
                else -> KontoSeite.WILLKOMMEN
            },
        )
    }
    ZurueckTaste(aktiv = seite != KontoSeite.WILLKOMMEN) {
        vm.codeAusblenden()
        seite = KontoSeite.WILLKOMMEN
    }
    AnimatedContent(
        targetState = seite,
        transitionSpec = { seitenWechsel() },
        label = "KontoSeite",
    ) { s ->
        when (s) {
            KontoSeite.WILLKOMMEN -> Willkommen(
                onRegistrieren = { seite = KontoSeite.REGISTRIEREN },
                onAnmelden = { seite = KontoSeite.ANMELDEN },
                onLesen = vm::rechtsSeiteOeffnen,
            )
            KontoSeite.REGISTRIEREN -> Registrieren(vm, snackbar, vorbelegt, onZurueck = {
                vm.codeAusblenden()
                seite = KontoSeite.WILLKOMMEN
            })
            KontoSeite.ANMELDEN -> Anmelden(
                vm,
                snackbar,
                vorbelegt,
                onZurueck = {
                    vm.codeAusblenden()
                    seite = KontoSeite.WILLKOMMEN
                },
                onRegistrieren = {
                    vm.codeAusblenden()
                    seite = KontoSeite.REGISTRIEREN
                },
            )
        }
    }
}

@Composable
private fun Willkommen(onRegistrieren: () -> Unit, onAnmelden: () -> Unit, onLesen: (RechtsSeite) -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            EinsatzLogo(
                stern = MaterialTheme.colorScheme.primary,
                hintergrund = MaterialTheme.colorScheme.background,
                modifier = Modifier.size(120.dp),
            )
            Text(
                "Einsatz-App",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                "First Responder · Einsatzstatistik",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(Modifier.height(4.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Vorteil(Icons.Filled.CloudOff, "Funktioniert ohne Internet", "Einsätze erfassen und auswerten – auch im Funkloch.")
                    Vorteil(Icons.Filled.Lock, "Alles bleibt auf deinem Handy", "Die App lädt Konto und Einsätze nirgendwohin hoch.")
                    Vorteil(Icons.Filled.GroupAdd, "Kollegen einladen", "Deine Fahrzeuge, Orte und Stichwörter mit einem Fingertipp teilen.")
                }
            }
            Spacer(Modifier.height(4.dp))
            Button(onClick = onRegistrieren, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Registrieren", style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton(onClick = onAnmelden, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Ich habe schon ein Konto – Anmelden")
            }
            RechtsLinks(onLesen)
        }
    }
}

@Composable
private fun Vorteil(icon: ImageVector, titel: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column {
            Text(titel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KontoGeruest(
    titel: String,
    untertitel: String,
    snackbar: SnackbarHostState,
    onZurueck: () -> Unit,
    inhalt: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(titel, fontWeight = FontWeight.SemiBold)
                        Text(untertitel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onZurueck) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) { inhalt() }
        }
    }
}

@Composable
private fun Registrieren(vm: AppViewModel, snackbar: SnackbarHostState, vorbelegt: Konto?, onZurueck: () -> Unit) {
    var vorname by rememberSaveable { mutableStateOf(vorbelegt?.vorname.orEmpty()) }
    var nachname by rememberSaveable { mutableStateOf(vorbelegt?.nachname.orEmpty()) }
    var email by rememberSaveable { mutableStateOf(vorbelegt?.email.orEmpty()) }
    var telefon by rememberSaveable { mutableStateOf(vorbelegt?.telefon.orEmpty()) }
    var code by rememberSaveable { mutableStateOf("") }
    var zugestimmt by rememberSaveable { mutableStateOf(vorbelegt != null && vorbelegt.zugestimmt > 0) }
    var fehler by remember { mutableStateOf<String?>(null) }
    val fokus = LocalFocusManager.current
    val codeDa = vm.angezeigterCode != null

    fun senden() {
        fehler = vm.registrierungPruefen(vorname, nachname, email, telefon, zugestimmt) ?: vm.codeSenden(telefon)
        if (fehler == null) code = ""
    }

    KontoGeruest("Registrieren", "Dein Konto bleibt auf diesem Handy", snackbar, onZurueck) {
        CodeHinweis(vm.angezeigterCode, onSchliessen = null)
        Feld("Vorname", vorname, { vorname = it; fehler = null }, Icons.Filled.Person, KeyboardType.Text, ImeAction.Next, gross = true) {
            fokus.moveFocus(FocusDirection.Down)
        }
        Feld("Nachname", nachname, { nachname = it; fehler = null }, Icons.Filled.Badge, KeyboardType.Text, ImeAction.Next, gross = true) {
            fokus.moveFocus(FocusDirection.Down)
        }
        Feld("E-Mail", email, { email = it; fehler = null }, Icons.Filled.Email, KeyboardType.Email, ImeAction.Next) {
            fokus.moveFocus(FocusDirection.Down)
        }
        Feld("Telefonnummer", telefon, { telefon = it; fehler = null }, Icons.Filled.Smartphone, KeyboardType.Phone, ImeAction.Done) {
            fokus.clearFocus()
            if (!codeDa) senden()
        }
        ZustimmungZeile(
            zugestimmt = zugestimmt,
            onAendern = {
                zugestimmt = it
                if (fehler == ZUSTIMMUNG_FEHLT) fehler = null
            },
            onLesen = vm::rechtsSeiteOeffnen,
        )
        FehlerText(fehler)
        if (!codeDa) {
            Button(onClick = { senden() }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Code senden")
            }
            Text(
                "Der Code wird hier in der App angezeigt – es wird keine SMS verschickt.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            CodeFeld(code, { code = it.filter { c -> c.isDigit() }.take(6); fehler = null }) {
                fehler = vm.registrieren(vorname, nachname, email, telefon, code, zugestimmt)
            }
            Button(
                onClick = { fehler = vm.registrieren(vorname, nachname, email, telefon, code, zugestimmt) },
                enabled = code.length == 6,
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text("Registrieren") }
            TextButton(onClick = { senden() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Neuen Code senden")
            }
        }
    }
}

@Composable
private fun Anmelden(vm: AppViewModel, snackbar: SnackbarHostState, vorbelegt: Konto?, onZurueck: () -> Unit, onRegistrieren: () -> Unit) {
    var telefon by rememberSaveable { mutableStateOf(vorbelegt?.telefon.orEmpty()) }
    var code by rememberSaveable { mutableStateOf("") }
    var fehler by remember { mutableStateOf<String?>(null) }
    var unbekannt by remember { mutableStateOf(false) }
    val fokus = LocalFocusManager.current
    val codeDa = vm.angezeigterCode != null
    val konto = vm.konto

    fun senden() {
        unbekannt = false
        fehler = KontoRegeln.telefonPruefen(telefon)
        if (fehler != null) return
        if (!vm.telefonBekannt(telefon)) {
            unbekannt = true
            fehler = if (konto == null) {
                "Auf diesem Handy ist noch niemand registriert."
            } else {
                "Diese Telefonnummer ist auf diesem Handy nicht registriert."
            }
            return
        }
        fehler = vm.codeSenden(telefon)
        code = ""
    }

    KontoGeruest(
        "Anmelden",
        if (konto != null) "Willkommen zurück, ${konto.vorname}" else "Mit deiner Telefonnummer",
        snackbar,
        onZurueck,
    ) {
        CodeHinweis(vm.angezeigterCode, onSchliessen = null)
        Feld("Telefonnummer", telefon, { telefon = it; fehler = null; unbekannt = false }, Icons.Filled.Smartphone, KeyboardType.Phone, ImeAction.Done) {
            fokus.clearFocus()
            if (!codeDa) senden()
        }
        FehlerText(fehler)
        if (unbekannt) {
            OutlinedButton(onClick = onRegistrieren, modifier = Modifier.fillMaxWidth()) { Text("Jetzt registrieren") }
        }
        if (!codeDa) {
            Button(onClick = { senden() }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Code senden")
            }
            Text(
                "Der Code wird hier in der App angezeigt – du brauchst kein Internet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            CodeFeld(code, { code = it.filter { c -> c.isDigit() }.take(6); fehler = null }) {
                fehler = vm.anmelden(telefon, code)
            }
            Button(
                onClick = { fehler = vm.anmelden(telefon, code) },
                enabled = code.length == 6,
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text("Anmelden") }
            TextButton(onClick = { senden() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Neuen Code senden")
            }
        }
    }
}

/** Zeigt den "gesendeten" Code wie eine eingegangene Nachricht an. */
@Composable
private fun CodeHinweis(code: String?, onSchliessen: (() -> Unit)?) {
    AnimatedVisibility(
        visible = code != null,
        enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        val merker = remember { arrayOfNulls<String>(1) }
        if (code != null) merker[0] = code
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Sms, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Einsatz-App · dein Bestätigungscode",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        KontoRegeln.codeAnzeige(merker[0].orEmpty()),
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 4.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        "Gib den Code unten ein.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }
                if (onSchliessen != null) TextButton(onClick = onSchliessen) { Text("OK") }
            }
        }
    }
}

@Composable
private fun Feld(
    titel: String,
    wert: String,
    onWert: (String) -> Unit,
    icon: ImageVector,
    tastatur: KeyboardType,
    ime: ImeAction,
    gross: Boolean = false,
    weiter: () -> Unit,
) {
    OutlinedTextField(
        value = wert,
        onValueChange = onWert,
        label = { Text(titel) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = tastatur,
            imeAction = ime,
            capitalization = if (gross) KeyboardCapitalization.Words else KeyboardCapitalization.None,
            autoCorrectEnabled = false,
        ),
        keyboardActions = KeyboardActions(onAny = { weiter() }),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CodeFeld(code: String, onCode: (String) -> Unit, fertig: () -> Unit) {
    OutlinedTextField(
        value = code,
        onValueChange = onCode,
        label = { Text("Code (6 Ziffern)") },
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineSmall.copy(
            fontFamily = FontFamily.Monospace,
            letterSpacing = 6.sp,
            textAlign = TextAlign.Center,
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (code.length == 6) fertig() }),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun FehlerText(fehler: String?) {
    AnimatedVisibility(visible = fehler != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        val merker = remember { arrayOfNulls<String>(1) }
        if (fehler != null) merker[0] = fehler
        Text(merker[0].orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
}

// ====================================================================== Deine Liste

/** Nach der Registrierung: Womit soll die eigene Liste beginnen? */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListeWaehlenScreen(vm: AppViewModel, snackbar: SnackbarHostState) {
    val oeffnen = rememberDateiOeffnen { vm.dateiPruefen(it) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Deine Liste", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Hallo ${vm.konto?.vorname.orEmpty()}, womit möchtest du starten?",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StartKarte(
                    Icons.AutoMirrored.Filled.NoteAdd,
                    "Eigene, leere Liste",
                    "Du trägst deine Fahrzeuge, Orte, Krankenhäuser und Kollegen selbst ein – ganz alleine.",
                ) { vm.listeStarten(ListenStart.LEER) }
                StartKarte(
                    Icons.Filled.Inventory2,
                    "Mit der Vorlage starten",
                    "Fahrzeuge, Krankenhäuser, Orte und Stichwörter aus der Excel-Vorlage. Du kannst alles ändern.",
                ) { vm.listeStarten(ListenStart.VORLAGE) }
                StartKarte(
                    Icons.Filled.Key,
                    "Einladungscode eingeben",
                    "Ein Kollege hat dir eine Einladung geschickt? Code einfügen – dann hast du seine Liste.",
                ) { vm.einladungsCodeOeffnen() }
                TextButton(onClick = { oeffnen() }) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Einladung als Datei bekommen? Datei öffnen")
                }
                Text(
                    "Alles lässt sich später unter „Stammdaten“ anpassen. Einsätze erfasst jeder für sich.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun StartKarte(icon: ImageVector, titel: String, text: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(14.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(12.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ====================================================================== Einladung

/**
 * „Einladungscode eingeben“: Code oder gleich die ganze Nachricht einfügen (oder abtippen). Zeigt sofort,
 * ob und was erkannt wird; „Weiter“ führt zur Vorschau.
 */
@Composable
fun EinladungsCodeDialog(
    start: String,
    lesen: (String) -> EinladungsCode.Ergebnis,
    onWeiter: (String) -> Unit,
    onAbbrechen: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(start) }
    val ergebnis = remember(text) { lesen(text) }
    val zwischenablage = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onAbbrechen,
        icon = { Icon(Icons.Filled.Key, contentDescription = null) },
        title = { Text("Einladungscode eingeben") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Kopiere die Nachricht mit der Einladung (z. B. in WhatsApp: Nachricht lange drücken → Kopieren) " +
                        "und füge sie hier ein. Der Code allein reicht auch.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Einladungscode oder Nachricht") },
                    placeholder = { Text("EA1…") },
                    minLines = 3,
                    maxLines = 6,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { zwischenablage.getText()?.text?.let { text = it } }) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Aus der Zwischenablage einfügen")
                }
                val hinweis = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                when (ergebnis) {
                    is EinladungsCode.Ergebnis.Gelesen -> Row(hinweis, verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            einladungErkannt(ergebnis.einladung),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    is EinladungsCode.Ergebnis.Fehler -> Text(
                        ergebnis.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = hinweis,
                    )
                    EinladungsCode.Ergebnis.KeinCode -> if (text.isNotBlank()) {
                        Text(
                            "Noch kein Einladungscode erkannt. Er beginnt mit „EA1“.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = hinweis,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onWeiter(text) }, enabled = ergebnis is EinladungsCode.Ergebnis.Gelesen) { Text("Weiter") }
        },
        dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )
}

/** „Einladung von Max erkannt: 39 Fahrzeuge, 5 Orte, 129 Stichwörter, 3 Personen“ */
private fun einladungErkannt(e: Einladung): String {
    val d = e.daten
    fun anzahl(n: Int, eins: String, mehr: String) = if (n == 0) null else "$n ${if (n == 1) eins else mehr}"
    val teile = listOfNotNull(
        anzahl(d.liste(ListenTyp.DRK).size + d.liste(ListenTyp.HLR).size, "Fahrzeug", "Fahrzeuge"),
        anzahl(d.liste(ListenTyp.ORTE).size, "Ort", "Orte"),
        anzahl(d.liste(ListenTyp.KLINIKEN).size, "Krankenhaus", "Krankenhäuser"),
        anzahl(d.liste(ListenTyp.RTH).size, "RTH/ITH", "RTH/ITH"),
        anzahl(d.liste(ListenTyp.ALARMIERUNG).size, "Alarmierungsart", "Alarmierungsarten"),
        anzahl(d.stichworte.size, "Stichwort", "Stichwörter"),
        anzahl(d.besatzung.size, "Person", "Personen"),
    )
    val von = if (e.von.isNotBlank()) "Einladung von ${e.von} erkannt" else "Einladung erkannt"
    return if (teile.isEmpty()) "$von – noch ohne Einträge." else "$von: ${teile.joinToString(", ")}."
}

/** Vorschau einer Einladung: was übernommen wird, und ob ergänzt oder ersetzt wird. */
@Composable
fun EinladungDialog(e: Einladung, aktuell: AppDaten, onUebernehmen: (ersetzen: Boolean) -> Unit, onAbbrechen: () -> Unit) {
    val hatEigene = ListenTyp.entries.any { aktuell.liste(it).isNotEmpty() } || aktuell.stichworte.isNotEmpty() ||
        aktuell.besatzung.isNotEmpty()
    var ersetzen by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onAbbrechen,
        icon = { Icon(Icons.Filled.GroupAdd, contentDescription = null) },
        title = { Text(if (e.von.isNotBlank()) "Einladung von ${e.von}" else "Einladung übernehmen?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Die Einladung enthält:", style = MaterialTheme.typography.bodyMedium)
                ListenTyp.entries.forEach { typ ->
                    val n = e.daten.liste(typ).size
                    if (n > 0) AnzahlZeile(n, typ.titel)
                }
                if (e.daten.stichworte.isNotEmpty()) AnzahlZeile(e.daten.stichworte.size, "Stichwörter")
                if (e.daten.besatzung.isNotEmpty()) AnzahlZeile(e.daten.besatzung.size, "Personen der Besatzung")
                if (hatEigene) {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Auswahl("Zu meiner Liste hinzufügen", "Nur Neues wird ergänzt.", !ersetzen) { ersetzen = false }
                    Auswahl(
                        "Meine Listen ersetzen",
                        if (e.daten.besatzung.isEmpty()) {
                            "Fahrzeuge, Orte, Krankenhäuser und Stichwörter – deine Besatzung bleibt."
                        } else {
                            "Fahrzeuge, Orte, Krankenhäuser, Besatzung und Stichwörter."
                        },
                        ersetzen,
                    ) { ersetzen = true }
                }
                Text(
                    "Deine Einsätze bleiben unverändert. Mit der Einladung werden nie Einsätze geteilt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onUebernehmen(ersetzen) }) { Text("Übernehmen") } },
        dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )
}

@Composable
private fun AnzahlZeile(n: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            n.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.widthIn(min = 36.dp),
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Auswahl(titel: String, text: String, gewaehlt: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = gewaehlt, onClick = onClick, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = gewaehlt, onClick = null)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(titel, style = MaterialTheme.typography.bodyLarge)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ====================================================================== Karten unter "Mehr"

/** Profil mit Abmelden. */
@Composable
fun KontoKarte(vm: AppViewModel) {
    val k = vm.konto ?: return
    var bearbeiten by remember { mutableStateOf(false) }
    var abmeldenFragen by remember { mutableStateOf(false) }
    var loeschenFragen by remember { mutableStateOf(false) }
    AbschnittKarte("Dein Profil", icon = Icons.Filled.Person) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(50)) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Text(
                        (k.vorname.take(1) + k.nachname.take(1)).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(k.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(k.telefon, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(k.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Aktion(Icons.Filled.Edit, "Profil bearbeiten", "Name und E-Mail ändern", aktiv = true) { bearbeiten = true }
        Aktion(
            Icons.AutoMirrored.Filled.Logout,
            "Abmelden",
            "Deine Einsätze bleiben auf dem Handy. Anmelden mit Telefonnummer und Code.",
            aktiv = true,
        ) { abmeldenFragen = true }
        Aktion(
            Icons.Filled.DeleteForever,
            "Konto und alle Daten löschen",
            "Profil, Einsätze, Listen und Einstellungen von diesem Handy entfernen",
            aktiv = true,
            gefahr = true,
        ) { loeschenFragen = true }
    }
    if (bearbeiten) ProfilDialog(vm) { bearbeiten = false }
    if (loeschenFragen) AllesLoeschenDialog(vm) { loeschenFragen = false }
    if (abmeldenFragen) {
        AlertDialog(
            onDismissRequest = { abmeldenFragen = false },
            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
            title = { Text("Abmelden?") },
            text = {
                Text(
                    "Deine Einsätze und Listen bleiben auf diesem Handy gespeichert. Zum Anmelden brauchst du " +
                        "deine Telefonnummer – der Code erscheint dann wieder in der App.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    abmeldenFragen = false
                    vm.abmelden()
                }) { Text("Abmelden") }
            },
            dismissButton = { TextButton(onClick = { abmeldenFragen = false }) { Text("Abbrechen") } },
        )
    }
}

/** Sicherheitsabfrage vor „Konto und alle Daten löschen“. */
@Composable
private fun AllesLoeschenDialog(vm: AppViewModel, onSchliessen: () -> Unit) {
    val anzahl = vm.daten.value.einsaetze.size
    var sicher by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onSchliessen,
        icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Wirklich alles löschen?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Gelöscht werden dein Konto, " + (if (anzahl == 1) "1 Einsatz" else "$anzahl Einsätze") +
                        ", deine Listen, die Besatzung und alle Einstellungen – auf diesem Handy. " +
                        (if (vm.cloud.zugang != null) "Auch dein Konto auf dem Server (Cloud & KI) wird mit allen Daten gelöscht, verbundene KI-Assistenten werden getrennt. " else "") +
                        "Das lässt sich nicht rückgängig machen.",
                )
                Text(
                    "Tipp: Vorher unter „Daten sichern“ ein Backup speichern.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(selected = sicher, role = Role.Checkbox, onClick = { sicher = !sicher }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = sicher, onCheckedChange = null, modifier = Modifier.padding(end = 12.dp))
                    Text("Ja, alles löschen", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSchliessen()
                    vm.allesLoeschen()
                },
                enabled = sicher,
            ) { Text("Endgültig löschen", color = if (sicher) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline) }
        },
        dismissButton = { TextButton(onClick = onSchliessen) { Text("Abbrechen") } },
    )
}

@Composable
private fun ProfilDialog(vm: AppViewModel, onSchliessen: () -> Unit) {
    val k = vm.konto ?: return
    var vorname by remember { mutableStateOf(k.vorname) }
    var nachname by remember { mutableStateOf(k.nachname) }
    var email by remember { mutableStateOf(k.email) }
    var fehler by remember { mutableStateOf<String?>(null) }
    val fokus = LocalFocusManager.current
    AlertDialog(
        onDismissRequest = onSchliessen,
        title = { Text("Profil bearbeiten") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Feld("Vorname", vorname, { vorname = it; fehler = null }, Icons.Filled.Person, KeyboardType.Text, ImeAction.Next, gross = true) {
                    fokus.moveFocus(FocusDirection.Down)
                }
                Feld("Nachname", nachname, { nachname = it; fehler = null }, Icons.Filled.Badge, KeyboardType.Text, ImeAction.Next, gross = true) {
                    fokus.moveFocus(FocusDirection.Down)
                }
                Feld("E-Mail", email, { email = it; fehler = null }, Icons.Filled.Email, KeyboardType.Email, ImeAction.Done) {
                    fokus.clearFocus()
                }
                Text(
                    "Telefonnummer: ${k.telefon} (zum Ändern abmelden und neu registrieren)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FehlerText(fehler)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                fehler = vm.profilSpeichern(vorname, nachname, email)
                if (fehler == null) onSchliessen()
            }) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onSchliessen) { Text("Abbrechen") } },
    )
}

/**
 * Kollegen einladen: eine Nachricht mit Einladungscode (eigene Liste, niemals Einsätze) teilen oder
 * kopieren – und selbst einen Einladungscode eingeben.
 */
@Composable
fun KollegenKarte(vm: AppViewModel, daten: AppDaten) {
    var mitBesatzung by rememberSaveable { mutableStateOf(true) }
    val teilen = rememberTeilen { vm.meldung(it) }
    val zwischenablage = LocalClipboardManager.current
    AbschnittKarte(
        "Kollegen einladen",
        icon = Icons.Filled.Group,
        untertitel = "Deine Liste teilen – Einsätze bleiben privat",
    ) {
        Text(
            "Deine Kollegen bekommen eine Nachricht mit einem Einladungscode. Fügen sie ihn in der Einsatz-App bei " +
                "„Einladungscode eingeben“ ein, haben sie dieselben Fahrzeuge (${daten.liste(ListenTyp.DRK).size + daten.liste(ListenTyp.HLR).size}), " +
                "Orte (${daten.liste(ListenTyp.ORTE).size}), Krankenhäuser (${daten.liste(ListenTyp.KLINIKEN).size}) " +
                "und Stichwörter (${daten.stichworte.size}).",
            style = MaterialTheme.typography.bodyMedium,
        )
        Zeile(
            onClick = { mitBesatzung = !mitBesatzung },
            rechts = { Switch(checked = mitBesatzung, onCheckedChange = { mitBesatzung = it }) },
        ) {
            Text("Besatzung mitsenden", style = MaterialTheme.typography.bodyLarge)
            Text(
                "${daten.besatzung.size} Namen mit Qualifikation",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(
            onClick = {
                teilen(
                    Teilen(
                        betreff = "Einladung zur Einsatz-App",
                        text = vm.einladungsNachricht(mitBesatzung),
                        dateien = emptyList(),
                    ),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Einladung senden")
        }
        OutlinedButton(
            onClick = {
                zwischenablage.setText(AnnotatedString(vm.einladungsNachricht(mitBesatzung)))
                vm.meldung("Einladung kopiert – jetzt im Chat einfügen")
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Einladung kopieren")
        }
        if (KANN_APP_MITSENDEN) {
            OutlinedButton(
                onClick = {
                    teilen(
                        Teilen(
                            betreff = "Einsatz-App für Android",
                            text = "Die Einsatz-App für Android: Datei antippen und installieren. Danach registrieren " +
                                "und bei „Einladungscode eingeben“ die Einladung einfügen.",
                            dateien = emptyList(),
                            appMitsenden = true,
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Android, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("App-Datei (APK) senden")
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        Text("Eine Einladung bekommen?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        FilledTonalButton(onClick = { vm.einladungsCodeOeffnen() }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Key, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Einladungscode eingeben")
        }
        Text(
            "Die Nachricht im Chat lange drücken → Kopieren, dann hier einfügen." +
                (if (KANN_APP_MITSENDEN) " Bietet die Chat-App „Teilen“ an, geht auch: Teilen → Einsatz-App." else "") +
                " Ältere Einladungsdateien öffnest du unter „Daten sichern & austauschen“.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
