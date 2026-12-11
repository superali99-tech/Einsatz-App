package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.logik.MONATE_KURZ
import de.firstresponder.einsatzstatistik.logik.RueckblickSeite
import de.firstresponder.einsatzstatistik.logik.Vergleichswert
import de.firstresponder.einsatzstatistik.logik.Vorjahresvergleich
import de.firstresponder.einsatzstatistik.logik.WOCHENTAGE
import de.firstresponder.einsatzstatistik.logik.WOCHENTAGE_KURZ
import de.firstresponder.einsatzstatistik.logik.jahresrueckblick
import de.firstresponder.einsatzstatistik.logik.jetztLokal
import de.firstresponder.einsatzstatistik.logik.prozentDeutsch
import de.firstresponder.einsatzstatistik.logik.stundenFuer
import de.firstresponder.einsatzstatistik.logik.tagUndNacht
import de.firstresponder.einsatzstatistik.logik.veraenderung
import de.firstresponder.einsatzstatistik.logik.werktagUndWochenende
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

// ------------------------------------------------------------------ Einsatz-Uhr

/**
 * Wochentage zum An- und Abwählen: alle sieben gleich breit in einer Zeile (erst bei sehr großer
 * Schrift umbrechend). Gewählt = gefüllt, sonst nur umrandet; TalkBack sagt den ganzen Namen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WochentagWahl(tage: Set<Int>, onWechsel: (Int) -> Unit) {
    val farben = MaterialTheme.colorScheme
    val form = RoundedCornerShape(8.dp)
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        WOCHENTAGE_KURZ.forEachIndexed { i, name ->
            val t = i + 1
            val an = t in tage
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(form)
                    .background(if (an) farben.secondaryContainer else Color.Transparent)
                    .border(1.dp, if (an) farben.secondaryContainer else farben.outline, form)
                    .toggleable(value = an, role = Role.Checkbox, onValueChange = { onWechsel(t) })
                    .semantics { contentDescription = WOCHENTAGE[i] }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (an) farben.onSecondaryContainer else farben.onSurfaceVariant,
                    fontWeight = if (an) FontWeight.Bold else null,
                    maxLines = 1,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
        }
    }
}

/**
 * Einsatz-Uhr: 24 Stunden im Kreis, je Stunde ein Balken (länger = mehr Alarme). Der Zeiger zeigt
 * die aktuelle Uhrzeit. Wochentage lassen sich auswählen; Antippen einer Stunde zeigt die Zahl.
 */
@Composable
fun EinsatzUhr(matrix: List<IntArray>) {
    var tage by remember { mutableStateOf(emptySet<Int>()) }
    var gewaehlt by remember { mutableStateOf<Int?>(null) }
    val stunden = remember(matrix, tage) { stundenFuer(matrix, tage) }
    val summe = stunden.sum()
    val maximum = stunden.maxOrNull() ?: 0
    val spitze = if (summe > 0) stunden.indices.maxByOrNull { stunden[it] } else null
    val (tag, nacht) = tagUndNacht(stunden)
    val (werktag, wochenende) = remember(matrix) { werktagUndWochenende(matrix) }
    val vorschau = LocalInspectionMode.current
    // Zeiger: aktuelle Uhrzeit, jede Minute aufgefrischt (in Vorschauen fest).
    val jetzt by produceState(if (vorschau) 14f + 20f / 60f else jetztLokal().let { it.hour + it.minute / 60f }) {
        if (!vorschau) {
            while (true) {
                delay(60_000)
                value = jetztLokal().let { it.hour + it.minute / 60f }
            }
        }
    }
    val farben = LocalDiagrammFarben.current
    val balken = farben.reihen[0]
    val zeigerFarbe = MaterialTheme.colorScheme.onSurface
    val flaeche = MaterialTheme.colorScheme.surfaceContainer
    val textFarbe = MaterialTheme.colorScheme.onSurfaceVariant
    val messer = rememberTextMeasurer()
    val beschriftung = MaterialTheme.typography.labelSmall.copy(color = textFarbe)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WochentagWahl(tage) { t -> tage = if (t in tage) tage - t else tage + t }
        val beschreibung = when {
            summe == 0 -> "Keine Alarmzeiten erfasst"
            spitze != null -> "Einsatz-Uhr: die meisten Alarme zwischen $spitze und ${(spitze + 1) % 24} Uhr (${stunden[spitze]} von $summe)"
            else -> ""
        }
        Box(
            Modifier
                .fillMaxWidth()
                .semantics { contentDescription = beschreibung },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(summe) {
                            detectTapGestures { pos ->
                                val mitte = Offset(size.width / 2f, size.height / 2f)
                                val d = pos - mitte
                                val abstand = sqrt(d.x * d.x + d.y * d.y)
                                val aussen = size.width / 2f
                                if (abstand < aussen * 0.18f || abstand > aussen) {
                                    gewaehlt = null
                                } else {
                                    // 0 Uhr oben, im Uhrzeigersinn
                                    var winkel = (atan2(d.y, d.x) * 180f / PI.toFloat()) + 90f
                                    if (winkel < 0f) winkel += 360f
                                    val h = floor(winkel / 15f).toInt().coerceIn(0, 23)
                                    gewaehlt = if (gewaehlt == h) null else h
                                }
                            }
                        },
                ) {
                    val mitte = center
                    val rAussen = size.minDimension / 2f
                    val rText = rAussen - 10.dp.toPx()
                    val rMax = rAussen - 22.dp.toPx()
                    val rInnen = rMax * 0.34f
                    // Hilfskreise: Grundlinie und Maximum
                    drawCircle(farben.gitter, radius = rInnen, center = mitte, style = Stroke(1.dp.toPx()))
                    drawCircle(farben.gitter, radius = rMax, center = mitte, style = Stroke(1.dp.toPx()))
                    for (h in 0 until 24) {
                        val n = stunden[h]
                        val anteil = if (maximum > 0) n.toFloat() / maximum else 0f
                        if (n > 0) {
                            val r = rInnen + (rMax - rInnen) * anteil
                            val start = h * 15f - 90f + 1f
                            val pfad = Path().apply {
                                arcTo(Rect(mitte, r), start, 13f, forceMoveTo = true)
                                arcTo(Rect(mitte, rInnen), start + 13f, -13f, forceMoveTo = false)
                                close()
                            }
                            val alpha = if (gewaehlt == null || gewaehlt == h) 1f else 0.4f
                            drawPath(pfad, balken.copy(alpha = alpha))
                        }
                    }
                    // Stunden 0, 3, 6 … außen
                    for (h in 0 until 24 step 3) {
                        val w = (h * 15f - 90f) * PI.toFloat() / 180f
                        val text = messer.measure(h.toString(), beschriftung)
                        drawText(
                            text,
                            topLeft = Offset(
                                mitte.x + rText * cos(w) - text.size.width / 2f,
                                mitte.y + rText * sin(w) - text.size.height / 2f,
                            ),
                        )
                    }
                    // Zeiger: jetzt
                    val wz = (jetzt * 15f - 90f) * PI.toFloat() / 180f
                    val ende = Offset(mitte.x + (rMax + 4.dp.toPx()) * cos(wz), mitte.y + (rMax + 4.dp.toPx()) * sin(wz))
                    val anfang = Offset(mitte.x + rInnen * 0.55f * cos(wz), mitte.y + rInnen * 0.55f * sin(wz))
                    drawLine(zeigerFarbe, anfang, ende, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(flaeche, radius = 5.dp.toPx(), center = ende)
                    drawCircle(zeigerFarbe, radius = 3.5.dp.toPx(), center = ende)
                }
                // Mitte: Summe oder gewählte Stunde
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val h = gewaehlt
                    if (h != null) {
                        Text(zahlDeutsch(stunden[h]), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        Text("$h–${(h + 1) % 24} Uhr", style = MaterialTheme.typography.labelMedium, color = textFarbe)
                    } else {
                        Text(zahlDeutsch(summe), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        Text(if (summe == 1) "Alarm" else "Alarme", style = MaterialTheme.typography.labelMedium, color = textFarbe)
                    }
                }
            }
        }
        Text(
            gewaehlt?.let { h ->
                "$h:00–$h:59 Uhr: ${stunden[h]} ${if (stunden[h] == 1) "Einsatz" else "Einsätze"}" +
                    if (summe > 0) " · ${prozentDeutsch(stunden[h].toDouble() / summe)}" else ""
            } ?: "Stunde antippen für Details · Zeiger = jetzt",
            style = MaterialTheme.typography.bodyMedium,
            color = if (gewaehlt != null) MaterialTheme.colorScheme.onSurface else textFarbe,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        KennzahlRaster(
            listOf(
                Triple("Tagsüber", zahlDeutsch(tag), "6–22 Uhr" + if (summe > 0) " · ${prozentDeutsch(tag.toDouble() / summe)}" else ""),
                Triple("Nachts", zahlDeutsch(nacht), "22–6 Uhr" + if (summe > 0) " · ${prozentDeutsch(nacht.toDouble() / summe)}" else ""),
                Triple("Werktage", zahlDeutsch(werktag), "Mo–Fr, alle Stunden"),
                Triple("Wochenende", zahlDeutsch(wochenende), "Sa und So, alle Stunden"),
            ),
        )
    }
}

// ------------------------------------------------------------------ Vergleich mit dem Vorjahr

private fun Vergleichswert.text(wert: Double?): String =
    wert?.let { zahlDeutsch(it, nachkomma) + if (einheit.isEmpty()) "" else " $einheit" } ?: "–"

/** Kennzahlen dieses Jahres gegen den gleichen Zeitraum im Vorjahr, dazu die aufsummierten Einsätze je Monat. */
@Composable
fun VorjahrInhalt(v: Vorjahresvergleich) {
    val farben = LocalDiagrammFarben.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.padding(bottom = 4.dp)) {
            Text("", Modifier.weight(1.3f))
            Text(v.jahr.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            Text((v.jahr - 1).toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            Text("", Modifier.weight(1.1f))
        }
        v.werte.forEachIndexed { i, w ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier
                    .padding(vertical = 6.dp)
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(w.titel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1.3f))
                Text(w.text(w.jetzt), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                Text(w.text(w.vorher), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                Text(
                    veraenderung(w) ?: "",
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1.1f),
                )
            }
        }
    }
    if (v.kumuliertVorjahr.last() > 0 || (v.kumuliert.lastOrNull() ?: 0) > 0) {
        Text("Einsätze aufsummiert", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        Legende(listOf(farben.reihen[0] to v.jahr.toString(), farben.nebensache to (v.jahr - 1).toString()))
        val jetzt = v.kumuliert + List(12 - v.kumuliert.size) { v.kumuliert.lastOrNull() ?: 0 }
        LinienDiagramm(
            reihen = listOf(jetzt, v.kumuliertVorjahr),
            reihenFarben = listOf(farben.reihen[0], farben.nebensache),
            enden = listOf(v.kumuliert.size, 12),
            xBeschriftung = { if (it % 3 == 0) MONATE_KURZ[it] else "" },
            detail = { m ->
                val a = if (m < v.kumuliert.size) zahlDeutsch(v.kumuliert[m]) else "–"
                "bis Ende ${MONATE_KURZ[m]}: ${v.jahr}: $a · ${v.jahr - 1}: ${zahlDeutsch(v.kumuliertVorjahr[m])}"
            },
        )
    }
}

// ------------------------------------------------------------------ Jahresrückblick

/** Jahresrückblick zum Durchwischen: eine Karte je Thema, unten Punkte und Weiter. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Jahresrueckblick(daten: AppDaten, jahr: Int, ich: String?, onZurueck: () -> Unit) {
    val seiten by produceState<List<RueckblickSeite>?>(null, daten, jahr, ich) {
        value = if (daten.einsaetze.size > HINTERGRUND_AB) {
            withContext(Dispatchers.Default) { jahresrueckblick(daten, jahr, ich) }
        } else {
            jahresrueckblick(daten, jahr, ich)
        }
    }
    ZurueckTaste { onZurueck() }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onZurueck) { Icon(Icons.Filled.Close, contentDescription = "Schließen") }
                },
                title = { Text("Jahresrückblick $jahr", fontWeight = FontWeight.SemiBold) },
            )
        },
    ) { padding ->
        val liste = seiten
        when {
            liste == null -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            liste.isEmpty() -> LeerZustand(
                icon = Icons.Filled.AutoAwesome,
                titel = "Keine Einsätze in $jahr",
                text = "Für dieses Jahr gibt es noch nichts zurückzublicken.",
                modifier = Modifier.padding(padding),
            )
            else -> RueckblickSeiten(liste, Modifier.padding(padding), onZurueck)
        }
    }
}

@Composable
private fun RueckblickSeiten(liste: List<RueckblickSeite>, modifier: Modifier, onFertig: () -> Unit) {
    val pager = rememberPagerState { liste.size }
    val scope = rememberCoroutineScope()
    Column(
        modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        HorizontalPager(
            state = pager,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.weight(1f),
        ) { i ->
            RueckblickKarte(liste[i], i, liste.size)
        }
        // Punkte: wo man gerade ist
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .semantics { contentDescription = "Seite ${pager.currentPage + 1} von ${liste.size}" },
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(liste.size) { i ->
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(if (i == pager.currentPage) 10.dp else 8.dp)
                        .background(
                            if (i == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            CircleShape,
                        ),
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                enabled = pager.currentPage > 0,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Zurück")
            }
            val letzte = pager.currentPage == liste.size - 1
            Button(
                onClick = { if (letzte) onFertig() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (letzte) "Fertig" else "Weiter")
                if (!letzte) {
                    Spacer(Modifier.size(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun RueckblickKarte(s: RueckblickSeite, nummer: Int, gesamt: Int) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "${nummer + 1} / $gesamt",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.clearAndSetSemantics { },
            )
            Text(s.ueberschrift, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            Text(
                s.gross,
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(s.text, style = MaterialTheme.typography.titleMedium)
            if (s.liste.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                s.liste.forEachIndexed { i, (titel, wert) ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .semantics(mergeDescendants = true) {},
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(titel, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(wert, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
                    }
                }
            }
        }
    }
}

/** Eintrag auf der Übersicht, der den Jahresrückblick öffnet. */
@Composable
fun RueckblickEinstieg(jahr: Int, onOeffnen: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        shape = RoundedCornerShape(20.dp),
        onClick = onOeffnen,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Jahresrückblick $jahr", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Dein Jahr in Zahlen – zum Durchwischen", style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
        }
    }
}
