package de.firstresponder.einsatzstatistik.ui

import de.firstresponder.einsatzstatistik.logik.Erfolg
import de.firstresponder.einsatzstatistik.logik.ZielStand
import de.firstresponder.einsatzstatistik.logik.erfolge
import de.firstresponder.einsatzstatistik.logik.zielStaende
import de.firstresponder.einsatzstatistik.logik.jetztLokal
import de.firstresponder.einsatzstatistik.logik.datumWert
import androidx.compose.material.icons.filled.Image
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.logik.Auswertung
import de.firstresponder.einsatzstatistik.logik.Bestwert
import de.firstresponder.einsatzstatistik.logik.DienstAuswertung
import de.firstresponder.einsatzstatistik.logik.EinsatzFilter
import de.firstresponder.einsatzstatistik.logik.Vorjahresvergleich
import de.firstresponder.einsatzstatistik.logik.monatNummer
import de.firstresponder.einsatzstatistik.logik.bestwerte
import de.firstresponder.einsatzstatistik.logik.gefiltert
import de.firstresponder.einsatzstatistik.logik.vorjahresvergleich
import de.firstresponder.einsatzstatistik.logik.dauerText
import de.firstresponder.einsatzstatistik.logik.dienstAuswertung
import de.firstresponder.einsatzstatistik.logik.stundenText
import de.firstresponder.einsatzstatistik.logik.MONATE
import de.firstresponder.einsatzstatistik.logik.MONATE_KURZ
import de.firstresponder.einsatzstatistik.logik.Statistik
import de.firstresponder.einsatzstatistik.logik.WOCHENTAGE
import de.firstresponder.einsatzstatistik.logik.WOCHENTAGE_KURZ
import de.firstresponder.einsatzstatistik.logik.Zeile
import de.firstresponder.einsatzstatistik.logik.Zeitvergleich
import de.firstresponder.einsatzstatistik.logik.jahr
import de.firstresponder.einsatzstatistik.logik.minutenText
import de.firstresponder.einsatzstatistik.logik.prozentDeutsch
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.logik.heute as heutigesDatum
import de.firstresponder.einsatzstatistik.logik.wochenImJahr
import kotlinx.datetime.LocalDate

private val BEREICHE = listOf(
    "Übersicht", "Zeit", "Monate & Jahre", "Einsatzarten", "Orte & Fahrzeuge",
    "Besatzung", "Krankenhäuser", "Luftrettung", "Stichwörter",
)

/** Alles, was die Statistik anzeigt – auf einmal berechnet (bei vielen Einsätzen im Hintergrund). */
private class StatistikStand(
    val a: Auswertung,
    val best: List<Bestwert>,
    val dienste: DienstAuswertung,
    val vergleich: Zeitvergleich,
    val vorjahr: Vorjahresvergleich,
    /** Abzeichen und Ziele zählen immer alles – unabhängig von Filter und Jahr. */
    val erfolge: List<Erfolg>,
    val ziele: List<ZielStand>,
    val jeTag: Map<LocalDate, Int>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatistikScreen(
    daten: AppDaten,
    startBereich: Int = 0,
    /** PDF-Bericht erstellen (Knopf oben rechts). */
    onBericht: (() -> Unit)? = null,
    /** „Dienste & Stunden“ öffnen. */
    onDienste: (() -> Unit)? = null,
    /** Filter nach Fahrzeug, Einsatzart, Stichwort … (aus dem ViewModel, bleibt beim Bereichswechsel). */
    filter: EinsatzFilter = EinsatzFilter(),
    onFilter: ((EinsatzFilter) -> Unit)? = null,
    /** Jahresrückblick für das Jahr öffnen. */
    onRueckblick: ((Int) -> Unit)? = null,
    /** Eigener Name – zählt bei „Teamgeist“ nicht als Kollege. */
    ich: String? = null,
    onErfolge: (() -> Unit)? = null,
    onBild: (() -> Unit)? = null,
    onZiele: (() -> Unit)? = null,
    /** Einsätze eines Tages in der Liste zeigen (aus dem Jahreskalender). */
    onTag: ((LocalDate) -> Unit)? = null,
) {
    var gewaehltesJahr by rememberSaveable { mutableStateOf<Int?>(null) }
    var bereich by rememberSaveable { mutableIntStateOf(startBereich) }
    var filterOffen by rememberSaveable { mutableStateOf(false) }
    val jahre = remember(daten.einsaetze) { daten.einsaetze.mapNotNull { it.jahr() }.distinct().sortedDescending() }
    val jahr = gewaehltesJahr?.takeIf { it in jahre }
    val heute = heutigesDatum()
    val stand = rememberBerechnung(listOf(daten, filter, jahr, heute), daten.einsaetze.size > HINTERGRUND_AB) {
        val basis = daten.einsaetze.gefiltert(filter)
        val imJahr = if (jahr == null) basis else basis.filter { it.jahr() == jahr }
        StatistikStand(
            a = Statistik.auswerten(imJahr, daten),
            best = bestwerte(imJahr),
            dienste = dienstAuswertung(daten, jahr),
            vergleich = Statistik.zeitvergleich(basis, heute),
            vorjahr = vorjahresvergleich(basis, jahr ?: heute.year, heute),
            erfolge = erfolge(daten, ich, jetztLokal()),
            ziele = zielStaende(daten, jetztLokal()),
            jeTag = basis.mapNotNull { it.datumWert() }.groupingBy { it }.eachCount(),
        )
    }
    val zeitraum = if (jahr == null) "alle Jahre" else "Jahr $jahr"
    // Jahresrückblick: gewähltes Jahr, sonst dieses Jahr (oder das letzte mit Einsätzen).
    val rueckblickJahr = jahr ?: jahre.firstOrNull()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Statistik", fontWeight = FontWeight.SemiBold)
                        Text(
                            if (filter.aktiv) "Gefiltert · $zeitraum" else "Automatisch aus allen Einsätzen · $zeitraum",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (onFilter != null && daten.einsaetze.isNotEmpty()) {
                        IconButton(onClick = { filterOffen = true }) {
                            BadgedBox(badge = { if (filter.anzahl > 0) Badge { Text(filter.anzahl.toString()) } }) {
                                Icon(
                                    Icons.Filled.FilterList,
                                    contentDescription = if (filter.anzahl > 0) "Statistik filtern, ${filter.anzahl} gesetzt" else "Statistik filtern",
                                )
                            }
                        }
                    }
                    if (onBild != null && daten.einsaetze.isNotEmpty()) {
                        IconButton(onClick = onBild) {
                            Icon(Icons.Filled.Image, contentDescription = "Statistik als Bild teilen")
                        }
                    }
                    if (onBericht != null && daten.einsaetze.isNotEmpty()) {
                        IconButton(onClick = onBericht) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = "Bericht als PDF")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(selected = jahr == null, onClick = { gewaehltesJahr = null }, label = { Text("Alle Jahre") })
                }
                items(jahre) { j ->
                    FilterChip(selected = jahr == j, onClick = { gewaehltesJahr = j }, label = { Text(j.toString()) })
                }
            }
            if (onFilter != null && filter.aktiv) {
                FilterChipsLeiste(filter, heute, onFilter, Modifier.padding(top = 4.dp))
            }
            PrimaryScrollableTabRow(selectedTabIndex = bereich, edgePadding = 12.dp) {
                BEREICHE.forEachIndexed { i, titel ->
                    Tab(selected = bereich == i, onClick = { bereich = i }, text = { Text(titel) })
                }
            }
            // Reiterwechsel: der neue Inhalt wird ruhig eingeblendet, die Reiter bleiben stehen.
            AnimatedContent(
                targetState = bereich,
                transitionSpec = { seitenWechsel() },
                label = "Statistikbereich",
                modifier = Modifier.fillMaxSize().clipToBounds(),
            ) { b ->
            val s = stand
            if (s == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@AnimatedContent
            }
            val a = s.a
            LazyColumn(
                state = rememberLazyListState(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (a.anzahl == 0 && b != 2) {
                    item {
                        HinweisKarte(
                            when {
                                daten.einsaetze.isEmpty() ->
                                    "Noch keine Einsätze erfasst. Die Statistiken füllen sich automatisch, sobald Einsätze gespeichert werden."
                                filter.aktiv -> "Kein Einsatz passt zum Filter in diesem Zeitraum."
                                else -> "Für diesen Zeitraum sind keine Einsätze erfasst."
                            },
                        )
                    }
                }
                when (b) {
                    0 -> uebersicht(
                        a, zeitraum, s.best, s.dienste, jahr, onDienste, s.vorjahr,
                        rueckblick = if (onRueckblick != null && rueckblickJahr != null) ({ onRueckblick(rueckblickJahr) } to rueckblickJahr) else null,
                        ziele = onZiele?.let { s.ziele to it },
                        erfolge = onErfolge?.let { s.erfolge to it },
                    )
                    1 -> zeit(a)
                    2 -> monateUndJahre(s.vergleich, heute, s.jeTag, jahr, onTag)
                    3 -> einsatzarten(a)
                    4 -> orteUndFahrzeuge(a)
                    5 -> besatzung(a)
                    6 -> krankenhaeuser(a)
                    7 -> luftrettung(a)
                    else -> stichworte(a)
                }
            }
            }
        }
    }
    if (filterOffen && onFilter != null) {
        FilterBlatt(
            einsaetze = daten.einsaetze,
            filter = filter,
            heute = heute,
            onFilter = onFilter,
            onSchliessen = { filterOffen = false },
            titel = "Statistik filtern",
            mitZeitraum = false,
            mitZustand = false,
        )
    }
}

@Composable
private fun HinweisKarte(text: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

@Composable
internal fun KennzahlRaster(werte: List<Triple<String, String, String?>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        werte.chunked(2).forEach { paar ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                paar.forEach { (label, wert, zusatz) ->
                    Kennzahl(label, wert, Modifier.weight(1f), zusatz)
                }
                if (paar.size == 1) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun anteilsTabelle(zeilen: List<Zeile>): List<List<String>> =
    zeilen.map { listOf(it.kategorie, it.anzahl.toString(), prozentDeutsch(it.anteil)) }

// ============================================================================ Übersicht

private fun LazyListScope.uebersicht(
    a: Auswertung,
    zeitraum: String,
    best: List<Bestwert>,
    dienste: DienstAuswertung,
    jahr: Int?,
    onDienste: (() -> Unit)?,
    vorjahr: Vorjahresvergleich,
    /** Öffnen und Jahr des Jahresrückblicks. */
    rueckblick: Pair<() -> Unit, Int>?,
    ziele: Pair<List<ZielStand>, () -> Unit>?,
    erfolge: Pair<List<Erfolg>, () -> Unit>?,
) {
    if (rueckblick != null) {
        item { RueckblickEinstieg(rueckblick.second, rueckblick.first) }
    }
    if (ziele != null) {
        item { ZieleKarte(ziele.first, ziele.second) }
    }
    if (erfolge != null) {
        item { ErfolgeKarte(erfolge.first, erfolge.second) }
    }
    item {
        AbschnittKarte("Kennzahlen", icon = Icons.Filled.BarChart) {
            HeroZahl("Einsätze gesamt", a.anzahl.toString(), zeitraum)
            KennzahlRaster(
                listOf(
                    Triple("Ø Ausrücken", minutenText(a.mittelAusruecken), "Alarm → Status 3"),
                    Triple("Ø Anfahrt", minutenText(a.mittelAnfahrt), "Status 3 → Status 4"),
                    Triple("Ø Gesamtdauer", minutenText(a.mittelGesamt), "Alarm → Ende"),
                    Triple("Kilometer gesamt", zahlDeutsch(a.kilometer, 1) + " km", null),
                ),
            )
        }
    }
    item {
        AbschnittKarte("Am häufigsten", icon = Icons.AutoMirrored.Filled.ShowChart) {
            Tabelle(
                kopf = listOf("Kennzahl", "Wert"),
                zeilen = listOf(
                    listOf("Häufigster Wochentag", a.haeufigsterWochentag ?: "–"),
                    listOf("Häufigste Alarmstunde", a.haeufigsteStunde?.let { "$it Uhr" } ?: "–"),
                    listOf("Häufigste Alarmierung", a.haeufigsteAlarmierung ?: "–"),
                    listOf(
                        "Häufigster Tag + Stunde",
                        a.spitze?.let { "${WOCHENTAGE[it.wochentag - 1]}, ${it.stunde} Uhr (${it.anzahl})" } ?: "–",
                    ),
                ),
                gewichte = listOf(1.2f, 1.3f),
            )
        }
    }
    val ersterWert = vorjahr.werte.first()
    if ((ersterWert.jetzt ?: 0.0) > 0 || (ersterWert.vorher ?: 0.0) > 0) {
        item {
            AbschnittKarte(
                "Vergleich zum Vorjahr",
                icon = Icons.AutoMirrored.Filled.CompareArrows,
                untertitel = vorjahr.stichtag?.let { "Gleicher Zeitraum: 1. Januar bis ${it.day}. ${MONATE[it.monatNummer - 1]}" }
                    ?: "${vorjahr.jahr} gegen ${vorjahr.jahr - 1}",
            ) { VorjahrInhalt(vorjahr) }
        }
    }
    if (best.isNotEmpty()) {
        item {
            AbschnittKarte("Bestwerte", icon = Icons.Filled.EmojiEvents, untertitel = "Rekorde · $zeitraum") {
                Column {
                    best.forEachIndexed { i, b ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(b.titel, style = MaterialTheme.typography.bodyLarge)
                                Text(b.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                b.wert,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = LocalBerechnetFarbe.current,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    item {
        AbschnittKarte(
            "Dienste & Stunden",
            icon = Icons.Filled.WorkHistory,
            untertitel = zeitraum,
            aktion = onDienste?.let { { TextButton(onClick = it) { Text("Öffnen") } } },
        ) {
            if (dienste.anzahl == 0) {
                Text(
                    "Noch keine Dienste in diesem Zeitraum. Unter „Dienste & Stunden“ lässt sich ein Dienst " +
                        "beginnen oder nachtragen – dann zählt die App die Stunden und die Einsätze im Dienst.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                KennzahlRaster(
                    listOf(
                        Triple("Dienststunden", stundenText(dienste.minuten), "${dienste.anzahl} ${if (dienste.anzahl == 1) "Dienst" else "Dienste"}"),
                        Triple("Ø Dauer", dauerText(dienste.mittelMin), null),
                        Triple("Einsätze im Dienst", dienste.einsaetzeImDienst.toString(), "außerhalb: ${dienste.einsaetzeAusserhalb}"),
                        Triple("Je 24 h Dienst", dienste.einsaetzeJe24h?.let { zahlDeutsch(it, 1) } ?: "–", "Einsätze"),
                    ),
                )
                if (jahr != null && dienste.minutenJeMonat.any { it > 0 }) {
                    SaeulenDiagramm(
                        reihen = listOf(dienste.minutenJeMonat.map { ((it + 30) / 60).toInt() }),
                        reihenFarben = listOf(LocalDiagrammFarben.current.reihen[0]),
                        xBeschriftung = { MONATE_KURZ[it] },
                        detail = { i -> "${MONATE[i]}: ${stundenText(dienste.minutenJeMonat[i])} Stunden" },
                    )
                }
            }
        }
    }
    item {
        AbschnittKarte("Patientengeschlecht", icon = Icons.Filled.Person) { AnteilsAufteilung(a.geschlecht) }
    }
    item {
        AbschnittKarte("Altersgruppe", icon = Icons.Filled.Person) { AnteilsAufteilung(a.altersgruppe) }
    }
}

// ============================================================================ Zeitstatistik

private fun LazyListScope.zeit(a: Auswertung) {
    item {
        AbschnittKarte(
            "Einsatz-Uhr",
            icon = Icons.Filled.Schedule,
            untertitel = "Alarme je Stunde im Kreis · Wochentage wählbar",
        ) { EinsatzUhr(a.matrix) }
    }
    item {
        AbschnittKarte("Wochentage", icon = Icons.Filled.CalendarMonth, untertitel = "Einsätze je Wochentag") {
            SaeulenDiagramm(
                reihen = listOf(a.wochentage.map { it.anzahl }),
                reihenFarben = listOf(LocalDiagrammFarben.current.reihen[0]),
                xBeschriftung = { WOCHENTAGE_KURZ[it] },
                detail = { i -> "${WOCHENTAGE[i]}: ${a.wochentage[i].anzahl} Einsätze · ${prozentDeutsch(a.wochentage[i].anteil)}" },
            )
            TabellenAnsicht { Tabelle(listOf("Wochentag", "Anzahl", "Anteil"), anteilsTabelle(a.wochentage)) }
        }
    }
    item {
        AbschnittKarte("Alarmstunden", icon = Icons.Filled.AccessTime, untertitel = "Einsätze je Stunde der Alarmierung") {
            SaeulenDiagramm(
                reihen = listOf(a.stunden.map { it.anzahl }),
                reihenFarben = listOf(LocalDiagrammFarben.current.reihen[0]),
                xBeschriftung = { if (it % 3 == 0) it.toString() else "" },
                detail = { h -> "$h:00–${h}:59 Uhr: ${a.stunden[h].anzahl} Einsätze · ${prozentDeutsch(a.stunden[h].anteil)}" },
            )
            TabellenAnsicht {
                Tabelle(
                    listOf("Stunde", "Anzahl", "Anteil"),
                    a.stunden.map { listOf("${it.kategorie} Uhr", it.anzahl.toString(), prozentDeutsch(it.anteil)) },
                )
            }
        }
    }
    item {
        AbschnittKarte(
            "Wochentag und Stunde",
            icon = Icons.Filled.GridOn,
            untertitel = "Farbige Matrix: je kräftiger, desto mehr Einsätze",
        ) {
            Heatmap(a.matrix, WOCHENTAGE_KURZ) { h, t ->
                val n = a.matrix[h][t]
                "${WOCHENTAGE[t]}, $h:00–$h:59 Uhr: $n ${if (n == 1) "Einsatz" else "Einsätze"}"
            }
        }
    }
    item {
        AbschnittKarte("Gerade / ungerade Kalenderwoche", icon = Icons.Filled.CalendarMonth) {
            AnteilsAufteilung(a.wochenart)
        }
    }
    item {
        AbschnittKarte("Durchschnittliche Zeiten", icon = Icons.Filled.Timer) {
            KennzahlRaster(
                listOf(
                    Triple("Ausrücken", minutenText(a.mittelAusruecken), null),
                    Triple("Anfahrt", minutenText(a.mittelAnfahrt), null),
                    Triple("Gesamt", minutenText(a.mittelGesamt), null),
                ),
            )
        }
    }
}

// ============================================================================ Monate und Jahre

private fun LazyListScope.monateUndJahre(
    v: Zeitvergleich,
    heute: LocalDate,
    jeTag: Map<LocalDate, Int>,
    jahr: Int?,
    onTag: ((LocalDate) -> Unit)?,
) {
    item { JahreskalenderKarte(jeTag, heute, jahr ?: heute.year, onTag) }
    item {
        HinweisKarte("Die Vergleiche unten zeigen immer das aktuelle Jahr neben dem Vorjahr – unabhängig vom Jahresfilter.")
    }
    item {
        val farben = LocalDiagrammFarben.current
        AbschnittKarte("Monatsvergleich", icon = Icons.Filled.BarChart, untertitel = "${v.jahr} im Vergleich zu ${v.jahr - 1}") {
            Legende(listOf(farben.reihen[0] to v.jahr.toString(), farben.nebensache to (v.jahr - 1).toString()))
            SaeulenDiagramm(
                reihen = listOf(v.monateJahr, v.monateVorjahr),
                reihenFarben = listOf(farben.reihen[0], farben.nebensache),
                xBeschriftung = { if (it % 2 == 0) MONATE_KURZ[it] else "" },
                detail = { m -> "${MONATE[m]}: ${v.jahr}: ${v.monateJahr[m]} · ${v.jahr - 1}: ${v.monateVorjahr[m]}" },
            )
            TabellenAnsicht {
                Tabelle(
                    listOf("Monat", v.jahr.toString(), (v.jahr - 1).toString()),
                    (0..11).map { listOf(MONATE[it], v.monateJahr[it].toString(), v.monateVorjahr[it].toString()) },
                )
            }
        }
    }
    item {
        val farben = LocalDiagrammFarben.current
        val wochenVorjahr = wochenImJahr(v.isoJahr - 1)
        AbschnittKarte(
            "Kalenderwochen",
            icon = Icons.AutoMirrored.Filled.ShowChart,
            untertitel = "ISO-Jahr ${v.isoJahr} (bis KW ${v.aktuelleKw}) im Vergleich zu ${v.isoJahr - 1}",
        ) {
            Legende(listOf(farben.reihen[0] to v.isoJahr.toString(), farben.nebensache to (v.isoJahr - 1).toString()))
            LinienDiagramm(
                reihen = listOf(v.kwJahr, v.kwVorjahr),
                reihenFarben = listOf(farben.reihen[0], farben.nebensache),
                enden = listOf(v.aktuelleKw, wochenVorjahr),
                xBeschriftung = { i -> if (i == 0 || (i + 1) % 10 == 0) "KW ${i + 1}" else "" },
                detail = { i ->
                    val aktuell = if (i < v.aktuelleKw) v.kwJahr[i].toString() else "–"
                    "KW ${i + 1}: ${v.isoJahr}: $aktuell · ${v.isoJahr - 1}: ${v.kwVorjahr[i]}"
                },
            )
            TabellenAnsicht {
                Tabelle(
                    listOf("KW", v.isoJahr.toString(), (v.isoJahr - 1).toString()),
                    (0 until 53).filter { it < wochenVorjahr || it < v.aktuelleKw }.map {
                        listOf(
                            "KW ${it + 1}",
                            if (it < v.aktuelleKw) v.kwJahr[it].toString() else "–",
                            if (it < wochenVorjahr) v.kwVorjahr[it].toString() else "–",
                        )
                    },
                )
            }
        }
    }
    item {
        AbschnittKarte("Jahre", icon = Icons.Filled.TableChart, untertitel = "Stand ${heute.year}") {
            if (v.jahre.isEmpty()) {
                Text("Noch keine Einsätze erfasst.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Tabelle(
                    kopf = listOf("Jahr", "Einsätze", "Ø Gesamt", "Kilometer"),
                    zeilen = v.jahre.map {
                        listOf(
                            it.jahr.toString(),
                            it.anzahl.toString(),
                            it.mittelGesamt?.let { m -> zahlDeutsch(m, 1) + " min" } ?: "–",
                            zahlDeutsch(it.kilometer, 1),
                        )
                    },
                    gewichte = listOf(1f, 1f, 1.2f, 1.2f),
                )
            }
        }
    }
}

// ============================================================================ Einsatzarten

private fun LazyListScope.einsatzarten(a: Auswertung) {
    item { AbschnittKarte("Einsatzart", icon = Icons.Filled.BarChart) { AnteilsAufteilung(a.einsatzart) } }
    item { AbschnittKarte("Sonderrechte", icon = Icons.Filled.NotificationsActive) { AnteilsAufteilung(a.sonderrechte) } }
    item {
        AbschnittKarte("Alarmierung (NOTF-Häufigkeiten)", icon = Icons.Filled.NotificationsActive) {
            BalkenListe(a.alarmierung, anfangs = 10)
        }
    }
}

// ============================================================================ Orte und Fahrzeuge

private fun LazyListScope.orteUndFahrzeuge(a: Auswertung) {
    item {
        AbschnittKarte("Eigenes Fahrzeug", icon = Icons.Filled.DirectionsCar) { BalkenListe(a.eigenesFahrzeug) }
    }
    item {
        AbschnittKarte(
            "Hauptamtliche Nennungen",
            icon = Icons.Filled.DirectionsCar,
            untertitel = "Übergabe- und weitere Fahrzeuge zusammen",
        ) { BalkenListe(a.hauptamtlich) }
    }
    item { AbschnittKarte("Einsatzorte", icon = Icons.Filled.Place) { BalkenListe(a.orte) } }
}

// ============================================================================ Besatzung

private fun LazyListScope.besatzung(a: Auswertung) {
    item {
        AbschnittKarte(
            "Gemeinsame Einsätze",
            icon = Icons.Filled.Groups,
            untertitel = "Anteil = an wie vielen Einsätzen die Person beteiligt war",
        ) {
            BalkenListe(a.besatzung, leerText = "Noch keine Besatzung eingetragen (Stammdaten → Besatzung).")
        }
    }
    item {
        AbschnittKarte("Qualifikationen", icon = Icons.Filled.Groups, untertitel = "Nennungen über Person 1–4") {
            if (a.qualifikationen.size <= 4) AnteilsAufteilung(a.qualifikationen) else BalkenListe(a.qualifikationen)
        }
    }
}

// ============================================================================ Krankenhäuser

private fun LazyListScope.krankenhaeuser(a: Auswertung) {
    item { AbschnittKarte("Transport", icon = Icons.Filled.LocalHospital) { AnteilsAufteilung(a.transport) } }
    item { AbschnittKarte("Krankenhäuser", icon = Icons.Filled.LocalHospital) { BalkenListe(a.krankenhaeuser) } }
}

// ============================================================================ Luftrettung

private fun LazyListScope.luftrettung(a: Auswertung) {
    item {
        AbschnittKarte("Luftrettung", icon = Icons.Filled.Flight, untertitel = "Einsätze je Rufname (RTH / ITH)") {
            KennzahlRaster(
                listOf(
                    Triple("Einsätze mit RTH / ITH", a.mitLuftrettung.toString(), prozentDeutsch(Statistik.anteil(a.mitLuftrettung, a.anzahl)).ifEmpty { null }),
                    Triple("Verschiedene Maschinen", a.luftrettung.size.toString(), null),
                ),
            )
            BalkenListe(a.luftrettung, anfangs = 10)
        }
    }
}

// ============================================================================ Stichwortstatistik

private fun LazyListScope.stichworte(a: Auswertung) {
    item {
        AbschnittKarte(
            "Einsatzstichwörter",
            icon = Icons.Filled.LocalOffer,
            untertitel = "Anteil an Einsätzen mit dokumentiertem Stichwort · keine garantierte Prognose",
        ) {
            KennzahlRaster(
                listOf(
                    Triple("Mit Stichwort", a.mitStichwort.toString(), "von ${a.anzahl} Einsätzen"),
                    Triple("Verschiedene Stichwörter", a.stichworte.size.toString(), null),
                ),
            )
        }
    }
    item {
        AbschnittKarte("Häufigste Stichwörter", icon = Icons.Filled.BarChart, untertitel = "Top 10, weitere über „Alle anzeigen“") {
            BalkenListe(a.stichworte, anfangs = 10)
        }
    }
    item {
        AbschnittKarte("Themengruppen", icon = Icons.Filled.LocalOffer) {
            BalkenListe(a.themengruppen, anfangs = 13)
        }
    }
}
