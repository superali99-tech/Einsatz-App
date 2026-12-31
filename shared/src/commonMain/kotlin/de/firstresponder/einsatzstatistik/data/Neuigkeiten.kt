package de.firstresponder.einsatzstatistik.data

/** Was sich in einer Version geändert hat ("Was ist neu"). Neueste Version zuerst. */
data class Neuigkeit(val version: String, val punkte: List<String>)

val NEUIGKEITEN = listOf(
    Neuigkeit(
        "1.12.0",
        listOf(
            "„Mehr“ ist neu geordnet: eine Übersicht mit Kacheln statt einer langen Seite. Jede Kachel öffnet ihre " +
                "eigene kurze Seite, zum Beispiel „Daten & Backup“, „Aussehen“ oder „Updates“.",
            "Funktionssuche: unter „Mehr“ oben eintippen, was du suchst, zum Beispiel „Backup“, „Schrift“ oder " +
                "„Papierkorb“. Ein Tipp auf den Treffer öffnet die Funktion. Kleine Tippfehler machen nichts.",
            "Neuer Update-Balken: Du siehst Prozent, geladene MB, ungefähr wie lange es noch dauert und welcher " +
                "Schritt gerade läuft – auch auf der Startseite.",
            "Klappt das Laden eines Updates nicht, steht der Grund da, mit „Nochmal versuchen“.",
        ),
    ),
    Neuigkeit(
        "1.11.0",
        listOf(
            "Einsatz per Sprache: auf der Startseite „Per Sprache“ antippen und zum Beispiel „RTW, Atemnot, Alarm " +
                "14 Uhr 20“ sagen. Die App zeigt, was sie verstanden hat, und füllt das Formular aus. Fahrzeuge, " +
                "Orte, Stichwörter und Namen erkennt sie aus deinen Stammdaten.",
            "Checklisten zum Abhaken: Fahrzeugcheck, Nach dem Einsatz und Desinfektion als Vorschlag, dazu eigene " +
                "Listen. Auf Wunsch erinnert die Startseite bei Dienstbeginn daran.",
            "Material: beim Einsatz antippen, was du verbraucht hast. Daraus entsteht die Liste „Auffüllen“ – zum " +
                "Abhaken oder Verschicken.",
            "Fortbildungen & Fristen: Stunden sammeln und Nachweise mit Ablaufdatum eintragen, zum Beispiel die " +
                "Führerschein-Kontrolle. Die App erinnert dich rechtzeitig vorher.",
            "Die Datenschutzerklärung beschreibt die neuen Angaben und die Spracheingabe.",
        ),
    ),
    Neuigkeit(
        "1.10.0",
        listOf(
            "Erfolge: Abzeichen in Bronze, Silber und Gold – für Einsätze, Nachteinsätze, Wochenenden, Festtage, " +
                "Dienststunden, Kilometer und mehr. Du siehst, wann du sie geschafft hast und wie viel bis zur " +
                "nächsten Stufe fehlt.",
            "Eigene Ziele: zum Beispiel 40 Dienststunden im Monat. Ein Ring auf der Startseite und in der Statistik " +
                "zeigt, wie weit du bist.",
            "Jahreskalender unter „Statistik → Monate & Jahre“: das ganze Jahr als kleine Kästchen, je mehr Einsätze " +
                "an einem Tag, desto kräftiger die Farbe. Tag antippen und die Einsätze ansehen.",
            "Statistik als Bild: Monat oder Jahr aussuchen, Farbe wählen und an WhatsApp oder den Status schicken. " +
                "Auf dem Bild stehen nur Zahlen – keine Orte, Namen oder Angaben zu Patienten.",
        ),
    ),
    Neuigkeit(
        "1.9.0",
        listOf(
            "Frohes neues Jahr 2027! Neues App-Symbol und ein festliches Design in Nachtblau und Gold mit Feuerwerk. " +
                "Es endet von selbst am 15. Januar und lässt sich unter „Mehr → Einstellungen → Darstellung“ ausschalten.",
            "Neue Startseite mit Kacheln: großer Knopf „Neuer Einsatz“, Einsätze im Monat und im Jahr, Dienststunden, " +
                "unvollständige Einsätze und dein letzter Einsatz. Antippen führt direkt dorthin.",
            "Bunte Einsatz-Karten: Jede Einsatzart hat ihre eigene Farbe und ihr eigenes Symbol.",
            "Nachtdienst-Modus: ganz schwarz mit gedämpftem Rot, damit das Handy nachts nicht blendet. Auf Wunsch " +
                "schaltet er sich abends von selbst ein und morgens wieder aus.",
            "Große Knöpfe: größere Tippflächen, „Neuer Einsatz“ und „Speichern“ unten über die ganze Breite – gut mit " +
                "einer Hand oder mit Handschuhen. Einschalten unter „Darstellung“.",
        ),
    ),
    Neuigkeit(
        "1.8.0",
        listOf(
            "Neu und freiwillig: „Cloud & KI“ unter „Mehr“. Mit einem Verbindungslink gleicht die App Einsätze, " +
                "Dienste, Vorlagen und Stammdaten automatisch mit einem Server ab.",
            "ChatGPT oder Claude verbinden: Mit einem Kopplungscode aus der App kann eine KI deine Einsätze " +
                "suchen und auswerten – und wenn du es erlaubst, Einsätze, Dienste, Vorlagen und Stammdaten anlegen, " +
                "ändern und löschen. Jede Änderung steht im KI-Protokoll.",
            "Datenschutz: Gespeichert wird bei Cloudflare nur in Rechenzentren in der EU. Patientendaten, Adresse " +
                "und Notiz sieht eine KI nur, wenn du das freigibst. Ohne Verbindung bleibt alles wie bisher nur " +
                "auf dem Handy.",
            "Weiteres eigenes Gerät, z. B. ein Tablet: mit dem Gerätelink verbinden – dann haben beide dieselben Daten.",
            "Das Konto auf dem Server löschst du jederzeit unter „Cloud & KI“; „Alle Daten löschen“ löscht es mit. " +
                "Datenschutzerklärung und Nutzungsbedingungen sind dafür ergänzt – die App fragt einmal neu nach " +
                "deiner Zustimmung.",
            "Einladungscodes in sehr langen Nachrichten werden schneller erkannt.",
        ),
    ),
    Neuigkeit(
        "1.7.0",
        listOf(
            "Kollegen einladen mit Code: „Einladung senden“ verschickt eine Nachricht mit Einladungscode – " +
                "per WhatsApp, SMS oder E-Mail. Eine Datei ist nicht mehr nötig.",
            "Einladung bekommen? Nachricht kopieren und bei „Einladungscode eingeben“ einfügen – unter " +
                "„Mehr → Kollegen einladen“ oder gleich beim ersten Start. Die App zeigt sofort, was drin ist.",
            "Auf Android geht es auch über „Teilen“ direkt an die Einsatz-App. Die App-Datei (APK) schickst du " +
                "mit einem eigenen Knopf.",
            "„Meine Listen ersetzen“ behält deine Besatzung, wenn die Einladung keine enthält.",
            "Ältere Einladungsdateien lassen sich weiter öffnen. Die Datenschutzerklärung erklärt den Einladungscode.",
        ),
    ),
    Neuigkeit(
        "1.6.0",
        listOf(
            "Einsatz-Cockpit: Beim laufenden Einsatz große Knöpfe für Status 3, Status 4 und Einsatzende, " +
                "dazu die Zeit seit dem Alarm. Der Bildschirm bleibt an.",
            "Alarmtext einfügen: Alarm-Nachricht kopieren und in der Einsatzliste unter ⋮ einfügen – Stichwort, " +
                "Alarmierung, Einsatznummer und Alarmzeit werden erkannt. Auf Android geht es auch über „Teilen“.",
            "Vorlagen für Einsätze, die oft gleich sind (z. B. Sanitätsdienst): im Formular unter ⋮ speichern, " +
                "in der Liste unter ⋮ „Neuer Einsatz aus Vorlage“.",
            "In den Auswahllisten stehen deine häufigsten Fahrzeuge, Orte und Stichwörter ganz oben.",
            "Statistik: Jahresrückblick zum Durchwischen, Einsatz-Uhr (wann am Tag die Einsätze kommen), " +
                "Vergleich zum Vorjahr im gleichen Zeitraum und ein Filter nach Fahrzeug, Einsatzart, Stichwort, " +
                "Ort und Alarmierung.",
            "Papierkorb: Gelöschte Einsätze lassen sich 30 Tage lang zurückholen – direkt nach dem Löschen " +
                "auch mit „Rückgängig“.",
            "Backup mit Passwort: Backups werden auf Wunsch verschlüsselt (AES-256).",
            "Daten-Check unter „Mehr“: findet doppelte Einsätze, unlogische Zeiten, fehlende Angaben und " +
                "unterschiedliche Schreibweisen und behebt sie mit einem Tipp.",
            "Einsätze an die Besatzung schicken: Wer mitgefahren ist, übernimmt sie mit einem Tipp. " +
                "Adresse und Notiz bleiben auf deinem Handy.",
            "Einsatzliste: Filter und Sortierung, nach rechts wischen zum Kopieren, nach links zum Löschen, " +
                "lange drücken für mehrere auf einmal.",
            "Farbe und Schriftgröße wählst du unter „Mehr → Darstellung“. Und alles ist schneller, " +
                "auch mit Tausenden Einsätzen.",
            "Die Datenschutzerklärung erklärt jetzt auch Papierkorb, Vorlagen, Backup mit Passwort, Alarmtext " +
                "und das Teilen von Einsätzen.",
        ),
    ),
    Neuigkeit(
        "1.5.0",
        listOf(
            "Schnellstart: App-Symbol gedrückt halten für „Neuer Einsatz“, „Status 3“, „Status 4“ oder " +
                "„Einsatzende“. Auf Android gibt es dazu ein Widget für den Startbildschirm.",
            "GPS: Kilometer & Ort – das Handy misst die Anfahrt von Status 3 bis Status 4 und trägt Kilometer " +
                "und Ort ein.",
            "App-Sperre mit Fingerabdruck oder Face ID.",
            "Android: Alarm-App koppeln – ein Alarm von DIVERA 24/7 oder Alamos legt sofort einen Einsatz mit " +
                "Alarmzeit und Stichwort an.",
            "Dienste & Stunden: Bereitschaftsdienste eintragen und Stunden je Monat und Jahr sehen. Fahrzeug " +
                "und Besatzung kommen automatisch in neue Einsätze.",
            "Bericht als PDF für einen Monat oder ein Jahr, automatische Sicherung und Einsätze im Kalender.",
            "Notiz zum Einsatz, Erinnerung bei fehlenden Angaben und Bestwerte in der Statistik.",
            "Excel-Import: Einsätze, die schon da sind, werden übersprungen.",
            "Die neuen Handy-Funktionen schaltest du unter „Mehr“ ein. Die Datenschutzerklärung ist dazu ergänzt – bitte einmal " +
                "bestätigen.",
        ),
    ),
    Neuigkeit(
        "1.4.0",
        listOf(
            "Android: Neue Versionen kommen jetzt von selbst. Die App lädt sie automatisch und installiert " +
                "sie, sobald du sie verlässt – nie während eines laufenden Einsatzes. Abschaltbar unter " +
                "„Mehr → Einstellungen → Updates“.",
            "Ab Android 12 geht das ganz ohne Nachfrage, wenn du der Einsatz-App einmal „Apps installieren“ " +
                "erlaubst.",
            "Ruhige Seitenwechsel: Nichts wackelt mehr. Die Seiten werden nur kurz eingeblendet, " +
                "die untere Leiste bleibt stehen.",
            "Deine Einsätze und Einstellungen bleiben bei jedem Update erhalten.",
        ),
    ),
    Neuigkeit(
        "1.3.1",
        listOf(
            "Ruhige Seitenwechsel: Nichts wackelt mehr. Die Seiten werden nur kurz eingeblendet, " +
                "die untere Leiste bleibt stehen.",
            "Unter „Mehr → Einstellungen“ kannst du selbst nach Updates suchen. Gibt es eine neue Version, " +
                "stehen dort „Aktualisieren“ und die Neuerungen.",
            "Android: „Aktualisieren“ lädt die neue Version direkt in der App, du bestätigst nur noch. " +
                "Deine Daten bleiben erhalten.",
            "Neu: Datenschutzerklärung, Nutzungsbedingungen und Open-Source-Lizenzen unter „Mehr“.",
            "Bei der Registrierung stimmst du Datenschutz und Nutzungsbedingungen zu.",
            "„Konto und alle Daten löschen“ entfernt auf Wunsch alles von diesem Handy.",
        ),
    ),
    Neuigkeit(
        "1.2.0",
        listOf(
            "Die App gibt es jetzt auch für das iPhone.",
            "Kurzer Ladebildschirm beim Öffnen – die App startet schneller.",
            "Registrieren und Anmelden mit Vorname, Nachname, E-Mail und Telefonnummer. " +
                "Der Bestätigungscode wird direkt in der App angezeigt.",
            "Nach der Anmeldung legst du deine eigene Liste an: leer, mit der Vorlage oder aus einer Einladung.",
            "Kollegen einladen: Fahrzeuge, Stichworte und auf Wunsch die Besatzung als Einladung teilen.",
            "Alles funktioniert ohne Internet. Deine Daten bleiben nur auf deinem Handy.",
        ),
    ),
    Neuigkeit(
        "1.1.0",
        listOf(
            "Benachrichtigung während des Einsatzes: Datum, Alarmzeit, Fahrzeug und mitlaufende Dauer. " +
                "Status 3, Status 4 und Einsatzende lassen sich direkt dort antippen.",
            "Nach dem Einsatzende zeigt die Benachrichtigung „von … bis …“, bis der Einsatz gespeichert ist.",
            "Ein laufender Einsatz wartet im Hintergrund, während du die App weiter benutzt.",
            "Das Fahrzeug vom letzten Einsatz ist bei neuen Einsätzen schon ausgewählt.",
            "Neue Versionen werden in der App angezeigt (unter „Mehr“ abschaltbar).",
            "Lebendigere Bedienung: wackelnde Symbole in der unteren Leiste, weiche Übergänge, wachsende Diagramme.",
        ),
    ),
    Neuigkeit(
        "1.0.0",
        listOf("Erste Version: Einsätze erfassen, Statistik, Stammdaten, Excel-Austausch und Backup."),
    ),
)
