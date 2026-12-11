package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationImportant
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.bericht.BerichtZeitraum
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.logik.kalenderTermin
import de.firstresponder.einsatzstatistik.logik.zeitpunktDeutsch
import de.firstresponder.einsatzstatistik.plattform.KalenderInfo
import de.firstresponder.einsatzstatistik.plattform.Teilen
import de.firstresponder.einsatzstatistik.plattform.rememberBenachrichtigungsErlaubnis
import de.firstresponder.einsatzstatistik.plattform.rememberEntsperren
import de.firstresponder.einsatzstatistik.plattform.rememberKalenderErlaubnis
import de.firstresponder.einsatzstatistik.plattform.rememberSicherungsDateiWaehlen
import de.firstresponder.einsatzstatistik.plattform.rememberSpeichernUnter
import de.firstresponder.einsatzstatistik.plattform.rememberStandortErlaubnis
import de.firstresponder.einsatzstatistik.plattform.rememberTeilen

/*
 * Karten unter „Mehr“ für die Funktionen ab Version 1.5.0: Erfassen, Schnellstart, Alarm-App,
 * GPS, Kalender, App-Sperre, automatische Sicherung, Bericht und Dienste.
 */

/** Zeile mit Symbol, Titel, Erklärung und Schalter; die ganze Zeile schaltet um. */
@Composable
internal fun SchalterZeile(
    icon: ImageVector,
    titel: String,
    text: String,
    an: Boolean,
    onAendern: (Boolean) -> Unit,
) {
    Zeile(
        onClick = { onAendern(!an) },
        links = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        rechts = { Switch(checked = an, onCheckedChange = onAendern) },
    ) {
        Text(titel, style = MaterialTheme.typography.bodyLarge)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Rote Zeile, wenn etwas fehlt (z. B. eine Erlaubnis), mit Knopf zum Beheben. */
@Composable
private fun WarnZeile(text: String, knopf: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Filled.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onClick) { Text(knopf) }
    }
}

/** Grüner Haken mit kurzem Text („Zugriff erlaubt“, „Zuletzt gesichert …“). */
@Composable
private fun OkZeile(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Erklaerung(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun KleinerHinweis(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// ============================================================================ Erfassen

/** „Beim Erfassen“: Besatzung merken und Erinnerung bei Lücken. */
@Composable
internal fun ErfassenKarte(vm: AppViewModel) {
    val benachrichtigung = rememberBenachrichtigungsErlaubnis()
    AbschnittKarte("Beim Erfassen", icon = Icons.Filled.EditNote) {
        SchalterZeile(
            icon = Icons.Filled.Groups,
            titel = "Besatzung merken",
            text = "Neue Einsätze bekommen die Besatzung des laufenden Dienstes – sonst die des letzten " +
                "Einsatzes, wenn er höchstens 12 Stunden her ist.",
            an = vm.besatzungMerken,
            onAendern = vm::besatzungMerkenSetzen,
        )
        SchalterZeile(
            icon = Icons.Filled.PendingActions,
            titel = "Erinnerung bei Lücken",
            text = "Fehlt nach dem Speichern noch etwas (z. B. Status 4 oder Transport), erinnert eine " +
                "Benachrichtigung eine Stunde später daran – nachts erst am Morgen.",
            an = vm.erinnerungAn,
            onAendern = { an ->
                vm.erinnerungSetzen(an)
                if (an && !benachrichtigung.erlaubt) benachrichtigung.anfragen { }
            },
        )
        if (vm.erinnerungAn && !benachrichtigung.erlaubt) {
            WarnZeile("Benachrichtigungen sind ausgeschaltet – so kommt keine Erinnerung.", "Erlauben") {
                benachrichtigung.anfragen { }
            }
        }
    }
}

// ============================================================================ Schnellstart

/** Schnellstart: App-Symbol gedrückt halten und (Android) Widget. */
@Composable
internal fun SchnellstartKarte(vm: AppViewModel) {
    val ios = vm.system == "ios"
    AbschnittKarte("Schnellstart", icon = Icons.Filled.Bolt) {
        Erklaerung(
            (if (ios) "App-Symbol auf dem Home-Bildschirm gedrückt halten" else "App-Symbol gedrückt halten") +
                ": Dort lassen sich „Neuer Einsatz“, „Status 3“, „Status 4“ und „Einsatzende“ direkt antippen.",
        )
        if (vm.widgetMoeglich) {
            Aktion(
                icon = Icons.Filled.Widgets,
                titel = "Widget auf den Startbildschirm legen",
                text = "Zeigt den laufenden Einsatz mit Uhr und den Knöpfen Status 3, Status 4 und Ende. " +
                    "Läuft kein Einsatz, startet ein Tipp einen neuen.",
                aktiv = true,
            ) { vm.widgetAnheften() }
        }
    }
}

// ============================================================================ Alarm-App

/** Alarm-App koppeln (nur Android): Benachrichtigung der Alarm-App startet einen Einsatz. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlarmKarte(vm: AppViewModel) {
    if (!vm.alarmMoeglich) return
    LaunchedEffect(vm.alarmAn) { vm.alarmAuffrischen() }
    AbschnittKarte("Alarm-App koppeln", icon = Icons.Filled.NotificationImportant, untertitel = "z. B. DIVERA 24/7 oder Alamos") {
        Erklaerung(
            "Kommt ein Alarm über deine Alarm-App, legt die Einsatz-App sofort einen laufenden Einsatz an – " +
                "mit Alarmzeit und, wenn im Text erkennbar, Stichwort, Alarmierung und Einsatznummer.",
        )
        SchalterZeile(
            icon = Icons.Filled.Alarm,
            titel = "Einsatz bei Alarm starten",
            text = "Läuft schon ein Einsatz, wird kein zweiter angelegt.",
            an = vm.alarmAn,
            onAendern = vm::alarmSetzen,
        )
        if (!vm.alarmAn && vm.alarmZugriff) {
            Aktion(
                icon = Icons.Filled.Security,
                titel = "Zugriff auf Benachrichtigungen entziehen",
                text = "Ausgeschaltet liest die App keine Benachrichtigungen. Brauchst du die Kopplung nicht mehr, " +
                    "schalte den Zugriff hier auch in Android aus.",
                aktiv = true,
            ) { vm.alarmZugriffOeffnen() }
        }
        if (vm.alarmAn) {
            if (vm.alarmZugriff) {
                OkZeile("Zugriff auf Benachrichtigungen ist erlaubt")
            } else {
                Aktion(
                    icon = Icons.Filled.Security,
                    titel = "Zugriff auf Benachrichtigungen erlauben",
                    text = "In der Liste „Einsatz-App“ einschalten. Ist der Schalter gesperrt: in den App-Infos " +
                        "oben rechts ⋮ › „Eingeschränkte Einstellungen zulassen“, dann noch einmal.",
                    aktiv = true,
                ) { vm.alarmZugriffOeffnen() }
            }
            Text("Welche App alarmiert?", style = MaterialTheme.typography.titleSmall)
            val gewaehlt = vm.alarmApps
            val namen = vm.alarmKandidaten.associate { it.paket to it.name }
            val alle = (vm.alarmKandidaten.map { it.paket } + gewaehlt).distinct()
            if (alle.isEmpty()) {
                KleinerHinweis(
                    "Noch keine Auswahl: Sobald die Alarm-App eine Benachrichtigung schickt (z. B. bei einem " +
                        "Probealarm), erscheint sie hier.",
                )
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    alle.forEach { paket ->
                        val an = paket in gewaehlt
                        FilterChip(
                            selected = an,
                            onClick = { vm.alarmAppUmschalten(paket) },
                            label = { Text(namen[paket] ?: paket) },
                            leadingIcon = if (an) {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            } else {
                                null
                            },
                        )
                    }
                }
                if (gewaehlt.isEmpty()) {
                    Text(
                        "Bitte die Alarm-App antippen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            TextButton(onClick = vm::alarmAuffrischen) { Text("Liste aktualisieren") }
            OutlinedTextField(
                value = vm.alarmWoerter,
                onValueChange = vm::alarmWoerterSetzen,
                label = { Text("Nur bei diesen Wörtern (optional)") },
                placeholder = { Text("z. B. Einsatz, Alarm") },
                supportingText = {
                    Text("Mehrere mit Komma trennen. Leer: jede Meldung der gewählten App startet einen Einsatz.")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ============================================================================ GPS

/** GPS: Kilometer & Ort – misst die Anfahrt zwischen Status 3 und Status 4. */
@Composable
internal fun GpsKarte(vm: AppViewModel) {
    if (!vm.gpsMoeglich) return
    val standort = rememberStandortErlaubnis()
    val ios = vm.system == "ios"
    AbschnittKarte("GPS: Kilometer & Ort", icon = Icons.Filled.Route) {
        Erklaerung(
            "Ab „Status 3“ misst das Handy die Strecke bis „Status 4“. Danach stehen Kilometer und Ort im " +
                "Einsatz, wenn die Felder noch leer sind. Die Adresse wird nur vorgeschlagen.",
        )
        SchalterZeile(
            icon = Icons.Filled.GpsFixed,
            titel = "Anfahrt per GPS messen",
            text = "Nur bei einem laufenden Einsatz zwischen Status 3 und Status 4.",
            an = vm.gpsAn,
            onAendern = { an ->
                if (an && !standort.erteilt) {
                    standort.anfragen { ok ->
                        vm.gpsSetzen(ok)
                        if (!ok) vm.meldung("Ohne Standort-Erlaubnis kann die App nicht messen.")
                    }
                } else {
                    vm.gpsSetzen(an)
                }
            },
        )
        if (vm.gpsAn && !standort.erteilt) {
            WarnZeile("Der Standort ist nicht erlaubt – so wird nichts gemessen.", "Erlauben") { standort.anfragen { } }
        }
        KleinerHinweis(
            (if (ios) "Beim Fragen „Beim Verwenden der App erlauben“ wählen. " else "") +
                "Die Strecke wird nur auf dem Handy berechnet, Standorte werden nicht gespeichert. Nur für den " +
                "Ortsnamen fragt das Handy einmal seinen Kartendienst (${if (ios) "Apple" else "meist Google"}).",
        )
    }
}

// ============================================================================ Kalender

/** Kalender: gespeicherte Einsätze als Termin eintragen. */
@Composable
internal fun KalenderKarte(vm: AppViewModel, daten: AppDaten) {
    if (!vm.kalenderMoeglich) return
    val kalender = rememberKalenderErlaubnis()
    var auswahl by remember { mutableStateOf(false) }
    var alleFragen by remember { mutableStateOf(false) }
    val moeglich = remember(daten.einsaetze) { daten.einsaetze.count { kalenderTermin(it) != null } }

    fun auswaehlen() {
        kalender.anfragen { ok ->
            if (ok) {
                vm.kalenderLaden()
                auswahl = true
            } else {
                vm.meldung("Ohne Kalender-Erlaubnis kann die App nichts eintragen.")
            }
        }
    }

    AbschnittKarte("Kalender", icon = Icons.Filled.EditCalendar) {
        Erklaerung(
            "Gespeicherte Einsätze erscheinen als Termin im Kalender des Handys – mit Stichwort, Ort, Uhrzeiten, " +
                "Einsatznummer und Fahrzeug. Adresse, Notiz, Besatzung und Angaben zum Patienten kommen nicht hinein. " +
                "Ein Kalender mit Konto (z. B. Google) gleicht die Termine mit diesem Anbieter ab.",
        )
        SchalterZeile(
            icon = Icons.Filled.EventAvailable,
            titel = "Einsätze in den Kalender eintragen",
            text = if (vm.kalenderAn && vm.kalenderName.isNotBlank()) "Kalender: ${vm.kalenderName}" else "Danach einen Kalender wählen",
            an = vm.kalenderAn,
            onAendern = { an ->
                when {
                    !an -> vm.kalenderSetzen(false)
                    kalender.erteilt && vm.kalenderName.isNotBlank() -> vm.kalenderSetzen(true)
                    else -> auswaehlen()
                }
            },
        )
        if (vm.kalenderAn) {
            if (!kalender.erteilt) {
                WarnZeile("Der Kalender ist nicht erlaubt – so wird nichts eingetragen.", "Erlauben") { kalender.anfragen { } }
            }
            Aktion(
                icon = Icons.Filled.CalendarMonth,
                titel = "Anderen Kalender wählen",
                text = "Zurzeit: ${vm.kalenderName.ifBlank { "keiner" }}",
                aktiv = true,
            ) { auswaehlen() }
            Aktion(
                icon = Icons.Filled.History,
                titel = "Bisherige Einsätze eintragen",
                text = "$moeglich Einsätze mit Datum und Alarmzeit. Schon eingetragene werden nur aktualisiert.",
                aktiv = !vm.arbeitet && moeglich > 0,
            ) { alleFragen = true }
        }
    }

    if (auswahl) {
        KalenderAuswahlDialog(
            liste = vm.kalenderListe,
            gewaehlt = vm.kalenderName,
            onWahl = { k ->
                vm.kalenderWaehlen(k)
                auswahl = false
            },
            onAbbrechen = { auswahl = false },
        )
    }
    if (alleFragen) {
        BestaetigenDialog(
            titel = "Alle Einsätze eintragen?",
            text = "$moeglich Einsätze kommen als Termin in den Kalender „${vm.kalenderName}“. " +
                "Das lässt sich nur im Kalender selbst wieder entfernen.",
            bestaetigen = "Eintragen",
            onOk = {
                alleFragen = false
                vm.kalenderAlleEintragen()
            },
            onAbbrechen = { alleFragen = false },
        )
    }
}

@Composable
private fun KalenderAuswahlDialog(
    liste: List<KalenderInfo>?,
    gewaehlt: String,
    onWahl: (KalenderInfo) -> Unit,
    onAbbrechen: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text("Kalender wählen") },
        text = {
            when {
                liste == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Kalender werden geladen …")
                }
                liste.isEmpty() -> Text("Kein Kalender gefunden, in den die App schreiben darf.")
                else -> LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(liste, key = { it.id }) { k ->
                        Zeile(
                            onClick = { onWahl(k) },
                            links = { RadioButton(selected = k.name == gewaehlt, onClick = { onWahl(k) }) },
                        ) {
                            Text(k.name, style = MaterialTheme.typography.bodyLarge)
                            if (k.konto.isNotBlank() && k.konto != k.name) {
                                Text(k.konto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )
}

// ============================================================================ App-Sperre

private val SPERR_ZEITEN = listOf(0 to "Sofort", 1 to "1 Minute", 5 to "5 Minuten", 15 to "15 Minuten", 60 to "1 Stunde")

/** App-Sperre mit Fingerabdruck, Face ID oder der Displaysperre des Handys. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SperreKarte(vm: AppViewModel) {
    val entsperren = rememberEntsperren()
    AbschnittKarte("App-Sperre", icon = Icons.Filled.Fingerprint) {
        SchalterZeile(
            icon = Icons.Filled.Lock,
            titel = "App sperren",
            text = "Beim Öffnen mit ${entsperren.art} bestätigen. Benachrichtigung, Widget und Schnellstart " +
                "funktionieren auch gesperrt.",
            an = vm.sperreAn,
            onAendern = { an ->
                when {
                    !an -> vm.sperreSetzen(false)
                    !entsperren.moeglich -> vm.meldung(
                        "Bitte zuerst im Handy eine Displaysperre einrichten (PIN, Muster, Fingerabdruck oder Face ID).",
                    )
                    else -> {
                        vm.entsperrenGestartet()
                        entsperren.starten { ok, hinweis ->
                            if (ok) {
                                vm.sperreSetzen(true)
                                vm.meldung("App-Sperre ist an")
                            } else if (hinweis != null) {
                                vm.meldung(hinweis)
                            }
                        }
                    }
                }
            },
        )
        if (vm.sperreAn) {
            Text(
                "Wieder sperren, wenn die App so lange nicht offen war:",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SPERR_ZEITEN.forEach { (minuten, text) ->
                    FilterChip(
                        selected = vm.sperreMinuten == minuten,
                        onClick = { vm.sperreMinutenSetzen(minuten) },
                        label = { Text(text) },
                    )
                }
            }
        }
    }
}

// ============================================================================ Sicherung

/** Automatische Sicherung nach jeder Änderung (Standardordner oder eigene Datei). */
@Composable
internal fun SicherungKarte(vm: AppViewModel) {
    val waehlen = rememberSicherungsDateiWaehlen { ziel, name -> vm.sicherungZielSetzen(ziel, name) }
    val ios = vm.system == "ios"
    val ort = vm.sicherungZielName.ifBlank { vm.sicherungStandardOrt }
    AbschnittKarte("Automatische Sicherung", icon = Icons.Filled.CloudUpload) {
        Erklaerung(
            "Nach jeder Änderung speichert die App alle Daten als Sicherungsdatei – dazu eine je Monat. " +
                "So geht beim Handywechsel oder bei einem Defekt nichts verloren.",
        )
        SchalterZeile(
            icon = Icons.Filled.Backup,
            titel = "Automatisch sichern",
            text = if (ort.isBlank()) "Danach eine Datei wählen" else "Speicherort: $ort",
            an = vm.sicherungAn,
            onAendern = { an ->
                if (an && ort.isBlank() && waehlen != null) waehlen() else vm.sicherungSetzen(an)
            },
        )
        if (vm.sicherungAn) {
            val fehler = vm.sicherungFehler
            when {
                fehler != null -> WarnZeile("Letzte Sicherung fehlgeschlagen: $fehler", "Nochmal") { vm.sicherungJetzt() }
                vm.sicherungZuletzt > 0 -> OkZeile("Zuletzt gesichert: ${zeitpunktDeutsch(vm.sicherungZuletzt)}")
            }
            if (waehlen != null) {
                Aktion(
                    icon = Icons.Filled.FolderOpen,
                    titel = "Eigene Datei wählen",
                    text = "z. B. in Google Drive oder OneDrive – dann liegt die Sicherung auch außerhalb des Handys.",
                    aktiv = true,
                ) { waehlen() }
            }
            if (vm.sicherungZielName.isNotBlank() && vm.sicherungStandardOrt.isNotBlank()) {
                Aktion(
                    icon = Icons.Filled.RestartAlt,
                    titel = "Zurück zum Standardort",
                    text = vm.sicherungStandardOrt,
                    aktiv = true,
                ) { vm.sicherungZielZuruecksetzen() }
            }
            Aktion(
                icon = Icons.Filled.Sync,
                titel = "Jetzt sichern",
                text = "Sofort eine Sicherung schreiben",
                aktiv = true,
            ) { vm.sicherungJetzt() }
            KleinerHinweis(
                "Wiederherstellen: oben „Excel, Backup oder Einladung öffnen“ und die Sicherungsdatei wählen. " +
                    "Die Datei ist nicht verschlüsselt – nicht an Fremde weitergeben." +
                    if (ios) " Ist das iCloud-Backup des iPhones an, ist der Ordner dort mit gesichert." else "",
            )
        }
    }
}

// ============================================================================ Bericht & Dienste

/** „Auswertung“: PDF-Bericht und Dienste & Stunden. */
@Composable
internal fun AuswertungKarte(vm: AppViewModel, onBericht: () -> Unit) {
    AbschnittKarte("Bericht & Dienste") {
        Aktion(
            icon = Icons.Filled.PictureAsPdf,
            titel = "Bericht als PDF",
            text = "Monats- oder Jahresbericht mit Kennzahlen, Diagrammen und Einsatzliste – zum Ausdrucken oder Weitergeben.",
            aktiv = !vm.arbeitet,
        ) { onBericht() }
        Aktion(
            icon = Icons.Filled.WorkHistory,
            titel = "Dienste & Stunden",
            text = "Bereitschaftsdienste beginnen, beenden oder nachtragen – mit Stunden im Jahr.",
            aktiv = true,
        ) { vm.dienstSeiteOeffnen() }
    }
}

/**
 * Auswahl für den PDF-Bericht: Zeitraum wählen, dann teilen oder speichern. Teilen und Speichern
 * hängen hier und nicht am Dialog, damit sie fertig werden, auch wenn der Dialog schon zu ist.
 */
@Composable
internal fun BerichtWahl(vm: AppViewModel, daten: AppDaten, offen: Boolean, onSchliessen: () -> Unit) {
    var zeitraum by remember { mutableStateOf<BerichtZeitraum?>(null) }
    val teilen = rememberTeilen { vm.meldung(it) }
    val speichern = rememberSpeichernUnter("application/pdf") { ausgabe ->
        zeitraum?.let { vm.berichtSpeichern(it, ausgabe) }
    }
    if (!offen) return
    val zeitraeume = remember(daten.einsaetze) { vm.berichtZeitraeume() }
    val gewaehlt = zeitraum?.takeIf { it in zeitraeume } ?: zeitraeume.firstOrNull()
    AlertDialog(
        onDismissRequest = onSchliessen,
        title = { Text("Bericht als PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KleinerHinweis("Kennzahlen, Diagramme, Bestwerte, Dienste und die Einsatzliste – ohne Adressen und Notizen.")
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items(zeitraeume, key = { "${it.jahr}-${it.monat}" }) { z ->
                        val n = daten.einsaetze.count { it.nummer.isNotBlank() && z.umfasst(it) }
                        Zeile(
                            onClick = { zeitraum = z },
                            links = { RadioButton(selected = gewaehlt == z, onClick = { zeitraum = z }) },
                        ) {
                            Text(z.kurz, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (n == 1) "1 Einsatz" else "$n Einsätze",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(
                    enabled = gewaehlt != null,
                    onClick = {
                        val z = gewaehlt ?: return@TextButton
                        zeitraum = z
                        speichern(z.dateiname)
                        onSchliessen()
                    },
                ) { Text("Speichern") }
                TextButton(
                    enabled = gewaehlt != null,
                    onClick = {
                        val z = gewaehlt ?: return@TextButton
                        zeitraum = z
                        vm.berichtTeilen(z) { datei -> teilen(Teilen(z.titel, "${z.titel} aus der Einsatz-App", listOf(datei))) }
                        onSchliessen()
                    },
                ) { Text("Teilen") }
            }
        },
        dismissButton = { TextButton(onClick = onSchliessen) { Text("Abbrechen") } },
    )
}
