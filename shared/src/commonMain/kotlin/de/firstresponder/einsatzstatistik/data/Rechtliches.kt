package de.firstresponder.einsatzstatistik.data

/** Ein Abschnitt eines Rechtstextes. Absätze, die mit „• “ beginnen, sind Aufzählungspunkte. */
data class RechtsAbschnitt(val ueberschrift: String, val absaetze: List<String>)

/** Datenschutzerklärung oder Nutzungsbedingungen: kurze Zusammenfassung und die Abschnitte. */
data class RechtsText(val titel: String, val kurzGesagt: List<String>, val abschnitte: List<RechtsAbschnitt>)

/** Eine freie Bibliothek, mit der die App gebaut ist. */
data class Bibliothek(val name: String, val urheber: String, val lizenz: String, val link: String)

/**
 * Datenschutzerklärung, Nutzungsbedingungen und Open-Source-Lizenzen der App.
 *
 * Die Texte beschreiben, was die App wirklich tut: Alles bleibt auf dem Gerät – außer mit „Cloud & KI“
 * (Server bei Cloudflare in der EU, verbundene KI-Assistenten). Ins Internet geht sie sonst nur für
 * Updates (GitHub); mit GPS fragt das Handy seinen Kartendienst nach dem Ortsnamen. [system] ist
 * „android“ oder „ios“, [projekt] das GitHub-Projekt („besitzer/projekt“).
 */
object Rechtliches {

    /**
     * Stand der Fassung, der zugestimmt wurde. Nur bei wesentlichen Änderungen erhöhen – dann fragt
     * die App nach einem Update erneut nach der Zustimmung.
     */
    const val STAND = "2026-12-12"

    /** Datum der aktuellen Texte (auch kleine Ergänzungen ohne neue Zustimmung). */
    const val STAND_TEXT = "31. Dezember 2026"

    private const val GITHUB_DATENSCHUTZ =
        "https://docs.github.com/de/site-policy/privacy-policies/github-general-privacy-statement"

    private fun projektSeite(projekt: String): String =
        if (projekt.isBlank()) "die Projektseite auf GitHub" else "https://github.com/$projekt"

    fun datenschutz(system: String, projekt: String): RechtsText {
        val ios = system == "ios"
        val seite = projektSeite(projekt)
        return RechtsText(
            titel = "Datenschutzerklärung",
            kurzGesagt = listOf(
                "Alles, was du einträgst, bleibt auf deinem Handy – außer du richtest „Cloud & KI“ ein. Dann liegt " +
                    "eine Kopie deiner Einsätze, Dienste, Vorlagen und Stammdaten auf einem Server bei Cloudflare in " +
                    "der EU.",
                "Eine KI wie ChatGPT oder Claude bekommt Daten nur, wenn du sie selbst verbindest – Patientendaten, " +
                    "Adresse und Notiz nur, wenn du das zusätzlich erlaubst.",
                "Sonst geht die App nur für Updates ins Internet (GitHub) – ohne Einsatz- oder Kontodaten. Ist GPS an, " +
                    "fragt das Handy außerdem seinen Kartendienst nach dem Ortsnamen.",
                "Keine Werbung, kein Tracking, keine Analyse, kein Verkauf von Daten.",
                "GPS, Kalender, " + (if (ios) "" else "Alarm-App, ") + "App-Sperre, automatische Sicherung und Cloud & KI " +
                    "sind aus, bis du sie einschaltest.",
                "Daten verlassen das Handy nur, wenn du selbst etwas teilst, exportierst, sicherst, in einen " +
                    "Kalender einträgst oder Cloud & KI nutzt.",
            ),
            abschnitte = listOf(
                RechtsAbschnitt(
                    "1. Wer ist verantwortlich?",
                    listOf(
                        "Die Einsatz-App ist ein privates, nicht-kommerzielles Projekt. Herausgeber ist der Betreiber " +
                            "des Projekts „Einsatz-App“ auf GitHub, Kontakt über $seite.",
                        "Für die Daten, die du in der App einträgst, bist du selbst verantwortlich – sie liegen bei " +
                            "dir. Der Herausgeber bekommt diese Daten nicht zu sehen und kann sie nicht " +
                            "wiederherstellen – außer du nutzt „Cloud & KI“ mit seinem Server (Abschnitt 6). Nutzt du " +
                            "die App für eine Organisation (z. B. Hilfsorganisation oder Feuerwehr), gelten zusätzlich " +
                            "deren Datenschutzregeln.",
                    ),
                ),
                RechtsAbschnitt(
                    "2. Was die App auf deinem Handy speichert",
                    listOf(
                        "• Dein Konto: Vorname, Nachname, E-Mail-Adresse, Telefonnummer und Zeitpunkt der " +
                            "Registrierung. Sie dienen nur der Anmeldung auf diesem Handy, der Begrüßung und als " +
                            "Absender in Einladungen und Berichten. Der Bestätigungscode wird in der App angezeigt – " +
                            "es wird keine SMS und keine E-Mail verschickt.",
                        "• Deine Einsätze: Einsatznummer, Datum und Uhrzeiten, Alarmierung, Einsatzart, " +
                            "Sonderrechte, Geschlecht und Altersgruppe des Patienten, Fahrzeuge, Einsatzort und " +
                            "Adresse, Kilometer, Besatzung, Transport, Krankenhaus, RTH, Stichwort, verbrauchtes Material und deine Notiz.",
                        "• Deine Dienste: Beginn und Ende, Fahrzeug, Besatzung und Notiz.",
                        "• Deine Vorlagen: was eine Vorlage ausfüllt, also Alarmierung, Einsatzart, Sonderrechte, " +
                            "Fahrzeuge, Ort, Besatzung, Transport, Krankenhaus, RTH und Stichwort – nie Zeiten, " +
                            "Adresse, Notiz oder Angaben zum Patienten.",
                        "• Deine Stammdaten: Fahrzeuge, Orte, Krankenhäuser, Stichwörter sowie Namen und " +
                            "Qualifikation der Besatzung.",
                        "• Deine Checklisten: Punkte, Haken und wann du sie zuletzt abgeschlossen hast.",
                        "• Deine Fortbildungen und Nachweise: Bezeichnung, Datum, Stunden, Ablaufdatum, Erinnerung und " +
                            "Notiz. Trage hier keine Befunde oder Diagnosen ein – „Untersuchung gültig bis …“ genügt.",
                        "• Deine eigenen Ziele, z. B. Dienststunden im Monat. Abzeichen rechnet die App jedes Mal " +
                            "neu aus und speichert sie nicht.",
                        "• Einstellungen, z. B. Darstellung, Update-Suche, die Handy-Funktionen, die Verbindung zum " +
                            "Server von Cloud & KI (Adresse und Zugangsschlüssel) und deine Zustimmung zu diesen Texten.",
                        "Zweck ist allein deine persönliche Einsatzdokumentation und -statistik. Die Daten liegen im " +
                            "geschützten Speicher der App, auf den andere Apps nicht zugreifen können. Sie bleiben, " +
                            "bis du sie löschst: einzelne Einsätze, „Konto und alle Daten löschen“ oder die App " +
                            "deinstallieren.",
                        "Gelöschte Einsätze kommen zuerst in den Papierkorb der App. Dort bleiben sie " +
                            "$PAPIERKORB_TAGE Tage auf diesem Handy, damit du sie zurückholen kannst, und werden danach " +
                            "endgültig entfernt – sofort, wenn du sie im Papierkorb löschst, ihn leerst oder „Konto und " +
                            "alle Daten löschen“ wählst. Der Papierkorb kommt nicht in Backups.",
                        "Mit „Cloud & KI“ liegt zusätzlich eine Kopie auf dem Server – siehe Abschnitt 6.",
                    ),
                ),
                RechtsAbschnitt(
                    "3. Patientendaten",
                    listOf(
                        "Angaben wie Einsatzart, Geschlecht und Altersgruppe sind Gesundheitsdaten, sobald sich " +
                            "erkennen lässt, um wen es geht. Trage deshalb keine Namen, Geburtsdaten, Telefonnummern " +
                            "oder genauen Adressen von Patienten ein – beim Einsatzort reichen Ort und Straße ohne " +
                            "Hausnummer. Das gilt auch für die Notiz: Sie erscheint in der Suche, im Excel-Export und – " +
                            "mit „Cloud & KI“ – auf dem Server. " +
                            "Die Schweigepflicht und die Vorgaben deiner Organisation gelten auch in der App.",
                    ),
                ),
                RechtsAbschnitt(
                    "4. Daten deiner Kollegen",
                    listOf(
                        "Namen in der Besatzung sind Daten anderer Menschen. Trage sie nur ein und gib sie mit " +
                            "Einladungen, Berichten, geteilten Einsätzen oder über „Cloud & KI“ nur weiter, wenn deine " +
                            "Kollegen damit einverstanden sind. Eine verbundene KI sieht die Namen der Besatzung.",
                    ),
                ),
                RechtsAbschnitt(
                    "5. Internet: Updates und Ortsnamen",
                    buildList {
                        add(
                            "Die App funktioniert komplett ohne Internet. Selbst verbindet sie sich nur mit dem Server " +
                                "von „Cloud & KI“, wenn du ihn einrichtest (Abschnitt 6), und für Updates mit GitHub " +
                                "(GitHub, Inc., USA, ein Unternehmen von Microsoft):",
                        )
                        add(
                            "• Update-Suche: beim Öffnen der App höchstens einmal pro Stunde und wenn du „Nach Updates " +
                                "suchen“ tippst. Die App liest dabei eine kleine Datei mit der neuesten Versionsnummer " +
                                "aus dem Projekt auf GitHub.",
                        )
                        add(
                            if (ios) {
                                "• „Aktualisieren“ öffnet die Download-Seite im Browser. Die automatische Suche lässt " +
                                    "sich unter Mehr → Einstellungen → Updates ausschalten."
                            } else {
                                "• Automatische Updates: Gibt es eine neue Version, lädt die App sie von GitHub und " +
                                    "installiert sie, sobald du die App verlässt – nie während eines laufenden Einsatzes. " +
                                    "Vorher prüft sie, ob die Datei vollständig, unverändert und mit demselben Schlüssel " +
                                    "signiert ist wie die installierte App. Unter Mehr → Einstellungen → Updates kannst " +
                                    "du das ausschalten; dann lädt die App erst, wenn du „Aktualisieren“ tippst."
                            },
                        )
                        add(
                            "Dabei werden nur technisch nötige Daten übertragen: deine IP-Adresse, Datum und Uhrzeit " +
                                "sowie die Versionsnummer der App. Einsatzdaten, Kontodaten oder Kennungen deines " +
                                "Geräts bekommt GitHub nie. GitHub verarbeitet diese Verbindungsdaten in eigener " +
                                "Verantwortung, auch in den USA, und stützt sich dafür nach eigenen Angaben auf das " +
                                "EU-US Data Privacy Framework. Mehr dazu: $GITHUB_DATENSCHUTZ",
                        )
                        add(
                            "Rechtsgrundlage ist das berechtigte Interesse an einer aktuellen und sicheren App " +
                                "(Art. 6 Abs. 1 lit. f DSGVO). Du kannst jederzeit widersprechen, indem du die " +
                                "automatischen Updates ausschaltest.",
                        )
                        add(
                            "• Ortsnamen: Nur wenn du „GPS: Kilometer & Ort“ einschaltest, fragt das Handy bei " +
                                "Status 4 einmal nach dem Ortsnamen zu deinem Standort. Das erledigt der Ortsdienst des " +
                                (if (ios) "iPhones, also Apple." else "Systems, auf den meisten Android-Handys Google (Google Play-Dienste).") +
                                " Übertragen werden nur die Koordinaten dieses einen Punktes, keine Einsatz- oder " +
                                "Kontodaten. Es gelten die Datenschutzregeln von " + (if (ios) "Apple." else "Google bzw. des Herstellers deines Handys."),
                        )
                        add(
                            "Tippst du auf einen Link (z. B. bei den Quellen), öffnet sich die Seite im Browser. " +
                                "Dort gelten die Datenschutzregeln der jeweiligen Website.",
                        )
                    },
                ),
                RechtsAbschnitt(
                    "6. Cloud & KI – nur wenn du es einrichtest",
                    listOf(
                        "„Cloud & KI“ unter „Mehr“ ist aus, bis du dein Konto mit einem Verbindungslink mit einem " +
                            "Einsatz-App-Server verbindest. Dann gleicht die App deine Daten automatisch mit dem Server " +
                            "ab – auf Wunsch auch mit weiteren eigenen Geräten –, und du kannst KI-Assistenten wie " +
                            "ChatGPT oder Claude damit arbeiten lassen.",
                        "• Verantwortlich für die Daten auf dem Server ist, wer den Server betreibt und dir den " +
                            "Verbindungslink gegeben hat – in der Regel der Herausgeber. Technisch kann er über sein " +
                            "Cloudflare-Konto auf die gespeicherten Daten zugreifen. Er nutzt sie nur für den Abgleich " +
                            "und die KI-Verbindungen und gibt sie nicht weiter.",
                        "• Der Server läuft bei Cloudflare, Inc. (USA) als Auftragsverarbeiter. Gespeichert werden " +
                            "deine Einsatzdaten nur in Rechenzentren in der EU, verschlüsselt (AES-256). Die Verbindung " +
                            "ist verschlüsselt (HTTPS) und läuft über das Rechenzentrum von Cloudflare, das dir – oder " +
                            "der KI – am nächsten liegt; dabei verarbeitet Cloudflare technisch bedingt die IP-Adresse. " +
                            "Für Übermittlungen in die USA stützt sich Cloudflare auf das EU-US Data Privacy Framework " +
                            "und EU-Standardvertragsklauseln.",
                        "• Auf den Server kommen: deine Einsätze mit allen Angaben – auch Geschlecht und Altersgruppe " +
                            "des Patienten, Adresse und Notiz –, der Papierkorb, Dienste, Vorlagen, Auswahllisten, die " +
                            "Besatzung (Namen und Qualifikation), Stichwörter, Checklisten, Fortbildungen und Nachweise und deine " +
                            "Ziele. Dazu speichert der Server, wann das " +
                            "Konto angelegt und zuletzt benutzt wurde, deine Zeitzone und den Zugangsschlüssel (nur als " +
                            "Prüfsumme). Dein Profil (Name, E-Mail, Telefon), deine Einstellungen und Passwörter bleiben " +
                            "auf dem Handy. Zugriffsprotokolle führt der Server nicht; IP-Adressen speichert er nur als " +
                            "Prüfsumme und höchstens eine Stunde, um das Durchprobieren von Codes zu bremsen.",
                        "• KI verbinden: Du trägst die Adresse des Servers bei der KI ein und bestätigst auf der " +
                            "Seite des Servers mit einem Kopplungscode aus der App (8 Ziffern, 10 Minuten gültig, nur " +
                            "einmal). Dabei legst du fest, ob die KI nur lesen oder auch ändern darf. Eine verbundene KI " +
                            "kann auf deine Anfrage hin Einsätze, Dienste, Vorlagen, Stammdaten (auch die Namen der " +
                            "Besatzung) und Statistiken lesen und – wenn erlaubt – anlegen, ändern und löschen. " +
                            "Geschlecht und Altersgruppe des Patienten, Adresse und Notiz bekommt sie nur, wenn du unter " +
                            "Cloud & KI „Patientendaten, Adresse und Notiz freigeben“ einschaltest.",
                        "• Was die KI liest, verarbeitet ihr Anbieter (z. B. OpenAI bei ChatGPT, Anthropic bei Claude) " +
                            "in eigener Verantwortung nach seinen Datenschutzregeln, in der Regel auch in den USA. Ob " +
                            "deine Chats gespeichert oder zum Trainieren genutzt werden, stellst du dort ein.",
                        "• Je KI-Verbindung merkt sich der Server den Namen der KI-App, wann sie verbunden wurde und " +
                            "ob sie ändern darf. Ihre Zugangsschlüssel liegen nur als Prüfsumme oder verschlüsselt in " +
                            "einem Speicher von Cloudflare, der nicht auf die EU beschränkt ist – ohne Einsatzdaten. " +
                            "Jede Änderung einer KI steht mit dem Stand vorher und nachher im KI-Protokoll, höchstens " +
                            "90 Tage lang. Verbindungen trennst du in der App; ungenutzte laufen nach 30 Tagen ab.",
                        "• Löschen: „Konto auf dem Server löschen“ unter Cloud & KI oder „Konto und alle Daten " +
                            "löschen“ löscht dein Konto auf dem Server mit allen Daten und trennt alle KI-Verbindungen – " +
                            "ohne Internet holt die App das nach, sobald sie wieder online ist. „Dieses Handy trennen“ " +
                            "beendet nur den Abgleich auf diesem Handy; die Daten auf dem Server bleiben. Gelöschte " +
                            "Einsätze bleiben wie in der App $PAPIERKORB_TAGE Tage im Papierkorb, danach bleibt nur ein " +
                            "Vermerk ohne Inhalt, damit alle Geräte vom Löschen erfahren. Konten, die ein Jahr lang " +
                            "weder ein Gerät noch eine KI benutzt hat, löscht der Server von selbst. In den technischen " +
                            "Sicherungen von Cloudflare können gelöschte Daten noch bis zu 30 Tage stecken.",
                        "Rechtsgrundlage ist deine Einwilligung (Art. 6 Abs. 1 lit. a DSGVO): Du richtest Cloud & KI " +
                            "selbst ein und kannst die Einwilligung jederzeit widerrufen, indem du das Konto auf dem " +
                            "Server löschst. Bis dahin bleibt die Verarbeitung rechtmäßig.",
                    ),
                ),
                RechtsAbschnitt(
                    "7. Handy-Funktionen",
                    buildList {
                        add("Diese Funktionen schaltest du unter „Mehr“ ein und aus:")
                        add(
                            "• GPS: Kilometer & Ort (aus, bis du es einschaltest): Bei einem laufenden Einsatz misst " +
                                "das Handy die Strecke von „Status 3“ bis „Status 4“" +
                                (if (ios) "" else " – sichtbar an der Benachrichtigung des Einsatzes") +
                                ". Gespeichert wird nur das Ergebnis: die Kilometer und ein Vorschlag für Ort und " +
                                "Straße, kein Standortverlauf. Kilometer und – wenn er in deiner Ortsliste steht – " +
                                "den Ort trägt die App in leere Felder ein; die Straße erst, wenn du sie antippst.",
                        )
                        if (!ios) {
                            add(
                                "• Alarm-App koppeln (aus, bis du es einschaltest): Mit dem „Benachrichtigungszugriff“, " +
                                    "den du selbst in den Android-Einstellungen erteilst, liest die App die " +
                                    "Benachrichtigungen der Alarm-App, die du auswählst (z. B. DIVERA 24/7 oder Alamos). " +
                                    "Technisch gibt Android damit Zugriff auf alle Benachrichtigungen; die App wertet " +
                                    "aber nur die der gewählten Alarm-App aus und nur, solange die Kopplung eingeschaltet " +
                                    "ist. Aus dem Alarm übernimmt sie Alarmzeit sowie – wenn sie in deinen Listen stehen – " +
                                    "Alarmierung, Stichwort und Einsatznummer. Der Alarmtext selbst wird nicht " +
                                    "gespeichert. Für die Auswahl merkt sich die App die Namen der Apps, die zuletzt " +
                                    "Benachrichtigungen geschickt haben, nie deren Inhalt. Den Zugriff kannst du " +
                                    "jederzeit in den Android-Einstellungen wieder entziehen.",
                            )
                        }
                        add(
                            "• Alarmtext einfügen: Den Text einer Alarm-Nachricht, den du selbst einfügst" +
                                (if (ios) "" else " oder per „Teilen“ an die App schickst") +
                                ", wertet die App nur auf dem Handy aus. Sie übernimmt daraus Einsatznummer und " +
                                "Uhrzeit sowie – wenn sie in deinen Listen stehen – Alarmierung und Stichwort. Der Text " +
                                "selbst wird nicht gespeichert. Die Zwischenablage liest die App nur, wenn du " +
                                "„Aus der Zwischenablage einfügen“ tippst.",
                        )
                        add(
                            "• Einsatz per Sprache: Das Gesprochene wandelt nicht die App in Text um, sondern die " +
                                (
                                    if (ios) {
                                        "Diktierfunktion deiner iPhone-Tastatur (Apple). "
                                    } else {
                                        "Spracheingabe deines Handys, meist von Google. "
                                    }
                                    ) +
                                "Je nach Einstellung des Handys wird die Aufnahme dafür an diesen Anbieter geschickt; es " +
                                "gilt dessen Datenschutzerklärung. Die Einsatz-App bekommt nur den fertigen Text, wertet " +
                                "ihn auf dem Handy aus und speichert ihn nicht – nur die Angaben, die du übernimmst. " +
                                "Sprich keine Patientennamen.",
                        )
                        add(
                            "• Kalender-Eintrag (aus, bis du es einschaltest): Die App trägt Einsätze als Termine in " +
                                "den Kalender ein, den du auswählst – mit Stichwort oder Einsatzart, Ort, Uhrzeiten, " +
                                "Einsatznummer, Fahrzeug und Alarmierung. Patientenangaben, Adresse, Notiz und " +
                                "Besatzung kommen nicht in den Kalender. Gehört der Kalender zu einem Konto (z. B. " +
                                "Google, iCloud oder Exchange), gleicht das Handy die Termine mit diesem Anbieter ab; " +
                                "dort gelten dessen Datenschutzregeln. Lesen muss die App den Kalender nur, um dir die " +
                                "Kalender zur Auswahl zu zeigen und ihre eigenen Termine zu ändern.",
                        )
                        add(
                            "• App-Sperre (aus, bis du es einschaltest): " +
                                (if (ios) "Face ID, Touch ID" else "Fingerabdruck, Gesichtserkennung") +
                                " oder die Geräte-PIN prüft das Betriebssystem. Die App erfährt nur, ob die " +
                                "Bestätigung geklappt hat – biometrische Daten bekommt sie nie zu sehen.",
                        )
                        add(
                            "• Automatische Sicherung (aus, bis du es einschaltest): Nach Änderungen speichert die " +
                                "App eine Sicherungsdatei mit allen Einsätzen (mit Notizen), Diensten und Stammdaten – " +
                                "ohne dein Konto – " +
                                (
                                    if (ios) {
                                        "in der Dateien-App unter „Auf meinem iPhone › Einsatz-App › Sicherung“"
                                    } else {
                                        "im Ordner „Download/Einsatz-App“ oder in einer Datei, die du auswählst (z. B. bei " +
                                            "einem Cloud-Speicher)"
                                    }
                                    ) +
                                ", dazu eine Fassung je Monat. Mit „Backup mit Passwort“ ist sie verschlüsselt, sonst " +
                                "nicht: " +
                                (
                                    if (ios) {
                                        "Wer Zugriff auf dein Handy oder deine Sicherungen hat, kann sie lesen."
                                    } else {
                                        "Apps mit Zugriff auf deine Downloads, der gewählte Cloud-Anbieter und jeder mit " +
                                            "Zugriff auf dein Handy können sie lesen."
                                    }
                                    ),
                        )
                        add(
                            "• Erinnerung bei Lücken (an, abschaltbar): Fehlen bei einem gespeicherten Einsatz noch " +
                                "Angaben, erinnert dich das Handy nach etwa einer Stunde (nachts erst am Morgen) mit " +
                                "einer Mitteilung: Einsatznummer, Datum und welche Angaben fehlen.",
                        )
                        add(
                            "• Besatzung merken (an, abschaltbar): Bei einem neuen Einsatz trägt die App die " +
                                "Besatzung des laufenden Dienstes oder des letzten Einsatzes (bis 12 Stunden zurück) vor.",
                        )
                        add(
                            if (ios) {
                                "• Schnellstart: Die Kurzbefehle am App-Symbol starten einen Einsatz oder setzen " +
                                    "Status 3, Status 4 und Einsatzende. Sie zeigen keine Daten."
                            } else {
                                "• Schnellstart: Kurzbefehle am App-Symbol und das Widget starten einen Einsatz und " +
                                    "setzen die Status. Während eines Einsatzes zeigt das Widget auf dem Startbildschirm " +
                                    "Alarmzeit, Status und Fahrzeug – wie die Benachrichtigung."
                            },
                        )
                    },
                ),
                RechtsAbschnitt(
                    "8. Teilen, Export, Bericht und Backup – nur wenn du es willst",
                    listOf(
                        "• Einladung: dein Name als Absender und deine Stammdaten (Fahrzeuge, Orte, Krankenhäuser, " +
                            "Alarmierungsarten, Stichwörter), auf Wunsch auch die Besatzung – niemals Einsätze oder " +
                            "Dienste. Sie stecken im Einladungscode der Nachricht, die du verschickst oder kopierst. Der " +
                            "Code ist nur verpackt, nicht verschlüsselt: Wer die Nachricht hat, kann ihn mit der " +
                            "Einsatz-App lesen – schicke sie nur an Kollegen." +
                            (if (ios) "" else " Die App-Datei schickst du auf Wunsch getrennt.") +
                            " Einen Einladungscode, den du einfügst" +
                            (if (ios) "" else " oder per „Teilen“ an die App schickst") +
                            ", liest die App nur auf dem Handy; übernommen wird erst, wenn du es bestätigst.",
                        "• Einsätze an die Besatzung: die Einsätze, die du auswählst, mit Nummer, Datum, Uhrzeiten, " +
                            "Alarmierung, Einsatzart, Sonderrechten, Geschlecht und Altersgruppe des Patienten, " +
                            "Fahrzeugen, Ort, Kilometern, Besatzung mit Qualifikation, Transport, Krankenhaus, RTH und " +
                            "Stichwort, dazu dein Name als Absender – ohne Adresse, Notiz und Material. Wer die Datei mit der " +
                            "Einsatz-App öffnet, kann die Einsätze in seine Liste übernehmen.",
                        "• Statistik als Bild: nur Zahlen, z. B. Einsätze, Dienststunden, Kilometer und Einsätze je " +
                            "Monat – ohne Namen, Orte, Einsatzarten und Patientenangaben.",
                        "• Excel-Export: alle Einsätze (mit Notizen), Dienste und Stammdaten. Backup: zusätzlich Vorlagen, " +
                            "Material, Checklisten, Fortbildungen und Nachweise und deine Ziele " +
                            "(ohne dein Konto und ohne den Papierkorb).",
                        "• Backup mit Passwort (aus, bis du es einschaltest): Gespeicherte Backups und die automatische " +
                            "Sicherung werden mit AES-256 verschlüsselt; der Schlüssel wird mit PBKDF2 aus deinem " +
                            "Passwort abgeleitet. Die App merkt sich nur diesen Schlüssel, nie das Passwort. Ohne das " +
                            "Passwort lässt sich ein solches Backup auf einem anderen Handy nicht öffnen – auch der " +
                            "Herausgeber kann es nicht. Der Excel-Export ist nie verschlüsselt.",
                        "• Bericht als PDF: dein Name, Kennzahlen, Diagramme, Ranglisten (auch der Besatzung), " +
                            "Bestwerte, Dienststunden und die Liste der Einsätze mit Nummer, Datum, Uhrzeit, " +
                            "Alarmierung, Einsatzart, Ort und Stichwort – ohne Adressen, Notizen und Patientenangaben.",
                        "Wohin die Nachricht oder Datei geht (z. B. Messenger, SMS, E-Mail, Cloud), entscheidest du. Dort gelten die " +
                            "Bedingungen des jeweiligen Dienstes. Bewahre Backups sicher auf – sie enthalten deine " +
                            "Einsätze.",
                    ),
                ),
                RechtsAbschnitt(
                    "9. Benachrichtigung im Einsatz",
                    listOf(
                        "Während eines laufenden Einsatzes zeigt die App eine Benachrichtigung mit Datum, Alarmzeit, " +
                            "Fahrzeug und Dauer. Sie entsteht nur auf dem Handy, es gibt keinen Push-Dienst. " +
                            if (ios) {
                                "Ob sie auf dem Sperrbildschirm mit Inhalt erscheint, stellst du in den iPhone-" +
                                    "Einstellungen unter „Mitteilungen → Vorschauen zeigen“ ein."
                            } else {
                                "Auf dem Sperrbildschirm zeigt Android nur eine Kurzfassung (Beginn und Fahrzeug)."
                            },
                    ),
                ),
                RechtsAbschnitt(
                    "10. Berechtigungen",
                    if (ios) {
                        listOf(
                            "• Mitteilungen: für die Benachrichtigung im Einsatz und die Erinnerungen (Lücken, Fristen). Das " +
                                "iPhone fragt vorher nach.",
                            "• Standort: nur für „GPS: Kilometer & Ort“. Gemessen wird nur zwischen Status 3 und " +
                                "Status 4 eines laufenden Einsatzes; das iPhone zeigt das oben am Bildschirm an.",
                            "• Kalender: nur für den Kalender-Eintrag.",
                            "• Face ID: nur für die App-Sperre.",
                            "Die App hat keinen Zugriff auf Kontakte, Fotos, Kamera oder Mikrofon. Dateien sieht sie " +
                                "nur, wenn du sie selbst auswählst.",
                        )
                    } else {
                        listOf(
                            "• Benachrichtigungen: für die Benachrichtigung im Einsatz und die Erinnerungen (Lücken, Fristen) " +
                                "(ab Android 13 fragt Android vorher).",
                            "• Internet: für Updates und – wenn du es einrichtest – für Cloud & KI.",
                            "• Apps installieren: damit die App ihre eigenen Updates installieren kann. Android " +
                                "fragt einmal, ob du das erlaubst. Ab Android 12 installiert die App danach ihre " +
                                "Updates ohne weitere Nachfrage (Berechtigung „Updates ohne Nachfrage“). Andere Apps " +
                                "installiert sie damit nicht.",
                            "• Standort: nur für „GPS: Kilometer & Ort“, nur zwischen Status 3 und Status 4 eines " +
                                "laufenden Einsatzes und nur mit sichtbarer Benachrichtigung. Zugriff „immer“ fordert " +
                                "die App nicht an.",
                            "• Nach dem Einschalten starten: damit Erinnerungen an ablaufende Nachweise auch nach einem " +
                                "Neustart des Handys kommen.",
                            "• Kalender: nur für den Kalender-Eintrag.",
                            "• Biometrie: nur für die App-Sperre.",
                            "• Benachrichtigungszugriff: nur für „Alarm-App koppeln“. Den erteilst du selbst in den " +
                                "Android-Einstellungen.",
                            "Die App hat keinen Zugriff auf Kontakte, Fotos, Kamera, Mikrofon oder Telefon. Dateien " +
                                "sieht sie nur, wenn du sie selbst auswählst – und ihre eigene Sicherung im " +
                                "Download-Ordner.",
                        )
                    },
                ),
                RechtsAbschnitt(
                    "11. Sicherung durch das Handy",
                    listOf(
                        if (ios) {
                            "Nutzt du iCloud-Backup oder Sicherungen am Computer, sind die Daten der App darin " +
                                "enthalten. Das steuerst du in den iPhone-Einstellungen."
                        } else {
                            "Ist auf deinem Handy die Android-Sicherung eingeschaltet, sichert Android die Daten der " +
                                "App verschlüsselt in deinem Google-Konto und nimmt sie beim Umzug auf ein neues Handy " +
                                "mit. Das steuerst du in den Android-Einstellungen unter „Sicherung“."
                        },
                    ),
                ),
                RechtsAbschnitt(
                    "12. Keine Werbung, kein Tracking",
                    listOf(
                        "Die App enthält keine Werbung, keine Analyse- oder Tracking-Werkzeuge, keine Absturzberichte " +
                            "und keine Cookies. Daten werden weder verkauft noch an andere weitergegeben – an eine KI " +
                            "nur, wenn du sie selbst verbindest.",
                    ),
                ),
                RechtsAbschnitt(
                    "13. Deine Rechte",
                    listOf(
                        "Deine Rechte übst du direkt in der App aus – auch für die Kopie auf dem Server, denn die App " +
                            "gleicht sie ab:",
                        "• Auskunft und Berichtigung (Art. 15, 16 DSGVO): Einsätze, Dienste und Profil ansehen und " +
                            "ändern; was eine KI geändert hat, zeigt das KI-Protokoll unter Cloud & KI.",
                        "• Datenübertragbarkeit (Art. 20 DSGVO): Excel-Export oder Backup unter „Mehr“.",
                        "• Löschung (Art. 17 DSGVO): einzelne Einsätze oder Dienste löschen (Einsätze danach auch im " +
                            "Papierkorb) oder unter Mehr → Dein Profil „Konto und alle Daten löschen“ (auch auf dem " +
                            "Server) – oder die App deinstallieren; ein Konto auf dem Server bleibt dann bestehen, bis " +
                            "du es löschen lässt oder es ein Jahr lang nicht benutzt wurde. Sicherungsdateien, geteilte " +
                            "Dateien und Kalendertermine löschst du dort, wo sie liegen.",
                        "• Widerspruch und Widerruf (Art. 21, Art. 7 Abs. 3 DSGVO): die automatischen Updates oder die " +
                            "Handy-Funktionen ausschalten, eine KI trennen oder das Konto auf dem Server löschen.",
                        "Zu den Daten auf dem Server kannst du dich auch an dessen Betreiber wenden.",
                        "Du hast außerdem das Recht, dich bei einer Datenschutz-Aufsichtsbehörde zu beschweren " +
                            "(Art. 77 DSGVO), zum Beispiel bei der deines Bundeslandes.",
                    ),
                ),
                RechtsAbschnitt(
                    "14. Sicherheit",
                    listOf(
                        "Schütze dein Handy mit einer Displaysperre. Zusätzlich kannst du unter „Mehr“ die App-Sperre " +
                            "einschalten. Der Code beim Anmelden schützt nur vor versehentlicher Nutzung – er ersetzt " +
                            "keine Displaysperre, weil er in der App selbst angezeigt wird. Backups kannst du unter " +
                            "„Mehr“ mit einem Passwort verschlüsseln.",
                        "Der Gerätelink unter Cloud & KI enthält den Zugang zu deinem Konto auf dem Server: Wer ihn " +
                            "hat, kann alle Daten dort lesen und ändern. Gib ihn nur in deine eigenen Geräte ein und " +
                            "erlaube einer KI das Ändern nur, wenn du es brauchst.",
                    ),
                ),
                RechtsAbschnitt(
                    "15. Änderungen",
                    listOf(
                        "Ändert sich diese Erklärung, weist die App nach einem Update darauf hin. " +
                            "Stand: $STAND_TEXT.",
                    ),
                ),
            ),
        )
    }

    fun nutzungsbedingungen(system: String, projekt: String): RechtsText {
        val ios = system == "ios"
        val seite = projektSeite(projekt)
        return RechtsText(
            titel = "Nutzungsbedingungen",
            kurzGesagt = listOf(
                "Die App ist kostenlos und für deine persönliche Einsatzstatistik gedacht.",
                "Sie ist kein Alarmierungssystem, keine offizielle Dokumentation und kein Medizinprodukt.",
                "Du achtest auf Schweigepflicht und Datenschutz – keine Patientennamen oder genauen Adressen.",
                "Deine Daten liegen bei dir – sichere sie regelmäßig. „Cloud & KI“ ist freiwillig und ersetzt keine Sicherung.",
                "Was eine KI anlegt, ändert oder löscht, prüfst du – sie kann sich irren.",
            ),
            abschnitte = listOf(
                RechtsAbschnitt(
                    "1. Anbieter",
                    listOf(
                        "Die Einsatz-App ist ein privates, nicht-kommerzielles Projekt ohne Gewinnabsicht. Sie wird " +
                            "kostenlos und ohne Werbung weitergegeben. Kontakt über $seite.",
                        "Mit der Registrierung stimmst du diesen Bedingungen und der Datenschutzerklärung zu.",
                    ),
                ),
                RechtsAbschnitt(
                    "2. Wofür die App da ist",
                    listOf(
                        "Die App dient der persönlichen Dokumentation und Auswertung deiner Einsätze als First " +
                            "Responder. Sie ist kein Alarmierungs- oder Einsatzführungssystem, ersetzt nicht die " +
                            "vorgeschriebene Einsatzdokumentation deiner Organisation und ist kein Medizinprodukt. " +
                            "Sie gibt keine medizinischen Empfehlungen.",
                        "Die Handy-Funktionen sind Hilfen ohne Gewähr: Die Kopplung mit einer Alarm-App ersetzt " +
                            "keine Alarmierung und kann einen Alarm auch einmal nicht erkennen; per GPS gemessene " +
                            "Kilometer und vorgeschlagene Orte können ungenau sein. Prüfe die Angaben vor dem Speichern.",
                        "Eine verbundene KI kann sich irren und Einsätze, Dienste, Vorlagen oder Stammdaten falsch " +
                            "anlegen, ändern oder löschen. Prüfe ihre Änderungen (KI-Protokoll unter Mehr → Cloud & KI) " +
                            "und erlaube das Ändern nur, wenn du es brauchst.",
                    ),
                ),
                RechtsAbschnitt(
                    "3. Keine offizielle App",
                    listOf(
                        "Die App ist kein Angebot einer Hilfsorganisation, Feuerwehr, Leitstelle oder Behörde. " +
                            "Funkrufnamen, Krankenhäuser, Stichwörter und Quellen sind öffentlich recherchierte " +
                            "Vorlagen ohne Gewähr. Maßgeblich ist die örtliche Alarm- und Ausrückeordnung.",
                    ),
                ),
                RechtsAbschnitt(
                    "4. Deine Verantwortung",
                    listOf(
                        "• Halte Schweigepflicht und Datenschutz ein: keine Namen, Geburtsdaten oder genauen " +
                            "Adressen von Patienten.",
                        "• Trage Kollegen nur mit ihrem Einverständnis ein und teile ihre Namen nur mit Einverständnis.",
                        "• Beachte die Regeln deiner Organisation, z. B. ob private Aufzeichnungen erlaubt sind.",
                        "• Bediene die App nicht, während du ein Fahrzeug fährst.",
                        "• Schütze dein Handy mit einer Displaysperre und sichere deine Daten regelmäßig " +
                            "(Mehr → Backup speichern oder automatische Sicherung).",
                        "• Gib den Gerätelink von Cloud & KI nicht weiter und verbinde nur KI-Assistenten, deren " +
                            "Bedingungen du akzeptierst.",
                    ),
                ),
                RechtsAbschnitt(
                    "5. Deine Daten",
                    buildList {
                        add(
                            "Deine Daten liegen auf deinem Gerät und – wenn du „Cloud & KI“ nutzt – als Kopie auf dem " +
                                "Server. Der Abgleich ist keine Sicherung: Was auf einem Gerät oder durch eine KI " +
                                "geändert oder gelöscht wird, ändert sich auf allen verbundenen Geräten. Verlorene Daten " +
                                "kann der Herausgeber nicht wiederherstellen; für Sicherungen bist du selbst verantwortlich.",
                        )
                        if (ios) {
                            add(
                                "Die iPhone-Version ohne Apple-Entwicklerkonto läuft jeweils 7 Tage und muss dann neu " +
                                    "installiert werden. Die Daten bleiben dabei erhalten, solange die App nicht " +
                                    "gelöscht wird.",
                            )
                        }
                    },
                ),
                RechtsAbschnitt(
                    "6. Cloud & KI",
                    listOf(
                        "„Cloud & KI“ ist ein freiwilliges Zusatzangebot ohne Anspruch auf Verfügbarkeit. Wer einen " +
                            "Server betreibt, entscheidet, wer dort ein Konto bekommt, und kann ihn jederzeit " +
                            "einschränken oder einstellen; die Daten auf deinen Geräten bleiben davon unberührt. " +
                            "Konten, die ein Jahr lang nicht benutzt wurden, werden gelöscht.",
                        "Für ChatGPT, Claude und andere KI-Assistenten gelten zusätzlich die Bedingungen ihrer Anbieter.",
                    ),
                ),
                RechtsAbschnitt(
                    "7. Updates und Verfügbarkeit",
                    listOf(
                        "Es gibt keinen Anspruch auf Updates, Fehlerbehebungen oder eine bestimmte Verfügbarkeit. " +
                            "Die App kann jederzeit geändert oder eingestellt werden.",
                        "Auf Android installiert die App neue Versionen selbst, solange „Automatisch aktualisieren“ " +
                            "eingeschaltet ist – nie während eines laufenden Einsatzes. Deine Daten bleiben dabei erhalten.",
                    ),
                ),
                RechtsAbschnitt(
                    "8. Haftung",
                    listOf(
                        "Die App wird unentgeltlich überlassen. Der Herausgeber haftet nur für Vorsatz und grobe " +
                            "Fahrlässigkeit. Das gilt nicht für Schäden aus der Verletzung von Leben, Körper oder " +
                            "Gesundheit und nicht, soweit das Gesetz zwingend etwas anderes vorschreibt (z. B. das " +
                            "Produkthaftungsgesetz).",
                        "Für die Richtigkeit und Vollständigkeit von Berechnungen, Statistiken, Vorlagen sowie " +
                            "Antworten und Änderungen einer KI wird keine Gewähr übernommen.",
                    ),
                ),
                RechtsAbschnitt(
                    "9. Open-Source",
                    listOf(
                        "Die App ist mit freien Bibliotheken gebaut. Deren Lizenzen gelten zusätzlich, siehe " +
                            "„Open-Source-Lizenzen“.",
                    ),
                ),
                RechtsAbschnitt(
                    "10. Änderungen",
                    listOf(
                        "Ändern sich diese Bedingungen, fragt die App nach einem Update erneut nach deiner Zustimmung.",
                    ),
                ),
                RechtsAbschnitt(
                    "11. Schlussbestimmungen",
                    listOf(
                        "Es gilt das Recht der Bundesrepublik Deutschland. Zwingende Verbraucherschutzvorschriften " +
                            "des Staates, in dem du wohnst, bleiben unberührt. Ist eine Bestimmung unwirksam, " +
                            "bleiben die übrigen wirksam. Stand: $STAND_TEXT.",
                    ),
                ),
            ),
        )
    }

    /** Die freien Bibliotheken der App; auf dem iPhone zusätzlich die mitgelieferte Grafik (Skia). */
    fun bibliotheken(system: String): List<Bibliothek> = buildList {
        val apache = "Apache License 2.0"
        add(Bibliothek("Kotlin und Kotlin-Standardbibliothek", "JetBrains s.r.o. und Mitwirkende", apache, "https://github.com/JetBrains/kotlin"))
        add(Bibliothek("kotlinx.coroutines", "JetBrains s.r.o. und Mitwirkende", apache, "https://github.com/Kotlin/kotlinx.coroutines"))
        add(Bibliothek("kotlinx.serialization", "JetBrains s.r.o. und Mitwirkende", apache, "https://github.com/Kotlin/kotlinx.serialization"))
        add(Bibliothek("kotlinx-datetime", "JetBrains s.r.o. und Mitwirkende", apache, "https://github.com/Kotlin/kotlinx-datetime"))
        add(Bibliothek("Compose Multiplatform", "JetBrains s.r.o. und Mitwirkende", apache, "https://github.com/JetBrains/compose-multiplatform"))
        add(Bibliothek("Jetpack Compose und Lifecycle", "The Android Open Source Project", apache, "https://developer.android.com/jetpack/androidx"))
        if (system != "ios") {
            add(Bibliothek("AndroidX Core, Activity und SplashScreen", "The Android Open Source Project", apache, "https://developer.android.com/jetpack/androidx"))
        }
        add(Bibliothek("Material Design Icons", "Google LLC", apache, "https://github.com/google/material-design-icons"))
        add(Bibliothek("Okio", "Square, Inc.", apache, "https://github.com/square/okio"))
        if (system == "ios") {
            add(Bibliothek("Skiko", "JetBrains s.r.o. und Mitwirkende", apache, "https://github.com/JetBrains/skiko"))
            add(Bibliothek("Skia", "Google Inc.", "BSD-3-Clause", "https://skia.org"))
            add(
                Bibliothek(
                    "In Skia enthalten: ICU, HarfBuzz, libpng, libjpeg-turbo, libwebp, expat, zlib, Piex, DNG SDK",
                    "Unicode, Inc.; HarfBuzz-Autoren; libpng-Autoren; libjpeg-turbo-Projekt; Google; expat-Autoren; " +
                        "Jean-loup Gailly und Mark Adler; Adobe",
                    "Unicode-Lizenz, MIT, libpng-Lizenz, IJG/BSD-3-Clause, BSD-3-Clause, MIT, zlib-Lizenz, Apache 2.0, DNG-SDK-Lizenz",
                    "https://skia.googlesource.com/skia/+/main/DEPS",
                ),
            )
        }
    }
}
