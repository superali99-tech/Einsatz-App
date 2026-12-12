/** Kleine Hilfen: Zufall, Prüfsummen, Token-Format, JSON-Antworten. */

export function zufall(anzahl: number): Uint8Array {
  return crypto.getRandomValues(new Uint8Array(anzahl));
}

export function base64url(b: Uint8Array): string {
  let s = "";
  for (const x of b) s += String.fromCharCode(x);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

const BASE32 = "abcdefghijklmnopqrstuvwxyz234567";

/** Zufällige Kontonummer: 26 Zeichen a–z, 2–7 (130 Bit). */
export function neueKontoId(): string {
  const b = zufall(26);
  let s = "";
  for (const x of b) s += BASE32[x & 31];
  return s;
}

export async function sha256(text: string): Promise<string> {
  const h = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return [...new Uint8Array(h)].map((x) => x.toString(16).padStart(2, "0")).join("");
}

/** Vergleich in konstanter Zeit (gegen Zeitmessungs-Angriffe). */
export function gleich(a: string, b: string): boolean {
  const x = new TextEncoder().encode(a);
  const y = new TextEncoder().encode(b);
  if (x.length !== y.length) return false;
  return crypto.subtle.timingSafeEqual(x, y);
}

/** App-Zugang: "ea_<konto>_<geheimnis>". */
const TOKEN = /^ea_([a-z2-7]{26})_([A-Za-z0-9_-]{43})$/;

export function neuesGeheimnis(): string {
  return base64url(zufall(32));
}

export function appToken(konto: string, geheimnis: string): string {
  return `ea_${konto}_${geheimnis}`;
}

export function tokenLesen(kopf: string | null): { konto: string; geheimnis: string } | null {
  const m = /^Bearer\s+(\S+)$/i.exec(kopf?.trim() ?? "");
  const t = m ? TOKEN.exec(m[1]!) : null;
  return t ? { konto: t[1]!, geheimnis: t[2]! } : null;
}

export function json(daten: unknown, status = 200, kopf: HeadersInit = {}): Response {
  const h = new Headers(kopf);
  h.set("content-type", "application/json; charset=utf-8");
  h.set("cache-control", "no-store");
  return new Response(JSON.stringify(daten), { status, headers: h });
}

/** Fehlerantwort für die App: {"fehler": "<code>", "meldung": "<Text für Menschen>"}. */
export function fehler(status: number, code: string, meldung: string, kopf: HeadersInit = {}): Response {
  return json({ fehler: code, meldung }, status, kopf);
}

/** Liest einen JSON-Körper mit Größenbegrenzung. */
export async function jsonKoerper(request: Request, hoechstens: number): Promise<unknown> {
  const laenge = Number(request.headers.get("content-length") ?? "0");
  if (laenge > hoechstens) throw new Error("zu_gross");
  const text = await request.text();
  if (text.length > hoechstens) throw new Error("zu_gross");
  return JSON.parse(text);
}

/** IP-Adresse des Aufrufers, nur als Prüfsumme (für die Bremse gegen Durchprobieren). */
export async function quelleVon(request: Request): Promise<string> {
  const ip = request.headers.get("cf-connecting-ip") ?? "unbekannt";
  return (await sha256(`einsatz-app:${ip}`)).slice(0, 32);
}
