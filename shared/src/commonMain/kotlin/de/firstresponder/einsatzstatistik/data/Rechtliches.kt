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
 * Die Texte beschreiben, was die App wirklich tut: Alles bleibt auf dem Gerät, ins Internet geht
 * sie nur für Updates (GitHub). [system] ist „android“ oder „ios“, [projekt] das GitHub-Projekt
 * („besitzer/projekt“).
 */
object Rechtliches {

    /**
     * Stand der Fassung, der zugestimmt wurde. Nur bei wesentlichen Änderungen erhöhen – dann fragt
     * die App nach einem Update erneut nach der Zustimmung.
     */
    const val STAND = "2026-12-10"

    /** Datum der aktuellen Texte (auch kleine Ergänzungen ohne neue Zustimmung). */
    const val STAND_TEXT = "11. Dezember 2026"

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
                "Alles, was du einträgst, bleibt auf deinem Handy. Es gibt keinen Server und kein Online-Konto.",
                "Ins Internet geht die App nur für Updates (GitHub) – ohne Einsatz- oder Kontodaten.",
                "Keine Werbung, kein Tracking, keine Analyse, keine Weitergabe von Daten.",
                "Daten verlassen das Handy nur, wenn du selbst etwas teilst, exportierst oder sicherst.",
            ),
            abschnitte = listOf(
                RechtsAbschnitt(
                    "1. Wer ist verantwortlich?",
                    listOf(
                        "Die Einsatz-App ist ein privates, nicht-kommerzielles Projekt. Herausgeber ist der Betreiber " +
                            "des Projekts „Einsatz-App“ auf GitHub, Kontakt über $seite.",
                        "Für die Daten, die du in der App einträgst, bist du selbst verantwortlich – sie liegen nur " +
                            "bei dir. Der Herausgeber bekommt diese Daten nie zu sehen und kann sie auch nicht " +
                            "wiederherstellen. Nutzt du die App für eine Organisation (z. B. Hilfsorganisation oder " +
                            "Feuerwehr), gelten zusätzlich deren Datenschutzregeln.",
                    ),
                ),
                RechtsAbschnitt(
                    "2. Was die App speichert – nur auf deinem Handy",
                    listOf(
                        "• Dein Konto: Vorname, Nachname, E-Mail-Adresse, Telefonnummer und Zeitpunkt der " +
                            "Registrierung. Sie dienen nur der Anmeldung auf diesem Handy, der Begrüßung und als " +
                            "Absender in Einladungen. Der Bestätigungscode wird in der App angezeigt – es wird keine " +
                            "SMS und keine E-Mail verschickt.",
                        "• Deine Einsätze: Einsatznummer, Datum und Uhrzeiten, Alarmierung, Einsatzart, " +
                            "Sonderrechte, Geschlecht und Altersgruppe des Patienten, Fahrzeuge, Einsatzort und " +
                            "Adresse, Kilometer, Besatzung, Transport, Krankenhaus, RTH und Stichwort.",
                        "• Deine Stammdaten: Fahrzeuge, Orte, Krankenhäuser, Stichwörter sowie Namen und " +
                            "Qualifikation der Besatzung.",
                        "• Einstellungen, z. B. Darstellung, Update-Suche und deine Zustimmung zu diesen Texten.",
                        "Zweck ist allein deine persönliche Einsatzdokumentation und -statistik. Die Daten liegen im " +
                            "geschützten Speicher der App, auf den andere Apps nicht zugreifen können. Sie bleiben, " +
                            "bis du sie löschst: einzelne Einsätze, „Konto und alle Daten löschen“ oder die App " +
                            "deinstallieren.",
                    ),
                ),
                RechtsAbschnitt(
                    "3. Patientendaten",
                    listOf(
                        "Angaben wie Einsatzart, Geschlecht und Altersgruppe sind Gesundheitsdaten, sobald sich " +
                            "erkennen lässt, um wen es geht. Trage deshalb keine Namen, Geburtsdaten, Telefonnummern " +
                            "oder genauen Adressen von Patienten ein – beim Einsatzort reichen Ort und Straße ohne " +
                            "Hausnummer. Die Schweigepflicht und die Vorgaben deiner Organisation gelten auch in der App.",
                    ),
                ),
                RechtsAbschnitt(
                    "4. Daten deiner Kollegen",
                    listOf(
                        "Namen in der Besatzung sind Daten anderer Menschen. Trage sie nur ein und gib sie mit " +
                            "Einladungen nur weiter, wenn deine Kollegen damit einverstanden sind.",
                    ),
                ),
                RechtsAbschnitt(
                    "5. Internet: nur für Updates",
                    buildList {
                        add(
                            "Die App funktioniert komplett ohne Internet. Nur für Updates verbindet sie sich mit " +
                                "GitHub (GitHub, Inc., USA, ein Unternehmen von Microsoft):",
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
                                "Geräts werden nie gesendet. GitHub verarbeitet diese Verbindungsdaten in eigener " +
                                "Verantwortung, auch in den USA, und stützt sich dafür nach eigenen Angaben auf das " +
                                "EU-US Data Privacy Framework. Mehr dazu: $GITHUB_DATENSCHUTZ",
                        )
                        add(
                            "Rechtsgrundlage ist das berechtigte Interesse an einer aktuellen und sicheren App " +
                                "(Art. 6 Abs. 1 lit. f DSGVO). Du kannst jederzeit widersprechen, indem du die " +
                                "automatischen Updates ausschaltest.",
                        )
                        add(
                            "Tippst du auf einen Link (z. B. bei den Quellen), öffnet sich die Seite im Browser. " +
                                "Dort gelten die Datenschutzregeln der jeweiligen Website.",
                        )
                    },
                ),
                RechtsAbschnitt(
                    "6. Teilen, Export und Backup – nur wenn du es willst",
                    listOf(
                        "• Einladung: dein Name als Absender und deine Stammdaten (Fahrzeuge, Orte, Krankenhäuser, " +
                            "Stichwörter), auf Wunsch auch die Besatzung – niemals Einsätze." +
                            if (ios) "" else " Auf Wunsch wird die App-Datei mitgeschickt.",
                        "• Excel-Export und Backup: alle Einsätze und Stammdaten (ohne dein Konto).",
                        "Wohin die Datei geht (z. B. Messenger, E-Mail, Cloud), entscheidest du. Dort gelten die " +
                            "Bedingungen des jeweiligen Dienstes. Bewahre Backups sicher auf – sie enthalten deine " +
                            "Einsätze.",
                    ),
                ),
                RechtsAbschnitt(
                    "7. Benachrichtigung im Einsatz",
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
                    "8. Berechtigungen",
                    if (ios) {
                        listOf(
                            "• Mitteilungen: für die Benachrichtigung im Einsatz. Das iPhone fragt vorher nach.",
                            "Die App hat keinen Zugriff auf Standort, Kontakte, Fotos, Kamera oder Mikrofon. Dateien " +
                                "sieht sie nur, wenn du sie selbst auswählst.",
                        )
                    } else {
                        listOf(
                            "• Benachrichtigungen: für die Benachrichtigung im Einsatz (ab Android 13 fragt Android vorher).",
                            "• Internet: nur für Updates.",
                            "• Apps installieren: damit die App ihre eigenen Updates installieren kann. Android " +
                                "fragt einmal, ob du das erlaubst. Ab Android 12 installiert die App danach ihre " +
                                "Updates ohne weitere Nachfrage (Berechtigung „Updates ohne Nachfrage“). Andere Apps " +
                                "installiert sie damit nicht.",
                            "Die App hat keinen Zugriff auf Standort, Kontakte, Fotos, Kamera, Mikrofon oder " +
                                "Telefon. Dateien sieht sie nur, wenn du sie selbst auswählst.",
                        )
                    },
                ),
                RechtsAbschnitt(
                    "9. Sicherung durch das Handy",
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
                    "10. Keine Werbung, kein Tracking",
                    listOf(
                        "Die App enthält keine Werbung, keine Analyse- oder Tracking-Werkzeuge, keine Absturzberichte " +
                            "und keine Cookies. Daten werden weder verkauft noch weitergegeben.",
                    ),
                ),
                RechtsAbschnitt(
                    "11. Deine Rechte",
                    listOf(
                        "Weil alle Daten bei dir liegen, übst du deine Rechte direkt in der App aus:",
                        "• Auskunft und Berichtigung (Art. 15, 16 DSGVO): Einsätze und Profil ansehen und ändern.",
                        "• Datenübertragbarkeit (Art. 20 DSGVO): Excel-Export oder Backup unter „Mehr“.",
                        "• Löschung (Art. 17 DSGVO): einzelne Einsätze löschen oder unter Mehr → Dein Profil " +
                            "„Konto und alle Daten löschen“ – oder die App deinstallieren.",
                        "• Widerspruch (Art. 21 DSGVO): die automatischen Updates ausschalten.",
                        "Du hast außerdem das Recht, dich bei einer Datenschutz-Aufsichtsbehörde zu beschweren " +
                            "(Art. 77 DSGVO), zum Beispiel bei der deines Bundeslandes.",
                    ),
                ),
                RechtsAbschnitt(
                    "12. Sicherheit",
                    listOf(
                        "Schütze dein Handy mit einer Displaysperre. Der Code beim Anmelden schützt nur vor " +
                            "versehentlicher Nutzung – er ersetzt keine Displaysperre, weil er in der App selbst " +
                            "angezeigt wird.",
                    ),
                ),
                RechtsAbschnitt(
                    "13. Änderungen",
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
                "Deine Daten liegen nur bei dir – sichere sie regelmäßig.",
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
                            "(Mehr → Backup speichern).",
                    ),
                ),
                RechtsAbschnitt(
                    "5. Deine Daten",
                    buildList {
                        add(
                            "Deine Daten liegen nur auf deinem Gerät. Der Herausgeber hat keinen Zugriff darauf und " +
                                "kann verlorene Daten nicht wiederherstellen. Für Sicherungen bist du selbst verantwortlich.",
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
                    "6. Updates und Verfügbarkeit",
                    listOf(
                        "Es gibt keinen Anspruch auf Updates, Fehlerbehebungen oder eine bestimmte Verfügbarkeit. " +
                            "Die App kann jederzeit geändert oder eingestellt werden.",
                        "Auf Android installiert die App neue Versionen selbst, solange „Automatisch aktualisieren“ " +
                            "eingeschaltet ist – nie während eines laufenden Einsatzes. Deine Daten bleiben dabei erhalten.",
                    ),
                ),
                RechtsAbschnitt(
                    "7. Haftung",
                    listOf(
                        "Die App wird unentgeltlich überlassen. Der Herausgeber haftet nur für Vorsatz und grobe " +
                            "Fahrlässigkeit. Das gilt nicht für Schäden aus der Verletzung von Leben, Körper oder " +
                            "Gesundheit und nicht, soweit das Gesetz zwingend etwas anderes vorschreibt (z. B. das " +
                            "Produkthaftungsgesetz).",
                        "Für die Richtigkeit und Vollständigkeit von Berechnungen, Statistiken und Vorlagen wird " +
                            "keine Gewähr übernommen.",
                    ),
                ),
                RechtsAbschnitt(
                    "8. Open-Source",
                    listOf(
                        "Die App ist mit freien Bibliotheken gebaut. Deren Lizenzen gelten zusätzlich, siehe " +
                            "„Open-Source-Lizenzen“.",
                    ),
                ),
                RechtsAbschnitt(
                    "9. Änderungen",
                    listOf(
                        "Ändern sich diese Bedingungen, fragt die App nach einem Update erneut nach deiner Zustimmung.",
                    ),
                ),
                RechtsAbschnitt(
                    "10. Schlussbestimmungen",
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
