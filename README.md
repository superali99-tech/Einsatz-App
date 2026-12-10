# Einsatz-App – First Responder Einsatzstatistik

Android-App, die die Excel-Arbeitsmappe **„FIRST RESPONDER / EINSATZSTATISTIK“** ersetzt:
Einsätze erfassen, Stammdaten pflegen und alle Auswertungen automatisch sehen – direkt auf dem Handy,
ohne Konto. Internet braucht die App nur, um nach neuen Versionen zu suchen.

![Vorschau der App](docs/vorschau.png)

## Funktionen

**Einsätze**
- Alle 39 Spalten des Blatts *EinsatzLog* (A–AM) in einem übersichtlichen Formular
- Auswahllisten statt Tippen: Stichwort, Alarmierung, Ort, Krankenhaus, Fahrzeuge, RTH/ITH, Besatzung
- „Jetzt“-Knöpfe für die Zeiten, Einsatznummer wird automatisch vorgeschlagen
- Automatisch berechnet wie in Excel: Wochentag, Kalenderwoche (ISO), Alarmstunde,
  Ausrück- und Anfahrtszeit, Gesamtdauer (auch über Mitternacht), Qualifikationen der Besatzung
- Angefangene Einsätze gehen nicht verloren, auch wenn die App geschlossen wird
- Das Fahrzeug vom letzten Einsatz ist bei neuen Einsätzen schon ausgewählt
- Suche und Monatsübersicht

**Laufender Einsatz mit Benachrichtigung**
- Bei einem neuen Einsatz bei der Alarmzeit auf „Jetzt“ tippen (oder den Schalter „Laufender Einsatz“
  einschalten) – dann zeigt eine Benachrichtigung Datum, Alarmzeit, Fahrzeug und die mitlaufende Dauer
- Status 3, Status 4 und Einsatzende direkt in der Benachrichtigung antippen, ohne die App zu öffnen
- Nach dem Einsatzende steht dort „von … bis …“ mit Dauer, bis der Einsatz gespeichert ist
- Der laufende Einsatz wartet im Hintergrund, während die App weiter benutzt wird
- Auf dem Sperrbildschirm erscheint kein Einsatzstichwort
- Die App kann Alarmierungen nicht selbst empfangen – der Einsatz beginnt mit dem Antippen

**Statistik** (wie die Auswertungsblätter, wahlweise für alle Jahre oder ein Jahr)
- Übersicht mit Kennzahlen · Zeit (Wochentage, Alarmstunden, Tag × Stunde) · Monate & Jahre
  (Monats-, Jahres- und Kalenderwochenvergleich) · Einsatzarten · Orte & Fahrzeuge · Besatzung ·
  Krankenhäuser · Luftrettung · Stichwörter
- Jedes Diagramm auch als Tabelle

**Stammdaten**
- Besatzung mit Qualifikation, eigene Fahrzeuge (DRK), hauptamtliche Fahrzeuge (HLR), Krankenhäuser,
  Orte, Alarmierungsarten, RTH/ITH und Stichwortkatalog (129 Stichwörter aus der Vorlage)
- Umbenennen ändert auch alle bereits erfassten Einsätze

**Mehr**
- **Excel-Export** (.xlsx mit Einsätzen, Statistik, Besatzung, Stammdaten und Stichwortkatalog)
- **Excel-Import** der bisherigen Arbeitsmappe – vorhandene Einsätze werden nicht doppelt übernommen
- **Backup** in eine Datei und Wiederherstellen (z. B. für einen Handywechsel)
- **Updates:** Neue Versionen werden in der App angezeigt (Hinweis über der Einsatzliste und unter *Mehr*),
  nach einem Update einmal „Was ist neu“
- Dunkles oder helles Design, Hinweise und Quellen aus der Vorlage
- Lebendige Bedienung: wackelnde Symbole in der unteren Leiste, federnde Übergänge, wachsende Diagramme

## Datenschutz

Alle Einsatzdaten bleiben auf dem Gerät. Internet nutzt die App nur für die Update-Suche: Sie fragt bei
GitHub (`api.github.com`) nach der neuesten Version dieses Projekts. Dabei sieht GitHub die IP-Adresse und
die Versionsnummer der App – Einsatzdaten werden nie gesendet. Die automatische Suche (höchstens zweimal
am Tag beim Öffnen) lässt sich unter *Mehr → Updates* abschalten. Keine Patientennamen eintragen.
Android kann die App-Daten in die verschlüsselte Geräte-Sicherung übernehmen, wenn diese auf dem Handy
eingeschaltet ist.

## Installation

1. Die Datei `Einsatz-App-1.1.0.apk` aufs Handy laden (z. B. per Download, Mail oder USB).
2. Antippen. Android fragt beim ersten Mal, ob Apps aus dieser Quelle installiert werden dürfen –
   für den Browser bzw. Dateimanager erlauben.
3. „Installieren“ antippen. Mindestens Android 8.0 nötig.
4. Ab Android 13 fragt die App beim ersten laufenden Einsatz, ob sie Benachrichtigungen zeigen darf.

**Updates:** Eine neue Version lässt sich nur über die alte installieren, wenn sie mit demselben
Schlüssel signiert ist – dann bleiben alle Einsätze erhalten. Sonst vorher in der App unter
*Mehr → Backup speichern* sichern, die alte App deinstallieren, die neue installieren und das Backup
wiederherstellen.

## Neue Version veröffentlichen

Die App sucht unter `releases/latest` dieses GitHub-Projekts (eingestellt in `app/build.gradle.kts`,
`UPDATE_REPO`). So erscheint der Hinweis in der App:

1. In `app/build.gradle.kts` `versionCode` erhöhen und `versionName` setzen, z. B. `1.2.0`;
   in `data/Neuigkeiten.kt` oben eintragen, was neu ist.
2. `./gradlew assembleRelease` mit demselben Schlüssel bauen.
3. Auf GitHub ein Release mit dem Tag `v1.2.0` anlegen und die APK anhängen. Der Release-Text erscheint
   im Update-Hinweis der App, der Knopf „Herunterladen“ lädt die angehängte APK.

## Selbst bauen

Voraussetzungen: JDK 17 oder neuer und das Android SDK (Plattform 36).

```bash
./gradlew assembleDebug      # Testversion: app/build/outputs/apk/debug/
./gradlew assembleRelease    # Release:     app/build/outputs/apk/release/
```

Für eine eigene Signatur eine Datei `keystore.properties` im Projektordner anlegen
(wird nicht eingecheckt):

```properties
storeFile=einsatz-app-release.jks
storePassword=…
keyAlias=einsatz-app
keyPassword=…
```

Ohne diese Datei wird der Release-Build mit dem Debug-Schlüssel signiert.

## Tests

```bash
./gradlew testDebugUnitTest
```

prüft Berechnungen (Zeiten, Kalenderwochen, deutsche Datumsangaben), alle Statistiken, Excel-Export,
-Import und Backup, die Texte und Knöpfe der Einsatz-Benachrichtigung, das sofortige Sichern des
laufenden Einsatzes und das Lesen der GitHub-Antwort bei der Update-Suche.
Mit `EINSATZ_VORLAGE=/pfad/zur/Arbeitsmappe.xlsx` wird zusätzlich der Import einer echten Arbeitsmappe
geprüft.

Bildschirmfotos aller Ansichten (ohne Gerät, mit erfundenen Beispieldaten):

```bash
./gradlew recordPaparazziDebug -Pbilder   # → app/src/test/snapshots/images/
```

## Aufbau

| Ordner | Inhalt |
|---|---|
| `data/` | Datenmodell, Vorgaben aus der Excel-Vorlage, Speicherung (JSON, atomar) |
| `logik/` | Berechnungen wie die Excel-Formeln, alle Auswertungen |
| `excel/` | Lesen und Schreiben von .xlsx ohne Zusatzbibliothek |
| `benachrichtigung/` | Benachrichtigung zum laufenden Einsatz und ihre Knöpfe |
| `update/` | Suche nach neuen Versionen (GitHub-Releases) |
| `ui/` | Oberfläche mit Jetpack Compose (Einsätze, Editor, Statistik, Stammdaten, Mehr) |

Kotlin · Jetpack Compose · Material 3 · minSdk 26 · targetSdk 36
