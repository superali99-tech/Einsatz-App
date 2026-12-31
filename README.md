# Einsatz-App – First Responder Einsatzstatistik

App für **Android und iPhone**, die die Excel-Arbeitsmappe **„FIRST RESPONDER / EINSATZSTATISTIK“** ersetzt:
Einsätze erfassen, Stammdaten pflegen und alle Auswertungen automatisch sehen – direkt auf dem Handy.
Die App funktioniert komplett **ohne Internet**; Internet braucht sie nur, um nach neuen Versionen zu suchen
(und, wenn „GPS: Kilometer & Ort“ eingeschaltet ist, damit das Handy den Ortsnamen findet). Wer möchte,
verbindet sie mit einem eigenen Server (**Cloud & KI**, ab 1.8.0): Abgleich zwischen eigenen Geräten und
Zugriff für ChatGPT und Claude.

![Vorschau der App](docs/vorschau.png)

## Funktionen

**Start, Konto und eigene Liste**
- Kurzer Ladebildschirm beim Öffnen
- Registrieren mit Vorname, Nachname, E-Mail und Telefonnummer; „Code senden“ zeigt einen
  sechsstelligen Bestätigungscode direkt in der App an (es wird keine SMS verschickt)
- Anmelden mit Telefonnummer und Code; Profil bearbeiten und Abmelden unter *Mehr*
- Das Konto liegt nur auf diesem Handy (auch mit Cloud & KI kommt das Profil nie auf den Server). Der
  Code ist deshalb eine Bestätigung, kein Schutz vor anderen Personen, die das entsperrte Handy benutzen
- Nach der ersten Anmeldung: mit einer **leeren Liste**, mit der **Vorlage** oder mit dem
  **Einladungscode eines Kollegen** starten

**Kollegen einladen**
- Unter *Mehr → Kollegen* „Einladung senden“ oder „Einladung kopieren“: eine Nachricht mit
  kurzer Anleitung und **Einladungscode** (WhatsApp, SMS, Mail, …). Der Code enthält die eigene Liste –
  Fahrzeuge, Orte, Krankenhäuser, Alarmierungsarten, Stichwörter und auf Wunsch die Besatzung, **nie
  Einsätze**
- Der Kollege kopiert die ganze Nachricht und fügt sie bei **„Einladungscode eingeben“** ein (unter
  *Mehr → Kollegen* oder beim ersten Start); die App zeigt sofort, was erkannt wurde. Auf
  Android geht es auch über „Teilen“ an die Einsatz-App
- Ohne Server: Der Code trägt die Liste selbst (komprimiert, Crockford-Base32 mit Prüfsumme,
  beginnt mit „EA1“). Einträge aus der Vorlage werden nur als Verweis gespeichert – mit der Vorlage ist
  der Code rund 75 Zeichen lang, eine typische eigene Liste einige Hundert. Kleinbuchstaben,
  Leerzeichen, Zeilenumbrüche und Bindestriche beim Weiterleiten stören nicht; ein abgeschnittener
  oder veränderter Code wird erkannt
- Danach Vorschau: zur eigenen Liste hinzufügen (ohne Doppelte) oder die eigenen Listen ersetzen
  (ohne mitgeschickte Besatzung bleibt die eigene)
- Auf Android lässt sich die App (APK) mit einem eigenen Knopf verschicken; ältere Einladungsdateien
  öffnet *Mehr → Daten & Backup → Excel, Backup oder Einladung öffnen*
- **Einsätze an die Besatzung schicken:** In der Einsatzliste lange drücken, Einsätze auswählen und
  teilen. Wer mitgefahren ist, öffnet die Datei mit der Einsatz-App und übernimmt sie mit einem Tipp
  (ohne Doppelte, mit Besatzung und Qualifikation). Adresse, Notiz und Material bleiben beim Absender

**Einsätze**
- Alle 39 Spalten des Blatts *EinsatzLog* (A–AM) in einem übersichtlichen Formular
- Auswahllisten statt Tippen: Stichwort, Alarmierung, Ort, Krankenhaus, Fahrzeuge, RTH/ITH, Besatzung
- **Einsatz per Sprache:** „RTW, Atemnot, Alarm 14 Uhr 20“ sagen, prüfen, übernehmen (Android: Spracheingabe
  des Handys, iPhone: Diktieren mit der Tastatur). Erkannt werden Einträge aus den eigenen Listen, Uhrzeiten,
  Datum, Kilometer, Besatzung und mehr
- „Jetzt“-Knöpfe für die Zeiten, Einsatznummer wird automatisch vorgeschlagen
- Automatisch berechnet wie in Excel: Wochentag, Kalenderwoche (ISO), Alarmstunde,
  Ausrück- und Anfahrtszeit, Gesamtdauer (auch über Mitternacht), Qualifikationen der Besatzung
- Angefangene Einsätze gehen nicht verloren, auch wenn die App geschlossen wird
- Das Fahrzeug vom letzten Einsatz ist bei neuen Einsätzen schon ausgewählt; mit **„Besatzung merken“**
  auch die Besatzung (aus dem laufenden Dienst oder vom letzten Einsatz der letzten 12 Stunden)
- **Notiz zum Einsatz** (ohne Patientennamen) – durchsuchbar und im Excel-Export
- Hinweis „Noch offen“ im Formular und „Unvollständig“ in der Liste, wenn wichtige Angaben fehlen
- Suche (auch in Notizen) und Monatsübersicht
- **Filter** (Zeitraum, Fahrzeug, Einsatzart, Alarmierung, Stichwort, Ort, nur unvollständige oder mit
  Notiz) und **Sortierung** (neueste, älteste, Einsatznummer, längste) – die Filter stehen als Chips über
  der Liste und lassen sich einzeln entfernen
- **Wischen:** nach rechts = als neuen Einsatz kopieren (Datum heute, nächste Nummer, ohne Zeiten),
  nach links = löschen; **lange drücken** = mehrere auswählen, teilen oder löschen
- **Papierkorb:** Gelöschte Einsätze lassen sich 30 Tage lang zurückholen, direkt nach dem Löschen auch
  mit „Rückgängig“
- **Vorlagen** für Einsätze, die oft gleich sind (z. B. Sanitätsdienst): im Formular unter ⋮ speichern,
  in der Liste unter ⋮ „Neuer Einsatz aus Vorlage“; verwalten unter *Stammdaten → Vorlagen*
- In den Auswahllisten stehen die **häufigsten** Fahrzeuge, Orte, Stichwörter usw. oben

**Laufender Einsatz mit Benachrichtigung**
- Bei einem neuen Einsatz bei der Alarmzeit auf „Jetzt“ tippen (oder den Schalter „Laufender Einsatz“
  einschalten) – dann zeigt eine Benachrichtigung Datum, Alarmzeit, Fahrzeug und die mitlaufende Dauer
- Status 3, Status 4 und Einsatzende direkt in der Benachrichtigung antippen, ohne die App zu öffnen
  (iPhone: Benachrichtigung lange drücken; dort ohne mitlaufende Uhr)
- Nach dem Einsatzende steht dort „von … bis …“ mit Dauer, bis der Einsatz gespeichert ist
- Der laufende Einsatz wartet im Hintergrund, während die App weiter benutzt wird
- Auf dem Sperrbildschirm erscheint kein Einsatzstichwort
- Der Einsatz beginnt mit dem Antippen – oder auf Android automatisch über **„Alarm-App koppeln“** (siehe unten)
- **Einsatz-Cockpit:** großer Bildschirm für den laufenden Einsatz mit Knöpfen für Status 3, Status 4 und
  Einsatzende, Uhr seit dem Alarm und GPS-Kilometern; der Bildschirm bleibt an, Vertipper lassen sich
  zurücknehmen
- **Alarmtext einfügen:** Alarm-SMS oder -Nachricht in der Einsatzliste unter ⋮ einfügen (Android auch über
  „Teilen“ aus jeder App) – Stichwort, Alarmierung, Einsatznummer und Alarmzeit werden erkannt und ein
  laufender Einsatz startet. Der Text selbst wird nicht gespeichert

**Statistik** (wie die Auswertungsblätter, wahlweise für alle Jahre oder ein Jahr)
- Übersicht mit Kennzahlen · Zeit (Wochentage, Alarmstunden, Tag × Stunde) · Monate & Jahre
  (Monats-, Jahres- und Kalenderwochenvergleich) · Einsatzarten · Orte & Fahrzeuge · Besatzung ·
  Krankenhäuser · Luftrettung · Stichwörter
- Jedes Diagramm auch als Tabelle
- **Statistik filtern** nach Fahrzeug, Einsatzart, Alarmierung, Stichwort und Ort
- **Vergleich zum Vorjahr** im gleichen Zeitraum (1. Januar bis heute) mit ↑/↓ und aufsummierter Kurve
- **Einsatz-Uhr:** 24-Stunden-Uhr, wann die Einsätze kommen – auch nur für bestimmte Wochentage
- **Erfolge:** Abzeichen in Bronze, Silber und Gold mit Datum und Fortschritt bis zur nächsten Stufe; neue
  Abzeichen meldet die App beim Speichern
- **Eigene Ziele** für Dienststunden und Einsätze im Monat und Jahr, mit Ring in Statistik und auf der Startseite
- **Jahreskalender:** das ganze Jahr als Kästchen, antippen öffnet die Einsätze des Tages
- **Statistik als Bild** (1080 × 1350) für WhatsApp und Status – nur Zahlen, vier Farben
- **Jahresrückblick** zum Durchwischen: Einsätze und Stunden, stärkster Monat, Tageszeit, häufigste
  Stichwörter und Orte, mit wem man am meisten unterwegs war, Bestwerte
- **Bestwerte:** schnellstes Ausrücken, schnellste Anfahrt, längster Einsatz, weiteste Anfahrt, meiste
  Einsätze an einem Tag und in einem Monat, längste Serie
- **Bericht als PDF** für einen Monat oder ein Jahr (Kennzahlen, Diagramme, Ranglisten, Bestwerte, Dienste,
  Einsatzliste – ohne Adressen, Notizen und Patientendaten), zum Speichern oder Teilen

**Dienste & Stunden**
- Bereitschaftsdienste beginnen und beenden (auch über Nacht) oder nachtragen, mit Fahrzeug, Besatzung und Notiz
- Stunden je Monat und Jahr, Einsätze im Dienst und je 24 Stunden Dienst; läuft ein Dienst, kommen
  Fahrzeug und Besatzung automatisch in neue Einsätze

**Checklisten, Material & Fristen** (Startseite oder *Mehr*)
- **Checklisten** zum Abhaken: Fahrzeugcheck, Nach dem Einsatz, Desinfektion und eigene Listen; auf Wunsch
  erinnert die Startseite bei Dienstbeginn daran
- **Material:** Verbrauch beim Einsatz antippen; daraus entsteht die Liste **Auffüllen** zum Abhaken oder Teilen
- **Fortbildungen & Fristen:** Stunden je Jahr, Nachweise mit Ablaufdatum und Erinnerung 7, 30, 60 oder 90 Tage vorher

**Handy-Funktionen** (unter *Mehr*, alle abschaltbar)
- **Schnellstart:** App-Symbol gedrückt halten → „Neuer Einsatz“, „Status 3“, „Status 4“, „Einsatzende“;
  auf Android zusätzlich ein **Widget** für den Startbildschirm
- **GPS: Kilometer & Ort:** misst die Anfahrt von Status 3 bis Status 4, trägt Kilometer und den passenden
  Ort aus der eigenen Liste ein und schlägt die Straße vor (ohne Standortverlauf)
- **App-Sperre** mit Fingerabdruck, Face ID oder Geräte-PIN
- **Alarm-App koppeln (Android):** Mit dem Benachrichtigungszugriff startet eine Meldung von z. B.
  DIVERA 24/7 oder Alamos sofort einen laufenden Einsatz mit Alarmzeit; Alarmierung, Stichwort und
  Einsatznummer werden übernommen, wenn sie in den eigenen Listen stehen. Ab Android 13 muss für den
  Zugriff evtl. in den App-Infos „Eingeschränkte Einstellungen zulassen“ gewählt werden
- **Automatische Sicherung** nach jeder Änderung (Android: *Download/Einsatz-App* oder eine eigene Datei,
  z. B. in einer Cloud; iPhone: Dateien-App) plus eine Fassung je Monat
- **Kalender-Eintrag:** Einsätze als Termine im gewählten Kalender (ohne Patientendaten, Adresse und Notiz)
- **Erinnerung bei Lücken:** Mitteilung etwa eine Stunde nach dem Speichern, wenn Angaben fehlen (nachts erst morgens)

**Stammdaten**
- Besatzung mit Qualifikation, eigene Fahrzeuge (DRK), hauptamtliche Fahrzeuge (HLR), Krankenhäuser,
  Orte, Alarmierungsarten, RTH/ITH und Stichwortkatalog (129 Stichwörter aus der Vorlage)
- Umbenennen ändert auch alle bereits erfassten Einsätze

**Mehr**
- **Übersicht mit Kacheln** statt einer langen Seite: Dein Profil, Kollegen, Dienst & Fristen, Berichte, Im
  Einsatz, Alarm/GPS/Kalender, Daten & Backup, Cloud & KI, Aussehen, Sicherheit, Updates, Hilfe & Infos
- **Funktionssuche** oben auf der Seite: findet jede Funktion auch mit Alltagswörtern („Handywechsel“,
  „Fingerabdruck“) und kleinen Tippfehlern; ein Tipp öffnet sie direkt
- **Excel-Export** (.xlsx mit Einsätzen, Statistik, Besatzung, Stammdaten und Stichwortkatalog)
- **Excel-Import** der bisherigen Arbeitsmappe – vorhandene Einsätze werden nicht doppelt übernommen
  (gleicher Tag mit gleicher Nummer oder gleicher Alarmzeit); auch Backups und Einladungen werden über
  „Excel, Backup oder Einladung öffnen“ geöffnet
- **Backup** in eine Datei und Wiederherstellen (z. B. für einen Handywechsel)
- **Backup mit Passwort:** gespeicherte Backups und die automatische Sicherung verschlüsselt
  (AES-256-CBC mit HMAC-SHA256, Schlüssel per PBKDF2-SHA256 mit 200.000 Runden). Die App merkt sich nur den
  Schlüssel, nicht das Passwort; eigene Backups gehen auf demselben Handy ohne Passwort auf
- **Daten-Check:** findet doppelte Einsätze, unlogische Zeiten, falsche Daten, fehlende Angaben,
  unterschiedliche Schreibweisen und Werte, die in den Stammdaten fehlen – und behebt sie mit einem Tipp
- **Automatische Updates (Android):** Die App sucht beim Öffnen (höchstens einmal pro Stunde) nach einer
  neuen Version, lädt sie im Hintergrund, prüft sie (gleiche App, neuer, gleicher Schlüssel, Prüfsumme)
  und installiert sie, **sobald man die App verlässt – nie während eines laufenden Einsatzes**. Ab Android 12
  geht das ohne Nachfrage, wenn der App einmal „Apps installieren“ erlaubt wurde
  (*Mehr → Updates*); danach kurz die Meldung „Einsatz-App aktualisiert“. Sonst fragt die App einmal „Version … ist
  bereit – Jetzt installieren“. Abschaltbar unter *Mehr → Updates*
- **Mehr → Updates:** „Nach Updates suchen“, Balken mit Prozent, MB und Restzeit, **„Aktualisieren“** bzw.
  **„Jetzt installieren“** und die Neuerungen. Auf dem iPhone öffnet „Aktualisieren“ die Download-Seite.
  Zusätzlich ein Hinweis über der Einsatzliste und nach einem Update einmal „Was ist neu“
- **Startseite:** großer Knopf „Neuer Einsatz“, Kacheln mit Einsätzen im Monat und Jahr, Dienststunden und
  unvollständigen Einsätzen, dazu der letzte Einsatz; Antippen führt direkt dorthin
- **Darstellung:** dunkel, hell oder wie das System, sechs Akzentfarben und drei Schriftgrößen;
  Hinweise und Quellen aus der Vorlage
- **Nachtdienst-Modus:** schwarz mit gedämpftem Rot, aus, immer an oder automatisch (z. B. 21:00–06:00)
- **Bunte Einsatz-Karten** (Farbe und Symbol je Einsatzart) und **Große Knöpfe** für eine Hand oder Handschuhe
- **Neujahrs-Design:** vom 31. Dezember bis 15. Januar Nachtblau und Gold mit Feuerwerk, abschaltbar
- Schnell auch mit Tausenden Einsätzen: Große Auswertungen rechnen im Hintergrund
- **Datenschutzerklärung, Nutzungsbedingungen und Open-Source-Lizenzen** in der App
  (*Mehr → Sicherheit*); bei der Registrierung wird zugestimmt
- **Konto und alle Daten löschen** (*Mehr → Dein Profil*)
- Ruhige Bedienung: Seiten wechseln ohne Wackeln (nur kurzes Einblenden), die untere Leiste bleibt stehen

## Cloud & KI (ab 1.8.0, freiwillig)

- Unter *Mehr → Cloud & KI* den **Verbindungslink** des Servers einfügen. Danach gleicht die App
  Einsätze, Papierkorb, Dienste, Vorlagen, Auswahllisten, Besatzung und Stichwörter automatisch ab: nach
  jeder Änderung, beim Öffnen und jede Minute, solange die App offen ist. Ohne Internet wartet sie und
  holt den Abgleich nach
- **Weiteres eigenes Gerät:** „Gerätelink holen“ auf dem ersten Gerät, auf dem zweiten einfügen – beide
  haben dann dieselben Daten. Gleichzeitige Änderungen werden zusammengeführt (Listen Eintrag für Eintrag,
  sonst gewinnt die neuere Änderung)
- **KI verbinden (ChatGPT, Claude):** Die App zeigt die MCP-Adresse des Servers und einen
  **Kopplungscode** (8 Ziffern, 10 Minuten, einmal). Bei der KI die Adresse als Konnektor eintragen,
  auf der Seite des Servers den Code eingeben und wählen, ob die KI auch ändern darf. Die KI kann dann
  alles, was man in der App macht: Einsätze suchen, auswerten, anlegen, ändern und löschen, Papierkorb,
  Statistik, Stammdaten, Dienste, Vorlagen und Daten-Check. Jede Änderung steht im **KI-Protokoll**;
  Verbindungen lassen sich in der App trennen
- **Patientendaten, Adresse und Notiz** sieht eine KI nur, wenn man das in der App freigibt
- **Konto auf dem Server löschen** (oder *Konto und alle Daten löschen*) löscht alles auf dem Server und
  trennt alle KI-Verbindungen; ohne Internet holt die App das nach
- Den Server richtet man einmal bei Cloudflare ein (kostenloser Tarif, Daten nur in EU-Rechenzentren):
  siehe [`server/README.md`](server/README.md)

## Datenschutz

Alle Einsatzdaten und das Konto (Name, E-Mail, Telefonnummer) bleiben auf dem Gerät, und die App
funktioniert ohne Internet – außer man richtet **Cloud & KI** ein: Dann liegt eine Kopie der Einsätze,
Dienste, Vorlagen, Checklisten, Nachweise und Stammdaten auf dem Server (Cloudflare, Speicherung nur in der EU), und verbundene
KI-Assistenten bekommen, was sie abfragen (Patientendaten, Adresse und Notiz nur mit Freigabe). Das Profil
kommt nie auf den Server. Geteilt wird sonst nur, was du selbst teilst: Exporte, Backups,
Einladungscodes (ohne Einsätze, nur verpackt, nicht verschlüsselt) und Einsätze an die Besatzung (ohne Adresse, Notiz und Material). Internet nutzt die App nur für Updates: Sie liest
bei GitHub die Datei `updates/neueste.json` dieses Projekts (`raw.githubusercontent.com`, früher
`api.github.com`) und lädt neue Versionen von dort. Dabei sieht GitHub die IP-Adresse und die
Versionsnummer der App – Einsatzdaten werden nie gesendet. Die automatischen Updates (Suche höchstens
einmal pro Stunde beim Öffnen) lassen sich unter *Mehr → Updates* abschalten.
Keine Patientennamen eintragen – auch nicht in die Notiz.

Die Handy-Funktionen sind aus, bis man sie einschaltet (außer „Besatzung merken“ und „Erinnerung bei
Lücken“, die nur auf dem Handy arbeiten). Mit „GPS: Kilometer & Ort“ fragt das Handy bei Status 4 einmal
den Ortsdienst des Systems (Android meist Google, iPhone Apple) nach dem Ortsnamen; gespeichert werden nur
Kilometer und Ortsvorschlag, kein Standortverlauf. Kalendertermine enthalten keine Patientendaten, Adresse
oder Notiz, werden aber mit dem Konto des Kalenders abgeglichen. Die Alarm-App-Kopplung wertet nur
Meldungen der gewählten Alarm-App aus und speichert keinen Alarmtext; dasselbe gilt für „Alarmtext
einfügen“. Die automatische Sicherung ist nur mit „Backup mit Passwort“ verschlüsselt. Gelöschte Einsätze
liegen 30 Tage im Papierkorb auf dem Handy (nicht in Backups).
Android kann die App-Daten in die verschlüsselte Geräte-Sicherung übernehmen, wenn diese auf dem Handy
eingeschaltet ist.

Die vollständige Datenschutzerklärung und die Nutzungsbedingungen stehen in der App
(`shared/…/data/Rechtliches.kt`). Ändert sich ihr Stand (`Rechtliches.STAND`), fragt die App nach dem
Update einmal erneut nach der Zustimmung. Die Texte sind eine sorgfältige Vorlage, keine Rechtsberatung;
wer die App über den Freundeskreis hinaus verteilt, sollte sie prüfen lassen und ggf. ein Impressum
mit Name und Anschrift ergänzen.

## Installation auf Android

1. Die Datei `Einsatz-App-1.6.0.apk` aufs Handy laden (z. B. aus dem Ordner
   [`updates`](updates/), per Mail oder USB).
2. Antippen. Android fragt beim ersten Mal, ob Apps aus dieser Quelle installiert werden dürfen –
   für den Browser bzw. Dateimanager erlauben.
3. „Installieren“ antippen. Mindestens Android 8.0 nötig.
4. Ab Android 13 fragt die App beim ersten laufenden Einsatz, ob sie Benachrichtigungen zeigen darf.

**Updates:** Ab Version 1.4.0 kommen sie von selbst (siehe oben). Damit es ganz ohne Nachfrage geht,
einmal unter *Mehr → Updates* auf **„Einmal erlauben: Apps installieren“** tippen und
den Schalter für die Einsatz-App einschalten. Von Hand: dort **„Aktualisieren“** tippen, oder die neue
APK wie oben über die alte installieren. Das klappt nur, wenn sie mit demselben Schlüssel signiert ist –
dann bleiben alle Einsätze erhalten. Sonst vorher in der App unter *Mehr → Daten & Backup → Backup speichern* sichern,
die alte App deinstallieren, die neue installieren und das Backup wiederherstellen.

Versionen bis 1.3.1 suchen nur unter den GitHub-Releases; dort einmal 1.4.0 von Hand installieren.

## Installation auf dem iPhone (ohne Apple-Entwicklerkonto)

Die iPhone-App ist eine unsignierte Datei `Einsatz-App-….ipa` (neueste Version im Ordner [`updates`](updates/)
oder als Artefakt des iOS-Workflows). Ohne kostenpflichtiges
Entwicklerkonto wird sie mit der eigenen, kostenlosen Apple-ID über einen Computer installiert:

1. Auf einem **Windows-PC oder Mac** [Sideloadly](https://sideloadly.io) installieren
   (unter Windows zusätzlich iTunes und iCloud in der Version von apple.com, nicht aus dem Microsoft Store).
2. Das iPhone per Kabel anschließen, entsperren und „Diesem Computer vertrauen“ bestätigen.
3. Sideloadly öffnen, die `.ipa`-Datei hineinziehen, die Apple-ID eingeben und **Start** klicken
   (ggf. den Bestätigungscode der Apple-ID eingeben).
4. Auf dem iPhone: *Einstellungen → Allgemein → VPN und Geräteverwaltung* → die eigene Apple-ID
   antippen → **Vertrauen**.
5. Ab iOS 16 einmalig den **Entwicklermodus** einschalten: *Einstellungen → Datenschutz & Sicherheit →
   Entwicklermodus* → einschalten, iPhone neu starten und bestätigen.
6. Die App öffnen. Beim ersten laufenden Einsatz fragt sie, ob sie Mitteilungen zeigen darf.

**Wichtig:** Mit einer kostenlosen Apple-ID läuft die Installation nach **7 Tagen** ab. Dann Schritt 3
wiederholen (Sideloadly kann das auch automatisch im selben WLAN). Die Einsätze bleiben erhalten, solange
die App nicht gelöscht wird und dieselbe Apple-ID benutzt wird – zur Sicherheit regelmäßig unter
*Mehr → Daten & Backup → Backup speichern* sichern.

Gebaut wird die `.ipa` auf einem Mac von GitHub (Workflow `.github/workflows/ios.yml`, Artefakt
„Einsatz-App-iPhone-…“ auf der Seite des Workflow-Laufs; gebaut wird parallel auf einem Mac mit
Apple-Chip und einem mit Intel-Chip, beide Dateien sind gleichwertig).

## Neue Version veröffentlichen

Die App liest `updates/neueste.json` im Standard-Zweig dieses GitHub-Projekts
(`https://raw.githubusercontent.com/<UPDATE_REPO>/HEAD/updates/neueste.json`, `UPDATE_REPO` steht in
`app/build.gradle.kts`). Daneben liegen die App-Dateien. Gibt es den Ordner nicht, fragt sie wie früher
nach `releases/latest`. Das Projekt muss dafür öffentlich bleiben.

1. In `app/build.gradle.kts` `versionCode` erhöhen und `versionName` setzen, z. B. `1.5.1`;
   dieselben Werte in `iosApp/project.yml` (`MARKETING_VERSION`, `CURRENT_PROJECT_VERSION`) und in
   `shared/…/data/Neuigkeiten.kt` oben eintragen, was neu ist (das erscheint in der App als „Neuerungen“).
2. `./gradlew assembleRelease` mit **demselben Schlüssel** bauen (sonst lehnt die App das Update ab).
3. `python3 werkzeuge/update_veroeffentlichen.py --apk app/build/outputs/apk/release/app-release.apk`
   – kopiert die APK nach `updates/`, entfernt die alte und schreibt `neueste.json` (Version,
   Prüfsumme, Größe, Neuerungen) und `updates/README.md`.
4. Committen und pushen. Nach spätestens etwa fünf Minuten finden die Apps die neue Version, laden sie und
   installieren sie beim nächsten Verlassen der App.
5. Für das iPhone die `.ipa` aus dem iOS-Workflow holen und mit `--ipa Datei.ipa` genauso eintragen
   (das iPhone öffnet bei „Aktualisieren“ die Seite des Ordners `updates`).

## Selbst bauen

Voraussetzungen: JDK 17 oder neuer und das Android SDK (Plattform 36).

```bash
./gradlew assembleDebug      # Testversion: app/build/outputs/apk/debug/
./gradlew assembleRelease    # Release:     app/build/outputs/apk/release/
./gradlew :shared:compileKotlinIosArm64   # iPhone-Code prüfen (geht auch unter Linux/Windows)
```

iPhone-App (nur auf einem Mac mit Xcode und [XcodeGen](https://github.com/yonaskolb/XcodeGen)):

```bash
./gradlew :shared:linkReleaseFrameworkIosArm64
cd iosApp && xcodegen generate && open EinsatzApp.xcodeproj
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
laufenden Einsatzes, das Lesen von `neueste.json` und der GitHub-Antwort bei der Update-Suche, den
Ablauf der automatischen Updates (laden, warten bis zum Verlassen, nie im Einsatz), Konto-Regeln, den
Cloud-Abgleich mit einem nachgebauten Server (zwei Geräte, Zusammenführen, Papierkorb, Löschen ohne
Internet), die Seite „Cloud & KI“ mit Kopplungscode, Einladungen und
Einladungscodes (auch abgeschnitten, verändert oder beim Weiterleiten umformatiert),
Vollständigkeit der Rechtstexte für Android und iPhone, Dienste und Stunden, Bestwerte, GPS-Strecke und
Ortsvorschlag, das Erkennen von Alarmtexten, Kalendertermine, Erinnerungen, App-Sperre, automatische
Sicherung, den Import ohne Doppelte und den PDF-Bericht (gültiger Aufbau, keine Adressen oder Notizen).
Mit `BERICHT_PDF=/pfad/bericht.pdf` wird ein Beispielbericht zum Ansehen gespeichert.
Die eigenen Bausteine für ZIP, Deflate, XML, Zahlen und Kalenderwochen werden mit den Ergebnissen der
Java-Bibliotheken verglichen.
Mit `EINSATZ_VORLAGE=/pfad/zur/Arbeitsmappe.xlsx` wird zusätzlich der Import einer echten Arbeitsmappe
geprüft.

Der Server hat eigene Tests (`cd server && npm test`). Ein Ende-zu-Ende-Test (zwei Handys und eine KI
über OAuth und MCP gegen einen echten Server) steht in [`server/README.md`](server/README.md).

Bildschirmfotos aller Ansichten (ohne Gerät, mit erfundenen Beispieldaten):

```bash
./gradlew recordPaparazziDebug -Pbilder   # → app/src/test/snapshots/images/
```

## Aufbau

| Ordner | Inhalt |
|---|---|
| `shared/src/commonMain/` | Gemeinsamer Code für Android und iPhone (Kotlin Multiplatform) |
| `  data/` | Datenmodell, Vorgaben aus der Excel-Vorlage, Speicherung (JSON, atomar), Konto, Einladung und Einladungscode, Rechtstexte |
| `  logik/` | Berechnungen wie die Excel-Formeln, alle Auswertungen, laufender Einsatz, Dienste, Bestwerte, GPS-Strecke, Alarmtext |
| `  bericht/` | PDF-Bericht ohne Zusatzbibliothek (eigener PDF-Schreiber) |
| `  excel/` | Lesen und Schreiben von .xlsx ohne Zusatzbibliothek (eigenes ZIP, Deflate, XML) |
| `  update/` | Suche nach neuen Versionen (`updates/neueste.json`, sonst GitHub-Releases) |
| `  abgleich/` | Cloud-Abgleich mit dem Server: Datensätze, Zusammenführen, Stand auf dem Gerät, Server-Schnittstelle |
| `  ui/` | Oberfläche mit Compose Multiplatform (Anmeldung, Einsätze, Editor, Statistik, Stammdaten, Mehr) |
| `shared/src/androidMain/` | Android-Anteile: Dateien speichern/öffnen, Teilen, Berechtigungen, Update laden und installieren |
| `shared/src/iosMain/` | iPhone-Anteile: Einstellungen, Teilen-Menü, Dateiauswahl, Mitteilungen, Standort, Kalender, Face ID |
| `app/` | Android-App: Start, Benachrichtigung mit Knöpfen, Hinweis nach dem Update; `handy/`: Widget, GPS-Messung, Alarm-App, Sicherung, Kalender, Erinnerung |
| `updates/` | Veröffentlichte Versionen und `neueste.json` – hier holt sich die App ihre Updates |
| `werkzeuge/` | `update_veroeffentlichen.py`: neue Version in `updates/` eintragen |
| `iosApp/` | iPhone-App: Xcode-Projekt (XcodeGen), App-Symbol, Startbild |
| `werkzeuge/symbol-normal/` | Das normale App-Symbol, solange die App das Neujahrs-Symbol trägt |
| `server/` | Server für Cloud & KI (Cloudflare Workers, Durable Objects, MCP und OAuth für ChatGPT und Claude) |

Kotlin · Compose Multiplatform · Material 3 · Android ab 8.0 (minSdk 26, targetSdk 36) · iOS ab 16
