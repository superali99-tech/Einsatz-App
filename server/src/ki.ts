/**
 * MCP-Werkzeuge für ChatGPT, Claude & Co.: Alles, was man in der App mit den Daten macht –
 * Einsätze suchen, lesen, anlegen, ändern, löschen; Papierkorb; Statistik; Stammdaten; Dienste;
 * Vorlagen; Daten-Check. Die Werkzeuge rechnen mit denselben Regeln wie die App (logik.ts).
 */
import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { z } from "zod";
import {
  AUSWAHL,
  type Daten,
  type Dienst,
  type Einsatz,
  type ListenSchluessel,
  LISTEN,
  LISTEN_TITEL,
  PAPIERKORB_TAGE,
  type Person,
  type Stichwort,
  TAG_MS,
  VORLAGEN_FELDER,
  type Vorlage,
  dienstJson,
  einsatzJson,
  gleichWie,
  leererEinsatz,
  listeErsetzen,
  mitPersonen,
  neueId,
  personen,
  vorlageJson,
  vorlagenWerte,
} from "./daten";
import {
  type EinsatzFilter,
  STAMMFELD_TITEL,
  type Sortierung,
  type Tag,
  type Zeitpunkt,
  alsDeutsch,
  alsIso,
  anfahrtMin,
  auswerten,
  ausrueckenMin,
  bestwerte,
  datenPruefen,
  datumAusText,
  datumWert,
  dienstAuswertung,
  dienstDauerMin,
  dauerText,
  einsatzSchluessel,
  fehlendeAngaben,
  gesamtMin,
  kwVon,
  laufenderDienst,
  minutenIndex,
  minutenZwischen,
  naechsteEinsatznummer,
  nachZeit,
  passt,
  plusTage,
  sortieren,
  vorbelegung,
  vorjahresvergleich,
  vorlageAnwenden,
  WOCHENTAGE,
  wochentagNummer,
  zeitAus,
  zeitpunktAus,
  zeitpunktIso,
  zeitText,
  zeitvergleich,
} from "./logik";

export const SERVER_NAME = "Einsatz-App";
export const SERVER_VERSION = "1.0.0";

/** Was die KI mit diesem Zugang darf (aus dem OAuth-Token). */
export interface KiZugang {
  schreiben: boolean;
  /** Name der KI für das Änderungsprotokoll, z. B. „Claude“. */
  client: string;
}

/** Eine Änderung, die ein Werkzeug speichern will. */
export interface Schreibauftrag {
  schluessel: string;
  /** Neue Daten im App-Format; null bei endgültig gelöschten Datensätzen. */
  daten: Record<string, unknown> | null;
  /** 0 = aktiv; sonst Zeitpunkt des Löschens (Papierkorb). */
  geloescht: number;
}

/** Zugriff der Werkzeuge auf das Konto (im Durable Object). */
export interface Speicher {
  daten(): Daten;
  /** Darf die KI Patientendaten, Adresse und Notiz sehen und ändern? */
  sensibel(): boolean;
  /** Jetzt in Ortszeit des Kontos (auf die Minute). */
  jetzt(): Zeitpunkt;
  jetztMs(): number;
  zeitzone(): string;
  /** Adresse des Servers (für Links in Suchergebnissen). */
  adresse(): string;
  /** Speichert alle Änderungen auf einmal und schreibt sie ins Änderungsprotokoll. */
  schreiben(auftraege: Schreibauftrag[], werkzeug: string, text: string): void;
}

// ------------------------------------------------------------------ Antworten

type Ergebnis = { content: { type: "text"; text: string }[]; isError?: boolean };

const antwort = (daten: unknown): Ergebnis => ({ content: [{ type: "text", text: JSON.stringify(daten) }] });
const fehler = (text: string): Ergebnis => ({ content: [{ type: "text", text }], isError: true });

class Abbruch extends Error {}
/** Bricht das Werkzeug mit einer verständlichen Meldung ab. */
function abbruch(text: string): never {
  throw new Abbruch(text);
}

const SENSIBEL_GESPERRT =
  "Patientendaten (Geschlecht, Altersgruppe), Adresse und Notiz sind für KI-Assistenten gesperrt. " +
  "Freigeben kann man das in der Einsatz-App unter Mehr → Cloud & KI.";

// ------------------------------------------------------------------ Darstellung für die KI

function ohneLeere<T extends Record<string, unknown>>(o: T): Partial<T> {
  return Object.fromEntries(
    Object.entries(o).filter(([, w]) => w !== "" && w !== null && w !== undefined && !(Array.isArray(w) && w.length === 0)),
  ) as Partial<T>;
}

function besatzungVon(e: Einsatz): string[] {
  return personen(e).filter((p) => p.trim() !== "");
}

/** Ein Einsatz mit allen Angaben und berechneten Werten (sensible Felder nur mit Freigabe). */
function einsatzVoll(e: Einsatz, sensibel: boolean) {
  const d = datumWert(e);
  return {
    id: e.id,
    nummer: e.nummer,
    datum: e.datum,
    wochentag: d ? WOCHENTAGE[wochentagNummer(d) - 1] : null,
    kw: d ? kwVon(d) : null,
    alarmzeit: e.alarmzeit,
    status3: e.status3,
    status4: e.status4,
    ende: e.ende,
    ausruecken_min: ausrueckenMin(e),
    anfahrt_min: anfahrtMin(e),
    dauer_min: gesamtMin(e),
    alarmierung: e.alarmierung,
    einsatzart: e.einsatzart,
    sonderrechte: e.sonderrechte,
    ...(sensibel ? { geschlecht: e.geschlecht, altersgruppe: e.altersgruppe } : {}),
    eigenesFahrzeug: e.eigenesFahrzeug,
    uebergabeFahrzeug: e.uebergabeFahrzeug,
    weiteresFahrzeug: e.weiteresFahrzeug,
    ort: e.ort,
    ...(sensibel ? { adresse: e.adresse } : {}),
    kilometer: e.kilometer,
    besatzung: besatzungVon(e),
    transport: e.transport,
    krankenhaus: e.krankenhaus,
    rth: e.rth,
    stichwort: e.stichwort,
    ...(sensibel ? { notiz: e.notiz } : {}),
    fehlende_angaben: fehlendeAngaben(e),
    geaendert: new Date(e.geaendert).toISOString(),
  };
}

/** Kurzform für Listen. */
function einsatzKurz(e: Einsatz) {
  return ohneLeere({
    id: e.id,
    nummer: e.nummer,
    datum: e.datum,
    alarmzeit: e.alarmzeit,
    stichwort: e.stichwort,
    einsatzart: e.einsatzart,
    ort: e.ort,
    fahrzeug: e.eigenesFahrzeug,
    dauer_min: gesamtMin(e),
    besatzung: besatzungVon(e),
    transport: e.transport,
    krankenhaus: e.krankenhaus,
    rth: e.rth,
    unvollstaendig: fehlendeAngaben(e).length > 0 ? true : undefined,
  });
}

/** „2026-12-10T18:00“ → „10.12.2026 18:00“ (für Protokoll und Meldungen auf Deutsch). */
function zeitpunktText(iso: string): string {
  const m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}:\d{2})$/.exec(iso);
  return m ? `${m[3]}.${m[2]}.${m[1]} ${m[4]}` : iso.replace("T", " ");
}

function einsatzBezeichnung(e: Einsatz): string {
  const d = datumWert(e);
  return `Einsatz ${e.nummer.trim() || "ohne Nummer"}${d ? ` vom ${alsDeutsch(d)}` : ""}`;
}

function dienstFuerKi(d: Dienst, jetzt: Zeitpunkt) {
  return {
    id: d.id,
    beginn: d.beginn,
    ende: d.ende,
    laeuft: d.ende.trim() === "",
    dauer: dauerText(dienstDauerMin(d, jetzt)),
    fahrzeug: d.fahrzeug,
    besatzung: d.besatzung,
    notiz: d.notiz,
  };
}

function vorlageFuerKi(v: Vorlage) {
  const w = v.werte;
  return {
    id: v.id,
    name: v.name,
    werte: ohneLeere({
      alarmierung: w.alarmierung,
      einsatzart: w.einsatzart,
      sonderrechte: w.sonderrechte,
      eigenesFahrzeug: w.eigenesFahrzeug,
      uebergabeFahrzeug: w.uebergabeFahrzeug,
      weiteresFahrzeug: w.weiteresFahrzeug,
      ort: w.ort,
      besatzung: besatzungVon(w),
      transport: w.transport,
      krankenhaus: w.krankenhaus,
      rth: w.rth,
      stichwort: w.stichwort,
    }),
  };
}

// ------------------------------------------------------------------ Eingaben prüfen

const NICHT_IN_LISTE = (wert: string, liste: string) =>
  `„${wert}“ steht nicht in der Liste „${liste}“ – falls richtig, mit stammdaten_aendern aufnehmen.`;

function heuteVon(s: Speicher): Tag {
  return s.jetzt().tag;
}

/** Datum aus „2026-12-05“, „05.12.2026“, „heute“, „gestern“ → ISO; "" bleibt "". */
function datumEingabe(text: string, heute: Tag): string {
  const t = text.trim().toLowerCase();
  if (t === "") return "";
  if (t === "heute") return alsIso(heute);
  if (t === "gestern") return alsIso(plusTage(heute, -1));
  if (t === "vorgestern") return alsIso(plusTage(heute, -2));
  const d = datumAusText(text);
  if (!d) abbruch(`Ungültiges Datum „${text}“ – bitte als JJJJ-MM-TT (z. B. 2026-12-05) angeben.`);
  return alsIso(d);
}

/** Uhrzeit aus „14:05“, „14.05“, „jetzt“ → "HH:MM"; "" bleibt "". */
function zeitEingabe(text: string, feld: string, jetzt: Zeitpunkt): string {
  const t = text.trim().toLowerCase();
  if (t === "") return "";
  if (t === "jetzt") return zeitText(jetzt.zeit);
  const z = zeitAus(t);
  if (!z) abbruch(`Ungültige Uhrzeit „${text}“ bei ${feld} – bitte als HH:MM angeben.`);
  return zeitText(z);
}

/** Wert aus einer festen Auswahl (ohne Groß/klein). */
function auswahlEingabe(text: string, erlaubt: readonly string[], feld: string): string {
  const t = text.trim();
  if (t === "") return "";
  const treffer = erlaubt.find((w) => gleichWie(w, t));
  if (!treffer) abbruch(`„${text}“ ist bei ${feld} nicht erlaubt. Möglich: ${erlaubt.join(", ")}.`);
  return treffer;
}

/** Wert aus einer Stammdatenliste: bekannte Schreibweise übernehmen, unbekannte melden. */
function listenEingabe(text: string, bekannt: string[], listenName: string, hinweise: string[]): string {
  const t = text.trim();
  if (t === "") return "";
  const treffer = bekannt.find((w) => gleichWie(w, t));
  if (treffer !== undefined) return treffer;
  hinweise.push(NICHT_IN_LISTE(t, listenName));
  return t;
}

const einsatzFelder = {
  nummer: z.string().optional().describe("Einsatznummer"),
  datum: z.string().optional().describe("Datum JJJJ-MM-TT (auch TT.MM.JJJJ, „heute“, „gestern“)"),
  alarmzeit: z.string().optional().describe("Alarmzeit HH:MM (oder „jetzt“)"),
  status3: z.string().optional().describe("Status 3 = Ausrücken/Anfahrt beginnt, HH:MM"),
  status4: z.string().optional().describe("Status 4 = Ankunft am Einsatzort, HH:MM"),
  ende: z.string().optional().describe("Einsatzende HH:MM"),
  alarmierung: z.string().optional().describe("Alarmierungsart (Stammdatenliste „alarmierung“)"),
  einsatzart: z.string().optional().describe(`Einsatzart: ${AUSWAHL.einsatzart.join(", ")}`),
  sonderrechte: z.string().optional().describe("Sonderrechte: Ja oder Nein"),
  geschlecht: z.string().optional().describe(`Patient: ${AUSWAHL.geschlecht.join(", ")} (nur mit Freigabe)`),
  altersgruppe: z.string().optional().describe(`Patient: ${AUSWAHL.altersgruppe.join(", ")} (nur mit Freigabe)`),
  eigenesFahrzeug: z.string().optional().describe("Eigenes Fahrzeug (Liste „drk“)"),
  uebergabeFahrzeug: z.string().optional().describe("Übergabe an hauptamtliches Fahrzeug, z. B. RTW (Liste „hlr“)"),
  weiteresFahrzeug: z.string().optional().describe("Weiteres hauptamtliches Fahrzeug, z. B. NEF (Liste „hlr“)"),
  ort: z.string().optional().describe("Ort/Dorf (Liste „orte“)"),
  adresse: z.string().optional().describe("Adresse (nur mit Freigabe)"),
  kilometer: z.number().min(0).max(10_000).nullable().optional().describe("Gefahrene Kilometer; null löscht"),
  besatzung: z.array(z.string()).max(4).optional().describe("Bis zu 4 Namen aus der Besatzung; [] löscht"),
  transport: z.string().optional().describe(`Transport ins Krankenhaus: ${AUSWAHL.transport.join(", ")}`),
  krankenhaus: z.string().optional().describe("Zielkrankenhaus (Liste „kliniken“)"),
  rth: z.string().optional().describe("Rettungs-/Intensivtransporthubschrauber (Liste „rth“)"),
  stichwort: z.string().optional().describe("Einsatzstichwort (Stichwortkatalog)"),
  notiz: z.string().max(20_000).optional().describe("Freie Notiz (nur mit Freigabe)"),
};
type EinsatzEingabe = { [K in keyof typeof einsatzFelder]?: z.infer<(typeof einsatzFelder)[K]> };

const SENSIBLE_FELDER = ["geschlecht", "altersgruppe", "adresse", "notiz"] as const;

/** Trägt die Eingaben in den Einsatz ein. Leerer Text löscht ein Feld. */
function eintragen(e: Einsatz, ein: EinsatzEingabe, d: Daten, s: Speicher, hinweise: string[]): Einsatz {
  if (!s.sensibel() && SENSIBLE_FELDER.some((f) => ein[f] !== undefined)) abbruch(SENSIBEL_GESPERRT);
  const jetzt = s.jetzt();
  const x = { ...e };
  if (ein.nummer !== undefined) x.nummer = ein.nummer.trim();
  if (ein.datum !== undefined) x.datum = datumEingabe(ein.datum, jetzt.tag);
  if (ein.alarmzeit !== undefined) x.alarmzeit = zeitEingabe(ein.alarmzeit, "Alarmzeit", jetzt);
  if (ein.status3 !== undefined) x.status3 = zeitEingabe(ein.status3, "Status 3", jetzt);
  if (ein.status4 !== undefined) x.status4 = zeitEingabe(ein.status4, "Status 4", jetzt);
  if (ein.ende !== undefined) x.ende = zeitEingabe(ein.ende, "Einsatzende", jetzt);
  if (ein.einsatzart !== undefined) x.einsatzart = auswahlEingabe(ein.einsatzart, AUSWAHL.einsatzart, "Einsatzart");
  if (ein.sonderrechte !== undefined) x.sonderrechte = auswahlEingabe(ein.sonderrechte, AUSWAHL.sonderrechte, "Sonderrechte");
  if (ein.transport !== undefined) x.transport = auswahlEingabe(ein.transport, AUSWAHL.transport, "Transport");
  if (ein.geschlecht !== undefined) x.geschlecht = auswahlEingabe(ein.geschlecht, AUSWAHL.geschlecht, "Geschlecht");
  if (ein.altersgruppe !== undefined) x.altersgruppe = auswahlEingabe(ein.altersgruppe, AUSWAHL.altersgruppe, "Altersgruppe");
  const l = d.listen;
  if (ein.alarmierung !== undefined) x.alarmierung = listenEingabe(ein.alarmierung, l.alarmierung, LISTEN_TITEL.alarmierung, hinweise);
  if (ein.eigenesFahrzeug !== undefined) x.eigenesFahrzeug = listenEingabe(ein.eigenesFahrzeug, l.drk, LISTEN_TITEL.drk, hinweise);
  if (ein.uebergabeFahrzeug !== undefined)
    x.uebergabeFahrzeug = listenEingabe(ein.uebergabeFahrzeug, l.hlr, LISTEN_TITEL.hlr, hinweise);
  if (ein.weiteresFahrzeug !== undefined) x.weiteresFahrzeug = listenEingabe(ein.weiteresFahrzeug, l.hlr, LISTEN_TITEL.hlr, hinweise);
  if (ein.ort !== undefined) x.ort = listenEingabe(ein.ort, l.orte, LISTEN_TITEL.orte, hinweise);
  if (ein.krankenhaus !== undefined) x.krankenhaus = listenEingabe(ein.krankenhaus, l.kliniken, LISTEN_TITEL.kliniken, hinweise);
  if (ein.rth !== undefined) x.rth = listenEingabe(ein.rth, l.rth, LISTEN_TITEL.rth, hinweise);
  if (ein.stichwort !== undefined)
    x.stichwort = listenEingabe(
      ein.stichwort,
      d.stichworte.map((w) => w.stichwort),
      "Stichwortkatalog",
      hinweise,
    );
  if (ein.adresse !== undefined) x.adresse = ein.adresse.trim();
  if (ein.notiz !== undefined) x.notiz = ein.notiz.trim();
  if (ein.kilometer !== undefined) x.kilometer = ein.kilometer === null ? null : Math.round(ein.kilometer * 10) / 10;
  if (ein.besatzung !== undefined) {
    const namen: string[] = [];
    for (const n of ein.besatzung.map((p) => p.trim()).filter((p) => p !== "")) {
      const treffer = d.besatzung.find((p) => gleichWie(p.name, n));
      if (!treffer) hinweise.push(`„${n}“ steht nicht in der Besatzung – falls richtig, mit stammdaten_aendern aufnehmen.`);
      const name = treffer?.name ?? n;
      if (!namen.some((m) => gleichWie(m, name))) namen.push(name);
    }
    Object.assign(x, mitPersonen(x, namen));
  }
  return x;
}

/** Hinweise zu Zeiten, die nicht zusammenpassen (wie im Daten-Check). */
function zeitHinweise(e: Einsatz, hinweise: string[]) {
  const pruefe = (von: string, bis: string, vorText: string, langText: string, lang: number) => {
    const m = minutenZwischen(von, bis);
    if (m === null) return;
    if (m > 12 * 60) hinweise.push(vorText);
    else if (m > lang) hinweise.push(`${langText} (${dauerText(m)})`);
  };
  pruefe(e.alarmzeit, e.status3, "Status 3 vor der Alarmzeit?", "Status 3 sehr spät nach dem Alarm", 120);
  pruefe(e.status3, e.status4, "Status 4 vor Status 3?", "Sehr lange Anfahrt", 180);
  if (e.status4.trim() !== "") pruefe(e.status4, e.ende, "Einsatzende vor Status 4?", "Sehr lange vor Ort", 8 * 60);
  else pruefe(e.alarmzeit, e.ende, "Einsatzende vor der Alarmzeit?", "Sehr langer Einsatz", 10 * 60);
}

/** Einsätze mit derselben Nummer am selben Tag oder demselben Tag mit derselben Alarmzeit. */
function doppelteVon(e: Einsatz, d: Daten): Einsatz[] {
  const eigene = new Set(einsatzSchluessel(e));
  if (eigene.size === 0) return [];
  return d.einsaetze.filter((x) => x.id !== e.id && einsatzSchluessel(x).some((k) => eigene.has(k)));
}

/** Sucht einen Einsatz über die ID oder (falls eindeutig) über die Einsatznummer. */
function einsatzFinden(d: Daten, kennung: string): Einsatz {
  const k = kennung.trim();
  const perId = d.einsaetze.find((e) => e.id === k);
  if (perId) return perId;
  const perNummer = d.einsaetze.filter((e) => e.nummer.trim() === k);
  if (perNummer.length === 1) return perNummer[0]!;
  if (perNummer.length > 1)
    abbruch(
      `Die Nummer „${k}“ gibt es mehrfach (${perNummer.map((e) => `${e.datum} id=${e.id}`).join("; ")}) – bitte die ID angeben.`,
    );
  if (d.papierkorb.some((g) => g.einsatz.id === k || g.einsatz.nummer.trim() === k))
    abbruch(`Der Einsatz „${k}“ liegt im Papierkorb – erst mit papierkorb_wiederherstellen zurückholen.`);
  return abbruch(`Kein Einsatz mit der ID oder Nummer „${k}“ gefunden.`);
}

function einsatzAuftrag(e: Einsatz): Schreibauftrag {
  return { schluessel: `einsatz:${e.id}`, daten: einsatzJson(e), geloescht: 0 };
}

function listeAuftrag(typ: ListenSchluessel, werte: string[]): Schreibauftrag {
  return { schluessel: `liste:${typ}`, daten: { werte }, geloescht: 0 };
}

function besatzungAuftrag(p: Person[]): Schreibauftrag {
  return { schluessel: "besatzung", daten: { personen: p.map((x) => ({ ...x })) }, geloescht: 0 };
}

function stichworteAuftrag(s: Stichwort[]): Schreibauftrag {
  return { schluessel: "stichworte", daten: { stichworte: s.map((x) => ({ ...x })) }, geloescht: 0 };
}

function dienstAuftrag(d: Dienst): Schreibauftrag {
  return { schluessel: `dienst:${d.id}`, daten: dienstJson(d), geloescht: 0 };
}

function vorlageAuftrag(v: Vorlage): Schreibauftrag {
  return { schluessel: `vorlage:${v.id}`, daten: vorlageJson(v), geloescht: 0 };
}

/** Zeitpunkt aus „jetzt“, „2026-12-05T18:00“, „2026-12-05 18:00“ oder „05.12.2026 18:00“. */
function zeitpunktEingabe(text: string, feld: string, jetzt: Zeitpunkt): Zeitpunkt {
  const t = text.trim();
  if (t.toLowerCase() === "jetzt") return jetzt;
  const iso = zeitpunktAus(t);
  if (iso) return iso;
  const m = /^(\S+)[ ,T]+(\d{1,2}[:.]\d{2})$/.exec(t);
  const tag = m ? datumAusText(m[1]!) : null;
  const zeit = m ? zeitAus(m[2]!) : null;
  if (!tag || !zeit) abbruch(`Ungültiger Zeitpunkt „${text}“ bei ${feld} – bitte als JJJJ-MM-TTTHH:MM oder „jetzt“ angeben.`);
  return { tag, zeit };
}

// ------------------------------------------------------------------ Der MCP-Server

export function anleitung(s: Speicher): string {
  const j = s.jetzt();
  return [
    "Einsatz-App: persönliche Einsatzstatistik eines ehrenamtlichen First Responders (Helfer vor Ort).",
    `Heute ist ${WOCHENTAGE[wochentagNummer(j.tag) - 1]}, ${alsDeutsch(j.tag)}, ${zeitText(j.zeit)} Uhr (${s.zeitzone()}).`,
    "Zeiten: Alarmzeit; Status 3 = Ausrücken (Fahrt beginnt); Status 4 = Ankunft am Einsatzort; Einsatzende.",
    "Ausrücken = Alarm bis Status 3, Anfahrt = Status 3 bis 4, Dauer = Alarm bis Ende (in Minuten, über Mitternacht hinweg).",
    "Datum immer als JJJJ-MM-TT, Uhrzeiten als HH:MM. Antworte auf Deutsch.",
    "Fahrzeuge, Orte, Krankenhäuser, Alarmierungsarten, RTH, Besatzung und Stichwörter kommen aus den Stammdaten (stammdaten_lesen); " +
      "nutze deren Schreibweise. Neue Werte erst nach Rückfrage mit stammdaten_aendern aufnehmen.",
    "Ein neuer Einsatz bekommt ohne Angabe automatisch die nächste Einsatznummer und das heutige Datum.",
    "Gelöschte Einsätze liegen 30 Tage im Papierkorb. Vor dem Löschen und vor endgültigem Löschen bitte beim Nutzer nachfragen.",
    "Alle Änderungen erscheinen nach dem nächsten Abgleich in der App und im KI-Protokoll der App.",
    s.sensibel()
      ? "Patientendaten (Geschlecht, Altersgruppe), Adresse und Notiz sind für dich freigegeben – gehe sorgsam damit um."
      : "Patientendaten (Geschlecht, Altersgruppe), Adresse und Notiz sind gesperrt und werden nicht angezeigt.",
  ].join("\n");
}

export function kiServer(s: Speicher, zugang: KiZugang): McpServer {
  const server = new McpServer(
    { name: SERVER_NAME, version: SERVER_VERSION, title: "Einsatz-App" },
    { instructions: anleitung(s), capabilities: { tools: {} } },
  );

  /** Registriert ein Werkzeug; Meldungen aus abbruch() werden zur Fehlermeldung für die KI. */
  const werkzeug = <S extends z.ZodRawShape>(
    name: string,
    beschreibung: { titel: string; text: string; nurLesen: boolean; zerstoerend?: boolean },
    eingabe: S,
    ausfuehren: (args: z.infer<z.ZodObject<S>>) => Ergebnis,
  ) => {
    if (!beschreibung.nurLesen && !zugang.schreiben) return;
    server.registerTool(
      name,
      {
        title: beschreibung.titel,
        description: beschreibung.text,
        inputSchema: eingabe,
        annotations: {
          title: beschreibung.titel,
          readOnlyHint: beschreibung.nurLesen,
          destructiveHint: beschreibung.zerstoerend ?? false,
          idempotentHint: beschreibung.nurLesen,
          openWorldHint: false,
        },
      },
      // eslint-disable-next-line @typescript-eslint/no-explicit-any
      (async (args: any) => {
        try {
          return ausfuehren(args);
        } catch (e) {
          if (e instanceof Abbruch) return fehler(e.message);
          throw e;
        }
      }) as never,
    );
  };

  const filterFelder = {
    von: z.string().optional().describe("Ab Datum (JJJJ-MM-TT, einschließlich)"),
    bis: z.string().optional().describe("Bis Datum (JJJJ-MM-TT, einschließlich)"),
    jahr: z.number().int().min(1900).max(2999).optional().describe("Nur dieses Jahr (statt von/bis)"),
    fahrzeug: z.string().optional().describe("Eigenes, Übergabe- oder weiteres Fahrzeug"),
    einsatzart: z.string().optional(),
    stichwort: z.string().optional(),
    ort: z.string().optional(),
    alarmierung: z.string().optional(),
    krankenhaus: z.string().optional(),
    person: z.string().optional().describe("Name aus der Besatzung"),
  };
  type FilterEingabe = { [K in keyof typeof filterFelder]?: z.infer<(typeof filterFelder)[K]> };

  const filterAus = (f: FilterEingabe, heute: Tag): EinsatzFilter => ({
    von: f.jahr ? `${f.jahr}-01-01` : f.von ? datumEingabe(f.von, heute) : undefined,
    bis: f.jahr ? `${f.jahr}-12-31` : f.bis ? datumEingabe(f.bis, heute) : undefined,
    fahrzeug: f.fahrzeug,
    einsatzart: f.einsatzart,
    stichwort: f.stichwort,
    ort: f.ort,
    alarmierung: f.alarmierung,
    krankenhaus: f.krankenhaus,
    person: f.person,
  });

  // ------------------------------------------------------------ Einsätze lesen

  werkzeug(
    "einsaetze_suchen",
    {
      titel: "Einsätze suchen",
      text:
        "Listet Einsätze (Kurzform), gefiltert und sortiert. Für alle Angaben eines Einsatzes einsatz_lesen benutzen. " +
        "„text“ sucht in Nummer, Stichwort, Ort, Fahrzeugen, Krankenhaus, Alarmierung, Einsatzart und Besatzung.",
      nurLesen: true,
    },
    {
      ...filterFelder,
      text: z.string().optional().describe("Freitext-Suche"),
      nur_unvollstaendig: z.boolean().optional().describe("Nur Einsätze, bei denen wichtige Angaben fehlen"),
      nur_mit_notiz: z.boolean().optional(),
      sortierung: z.enum(["neueste", "aelteste", "nummer", "dauer"]).optional().describe("Standard: neueste"),
      anzahl: z.number().int().min(1).max(500).optional().describe("Höchstens so viele (Standard 50)"),
      ab: z.number().int().min(0).optional().describe("Überspringt so viele (zum Blättern)"),
    },
    (a) => {
      const d = s.daten();
      const sensibel = s.sensibel();
      if (a.nur_mit_notiz && !sensibel) abbruch(SENSIBEL_GESPERRT);
      const f: EinsatzFilter = {
        ...filterAus(a, heuteVon(s)),
        text: a.text,
        nurUnvollstaendig: a.nur_unvollstaendig,
        nurMitNotiz: a.nur_mit_notiz,
      };
      const treffer = sortieren(
        d.einsaetze.filter((e) => passt(f, e, sensibel)),
        (a.sortierung ?? "neueste") as Sortierung,
      );
      const ab = a.ab ?? 0;
      const anzahl = a.anzahl ?? 50;
      const seite = treffer.slice(ab, ab + anzahl);
      return antwort({
        gesamt: treffer.length,
        ab,
        angezeigt: seite.length,
        weitere: ab + seite.length < treffer.length,
        einsaetze: seite.map(einsatzKurz),
      });
    },
  );

  werkzeug(
    "einsatz_lesen",
    {
      titel: "Einsatz lesen",
      text: "Alle Angaben eines Einsatzes mit berechneten Zeiten und fehlenden Angaben. Kennung = ID oder Einsatznummer.",
      nurLesen: true,
    },
    { einsatz: z.string().describe("ID oder Einsatznummer") },
    (a) => antwort(einsatzVoll(einsatzFinden(s.daten(), a.einsatz), s.sensibel())),
  );

  // Für die Suche in ChatGPT (Deep Research / Unternehmenswissen): search + fetch nach OpenAI-Vorgabe.
  werkzeug(
    "search",
    {
      titel: "Einsätze durchsuchen",
      text: "Volltextsuche über alle Einsätze (Nummer, Datum, Stichwort, Ort, Fahrzeuge, Krankenhaus, Besatzung). Liefert IDs für fetch.",
      nurLesen: true,
    },
    { query: z.string().describe("Suchbegriff") },
    (a) => {
      const d = s.daten();
      const begriffe = a.query
        .toLowerCase()
        .split(/\s+/)
        .filter((b) => b !== "");
      const treffer = nachZeit(d.einsaetze, true)
        .filter((e) => {
          const tag = datumWert(e);
          const text = [e.nummer, e.datum, tag ? alsDeutsch(tag) : "", e.stichwort, e.ort, e.einsatzart]
            .concat([e.eigenesFahrzeug, e.uebergabeFahrzeug, e.weiteresFahrzeug, e.krankenhaus, e.alarmierung, e.rth], personen(e))
            .join(" ")
            .toLowerCase();
          return begriffe.every((b) => text.includes(b));
        })
        .slice(0, 50);
      return antwort({
        results: treffer.map((e) => ({
          id: e.id,
          title: `${einsatzBezeichnung(e)}${e.stichwort ? ` – ${e.stichwort}` : ""}${e.ort ? `, ${e.ort}` : ""}`,
          url: `${s.adresse()}/#einsatz-${encodeURIComponent(e.id)}`,
        })),
      });
    },
  );

  werkzeug(
    "fetch",
    { titel: "Einsatz abrufen", text: "Ruft einen Einsatz aus den Suchergebnissen (search) vollständig ab.", nurLesen: true },
    { id: z.string().describe("ID aus search") },
    (a) => {
      const e = einsatzFinden(s.daten(), a.id);
      return antwort({
        id: e.id,
        title: einsatzBezeichnung(e),
        text: JSON.stringify(einsatzVoll(e, s.sensibel())),
        url: `${s.adresse()}/#einsatz-${encodeURIComponent(e.id)}`,
        metadata: { datum: e.datum, nummer: e.nummer },
      });
    },
  );

  // ------------------------------------------------------------ Einsätze schreiben

  werkzeug(
    "einsatz_anlegen",
    {
      titel: "Einsatz anlegen",
      text:
        "Legt einen neuen Einsatz an. Ohne Angabe: nächste Einsatznummer, heutiges Datum; läuft ein Dienst, kommen " +
        "Fahrzeug und Besatzung aus dem Dienst, sonst das Fahrzeug des letzten Einsatzes. Optional eine Vorlage " +
        "(Name oder ID) oder ein vorhandener Einsatz als Vorbild (kopie_von). Werte aus den Stammdaten werden in " +
        "deren Schreibweise übernommen; Unbekanntes wird gespeichert und als Hinweis gemeldet.",
      nurLesen: false,
    },
    {
      ...einsatzFelder,
      vorlage: z.string().optional().describe("Name oder ID einer Vorlage"),
      kopie_von: z.string().optional().describe("ID oder Nummer eines Einsatzes, dessen Angaben übernommen werden (ohne Zeiten, Patient, Adresse, Notiz)"),
      doppelt_erlaubt: z.boolean().optional().describe("Auch anlegen, wenn es am selben Tag schon einen Einsatz mit derselben Nummer oder Alarmzeit gibt"),
    },
    (a) => {
      const d = s.daten();
      const jetztMs = s.jetztMs();
      const hinweise: string[] = [];
      let e = leererEinsatz(jetztMs);
      e.nummer = naechsteEinsatznummer(d.einsaetze);
      e.datum = alsIso(heuteVon(s));
      if (a.kopie_von !== undefined) {
        const vorbild = einsatzFinden(d, a.kopie_von);
        e = vorlageAnwenden(vorlagenWerte(vorbild), e);
      } else {
        const v = vorbelegung(d);
        e.eigenesFahrzeug = v.fahrzeug;
        e = mitPersonen(e, v.personen);
      }
      if (a.vorlage !== undefined) {
        const v = d.vorlagen.find((x) => x.id === a.vorlage!.trim() || gleichWie(x.name, a.vorlage!));
        if (!v) abbruch(`Keine Vorlage „${a.vorlage}“. Vorhanden: ${d.vorlagen.map((x) => x.name).join(", ") || "keine"}.`);
        e = vorlageAnwenden(v.werte, e);
      }
      e = eintragen(e, a, d, s, hinweise);
      e.erstellt = jetztMs;
      e.geaendert = jetztMs;
      const doppelt = doppelteVon(e, d);
      if (doppelt.length > 0 && !a.doppelt_erlaubt)
        abbruch(
          `Möglicherweise doppelt: ${doppelt.map((x) => `${einsatzBezeichnung(x)} ${x.alarmzeit} (id=${x.id})`).join("; ")}. ` +
            "Nicht angelegt. Mit doppelt_erlaubt=true trotzdem anlegen.",
        );
      zeitHinweise(e, hinweise);
      s.schreiben([einsatzAuftrag(e)], "einsatz_anlegen", `${einsatzBezeichnung(e)} angelegt`);
      return antwort({ angelegt: einsatzVoll(e, s.sensibel()), hinweise });
    },
  );

  werkzeug(
    "einsatz_aendern",
    {
      titel: "Einsatz ändern",
      text:
        "Ändert Angaben eines Einsatzes. Nur die übergebenen Felder ändern sich; leerer Text löscht ein Feld, " +
        "besatzung ersetzt die ganze Besatzung.",
      nurLesen: false,
    },
    {
      einsatz: z.string().describe("ID oder Einsatznummer"),
      ...einsatzFelder,
      doppelt_erlaubt: z.boolean().optional(),
    },
    (a) => {
      const d = s.daten();
      const alt = einsatzFinden(d, a.einsatz);
      const hinweise: string[] = [];
      const { einsatz: _kennung, doppelt_erlaubt: _doppelt, ...felder } = a;
      const neu = eintragen(alt, felder, d, s, hinweise);
      const geaendert = (Object.keys(einsatzFelder) as (keyof typeof einsatzFelder)[]).filter((f) =>
        f === "besatzung"
          ? besatzungVon(alt).join("|") !== besatzungVon(neu).join("|")
          : f in a && alt[f as keyof Einsatz] !== neu[f as keyof Einsatz],
      );
      if (geaendert.length === 0) return antwort({ unveraendert: einsatzVoll(alt, s.sensibel()), hinweise });
      neu.geaendert = s.jetztMs();
      const doppelt = doppelteVon(neu, d);
      if (doppelt.length > 0 && !a.doppelt_erlaubt && (geaendert.includes("nummer") || geaendert.includes("datum") || geaendert.includes("alarmzeit")))
        abbruch(
          `Danach möglicherweise doppelt: ${doppelt.map((x) => `${einsatzBezeichnung(x)} ${x.alarmzeit} (id=${x.id})`).join("; ")}. ` +
            "Nicht geändert. Mit doppelt_erlaubt=true trotzdem ändern.",
        );
      zeitHinweise(neu, hinweise);
      s.schreiben([einsatzAuftrag(neu)], "einsatz_aendern", `${einsatzBezeichnung(neu)} geändert: ${geaendert.join(", ")}`);
      return antwort({ geaendert: einsatzVoll(neu, s.sensibel()), felder: geaendert, hinweise });
    },
  );

  werkzeug(
    "einsaetze_loeschen",
    {
      titel: "Einsätze löschen",
      text: "Legt Einsätze in den Papierkorb (30 Tage wiederherstellbar). Vorher beim Nutzer nachfragen.",
      nurLesen: false,
      zerstoerend: true,
    },
    { einsaetze: z.array(z.string()).min(1).max(500).describe("IDs oder Einsatznummern") },
    (a) => {
      const d = s.daten();
      const jetzt = s.jetztMs();
      const weg = [...new Map(a.einsaetze.map((k) => einsatzFinden(d, k)).map((e) => [e.id, e])).values()];
      s.schreiben(
        weg.map((e) => ({ schluessel: `einsatz:${e.id}`, daten: einsatzJson(e), geloescht: jetzt })),
        "einsaetze_loeschen",
        weg.length === 1 ? `${einsatzBezeichnung(weg[0]!)} in den Papierkorb gelegt` : `${weg.length} Einsätze in den Papierkorb gelegt`,
      );
      return antwort({ in_papierkorb: weg.map(einsatzKurz), wiederherstellbar_tage: PAPIERKORB_TAGE });
    },
  );

  // ------------------------------------------------------------ Papierkorb

  werkzeug(
    "papierkorb_anzeigen",
    { titel: "Papierkorb anzeigen", text: "Gelöschte Einsätze mit den Tagen bis zum endgültigen Löschen.", nurLesen: true },
    {},
    () => {
      const jetzt = s.jetztMs();
      const liste = [...s.daten().papierkorb].sort((x, y) => y.geloescht - x.geloescht);
      return antwort({
        anzahl: liste.length,
        einsaetze: liste.map((g) => ({
          ...einsatzKurz(g.einsatz),
          geloescht_am: new Date(g.geloescht).toISOString(),
          rest_tage: Math.max(0, Math.ceil((g.geloescht + PAPIERKORB_TAGE * TAG_MS - jetzt) / TAG_MS)),
        })),
      });
    },
  );

  const papierkorbFinden = (kennungen: string[]) => {
    const korb = s.daten().papierkorb;
    return kennungen.map((k) => {
      const t = k.trim();
      const treffer = korb.filter((g) => g.einsatz.id === t || g.einsatz.nummer.trim() === t);
      if (treffer.length === 0) abbruch(`„${t}“ liegt nicht im Papierkorb.`);
      if (treffer.length > 1) abbruch(`„${t}“ ist mehrdeutig – bitte die ID angeben.`);
      return treffer[0]!;
    });
  };

  werkzeug(
    "papierkorb_wiederherstellen",
    { titel: "Aus dem Papierkorb zurückholen", text: "Holt gelöschte Einsätze aus dem Papierkorb zurück.", nurLesen: false },
    { einsaetze: z.array(z.string()).min(1).max(500).describe("IDs oder Einsatznummern") },
    (a) => {
      const zurueck = papierkorbFinden(a.einsaetze).map((g) => g.einsatz);
      s.schreiben(
        zurueck.map(einsatzAuftrag),
        "papierkorb_wiederherstellen",
        zurueck.length === 1 ? `${einsatzBezeichnung(zurueck[0]!)} wiederhergestellt` : `${zurueck.length} Einsätze wiederhergestellt`,
      );
      return antwort({ wiederhergestellt: zurueck.map(einsatzKurz) });
    },
  );

  werkzeug(
    "papierkorb_endgueltig_loeschen",
    {
      titel: "Endgültig löschen",
      text: "Löscht Einsätze im Papierkorb endgültig (nicht rückgängig zu machen). Nur nach ausdrücklicher Bestätigung des Nutzers.",
      nurLesen: false,
      zerstoerend: true,
    },
    {
      einsaetze: z.array(z.string()).max(500).optional().describe("IDs oder Nummern im Papierkorb"),
      alle: z.boolean().optional().describe("true: Papierkorb leeren"),
    },
    (a) => {
      const liste = a.alle ? s.daten().papierkorb : papierkorbFinden(a.einsaetze ?? []);
      if (liste.length === 0) abbruch(a.alle ? "Der Papierkorb ist leer." : "Bitte Einsätze angeben oder alle=true.");
      const jetzt = s.jetztMs();
      s.schreiben(
        liste.map((g) => ({ schluessel: `einsatz:${g.einsatz.id}`, daten: null, geloescht: jetzt })),
        "papierkorb_endgueltig_loeschen",
        `${liste.length === 1 ? einsatzBezeichnung(liste[0]!.einsatz) : `${liste.length} Einsätze`} endgültig gelöscht`,
      );
      return antwort({ endgueltig_geloescht: liste.length });
    },
  );

  // ------------------------------------------------------------ Statistik

  const BEREICHE = [
    "kennzahlen",
    "uebersicht",
    "zeit",
    "einsatzarten",
    "orte_fahrzeuge",
    "besatzung",
    "krankenhaeuser",
    "luftrettung",
    "stichworte",
    "bestwerte",
    "monate_jahre",
    "vorjahr",
    "dienste",
  ] as const;
  const STANDARD_BEREICHE = ["kennzahlen", "einsatzarten", "orte_fahrzeuge", "besatzung", "krankenhaeuser", "stichworte", "bestwerte"];

  werkzeug(
    "statistik",
    {
      titel: "Statistik",
      text:
        "Statistik wie in der App für alle oder gefilterte Einsätze. Bereiche: kennzahlen (Anzahl, Mittelwerte, Kilometer, " +
        "Spitzenzeit), uebersicht (Geschlecht/Alter, nur Summen), zeit (Wochentage, Stunden, Matrix), einsatzarten, " +
        "orte_fahrzeuge, besatzung, krankenhaeuser, luftrettung, stichworte, bestwerte, monate_jahre (Monate/KW " +
        "dieses und letztes Jahr, alle Jahre), vorjahr (Vergleich mit dem Vorjahr, braucht jahr), dienste (Dienststunden). " +
        `Ohne Angabe: ${STANDARD_BEREICHE.join(", ")}.`,
      nurLesen: true,
    },
    { ...filterFelder, bereiche: z.array(z.enum(BEREICHE)).optional() },
    (a) => {
      const d = s.daten();
      const heute = heuteVon(s);
      const f = filterAus(a, heute);
      const liste = d.einsaetze.filter((e) => passt(f, e, false));
      const bereiche = new Set<string>(a.bereiche && a.bereiche.length > 0 ? a.bereiche : STANDARD_BEREICHE);
      const aw = auswerten(liste, d);
      const { uebersicht, zeit, einsatzarten, orte_fahrzeuge, besatzung, krankenhaeuser, luftrettung, stichworte, ...kennzahlen } = aw;
      const ergebnis: Record<string, unknown> = {
        filter: ohneLeere({ ...f }),
        einsaetze: aw.anzahl,
      };
      if (bereiche.has("kennzahlen"))
        ergebnis.kennzahlen = {
          ...kennzahlen,
          unvollstaendig: liste.filter((e) => fehlendeAngaben(e).length > 0).length,
        };
      const teile = { uebersicht, zeit, einsatzarten, orte_fahrzeuge, besatzung, krankenhaeuser, luftrettung, stichworte };
      for (const [name, wert] of Object.entries(teile)) if (bereiche.has(name)) ergebnis[name] = wert;
      if (bereiche.has("bestwerte")) ergebnis.bestwerte = bestwerte(liste);
      if (bereiche.has("monate_jahre")) ergebnis.monate_jahre = zeitvergleich(liste, heute);
      if (bereiche.has("vorjahr")) {
        const jahr = a.jahr ?? heute.j;
        const ohneZeitraum = d.einsaetze.filter((e) => passt({ ...f, von: undefined, bis: undefined }, e, false));
        ergebnis.vorjahr = vorjahresvergleich(ohneZeitraum, jahr, heute);
      }
      if (bereiche.has("dienste")) ergebnis.dienste = dienstAuswertung(d, a.jahr ?? null, s.jetzt());
      return antwort(ergebnis);
    },
  );

  // ------------------------------------------------------------ Stammdaten

  werkzeug(
    "stammdaten_lesen",
    {
      titel: "Stammdaten lesen",
      text:
        "Auswahllisten (drk = eigene Fahrzeuge, hlr = hauptamtliche Fahrzeuge, kliniken, orte, alarmierung, rth), " +
        "Besatzung mit Qualifikation und Stichwortkatalog mit Themengruppen. Außerdem die festen Auswahlwerte.",
      nurLesen: true,
    },
    { bereich: z.enum(["alle", "listen", "besatzung", "stichworte"]).optional().describe("Standard: alle") },
    (a) => {
      const d = s.daten();
      const b = a.bereich ?? "alle";
      return antwort({
        ...(b === "alle" || b === "listen"
          ? { listen: Object.fromEntries(LISTEN.map((l) => [l, { titel: LISTEN_TITEL[l], werte: d.listen[l] }])) }
          : {}),
        ...(b === "alle" || b === "besatzung" ? { besatzung: d.besatzung } : {}),
        ...(b === "alle" || b === "stichworte" ? { stichworte: d.stichworte.map((w) => ohneLeere({ ...w })) } : {}),
        ...(b === "alle" ? { feste_auswahl: AUSWAHL } : {}),
      });
    },
  );

  werkzeug(
    "stammdaten_aendern",
    {
      titel: "Stammdaten ändern",
      text:
        "Pflegt Auswahllisten, Besatzung und Stichwortkatalog wie in der App. aktion: hinzufuegen (eintraege), " +
        "entfernen (eintraege), umbenennen (alt → neu; ändert auch alle Einsätze mit dem alten Wert), aendern " +
        "(alt; neue qualifikation bzw. gruppe/hinweis), sortieren (alphabetisch).",
      nurLesen: false,
    },
    {
      bereich: z.enum([...LISTEN, "besatzung", "stichworte"]),
      aktion: z.enum(["hinzufuegen", "entfernen", "umbenennen", "aendern", "sortieren"]),
      eintraege: z.array(z.string()).max(200).optional(),
      alt: z.string().optional(),
      neu: z.string().optional(),
      qualifikation: z.string().optional().describe(`Besatzung: ${AUSWAHL.qualifikation.join(", ")}`),
      gruppe: z.string().optional().describe("Stichwort: Themengruppe"),
      hinweis: z.string().optional().describe("Stichwort: Hinweis"),
    },
    (a) => {
      const d = s.daten();
      const jetzt = s.jetztMs();
      const auftraege: Schreibauftrag[] = [];
      const eintraege = (a.eintraege ?? []).map((w) => w.trim()).filter((w) => w !== "");
      const bereichTitel = a.bereich === "besatzung" ? "Besatzung" : a.bereich === "stichworte" ? "Stichwortkatalog" : LISTEN_TITEL[a.bereich];
      let text = "";
      // Werte in Einsätzen umbenennen (wie in der App)
      const einsaetzeUmbenennen = (f: (e: Einsatz) => Einsatz) => {
        let n = 0;
        for (const e of d.einsaetze) {
          const x = f(e);
          if (JSON.stringify(x) !== JSON.stringify(e)) {
            auftraege.push(einsatzAuftrag({ ...x, geaendert: jetzt }));
            n++;
          }
        }
        return n;
      };
      const name = (wert: string | undefined, was: string) => {
        const w = (wert ?? "").trim();
        if (w === "") abbruch(`Bitte ${was} angeben.`);
        return w;
      };

      if (a.bereich === "besatzung") {
        let liste = [...d.besatzung];
        const quali = a.qualifikation === undefined ? undefined : auswahlOderFrei(a.qualifikation, AUSWAHL.qualifikation);
        switch (a.aktion) {
          case "hinzufuegen":
            if (eintraege.length === 0) abbruch("Bitte eintraege angeben.");
            for (const n of eintraege) {
              if (liste.some((p) => gleichWie(p.name, n))) abbruch(`„${n}“ ist bereits in der Besatzung.`);
              liste.push({ name: n, qualifikation: quali ?? "" });
            }
            text = `Besatzung: ${eintraege.join(", ")} hinzugefügt`;
            break;
          case "entfernen":
            for (const n of eintraege) if (!liste.some((p) => gleichWie(p.name, n))) abbruch(`„${n}“ ist nicht in der Besatzung.`);
            liste = liste.filter((p) => !eintraege.some((n) => gleichWie(p.name, n)));
            text = `Besatzung: ${eintraege.join(", ")} entfernt`;
            break;
          case "umbenennen":
          case "aendern": {
            const alt = liste.find((p) => gleichWie(p.name, name(a.alt, "alt")));
            if (!alt) abbruch(`„${a.alt}“ ist nicht in der Besatzung.`);
            const neuName = a.aktion === "umbenennen" ? name(a.neu, "neu") : alt.name;
            if (liste.some((p) => gleichWie(p.name, neuName) && p.name !== alt.name)) abbruch(`„${neuName}“ ist bereits in der Besatzung.`);
            liste = liste.map((p) => (p.name === alt.name ? { name: neuName, qualifikation: quali ?? p.qualifikation } : p));
            let n = 0;
            if (neuName !== alt.name)
              n = einsaetzeUmbenennen((e) =>
                mitPersonen(
                  e,
                  personen(e).map((p) => (p === alt.name ? neuName : p)),
                ),
              );
            text = `Besatzung: ${alt.name}${neuName !== alt.name ? ` → ${neuName}` : ""}${quali !== undefined ? ` (${quali || "ohne Qualifikation"})` : ""}${n > 0 ? `, ${n} Einsätze aktualisiert` : ""}`;
            break;
          }
          case "sortieren":
            liste.sort((x, y) => (x.name.toLowerCase() < y.name.toLowerCase() ? -1 : x.name.toLowerCase() > y.name.toLowerCase() ? 1 : 0));
            text = "Besatzung sortiert";
            break;
        }
        auftraege.unshift(besatzungAuftrag(liste));
      } else if (a.bereich === "stichworte") {
        let liste = [...d.stichworte];
        switch (a.aktion) {
          case "hinzufuegen":
            if (eintraege.length === 0) abbruch("Bitte eintraege angeben.");
            for (const w of eintraege) {
              if (liste.some((x) => gleichWie(x.stichwort, w))) abbruch(`„${w}“ ist bereits im Katalog.`);
              liste.push({ stichwort: w, gruppe: (a.gruppe ?? "").trim(), herkunft: `Über ${zugang.client}`, hinweis: (a.hinweis ?? "").trim() });
            }
            text = `Stichwortkatalog: ${eintraege.join(", ")} hinzugefügt`;
            break;
          case "entfernen":
            for (const w of eintraege) if (!liste.some((x) => gleichWie(x.stichwort, w))) abbruch(`„${w}“ ist nicht im Katalog.`);
            liste = liste.filter((x) => !eintraege.some((w) => gleichWie(x.stichwort, w)));
            text = `Stichwortkatalog: ${eintraege.join(", ")} entfernt`;
            break;
          case "umbenennen":
          case "aendern": {
            const alt = liste.find((x) => gleichWie(x.stichwort, name(a.alt, "alt")));
            if (!alt) abbruch(`„${a.alt}“ ist nicht im Katalog.`);
            const neuWort = a.aktion === "umbenennen" ? name(a.neu, "neu") : alt.stichwort;
            if (liste.some((x) => gleichWie(x.stichwort, neuWort) && x.stichwort !== alt.stichwort)) abbruch(`„${neuWort}“ ist bereits im Katalog.`);
            liste = liste.map((x) =>
              x.stichwort === alt.stichwort
                ? {
                    ...x,
                    stichwort: neuWort,
                    gruppe: a.gruppe !== undefined ? a.gruppe.trim() : x.gruppe,
                    hinweis: a.hinweis !== undefined ? a.hinweis.trim() : x.hinweis,
                  }
                : x,
            );
            let n = 0;
            if (neuWort !== alt.stichwort) n = einsaetzeUmbenennen((e) => (e.stichwort === alt.stichwort ? { ...e, stichwort: neuWort } : e));
            text = `Stichwortkatalog: ${alt.stichwort}${neuWort !== alt.stichwort ? ` → ${neuWort}` : " geändert"}${n > 0 ? `, ${n} Einsätze aktualisiert` : ""}`;
            break;
          }
          case "sortieren":
            liste.sort((x, y) =>
              x.stichwort.toLowerCase() < y.stichwort.toLowerCase() ? -1 : x.stichwort.toLowerCase() > y.stichwort.toLowerCase() ? 1 : 0,
            );
            text = "Stichwortkatalog sortiert";
            break;
        }
        auftraege.unshift(stichworteAuftrag(liste));
      } else {
        const typ = a.bereich;
        let liste = [...d.listen[typ]];
        switch (a.aktion) {
          case "hinzufuegen":
            if (eintraege.length === 0) abbruch("Bitte eintraege angeben.");
            for (const w of eintraege) {
              if (liste.some((x) => gleichWie(x, w))) abbruch(`„${w}“ ist bereits vorhanden.`);
              liste.push(w);
            }
            text = `${bereichTitel}: ${eintraege.join(", ")} hinzugefügt`;
            break;
          case "entfernen":
            for (const w of eintraege) if (!liste.some((x) => gleichWie(x, w))) abbruch(`„${w}“ ist nicht in der Liste.`);
            liste = liste.filter((x) => !eintraege.some((w) => gleichWie(x, w)));
            text = `${bereichTitel}: ${eintraege.join(", ")} entfernt`;
            break;
          case "umbenennen": {
            const alt = liste.find((x) => gleichWie(x, name(a.alt, "alt")));
            if (alt === undefined) abbruch(`„${a.alt}“ ist nicht in der Liste.`);
            const neu = name(a.neu, "neu");
            if (liste.some((x) => gleichWie(x, neu) && x !== alt)) abbruch(`„${neu}“ ist bereits vorhanden.`);
            liste = liste.map((x) => (x === alt ? neu : x));
            const n = alt === neu ? 0 : einsaetzeUmbenennen((e) => listeErsetzen(typ, e, alt, neu));
            text = `${bereichTitel}: ${alt} → ${neu}${n > 0 ? `, ${n} Einsätze aktualisiert` : ""}`;
            break;
          }
          case "aendern":
            abbruch("„aendern“ gibt es nur für Besatzung und Stichwörter – für Listen „umbenennen“ benutzen.");
            break;
          case "sortieren":
            liste.sort((x, y) => (x.toLowerCase() < y.toLowerCase() ? -1 : x.toLowerCase() > y.toLowerCase() ? 1 : 0));
            text = `${bereichTitel} sortiert`;
            break;
        }
        auftraege.unshift(listeAuftrag(typ, liste));
      }
      s.schreiben(auftraege, "stammdaten_aendern", text);
      return antwort({ erledigt: text, einsaetze_aktualisiert: auftraege.length - 1 });
    },
  );

  // ------------------------------------------------------------ Dienste

  werkzeug(
    "dienste_lesen",
    {
      titel: "Dienste lesen",
      text: "Bereitschaftsdienste (neueste zuerst) mit laufendem Dienst und Auswertung (Stunden, Einsätze im Dienst).",
      nurLesen: true,
    },
    {
      jahr: z.number().int().min(1900).max(2999).optional().describe("Nur dieses Jahr"),
      anzahl: z.number().int().min(1).max(500).optional().describe("Höchstens so viele Dienste (Standard 50)"),
    },
    (a) => {
      const d = s.daten();
      const jetzt = s.jetzt();
      const liste = [...d.dienste]
        .filter((x) => a.jahr === undefined || zeitpunktAus(x.beginn)?.tag.j === a.jahr)
        .sort((x, y) => (x.beginn < y.beginn ? 1 : x.beginn > y.beginn ? -1 : 0));
      const laufend = laufenderDienst(d);
      return antwort({
        laufender_dienst: laufend ? dienstFuerKi(laufend, jetzt) : null,
        auswertung: dienstAuswertung(d, a.jahr ?? null, jetzt),
        gesamt: liste.length,
        dienste: liste.slice(0, a.anzahl ?? 50).map((x) => dienstFuerKi(x, jetzt)),
      });
    },
  );

  werkzeug(
    "dienst_speichern",
    {
      titel: "Dienst eintragen oder ändern",
      text:
        "Ohne id: neuer Dienst (beginn Standard „jetzt“; ohne ende läuft er). Mit id: ändert den Dienst. " +
        "Zum Beenden des laufenden Dienstes: id und ende=„jetzt“. Zeitpunkte als JJJJ-MM-TTTHH:MM oder „jetzt“; " +
        "ende=\"\" heißt: läuft noch.",
      nurLesen: false,
    },
    {
      id: z.string().optional(),
      beginn: z.string().optional(),
      ende: z.string().optional(),
      fahrzeug: z.string().optional(),
      besatzung: z.array(z.string()).max(20).optional(),
      notiz: z.string().max(20_000).optional(),
    },
    (a) => {
      const d = s.daten();
      const jetzt = s.jetzt();
      const jetztMs = s.jetztMs();
      const hinweise: string[] = [];
      const alt = a.id !== undefined ? d.dienste.find((x) => x.id === a.id!.trim()) : undefined;
      if (a.id !== undefined && !alt) abbruch(`Kein Dienst mit der ID „${a.id}“.`);
      const beginn =
        a.beginn !== undefined ? zeitpunktEingabe(a.beginn, "Beginn", jetzt) : alt ? zeitpunktAus(alt.beginn) : jetzt;
      if (!beginn) abbruch("Der Dienst hat keinen gültigen Beginn – bitte beginn angeben.");
      const endeText = a.ende !== undefined ? a.ende : (alt?.ende ?? "");
      const ende = endeText.trim() === "" ? null : zeitpunktEingabe(endeText, "Ende", jetzt);
      const a0 = minutenIndex(beginn);
      if (ende && minutenIndex(ende) < a0) abbruch("Das Ende liegt vor dem Beginn.");
      if (ende && minutenIndex(ende) - a0 > 7 * 1440) abbruch("Ein Dienst kann höchstens 7 Tage dauern.");
      if (a0 > minutenIndex(jetzt) + 24 * 60) abbruch("Der Beginn liegt mehr als einen Tag in der Zukunft.");
      const andere = d.dienste.filter((x) => x.id !== alt?.id);
      if (!ende && andere.some((x) => x.ende.trim() === "")) abbruch("Es läuft schon ein Dienst – bitte zuerst beenden.");
      const b0 = minutenIndex(ende ?? jetzt);
      const ueberschneidung = andere.find((o) => {
        const oa = zeitpunktAus(o.beginn);
        const ob = o.ende.trim() === "" ? jetzt : zeitpunktAus(o.ende);
        return oa !== null && ob !== null && a0 < minutenIndex(ob) && minutenIndex(oa) < b0;
      });
      if (ueberschneidung) abbruch(`Überschneidet sich mit dem Dienst vom ${zeitpunktText(ueberschneidung.beginn)} (id=${ueberschneidung.id}).`);
      let besatzung = alt?.besatzung ?? [];
      if (a.besatzung !== undefined) {
        besatzung = [];
        for (const n of a.besatzung.map((x) => x.trim()).filter((x) => x !== "")) {
          const treffer = d.besatzung.find((p) => gleichWie(p.name, n));
          if (!treffer) hinweise.push(`„${n}“ steht nicht in der Besatzung.`);
          const nameText = treffer?.name ?? n;
          if (!besatzung.includes(nameText)) besatzung.push(nameText);
        }
      }
      const fahrzeug =
        a.fahrzeug !== undefined ? listenEingabe(a.fahrzeug, d.listen.drk, LISTEN_TITEL.drk, hinweise) : (alt?.fahrzeug ?? "");
      const dienst: Dienst = {
        id: alt?.id ?? neueId(),
        beginn: zeitpunktIso(beginn),
        ende: ende ? zeitpunktIso(ende) : "",
        fahrzeug,
        besatzung,
        notiz: a.notiz !== undefined ? a.notiz.trim() : (alt?.notiz ?? ""),
        erstellt: alt?.erstellt ?? jetztMs,
        geaendert: jetztMs,
      };
      const wann = zeitpunktText(dienst.beginn);
      s.schreiben(
        [dienstAuftrag(dienst)],
        "dienst_speichern",
        !alt ? (ende ? `Dienst ${wann} eingetragen` : `Dienst läuft seit ${wann}`) : ende && !alt.ende ? `Dienst vom ${wann} beendet` : `Dienst vom ${wann} geändert`,
      );
      return antwort({ dienst: dienstFuerKi(dienst, jetzt), hinweise });
    },
  );

  werkzeug(
    "dienst_loeschen",
    { titel: "Dienst löschen", text: "Löscht einen Dienst (Einsätze bleiben erhalten).", nurLesen: false, zerstoerend: true },
    { id: z.string() },
    (a) => {
      const dienst = s.daten().dienste.find((x) => x.id === a.id.trim());
      if (!dienst) abbruch(`Kein Dienst mit der ID „${a.id}“.`);
      s.schreiben([{ schluessel: `dienst:${dienst.id}`, daten: null, geloescht: s.jetztMs() }], "dienst_loeschen", `Dienst vom ${zeitpunktText(dienst.beginn)} gelöscht`);
      return antwort({ geloescht: dienst.id });
    },
  );

  // ------------------------------------------------------------ Vorlagen

  werkzeug(
    "vorlagen_lesen",
    { titel: "Vorlagen lesen", text: "Vorlagen für häufige Einsätze (z. B. Sanitätsdienst) mit den Werten, die sie ausfüllen.", nurLesen: true },
    {},
    () =>
      antwort({
        vorlagen: [...s.daten().vorlagen].sort((x, y) => (x.name.toLowerCase() < y.name.toLowerCase() ? -1 : 1)).map(vorlageFuerKi),
      }),
  );

  const vorlagenEingabe = Object.fromEntries(
    Object.entries(einsatzFelder).filter(([k]) => (VORLAGEN_FELDER as readonly string[]).includes(k) || k === "besatzung"),
  ) as Pick<typeof einsatzFelder, (typeof VORLAGEN_FELDER)[number] & keyof typeof einsatzFelder> & Pick<typeof einsatzFelder, "besatzung">;

  werkzeug(
    "vorlage_speichern",
    {
      titel: "Vorlage speichern",
      text:
        "Legt eine Vorlage an oder ändert sie (gleicher Name = ändern). Eine Vorlage füllt nur Alarmierung, Einsatzart, " +
        "Sonderrechte, Fahrzeuge, Ort, Besatzung, Transport, Krankenhaus, RTH und Stichwort – nichts zum Patienten.",
      nurLesen: false,
    },
    { id: z.string().optional(), name: z.string(), ...vorlagenEingabe },
    (a) => {
      const d = s.daten();
      const name = a.name.trim();
      if (name === "") abbruch("Bitte einen Namen angeben.");
      const alt =
        (a.id !== undefined ? d.vorlagen.find((v) => v.id === a.id!.trim()) : undefined) ?? d.vorlagen.find((v) => gleichWie(v.name, name));
      if (a.id !== undefined && !alt) abbruch(`Keine Vorlage mit der ID „${a.id}“.`);
      if (d.vorlagen.some((v) => v.id !== alt?.id && gleichWie(v.name, name))) abbruch("Diesen Namen gibt es schon.");
      const hinweise: string[] = [];
      const { id: _id, name: _name, ...felder } = a;
      const basis = alt?.werte ?? vorlagenWerte(leererEinsatz(0, ""));
      const werte = vorlagenWerte(eintragen(basis, felder, d, s, hinweise));
      if (VORLAGEN_FELDER.every((f) => werte[f] === "")) abbruch("Die Vorlage ist leer – bitte mindestens ein Feld angeben.");
      const v: Vorlage = { id: alt?.id ?? neueId(), name, werte };
      s.schreiben([vorlageAuftrag(v)], "vorlage_speichern", alt ? `Vorlage „${name}“ geändert` : `Vorlage „${name}“ angelegt`);
      return antwort({ vorlage: vorlageFuerKi(v), hinweise });
    },
  );

  werkzeug(
    "vorlage_loeschen",
    { titel: "Vorlage löschen", text: "Löscht eine Vorlage (Name oder ID).", nurLesen: false, zerstoerend: true },
    { vorlage: z.string() },
    (a) => {
      const v = s.daten().vorlagen.find((x) => x.id === a.vorlage.trim() || gleichWie(x.name, a.vorlage));
      if (!v) abbruch(`Keine Vorlage „${a.vorlage}“.`);
      s.schreiben([{ schluessel: `vorlage:${v.id}`, daten: null, geloescht: s.jetztMs() }], "vorlage_loeschen", `Vorlage „${v.name}“ gelöscht`);
      return antwort({ geloescht: v.name });
    },
  );

  // ------------------------------------------------------------ Daten-Check

  werkzeug(
    "daten_pruefen",
    {
      titel: "Daten-Check",
      text:
        "Prüft alle Einsätze wie der Daten-Check der App: doppelte Einsätze, unlogische Zeiten, fehlendes oder " +
        "ungültiges Datum, fehlende Angaben (ab gestern), abweichende Schreibweisen und Werte, die in den Stammdaten fehlen.",
      nurLesen: true,
    },
    {},
    () => {
      const p = datenPruefen(s.daten(), heuteVon(s));
      const kurz = (e: Einsatz) => ({ id: e.id, nummer: e.nummer, datum: e.datum, alarmzeit: e.alarmzeit });
      const max = 100;
      return antwort({
        alles_gut:
          p.doppelte.length + p.zeiten.length + p.datum.length + p.unvollstaendig.length + p.schreibweisen.length + p.unbekannt.length === 0,
        doppelte: p.doppelte.slice(0, max).map((g) => g.map(kurz)),
        zeiten: p.zeiten.slice(0, max).map((x) => ({ ...kurz(x.einsatz), grund: x.grund })),
        datum: p.datum.slice(0, max).map((x) => ({ ...kurz(x.einsatz), grund: x.grund })),
        unvollstaendig: {
          anzahl: p.unvollstaendig.length,
          einsaetze: p.unvollstaendig.slice(0, max).map((e) => ({ ...kurz(e), fehlt: fehlendeAngaben(e) })),
        },
        schreibweisen: p.schreibweisen.map((x) => ({ ...x, feld: STAMMFELD_TITEL[x.feld] })),
        unbekannt: p.unbekannt.map((x) => ({ feld: STAMMFELD_TITEL[x.feld], werte: x.werte })),
        hinweis: "Mit daten_bereinigen lassen sich Schreibweisen angleichen, unbekannte Werte aufnehmen und Doppelte in den Papierkorb legen.",
      });
    },
  );

  werkzeug(
    "daten_bereinigen",
    {
      titel: "Daten bereinigen",
      text:
        "Wendet Vorschläge des Daten-Checks an: schreibweisen_angleichen (Werte so schreiben wie in den Stammdaten), " +
        "unbekannte_aufnehmen (fehlende Werte in die Stammdaten aufnehmen), doppelte_in_papierkorb (von doppelten " +
        "Einsätzen bleibt der vollständigste). Vorher beim Nutzer nachfragen.",
      nurLesen: false,
      zerstoerend: true,
    },
    { aktion: z.enum(["schreibweisen_angleichen", "unbekannte_aufnehmen", "doppelte_in_papierkorb"]) },
    (a) => {
      const d = s.daten();
      const p = datenPruefen(d, heuteVon(s));
      const jetzt = s.jetztMs();
      const auftraege: Schreibauftrag[] = [];
      let text = "";
      if (a.aktion === "schreibweisen_angleichen") {
        for (const e of d.einsaetze) {
          let x = e;
          for (const sw of p.schreibweisen) {
            if (sw.feld === "stichwort") x = x.stichwort === sw.von ? { ...x, stichwort: sw.nach } : x;
            else if (sw.feld === "besatzung")
              x = mitPersonen(
                x,
                personen(x).map((n) => (n === sw.von ? sw.nach : n)),
              );
            else x = listeErsetzen(sw.feld, x, sw.von, sw.nach);
          }
          if (x !== e && JSON.stringify(x) !== JSON.stringify(e)) auftraege.push(einsatzAuftrag({ ...x, geaendert: jetzt }));
        }
        text = `Schreibweisen angeglichen: ${auftraege.length} Einsätze`;
      } else if (a.aktion === "unbekannte_aufnehmen") {
        const namen: string[] = [];
        for (const u of p.unbekannt) {
          if (u.feld === "stichwort") {
            const neu = u.werte.filter((w) => !d.stichworte.some((x) => gleichWie(x.stichwort, w)));
            auftraege.push(stichworteAuftrag([...d.stichworte, ...neu.map((w) => ({ stichwort: w, gruppe: "", herkunft: "Aus dem Daten-Check", hinweis: "" }))]));
          } else if (u.feld === "besatzung") {
            continue;
          } else {
            const liste = [...d.listen[u.feld]];
            for (const w of u.werte) if (!liste.some((x) => gleichWie(x, w))) liste.push(w);
            auftraege.push(listeAuftrag(u.feld, liste));
          }
          namen.push(`${STAMMFELD_TITEL[u.feld]}: ${u.werte.join(", ")}`);
        }
        text = namen.length > 0 ? `In die Stammdaten aufgenommen – ${namen.join("; ")}` : "Keine unbekannten Werte";
      } else {
        const weg = p.doppelte.flatMap((g) => g.slice(1));
        for (const e of weg) auftraege.push({ schluessel: `einsatz:${e.id}`, daten: einsatzJson(e), geloescht: jetzt });
        text = `${weg.length} doppelte Einsätze in den Papierkorb gelegt`;
      }
      if (auftraege.length > 0) s.schreiben(auftraege, "daten_bereinigen", text);
      return antwort({ erledigt: text, geaenderte_datensaetze: auftraege.length });
    },
  );

  return server;
}

/** Qualifikation aus der festen Auswahl (ohne Groß/klein) oder frei, wie in der App. */
function auswahlOderFrei(text: string, auswahl: readonly string[]): string {
  const t = text.trim();
  return auswahl.find((w) => gleichWie(w, t)) ?? t;
}

