package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.RechtsSeite
import de.firstresponder.einsatzstatistik.data.Bibliothek
import de.firstresponder.einsatzstatistik.data.LIZENZ_APACHE_2
import de.firstresponder.einsatzstatistik.data.LIZENZ_BSD_3_SKIA
import de.firstresponder.einsatzstatistik.data.RechtsText
import de.firstresponder.einsatzstatistik.data.Rechtliches
import de.firstresponder.einsatzstatistik.logik.datumDeutsch
import de.firstresponder.einsatzstatistik.logik.zeitpunktDeutsch

// ====================================================================== Seiten

/** Datenschutzerklärung, Nutzungsbedingungen oder Lizenzen als eigene Seite mit Zurück-Pfeil. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RechtsSeiteAnzeige(seite: RechtsSeite, system: String, projekt: String, onZurueck: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(seite.titel, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Einsatz-App · Stand ${Rechtliches.STAND_TEXT}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onZurueck) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { innen ->
        Box(Modifier.fillMaxSize().padding(innen), contentAlignment = Alignment.TopCenter) {
            when (seite) {
                RechtsSeite.DATENSCHUTZ -> TextSeite(Rechtliches.datenschutz(system, projekt))
                RechtsSeite.NUTZUNG -> TextSeite(Rechtliches.nutzungsbedingungen(system, projekt))
                RechtsSeite.LIZENZEN -> LizenzSeite(Rechtliches.bibliotheken(system), system)
            }
        }
    }
}

@Composable
private fun TextSeite(t: RechtsText) {
    LazyColumn(
        Modifier.widthIn(max = 680.dp).fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Kurz gesagt",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    t.kurzGesagt.forEach { Punkt(it, farbe = MaterialTheme.colorScheme.onPrimaryContainer) }
                }
            }
        }
        items(t.abschnitte) { a ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(a.ueberschrift, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                a.absaetze.forEach { absatz ->
                    if (absatz.startsWith("• ")) Punkt(absatz.removePrefix("• ")) else MitLinks(absatz)
                }
            }
        }
    }
}

@Composable
private fun Punkt(text: String, farbe: Color = MaterialTheme.colorScheme.onSurface) {
    Row {
        Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        MitLinks(text, farbe)
    }
}

/** Text, in dem Internetadressen (https://…) antippbar sind. */
@Composable
private fun MitLinks(text: String, farbe: Color = MaterialTheme.colorScheme.onSurface) {
    val linkFarbe = MaterialTheme.colorScheme.primary
    val inhalt = remember(text, linkFarbe) { linksMarkieren(text, linkFarbe) }
    Text(inhalt, style = MaterialTheme.typography.bodyMedium, color = farbe)
}

private val LINK = Regex("""https://[^\s)]+""")

private fun linksMarkieren(text: String, farbe: Color): AnnotatedString = buildAnnotatedString {
    var pos = 0
    val stil = TextLinkStyles(SpanStyle(color = farbe, textDecoration = TextDecoration.Underline))
    LINK.findAll(text).forEach { m ->
        val url = m.value.trimEnd('.', ',', ';', ':')
        append(text.substring(pos, m.range.first))
        withLink(LinkAnnotation.Url(url, stil)) { append(url.removePrefix("https://")) }
        pos = m.range.first + url.length
    }
    append(text.substring(pos))
}

@Composable
private fun LizenzSeite(bibliotheken: List<Bibliothek>, system: String) {
    LazyColumn(
        Modifier.widthIn(max = 680.dp).fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "Die Einsatz-App ist mit diesen freien Bibliotheken gebaut. Danke an alle, die daran mitarbeiten!",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        items(bibliotheken) { b ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(b.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("© ${b.urheber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Lizenz: ${b.lizenz}", style = MaterialTheme.typography.bodySmall)
                    MitLinks(b.link)
                }
            }
        }
        item { LizenzText("Apache License 2.0 – vollständiger Text", LIZENZ_APACHE_2) }
        if (system == "ios") {
            item { LizenzText("BSD-3-Clause (Skia) – vollständiger Text", LIZENZ_BSD_3_SKIA) }
        }
    }
}

@Composable
private fun LizenzText(titel: String, text: String) {
    var offen by rememberSaveable(titel) { mutableStateOf(false) }
    Card(
        onClick = { offen = !offen },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(titel, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Icon(if (offen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
            }
            if (offen) {
                Text(
                    text.trim('\n'),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ====================================================================== Karte unter „Mehr“

@Composable
fun RechtlichesKarte(vm: AppViewModel) {
    AbschnittKarte("Datenschutz & Rechtliches", icon = Icons.Filled.VerifiedUser) {
        Text(
            "Alles bleibt auf deinem Handy – außer du richtest „Cloud & KI“ ein. Keine Werbung, kein Tracking. Internet " +
                "sonst nur für Updates und, wenn GPS an ist, für den Ortsnamen.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Aktion(Icons.Filled.PrivacyTip, "Datenschutzerklärung", "Was die App speichert und was sie nie tut", aktiv = true) {
            vm.rechtsSeiteOeffnen(RechtsSeite.DATENSCHUTZ)
        }
        Aktion(Icons.Filled.Gavel, "Nutzungsbedingungen", "Zweck der App, Anbieter und Haftung", aktiv = true) {
            vm.rechtsSeiteOeffnen(RechtsSeite.NUTZUNG)
        }
        Aktion(Icons.Filled.Code, "Open-Source-Lizenzen", "Die freien Bibliotheken, mit denen die App gebaut ist", aktiv = true) {
            vm.rechtsSeiteOeffnen(RechtsSeite.LIZENZEN)
        }
        val k = vm.konto
        if (k != null && k.zugestimmt > 0) {
            Text(
                "Zugestimmt am ${zeitpunktDeutsch(k.zugestimmt)}" +
                    (if (k.rechtsstand.isNotBlank()) " (Fassung vom ${datumDeutsch(k.rechtsstand)})" else ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ====================================================================== Zustimmung

/** Häkchen bei der Registrierung: „Ich stimme … zu“, mit antippbaren Links zu den Texten. */
@Composable
fun ZustimmungZeile(zugestimmt: Boolean, onAendern: (Boolean) -> Unit, onLesen: (RechtsSeite) -> Unit) {
    val linkStil = TextLinkStyles(
        SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline),
    )
    val text = buildAnnotatedString {
        append("Ich habe die ")
        withLink(LinkAnnotation.Clickable("datenschutz", linkStil) { onLesen(RechtsSeite.DATENSCHUTZ) }) {
            append("Datenschutzerklärung")
        }
        append(" gelesen und stimme den ")
        withLink(LinkAnnotation.Clickable("nutzung", linkStil) { onLesen(RechtsSeite.NUTZUNG) }) {
            append("Nutzungsbedingungen")
        }
        append(" zu.")
    }
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = zugestimmt, role = Role.Checkbox, onValueChange = onAendern),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = zugestimmt, onCheckedChange = null, modifier = Modifier.padding(end = 12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Nach dem Update auf eine Version mit neuen Texten: einmal lesen und zustimmen. */
@Composable
fun ZustimmungDialog(erneut: Boolean, onLesen: (RechtsSeite) -> Unit, onZustimmen: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        icon = { Icon(Icons.Filled.PrivacyTip, contentDescription = null) },
        title = { Text("Datenschutz & Nutzungsbedingungen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (erneut) {
                        "Datenschutzerklärung und Nutzungsbedingungen sind für die neuen Funktionen (Cloud & KI) ergänzt. Kurz gesagt:"
                    } else {
                        "Die App hat eine Datenschutzerklärung und Nutzungsbedingungen. Kurz gesagt:"
                    },
                )
                Punkt("Alles bleibt auf deinem Handy – außer du richtest „Cloud & KI“ ein (Server bei Cloudflare in der EU).")
                Punkt("Eine KI wie ChatGPT oder Claude bekommt Daten nur, wenn du sie verbindest – Patientendaten, Adresse und Notiz nur mit deiner Freigabe.")
                Punkt("Sonst Internet nur für Updates – und, wenn GPS an ist, für den Ortsnamen.")
                Punkt("Keine Werbung, kein Tracking.")
                Punkt("GPS, Kalender, App-Sperre, Sicherung und Cloud & KI bleiben aus, bis du sie einschaltest.")
                Punkt("Keine Patientennamen oder genauen Adressen eintragen.")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onLesen(RechtsSeite.DATENSCHUTZ) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("Datenschutz lesen")
                    }
                    TextButton(onClick = { onLesen(RechtsSeite.NUTZUNG) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("Bedingungen lesen")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onZustimmen) { Text("Zustimmen") } },
    )
}

/** Kleine Links unter dem Willkommen-Bildschirm. */
@Composable
fun RechtsLinks(onLesen: (RechtsSeite) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onLesen(RechtsSeite.DATENSCHUTZ) }) { Text("Datenschutz", style = MaterialTheme.typography.bodySmall) }
        Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { onLesen(RechtsSeite.NUTZUNG) }) { Text("Nutzungsbedingungen", style = MaterialTheme.typography.bodySmall) }
    }
}
