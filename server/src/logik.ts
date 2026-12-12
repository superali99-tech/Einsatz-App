/**
 * Rechenregeln wie in der App (shared/.../logik): Zeiten, Kalenderwochen, Einsatznummern,
 * fehlende Angaben, Filter, Statistik, Bestwerte, Vorjahresvergleich, Dienste und Daten-Check.
 */
import {
  AUSWAHL,
  type Daten,
  type Dienst,
  type Einsatz,
  type ListenSchluessel,
  LISTEN,
  LISTEN_TITEL,
  gleichWie,
  listenWerte,
  personen,
} from "./daten";

export const WOCHENTAGE = ["Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag"];
export const MONATE = [
  "Januar",
  "Februar",
  "März",
  "April",
  "Mai",
  "Juni",
  "Juli",
  "August",
  "September",
  "Oktober",
  "November",
  "Dezember",
];

// ------------------------------------------------------------------ Datum und Uhrzeit

/** Kalendertag ohne Zeitzone. */
export interface Tag {
  j: number;
  m: number;
  t: number;
}

const zwei = (n: number) => String(n).padStart(2, "0");

export function tagOderNull(j: number, m: number, t: number): Tag | null {
  if (!Number.isInteger(j) || !Number.isInteger(m) || !Number.isInteger(t)) return null;
  if (j < 1 || j > 9999 || m < 1 || m > 12 || t < 1) return null;
  const d = new Date(Date.UTC(j, m - 1, t));
  // Date.UTC behandelt Jahre 0–99 als 1900–1999
  d.setUTCFullYear(j);
  return d.getUTCMonth() === m - 1 && d.getUTCDate() === t ? { j, m, t } : null;
}

/** "2026-12-05" → Tag; leer oder ungültig → null (wie datumAus). */
export function datumAus(iso: string): Tag | null {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso.trim());
  return m ? tagOderNull(Number(m[1]), Number(m[2]), Number(m[3])) : null;
}

/** Versteht "05.12.2026", "5.12.2026" und "2026-12-05" (wie datumAusText). */
export function datumAusText(text: string): Tag | null {
  const t = text.trim();
  if (t === "") return null;
  const iso = datumAus(t);
  if (iso) return iso;
  const m = /^(\d{1,2})\.(\d{1,2})\.(\d{4})$/.exec(t);
  return m ? tagOderNull(Number(m[3]), Number(m[2]), Number(m[1])) : null;
}

export function alsIso(d: Tag): string {
  return `${String(d.j).padStart(4, "0")}-${zwei(d.m)}-${zwei(d.t)}`;
}

export function alsDeutsch(d: Tag): string {
  return `${zwei(d.t)}.${zwei(d.m)}.${String(d.j).padStart(4, "0")}`;
}

function alsDate(d: Tag): Date {
  const x = new Date(Date.UTC(d.j, d.m - 1, d.t));
  x.setUTCFullYear(d.j);
  return x;
}

function ausDate(x: Date): Tag {
  return { j: x.getUTCFullYear(), m: x.getUTCMonth() + 1, t: x.getUTCDate() };
}

export function plusTage(d: Tag, tage: number): Tag {
  const x = alsDate(d);
  x.setUTCDate(x.getUTCDate() + tage);
  return ausDate(x);
}

/** Tage seit dem 1.1.1970 (zum Rechnen über Tage hinweg). */
export function tagIndex(d: Tag): number {
  return Math.round(alsDate(d).getTime() / 86_400_000);
}

export function vergleicheTage(a: Tag, b: Tag): number {
  return tagIndex(a) - tagIndex(b);
}

/** 1 = Montag … 7 = Sonntag. */
export function wochentagNummer(d: Tag): number {
  return ((alsDate(d).getUTCDay() + 6) % 7) + 1;
}

/** Jahr der ISO-Kalenderwoche. */
export function isoJahrVon(d: Tag): number {
  return plusTage(d, 4 - wochentagNummer(d)).j;
}

/** ISO-Kalenderwoche. */
export function kwVon(d: Tag): number {
  const donnerstag = plusTage(d, 4 - wochentagNummer(d));
  const jahresAnfang = { j: donnerstag.j, m: 1, t: 1 };
  const tagImJahr = tagIndex(donnerstag) - tagIndex(jahresAnfang) + 1;
  return Math.floor((tagImJahr - 1) / 7) + 1;
}

export interface Uhrzeit {
  h: number;
  min: number;
}

/** "14:05", "14.05", "9:30" (auch mit Sekunden) → Uhrzeit; sonst null (wie zeitAus). */
export function zeitAus(text: string): Uhrzeit | null {
  const t = text.trim();
  if (t === "") return null;
  const m = /^(\d{1,2})[:.](\d{2})(?:[:.](\d{2}))?$/.exec(t);
  if (!m) return null;
  const h = Number(m[1]);
  const min = Number(m[2]);
  if (h < 0 || h > 23 || min < 0 || min > 59) return null;
  return { h, min };
}

export function zeitText(z: Uhrzeit): string {
  return `${zwei(z.h)}:${zwei(z.min)}`;
}

/** Minuten von [von] bis [bis], über Mitternacht hinweg. */
export function minutenZwischen(von: string, bis: string): number | null {
  const a = zeitAus(von);
  const b = zeitAus(bis);
  if (!a || !b) return null;
  const diff = b.h * 60 + b.min - (a.h * 60 + a.min);
  return ((diff % 1440) + 1440) % 1440;
}

export const ausrueckenMin = (e: Einsatz) => minutenZwischen(e.alarmzeit, e.status3);
export const anfahrtMin = (e: Einsatz) => minutenZwischen(e.status3, e.status4);
export const gesamtMin = (e: Einsatz) => minutenZwischen(e.alarmzeit, e.ende);

export const datumWert = (e: Einsatz) => datumAus(e.datum);
export const jahrVon = (e: Einsatz) => datumWert(e)?.j ?? null;
export function wochenart(e: Einsatz): string | null {
  const d = datumWert(e);
  return d ? (kwVon(d) % 2 === 0 ? "Gerade" : "Ungerade") : null;
}

/** "12 h 30 min", "45 min". */
export function dauerText(minuten: number | null): string {
  if (minuten === null) return "–";
  const h = Math.floor(minuten / 60);
  const m = minuten % 60;
  if (h === 0) return `${m} min`;
  if (m === 0) return `${h} h`;
  return `${h} h ${m} min`;
}

/** 12.5 → "12,5"; 12.0 → "12". */
export function zahlDeutsch(x: number, nachkomma: number): string {
  const r = Number(x.toFixed(nachkomma));
  return String(r).replace(".", ",");
}

// ------------------------------------------------------------------ Sortieren und Nummern

export function sortierSchluessel(e: Einsatz): string {
  const z = zeitAus(e.alarmzeit);
  return `${e.datum.trim() === "" ? "0000-00-00" : e.datum} ${z ? zeitText(z) : "00:00"} ${String(e.erstellt).padStart(15, "0")}`;
}

function vergleiche(a: string, b: string): number {
  return a < b ? -1 : a > b ? 1 : 0;
}

/** Nach Datum und Alarmzeit sortiert (stabil). */
export function nachZeit(liste: Einsatz[], absteigend = false): Einsatz[] {
  const paare = liste.map((e) => [sortierSchluessel(e), e] as const);
  paare.sort((x, y) => (absteigend ? vergleiche(y[0], x[0]) : vergleiche(x[0], y[0])));
  return paare.map((p) => p[1]);
}

function plusEins(ziffern: string): string {
  const z = ziffern.split("");
  for (let i = z.length - 1; i >= 0; i--) {
    if (z[i] === "9") {
      z[i] = "0";
    } else {
      z[i] = String(Number(z[i]) + 1);
      return z.join("");
    }
  }
  return "1" + z.join("");
}

/** Vorschlag für die nächste Einsatznummer (wie naechsteEinsatznummer in der App). */
export function naechsteEinsatznummer(einsaetze: Einsatz[]): string {
  if (einsaetze.length === 0) return "1";
  const vorhanden = new Set(einsaetze.map((e) => e.nummer.trim()));
  let letzte: Einsatz | null = null;
  let letzterSchluessel = "";
  for (const e of einsaetze) {
    const s = sortierSchluessel(e);
    if (letzte === null || s > letzterSchluessel) {
      letzte = e;
      letzterSchluessel = s;
    }
  }
  const nummer = letzte?.nummer.trim() ?? "";
  const m = /^([\s\S]*?)(\d+)$/.exec(nummer);
  if (!m) return "";
  const praefix = m[1]!;
  const ziffern = m[2]!;
  let zahl = ziffern;
  for (let i = 0; i < 10_000; i++) {
    zahl = plusEins(zahl);
    const kandidat = praefix + zahl.padStart(ziffern.length, "0");
    if (!vorhanden.has(kandidat)) return kandidat;
  }
  return "";
}

/** Wichtige Angaben, die noch fehlen (wie fehlendeAngaben in der App). */
export function fehlendeAngaben(e: Einsatz): string[] {
  const f: string[] = [];
  if (e.alarmierung.trim() === "") f.push("Alarmierung");
  if (e.einsatzart.trim() === "") f.push("Einsatzart");
  if (e.status3.trim() === "") f.push("Status 3");
  if (e.status4.trim() === "") f.push("Status 4");
  if (e.ende.trim() === "") f.push("Einsatzende");
  if (e.ort.trim() === "") f.push("Ort");
  if (e.transport.trim() === "") f.push("Transport");
  if (gleichWie(e.transport, "Ja") && e.krankenhaus.trim() === "") f.push("Krankenhaus");
  if (e.stichwort.trim() === "") f.push("Stichwort");
  return f;
}

/** Schlüssel, an denen ein doppelter Einsatz erkannt wird (wie einsatzSchluessel). */
export function einsatzSchluessel(e: Einsatz): string[] {
  const s: string[] = [];
  const nummer = e.nummer.trim();
  if (nummer !== "") s.push(`n|${nummer}|${e.datum}`);
  const zeit = e.alarmzeit.trim();
  if (e.datum.trim() !== "" && zeit !== "") s.push(`z|${e.datum}|${zeit}`);
  return s;
}

// ------------------------------------------------------------------ Filter

export interface EinsatzFilter {
  von?: string;
  bis?: string;
  fahrzeug?: string;
  einsatzart?: string;
  stichwort?: string;
  ort?: string;
  alarmierung?: string;
  krankenhaus?: string;
  person?: string;
  nurUnvollstaendig?: boolean;
  nurMitNotiz?: boolean;
  /** Freitext: Nummer, Stichwort, Ort, Fahrzeuge, Krankenhaus, Besatzung (und Notiz/Adresse, falls sichtbar). */
  text?: string;
}

export function passt(f: EinsatzFilter, e: Einsatz, mitSensiblen: boolean): boolean {
  const leer = (s?: string) => s === undefined || s.trim() === "";
  if (!leer(f.von) && (e.datum.trim() === "" || e.datum < f.von!)) return false;
  if (!leer(f.bis) && (e.datum.trim() === "" || e.datum > f.bis!)) return false;
  if (!leer(f.fahrzeug) && ![e.eigenesFahrzeug, e.uebergabeFahrzeug, e.weiteresFahrzeug].some((w) => gleichWie(w, f.fahrzeug!)))
    return false;
  if (!leer(f.einsatzart) && !gleichWie(e.einsatzart, f.einsatzart!)) return false;
  if (!leer(f.stichwort) && !gleichWie(e.stichwort, f.stichwort!)) return false;
  if (!leer(f.ort) && !gleichWie(e.ort, f.ort!)) return false;
  if (!leer(f.alarmierung) && !gleichWie(e.alarmierung, f.alarmierung!)) return false;
  if (!leer(f.krankenhaus) && !gleichWie(e.krankenhaus, f.krankenhaus!)) return false;
  if (!leer(f.person) && !personen(e).some((p) => gleichWie(p, f.person!))) return false;
  if (f.nurUnvollstaendig && fehlendeAngaben(e).length === 0) return false;
  if (f.nurMitNotiz && e.notiz.trim() === "") return false;
  if (!leer(f.text)) {
    const felder = [
      e.nummer,
      e.stichwort,
      e.ort,
      e.eigenesFahrzeug,
      e.uebergabeFahrzeug,
      e.weiteresFahrzeug,
      e.krankenhaus,
      e.rth,
      e.alarmierung,
      e.einsatzart,
      ...personen(e),
    ];
    if (mitSensiblen) felder.push(e.adresse, e.notiz);
    const suche = f.text!.trim().toLowerCase();
    if (!felder.some((w) => w.toLowerCase().includes(suche))) return false;
  }
  return true;
}

export type Sortierung = "neueste" | "aelteste" | "nummer" | "dauer";

export function sortieren(liste: Einsatz[], s: Sortierung): Einsatz[] {
  switch (s) {
    case "neueste":
      return nachZeit(liste, true);
    case "aelteste":
      return nachZeit(liste);
    case "nummer":
      return liste
        .map((e) => ({ e, n: e.nummer.trim(), k: sortierSchluessel(e) }))
        .sort((a, b) => a.n.length - b.n.length || vergleiche(a.n, b.n) || vergleiche(a.k, b.k))
        .map((x) => x.e);
    case "dauer":
      return liste
        .map((e) => ({ e, d: gesamtMin(e) ?? -1, k: sortierSchluessel(e) }))
        .sort((a, b) => b.d - a.d || vergleiche(b.k, a.k))
        .map((x) => x.e);
  }
}

// ------------------------------------------------------------------ Statistik

export interface Zeile {
  kategorie: string;
  anzahl: number;
  /** Anteil in Prozent (eine Nachkommastelle) oder null ohne Bezugsgröße. */
  prozent: number | null;
  zusatz?: string;
}

function prozent(teil: number, ganzes: number): number | null {
  return ganzes <= 0 ? null : Math.round((teil / ganzes) * 1000) / 10;
}

function mittel(werte: number[]): number | null {
  if (werte.length === 0) return null;
  return Math.round((werte.reduce((a, b) => a + b, 0) / werte.length) * 10) / 10;
}

function festeKategorien(kategorien: readonly string[], werte: string[]): Zeile[] {
  const zaehler = new Map<string, number>(kategorien.map((k) => [k, 0]));
  for (const w of werte) if (zaehler.has(w)) zaehler.set(w, zaehler.get(w)! + 1);
  const summe = [...zaehler.values()].reduce((a, b) => a + b, 0);
  return kategorien.map((k) => ({ kategorie: k, anzahl: zaehler.get(k)!, prozent: prozent(zaehler.get(k)!, summe) }));
}

/** Häufigkeiten aller vorkommenden Werte, absteigend; bei Gleichstand Reihenfolge der Stammdaten. */
function rangliste(werte: string[], reihenfolge: string[]): Zeile[] {
  const zaehler = new Map<string, number>();
  for (const w of werte) {
    if (w.trim() === "") continue;
    zaehler.set(w, (zaehler.get(w) ?? 0) + 1);
  }
  const summe = [...zaehler.values()].reduce((a, b) => a + b, 0);
  const position = new Map<string, number>();
  reihenfolge.forEach((w, i) => {
    if (!position.has(w)) position.set(w, i);
  });
  return [...zaehler.entries()]
    .sort(
      (a, b) =>
        b[1] - a[1] ||
        (position.get(a[0]) ?? Number.MAX_SAFE_INTEGER) - (position.get(b[0]) ?? Number.MAX_SAFE_INTEGER) ||
        vergleiche(a[0].toLowerCase(), b[0].toLowerCase()),
    )
    .map(([k, n]) => ({ kategorie: k, anzahl: n, prozent: prozent(n, summe) }));
}

function indexDesMaximums(werte: number[]): number {
  let best = 0;
  for (let i = 0; i < werte.length; i++) if (werte[i]! > werte[best]!) best = i;
  return best;
}

export function qualifikationen(d: Daten): Map<string, string> {
  return new Map(d.besatzung.map((p) => [p.name, p.qualifikation]));
}

/** Alle Kennzahlen der Statistik-Reiter für eine Auswahl von Einsätzen (wie Statistik.auswerten). */
export function auswerten(einsaetze: Einsatz[], d: Daten) {
  const liste = einsaetze.filter((e) => e.nummer.trim() !== "");
  const quali = qualifikationen(d);

  const tage = new Array<number>(7).fill(0);
  const stunden = new Array<number>(24).fill(0);
  const matrix = Array.from({ length: 24 }, () => new Array<number>(7).fill(0));
  for (const e of liste) {
    const tag = datumWert(e);
    const z = zeitAus(e.alarmzeit);
    const wt = tag ? wochentagNummer(tag) : null;
    if (wt !== null) tage[wt - 1]!++;
    if (z) stunden[z.h]!++;
    if (wt !== null && z) matrix[z.h]![wt - 1]!++;
  }
  const summeTage = tage.reduce((a, b) => a + b, 0);
  const summeStunden = stunden.reduce((a, b) => a + b, 0);
  let spitze: { wochentag: string; stunde: number; anzahl: number } | null = null;
  for (let h = 0; h < 24; h++)
    for (let t = 0; t < 7; t++) {
      const n = matrix[h]![t]!;
      if (n > 0 && (spitze === null || n > spitze.anzahl)) spitze = { wochentag: WOCHENTAGE[t]!, stunde: h, anzahl: n };
    }

  // Besatzung: gemeinsame Einsätze je Person (jede Person einmal je Einsatz)
  const proPerson = new Map<string, number>();
  d.besatzung.forEach((p) => proPerson.set(p.name, 0));
  for (const e of liste) {
    for (const p of new Set(personen(e).filter((x) => x.trim() !== ""))) proPerson.set(p, (proPerson.get(p) ?? 0) + 1);
  }
  const reihenfolge = new Map(d.besatzung.map((p, i) => [p.name, i]));
  const besatzung = [...proPerson.entries()]
    .sort(
      (a, b) =>
        b[1] - a[1] ||
        (reihenfolge.get(a[0]) ?? Number.MAX_SAFE_INTEGER) - (reihenfolge.get(b[0]) ?? Number.MAX_SAFE_INTEGER) ||
        vergleiche(a[0].toLowerCase(), b[0].toLowerCase()),
    )
    .map(([name, n]) => {
      const q = quali.get(name);
      return {
        kategorie: name,
        anzahl: n,
        prozent: prozent(n, liste.length),
        zusatz: q === undefined ? "nicht mehr in der Besatzung" : q.trim() === "" ? "Qualifikation offen" : q,
      };
    });
  const qualiNennungen = liste.flatMap((e) => personen(e).map((p) => (p.trim() === "" ? "" : (quali.get(p) ?? ""))));
  const weitereQuali = [...new Set(qualiNennungen.filter((q) => q.trim() !== "" && !(AUSWAHL.qualifikation as readonly string[]).includes(q)))].sort();

  const katalog = d.stichworte;
  const mitStichwort = liste.filter((e) => e.stichwort.trim() !== "").length;
  const gruppeVon = new Map(katalog.map((s) => [s.stichwort, s.gruppe]));
  const stichworte = rangliste(
    liste.map((e) => e.stichwort),
    katalog.map((s) => s.stichwort),
  ).map((z) => ({ ...z, prozent: prozent(z.anzahl, mitStichwort), zusatz: gruppeVon.get(z.kategorie) ?? "" }));
  const themengruppen = rangliste(
    liste.filter((e) => e.stichwort.trim() !== "").map((e) => gruppeVon.get(e.stichwort)?.trim() || "Ohne Themengruppe"),
    [...new Set(katalog.map((s) => s.gruppe))],
  );
  const alarmierung = rangliste(
    liste.map((e) => e.alarmierung),
    d.listen.alarmierung,
  );

  return {
    anzahl: liste.length,
    mittel_ausruecken_min: mittel(liste.map(ausrueckenMin).filter((x): x is number => x !== null)),
    mittel_anfahrt_min: mittel(liste.map(anfahrtMin).filter((x): x is number => x !== null)),
    mittel_gesamt_min: mittel(liste.map(gesamtMin).filter((x): x is number => x !== null)),
    kilometer: Math.round(liste.reduce((s, e) => s + (e.kilometer ?? 0), 0) * 10) / 10,
    haeufigster_wochentag: summeTage === 0 ? null : WOCHENTAGE[indexDesMaximums(tage)]!,
    haeufigste_stunde: summeStunden === 0 ? null : indexDesMaximums(stunden),
    haeufigste_alarmierung: alarmierung[0]?.kategorie ?? null,
    spitze,
    uebersicht: {
      geschlecht: festeKategorien(
        AUSWAHL.geschlecht,
        liste.map((e) => e.geschlecht),
      ),
      altersgruppe: festeKategorien(
        AUSWAHL.altersgruppe,
        liste.map((e) => e.altersgruppe),
      ),
    },
    zeit: {
      wochentage: WOCHENTAGE.map((n, i) => ({ kategorie: n, anzahl: tage[i]!, prozent: prozent(tage[i]!, summeTage) })),
      stunden: stunden.map((n, h) => ({ kategorie: String(h), anzahl: n, prozent: prozent(n, summeStunden) })),
      wochenart: festeKategorien(
        ["Gerade", "Ungerade"],
        liste.map((e) => wochenart(e) ?? ""),
      ),
      matrix_stunde_wochentag: matrix,
    },
    einsatzarten: {
      einsatzart: festeKategorien(
        AUSWAHL.einsatzart,
        liste.map((e) => e.einsatzart),
      ),
      sonderrechte: festeKategorien(
        AUSWAHL.sonderrechte,
        liste.map((e) => e.sonderrechte),
      ),
      alarmierung,
    },
    orte_fahrzeuge: {
      eigenes_fahrzeug: rangliste(
        liste.map((e) => e.eigenesFahrzeug),
        d.listen.drk,
      ),
      hauptamtlich: rangliste(
        liste.flatMap((e) => [e.uebergabeFahrzeug, e.weiteresFahrzeug]),
        d.listen.hlr,
      ),
      orte: rangliste(
        liste.map((e) => e.ort),
        d.listen.orte,
      ),
    },
    besatzung: {
      personen: besatzung,
      qualifikationen: festeKategorien([...AUSWAHL.qualifikation, ...weitereQuali], qualiNennungen),
    },
    krankenhaeuser: {
      transport: festeKategorien(
        AUSWAHL.transport,
        liste.map((e) => e.transport),
      ),
      krankenhaeuser: rangliste(
        liste.map((e) => e.krankenhaus),
        d.listen.kliniken,
      ),
    },
    luftrettung: {
      mit_luftrettung: liste.filter((e) => e.rth.trim() !== "").length,
      rth: rangliste(
        liste.map((e) => e.rth),
        d.listen.rth,
      ),
    },
    stichworte: {
      mit_stichwort: mitStichwort,
      stichworte,
      themengruppen,
    },
  };
}

/** Reiter „Monate und Jahre“ (bezogen auf heute, wie Statistik.zeitvergleich). */
export function zeitvergleich(einsaetze: Einsatz[], heute: Tag) {
  const liste = einsaetze.filter((e) => e.nummer.trim() !== "");
  const jahr = heute.j;
  const isoJahr = isoJahrVon(heute);
  const monateJahr = new Array<number>(12).fill(0);
  const monateVorjahr = new Array<number>(12).fill(0);
  const kwJahr = new Array<number>(53).fill(0);
  const kwVorjahr = new Array<number>(53).fill(0);
  const jahre = new Map<number, Einsatz[]>();
  for (const e of liste) {
    const d = datumWert(e);
    if (!d) continue;
    if (d.j === jahr) monateJahr[d.m - 1]!++;
    else if (d.j === jahr - 1) monateVorjahr[d.m - 1]!++;
    const iso = isoJahrVon(d);
    const kw = kwVon(d);
    if (iso === isoJahr) kwJahr[kw - 1]!++;
    else if (iso === isoJahr - 1) kwVorjahr[kw - 1]!++;
    jahre.set(d.j, [...(jahre.get(d.j) ?? []), e]);
  }
  return {
    jahr,
    monate_jahr: Object.fromEntries(MONATE.map((m, i) => [m, monateJahr[i]!])),
    monate_vorjahr: Object.fromEntries(MONATE.map((m, i) => [m, monateVorjahr[i]!])),
    iso_jahr: isoJahr,
    aktuelle_kw: kwVon(heute),
    kw_jahr: kwJahr,
    kw_vorjahr: kwVorjahr,
    jahre: [...jahre.entries()]
      .sort((a, b) => b[0] - a[0])
      .map(([j, es]) => ({
        jahr: j,
        anzahl: es.length,
        mittel_gesamt_min: mittel(es.map(gesamtMin).filter((x): x is number => x !== null)),
        kilometer: Math.round(es.reduce((s, e) => s + (e.kilometer ?? 0), 0) * 10) / 10,
      })),
  };
}

/** Vergleich mit dem Vorjahr: im laufenden Jahr bis heute gegen dieselben Tage im Vorjahr. */
export function vorjahresvergleich(einsaetze: Einsatz[], jahr: number, heute: Tag) {
  const stichtag = jahr === heute.j ? heute : null;
  const imZeitraum = (d: Tag) => stichtag === null || d.m < stichtag.m || (d.m === stichtag.m && d.t <= stichtag.t);
  const jetzt: Einsatz[] = [];
  const vorher: Einsatz[] = [];
  for (const e of einsaetze) {
    if (e.nummer.trim() === "") continue;
    const d = datumWert(e);
    if (!d) continue;
    if (d.j === jahr && imZeitraum(d)) jetzt.push(e);
    else if (d.j === jahr - 1 && imZeitraum(d)) vorher.push(e);
  }
  const m = (l: Einsatz[], f: (e: Einsatz) => number | null) => mittel(l.map(f).filter((x): x is number => x !== null));
  const km = (l: Einsatz[]) => Math.round(l.reduce((s, e) => s + (e.kilometer ?? 0), 0) * 10) / 10;
  return {
    jahr,
    bis: stichtag ? alsDeutsch(stichtag) : "31.12.",
    einsaetze: { jahr: jetzt.length, vorjahr: vorher.length },
    mittel_ausruecken_min: { jahr: m(jetzt, ausrueckenMin), vorjahr: m(vorher, ausrueckenMin) },
    mittel_anfahrt_min: { jahr: m(jetzt, anfahrtMin), vorjahr: m(vorher, anfahrtMin) },
    mittel_gesamt_min: { jahr: m(jetzt, gesamtMin), vorjahr: m(vorher, gesamtMin) },
    kilometer: { jahr: km(jetzt), vorjahr: km(vorher) },
  };
}

/** Bestwerte (wie bestwerte in der App). */
export function bestwerte(einsaetze: Einsatz[]): { titel: string; wert: string; detail: string }[] {
  const liste = nachZeit(
    einsaetze.filter((e) => e.nummer.trim() !== ""),
    true,
  );
  if (liste.length === 0) return [];
  const bezug = (e: Einsatz) => {
    const d = datumWert(e);
    return `Einsatz ${e.nummer.trim()}${d ? `, ${alsDeutsch(d)}` : ""}`;
  };
  // Bei Gleichstand zählt der neueste (erster in der absteigenden Liste).
  const minBy = (f: (e: Einsatz) => number | null) => {
    let best: Einsatz | null = null;
    let wert = 0;
    for (const e of liste) {
      const w = f(e);
      if (w !== null && (best === null || w < wert)) {
        best = e;
        wert = w;
      }
    }
    return best ? { e: best, w: wert } : null;
  };
  const maxBy = (f: (e: Einsatz) => number | null) => {
    const r = minBy((e) => {
      const w = f(e);
      return w === null ? null : -w;
    });
    return r ? { e: r.e, w: -r.w } : null;
  };
  const ergebnis: { titel: string; wert: string; detail: string }[] = [];
  const a = minBy(ausrueckenMin);
  if (a) ergebnis.push({ titel: "Schnellstes Ausrücken", wert: `${a.w} min`, detail: bezug(a.e) });
  const b = minBy(anfahrtMin);
  if (b) ergebnis.push({ titel: "Schnellste Anfahrt", wert: `${b.w} min`, detail: bezug(b.e) });
  const c = maxBy(gesamtMin);
  if (c) ergebnis.push({ titel: "Längster Einsatz", wert: dauerText(c.w), detail: bezug(c.e) });
  const k = maxBy((e) => (e.kilometer !== null && e.kilometer > 0 ? e.kilometer : null));
  if (k) ergebnis.push({ titel: "Weiteste Anfahrt", wert: `${zahlDeutsch(k.w, 1)} km`, detail: bezug(k.e) });

  const jeTag = new Map<string, number>();
  const jeMonat = new Map<number, number>();
  for (const e of liste) {
    const d = datumWert(e);
    if (!d) continue;
    jeTag.set(alsIso(d), (jeTag.get(alsIso(d)) ?? 0) + 1);
    jeMonat.set(d.j * 100 + d.m, (jeMonat.get(d.j * 100 + d.m) ?? 0) + 1);
  }
  let besterTag: [string, number] | null = null;
  for (const [t, n] of jeTag) if (besterTag === null || n > besterTag[1] || (n === besterTag[1] && t > besterTag[0])) besterTag = [t, n];
  if (besterTag && besterTag[1] > 1) {
    const d = datumAus(besterTag[0])!;
    ergebnis.push({
      titel: "Meiste Einsätze an einem Tag",
      wert: `${besterTag[1]} Einsätze`,
      detail: `${WOCHENTAGE[wochentagNummer(d) - 1]}, ${alsDeutsch(d)}`,
    });
  }
  let besterMonat: [number, number] | null = null;
  for (const [s, n] of jeMonat) if (besterMonat === null || n > besterMonat[1] || (n === besterMonat[1] && s > besterMonat[0])) besterMonat = [s, n];
  if (besterMonat) {
    const [s, n] = besterMonat;
    ergebnis.push({
      titel: "Meiste Einsätze in einem Monat",
      wert: n === 1 ? "1 Einsatz" : `${n} Einsätze`,
      detail: `${MONATE[(s % 100) - 1]} ${Math.floor(s / 100)}`,
    });
  }
  const sortiert = [...jeTag.keys()].sort().map((t) => datumAus(t)!);
  if (sortiert.length > 0) {
    let best = { von: sortiert[0]!, bis: sortiert[0]!, laenge: 1 };
    let start = sortiert[0]!;
    let laenge = 1;
    for (let i = 1; i < sortiert.length; i++) {
      if (tagIndex(sortiert[i - 1]!) + 1 === tagIndex(sortiert[i]!)) laenge++;
      else {
        start = sortiert[i]!;
        laenge = 1;
      }
      if (laenge >= best.laenge) best = { von: start, bis: sortiert[i]!, laenge };
    }
    if (best.laenge > 1)
      ergebnis.push({
        titel: "Längste Serie",
        wert: `${best.laenge} Tage in Folge`,
        detail: `${alsDeutsch(best.von)} – ${alsDeutsch(best.bis)}`,
      });
  }
  return ergebnis;
}

// ------------------------------------------------------------------ Dienste

export interface Zeitpunkt {
  tag: Tag;
  zeit: Uhrzeit;
}

/** "2026-12-05T18:00" (auch mit Leerzeichen oder Sekunden) → Zeitpunkt (wie zeitpunktAus). */
export function zeitpunktAus(text: string): Zeitpunkt | null {
  const m = /^(\d{4}-\d{2}-\d{2})[T ](\d{1,2}:\d{2})/.exec(text.trim());
  if (!m) return null;
  const tag = datumAus(m[1]!);
  const zeit = zeitAus(m[2]!);
  return tag && zeit ? { tag, zeit } : null;
}

export function zeitpunktIso(z: Zeitpunkt): string {
  return `${alsIso(z.tag)}T${zeitText(z.zeit)}`;
}

export function minutenIndex(z: Zeitpunkt): number {
  return tagIndex(z.tag) * 1440 + z.zeit.h * 60 + z.zeit.min;
}

export function alarmZeitpunkt(e: Einsatz): Zeitpunkt | null {
  const tag = datumWert(e);
  const zeit = zeitAus(e.alarmzeit);
  return tag && zeit ? { tag, zeit } : null;
}

export const dienstLaeuft = (d: Dienst) => d.ende.trim() === "";

export function laufenderDienst(d: Daten): Dienst | null {
  const laufend = d.dienste.filter(dienstLaeuft);
  return laufend[laufend.length - 1] ?? null;
}

export function dienstDauerMin(d: Dienst, jetzt: Zeitpunkt): number | null {
  const a = zeitpunktAus(d.beginn);
  const b = dienstLaeuft(d) ? jetzt : zeitpunktAus(d.ende);
  if (!a || !b) return null;
  const diff = minutenIndex(b) - minutenIndex(a);
  return diff < 0 ? null : diff;
}

export function dienstUmfasst(d: Dienst, e: Einsatz, jetzt: Zeitpunkt): boolean {
  const t = alarmZeitpunkt(e);
  const a = zeitpunktAus(d.beginn);
  const b = dienstLaeuft(d) ? jetzt : zeitpunktAus(d.ende);
  if (!t || !a || !b) return false;
  const x = minutenIndex(t);
  return x >= minutenIndex(a) && x <= minutenIndex(b);
}

/** Auswertung der Dienste eines Jahres (oder aller Jahre bei null), wie dienstAuswertung. */
export function dienstAuswertung(daten: Daten, jahr: number | null, jetzt: Zeitpunkt) {
  const dienste = daten.dienste.filter((d) => {
    const b = zeitpunktAus(d.beginn);
    return b !== null && (jahr === null || b.tag.j === jahr);
  });
  const einsaetze = daten.einsaetze.filter((e) => e.nummer.trim() !== "" && (jahr === null || jahrVon(e) === jahr));
  const dauern = dienste.map((d) => dienstDauerMin(d, jetzt)).filter((x): x is number => x !== null);
  const summe = dauern.reduce((a, b) => a + b, 0);
  const imDienst = einsaetze.filter((e) => dienste.some((d) => dienstUmfasst(d, e, jetzt))).length;
  const jeMonat = new Array<number>(12).fill(0);
  if (jahr !== null)
    for (const d of dienste) {
      const b = zeitpunktAus(d.beginn)!;
      jeMonat[b.tag.m - 1]! += dienstDauerMin(d, jetzt) ?? 0;
    }
  return {
    anzahl: dienste.length,
    stunden: Math.round((summe / 60) * 10) / 10,
    mittlere_dauer: dauern.length === 0 ? null : dauerText(Math.floor(summe / dauern.length)),
    laengster: dauern.length === 0 ? null : dauerText(Math.max(...dauern)),
    einsaetze_im_dienst: imDienst,
    einsaetze_ausserhalb: einsaetze.length - imDienst,
    einsaetze_je_24h: summe <= 0 ? null : Math.round(((imDienst * 1440) / summe) * 100) / 100,
    ...(jahr !== null
      ? { stunden_je_monat: Object.fromEntries(MONATE.map((m, i) => [m, Math.round((jeMonat[i]! / 60) * 10) / 10])) }
      : {}),
  };
}

// ------------------------------------------------------------------ Daten-Check

export type Stammfeld = ListenSchluessel | "stichwort" | "besatzung";
export const STAMMFELDER: Stammfeld[] = [...LISTEN, "stichwort", "besatzung"];
export const STAMMFELD_TITEL: Record<Stammfeld, string> = {
  ...LISTEN_TITEL,
  stichwort: "Stichwörter",
  besatzung: "Besatzung",
};

export function stammfeldWerte(feld: Stammfeld, e: Einsatz): string[] {
  if (feld === "stichwort") return [e.stichwort];
  if (feld === "besatzung") return personen(e);
  return listenWerte(feld, e);
}

export function stammfeldBekannt(feld: Stammfeld, d: Daten): string[] {
  if (feld === "stichwort") return d.stichworte.map((s) => s.stichwort);
  if (feld === "besatzung") return d.besatzung.map((p) => p.name);
  return d.listen[feld];
}

/** Prüft alle Einsätze wie der Daten-Check der App. */
export function datenPruefen(d: Daten, heute: Tag) {
  const liste = nachZeit(d.einsaetze, true);

  // Doppelte: Einsätze, die sich einen Schlüssel teilen, bilden eine Gruppe.
  const gruppeVon = new Map<string, number>();
  const gruppen: Einsatz[][] = [];
  for (const e of liste) {
    const schluessel = einsatzSchluessel(e);
    let g: number | undefined;
    for (const s of schluessel) {
      g = gruppeVon.get(s);
      if (g !== undefined) break;
    }
    const index = g ?? gruppen.push([]) - 1;
    gruppen[index]!.push(e);
    for (const s of schluessel) if (!gruppeVon.has(s)) gruppeVon.set(s, index);
  }
  const doppelte = gruppen
    .filter((g) => g.length > 1)
    .map((g) => [...g].sort((a, b) => fehlendeAngaben(a).length - fehlendeAngaben(b).length || b.geaendert - a.geaendert));

  const zeiten: { einsatz: Einsatz; grund: string }[] = [];
  for (const e of liste) {
    const gruende: string[] = [];
    const pruefe = (von: string, bis: string, vorText: string, langText: string, lang: number) => {
      const m = minutenZwischen(von, bis);
      if (m === null) return;
      if (m > 12 * 60) gruende.push(vorText);
      else if (m > lang) gruende.push(`${langText} (${dauerText(m)})`);
    };
    pruefe(e.alarmzeit, e.status3, "Status 3 vor der Alarmzeit?", "Status 3 sehr spät nach dem Alarm", 120);
    pruefe(e.status3, e.status4, "Status 4 vor Status 3?", "Sehr lange Anfahrt", 180);
    if (e.status4.trim() !== "") pruefe(e.status4, e.ende, "Einsatzende vor Status 4?", "Sehr lange vor Ort", 8 * 60);
    else pruefe(e.alarmzeit, e.ende, "Einsatzende vor der Alarmzeit?", "Sehr langer Einsatz", 10 * 60);
    if (gruende.length > 0) zeiten.push({ einsatz: e, grund: gruende.join(" · ") });
  }

  const datum: { einsatz: Einsatz; grund: string }[] = [];
  for (const e of liste) {
    const w = datumWert(e);
    if (e.datum.trim() === "") datum.push({ einsatz: e, grund: "Kein Datum" });
    else if (!w) datum.push({ einsatz: e, grund: `Ungültiges Datum „${e.datum}“` });
    else if (vergleicheTage(w, heute) > 0) datum.push({ einsatz: e, grund: `Datum in der Zukunft (${alsDeutsch(w)})` });
  }

  const gestern = alsIso(plusTage(heute, -1));
  const unvollstaendig = liste.filter((e) => e.datum.trim() !== "" && e.datum <= gestern && fehlendeAngaben(e).length > 0);

  const schreibweisen: { feld: Stammfeld; von: string; nach: string; anzahl: number }[] = [];
  const unbekannt: { feld: Stammfeld; werte: string[] }[] = [];
  for (const feld of STAMMFELDER) {
    const bekannt = stammfeldBekannt(feld, d);
    const genau = new Set(bekannt);
    const ohneGross = new Map<string, string>();
    for (const b of bekannt) ohneGross.set(b.trim().toLowerCase(), b); // wie associateBy: der letzte gewinnt
    const zaehler = new Map<string, number>();
    for (const e of liste) for (const w of stammfeldWerte(feld, e)) if (w.trim() !== "") zaehler.set(w, (zaehler.get(w) ?? 0) + 1);
    const fremd: string[] = [];
    for (const [wert, n] of zaehler) {
      if (genau.has(wert)) continue;
      const treffer = ohneGross.get(wert.trim().toLowerCase());
      if (treffer !== undefined) schreibweisen.push({ feld, von: wert, nach: treffer, anzahl: n });
      else if (!fremd.some((f) => gleichWie(f, wert))) fremd.push(wert.trim());
    }
    if (fremd.length > 0 && feld !== "besatzung")
      unbekannt.push({ feld, werte: fremd.sort((a, b) => vergleiche(a.toLowerCase(), b.toLowerCase())) });
  }
  return { doppelte, zeiten, datum, unvollstaendig, schreibweisen, unbekannt };
}

// ------------------------------------------------------------------ Vorlagen und Vorbelegung

/** Füllt den Einsatz mit der Vorlage: Was die Vorlage hat, wird eingetragen (wie Vorlage.anwenden). */
export function vorlageAnwenden(v: Einsatz, e: Einsatz): Einsatz {
  const w = (neu: string, alt: string) => (neu.trim() === "" ? alt : neu.trim());
  const mitBesatzung = personen(v).some((p) => p.trim() !== "");
  return {
    ...e,
    alarmierung: w(v.alarmierung, e.alarmierung),
    einsatzart: w(v.einsatzart, e.einsatzart),
    sonderrechte: w(v.sonderrechte, e.sonderrechte),
    eigenesFahrzeug: w(v.eigenesFahrzeug, e.eigenesFahrzeug),
    uebergabeFahrzeug: w(v.uebergabeFahrzeug, e.uebergabeFahrzeug),
    weiteresFahrzeug: w(v.weiteresFahrzeug, e.weiteresFahrzeug),
    ort: w(v.ort, e.ort),
    person1: mitBesatzung ? v.person1 : e.person1,
    person2: mitBesatzung ? v.person2 : e.person2,
    person3: mitBesatzung ? v.person3 : e.person3,
    person4: mitBesatzung ? v.person4 : e.person4,
    transport: w(v.transport, e.transport),
    krankenhaus: w(v.krankenhaus, e.krankenhaus),
    rth: w(v.rth, e.rth),
    stichwort: w(v.stichwort, e.stichwort),
  };
}

/**
 * Vorbelegung eines neuen Einsatzes: Läuft ein Dienst, kommen Besatzung und Fahrzeug aus dem
 * Dienst; sonst das Fahrzeug des letzten Einsatzes (wie vorbelegung mit „Besatzung merken“).
 */
export function vorbelegung(d: Daten): { personen: string[]; fahrzeug: string } {
  let zuletzt: Einsatz | null = null;
  let schluessel = "";
  for (const e of d.einsaetze) {
    const s = sortierSchluessel(e);
    if (zuletzt === null || s > schluessel) {
      zuletzt = e;
      schluessel = s;
    }
  }
  const fahrzeugZuletzt = zuletzt?.eigenesFahrzeug ?? "";
  const dienst = laufenderDienst(d);
  if (dienst) {
    return {
      personen: dienst.besatzung.filter((p) => p.trim() !== "").slice(0, 4),
      fahrzeug: dienst.fahrzeug.trim() === "" ? fahrzeugZuletzt : dienst.fahrzeug,
    };
  }
  return { personen: [], fahrzeug: fahrzeugZuletzt };
}

// ------------------------------------------------------------------ Zeitzone

/** Ist das eine Zeitzone, die der Server kennt (z. B. "Europe/Berlin")? */
export function gueltigeZeitzone(x: unknown): string | null {
  if (typeof x !== "string" || x.length > 64 || !/^[A-Za-z0-9_+\-/]+$/.test(x)) return null;
  try {
    new Intl.DateTimeFormat("de-DE", { timeZone: x });
    return x;
  } catch {
    return null;
  }
}

/** Jetzt (auf die Minute) als Ortszeit in [zeitzone]. */
export function jetztIn(zeitzone: string, ms = Date.now()): Zeitpunkt {
  const f = new Intl.DateTimeFormat("en-CA", {
    timeZone: zeitzone,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  });
  const t: Record<string, number> = {};
  for (const p of f.formatToParts(new Date(ms))) if (p.type !== "literal") t[p.type] = Number(p.value);
  return { tag: { j: t.year!, m: t.month!, t: t.day! }, zeit: { h: (t.hour ?? 0) % 24, min: t.minute ?? 0 } };
}
