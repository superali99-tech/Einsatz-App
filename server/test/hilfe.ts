import { SELF } from "cloudflare:test";

export const BASIS = "https://einsatz.example";
export const SCHLUESSEL = "test-schluessel-1234";

let ip = 1;
/** Jede Anfrage-Gruppe bekommt eine eigene (erfundene) IP-Adresse, damit die Bremse nicht greift. */
export function neueIp(): string {
  ip++;
  return `192.0.2.${ip % 250}`;
}

export async function anfrage(pfad: string, init: RequestInit & { token?: string; ip?: string } = {}): Promise<Response> {
  const h = new Headers(init.headers);
  if (init.token) h.set("authorization", `Bearer ${init.token}`);
  h.set("cf-connecting-ip", init.ip ?? "192.0.2.1");
  return SELF.fetch(`${BASIS}${pfad}`, { ...init, headers: h, redirect: "manual" });
}

export async function jsonAnfrage<T = Record<string, unknown>>(
  pfad: string,
  methode: string,
  body?: unknown,
  token?: string,
): Promise<{ status: number; daten: T }> {
  const r = await anfrage(pfad, {
    method: methode,
    token,
    headers: { "content-type": "application/json" },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  return { status: r.status, daten: (await r.json()) as T };
}

/** Legt ein Konto an und gibt den App-Zugang zurück. */
export async function neuesKonto(): Promise<{ konto: string; token: string }> {
  const r = await jsonAnfrage<{ konto: string; token: string }>("/api/v1/konten", "POST", {
    schluessel: SCHLUESSEL,
    zeitzone: "Europe/Berlin",
  });
  if (r.status !== 201) throw new Error(`Konto anlegen: ${r.status} ${JSON.stringify(r.daten)}`);
  return r.daten;
}

export interface Datensatz {
  schluessel: string;
  daten: Record<string, unknown> | null;
  geaendert: number;
  version: number;
  geloescht: number;
}

export interface AbgleichAntwort {
  stand: number;
  vollstaendig: boolean;
  mehr: boolean;
  datensaetze: Datensatz[];
  angenommen: { schluessel: string; version: number }[];
  abgelehnt: { schluessel: string; grund: string }[];
}

export async function abgleich(token: string, stand: number, aenderungen: unknown[] = []): Promise<AbgleichAntwort> {
  const r = await jsonAnfrage<AbgleichAntwort>("/api/v1/abgleich", "POST", { stand, aenderungen }, token);
  if (r.status !== 200) throw new Error(`Abgleich: ${r.status} ${JSON.stringify(r.daten)}`);
  return r.daten;
}

export function einsatz(id: string, felder: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    id,
    nummer: "1",
    datum: "2026-12-05",
    alarmzeit: "14:00",
    status3: "14:03",
    status4: "14:10",
    ende: "14:50",
    alarmierung: "Pager",
    einsatzart: "Internistisch",
    sonderrechte: "Ja",
    geschlecht: "weiblich",
    altersgruppe: "Erwachsen",
    eigenesFahrzeug: "RTW 1",
    uebergabeFahrzeug: "",
    weiteresFahrzeug: "",
    ort: "Musterstadt",
    adresse: "Hauptstraße 1",
    person1: "Anna Beispiel",
    person2: "Ben Muster",
    person3: "",
    person4: "",
    transport: "Ja",
    krankenhaus: "Klinikum Beispielhausen",
    rth: "",
    stichwort: "Atemnot",
    notiz: "Treppenhaus eng",
    erstellt: 1_765_000_000_000,
    geaendert: 1_765_000_000_000,
    ...felder,
  };
}

function base64url(b: Uint8Array): string {
  let s = "";
  for (const x of b) s += String.fromCharCode(x);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

/** Kompletter OAuth-Ablauf wie bei ChatGPT/Claude: Registrieren, Kopplungscode, Token holen. */
export async function kiVerbinden(
  appToken: string,
  optionen: { schreiben?: boolean; name?: string } = {},
): Promise<{ zugang: string; erneuern: string; clientId: string }> {
  const ip = neueIp();
  const redirect = "https://ki.example/callback";
  const reg = await anfrage("/oauth/register", {
    method: "POST",
    ip,
    headers: { "content-type": "application/json" },
    body: JSON.stringify({
      redirect_uris: [redirect],
      client_name: optionen.name ?? "Test-KI",
      token_endpoint_auth_method: "none",
      grant_types: ["authorization_code", "refresh_token"],
      response_types: ["code"],
    }),
  });
  if (reg.status !== 201) throw new Error(`Registrierung: ${reg.status} ${await reg.text()}`);
  const clientId = ((await reg.json()) as { client_id: string }).client_id;

  const pruefer = base64url(crypto.getRandomValues(new Uint8Array(32)));
  const herausforderung = base64url(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(pruefer))));
  const q = new URLSearchParams({
    response_type: "code",
    client_id: clientId,
    redirect_uri: redirect,
    scope: "einsaetze:lesen einsaetze:schreiben",
    state: "zustand-123",
    code_challenge: herausforderung,
    code_challenge_method: "S256",
    resource: `${BASIS}/mcp`,
  });
  const seite = await anfrage(`/authorize?${q}`, { ip });
  if (seite.status !== 200) throw new Error(`Zustimmungsseite: ${seite.status} ${await seite.text()}`);
  const text = await seite.text();
  const handle = /name="handle" value="([^"]+)"/.exec(text)![1]!;
  const keks = seite.headers
    .getSetCookie()
    .map((c) => c.split(";")[0])
    .join("; ");

  const code = await jsonAnfrage<{ code: string }>("/api/v1/ki/kopplungscode", "POST", {}, appToken);
  if (code.status !== 200) throw new Error(`Kopplungscode: ${code.status}`);

  const form = new URLSearchParams({ handle, code: code.daten.code, aktion: "erlauben" });
  if (optionen.schreiben !== false) form.set("schreiben", "1");
  const zustimmung = await anfrage("/authorize", {
    method: "POST",
    ip,
    headers: { "content-type": "application/x-www-form-urlencoded", cookie: keks },
    body: form.toString(),
  });
  if (zustimmung.status !== 302) throw new Error(`Zustimmung: ${zustimmung.status} ${await zustimmung.text()}`);
  const ziel = new URL(zustimmung.headers.get("location")!);
  if (ziel.searchParams.get("state") !== "zustand-123") throw new Error("state fehlt");

  const token = await anfrage("/oauth/token", {
    method: "POST",
    ip,
    headers: { "content-type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "authorization_code",
      code: ziel.searchParams.get("code")!,
      redirect_uri: redirect,
      client_id: clientId,
      code_verifier: pruefer,
      resource: `${BASIS}/mcp`,
    }).toString(),
  });
  if (token.status !== 200) throw new Error(`Token: ${token.status} ${await token.text()}`);
  const t = (await token.json()) as { access_token: string; refresh_token: string };
  return { zugang: t.access_token, erneuern: t.refresh_token, clientId };
}

let rpcId = 0;
/** Eine MCP-Anfrage (JSON-RPC über Streamable HTTP). */
export async function mcp(zugang: string, methode: string, params: Record<string, unknown> = {}): Promise<{ status: number; antwort: any }> {
  const r = await anfrage("/mcp", {
    method: "POST",
    token: zugang,
    headers: {
      "content-type": "application/json",
      accept: "application/json, text/event-stream",
      "mcp-protocol-version": "2025-11-25",
    },
    body: JSON.stringify({ jsonrpc: "2.0", id: ++rpcId, method: methode, params }),
  });
  const text = await r.text();
  return { status: r.status, antwort: text ? JSON.parse(text) : null };
}

/** Ruft ein MCP-Werkzeug auf und gibt den (JSON-)Inhalt zurück. */
export async function werkzeug(zugang: string, name: string, args: Record<string, unknown> = {}): Promise<{ fehler: boolean; daten: any; text: string }> {
  const r = await mcp(zugang, "tools/call", { name, arguments: args });
  if (r.status !== 200 || r.antwort.error) throw new Error(`Werkzeug ${name}: ${r.status} ${JSON.stringify(r.antwort)}`);
  const text = r.antwort.result.content[0].text as string;
  let daten: unknown = null;
  try {
    daten = JSON.parse(text);
  } catch {
    daten = null;
  }
  return { fehler: r.antwort.result.isError === true, daten, text };
}
