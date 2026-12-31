/**
 * Datenmodell wie in der App (shared/.../data/Modell.kt und JsonFormat.kt). Der Server speichert
 * jeden Datensatz im selben JSON-Format wie die App, damit beide denselben Inhalt meinen.
 */

export const LISTEN = ["drk", "hlr", "kliniken", "orte", "alarmierung", "rth"] as const;
export type ListenSchluessel = (typeof LISTEN)[number];

export const LISTEN_TITEL: Record<ListenSchluessel, string> = {
  drk: "Eigene Fahrzeuge (DRK)",
  hlr: "Hauptamtliche Fahrzeuge (HLR)",
  kliniken: "Krankenhäuser",
  orte: "Orte / Dörfer",
  alarmierung: "Alarmierungsarten",
  rth: "RTH / ITH",
};

/** Feste Auswahllisten (wie Auswahl in der App). */
export const AUSWAHL = {
  einsatzart: ["Internistisch", "Neurologisch", "Traumatologisch", "Reanimation"],
  sonderrechte: ["Ja", "Nein"],
  geschlecht: ["männlich", "weiblich", "divers", "unbekannt"],
  altersgruppe: ["Kind", "Erwachsen", "unbekannt"],
  transport: ["Ja", "Nein", "unbekannt"],
  qualifikation: ["Sanitäter", "Rettungssanitäter", "Notfallsanitäter", "Arzt"],
} as const;

/** So lange bleiben gelöschte Einsätze im Papierkorb (wie PAPIERKORB_TAGE in der App). */
export const PAPIERKORB_TAGE = 30;
export const TAG_MS = 24 * 60 * 60 * 1000;

export interface Einsatz {
  id: string;
  nummer: string;
  datum: string;
  alarmzeit: string;
  status3: string;
  status4: string;
  ende: string;
  alarmierung: string;
  einsatzart: string;
  sonderrechte: string;
  geschlecht: string;
  altersgruppe: string;
  eigenesFahrzeug: string;
  uebergabeFahrzeug: string;
  weiteresFahrzeug: string;
  ort: string;
  adresse: string;
  kilometer: number | null;
  person1: string;
  person2: string;
  person3: string;
  person4: string;
  transport: string;
  krankenhaus: string;
  rth: string;
  stichwort: string;
  notiz: string;
  erstellt: number;
  geaendert: number;
}

/** Alle Textfelder eines Einsatzes in der Reihenfolge des App-Formats. */
export const EINSATZ_TEXTFELDER = [
  "nummer",
  "datum",
  "alarmzeit",
  "status3",
  "status4",
  "ende",
  "alarmierung",
  "einsatzart",
  "sonderrechte",
  "geschlecht",
  "altersgruppe",
  "eigenesFahrzeug",
  "uebergabeFahrzeug",
  "weiteresFahrzeug",
  "ort",
  "adresse",
  "person1",
  "person2",
  "person3",
  "person4",
  "transport",
  "krankenhaus",
  "rth",
  "stichwort",
  "notiz",
] as const;
export type EinsatzTextfeld = (typeof EINSATZ_TEXTFELDER)[number];

export interface Dienst {
  id: string;
  /** Ortszeit "2026-12-05T18:00". */
  beginn: string;
  /** Leer: Der Dienst läuft gerade. */
  ende: string;
  fahrzeug: string;
  besatzung: string[];
  notiz: string;
  erstellt: number;
  geaendert: number;
}

export interface Vorlage {
  id: string;
  name: string;
  werte: Einsatz;
}

export interface Person {
  name: string;
  qualifikation: string;
}

export interface Stichwort {
  stichwort: string;
  gruppe: string;
  herkunft: string;
  hinweis: string;
}

export interface Geloescht {
  einsatz: Einsatz;
  geloescht: number;
}

/** Eigene Ziele (wie Ziele in der App); 0 = kein Ziel. */
export interface Ziele {
  stundenMonat: number;
  einsaetzeMonat: number;
  stundenJahr: number;
  einsaetzeJahr: number;
}

/** Gesamter Datenbestand eines Kontos (wie AppDaten). */
export interface Daten {
  einsaetze: Einsatz[];
  listen: Record<ListenSchluessel, string[]>;
  besatzung: Person[];
  stichworte: Stichwort[];
  dienste: Dienst[];
  vorlagen: Vorlage[];
  ziele: Ziele;
  papierkorb: Geloescht[];
}

// ------------------------------------------------------------------ Lesen (wie JsonFormat)

const MAX_TEXT = 2_000;
const MAX_NOTIZ = 20_000;

type Obj = Record<string, unknown>;

export function istObjekt(x: unknown): x is Obj {
  return typeof x === "object" && x !== null && !Array.isArray(x);
}

/** Wie JsonObject.text(): Zahlen und Wahrheitswerte werden zu Text, alles andere zu "". */
export function text(o: Obj, name: string, max = MAX_TEXT): string {
  const w = o[name];
  let t = "";
  if (typeof w === "string") t = w;
  else if (typeof w === "number" && Number.isFinite(w)) t = String(w);
  else if (typeof w === "boolean") t = String(w);
  return t.length > max ? t.slice(0, max) : t;
}

function zahl(o: Obj, name: string): number | null {
  const w = o[name];
  const n = typeof w === "number" ? w : typeof w === "string" && w.trim() !== "" ? Number(w) : NaN;
  return Number.isFinite(n) ? n : null;
}

function zeitstempel(o: Obj, name: string, sonst: number): number {
  const n = zahl(o, name);
  return n === null ? sonst : Math.trunc(n);
}

function texte(w: unknown): string[] {
  if (!Array.isArray(w)) return [];
  return w.map((x) => (typeof x === "string" ? x : typeof x === "number" ? String(x) : "")).map((x) => x.slice(0, MAX_TEXT));
}

function objekte(w: unknown): Obj[] {
  return Array.isArray(w) ? w.filter(istObjekt) : [];
}

export function neueId(): string {
  return crypto.randomUUID();
}

export function leererEinsatz(jetzt: number, id = neueId()): Einsatz {
  return einsatzAus({ id, erstellt: jetzt, geaendert: jetzt }, jetzt);
}

export function einsatzAus(o: Obj, jetzt: number): Einsatz {
  const e = {
    id: text(o, "id") || neueId(),
    kilometer: zahl(o, "kilometer"),
    erstellt: zeitstempel(o, "erstellt", jetzt),
    geaendert: zeitstempel(o, "geaendert", jetzt),
  } as Einsatz;
  for (const f of EINSATZ_TEXTFELDER) e[f] = text(o, f, f === "notiz" ? MAX_NOTIZ : MAX_TEXT);
  return e;
}

/** Wie JsonFormat.einsatzJson: Kilometer nur, wenn gesetzt; Notiz nur, wenn nicht leer. */
export function einsatzJson(e: Einsatz): Obj {
  const o: Obj = { id: e.id };
  for (const f of EINSATZ_TEXTFELDER) {
    if (f === "notiz") continue;
    o[f] = e[f];
    if (f === "adresse" && e.kilometer !== null) o.kilometer = e.kilometer;
  }
  // Reihenfolge wie in der App: … adresse, kilometer, person1 … stichwort, notiz, erstellt, geaendert
  if (e.notiz !== "") o.notiz = e.notiz;
  o.erstellt = e.erstellt;
  o.geaendert = e.geaendert;
  return o;
}

export function dienstAus(o: Obj, jetzt: number): Dienst {
  return {
    id: text(o, "id") || neueId(),
    beginn: text(o, "beginn"),
    ende: text(o, "ende"),
    fahrzeug: text(o, "fahrzeug"),
    besatzung: texte(o.besatzung).filter((p) => p.trim() !== ""),
    notiz: text(o, "notiz", MAX_NOTIZ),
    erstellt: zeitstempel(o, "erstellt", jetzt),
    geaendert: zeitstempel(o, "geaendert", jetzt),
  };
}

export function dienstJson(d: Dienst): Obj {
  const o: Obj = { id: d.id, beginn: d.beginn, ende: d.ende, fahrzeug: d.fahrzeug, besatzung: [...d.besatzung] };
  if (d.notiz !== "") o.notiz = d.notiz;
  o.erstellt = d.erstellt;
  o.geaendert = d.geaendert;
  return o;
}

/** Nur die Felder, die eine Vorlage ausfüllen darf (wie vorlagenWerte in der App). */
export const VORLAGEN_FELDER = [
  "alarmierung",
  "einsatzart",
  "sonderrechte",
  "eigenesFahrzeug",
  "uebergabeFahrzeug",
  "weiteresFahrzeug",
  "ort",
  "person1",
  "person2",
  "person3",
  "person4",
  "transport",
  "krankenhaus",
  "rth",
  "stichwort",
] as const;

export function vorlagenWerte(e: Einsatz): Einsatz {
  const w = einsatzAus({ id: "", erstellt: 0, geaendert: 0 }, 0);
  w.id = "";
  for (const f of VORLAGEN_FELDER) w[f] = e[f].trim();
  return w;
}

export function vorlageAus(o: Obj, jetzt: number): Vorlage | null {
  const name = text(o, "name").trim();
  const werte = o.werte;
  if (name === "" || !istObjekt(werte)) return null;
  return { id: text(o, "id") || neueId(), name, werte: vorlagenWerte(einsatzAus(werte, jetzt)) };
}

export function vorlageJson(v: Vorlage): Obj {
  return { id: v.id, name: v.name, werte: einsatzJson(v.werte) };
}

export function listeAus(o: Obj): string[] {
  return texte(o.werte).filter((w) => w.trim() !== "");
}

export function besatzungAus(o: Obj): Person[] {
  return objekte(o.personen)
    .map((p) => ({ name: text(p, "name"), qualifikation: text(p, "qualifikation") }))
    .filter((p) => p.name.trim() !== "");
}

export function stichworteAus(o: Obj): Stichwort[] {
  return objekte(o.stichworte)
    .map((s) => ({
      stichwort: text(s, "stichwort"),
      gruppe: text(s, "gruppe"),
      herkunft: text(s, "herkunft"),
      hinweis: text(s, "hinweis"),
    }))
    .filter((s) => s.stichwort.trim() !== "");
}

const ZIEL_HOECHSTENS = 8784;

export function zieleAus(o: Obj): Ziele {
  const ziel = (name: string) => Math.min(ZIEL_HOECHSTENS, Math.max(0, Math.trunc(zahl(o, name) ?? 0)));
  return {
    stundenMonat: ziel("stundenMonat"),
    einsaetzeMonat: ziel("einsaetzeMonat"),
    stundenJahr: ziel("stundenJahr"),
    einsaetzeJahr: ziel("einsaetzeJahr"),
  };
}

// ------------------------------------------------------------------ Schlüssel der Datensätze

/**
 * Jeder Datensatz hat einen Schlüssel: "einsatz:<id>", "dienst:<id>", "vorlage:<id>",
 * "liste:<drk|hlr|kliniken|orte|alarmierung|rth>", "besatzung", "stichworte" oder "ziele".
 */
export type Art = "einsatz" | "dienst" | "vorlage" | "liste" | "besatzung" | "stichworte" | "ziele";

const ID = /^[A-Za-z0-9][A-Za-z0-9_.-]{0,99}$/;

export function artVon(schluessel: string): { art: Art; teil: string } | null {
  if (schluessel === "besatzung" || schluessel === "stichworte" || schluessel === "ziele") return { art: schluessel, teil: "" };
  const i = schluessel.indexOf(":");
  if (i < 0) return null;
  const art = schluessel.slice(0, i);
  const teil = schluessel.slice(i + 1);
  if (art === "liste") return (LISTEN as readonly string[]).includes(teil) ? { art, teil } : null;
  if ((art === "einsatz" || art === "dienst" || art === "vorlage") && ID.test(teil)) return { art, teil };
  return null;
}

/**
 * Bringt die Daten eines Datensatzes in die feste Form (unbekannte Felder fallen weg, die ID
 * passt zum Schlüssel). Wirft bei Inhalten, die nicht zum Schlüssel passen.
 */
export function normalisieren(schluessel: string, daten: unknown, jetzt: number): Obj {
  const a = artVon(schluessel);
  if (!a) throw new Error("Unbekannter Schlüssel");
  if (!istObjekt(daten)) throw new Error("Daten fehlen");
  switch (a.art) {
    case "einsatz":
      return einsatzJson({ ...einsatzAus(daten, jetzt), id: a.teil });
    case "dienst": {
      const d = { ...dienstAus(daten, jetzt), id: a.teil };
      if (d.beginn.trim() === "") throw new Error("Dienst ohne Beginn");
      return dienstJson(d);
    }
    case "vorlage": {
      const v = vorlageAus({ ...daten, id: a.teil }, jetzt);
      if (!v) throw new Error("Vorlage ohne Namen");
      return vorlageJson(v);
    }
    case "liste":
      return { werte: listeAus(daten) };
    case "besatzung":
      return { personen: besatzungAus(daten) };
    case "stichworte":
      return { stichworte: stichworteAus(daten) };
    case "ziele":
      return { ...zieleAus(daten) };
  }
}

export function leereDaten(): Daten {
  return {
    einsaetze: [],
    listen: { drk: [], hlr: [], kliniken: [], orte: [], alarmierung: [], rth: [] },
    besatzung: [],
    stichworte: [],
    dienste: [],
    vorlagen: [],
    ziele: zieleAus({}),
    papierkorb: [],
  };
}

/** Vergleich ohne Groß-/Kleinschreibung und Randleerzeichen (wie gleichWie in der App). */
export function gleichWie(a: string, b: string): boolean {
  return a.trim().toLowerCase() === b.trim().toLowerCase();
}

export function personen(e: Einsatz): string[] {
  return [e.person1, e.person2, e.person3, e.person4];
}

export function mitPersonen(e: Einsatz, namen: string[]): Einsatz {
  const p = [...namen, "", "", "", ""].slice(0, 4);
  return { ...e, person1: p[0]!, person2: p[1]!, person3: p[2]!, person4: p[3]! };
}

/** Werte aller Einsatzfelder, die auf eine Liste verweisen (wie ListenTyp.werte). */
export function listenWerte(typ: ListenSchluessel, e: Einsatz): string[] {
  switch (typ) {
    case "drk":
      return [e.eigenesFahrzeug];
    case "hlr":
      return [e.uebergabeFahrzeug, e.weiteresFahrzeug];
    case "kliniken":
      return [e.krankenhaus];
    case "orte":
      return [e.ort];
    case "alarmierung":
      return [e.alarmierung];
    case "rth":
      return [e.rth];
  }
}

/** Ersetzt im Einsatz alle Vorkommen von [alt] durch [neu] (wie ListenTyp.ersetze). */
export function listeErsetzen(typ: ListenSchluessel, e: Einsatz, alt: string, neu: string): Einsatz {
  switch (typ) {
    case "drk":
      return e.eigenesFahrzeug === alt ? { ...e, eigenesFahrzeug: neu } : e;
    case "hlr":
      return {
        ...e,
        uebergabeFahrzeug: e.uebergabeFahrzeug === alt ? neu : e.uebergabeFahrzeug,
        weiteresFahrzeug: e.weiteresFahrzeug === alt ? neu : e.weiteresFahrzeug,
      };
    case "kliniken":
      return e.krankenhaus === alt ? { ...e, krankenhaus: neu } : e;
    case "orte":
      return e.ort === alt ? { ...e, ort: neu } : e;
    case "alarmierung":
      return e.alarmierung === alt ? { ...e, alarmierung: neu } : e;
    case "rth":
      return e.rth === alt ? { ...e, rth: neu } : e;
  }
}
