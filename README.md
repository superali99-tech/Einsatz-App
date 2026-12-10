# Einsatz-App – First Responder Einsatzstatistik

Android-App, die die Excel-Arbeitsmappe **„FIRST RESPONDER / EINSATZSTATISTIK“** ersetzt:
Einsätze erfassen, Stammdaten pflegen und alle Auswertungen automatisch sehen – direkt auf dem Handy,
ohne Internet und ohne Konto.

![Vorschau der App](docs/vorschau.png)

## Funktionen

**Einsätze**
- Alle 39 Spalten des Blatts *EinsatzLog* (A–AM) in einem übersichtlichen Formular
- Auswahllisten statt Tippen: Stichwort, Alarmierung, Ort, Krankenhaus, Fahrzeuge, RTH/ITH, Besatzung
- „Jetzt“-Knöpfe für die Zeiten, Einsatznummer wird automatisch vorgeschlagen
- Automatisch berechnet wie in Excel: Wochentag, Kalenderwoche (ISO), Alarmstunde,
  Ausrück- und Anfahrtszeit, Gesamtdauer (auch über Mitternacht), Qualifikationen der Besatzung
- Angefangene Einsätze gehen nicht verloren, auch wenn die App geschlossen wird
- Suche und Monatsübersicht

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
- Dunkles oder helles Design, Hinweise und Quellen aus der Vorlage

## Datenschutz

Alle Daten bleiben auf dem Gerät. Die App hat keine Internet-Berechtigung und sendet nichts.
Keine Patientennamen eintragen. Android kann die App-Daten in die verschlüsselte Geräte-Sicherung
übernehmen, wenn diese auf dem Handy eingeschaltet ist.

## Installation

1. Die Datei `Einsatz-App-1.0.0.apk` aufs Handy laden (z. B. per Download, Mail oder USB).
2. Antippen. Android fragt beim ersten Mal, ob Apps aus dieser Quelle installiert werden dürfen –
   für den Browser bzw. Dateimanager erlauben.
3. „Installieren“ antippen. Mindestens Android 8.0 nötig.

**Updates:** Eine neue Version lässt sich nur über die alte installieren, wenn sie mit demselben
Schlüssel signiert ist. Sonst vorher in der App unter *Mehr → Backup speichern* sichern,
die alte App deinstallieren, die neue installieren und das Backup wiederherstellen.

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

prüft Berechnungen (Zeiten, Kalenderwochen, deutsche Datumsangaben), alle Statistiken sowie Excel-Export,
-Import und Backup. Mit `EINSATZ_VORLAGE=/pfad/zur/Arbeitsmappe.xlsx` wird zusätzlich der Import einer
echten Arbeitsmappe geprüft.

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
| `ui/` | Oberfläche mit Jetpack Compose (Einsätze, Editor, Statistik, Stammdaten, Mehr) |

Kotlin · Jetpack Compose · Material 3 · minSdk 26 · targetSdk 36
