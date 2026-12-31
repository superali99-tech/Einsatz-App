/**
 * Ein Konto = ein Durable Object mit eigener SQLite-Datenbank. Hier liegen alle Datensätze des
 * Kontos (Einsätze, Dienste, Vorlagen, Listen, Besatzung, Stichwörter), der Abgleich mit der App,
 * die MCP-Schnittstelle für KI-Assistenten und das Protokoll der KI-Änderungen.
 *
 * Abgleich: Jede Änderung bekommt eine fortlaufende Versionsnummer. Die App schickt ihre
 * Änderungen mit der Version, die sie zuletzt kannte (basis), und holt alles ab, was neuer ist als
 * ihr Stand. Kennt die App einen Datensatz nicht in der aktuellen Version, gewinnt die neuere
 * Änderung (geaendert). Gelöschte Datensätze bleiben als Grabstein erhalten, damit alle Geräte
 * vom Löschen erfahren; gelöschte Einsätze behalten ihre Daten 30 Tage (Papierkorb).
 */
import { DurableObject } from "cloudflare:workers";
import { WebStandardStreamableHTTPServerTransport } from "@modelcontextprotocol/sdk/server/webStandardStreamableHttp.js";
import {
  type Daten,
  PAPIERKORB_TAGE,
  TAG_MS,
  artVon,
  besatzungAus,
  dienstAus,
  einsatzAus,
  istObjekt,
  leereDaten,
  listeAus,
  normalisieren,
  stichworteAus,
  checklisteAus,
  einzeln,
  nachweisAus,
  zieleAus,
  vorlageAus,
} from "./daten";
import { type KiZugang, type Schreibauftrag, type Speicher, kiServer } from "./ki";
import { gueltigeZeitzone, jetztIn } from "./logik";
import { verzeichnisVon, type Umgebung } from "./umgebung";
import { fehler, gleich, json, jsonKoerper, sha256, tokenLesen } from "./werkzeug";

interface Zeile {
  schluessel: string;
  daten: string | null;
  geaendert: number;
  version: number;
  geloescht: number;
  quelle: string;
}

/** Ein Datensatz, wie ihn die App beim Abgleich bekommt. */
interface Datensatz {
  schluessel: string;
  daten: unknown;
  geaendert: number;
  version: number;
  geloescht: number;
}

/** Höchstens so viele Datensätze je Antwort (danach „mehr“: true). */
export const SEITE = 500;
const MAX_ANTWORT_ZEICHEN = 4_000_000;
const MAX_AENDERUNGEN = 1_000;
const MAX_ANFRAGE_ZEICHEN = 8_000_000;
const MAX_DATENSATZ_ZEICHEN = 200_000;
const PROTOKOLL_EINTRAEGE = 500;
const PROTOKOLL_TAGE = 90;
/** Konten, die so lange weder ein Gerät noch eine KI benutzt hat, löscht der Server selbst. */
export const UNGENUTZT_TAGE = 365;
const STANDARD_ZEITZONE = "Europe/Berlin";

class Ungueltig extends Error {}

function ganzzahl(x: unknown, sonst: number): number {
  return typeof x === "number" && Number.isFinite(x) ? Math.trunc(x) : sonst;
}

export class Konto extends DurableObject<Umgebung> {
  private sql: SqlStorage;
  private meta = new Map<string, string>();
  /** Alle Datensätze im Speicher (wird bei Bedarf geladen und bei jedem Schreiben mitgeführt). */
  private spiegel: Map<string, Zeile> | null = null;
  private datenCache: Daten | null = null;

  constructor(ctx: DurableObjectState, env: Umgebung) {
    super(ctx, env);
    this.sql = ctx.storage.sql;
    this.sql.exec(
      `CREATE TABLE IF NOT EXISTS datensaetze (
        schluessel TEXT PRIMARY KEY,
        daten TEXT,
        geaendert INTEGER NOT NULL,
        version INTEGER NOT NULL,
        geloescht INTEGER NOT NULL DEFAULT 0,
        quelle TEXT NOT NULL DEFAULT ''
      )`,
    );
    this.sql.exec("CREATE INDEX IF NOT EXISTS datensaetze_version ON datensaetze(version)");
    this.sql.exec("CREATE TABLE IF NOT EXISTS meta (schluessel TEXT PRIMARY KEY, wert TEXT NOT NULL)");
    this.sql.exec(
      `CREATE TABLE IF NOT EXISTS protokoll (
        nr INTEGER PRIMARY KEY AUTOINCREMENT,
        zeit INTEGER NOT NULL,
        ki TEXT NOT NULL,
        werkzeug TEXT NOT NULL,
        text TEXT NOT NULL,
        aenderungen TEXT NOT NULL
      )`,
    );
    for (const r of this.sql.exec<{ schluessel: string; wert: string }>("SELECT schluessel, wert FROM meta")) {
      this.meta.set(r.schluessel, r.wert);
    }
  }

  // ------------------------------------------------------------ Meta

  private setzeMeta(name: string, wert: string) {
    this.sql.exec(
      "INSERT INTO meta (schluessel, wert) VALUES (?, ?) ON CONFLICT(schluessel) DO UPDATE SET wert = excluded.wert",
      name,
      wert,
    );
    this.meta.set(name, wert);
  }

  private get eingerichtet(): boolean {
    return this.meta.has("konto");
  }

  private zaehler(): number {
    return Number(this.meta.get("zaehler") ?? "0");
  }

  private zeitzone(): string {
    return this.meta.get("zeitzone") ?? STANDARD_ZEITZONE;
  }

  private sensibel(): boolean {
    return this.meta.get("ki_sensibel") === "1";
  }

  /** Zuletzt von einem Gerät oder einer KI benutzt (auf einen Tag genau, damit nicht jede Anfrage schreibt). */
  private benutzt(jetzt: number) {
    if (jetzt - this.zuletztBenutzt() >= TAG_MS) this.setzeMeta("benutzt", String(jetzt));
  }

  private zuletztBenutzt(): number {
    return Number(this.meta.get("benutzt") ?? this.meta.get("erstellt") ?? "0");
  }

  /** Führt [f] als eine Transaktion aus; bei einem Fehler wird der Spiegel im Speicher verworfen. */
  private transaktion<T>(f: () => T): T {
    try {
      return this.ctx.storage.transactionSync(f);
    } catch (e) {
      this.spiegel = null;
      this.datenCache = null;
      this.meta.clear();
      for (const r of this.sql.exec<{ schluessel: string; wert: string }>("SELECT schluessel, wert FROM meta")) {
        this.meta.set(r.schluessel, r.wert);
      }
      throw e;
    }
  }

  // ------------------------------------------------------------ Aufrufe vom Worker (RPC)

  /** Richtet ein neues Konto ein. false, falls es schon eingerichtet ist. */
  async einrichten(konto: string, tokenHash: string, zeitzone: string): Promise<boolean> {
    if (this.eingerichtet) return false;
    this.transaktion(() => {
      this.setzeMeta("token", tokenHash);
      this.setzeMeta("zeitzone", gueltigeZeitzone(zeitzone) ?? STANDARD_ZEITZONE);
      this.setzeMeta("erstellt", String(Date.now()));
      this.setzeMeta("benutzt", String(Date.now()));
      this.setzeMeta("zaehler", "0");
      this.setzeMeta("ki_sensibel", "0");
      this.setzeMeta("konto", konto);
    });
    await this.ctx.storage.setAlarm(Date.now() + TAG_MS);
    return true;
  }

  async tokenPruefen(geheimnis: string): Promise<boolean> {
    const soll = this.meta.get("token");
    return soll !== undefined && gleich(await sha256(geheimnis), soll);
  }

  /** Löscht das Konto mit allen Daten. */
  async loeschen(): Promise<void> {
    await this.ctx.storage.deleteAlarm();
    await this.ctx.storage.deleteAll();
    this.meta.clear();
    this.spiegel = null;
    this.datenCache = null;
  }

  // ------------------------------------------------------------ HTTP (App und KI)

  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);
    if (url.pathname === "/mcp") return this.mcp(request);

    const t = tokenLesen(request.headers.get("authorization"));
    if (!t || !this.eingerichtet || t.konto !== this.meta.get("konto") || !(await this.tokenPruefen(t.geheimnis))) {
      return fehler(401, "nicht_angemeldet", "Unbekanntes Konto oder ungültiger Zugang.");
    }
    this.benutzt(Date.now());
    try {
      switch (`${request.method} ${url.pathname}`) {
        case "GET /api/v1/konto":
          return json(this.kontoInfo());
        case "PUT /api/v1/konto/einstellungen":
          return json(this.einstellungen(await jsonKoerper(request, 10_000)));
        case "POST /api/v1/abgleich":
          return json(this.abgleich(await jsonKoerper(request, MAX_ANFRAGE_ZEICHEN), Date.now()));
        case "POST /api/v1/ki/kopplungscode": {
          const v = verzeichnisVon(this.env);
          const c = await v.kopplungscodeErstellen(this.meta.get("konto")!);
          return json({ code: c.code, gueltig_bis: c.ablauf });
        }
        case "GET /api/v1/ki/protokoll":
          return json(this.protokoll(Number(url.searchParams.get("nach") ?? "0") || 0));
        default:
          return fehler(404, "unbekannt", "Diese Funktion gibt es nicht.");
      }
    } catch (e) {
      if (e instanceof Ungueltig) return fehler(400, "ungueltig", e.message);
      if (e instanceof SyntaxError) return fehler(400, "ungueltig", "Die Anfrage ist kein gültiges JSON.");
      if (e instanceof Error && e.message === "zu_gross") return fehler(413, "zu_gross", "Die Anfrage ist zu groß.");
      throw e;
    }
  }

  private kontoInfo() {
    const z = this.sql
      .exec<{ art: string; aktiv: number; papierkorb: number }>(
        `SELECT substr(schluessel, 1, instr(schluessel || ':', ':') - 1) AS art,
                SUM(geloescht = 0) AS aktiv,
                SUM(geloescht > 0 AND daten IS NOT NULL) AS papierkorb
         FROM datensaetze GROUP BY art`,
      )
      .toArray();
    const n = (art: string) => Number(z.find((x) => x.art === art)?.aktiv ?? 0);
    return {
      konto: this.meta.get("konto"),
      erstellt: Number(this.meta.get("erstellt") ?? "0"),
      zeitzone: this.zeitzone(),
      ki_sensibel: this.sensibel(),
      stand: this.zaehler(),
      anzahl: {
        einsaetze: n("einsatz"),
        papierkorb: Number(z.find((x) => x.art === "einsatz")?.papierkorb ?? 0),
        dienste: n("dienst"),
        vorlagen: n("vorlage"),
      },
    };
  }

  private einstellungen(body: unknown) {
    if (!istObjekt(body)) throw new Ungueltig("Einstellungen fehlen");
    if (body.ki_sensibel !== undefined) {
      if (typeof body.ki_sensibel !== "boolean") throw new Ungueltig("ki_sensibel muss true oder false sein");
      this.setzeMeta("ki_sensibel", body.ki_sensibel ? "1" : "0");
    }
    if (body.zeitzone !== undefined) {
      const z = gueltigeZeitzone(body.zeitzone);
      if (!z) throw new Ungueltig("Unbekannte Zeitzone");
      this.setzeMeta("zeitzone", z);
    }
    return this.kontoInfo();
  }

  // ------------------------------------------------------------ Datensätze

  private alsZeile(r: Record<string, SqlStorageValue>): Zeile {
    return {
      schluessel: String(r.schluessel),
      daten: r.daten === null ? null : String(r.daten),
      geaendert: Number(r.geaendert),
      version: Number(r.version),
      geloescht: Number(r.geloescht),
      quelle: String(r.quelle),
    };
  }

  private zeile(schluessel: string): Zeile | null {
    if (this.spiegel) return this.spiegel.get(schluessel) ?? null;
    const r = this.sql.exec("SELECT * FROM datensaetze WHERE schluessel = ?", schluessel).toArray()[0];
    return r ? this.alsZeile(r) : null;
  }

  private alleZeilen(): Map<string, Zeile> {
    if (!this.spiegel) {
      const m = new Map<string, Zeile>();
      for (const r of this.sql.exec("SELECT * FROM datensaetze")) m.set(String(r.schluessel), this.alsZeile(r));
      this.spiegel = m;
    }
    return this.spiegel;
  }

  /** Schreibt einen Datensatz mit neuer Version (nur innerhalb von transactionSync aufrufen). */
  private schreibeZeile(z: Omit<Zeile, "version">): number {
    const version = this.zaehler() + 1;
    this.setzeMeta("zaehler", String(version));
    this.sql.exec(
      `INSERT INTO datensaetze (schluessel, daten, geaendert, version, geloescht, quelle) VALUES (?, ?, ?, ?, ?, ?)
       ON CONFLICT(schluessel) DO UPDATE SET daten = excluded.daten, geaendert = excluded.geaendert,
         version = excluded.version, geloescht = excluded.geloescht, quelle = excluded.quelle`,
      z.schluessel,
      z.daten,
      z.geaendert,
      version,
      z.geloescht,
      z.quelle,
    );
    this.spiegel?.set(z.schluessel, { ...z, version });
    this.datenCache = null;
    return version;
  }

  /** Der ganze Datenbestand wie in der App (für die KI-Werkzeuge). */
  private daten(): Daten {
    if (this.datenCache) return this.datenCache;
    const d = leereDaten();
    const jetzt = Date.now();
    for (const z of this.alleZeilen().values()) {
      if (z.daten === null) continue;
      const a = artVon(z.schluessel);
      if (!a) continue;
      const o = JSON.parse(z.daten) as Record<string, unknown>;
      if (z.geloescht > 0) {
        if (a.art === "einsatz") d.papierkorb.push({ einsatz: einsatzAus(o, jetzt), geloescht: z.geloescht });
        continue;
      }
      switch (a.art) {
        case "einsatz":
          d.einsaetze.push(einsatzAus(o, jetzt));
          break;
        case "dienst":
          d.dienste.push(dienstAus(o, jetzt));
          break;
        case "vorlage": {
          const v = vorlageAus(o, jetzt);
          if (v) d.vorlagen.push(v);
          break;
        }
        case "checkliste": {
          const c = checklisteAus(o, jetzt);
          if (c) d.checklisten.push(c);
          break;
        }
        case "nachweis": {
          const n = nachweisAus(o, jetzt);
          if (n) d.nachweise.push(n);
          break;
        }
        case "liste":
          d.listen[a.teil as keyof Daten["listen"]] = listeAus(o);
          break;
        case "besatzung":
          d.besatzung = besatzungAus(o);
          break;
        case "stichworte":
          d.stichworte = stichworteAus(o);
          break;
        case "ziele":
          d.ziele = zieleAus(o);
          break;
      }
    }
    d.dienste.sort((x, y) => (x.beginn < y.beginn ? -1 : x.beginn > y.beginn ? 1 : 0));
    this.datenCache = d;
    return d;
  }

  // ------------------------------------------------------------ Abgleich mit der App

  /**
   * Anfrage: {stand, zeitzone?, aenderungen: [{schluessel, daten, geaendert, geloescht, basis, streng?}]}
   * Antwort: {stand, vollstaendig, mehr, datensaetze, angenommen, abgelehnt}
   *
   * streng: Nur annehmen, wenn basis die aktuelle Version ist – egal wie neu die Änderung ist. Damit
   * führt die App Listen selbst zusammen, statt dass die neuere Änderung die ältere ersetzt.
   */
  abgleich(body: unknown, jetzt: number) {
    if (!istObjekt(body)) throw new Ungueltig("Anfrage fehlt");
    const stand = Math.max(0, ganzzahl(body.stand, 0));
    const aenderungen = body.aenderungen ?? [];
    if (!Array.isArray(aenderungen)) throw new Ungueltig("aenderungen muss eine Liste sein");
    if (aenderungen.length > MAX_AENDERUNGEN) throw new Ungueltig(`Höchstens ${MAX_AENDERUNGEN} Änderungen je Anfrage`);
    const zone = gueltigeZeitzone(body.zeitzone);
    if (zone && zone !== this.zeitzone()) this.setzeMeta("zeitzone", zone);

    const angenommen: { schluessel: string; version: number }[] = [];
    const abgelehnt: { schluessel: string; grund: string }[] = [];
    const mitschicken = new Set<string>();

    this.transaktion(() => {
      for (const roh of aenderungen) {
        const schluessel = istObjekt(roh) && typeof roh.schluessel === "string" ? roh.schluessel : "";
        const art = artVon(schluessel);
        if (!istObjekt(roh) || !art) {
          abgelehnt.push({ schluessel: schluessel.slice(0, 120), grund: "unbekannter_schluessel" });
          continue;
        }
        const geloescht = Math.max(0, ganzzahl(roh.geloescht, 0));
        const basis = Math.max(0, ganzzahl(roh.basis, 0));
        const streng = roh.streng === true;
        // Uhren gehen manchmal vor: Zeitpunkte aus der Zukunft zählen als „jetzt“.
        const geaendert = Math.min(Math.max(0, ganzzahl(roh.geaendert, jetzt)), jetzt);
        let datenText: string | null;
        try {
          if (geloescht > 0) {
            if (!einzeln(art.art)) throw new Error("Kann nicht gelöscht werden");
            // Nur Einsätze kommen mit ihren Daten in den Papierkorb.
            datenText = art.art === "einsatz" && roh.daten != null ? JSON.stringify(normalisieren(schluessel, roh.daten, jetzt)) : null;
          } else {
            datenText = JSON.stringify(normalisieren(schluessel, roh.daten, jetzt));
          }
        } catch (e) {
          abgelehnt.push({ schluessel, grund: `ungueltig: ${e instanceof Error ? e.message : "Daten"}` });
          continue;
        }
        if (datenText !== null && datenText.length > MAX_DATENSATZ_ZEICHEN) {
          abgelehnt.push({ schluessel, grund: "zu_gross" });
          continue;
        }
        const alt = this.zeile(schluessel);
        if (alt && alt.daten === datenText && alt.geloescht === geloescht) {
          angenommen.push({ schluessel, version: alt.version });
          continue;
        }
        if (alt && alt.version !== basis && (streng || geaendert <= alt.geaendert)) {
          abgelehnt.push({ schluessel, grund: "neuer_auf_server" });
          mitschicken.add(schluessel);
          continue;
        }
        const version = this.schreibeZeile({ schluessel, daten: datenText, geaendert, geloescht, quelle: "app" });
        angenommen.push({ schluessel, version });
      }
    });

    const zaehler = this.zaehler();
    // Neues Gerät (Stand 0) oder ein Stand, den der Server nicht kennt: alles schicken.
    const vollstaendig = stand === 0 || stand > zaehler;
    const von = vollstaendig ? 0 : stand;
    const eigene = new Map(angenommen.map((a) => [a.schluessel, a.version]));
    const datensaetze: Datensatz[] = [];
    let zeichen = 0;
    let mehr = false;
    let neuerStand = zaehler;
    const zeilen = this.sql
      .exec("SELECT * FROM datensaetze WHERE version > ? ORDER BY version LIMIT ?", von, SEITE + 1)
      .toArray()
      .map((r) => this.alsZeile(r));
    for (let i = 0; i < zeilen.length; i++) {
      const z = zeilen[i]!;
      if (i >= SEITE || zeichen > MAX_ANTWORT_ZEICHEN) {
        mehr = true;
        neuerStand = zeilen[i - 1]!.version;
        break;
      }
      mitschicken.delete(z.schluessel);
      if (eigene.get(z.schluessel) === z.version) continue; // eigene Änderung, kennt die App schon
      datensaetze.push(this.alsDatensatz(z));
      zeichen += (z.daten?.length ?? 0) + 120;
    }
    // Abgelehnte Änderungen: den aktuellen Stand des Servers mitschicken.
    for (const s of mitschicken) {
      const z = this.zeile(s);
      if (z) datensaetze.push(this.alsDatensatz(z));
    }
    return { stand: neuerStand, vollstaendig, mehr, datensaetze, angenommen, abgelehnt, server_zeit: jetzt };
  }

  private alsDatensatz(z: Zeile): Datensatz {
    return {
      schluessel: z.schluessel,
      daten: z.daten === null ? null : JSON.parse(z.daten),
      geaendert: z.geaendert,
      version: z.version,
      geloescht: z.geloescht,
    };
  }

  // ------------------------------------------------------------ KI (MCP)

  private async mcp(request: Request): Promise<Response> {
    if (request.method !== "POST") {
      return new Response("Nur POST (zustandslos, ohne Ereignisstrom).", { status: 405, headers: { allow: "POST" } });
    }
    if (!this.eingerichtet) return fehler(404, "kein_konto", "Dieses Konto gibt es nicht mehr.");
    this.benutzt(Date.now());
    let zugang: KiZugang;
    try {
      const k = JSON.parse(request.headers.get("x-einsatz-ki") ?? "") as Record<string, unknown>;
      zugang = { schreiben: k.schreiben === true, client: String(k.client ?? "KI-Assistent").slice(0, 80) };
    } catch {
      return fehler(400, "ungueltig", "KI-Zugang fehlt.");
    }
    const adresse = request.headers.get("x-einsatz-adresse") ?? "";
    const server = kiServer(this.speicher(zugang, adresse), zugang);
    const transport = new WebStandardStreamableHTTPServerTransport({
      sessionIdGenerator: undefined,
      enableJsonResponse: true,
      maxRequestBodySize: 1_000_000,
    });
    await server.connect(transport);
    try {
      return await transport.handleRequest(request);
    } finally {
      await server.close();
    }
  }

  private speicher(zugang: KiZugang, adresse: string): Speicher {
    return {
      daten: () => this.daten(),
      sensibel: () => this.sensibel(),
      jetzt: () => jetztIn(this.zeitzone()),
      jetztMs: () => Date.now(),
      zeitzone: () => this.zeitzone(),
      adresse: () => adresse,
      schreiben: (auftraege, werkzeug, text) => this.kiSchreiben(auftraege, werkzeug, text, zugang.client),
    };
  }

  /** Speichert die Änderungen einer KI auf einmal und vermerkt sie im Protokoll. */
  private kiSchreiben(auftraege: Schreibauftrag[], werkzeug: string, text: string, client: string) {
    const jetzt = Date.now();
    this.alleZeilen();
    this.transaktion(() => {
      const aenderungen: unknown[] = [];
      for (const a of auftraege) {
        const alt = this.zeile(a.schluessel);
        const datenText = a.daten === null ? null : JSON.stringify(normalisieren(a.schluessel, a.daten, jetzt));
        if (alt && alt.daten === datenText && alt.geloescht === a.geloescht) continue;
        const version = this.schreibeZeile({ schluessel: a.schluessel, daten: datenText, geaendert: jetzt, geloescht: a.geloescht, quelle: "ki" });
        aenderungen.push({
          schluessel: a.schluessel,
          version,
          vorher: alt ? { daten: alt.daten === null ? null : JSON.parse(alt.daten), geloescht: alt.geloescht } : null,
          nachher: { daten: a.daten, geloescht: a.geloescht },
        });
      }
      if (aenderungen.length === 0) return;
      this.sql.exec(
        "INSERT INTO protokoll (zeit, ki, werkzeug, text, aenderungen) VALUES (?, ?, ?, ?, ?)",
        jetzt,
        client,
        werkzeug,
        text,
        JSON.stringify(aenderungen),
      );
    });
  }

  private protokoll(nach: number) {
    const eintraege = this.sql
      .exec<{ nr: number; zeit: number; ki: string; werkzeug: string; text: string }>(
        "SELECT nr, zeit, ki, werkzeug, text FROM protokoll WHERE nr > ? ORDER BY nr DESC LIMIT 200",
        nach,
      )
      .toArray()
      .map((r) => ({ nr: Number(r.nr), zeit: Number(r.zeit), ki: r.ki, werkzeug: r.werkzeug, text: r.text }));
    return { eintraege };
  }

  // ------------------------------------------------------------ Aufräumen (täglich)

  async alarm(): Promise<void> {
    if (!this.eingerichtet) return;
    const jetzt = Date.now();
    if (jetzt - this.zuletztBenutzt() > UNGENUTZT_TAGE * TAG_MS) {
      // Ein Jahr lang nicht benutzt: Konto mit allen Daten löschen (die KI-Zugänge sind längst abgelaufen).
      await verzeichnisVon(this.env).kontoAbmelden(this.meta.get("konto")!);
      await this.loeschen();
      return;
    }
    // Papierkorb: Nach 30 Tagen verschwinden die Daten; der Grabstein bleibt für andere Geräte.
    this.sql.exec(
      "UPDATE datensaetze SET daten = NULL WHERE geloescht > 0 AND geloescht < ? AND daten IS NOT NULL",
      jetzt - PAPIERKORB_TAGE * TAG_MS,
    );
    this.sql.exec("DELETE FROM protokoll WHERE zeit < ?", jetzt - PROTOKOLL_TAGE * TAG_MS);
    this.sql.exec("DELETE FROM protokoll WHERE nr <= (SELECT MAX(nr) FROM protokoll) - ?", PROTOKOLL_EINTRAEGE);
    this.spiegel = null;
    this.datenCache = null;
    await this.ctx.storage.setAlarm(jetzt + TAG_MS);
  }
}
