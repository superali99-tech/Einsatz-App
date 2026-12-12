/**
 * Einsatz-App Server (Cloudflare Worker).
 *
 *  /                         Startseite mit der MCP-Adresse
 *  /mcp                      MCP-Server für KI-Assistenten (OAuth-geschützt)
 *  /authorize                KI verbinden: Kopplungscode aus der App eingeben (OAuth-Zustimmung)
 *  /oauth/token, /oauth/register, /.well-known/…   OAuth (workers-oauth-provider)
 *  /api/v1/…                 Schnittstelle für die App (Konto, Abgleich, KI-Verbindungen)
 *
 * Der Worker selbst bleibt schlank (im kostenlosen Tarif nur 10 ms Rechenzeit je Aufruf); die
 * eigentliche Arbeit machen die Durable Objects „Konto“ (je Konto eins) und „Verzeichnis“.
 */
import {
  AuthorizationError,
  type OAuthHelpers,
  OAuthProvider,
  type OAuthProviderOptions,
  type OAuthResourceContext,
  getOAuthApi,
} from "@cloudflare/workers-oauth-provider";
import { SERVER_VERSION } from "./ki";
import { Konto } from "./konto";
import { gueltigeZeitzone } from "./logik";
import { fehlerSeite, html, koppelSeite, startseite } from "./seiten";
import { jurisdiktion, kontoVon, verzeichnisVon, type KiProps, type Umgebung } from "./umgebung";
import { Verzeichnis } from "./verzeichnis";
import { appToken, fehler, gleich, json, jsonKoerper, neueKontoId, neuesGeheimnis, quelleVon, sha256, tokenLesen } from "./werkzeug";

// Nur Handler exportieren (Worker und Durable Objects): workerd lehnt andere Exporte des
// Hauptmoduls ab („Incorrect type for map entry“) – die Tests in vitest merken das nicht.
export { Konto, Verzeichnis };

const LESEN = "einsaetze:lesen";
const SCHREIBEN = "einsaetze:schreiben";
const RECHTE = [LESEN, SCHREIBEN];

const verzeichnis = verzeichnisVon;
const konto = kontoVon;

// ------------------------------------------------------------------ MCP (nach erfolgreicher Anmeldung)

const mcpHandler = {
  async fetch(request: Request, env: Umgebung, ctx: OAuthResourceContext<KiProps>): Promise<Response> {
    const props = ctx.props;
    if (!props?.konto || !ctx.auth.scope.includes(LESEN)) return fehler(403, "keine_rechte", "Dieser Zugang darf nichts lesen.");
    // Nur bekannte Kopfzeilen weitergeben; den KI-Zugang setzt allein der Worker.
    const kopf = new Headers();
    for (const h of ["content-type", "accept", "mcp-protocol-version", "mcp-session-id", "last-event-id", "content-length"]) {
      const w = request.headers.get(h);
      if (w !== null) kopf.set(h, w);
    }
    kopf.set("x-einsatz-ki", JSON.stringify({ schreiben: ctx.auth.scope.includes(SCHREIBEN), client: props.client }));
    kopf.set("x-einsatz-adresse", new URL(request.url).origin);
    return konto(env, props.konto).fetch("https://konto/mcp", {
      method: request.method,
      headers: kopf,
      body: request.method === "GET" || request.method === "HEAD" ? null : request.body,
    });
  },
};

// ------------------------------------------------------------------ Alles andere

const standardHandler = {
  async fetch(request: Request, env: Umgebung): Promise<Response> {
    const url = new URL(request.url);
    const pfad = url.pathname;
    if (pfad === "/" && request.method === "GET") return html(startseite(url.origin, jurisdiktion(env) === "eu"));
    if (pfad === "/robots.txt") return new Response("User-agent: *\nDisallow: /\n", { headers: { "content-type": "text/plain" } });
    if (pfad === "/authorize") return autorisieren(request, env);
    if (pfad.startsWith("/api/v1/")) return app(request, env, pfad);
    return fehler(404, "unbekannt", "Diese Seite gibt es nicht.");
  },
};

// ------------------------------------------------------------------ App-Schnittstelle

async function app(request: Request, env: Umgebung, pfad: string): Promise<Response> {
  if (pfad === "/api/v1/info" && request.method === "GET") {
    return json({ name: "Einsatz-App Server", version: SERVER_VERSION, einrichtung: Boolean(env.EINRICHTUNGSSCHLUESSEL) });
  }
  if (pfad === "/api/v1/konten" && request.method === "POST") return registrieren(request, env);

  const t = tokenLesen(request.headers.get("authorization"));
  if (!t) return fehler(401, "nicht_angemeldet", "Zugang fehlt.");
  const stub = konto(env, t.konto);

  const verbindung = /^\/api\/v1\/ki\/verbindungen(?:\/([A-Za-z0-9_-]{1,128}))?$/.exec(pfad);
  if (verbindung || (pfad === "/api/v1/konto" && request.method === "DELETE")) {
    if (!(await stub.tokenPruefen(t.geheimnis))) return fehler(401, "nicht_angemeldet", "Unbekanntes Konto oder ungültiger Zugang.");
    const helfer = env.OAUTH_PROVIDER!;
    if (pfad === "/api/v1/konto") {
      await alleVerbindungenTrennen(helfer, t.konto);
      await stub.loeschen();
      await verzeichnis(env).kontoAbmelden(t.konto);
      return json({ geloescht: true });
    }
    if (request.method === "GET" && !verbindung![1]) return json({ verbindungen: await verbindungen(helfer, t.konto) });
    if (request.method === "DELETE" && verbindung![1]) {
      await helfer.revokeGrant(verbindung![1], t.konto);
      return json({ getrennt: true });
    }
    return fehler(405, "unbekannt", "Diese Funktion gibt es nicht.");
  }
  // Alles Weitere prüft und erledigt das Konto selbst.
  return stub.fetch(request);
}

async function verbindungen(helfer: OAuthHelpers, kontoId: string) {
  const liste: { id: string; client: string; schreiben: boolean; erstellt: number; ablauf: number | null }[] = [];
  let cursor: string | undefined;
  do {
    const r = await helfer.listUserGrants(kontoId, { cursor, limit: 100 });
    for (const g of r.items) {
      liste.push({
        id: g.id,
        client: String(g.metadata?.client ?? g.clientId),
        schreiben: g.scope.includes(SCHREIBEN),
        erstellt: g.createdAt * 1000,
        ablauf: g.expiresAt ? g.expiresAt * 1000 : null,
      });
    }
    cursor = r.cursor;
  } while (cursor);
  return liste.sort((a, b) => b.erstellt - a.erstellt);
}

async function alleVerbindungenTrennen(helfer: OAuthHelpers, kontoId: string) {
  for (const v of await verbindungen(helfer, kontoId)) await helfer.revokeGrant(v.id, kontoId);
}

async function registrieren(request: Request, env: Umgebung): Promise<Response> {
  const soll = env.EINRICHTUNGSSCHLUESSEL ?? "";
  if (soll.length < 12) {
    return fehler(503, "nicht_eingerichtet", "Auf diesem Server ist noch kein Einrichtungsschlüssel hinterlegt.");
  }
  const v = verzeichnis(env);
  const quelle = await quelleVon(request);
  if (await v.gebremst("einrichtung", quelle)) {
    return fehler(429, "zu_viele_versuche", "Zu viele Versuche – bitte in 15 Minuten noch einmal.", { "retry-after": "900" });
  }
  let body: Record<string, unknown>;
  try {
    const b = await jsonKoerper(request, 10_000);
    if (typeof b !== "object" || b === null || Array.isArray(b)) throw new Error();
    body = b as Record<string, unknown>;
  } catch {
    return fehler(400, "ungueltig", "Die Anfrage ist ungültig.");
  }
  const schluessel = typeof body.schluessel === "string" ? body.schluessel.trim() : "";
  if (!gleich(await sha256(schluessel), await sha256(soll))) {
    await v.fehlversuch("einrichtung", quelle);
    return fehler(403, "falscher_schluessel", "Der Einrichtungsschlüssel stimmt nicht.");
  }
  const id = neueKontoId();
  const hoechstens = Number(env.HOECHSTENS_KONTEN ?? "") || 20;
  if (!(await v.kontoAnmelden(id, hoechstens))) {
    return fehler(403, "voll", "Auf diesem Server sind keine weiteren Konten möglich.");
  }
  const geheimnis = neuesGeheimnis();
  await konto(env, id).einrichten(id, await sha256(geheimnis), gueltigeZeitzone(body.zeitzone) ?? "Europe/Berlin");
  return json({ konto: id, token: appToken(id, geheimnis), server: { version: SERVER_VERSION } }, 201);
}

// ------------------------------------------------------------------ KI verbinden (OAuth-Zustimmung)

function kopfMit(...quellen: Headers[]): Headers {
  const h = new Headers();
  for (const q of quellen) q.forEach((wert, name) => h.append(name, wert));
  return h;
}

async function autorisieren(request: Request, env: Umgebung): Promise<Response> {
  const helfer = env.OAUTH_PROVIDER!;
  try {
    if (request.method === "GET") {
      const anfrage = await helfer.parseAuthRequest(request);
      const info = await helfer.describeConsent(anfrage);
      const tx = await helfer.beginConsent(anfrage);
      return html(koppelSeite({ info, handle: tx.handle, schreibenAn: true }), 200, tx.headers);
    }
    if (request.method !== "POST") return html(fehlerSeite("Nicht möglich", "Diese Seite nimmt nur Formulare an."), 405);

    const form = await request.formData();
    const handle = String(form.get("handle") ?? "");
    if (form.get("aktion") === "ablehnen") {
      const abgelehnt = await helfer.denyConsent(request, handle, { description: "Verbindung abgelehnt" });
      return new Response(null, { status: 302, headers: kopfMit(abgelehnt.headers) });
    }
    const schreiben = form.get("schreiben") === "1";
    const rechte = schreiben ? RECHTE : [LESEN];
    const ok = await helfer.approveConsent(request, handle, { scope: rechte });
    const info = await helfer.describeConsent(ok.request);

    const ergebnis = await verzeichnis(env).kopplungscodeEinloesen(String(form.get("code") ?? ""), await quelleVon(request));
    if ("fehler" in ergebnis) {
      // Neue Zustimmung beginnen und die Seite mit Hinweis noch einmal zeigen.
      const neu = await helfer.beginConsent({ ...ok.request, scope: RECHTE });
      const text =
        ergebnis.fehler === "gebremst"
          ? "Zu viele falsche Codes – bitte in 15 Minuten noch einmal versuchen."
          : "Der Kopplungscode stimmt nicht oder ist abgelaufen. Bitte in der App einen neuen Code anzeigen lassen.";
      return html(
        koppelSeite({ info: { ...info, scope: RECHTE }, handle: neu.handle, fehler: text, schreibenAn: schreiben }),
        ergebnis.fehler === "gebremst" ? 429 : 400,
        kopfMit(ok.headers, neu.headers),
      );
    }
    const props: KiProps = { konto: ergebnis.konto, client: info.clientDomain ? `${info.clientName} (${info.clientDomain})` : info.clientName };
    const { redirectTo } = await helfer.completeAuthorization({
      request: ok.request,
      userId: ergebnis.konto,
      metadata: { client: props.client, erstellt: Date.now() },
      scope: rechte,
      props,
    });
    const h = kopfMit(ok.headers);
    h.set("location", redirectTo);
    return new Response(null, { status: 302, headers: h });
  } catch (e) {
    if (e instanceof AuthorizationError) {
      if (e.redirectTo) return Response.redirect(e.redirectTo, 302);
      return html(fehlerSeite("Verbinden nicht möglich", `${e.description || e.message}. Bitte in der KI-Anwendung neu starten.`), 400);
    }
    if (e instanceof Error && /client|redirect|response_type|Invalid/i.test(e.message)) {
      return html(fehlerSeite("Verbinden nicht möglich", "Die Anfrage der KI-Anwendung ist ungültig. Bitte dort neu starten."), 400);
    }
    throw e;
  }
}

// ------------------------------------------------------------------ OAuth-Provider

function optionen(origin: string): OAuthProviderOptions<Umgebung> {
  return {
    apiRoute: "/mcp",
    apiHandler: mcpHandler as unknown as OAuthProviderOptions<Umgebung>["apiHandler"],
    defaultHandler: standardHandler as unknown as OAuthProviderOptions<Umgebung>["defaultHandler"],
    authorizeEndpoint: "/authorize",
    tokenEndpoint: "/oauth/token",
    clientRegistrationEndpoint: "/oauth/register",
    scopesSupported: RECHTE,
    requiredScopes: RECHTE,
    resourceMetadata: { resource: `${origin}/mcp`, resource_name: "Einsatz-App" },
    accessTokenTTL: 3600,
    // Eine Verbindung bleibt bestehen, solange die KI sie mindestens alle 30 Tage benutzt.
    refreshTokenTTL: 30 * 24 * 3600,
    refreshTokenIdleTTL: 30 * 24 * 3600,
    clientIdMetadataDocumentEnabled: true,
    // Der Provider hebt bei der Registrierung eine Kopie der Anfrage für diesen Rückruf auf. Ungelesen
    // meldet workerd sonst nach der Antwort „Can't read from request stream after response has been sent“.
    clientRegistrationCallback: async ({ request }) => {
      await request.body?.cancel().catch(() => undefined);
    },
  };
}

const anbieter = new Map<string, OAuthProvider<Umgebung>>();

/** Der Provider braucht die eigene Adresse (https://…/mcp); die steht erst beim Aufruf fest. */
function anbieterFuer(origin: string): OAuthProvider<Umgebung> {
  let p = anbieter.get(origin);
  if (!p) {
    if (anbieter.size >= 8) anbieter.clear();
    p = new OAuthProvider<Umgebung>(optionen(origin));
    anbieter.set(origin, p);
  }
  return p;
}

export default {
  async fetch(request: Request, env: Umgebung, ctx: ExecutionContext): Promise<Response> {
    const url = new URL(request.url);
    const lokal = url.hostname === "localhost" || url.hostname === "127.0.0.1";
    if (url.protocol !== "https:" && !lokal) {
      url.protocol = "https:";
      return Response.redirect(url.toString(), 301);
    }
    return anbieterFuer(url.origin).fetch(request, env, ctx);
  },

  /** Täglich: abgelaufene OAuth-Daten aufräumen. */
  async scheduled(_controller: ScheduledController, env: Umgebung, ctx: ExecutionContext): Promise<void> {
    ctx.waitUntil(getOAuthApi(optionen("https://einsatz-app.invalid"), env).purgeExpiredData());
  },
} satisfies ExportedHandler<Umgebung>;
