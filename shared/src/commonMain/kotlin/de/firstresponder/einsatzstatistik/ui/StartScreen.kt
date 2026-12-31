package de.firstresponder.einsatzstatistik.ui

import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.ButtonDefaults
import de.firstresponder.einsatzstatistik.ExtraSeite
import kotlinx.datetime.LocalDate
import de.firstresponder.einsatzstatistik.logik.auffuellListe
import de.firstresponder.einsatzstatistik.logik.faellige
import de.firstresponder.einsatzstatistik.logik.fristText
import de.firstresponder.einsatzstatistik.logik.offeneDienstListen
import de.firstresponder.einsatzstatistik.logik.stundenImJahr
import de.firstresponder.einsatzstatistik.logik.zielStaende
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.logik.MONATE
import de.firstresponder.einsatzstatistik.logik.StartZahlen
import de.firstresponder.einsatzstatistik.logik.WOCHENTAGE
import de.firstresponder.einsatzstatistik.logik.jahr
import de.firstresponder.einsatzstatistik.logik.monatNummer
import de.firstresponder.einsatzstatistik.logik.neujahr
import de.firstresponder.einsatzstatistik.logik.neujahrsGruss
import de.firstresponder.einsatzstatistik.logik.startZahlen
import de.firstresponder.einsatzstatistik.logik.stundenText
import de.firstresponder.einsatzstatistik.logik.tagesGruss
import de.firstresponder.einsatzstatistik.logik.wochentagNummer
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

/** Wohin die Startseite führt. */
class StartAktionen(
    val neuerEinsatz: () -> Unit = {},
    val dienste: () -> Unit = {},
    val alarmText: () -> Unit = {},
    val einsatzOeffnen: (String) -> Unit = {},
    val monatZeigen: () -> Unit = {},
    val statistik: () -> Unit = {},
    val unvollstaendige: () -> Unit = {},
    val rueckblick: (Int) -> Unit = {},
    val ziele: () -> Unit = {},
    val sprache: () -> Unit = {},
    val seite: (ExtraSeite) -> Unit = {},
)

/** Startseite: Begrüßung, großer Knopf „Neuer Einsatz“ und Kacheln mit den wichtigsten Zahlen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartScreen(
    daten: AppDaten,
    vorname: String?,
    snackbar: SnackbarHostState,
    aktionen: StartAktionen,
    laeuftEinsatz: Boolean = false,
    einsatzBeendet: Boolean = false,
    jetzt: LocalDateTime = jetztLaufend(),
    /** Laufender Einsatz, laufender Dienst und Update-Hinweis. */
    kopf: @Composable () -> Unit = {},
) {
    val heute = jetzt.date
    val zahlen = remember(daten.einsaetze, daten.dienste, jetzt) { startZahlen(daten, jetzt) }
    val monat = MONATE[heute.monatNummer - 1]
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            tagesGruss(LocalTime(jetzt.hour, jetzt.minute)) + (vorname?.takeIf { it.isNotBlank() }?.let { ", $it" } ?: ""),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${WOCHENTAGE[heute.wochentagNummer - 1]}, ${heute.day}. $monat ${heute.year}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            kopf()
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val gruss = if (LocalFestlich.current) neujahrsGruss(heute) else null
                if (gruss != null) {
                    val altesJahr = (neujahr(heute) ?: heute.year) - 1
                    val anzahl = remember(daten.einsaetze, altesJahr) { daten.einsaetze.count { it.jahr() == altesJahr } }
                    NeujahrsKarte(
                        gruss = gruss,
                        text = when (anzahl) {
                            0 -> "Danke, dass du für andere da bist. Komm gesund durchs neue Jahr!"
                            1 -> "Danke für deinen Einsatz im Jahr $altesJahr. Komm gesund durchs neue Jahr!"
                            else -> "Danke für ${zahlDeutsch(anzahl)} Einsätze im Jahr $altesJahr. Komm gesund durchs neue Jahr!"
                        },
                        rueckblickJahr = altesJahr.takeIf { anzahl > 0 },
                        onRueckblick = aktionen.rueckblick,
                    )
                }
                HauptKnopf(laeuftEinsatz, einsatzBeendet, aktionen.neuerEinsatz)
                val neben = Modifier.heightIn(min = if (LocalGrosseKnoepfe.current) 72.dp else 52.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                    NebenKnopf(
                        Icons.Filled.WorkHistory,
                        if (daten.laufenderDienst == null) "Dienst beginnen" else "Dienste",
                        neben.weight(1f).fillMaxHeight(),
                        onClick = aktionen.dienste,
                    )
                    NebenKnopf(Icons.Filled.ContentPaste, "Alarmtext", neben.weight(1f).fillMaxHeight(), onClick = aktionen.alarmText)
                }
                val offeneListen = remember(daten.checklisten, daten.dienste) { offeneDienstListen(daten) }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                    NebenKnopf(Icons.Filled.Mic, "Per Sprache", neben.weight(1f).fillMaxHeight(), onClick = aktionen.sprache)
                    NebenKnopf(
                        Icons.Filled.Checklist,
                        when (offeneListen.size) {
                            0 -> "Checklisten"
                            1 -> "Offen: ${offeneListen.first().name}"
                            else -> "${offeneListen.size} Listen offen"
                        },
                        neben.weight(1f).fillMaxHeight(),
                        hervorheben = offeneListen.isNotEmpty(),
                    ) { aktionen.seite(ExtraSeite.CHECKLISTEN) }
                }
                Kacheln(zahlen, monat, heute.year, aktionen)
                DienstKacheln(daten, heute, aktionen)
                val staende = remember(daten.ziele, daten.einsaetze, daten.dienste, jetzt) { zielStaende(daten, jetzt) }
                if (staende.isNotEmpty()) ZieleKarte(staende, aktionen.ziele)
                zahlen.letzter?.let { e ->
                    Text(
                        "Letzter Einsatz",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .semantics { heading() },
                    )
                    EinsatzKarte(e, heute) { aktionen.einsatzOeffnen(e.id) }
                }
            }
        }
    }
}

@Composable
private fun HauptKnopf(laeuft: Boolean, beendet: Boolean, onClick: () -> Unit) {
    val gross = LocalGrosseKnoepfe.current
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (gross) 112.dp else 80.dp),
    ) {
        Icon(
            when {
                !laeuft -> Icons.Filled.Add
                beendet -> Icons.Filled.Check
                else -> Icons.Filled.PlayArrow
            },
            contentDescription = null,
            modifier = Modifier.size(if (gross) 36.dp else 28.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            when {
                !laeuft -> "Neuer Einsatz"
                beendet -> "Einsatz abschließen"
                else -> "Einsatz fortsetzen"
            },
            style = if (gross) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun NebenKnopf(icon: ImageVector, text: String, modifier: Modifier, hervorheben: Boolean = false, onClick: () -> Unit) {
    val farben = MaterialTheme.colorScheme
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = if (hervorheben) {
            ButtonDefaults.filledTonalButtonColors(containerColor = farben.tertiaryContainer, contentColor = farben.onTertiaryContainer)
        } else {
            ButtonDefaults.filledTonalButtonColors()
        },
        modifier = modifier,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Kacheln(z: StartZahlen, monat: String, jahr: Int, aktionen: StartAktionen) {
    KachelZeile(
        { m ->
            Kachel(
                Icons.Filled.Today, zahlDeutsch(z.einsaetzeMonat), if (z.einsaetzeMonat == 1) "Einsatz im $monat" else "Einsätze im $monat",
                "Vormonat: ${zahlDeutsch(z.einsaetzeVormonat)}", m, onClick = aktionen.monatZeigen,
            )
        },
        { m ->
            Kachel(
                Icons.Filled.CalendarMonth, zahlDeutsch(z.einsaetzeJahr), if (z.einsaetzeJahr == 1) "Einsatz in $jahr" else "Einsätze in $jahr",
                "Vorjahr bis heute: ${zahlDeutsch(z.einsaetzeVorjahrBisHeute)}", m, onClick = aktionen.statistik,
            )
        },
    )
    KachelZeile(
        { m ->
            Kachel(
                Icons.Filled.WorkHistory, "${stundenText(z.dienstMinutenMonat)} h", "Dienst im $monat",
                if (z.dienstMinutenMonat == 0L) "Noch nichts eingetragen" else "Dienste & Stunden", m, onClick = aktionen.dienste,
            )
        },
        { m ->
            if (z.unvollstaendig > 0) {
                Kachel(
                    Icons.Filled.PendingActions, zahlDeutsch(z.unvollstaendig), "Unvollständig",
                    "Antippen und ergänzen", m, hervorheben = true, onClick = aktionen.unvollstaendige,
                )
            } else if (z.anfahrtMittel != null) {
                Kachel(
                    Icons.Filled.Speed, "${zahlDeutsch(z.anfahrtMittel, 1)} min", "Ø Anfahrt",
                    "Alle Angaben vollständig", m, onClick = aktionen.statistik,
                )
            } else {
                Kachel(Icons.Filled.TaskAlt, "0", "Unvollständig", "Alles eingetragen", m, onClick = aktionen.statistik)
            }
        },
    )
}

/** „Auffüllen“ und „Fristen“ – hervorgehoben, sobald etwas zu tun ist. */
@Composable
private fun DienstKacheln(daten: AppDaten, heute: LocalDate, aktionen: StartAktionen) {
    val fehlt = remember(daten.einsaetze) { auffuellListe(daten.einsaetze) }
    val faellig = remember(daten.nachweise, heute) { daten.nachweise.faellige(heute) }
    KachelZeile(
        { m ->
            Kachel(
                Icons.Filled.Inventory2, zahlDeutsch(fehlt.size), if (fehlt.isEmpty()) "Aufzufüllen" else "Auffüllen",
                if (fehlt.isEmpty()) "Alles vollständig" else fehlt.take(2).joinToString(", ") { it.name } + if (fehlt.size > 2) " …" else "",
                m, hervorheben = fehlt.isNotEmpty(),
            ) { aktionen.seite(ExtraSeite.MATERIAL) }
        },
        { m ->
            if (faellig.isNotEmpty()) {
                Kachel(
                    Icons.Filled.School, zahlDeutsch(faellig.size), if (faellig.size == 1) "Frist beachten" else "Fristen beachten",
                    "${faellig.first().titel}: ${fristText(faellig.first(), heute)}", m, hervorheben = true,
                ) { aktionen.seite(ExtraSeite.FRISTEN) }
            } else {
                Kachel(
                    Icons.Filled.School, "${zahlDeutsch(daten.nachweise.stundenImJahr(heute.year), 1)} h", "Fortbildung ${heute.year}",
                    "Fortbildungen & Fristen", m,
                ) { aktionen.seite(ExtraSeite.FRISTEN) }
            }
        },
    )
}

/** Zwei gleich hohe Kacheln nebeneinander. */
@Composable
private fun KachelZeile(links: @Composable (Modifier) -> Unit, rechts: @Composable (Modifier) -> Unit) {
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        links(Modifier.weight(1f).fillMaxHeight())
        rechts(Modifier.weight(1f).fillMaxHeight())
    }
}

/** Eine Kachel: Symbol, große Zahl, Beschriftung und eine kleine Zusatzzeile. */
@Composable
internal fun Kachel(
    icon: ImageVector,
    wert: String,
    titel: String,
    zusatz: String,
    modifier: Modifier = Modifier,
    hervorheben: Boolean = false,
    onClick: () -> Unit,
) {
    val farben = MaterialTheme.colorScheme
    val vorne = if (hervorheben) farben.onTertiaryContainer else farben.onSurface
    val leise = if (hervorheben) farben.onTertiaryContainer.copy(alpha = 0.85f) else farben.onSurfaceVariant
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = if (hervorheben) farben.tertiaryContainer else farben.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    wert,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = vorne,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Icon(icon, contentDescription = null, tint = if (hervorheben) vorne else farben.primary, modifier = Modifier.size(22.dp))
            }
            Text(titel, style = MaterialTheme.typography.bodyMedium, color = vorne)
            Text(zusatz, style = MaterialTheme.typography.bodySmall, color = leise)
        }
    }
}
