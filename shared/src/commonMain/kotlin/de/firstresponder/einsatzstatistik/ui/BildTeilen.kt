package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.logik.MONATE_KURZ
import de.firstresponder.einsatzstatistik.logik.StatistikBild
import de.firstresponder.einsatzstatistik.logik.jetztLokal
import de.firstresponder.einsatzstatistik.logik.statistikBild
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.plattform.TeilDatei
import de.firstresponder.einsatzstatistik.plattform.Teilen
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste
import de.firstresponder.einsatzstatistik.plattform.alsPng
import de.firstresponder.einsatzstatistik.plattform.rememberTeilen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Größe des geteilten Bildes in Pixeln (Hochformat 4:5, wie es WhatsApp und Instagram gern haben). */
private const val BILD_BREITE = 1080
private const val BILD_HOEHE = 1350

/** Aussehen des Bildes – unabhängig davon, wie die App gerade eingestellt ist. */
enum class BildFarbe(val titel: String, internal val oben: Color, internal val unten: Color, internal val akzent: Color) {
    BLAU("Blau", Color(0xFF0E2A36), Color(0xFF0B1720), Color(0xFF8FE6FF)),
    NACHT("Nacht", Color(0xFF0C1026), Color(0xFF33206B), Color(0xFFFFD166)),
    ROT("Rot", Color(0xFF3A0D12), Color(0xFF1A0709), Color(0xFFFFB3AE)),
    GRUEN("Grün", Color(0xFF0E2F1E), Color(0xFF07180F), Color(0xFF9BE8A8)),
}

/** Seite „Statistik als Bild“: Zeitraum und Farbe wählen, Vorschau ansehen, teilen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BildTeilenSeite(vm: AppViewModel, daten: AppDaten, snackbar: SnackbarHostState, onZurueck: () -> Unit) {
    val zeitraeume = remember(daten.einsaetze) { vm.berichtZeitraeume() }
    var auswahl by rememberSaveable { mutableStateOf(0) }
    var farbe by rememberSaveable { mutableStateOf(BildFarbe.BLAU) }
    val zeitraum = zeitraeume.getOrElse(auswahl) { zeitraeume.first() }
    val bild = remember(daten.einsaetze, daten.dienste, zeitraum) { statistikBild(daten, zeitraum, jetztLokal()) }
    val ebene = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val teilen = rememberTeilen { vm.meldung(it) }
    var laeuft by remember { mutableStateOf(false) }
    ZurueckTaste { onZurueck() }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onZurueck) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                },
                title = { Text("Statistik als Bild", fontWeight = FontWeight.SemiBold) },
            )
        },
        bottomBar = {
            Button(
                enabled = !laeuft,
                onClick = {
                    laeuft = true
                    scope.launch {
                        try {
                            val foto = ebene.toImageBitmap()
                            val png = withContext(Dispatchers.Default) { foto.alsPng() }
                            teilen(Teilen(bild.titel, "", listOf(TeilDatei(bild.dateiname, "image/png", png))))
                        } catch (e: Exception) {
                            vm.meldung("Bild konnte nicht erstellt werden: ${e.message ?: "unbekannter Fehler"}")
                        } finally {
                            laeuft = false
                        }
                    }
                },
                modifier = Modifier
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(if (LocalGrosseKnoepfe.current) 72.dp else 56.dp),
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Bild teilen", style = MaterialTheme.typography.titleMedium)
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(zeitraeume.size) { i ->
                    FilterChip(selected = zeitraeume[i] == zeitraum, onClick = { auswahl = i }, label = { Text(zeitraeume[i].kurz) })
                }
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BildFarbe.entries) { f ->
                    FilterChip(
                        selected = f == farbe,
                        onClick = { farbe = f },
                        label = { Text(f.titel) },
                        leadingIcon = {
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .background(f.akzent, RoundedCornerShape(8.dp)),
                            )
                        },
                    )
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                StatistikBildAnsicht(
                    bild,
                    farbe,
                    Modifier
                        .widthIn(max = 420.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .bildAufzeichnen(ebene),
                )
            }
            Text(
                "Auf dem Bild stehen nur Zahlen – keine Orte, Namen, Stichwörter oder Angaben zu Patienten.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            )
        }
    }
}

/** Zeichnet den Inhalt für das geteilte Bild in fester Größe in [ebene] auf und zeigt ihn normal an. */
fun Modifier.bildAufzeichnen(ebene: GraphicsLayer): Modifier = drawWithContent {
    val faktor = BILD_BREITE / size.width
    ebene.record(size = IntSize(BILD_BREITE, BILD_HOEHE)) {
        scale(faktor, faktor, pivot = Offset.Zero) { this@drawWithContent.drawContent() }
    }
    drawContent()
}

/** Das Bild selbst, immer im gleichen Aufbau (360 × 450 Einheiten) – egal wie groß Bildschirm und Schrift sind. */
@Composable
fun StatistikBildAnsicht(b: StatistikBild, farbe: BildFarbe, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = "Vorschau: ${b.titel}, ${b.einsaetze} Einsätze, " + b.zahlen.joinToString { "${it.first} ${it.second}" }
            },
    ) {
        val dichte = Density(constraints.maxWidth / 360f, 1f)
        CompositionLocalProvider(LocalDensity provides dichte) {
            Column(
                Modifier
                    .size(360.dp, 450.dp)
                    .background(Brush.verticalGradient(listOf(farbe.oben, farbe.unten)))
                    .padding(28.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EinsatzLogo(farbe.akzent, farbe.oben, Modifier.offset(x = (-8).dp).size(40.dp))
                    Text(b.titel, color = Color.White, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
                }
                // Im Jahr brauchen die Säulen Platz – dann ist die Zahl etwas kleiner.
                val mitSaeulen = b.jeMonat.any { it > 0 }
                Spacer(Modifier.height(if (mitSaeulen) 4.dp else 10.dp))
                Text(
                    zahlDeutsch(b.einsaetze),
                    color = farbe.akzent,
                    fontSize = if (mitSaeulen) 66.sp else 84.sp,
                    lineHeight = if (mitSaeulen) 68.sp else 88.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(if (b.einsaetze == 1) "Einsatz" else "Einsätze", color = Color.White, fontSize = 20.sp, lineHeight = 24.sp)
                Spacer(Modifier.height(if (mitSaeulen) 10.dp else 16.dp))
                if (mitSaeulen) {
                    MonatsSaeulen(b.jeMonat, farbe.akzent, Modifier.fillMaxWidth().height(70.dp))
                    Spacer(Modifier.height(12.dp))
                }
                val zahlen = if (mitSaeulen) b.zahlen.take(4) else b.zahlen
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    zahlen.chunked(2).forEach { zeile ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            zeile.forEach { (name, wert) ->
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    Text(wert, color = Color.White, fontSize = 19.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(name, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1)
                                }
                            }
                            if (zeile.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("Einsatz-App · First Responder", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, lineHeight = 14.sp)
            }
        }
    }
}

/** Kleine Säulen je Monat, der stärkste Monat mit Zahl. */
@Composable
private fun MonatsSaeulen(werte: List<Int>, farbe: Color, modifier: Modifier) {
    val maximum = werte.max().coerceAtLeast(1)
    val spitze = werte.indexOf(maximum)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
        werte.forEachIndexed { i, n ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                if (i == spitze) Text(n.toString(), color = Color.White, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height((42 * n / maximum.toFloat()).coerceAtLeast(if (n > 0) 3f else 1f).dp)
                        .background(farbe.copy(alpha = if (n == 0) 0.25f else 1f), RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)),
                )
                Text(MONATE_KURZ[i].take(1), color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp, lineHeight = 13.sp, maxLines = 1)
            }
        }
    }
}
