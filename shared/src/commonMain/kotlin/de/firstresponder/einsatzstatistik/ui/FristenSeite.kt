package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Nachweis
import de.firstresponder.einsatzstatistik.logik.FristStatus
import de.firstresponder.einsatzstatistik.logik.alsDeutsch
import de.firstresponder.einsatzstatistik.logik.alsIso
import de.firstresponder.einsatzstatistik.logik.datumAus
import de.firstresponder.einsatzstatistik.logik.faellige
import de.firstresponder.einsatzstatistik.logik.fristText
import de.firstresponder.einsatzstatistik.logik.heute
import de.firstresponder.einsatzstatistik.logik.nachFrist
import de.firstresponder.einsatzstatistik.logik.status
import de.firstresponder.einsatzstatistik.logik.stundenImJahr
import de.firstresponder.einsatzstatistik.logik.zahlAusText
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.logik.zahlEingabe
import de.firstresponder.einsatzstatistik.plattform.rememberBenachrichtigungsErlaubnis
import kotlinx.datetime.LocalDate

private val TITEL_VORSCHLAEGE = listOf(
    "Rettungsdienst-Fortbildung", "Reanimationstraining", "Erste-Hilfe-Kurs", "Führerschein-Kontrolle",
    "Betriebsärztliche Untersuchung", "Hygiene-Unterweisung", "Geräteeinweisung",
)

/** Seite „Fortbildungen & Fristen“: Stunden im Jahr und was wann abläuft. */
@Composable
fun FristenSeite(vm: AppViewModel, daten: AppDaten, snackbar: SnackbarHostState, onZurueck: () -> Unit, heute: LocalDate = heute()) {
    var bearbeiten by remember { mutableStateOf<Nachweis?>(null) }
    val liste = remember(daten.nachweise) { daten.nachweise.nachFrist() }
    val faellig = remember(daten.nachweise, heute) { daten.nachweise.faellige(heute).size }
    val erlaubnis = rememberBenachrichtigungsErlaubnis()

    SeitenRahmen(
        titel = "Fortbildungen & Fristen",
        untertitel = when (faellig) {
            0 -> if (liste.isEmpty()) "Stunden sammeln, nichts ablaufen lassen" else "Alles im grünen Bereich"
            1 -> "1 Eintrag braucht deine Aufmerksamkeit"
            else -> "$faellig Einträge brauchen deine Aufmerksamkeit"
        },
        snackbar = snackbar,
        onZurueck = onZurueck,
        zurueckAktiv = bearbeiten == null,
        knopf = {
            ExtendedFloatingActionButton(
                onClick = { bearbeiten = Nachweis(titel = "", datum = heute.alsIso()) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Eintragen") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (liste.isEmpty()) {
                item(key = "leer") {
                    LeerZustand(
                        icon = Icons.Filled.School,
                        titel = "Noch nichts eingetragen",
                        text = "Trage Fortbildungen mit Stunden ein und alles, was abläuft – z. B. Führerschein-Kontrolle " +
                            "oder Untersuchungen. Die App erinnert dich rechtzeitig.",
                    )
                }
            } else {
                item(key = "stunden") {
                    AbschnittKarte("Fortbildungsstunden", icon = Icons.Filled.School) {
                        KennzahlRaster(
                            listOf(
                                Triple("${heute.year}", "${zahlDeutsch(daten.nachweise.stundenImJahr(heute.year), 1)} h", null),
                                Triple("${heute.year - 1}", "${zahlDeutsch(daten.nachweise.stundenImJahr(heute.year - 1), 1)} h", null),
                            ),
                        )
                    }
                }
            }
            if (!erlaubnis.erlaubt && liste.any { it.gueltigBis.isNotBlank() && it.erinnerungTage >= 0 }) {
                item(key = "erlaubnis") {
                    AbschnittKarte(
                        "Erinnerungen sind aus",
                        icon = Icons.Filled.NotificationsActive,
                        untertitel = "Die App darf keine Benachrichtigungen zeigen",
                        aktion = { TextButton(onClick = { erlaubnis.anfragen { } }) { Text("Erlauben") } },
                    ) {}
                }
            }
            items(liste, key = { it.id }) { n -> NachweisKarte(n, heute, Modifier.animateItem()) { bearbeiten = n } }
        }
    }

    bearbeiten?.let { n ->
        NachweisDialog(
            nachweis = n,
            neu = daten.nachweise.none { it.id == n.id },
            heute = heute,
            onSpeichern = { x -> vm.nachweisSpeichern(x).also { if (it == null) bearbeiten = null } },
            onLoeschen = { vm.nachweisLoeschen(n.id); bearbeiten = null },
            onAbbrechen = { bearbeiten = null },
        )
    }
}

@Composable
private fun NachweisKarte(n: Nachweis, heute: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val farben = MaterialTheme.colorScheme
    val status = n.status(heute)
    val (icon, farbe) = when (status) {
        FristStatus.ABGELAUFEN -> Icons.Filled.Error to farben.error
        FristStatus.BALD -> Icons.Filled.Schedule to farben.tertiary
        FristStatus.GUELTIG -> Icons.Filled.CheckCircle to farben.primary
        FristStatus.OHNE_ABLAUF -> Icons.Filled.School to farben.onSurfaceVariant
    }
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = farben.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(icon, contentDescription = null, tint = farbe, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(n.titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (status != FristStatus.OHNE_ABLAUF) {
                    Text(
                        fristText(n, heute),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (status == FristStatus.GUELTIG) null else FontWeight.SemiBold,
                        color = if (status == FristStatus.GUELTIG) farben.onSurfaceVariant else farbe,
                    )
                }
                val details = listOfNotNull(
                    datumAus(n.datum)?.let { "vom ${it.alsDeutsch()}" },
                    n.stunden?.let { "${zahlDeutsch(it, 1)} Stunden" },
                    n.gueltigBis.takeIf { status == FristStatus.BALD || status == FristStatus.ABGELAUFEN }?.let(::datumAus)?.let { "bis ${it.alsDeutsch()}" },
                )
                if (details.isNotEmpty()) {
                    Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
                }
                if (n.notiz.isNotBlank()) {
                    Text(n.notiz, style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private enum class NachweisWahl { DATUM, ABLAUF }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NachweisDialog(
    nachweis: Nachweis,
    neu: Boolean,
    heute: LocalDate,
    onSpeichern: (Nachweis) -> String?,
    onLoeschen: () -> Unit,
    onAbbrechen: () -> Unit,
) {
    var titel by rememberSaveable(nachweis.id) { mutableStateOf(nachweis.titel) }
    var datum by rememberSaveable(nachweis.id) { mutableStateOf(nachweis.datum) }
    var stunden by rememberSaveable(nachweis.id) { mutableStateOf(nachweis.stunden?.let(::zahlEingabe).orEmpty()) }
    var ablauf by rememberSaveable(nachweis.id) { mutableStateOf(nachweis.gueltigBis) }
    var tage by rememberSaveable(nachweis.id) { mutableStateOf(nachweis.erinnerungTage) }
    var notiz by rememberSaveable(nachweis.id) { mutableStateOf(nachweis.notiz) }
    var wahl by remember { mutableStateOf<NachweisWahl?>(null) }
    var fehler by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text(if (neu) "Neuer Eintrag" else "Eintrag bearbeiten") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = titel,
                    onValueChange = { titel = it.take(100); fehler = null },
                    label = { Text("Was?") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (neu && titel.isBlank()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TITEL_VORSCHLAEGE.forEach { t -> AssistChip(onClick = { titel = t; fehler = null }, label = { Text(t) }) }
                    }
                }
                KlickFeld(
                    label = "Datum",
                    wert = datumAus(datum)?.alsDeutsch().orEmpty(),
                    platzhalter = "Nicht eingetragen",
                    onClick = { wahl = NachweisWahl.DATUM },
                    trailing = leeren(datum) { datum = "" },
                )
                OutlinedTextField(
                    value = stunden,
                    onValueChange = { t -> stunden = t.filter { it.isDigit() || it == ',' || it == '.' }.take(6); fehler = null },
                    label = { Text("Fortbildungsstunden (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                KlickFeld(
                    label = "Gültig bis (optional)",
                    wert = datumAus(ablauf)?.alsDeutsch().orEmpty(),
                    platzhalter = "Läuft nicht ab",
                    onClick = { wahl = NachweisWahl.ABLAUF },
                    trailing = leeren(ablauf) { ablauf = "" },
                )
                if (ablauf.isNotBlank()) {
                    Text("Erinnerung vor dem Ablauf", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (listOf(Nachweis.OHNE_ERINNERUNG, 7, 30, 60, 90) + tage).distinct().sorted().forEach { t ->
                            FilterChip(selected = t == tage, onClick = { tage = t }, label = { Text(erinnerungText(t)) })
                        }
                    }
                }
                OutlinedTextField(
                    value = notiz,
                    onValueChange = { notiz = it.take(500) },
                    label = { Text("Notiz (optional)") },
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                fehler?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
                if (!neu) {
                    TextButton(onClick = onLoeschen) { Text("Eintrag löschen", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val h = if (stunden.isBlank()) null else zahlAusText(stunden)
                fehler = if (stunden.isNotBlank() && h == null) {
                    "Die Stunden sind keine gültige Zahl"
                } else {
                    onSpeichern(nachweis.copy(titel = titel, datum = datum, stunden = h, gueltigBis = ablauf, erinnerungTage = tage, notiz = notiz))
                }
            }) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )
    when (wahl) {
        NachweisWahl.DATUM -> DatumDialog(
            initial = datumAus(datum) ?: heute,
            onOk = { datum = it.alsIso(); fehler = null; wahl = null },
            onAbbrechen = { wahl = null },
        )
        NachweisWahl.ABLAUF -> DatumDialog(
            initial = datumAus(ablauf) ?: heute,
            onOk = { ablauf = it.alsIso(); fehler = null; wahl = null },
            onAbbrechen = { wahl = null },
        )
        null -> Unit
    }
}

private fun erinnerungText(tage: Int): String = when (tage) {
    Nachweis.OHNE_ERINNERUNG -> "Keine"
    0 -> "Am letzten Tag"
    1 -> "1 Tag"
    else -> "$tage Tage"
}

private fun leeren(wert: String, onLeeren: () -> Unit): (@Composable () -> Unit)? =
    if (wert.isBlank()) null else ({ IconButton(onClick = onLeeren) { Icon(Icons.Filled.Close, contentDescription = "Leeren") } })
