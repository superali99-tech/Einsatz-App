/** HTML-Seiten des Servers: Startseite und Seite zum Verbinden einer KI (OAuth-Zustimmung). */
import type { ConsentDescription } from "@cloudflare/workers-oauth-provider";

export function esc(s: string): string {
  return s
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

const STIL = `
:root{color-scheme:light dark;--rot:#c62828;--rand:#8884;--text:#1b1b1f;--leise:#5d5f66;--feld:#fff;--grund:#f6f6f8}
@media (prefers-color-scheme:dark){:root{--text:#e6e6ea;--leise:#a9abb3;--feld:#1d1e22;--grund:#121316;--rot:#ef5350}}
*{box-sizing:border-box}body{margin:0;font:16px/1.5 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif;color:var(--text);background:var(--grund)}
main{max-width:34rem;margin:0 auto;padding:1.5rem 1.1rem 3rem}
h1{font-size:1.4rem;margin:.2rem 0 1rem;line-height:1.25}h2{font-size:1.05rem;margin:1.6rem 0 .4rem}
.karte{background:var(--feld);border:1px solid var(--rand);border-radius:14px;padding:1rem 1.1rem;margin:1rem 0}
.leise{color:var(--leise);font-size:.93rem}.warnung{border-color:var(--rot);color:var(--rot)}
.fehler{background:var(--rot);color:#fff;border-radius:10px;padding:.7rem .9rem;margin:1rem 0}
code{font:0.95em ui-monospace,SFMono-Regular,Menlo,monospace;background:#8882;border-radius:6px;padding:.1em .35em;word-break:break-all}
label{display:block;font-weight:600;margin:.2rem 0 .35rem}
input[type=text]{width:100%;font:1.6rem/1.2 ui-monospace,SFMono-Regular,Menlo,monospace;letter-spacing:.18em;text-align:center;padding:.6rem;border:1px solid var(--rand);border-radius:10px;background:var(--grund);color:var(--text)}
.haken{display:flex;gap:.6rem;align-items:flex-start;font-weight:400;margin-top:1rem}.haken input{margin-top:.3rem;width:1.15rem;height:1.15rem}
.knoepfe{display:flex;gap:.7rem;margin-top:1.3rem}button{flex:1;font:inherit;font-weight:600;padding:.8rem;border-radius:12px;border:1px solid var(--rand);background:var(--feld);color:var(--text);cursor:pointer}
button.haupt{background:var(--rot);border-color:var(--rot);color:#fff}
ul{padding-left:1.2rem;margin:.4rem 0}li{margin:.2rem 0}
`;

export const SICHERHEITS_KOPF: Record<string, string> = {
  "content-security-policy": "default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'",
  "x-frame-options": "DENY",
  "x-content-type-options": "nosniff",
  "referrer-policy": "no-referrer",
  "cache-control": "no-store",
};

function seite(titel: string, inhalt: string): string {
  return `<!doctype html><html lang="de"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="robots" content="noindex"><title>${esc(titel)}</title><style>${STIL}</style></head><body><main>${inhalt}</main></body></html>`;
}

export function html(inhalt: string, status = 200, kopf?: Headers): Response {
  const h = new Headers(kopf);
  for (const [k, v] of Object.entries(SICHERHEITS_KOPF)) h.set(k, v);
  h.set("content-type", "text/html; charset=utf-8");
  return new Response(inhalt, { status, headers: h });
}

/** [nurEu]: Die Konten liegen nur in Rechenzentren in der EU (DATENORT "eu"). */
export function startseite(origin: string, nurEu: boolean): string {
  return seite(
    "Einsatz-App Server",
    `<h1>🚑 Einsatz-App Server</h1>
<p>Dieser Server gleicht die Einsatz-App ab und verbindet KI-Assistenten wie ChatGPT oder Claude mit den eigenen Einsatzdaten.</p>
<div class="karte"><b>Adresse für die KI (MCP-Server):</b><br><code>${esc(origin)}/mcp</code></div>
<h2>KI verbinden</h2>
<ul>
<li><b>Claude:</b> Einstellungen → Konnektoren → Benutzerdefinierten Konnektor hinzufügen → Adresse oben eintragen.</li>
<li><b>ChatGPT:</b> Einstellungen → Apps &amp; Konnektoren → (Entwicklermodus) → Neue App/Konnektor → Adresse oben, Anmeldung „OAuth“.</li>
<li>Beim Verbinden fragt diese Seite nach einem <b>Kopplungscode</b>. Den zeigt die Einsatz-App unter <i>Mehr → Cloud &amp; KI → KI verbinden</i>.</li>
</ul>
<p class="leise">Ohne Konto in der App gibt es hier nichts zu sehen. Daten anderer Konten sind getrennt gespeichert${
      nurEu ? ", und zwar nur in Rechenzentren in der EU" : ""
    }. ${DATENSCHUTZ_HINWEIS}</p>`,
  );
}

export interface KoppelSeite {
  info: ConsentDescription;
  handle: string;
  fehler?: string;
  schreibenAn: boolean;
}

const DATENSCHUTZ_HINWEIS =
  "Was mit den Daten passiert, steht in der Einsatz-App unter <i>Mehr → Infos &amp; Rechtliches → Datenschutzerklärung</i> (Abschnitt 6).";

const RECHTE_TEXT: Record<string, string> = {
  "einsaetze:lesen": "Einsätze, Dienste, Vorlagen und Stammdaten lesen, Statistiken berechnen",
  "einsaetze:schreiben": "Einsätze, Dienste, Vorlagen und Stammdaten anlegen, ändern und löschen",
};

export function koppelSeite(s: KoppelSeite): string {
  const i = s.info;
  const name = esc(i.clientName);
  return seite(
    "KI mit der Einsatz-App verbinden",
    `<h1>KI mit der Einsatz-App verbinden</h1>
${s.fehler ? `<div class="fehler" role="alert">${esc(s.fehler)}</div>` : ""}
<div class="karte">
<p><b>${name}</b> möchte auf deine Einsatzdaten zugreifen.</p>
${i.clientDomain ? `<p class="leise">Geprüfte Adresse der Anwendung: <b>${esc(i.clientDomain)}</b></p>` : `<p class="leise">Der Name wurde von der Anwendung selbst angegeben.</p>`}
<p class="leise">Die Freigabe geht an: <b>${esc(i.redirectHost)}</b></p>
${i.redirectIsLoopback ? `<p class="karte warnung"><b>Achtung:</b> Die Freigabe geht an ein Programm auf diesem Computer. Nur fortfahren, wenn du es selbst gestartet hast.</p>` : ""}
<p style="margin-bottom:.2rem">Angefragt:</p>
<ul>${i.scope.map((r) => `<li>${esc(RECHTE_TEXT[r] ?? r)}</li>`).join("")}</ul>
</div>
<form method="post" action="/authorize" autocomplete="off">
<input type="hidden" name="handle" value="${esc(s.handle)}">
<label for="code">Kopplungscode aus der Einsatz-App</label>
<input type="text" id="code" name="code" inputmode="numeric" maxlength="11" placeholder="1234 5678" required autofocus>
<p class="leise">In der App: <i>Mehr → Cloud &amp; KI → KI verbinden</i>. Der Code gilt 10 Minuten und nur einmal.</p>
<label class="haken"><input type="checkbox" name="schreiben" value="1"${s.schreibenAn ? " checked" : ""}>
<span>${esc(name)} darf auch <b>anlegen, ändern und löschen</b>. Ohne Haken nur lesen.</span></label>
<p class="leise">Patientendaten (Geschlecht, Altersgruppe), Adresse und Notizen sieht die KI nur, wenn du das in der App erlaubst.
Jede Änderung durch die KI steht im KI-Protokoll der App. Trennen kannst du die Verbindung jederzeit in der App.
Was die KI liest, verarbeitet ihr Anbieter nach seinen eigenen Datenschutzregeln. ${DATENSCHUTZ_HINWEIS}</p>
<div class="knoepfe"><button type="submit" name="aktion" value="ablehnen">Ablehnen</button>
<button type="submit" name="aktion" value="erlauben" class="haupt">Verbinden</button></div>
</form>`,
  );
}

export function fehlerSeite(titel: string, text: string): string {
  return seite(titel, `<h1>${esc(titel)}</h1><div class="karte"><p>${esc(text)}</p></div>`);
}
