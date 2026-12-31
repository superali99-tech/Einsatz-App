package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.logik.DienstAuswertung
import de.firstresponder.einsatzstatistik.logik.MONATE
import de.firstresponder.einsatzstatistik.logik.WOCHENTAGE_KURZ
import de.firstresponder.einsatzstatistik.logik.alsDeutsch
import de.firstresponder.einsatzstatistik.logik.alsIsoMinute
import de.firstresponder.einsatzstatistik.logik.alsText
import de.firstresponder.einsatzstatistik.logik.beginnZeit
import de.firstresponder.einsatzstatistik.logik.dauerMin
import de.firstresponder.einsatzstatistik.logik.dauerText
import de.firstresponder.einsatzstatistik.logik.dienstAuswertung
import de.firstresponder.einsatzstatistik.logik.endeZeit
import de.firstresponder.einsatzstatistik.logik.jetztLokal
import de.firstresponder.einsatzstatistik.logik.monatNummer
import de.firstresponder.einsatzstatistik.logik.plusMinuten
import de.firstresponder.einsatzstatistik.logik.plusTage
import de.firstresponder.einsatzstatistik.logik.stundenText
import de.firstresponder.einsatzstatistik.logik.umfasst
import de.firstresponder.einsatzstatistik.logik.wochentagNummer
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

/** Offener Dialog: neuer oder vorhandener Dienst. */
private class DienstBearbeitung(val dienst: Dienst, val neu: Boolean)

/** Jetzt, alle 30 Sekunden aufgefrischt (für laufende Dienste). */
@Composable
internal fun jetztLaufend(): LocalDateTime {
    val jetzt by produceState(jetztLokal()) {
        while (true) {
            delay(30_000)
            value = jetztLokal()
        }
    }
    return jetzt
}

/** Seite „Dienste & Stunden“: Dienst beginnen/beenden, nachtragen, Stunden im Jahr. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DiensteSeite(vm: AppViewModel, daten: AppDaten, snackbar: SnackbarHostState, onZurueck: () -> Unit) {
    var dialog by remember { mutableStateOf<DienstBearbeitung?>(null) }
    val jetzt = jetztLaufend()
    val jahr = jetzt.year
    val auswertung = remember(daten.dienste, daten.einsaetze, jetzt) { dienstAuswertung(daten, jahr, jetzt) }
    val sortiert = remember(daten.dienste) { daten.dienste.sortedByDescending { it.beginn } }
    val gruppen = remember(sortiert) {
        sortiert.groupBy { d -> d.beginnZeit()?.let { "${MONATE[it.date.monatNummer - 1]} ${it.year}" } ?: "Ohne Datum" }
    }
    val laufend = daten.laufenderDienst

    ZurueckTaste(aktiv = dialog == null) { onZurueck() }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onZurueck) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                },
                title = {
                    Column {
                        Text("Dienste & Stunden", fontWeight = FontWeight.SemiBold)
                        Text(
                            "${auswertung.anzahl} ${if (auswertung.anzahl == 1) "Dienst" else "Dienste"} · " +
                                "${stundenText(auswertung.minuten)} Stunden in $jahr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (laufend == null) {
                ExtendedFloatingActionButton(
                    onClick = { dialog = DienstBearbeitung(vm.dienstVorschlag(), neu = true) },
                    icon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                    text = { Text("Dienst beginnen") },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (laufend != null) {
                item(key = "laufend") {
                    DienstLaeuftKarte(
                        d = laufend,
                        onBeenden = vm::dienstBeenden,
                        onOeffnen = { dialog = DienstBearbeitung(laufend, neu = false) },
                    )
                }
            }
            item(key = "jahr") { DienstJahrKarte(auswertung, jahr) }
            item(key = "nachtragen") {
                OutlinedButton(
                    onClick = {
                        val v = vm.dienstVorschlag()
                        val ende = jetzt.plusMinuten(-jetzt.minute.toLong())
                        dialog = DienstBearbeitung(
                            v.copy(beginn = ende.plusMinuten(-12 * 60L).alsIsoMinute(), ende = ende.alsIsoMinute()),
                            neu = true,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Vergangenen Dienst nachtragen")
                }
            }
            if (sortiert.isEmpty()) {
                item(key = "leer") {
                    LeerZustand(
                        icon = Icons.Filled.WorkHistory,
                        titel = "Noch keine Dienste",
                        text = "Mit „Dienst beginnen“ läuft die Zeit mit. Fahrzeug und Besatzung des Dienstes " +
                            "werden bei neuen Einsätzen gleich eingetragen.",
                    )
                }
            }
            gruppen.forEach { (monat, liste) ->
                stickyHeader(key = "kopf-$monat") {
                    val minuten = liste.sumOf { it.dauerMin(jetzt) ?: 0L }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(top = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            monat,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${liste.size} ${if (liste.size == 1) "Dienst" else "Dienste"} · ${stundenText(minuten)} h",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(liste, key = { it.id }) { d ->
                    DienstZeile(d, daten, jetzt, Modifier.animateItem()) { dialog = DienstBearbeitung(d, neu = false) }
                }
            }
        }
    }

    dialog?.let { b ->
        DienstDialog(
            dienst = b.dienst,
            neu = b.neu,
            daten = daten,
            onSpeichern = { d -> vm.dienstSpeichern(d).also { if (it == null) dialog = null } },
            onLoeschen = if (b.neu) null else ({ vm.dienstLoeschen(b.dienst.id); dialog = null }),
            onAbbrechen = { dialog = null },
        )
    }
}

/** „Dienst läuft · 3 h 20 min“ – auf der Dienste-Seite und über der Einsatzliste. */
@Composable
fun DienstLaeuftKarte(d: Dienst, onBeenden: () -> Unit, onOeffnen: () -> Unit, modifier: Modifier = Modifier) {
    val jetzt = jetztLaufend()
    val farbe = MaterialTheme.colorScheme.onSecondaryContainer
    Card(
        onClick = onOeffnen,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.WorkHistory, contentDescription = null, tint = farbe, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Dienst läuft · ${dauerText(d.dauerMin(jetzt))}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = farbe,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val seit = d.beginnZeit()?.let { "seit ${LocalTime(it.hour, it.minute).alsText()}" }
                Text(
                    listOfNotNull(seit, d.fahrzeug.ifBlank { null }, d.besatzung.takeIf { it.isNotEmpty() }?.joinToString(", "))
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = farbe.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onBeenden) { Text("Beenden") }
        }
    }
}

@Composable
private fun DienstJahrKarte(a: DienstAuswertung, jahr: Int) {
    AbschnittKarte("Jahr $jahr", icon = Icons.Filled.WorkHistory, untertitel = "Laufende Dienste zählen bis jetzt") {
        KennzahlRaster(
            listOf(
                Triple("Stunden", stundenText(a.minuten), null),
                Triple("Dienste", a.anzahl.toString(), null),
                Triple("Ø Dauer", dauerText(a.mittelMin), null),
                Triple("Längster Dienst", dauerText(a.laengsterMin), null),
                Triple("Einsätze im Dienst", a.einsaetzeImDienst.toString(), "von ${a.einsaetzeImDienst + a.einsaetzeAusserhalb} im Jahr"),
                Triple("Einsätze je 24 h Dienst", a.einsaetzeJe24h?.let { zahlDeutsch(it, 1) } ?: "–", null),
            ),
        )
    }
}

@Composable
private fun DienstZeile(d: Dienst, daten: AppDaten, jetzt: LocalDateTime, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val einsaetze = remember(d, daten.einsaetze, jetzt) { daten.einsaetze.count { it.nummer.isNotBlank() && d.umfasst(it, jetzt) } }
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    dienstZeitraum(d),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    dauerText(d.dauerMin(jetzt)),
                    style = MaterialTheme.typography.labelLarge,
                    color = LocalBerechnetFarbe.current,
                )
            }
            Text(
                d.fahrzeug.ifBlank { "Ohne Fahrzeug" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (d.fahrzeug.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                listOfNotNull(
                    d.besatzung.takeIf { it.isNotEmpty() }?.joinToString(", "),
                    if (einsaetze == 1) "1 Einsatz" else "$einsaetze Einsätze",
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (d.notiz.isNotBlank()) {
                Text(
                    d.notiz,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** „Sa 05.12.2026 · 08:00–16:00“, „Sa 05.12. 18:00 – So 06.12. 06:00“ oder „Seit Sa 05.12.2026, 18:00 Uhr“. */
internal fun dienstZeitraum(d: Dienst): String {
    val a = d.beginnZeit() ?: return d.beginn
    val tagA = WOCHENTAGE_KURZ[a.date.wochentagNummer - 1]
    val zeitA = LocalTime(a.hour, a.minute).alsText()
    val b = d.endeZeit() ?: return "Seit $tagA ${a.date.alsDeutsch()}, $zeitA Uhr"
    val zeitB = LocalTime(b.hour, b.minute).alsText()
    return if (a.date == b.date) {
        "$tagA ${a.date.alsDeutsch()} · $zeitA–$zeitB"
    } else {
        "$tagA ${a.date.alsDeutsch().take(6)} $zeitA – ${WOCHENTAGE_KURZ[b.date.wochentagNummer - 1]} ${b.date.alsDeutsch().take(6)} $zeitB"
    }
}

/** Was im Dienst-Dialog gerade gewählt wird. */
private enum class DienstWahl { BEGINN_DATUM, BEGINN_ZEIT, ENDE_DATUM, ENDE_ZEIT, FAHRZEUG }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DienstDialog(
    dienst: Dienst,
    neu: Boolean,
    daten: AppDaten,
    onSpeichern: (Dienst) -> String?,
    onLoeschen: (() -> Unit)?,
    onAbbrechen: () -> Unit,
) {
    val start = remember(dienst.id) { dienst.beginnZeit() ?: jetztLokal() }
    val endeStart = remember(dienst.id) { dienst.endeZeit() ?: jetztLokal() }
    var beginnDatum by remember(dienst.id) { mutableStateOf(start.date) }
    var beginnZeit by remember(dienst.id) { mutableStateOf(LocalTime(start.hour, start.minute)) }
    var laeuft by remember(dienst.id) { mutableStateOf(dienst.laeuft) }
    var endeDatum by remember(dienst.id) { mutableStateOf(endeStart.date) }
    var endeZeit by remember(dienst.id) { mutableStateOf(LocalTime(endeStart.hour, endeStart.minute)) }
    var fahrzeug by remember(dienst.id) { mutableStateOf(dienst.fahrzeug) }
    var besatzung by remember(dienst.id) { mutableStateOf(dienst.besatzung) }
    var notiz by remember(dienst.id) { mutableStateOf(dienst.notiz) }
    var fehler by remember { mutableStateOf<String?>(null) }
    var wahl by remember { mutableStateOf<DienstWahl?>(null) }
    var loeschenFragen by remember { mutableStateOf(false) }
    val andererLaeuft = daten.dienste.any { it.laeuft && it.id != dienst.id }
    val namen = remember(daten.besatzung, besatzung) {
        daten.besatzung.map { it.name } + besatzung.filter { n -> daten.besatzung.none { it.name == n } }
    }

    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = {
            Text(
                when {
                    neu && laeuft -> "Dienst beginnen"
                    neu -> "Dienst nachtragen"
                    else -> "Dienst bearbeiten"
                },
            )
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Beginn", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KlickFeld(
                        label = "Datum",
                        wert = beginnDatum.alsDeutsch(),
                        onClick = { wahl = DienstWahl.BEGINN_DATUM },
                        modifier = Modifier.weight(1.4f),
                    )
                    KlickFeld(
                        label = "Uhrzeit",
                        wert = beginnZeit.alsText(),
                        onClick = { wahl = DienstWahl.BEGINN_ZEIT },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (!andererLaeuft || laeuft) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Dienst läuft noch", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Ausschalten, um das Ende einzutragen",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = laeuft, onCheckedChange = { laeuft = it; fehler = null })
                    }
                }
                if (!laeuft) {
                    Text("Ende", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KlickFeld(
                            label = "Datum",
                            wert = endeDatum.alsDeutsch(),
                            onClick = { wahl = DienstWahl.ENDE_DATUM },
                            modifier = Modifier.weight(1.4f),
                        )
                        KlickFeld(
                            label = "Uhrzeit",
                            wert = endeZeit.alsText(),
                            onClick = { wahl = DienstWahl.ENDE_ZEIT },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                KlickFeld(
                    label = "Fahrzeug",
                    wert = fahrzeug,
                    onClick = { wahl = DienstWahl.FAHRZEUG },
                    trailing = if (fahrzeug.isBlank()) null else ({
                        IconButton(onClick = { fahrzeug = "" }) { Icon(Icons.Filled.Close, contentDescription = "Leeren") }
                    }),
                )
                Text("Besatzung", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (namen.isEmpty()) {
                    Text(
                        "Noch keine Personen – sie werden unter „Stammdaten“ › „Besatzung“ gepflegt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        namen.forEach { name ->
                            val an = name in besatzung
                            FilterChip(
                                selected = an,
                                onClick = { besatzung = if (an) besatzung - name else besatzung + name },
                                label = { Text(name) },
                                leadingIcon = if (an) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = notiz,
                    onValueChange = { notiz = it.take(500) },
                    label = { Text("Notiz (optional)") },
                    supportingText = { Text("Keine Patientendaten.") },
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                fehler?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
                if (onLoeschen != null) {
                    TextButton(onClick = { loeschenFragen = true }) {
                        Text("Dienst löschen", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val d = dienst.copy(
                    beginn = LocalDateTime(beginnDatum, beginnZeit).alsIsoMinute(),
                    ende = if (laeuft) "" else LocalDateTime(endeDatum, endeZeit).alsIsoMinute(),
                    fahrzeug = fahrzeug,
                    besatzung = besatzung,
                    notiz = notiz,
                )
                fehler = onSpeichern(d)
            }) { Text(if (neu && laeuft) "Beginnen" else "Speichern") }
        },
        dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )

    when (wahl) {
        DienstWahl.BEGINN_DATUM -> DatumDialog(
            initial = beginnDatum,
            onOk = { beginnDatum = it; fehler = null; wahl = null },
            onAbbrechen = { wahl = null },
        )
        DienstWahl.BEGINN_ZEIT -> ZeitDialog(
            titel = "Beginn",
            initial = beginnZeit,
            onOk = { beginnZeit = it; fehler = null; wahl = null },
            onAbbrechen = { wahl = null },
        )
        DienstWahl.ENDE_DATUM -> DatumDialog(
            initial = endeDatum,
            onOk = { endeDatum = it; fehler = null; wahl = null },
            onAbbrechen = { wahl = null },
        )
        DienstWahl.ENDE_ZEIT -> ZeitDialog(
            titel = "Ende",
            initial = endeZeit,
            onOk = { t ->
                endeZeit = t
                // Nachtdienst: Ende am selben Tag vor dem Beginn → am nächsten Morgen.
                if (endeDatum == beginnDatum && t < beginnZeit) endeDatum = beginnDatum.plusTage(1)
                fehler = null
                wahl = null
            },
            onAbbrechen = { wahl = null },
        )
        DienstWahl.FAHRZEUG -> ListenAuswahlDialog(
            titel = "Fahrzeug",
            optionen = daten.liste(ListenTyp.DRK),
            gewaehlt = fahrzeug,
            onWahl = { fahrzeug = it; wahl = null },
            onAbbrechen = { wahl = null },
        )
        null -> Unit
    }
    if (loeschenFragen) {
        BestaetigenDialog(
            titel = "Dienst löschen?",
            text = "Der Dienst (${dienstZeitraum(dienst)}) wird gelöscht. Die Einsätze bleiben erhalten.",
            bestaetigen = "Löschen",
            gefaehrlich = true,
            onOk = { loeschenFragen = false; onLoeschen?.invoke() },
            onAbbrechen = { loeschenFragen = false },
        )
    }
}
