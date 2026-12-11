package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.logik.EinsatzFilter
import de.firstresponder.einsatzstatistik.logik.MONATE
import de.firstresponder.einsatzstatistik.logik.Sortierung
import de.firstresponder.einsatzstatistik.logik.alsIso
import de.firstresponder.einsatzstatistik.logik.datumDeutsch
import de.firstresponder.einsatzstatistik.logik.haeufigste
import de.firstresponder.einsatzstatistik.logik.jahr
import de.firstresponder.einsatzstatistik.logik.monatNummer
import de.firstresponder.einsatzstatistik.logik.plusTage
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** Ein fester Zeitraum zum Antippen („Dieses Jahr“, „2024“ …). */
internal data class Zeitraum(val titel: String, val von: String, val bis: String)

/** Die Zeiträume im Filter: aktueller Monat, letzte 30 Tage, Jahre mit Einsätzen. */
internal fun zeitraeume(heute: LocalDate, jahre: List<Int>): List<Zeitraum> {
    val monatsAnfang = LocalDate(heute.year, heute.monatNummer, 1)
    val monatsEnde = monatsAnfang.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1))
    val vormonat = monatsAnfang.minus(DatePeriod(months = 1))
    val feste = listOf(
        Zeitraum("Letzte 30 Tage", heute.plusTage(-29).alsIso(), heute.alsIso()),
        Zeitraum("Dieser Monat", monatsAnfang.alsIso(), monatsEnde.alsIso()),
        Zeitraum(MONATE[vormonat.monatNummer - 1] + if (vormonat.year != heute.year) " ${vormonat.year}" else "", vormonat.alsIso(), monatsAnfang.plusTage(-1).alsIso()),
    )
    val jahresListe = (jahre + heute.year).distinct().sortedDescending().map { j ->
        Zeitraum(if (j == heute.year) "Dieses Jahr" else j.toString(), "$j-01-01", "$j-12-31")
    }
    return feste + jahresListe
}

/** Text für den gesetzten Zeitraum: Name des festen Zeitraums oder „01.03.2025 – 31.03.2025“. */
internal fun zeitraumText(f: EinsatzFilter, heute: LocalDate): String {
    zeitraeume(heute, listOfNotNull(f.von.take(4).toIntOrNull()))
        .firstOrNull { it.von == f.von && it.bis == f.bis }
        ?.let { return it.titel }
    return when {
        f.von.isNotBlank() && f.bis.isNotBlank() -> "${datumDeutsch(f.von)} – ${datumDeutsch(f.bis)}"
        f.von.isNotBlank() -> "ab ${datumDeutsch(f.von)}"
        else -> "bis ${datumDeutsch(f.bis)}"
    }
}

/** Jede gesetzte Bedingung mit dem Filter ohne sie – für die Chips über der Liste (Tippen entfernt). */
internal fun filterTeile(f: EinsatzFilter, heute: LocalDate): List<Pair<String, EinsatzFilter>> = buildList {
    if (f.von.isNotBlank() || f.bis.isNotBlank()) add(zeitraumText(f, heute) to f.copy(von = "", bis = ""))
    if (f.fahrzeug.isNotBlank()) add(f.fahrzeug to f.copy(fahrzeug = ""))
    if (f.einsatzart.isNotBlank()) add(f.einsatzart to f.copy(einsatzart = ""))
    if (f.alarmierung.isNotBlank()) add(f.alarmierung to f.copy(alarmierung = ""))
    if (f.stichwort.isNotBlank()) add(f.stichwort to f.copy(stichwort = ""))
    if (f.ort.isNotBlank()) add(f.ort to f.copy(ort = ""))
    if (f.nurUnvollstaendig) add("Unvollständig" to f.copy(nurUnvollstaendig = false))
    if (f.nurMitNotiz) add("Mit Notiz" to f.copy(nurMitNotiz = false))
}

/**
 * Chips über einer Liste: Sortierung (Menü) und die gesetzten Filter (Tippen entfernt einen).
 * Ohne [onSortierung] nur die Filter.
 */
@Composable
internal fun FilterChipsLeiste(
    filter: EinsatzFilter,
    heute: LocalDate,
    onFilter: (EinsatzFilter) -> Unit,
    modifier: Modifier = Modifier,
    sortierung: Sortierung? = null,
    onSortierung: ((Sortierung) -> Unit)? = null,
) {
    val teile = filterTeile(filter, heute)
    if (teile.isEmpty() && onSortierung == null) return
    var sortOffen by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (sortierung != null && onSortierung != null) {
            Box {
                AssistChip(
                    onClick = { sortOffen = true },
                    label = { Text(sortierung.titel) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = "Sortierung ändern", modifier = Modifier.size(18.dp)) },
                )
                DropdownMenu(expanded = sortOffen, onDismissRequest = { sortOffen = false }) {
                    Sortierung.entries.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s.titel, fontWeight = if (s == sortierung) FontWeight.SemiBold else null) },
                            leadingIcon = {
                                if (s == sortierung) Icon(Icons.Filled.Check, contentDescription = "gewählt") else Box(Modifier.size(24.dp))
                            },
                            onClick = {
                                sortOffen = false
                                onSortierung(s)
                            },
                        )
                    }
                }
            }
        }
        teile.forEach { (text, ohne) ->
            InputChip(
                selected = true,
                onClick = { onFilter(ohne) },
                label = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Filter entfernen", modifier = Modifier.size(18.dp)) },
            )
        }
        if (teile.size > 1) {
            TextButton(onClick = { onFilter(EinsatzFilter()) }) { Text("Alle entfernen") }
        }
    }
}

/** Werte eines Feldes, die in den Einsätzen vorkommen – die häufigsten zuerst. */
private fun benutzteWerte(einsaetze: List<Einsatz>, werte: (Einsatz) -> List<String>): List<String> =
    haeufigste(einsaetze, n = Int.MAX_VALUE, letzte = Int.MAX_VALUE, werte = werte)

/**
 * Filter als Blatt von unten: Zeitraum, Fahrzeug, Einsatzart, Alarmierung, Stichwort, Ort und
 * „nur unvollständige“. Jede Änderung gilt sofort; oben steht, wie viele Einsätze passen.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FilterBlatt(
    einsaetze: List<Einsatz>,
    filter: EinsatzFilter,
    heute: LocalDate,
    onFilter: (EinsatzFilter) -> Unit,
    onSchliessen: () -> Unit,
    titel: String = "Einsätze filtern",
    mitZeitraum: Boolean = true,
    mitZustand: Boolean = true,
) {
    val blatt = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val fahrzeuge = remember(einsaetze) { benutzteWerte(einsaetze) { listOf(it.eigenesFahrzeug, it.uebergabeFahrzeug, it.weiteresFahrzeug) } }
    val arten = remember(einsaetze) { benutzteWerte(einsaetze) { listOf(it.einsatzart) } }
    val alarmierungen = remember(einsaetze) { benutzteWerte(einsaetze) { listOf(it.alarmierung) } }
    val stichworte = remember(einsaetze) { benutzteWerte(einsaetze) { listOf(it.stichwort) } }
    val orte = remember(einsaetze) { benutzteWerte(einsaetze) { listOf(it.ort) } }
    val jahre = remember(einsaetze) { einsaetze.mapNotNull { it.jahr() }.distinct() }
    val treffer = remember(einsaetze, filter) { if (filter.aktiv) einsaetze.count(filter::passt) else einsaetze.size }
    var alleListe by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onSchliessen, sheetState = blatt) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(titel, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text(
                        if (treffer == 1) "1 Einsatz passt" else "${zahlDeutsch(treffer)} Einsätze passen",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { onFilter(EinsatzFilter()) }, enabled = filter.aktiv) { Text("Zurücksetzen") }
            }
            if (mitZeitraum) {
                val liste = remember(heute, jahre) { zeitraeume(heute, jahre) }
                FilterGruppe("Zeitraum") {
                    liste.forEach { z ->
                        val an = filter.von == z.von && filter.bis == z.bis
                        WahlChip(z.titel, an) { onFilter(if (an) filter.copy(von = "", bis = "") else filter.copy(von = z.von, bis = z.bis)) }
                    }
                }
            }
            WerteGruppe("Fahrzeug", fahrzeuge, filter.fahrzeug, zeigen = 8, onWeitere = { alleListe = "Fahrzeug" }) {
                onFilter(filter.copy(fahrzeug = it))
            }
            WerteGruppe("Einsatzart", arten, filter.einsatzart, zeigen = 8, onWeitere = { alleListe = "Einsatzart" }) {
                onFilter(filter.copy(einsatzart = it))
            }
            WerteGruppe("Alarmierung", alarmierungen, filter.alarmierung, zeigen = 8, onWeitere = { alleListe = "Alarmierung" }) {
                onFilter(filter.copy(alarmierung = it))
            }
            WerteGruppe("Stichwort", stichworte, filter.stichwort, zeigen = 6, onWeitere = { alleListe = "Stichwort" }) {
                onFilter(filter.copy(stichwort = it))
            }
            WerteGruppe("Ort", orte, filter.ort, zeigen = 6, onWeitere = { alleListe = "Ort" }) {
                onFilter(filter.copy(ort = it))
            }
            if (mitZustand) {
                FilterGruppe("Nur") {
                    WahlChip("Unvollständige", filter.nurUnvollstaendig) { onFilter(filter.copy(nurUnvollstaendig = !filter.nurUnvollstaendig)) }
                    WahlChip("Mit Notiz", filter.nurMitNotiz) { onFilter(filter.copy(nurMitNotiz = !filter.nurMitNotiz)) }
                }
            }
            Button(onClick = onSchliessen, modifier = Modifier.fillMaxWidth()) {
                Text(if (treffer == 1) "1 Einsatz zeigen" else "${zahlDeutsch(treffer)} Einsätze zeigen")
            }
        }
    }

    alleListe?.let { feld ->
        val (optionen, gewaehlt) = when (feld) {
            "Fahrzeug" -> fahrzeuge to filter.fahrzeug
            "Einsatzart" -> arten to filter.einsatzart
            "Alarmierung" -> alarmierungen to filter.alarmierung
            "Stichwort" -> stichworte to filter.stichwort
            else -> orte to filter.ort
        }
        ListenAuswahlDialog(
            titel = feld,
            optionen = optionen.sortedBy { it.lowercase() },
            gewaehlt = gewaehlt,
            onWahl = { w ->
                alleListe = null
                onFilter(
                    when (feld) {
                        "Fahrzeug" -> filter.copy(fahrzeug = w)
                        "Einsatzart" -> filter.copy(einsatzart = w)
                        "Alarmierung" -> filter.copy(alarmierung = w)
                        "Stichwort" -> filter.copy(stichwort = w)
                        else -> filter.copy(ort = w)
                    },
                )
            },
            onAbbrechen = { alleListe = null },
            haeufig = optionen.take(6),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGruppe(titel: String, inhalt: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            titel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { inhalt() }
    }
}

/** Die häufigsten Werte als Chips; „Weitere …“ öffnet die ganze Liste. Nochmal tippen hebt die Wahl auf. */
@Composable
private fun WerteGruppe(
    titel: String,
    werte: List<String>,
    gewaehlt: String,
    zeigen: Int,
    onWeitere: () -> Unit,
    onWahl: (String) -> Unit,
) {
    if (werte.isEmpty()) return
    // Der gewählte Wert bleibt sichtbar, auch wenn er nicht zu den häufigsten gehört.
    val sichtbar = werte.take(zeigen).let { if (gewaehlt.isNotBlank() && it.none { w -> w.equals(gewaehlt, true) }) listOf(gewaehlt) + it else it }
    FilterGruppe(titel) {
        sichtbar.forEach { w ->
            val an = w.equals(gewaehlt, ignoreCase = true)
            WahlChip(w, an) { onWahl(if (an) "" else w) }
        }
        if (werte.size > zeigen) {
            AssistChip(
                onClick = onWeitere,
                label = { Text("Weitere …") },
                leadingIcon = { Icon(Icons.Filled.MoreHoriz, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
        }
    }
}

@Composable
private fun WahlChip(text: String, an: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = an,
        onClick = onClick,
        label = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = if (an) ({ Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }) else null,
    )
}
