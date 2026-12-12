# Einsatz-App Server

Eigener kleiner Server für die Einsatz-App, läuft kostenlos bei **Cloudflare Workers**:

- **Cloud-Abgleich:** Die App gleicht Einsätze, Dienste, Vorlagen und Stammdaten mit dem Server ab
  (auch zwischen mehreren Geräten desselben Kontos).
- **KI-Zugang (MCP):** ChatGPT, Claude und andere KI-Assistenten können die Einsatzdaten über das
  Model Context Protocol lesen, auswerten und – wenn erlaubt – Einsätze, Dienste, Vorlagen und
  Stammdaten anlegen, ändern und löschen, so wie ein Mensch in der App.

## Aufbau

| Teil | Aufgabe |
|---|---|
| `src/index.ts` | Worker: Startseite, OAuth (über `@cloudflare/workers-oauth-provider`), KI verbinden, App-Schnittstelle |
| `src/konto.ts` | Durable Object **Konto** (eins je Konto, eigene SQLite-Datenbank): Datensätze, Abgleich, MCP, KI-Protokoll |
| `src/verzeichnis.ts` | Durable Object **Verzeichnis**: Konten zählen, Kopplungscodes, Bremse gegen Durchprobieren |
| `src/ki.ts` | Die 21 MCP-Werkzeuge (Einsätze suchen/anlegen/ändern/löschen, Papierkorb, Statistik, Stammdaten, Dienste, Vorlagen, Daten-Check) |
| `src/logik.ts`, `src/daten.ts` | Rechenregeln und Datenformat wie in der App (Zeiten, Statistik, Dienste, Daten-Check) |
| `src/seiten.ts` | HTML-Seiten (Startseite, Kopplungscode eingeben) |

Der Worker selbst bleibt schlank (kostenloser Tarif: 10 ms Rechenzeit je Aufruf); die Arbeit machen
die Durable Objects. Startzeit etwa 0,1 s, Paket etwa 330 KB (gzip).

**Datenort:** Mit `DATENORT: "eu"` (Standard in `wrangler.jsonc`) legt Cloudflare die Durable Objects
– also alle Einsatzdaten und das KI-Protokoll – nur in Rechenzentren in der EU an. Im KV-Speicher
(`OAUTH_KV`) liegen nur die Anmeldedaten der KI-Verbindungen (verschlüsselt), keine Einsatzdaten.
`DATENORT` nicht mehr ändern, wenn schon Konten bestehen – sie wären sonst nicht mehr erreichbar.

**Sparsam mit Daten:** Der Server speichert keine Zugriffsprotokolle (`observability` aus; zur
Fehlersuche live mit `npx wrangler tail` zuschauen). IP-Adressen landen nur als Prüfsumme und höchstens
eine Stunde in der Bremse gegen Durchprobieren. Konten, die 365 Tage lang weder ein Gerät noch eine KI
benutzt hat, löscht der Server beim täglichen Aufräumen mit allen Daten.

## Schnittstelle für die App

Alle Aufrufe mit `Authorization: Bearer ea_<konto>_<geheimnis>` (außer `info` und `konten`).

| Aufruf | Zweck |
|---|---|
| `GET /api/v1/info` | Name, Version, ob ein Einrichtungsschlüssel hinterlegt ist |
| `POST /api/v1/konten` `{schluessel, zeitzone}` | Konto anlegen (nur mit Einrichtungsschlüssel) → `{konto, token}` |
| `GET /api/v1/konto` | Konto, Einstellungen, Stand, Anzahl Einsätze usw. |
| `PUT /api/v1/konto/einstellungen` `{ki_sensibel, zeitzone}` | Darf die KI Patientendaten, Adresse und Notiz sehen? |
| `POST /api/v1/abgleich` | Abgleich (siehe unten) |
| `POST /api/v1/ki/kopplungscode` | 8-stelliger Code (10 Minuten, einmal) zum Verbinden einer KI |
| `GET /api/v1/ki/verbindungen`, `DELETE /api/v1/ki/verbindungen/<id>` | Verbundene KI-Assistenten anzeigen und trennen |
| `GET /api/v1/ki/protokoll?nach=<nr>` | Was die KI geändert hat (neueste zuerst) |
| `DELETE /api/v1/konto` | Konto mit allen Daten löschen, alle KI-Verbindungen trennen |

**Abgleich:** Jeder Datensatz hat einen Schlüssel (`einsatz:<id>`, `dienst:<id>`, `vorlage:<id>`,
`liste:<drk|hlr|kliniken|orte|alarmierung|rth>`, `besatzung`, `stichworte`) und auf dem Server eine
fortlaufende Version. Die App schickt `{stand, zeitzone, aenderungen: [{schluessel, daten, geaendert,
geloescht, basis}]}` – `basis` ist die Version, die sie zuletzt vom Server kannte. Kennt sie die
aktuelle Version nicht und ist ihre Änderung älter, wird sie abgelehnt (`neuer_auf_server`) und der
Stand des Servers kommt mit; mit `streng: true` (Listen, Besatzung, Stichwörter) wird nur auf der
aktuellen Version angenommen, die App führt dann selbst zusammen. Die Antwort enthält alles, was neuer als `stand` ist (höchstens 500
Datensätze; `mehr: true` = gleich noch einmal fragen). Gelöschte Einsätze behalten ihre Daten 30 Tage
(Papierkorb), danach bleibt nur ein Grabstein, damit alle Geräte vom Löschen erfahren.

## KI verbinden

1. In der App: *Mehr → Cloud & KI → KI verbinden*. Dort steht die **MCP-Adresse**
   (`https://<server>/mcp`) und ein **Kopplungscode**.
2. **Claude:** Einstellungen → Konnektoren → Benutzerdefinierten Konnektor hinzufügen → MCP-Adresse.
   **ChatGPT:** Einstellungen → Apps & Konnektoren → Entwicklermodus → neuen Konnektor anlegen →
   MCP-Adresse, Anmeldung OAuth.
3. Es öffnet sich die Seite des Servers: Kopplungscode eingeben, wählen ob die KI auch ändern darf,
   „Verbinden“.

Schutz: Ohne Kopplungscode aus der App gibt es keinen Zugang (Code gilt 10 Minuten und einmal; nach
10 Fehlversuchen 15 Minuten Pause). Patientendaten (Geschlecht, Altersgruppe), Adresse und Notiz
bekommt die KI nur, wenn das in der App erlaubt ist. Jede Änderung durch eine KI steht im KI-Protokoll
mit dem Stand vorher und nachher. Verbindungen lassen sich in der App jederzeit trennen; ungenutzte
Verbindungen laufen nach 30 Tagen ab.

## Einrichten (einmalig)

Voraussetzung: ein kostenloses Cloudflare-Konto und Node.js 22.

```sh
cd server
npm ci
npx wrangler login            # oder CLOUDFLARE_API_TOKEN setzen
npx wrangler deploy           # legt beim ersten Mal auch den KV-Speicher an
```

Danach den **Einrichtungsschlüssel** erzeugen und hinterlegen – nur wer ihn kennt, kann auf diesem
Server ein Konto anlegen:

```sh
SCHLUESSEL=$(node -e "console.log(require('crypto').randomBytes(18).toString('base64url'))")
printf %s "$SCHLUESSEL" | npx wrangler secret put EINRICHTUNGSSCHLUESSEL
echo "Verbindungslink: https://einsatz-app-server.<subdomain>.workers.dev/#$SCHLUESSEL"
```

Den Verbindungslink in der App unter *Mehr → Cloud & KI* einfügen. Höchstzahl der Konten:
`HOECHSTENS_KONTEN` in `wrangler.jsonc` (Standard 20).

## Entwickeln

```sh
npm ci
npm run pruefen   # TypeScript
npm test          # Tests (laufen in workerd wie bei Cloudflare)
npm run dev       # lokal starten
```

Ende-zu-Ende-Test mit der App (zwei Handys und eine KI über OAuth und MCP gegen den lokalen Server):
`server/.dev.vars` mit `EINRICHTUNGSSCHLUESSEL=<beliebiger Testschlüssel>` und `DATENORT=` anlegen
(wird nicht eingecheckt; lokal gibt es keine EU-Beschränkung), `npm run dev` starten und im Hauptordner

```sh
EINSATZ_SERVER=http://127.0.0.1:8787 EINSATZ_SCHLUESSEL=<Testschlüssel> \
  ./gradlew :shared:testDebugUnitTest --tests '*ServerE2ETest*'
```

Ohne diese Variablen wird der Test übersprungen. Derselbe Test läuft auch gegen den echten Server
(`EINSATZ_SERVER=https://einsatz-app-server.<subdomain>.workers.dev`, `EINSATZ_SCHLUESSEL=` der
Einrichtungsschlüssel); er legt dabei ein Testkonto an und löscht es am Ende wieder.

Die Tests benutzen nur ausgedachte Daten (Musterstadt, Beispielhausen, Anna Beispiel, …).
