package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationImportant
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.ExtraSeite
import de.firstresponder.einsatzstatistik.MehrKarte
import de.firstresponder.einsatzstatistik.MehrSeite
import de.firstresponder.einsatzstatistik.RechtsSeite
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.logik.Suchbar
import de.firstresponder.einsatzstatistik.logik.heute
import de.firstresponder.einsatzstatistik.logik.neujahr

/** Wege, die aus „Mehr“ herausführen (für die Kacheln und die Suche). */
internal class MehrWege(
    val vm: AppViewModel,
    val bereich: (Bereich) -> Unit = {},
    val ziele: () -> Unit = {},
    val rueckblick: () -> Unit = {},
    val bericht: () -> Unit = {},
)

/** Eine Funktion der App, wie die Suche unter „Mehr“ sie findet. */
internal class Funktion(
    override val titel: String,
    override val text: String,
    /** Andere Wörter, unter denen man sie sucht. */
    override val worte: String,
    /** Wo sie steht, z. B. „Mehr › Aussehen“. */
    val ort: String,
    val icon: ImageVector,
    val oeffnen: (MehrWege) -> Unit,
) : Suchbar

private fun mehr(titel: String, text: String, worte: String, icon: ImageVector, karte: MehrKarte) =
    Funktion(titel, text, worte, "Mehr › ${karte.seite.titel}", icon) { it.vm.mehrKarteOeffnen(karte) }

private fun stammdaten(titel: String, text: String, worte: String, icon: ImageVector, seite: String) =
    Funktion(titel, text, worte, "Stammdaten", icon) {
        it.vm.stammdatenSeiteOeffnen(seite)
        it.bereich(Bereich.STAMMDATEN)
    }

/** Alles, was die Funktionssuche kennt – nur, was es auf diesem Handy auch gibt. */
internal fun funktionen(vm: AppViewModel): List<Funktion> = buildList {
    // ---------------- Einsätze
    add(Funktion("Neuer Einsatz", "Einen Einsatz erfassen", "anlegen eintragen starten hinzufügen alarm schreiben", "Start", Icons.Filled.Add) { it.vm.neuerEinsatz() })
    add(Funktion("Einsatz per Sprache", "Sagen statt tippen", "diktieren sprechen mikrofon spracheingabe", "Start", Icons.Filled.Mic) { it.vm.spracheOeffnen() })
    add(Funktion("Alarmtext einfügen", "Einsatz aus einer Alarm-Nachricht anlegen", "kopieren sms pager melder divera alamos", "Start", Icons.Filled.ContentPaste) { it.vm.alarmTextOeffnen() })
    add(Funktion("Einsätze suchen und filtern", "Liste aller Einsätze", "finden sortieren bearbeiten ändern löschen liste einsatz", "Einsätze", Icons.AutoMirrored.Filled.ListAlt) { it.bereich(Bereich.EINSAETZE) })
    add(stammdaten("Vorlagen", "Häufige Einsätze mit einem Tipp ausfüllen", "vorlage muster schnell", Icons.Filled.Bookmarks, "vorlagen"))

    // ---------------- Dienst
    add(Funktion("Dienste & Stunden", "Dienst beginnen, beenden oder nachtragen", "bereitschaft schicht arbeitszeit dienstplan dienststunden", "Mehr › ${MehrSeite.DIENST.titel}", Icons.Filled.WorkHistory) { it.vm.dienstSeiteOeffnen() })
    add(Funktion("Checklisten", "Fahrzeugcheck, Desinfektion und eigene Listen", "abhaken prüfen fahrzeug check hygiene", "Mehr › ${MehrSeite.DIENST.titel}", Icons.Filled.Checklist) { it.vm.extraSeiteOeffnen(ExtraSeite.CHECKLISTEN) })
    add(Funktion("Auffüllen", "Verbrauchtes Material nachfüllen", "material verbrauch bestand nachfüllen verbandsmaterial", "Mehr › ${MehrSeite.DIENST.titel}", Icons.Filled.Inventory2) { it.vm.extraSeiteOeffnen(ExtraSeite.MATERIAL) })
    add(Funktion("Fortbildungen & Fristen", "Stunden sammeln, an ablaufende Nachweise erinnern", "lehrgang nachweis zertifikat führerschein ablauf termin schulung", "Mehr › ${MehrSeite.DIENST.titel}", Icons.Filled.School) { it.vm.extraSeiteOeffnen(ExtraSeite.FRISTEN) })

    // ---------------- Auswertung
    add(Funktion("Statistik", "Zahlen und Diagramme", "auswertung diagramm grafik zahlen übersicht jahreskalender einsatzuhr", "Statistik", Icons.Filled.BarChart) { it.bereich(Bereich.STATISTIK) })
    add(Funktion("Bericht als PDF", "Monats- oder Jahresbericht", "drucken monatsbericht jahresbericht ausdrucken", "Mehr › ${MehrSeite.BERICHTE.titel}", Icons.Filled.PictureAsPdf) { it.bericht() })
    add(Funktion("Statistik als Bild", "Zahlen für WhatsApp und Status", "teilen foto whatsapp bild verschicken", "Mehr › ${MehrSeite.BERICHTE.titel}", Icons.Filled.Image) { it.vm.extraSeiteOeffnen(ExtraSeite.BILD) })
    add(Funktion("Erfolge", "Abzeichen in Bronze, Silber und Gold", "abzeichen pokal medaille auszeichnung", "Mehr › ${MehrSeite.BERICHTE.titel}", Icons.Filled.EmojiEvents) { it.vm.extraSeiteOeffnen(ExtraSeite.ERFOLGE) })
    add(Funktion("Eigene Ziele", "Zum Beispiel 40 Dienststunden im Monat", "ziel ring vornehmen", "Mehr › ${MehrSeite.BERICHTE.titel}", Icons.Filled.Flag) { it.ziele() })
    add(Funktion("Jahresrückblick", "Das Jahr zum Durchwischen", "rückblick jahr zusammenfassung", "Mehr › ${MehrSeite.BERICHTE.titel}", Icons.Filled.Replay) { it.rueckblick() })

    // ---------------- Daten
    add(mehr("Excel-Datei exportieren", "Alle Einsätze als Tabelle", "xlsx tabelle export herunterladen ausgeben", Icons.Filled.FileDownload, MehrKarte.AUSTAUSCH))
    add(mehr("Datei öffnen (Import)", "Excel, Backup oder Einladung einlesen", "importieren einlesen wiederherstellen handywechsel neues handy umziehen laden", Icons.Filled.FileUpload, MehrKarte.AUSTAUSCH))
    add(mehr("Backup speichern", "Alles in einer Datei sichern", "sicherung sichern handywechsel datensicherung kopie", Icons.Filled.Backup, MehrKarte.AUSTAUSCH))
    add(mehr("Backup mit Passwort", "Sicherungen verschlüsseln", "verschlüsselung kennwort sicherung schützen", Icons.Filled.Lock, MehrKarte.AUSTAUSCH))
    add(mehr("Automatische Sicherung", "Sichert nach jeder Änderung", "backup automatisch google drive onedrive datensicherung", Icons.Filled.CloudUpload, MehrKarte.SICHERUNG))
    add(Funktion("Daten-Check", "Doppelte, Tippfehler bei Zeiten und Lücken finden", "prüfen fehler doppelt aufräumen kontrollieren korrigieren", "Mehr › ${MehrSeite.DATEN.titel}", Icons.AutoMirrored.Filled.FactCheck) { it.vm.datenCheckOeffnen() })
    add(Funktion("Papierkorb", "Gelöschte Einsätze zurückholen", "gelöscht wiederherstellen löschen mülleimer rückgängig", "Mehr › ${MehrSeite.DATEN.titel}", Icons.Filled.RestoreFromTrash) { it.vm.papierkorbOeffnen() })

    // ---------------- Stammdaten
    add(stammdaten("Besatzung", "Personen mit Qualifikation", "kollegen namen team mannschaft person qualifikation", Icons.Filled.Groups, "besatzung"))
    ListenTyp.entries.forEach { typ ->
        val worte = when (typ) {
            ListenTyp.DRK -> "auto wagen rtw ktw drk funkkennung"
            ListenTyp.HLR -> "auto wagen rettungsdienst rtw nef funkkennung"
            ListenTyp.KLINIKEN -> "klinik klinikum spital transportziel"
            ListenTyp.ORTE -> "ort stadt gemeinde einsatzort"
            ListenTyp.ALARMIERUNG -> "alarmierung leitstelle ils melder"
            ListenTyp.RTH -> "hubschrauber rettungshubschrauber christoph luftrettung"
        }
        add(stammdaten(typ.titel, "Liste zum Auswählen im Einsatz", worte, typ.icon(), typ.schluessel))
    }
    add(stammdaten("Stichwortkatalog", "Einsatzstichwörter", "stichwort stichwörter diagnose einsatzgrund", Icons.Filled.LocalOffer, "stichworte"))

    // ---------------- Einstellungen: im Einsatz und Handy
    add(mehr("Besatzung merken", "Neue Einsätze bekommen die letzte Besatzung", "vorbelegen automatisch namen", Icons.Filled.Groups, MehrKarte.ERFASSEN))
    add(mehr("Erinnerung bei Lücken", "Erinnert, wenn im Einsatz etwas fehlt", "erinnern fehlende angaben unvollständig", Icons.Filled.PendingActions, MehrKarte.ERFASSEN))
    add(mehr("Benachrichtigung im Einsatz", "Status 3, Status 4 und Ende direkt antippen", "mitteilung sperrbildschirm status laufender", Icons.Filled.NotificationsActive, MehrKarte.BENACHRICHTIGUNG))
    add(mehr("Schnellstart", "App-Symbol gedrückt halten", "verknüpfung symbol startbildschirm", Icons.Filled.Bolt, MehrKarte.SCHNELLSTART))
    if (vm.widgetMoeglich) add(mehr("Widget", "Laufender Einsatz auf dem Startbildschirm", "startbildschirm homescreen", Icons.Filled.Widgets, MehrKarte.SCHNELLSTART))
    if (vm.alarmMoeglich) add(mehr("Alarm-App koppeln", "Alarm startet den Einsatz von selbst", "divera alamos alarmierung verbinden automatisch", Icons.Filled.NotificationImportant, MehrKarte.ALARM))
    if (vm.gpsMoeglich) add(mehr("GPS: Kilometer & Ort", "Misst die Anfahrt", "standort strecke navigation adresse km entfernung", Icons.Filled.Route, MehrKarte.GPS))
    if (vm.kalenderMoeglich) add(mehr("Kalender", "Einsätze als Termin eintragen", "termin google outlook", Icons.Filled.EditCalendar, MehrKarte.KALENDER))

    // ---------------- Aussehen
    add(mehr("Hell oder dunkel", "Helles oder dunkles Design", "dunkelmodus darkmode darstellung design hintergrund", Icons.Filled.DarkMode, MehrKarte.HELL_DUNKEL))
    add(mehr("Nachtdienst-Modus", "Ganz schwarz mit gedämpftem Rot", "nacht nachtmodus dunkel blendet rot", Icons.Filled.Bedtime, MehrKarte.HELL_DUNKEL))
    if (neujahr(heute()) != null) add(mehr("Neujahrs-Design", "Nachtblau und Gold mit Feuerwerk", "silvester neujahr feuerwerk gold", Icons.Filled.Celebration, MehrKarte.HELL_DUNKEL))
    add(mehr("Farbe", "Farbe der Knöpfe und Hervorhebungen", "akzent bunt design aussehen", Icons.Filled.Palette, MehrKarte.FARBE))
    add(mehr("Bunte Einsatz-Karten", "Jede Einsatzart mit eigener Farbe", "farben symbole liste", Icons.Filled.ColorLens, MehrKarte.FARBE))
    add(mehr("Schriftgröße", "Größere oder kleinere Schrift", "text groß klein lesen lesbar", Icons.Filled.FormatSize, MehrKarte.GROESSE))
    add(mehr("Große Knöpfe", "Gut mit einer Hand oder mit Handschuhen", "tasten bedienung handschuhe", Icons.Filled.TouchApp, MehrKarte.GROESSE))

    // ---------------- Team und Cloud
    add(mehr("Kollegen einladen", "Deine Listen teilen – Einsätze bleiben privat", "einladung team teilen verschicken app senden", Icons.Filled.Group, MehrKarte.KOLLEGEN))
    add(Funktion("Einladungscode eingeben", "Einladung eines Kollegen übernehmen", "einladung code ea1 beitreten", "Mehr › ${MehrSeite.KOLLEGEN.titel}", Icons.Filled.Key) { it.vm.einladungsCodeOeffnen() })
    add(Funktion("Cloud-Abgleich", "Dieselben Daten auf mehreren Geräten", "server synchronisieren abgleichen internet verbindungslink zweites gerät tablet", "Mehr › ${MehrSeite.CLOUD.titel}", Icons.Filled.CloudSync) { it.vm.cloudSeiteOeffnen() })
    add(Funktion("KI verbinden", "ChatGPT oder Claude mit der App nutzen", "chatgpt claude mcp assistent kopplungscode künstliche intelligenz", "Mehr › ${MehrSeite.CLOUD.titel}", Icons.Filled.SmartToy) { it.vm.cloudSeiteOeffnen() })

    // ---------------- Konto, Sicherheit, Updates, Hilfe
    add(mehr("Profil bearbeiten", "Name und E-Mail ändern", "konto account name email telefonnummer", Icons.Filled.Person, MehrKarte.PROFIL))
    add(mehr("Abmelden", "Deine Einsätze bleiben auf dem Handy", "ausloggen logout konto", Icons.AutoMirrored.Filled.Logout, MehrKarte.PROFIL))
    add(mehr("Konto und alle Daten löschen", "Alles von diesem Handy entfernen", "zurücksetzen account entfernen", Icons.Filled.DeleteForever, MehrKarte.PROFIL))
    add(mehr("App-Sperre", "Mit Fingerabdruck, Face ID oder PIN öffnen", "sperren fingerabdruck pin schutz sicherheit", Icons.Filled.Fingerprint, MehrKarte.SPERRE))
    add(Funktion("Datenschutzerklärung", "Was die App speichert und was nie", "datenschutz dsgvo privatsphäre", "Mehr › ${MehrSeite.SICHERHEIT.titel}", Icons.Filled.PrivacyTip) { it.vm.rechtsSeiteOeffnen(RechtsSeite.DATENSCHUTZ) })
    add(Funktion("Nutzungsbedingungen", "Zweck der App, Anbieter und Haftung", "agb impressum haftung", "Mehr › ${MehrSeite.SICHERHEIT.titel}", Icons.Filled.Gavel) { it.vm.rechtsSeiteOeffnen(RechtsSeite.NUTZUNG) })
    add(Funktion("Open-Source-Lizenzen", "Freie Bibliotheken in der App", "lizenz", "Mehr › ${MehrSeite.SICHERHEIT.titel}", Icons.Filled.Code) { it.vm.rechtsSeiteOeffnen(RechtsSeite.LIZENZEN) })
    add(mehr("Nach Updates suchen", "Gibt es eine neue Version?", "update aktualisieren aktualisierung neueste herunterladen", Icons.Filled.SystemUpdate, MehrKarte.UPDATES))
    add(mehr(if (vm.system == "ios") "Automatisch nach Updates sehen" else "Automatisch aktualisieren", "Neue Versionen kommen von selbst", "update updates automatisch", Icons.Filled.Autorenew, MehrKarte.UPDATES))
    add(Funktion("Was ist neu?", "Neuerungen dieser Version", "neuigkeiten neuerungen änderungen", "Mehr › ${MehrSeite.UPDATES.titel}", Icons.Filled.AutoAwesome) { it.vm.neuigkeitenOeffnen() })
    add(mehr("Hinweise zur Erfassung", "Tipps und Regeln aus der Excel-Vorlage", "hilfe tipps anleitung", Icons.Filled.Lightbulb, MehrKarte.HINWEISE))
    add(mehr("Quellen", "Woher die Angaben stammen", "links funkrufnamen funk nachweis", Icons.Filled.CalendarMonth, MehrKarte.QUELLEN))
    add(mehr("Über die App", "Version und Grundsätze", "version info hilfe", Icons.Filled.Info, MehrKarte.UEBER))
}

/** Suchfeld oben auf der Übersicht. */
@Composable
internal fun SuchFeld(wert: String, onWert: (String) -> Unit, modifier: Modifier = Modifier) {
    val fokus = LocalFocusManager.current
    OutlinedTextField(
        value = wert,
        onValueChange = onWert,
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text("Funktion suchen, z. B. Backup", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = if (wert.isEmpty()) {
            null
        } else {
            {
                IconButton(onClick = { onWert("") }) { Icon(Icons.Filled.Close, contentDescription = "Suche leeren") }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { fokus.clearFocus() }),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Treffer der Funktionssuche; ein Tipp öffnet die Funktion direkt. */
@Composable
internal fun SuchTreffer(eingabe: String, treffer: List<Funktion>, onOeffnen: (Funktion) -> Unit) {
    Text(
        when (treffer.size) {
            0 -> "Nichts gefunden"
            1 -> "1 Treffer"
            else -> "${treffer.size} Treffer"
        },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
    if (treffer.isEmpty()) {
        Text(
            "Zu „${eingabe.trim()}“ gibt es keine Funktion. Versuch ein anderes Wort, zum Beispiel „Sicherung“, „Farbe“ " +
                "oder „Dienst“. Einsätze suchst du unten unter „Einsätze“.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        return
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            treffer.forEachIndexed { i, f ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Zeile(
                    onClick = { onOeffnen(f) },
                    links = { Icon(f.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                ) {
                    Text(f.titel, style = MaterialTheme.typography.bodyLarge)
                    Text(f.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(f.ort, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
