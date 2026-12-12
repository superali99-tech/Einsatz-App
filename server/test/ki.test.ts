import { describe, expect, it } from "vitest";
import { abgleich, anfrage, einsatz, jsonAnfrage, kiVerbinden, mcp, neueIp, neuesKonto, werkzeug } from "./hilfe";

/** Konto mit Stammdaten und einem Einsatz, wie es die App hochladen würde. */
async function kontoMitDaten() {
  const k = await neuesKonto();
  await abgleich(k.token, 0, [
    { schluessel: "liste:drk", daten: { werte: ["RTW 1", "KTW 2"] }, geaendert: 1, geloescht: 0, basis: 0 },
    { schluessel: "liste:hlr", daten: { werte: ["NEF 3"] }, geaendert: 1, geloescht: 0, basis: 0 },
    { schluessel: "liste:orte", daten: { werte: ["Musterstadt", "Neudorf", "Altdorf"] }, geaendert: 1, geloescht: 0, basis: 0 },
    { schluessel: "liste:kliniken", daten: { werte: ["Klinikum Beispielhausen"] }, geaendert: 1, geloescht: 0, basis: 0 },
    { schluessel: "liste:alarmierung", daten: { werte: ["Pager", "App"] }, geaendert: 1, geloescht: 0, basis: 0 },
    {
      schluessel: "besatzung",
      daten: { personen: [{ name: "Anna Beispiel", qualifikation: "Notfallsanitäter" }, { name: "Ben Muster", qualifikation: "Sanitäter" }] },
      geaendert: 1,
      geloescht: 0,
      basis: 0,
    },
    { schluessel: "stichworte", daten: { stichworte: [{ stichwort: "Atemnot", gruppe: "Atmung" }, { stichwort: "Sturz", gruppe: "Trauma" }] }, geaendert: 1, geloescht: 0, basis: 0 },
    { schluessel: "einsatz:e1", daten: einsatz("e1", { nummer: "0041" }), geaendert: 1, geloescht: 0, basis: 0 },
  ]);
  return k;
}

describe("KI verbinden (OAuth) und MCP", () => {
  it("veröffentlicht die OAuth-Metadaten für ChatGPT und Claude", async () => {
    const pr = await anfrage("/.well-known/oauth-protected-resource/mcp");
    expect(pr.status).toBe(200);
    const meta = (await pr.json()) as { resource: string; scopes_supported: string[]; authorization_servers: string[] };
    expect(meta.resource).toBe("https://einsatz.example/mcp");
    expect(meta.scopes_supported).toEqual(["einsaetze:lesen", "einsaetze:schreiben"]);
    const as = (await (await anfrage("/.well-known/oauth-authorization-server")).json()) as Record<string, unknown>;
    expect(as).toMatchObject({
      authorization_endpoint: "https://einsatz.example/authorize",
      token_endpoint: "https://einsatz.example/oauth/token",
      registration_endpoint: "https://einsatz.example/oauth/register",
    });
    expect(as.code_challenge_methods_supported).toContain("S256");
    // Ohne Token: 401 mit Hinweis auf die Metadaten
    const ohne = await anfrage("/mcp", { method: "POST", body: "{}" });
    expect(ohne.status).toBe(401);
    expect(ohne.headers.get("www-authenticate")).toContain("resource_metadata=");
  });

  it("Ablauf: verbinden, Werkzeuge auflisten, Einsatz anlegen – kommt in der App an", async () => {
    const k = await kontoMitDaten();
    const { zugang } = await kiVerbinden(k.token, { name: "Claude" });

    const init = await mcp(zugang, "initialize", {
      protocolVersion: "2025-11-25",
      capabilities: {},
      clientInfo: { name: "test", version: "1" },
    });
    expect(init.status).toBe(200);
    expect(init.antwort.result.serverInfo.name).toBe("Einsatz-App");
    expect(init.antwort.result.instructions).toContain("First Responder");

    const liste = await mcp(zugang, "tools/list");
    const namen = (liste.antwort.result.tools as { name: string }[]).map((t) => t.name).sort();
    expect(namen).toEqual(
      [
        "daten_bereinigen",
        "daten_pruefen",
        "dienst_loeschen",
        "dienst_speichern",
        "dienste_lesen",
        "einsaetze_loeschen",
        "einsaetze_suchen",
        "einsatz_aendern",
        "einsatz_anlegen",
        "einsatz_lesen",
        "fetch",
        "papierkorb_anzeigen",
        "papierkorb_endgueltig_loeschen",
        "papierkorb_wiederherstellen",
        "search",
        "stammdaten_aendern",
        "stammdaten_lesen",
        "statistik",
        "vorlage_loeschen",
        "vorlage_speichern",
        "vorlagen_lesen",
      ].sort(),
    );

    const neu = await werkzeug(zugang, "einsatz_anlegen", {
      datum: "2026-12-10",
      alarmzeit: "09:15",
      status3: "9.18",
      status4: "09:26",
      ende: "10:05",
      einsatzart: "internistisch",
      ort: "neudorf",
      stichwort: "atemnot",
      besatzung: ["anna beispiel", "Carla Fremd"],
      transport: "nein",
    });
    expect(neu.fehler).toBe(false);
    const e = neu.daten.angelegt;
    expect(e).toMatchObject({
      nummer: "0042",
      datum: "2026-12-10",
      wochentag: "Donnerstag",
      status3: "09:18",
      ausruecken_min: 3,
      anfahrt_min: 8,
      dauer_min: 50,
      einsatzart: "Internistisch",
      ort: "Neudorf",
      stichwort: "Atemnot",
      eigenesFahrzeug: "RTW 1",
      besatzung: ["Anna Beispiel", "Carla Fremd"],
      transport: "Nein",
    });
    expect(e.adresse).toBeUndefined();
    expect(neu.daten.hinweise).toEqual(["„Carla Fremd“ steht nicht in der Besatzung – falls richtig, mit stammdaten_aendern aufnehmen."]);

    // Die App bekommt den neuen Einsatz beim nächsten Abgleich
    const app = await abgleich(k.token, 8);
    expect(app.datensaetze.map((d) => d.schluessel)).toEqual([`einsatz:${e.id}`]);
    expect(app.datensaetze[0]!.daten).toMatchObject({ nummer: "0042", ort: "Neudorf", person1: "Anna Beispiel", person2: "Carla Fremd" });

    // Protokoll
    const p = await jsonAnfrage<{ eintraege: { ki: string; werkzeug: string; text: string }[] }>("/api/v1/ki/protokoll", "GET", undefined, k.token);
    expect(p.daten.eintraege).toEqual([
      expect.objectContaining({ ki: "Claude", werkzeug: "einsatz_anlegen", text: "Einsatz 0042 vom 10.12.2026 angelegt" }),
    ]);

    // Doppelt anlegen wird verhindert
    const doppelt = await werkzeug(zugang, "einsatz_anlegen", { nummer: "0042", datum: "2026-12-10" });
    expect(doppelt.fehler).toBe(true);
    expect(doppelt.text).toContain("Möglicherweise doppelt");
  });

  it("Ändern, Suchen, Löschen und Wiederherstellen", async () => {
    const k = await kontoMitDaten();
    const { zugang } = await kiVerbinden(k.token);

    const s = await werkzeug(zugang, "einsaetze_suchen", { text: "atemnot" });
    expect(s.daten).toMatchObject({ gesamt: 1, einsaetze: [{ id: "e1", nummer: "0041", stichwort: "Atemnot" }] });

    // Gleiche Schreibweise wie in den Stammdaten ist keine Änderung
    const ae = await werkzeug(zugang, "einsatz_aendern", { einsatz: "0041", ende: "15:10", transport: "nein", krankenhaus: "klinikum beispielhausen" });
    expect(ae.daten.felder).toEqual(["ende", "transport"]);
    expect(ae.daten.geaendert).toMatchObject({ ende: "15:10", transport: "Nein", krankenhaus: "Klinikum Beispielhausen", dauer_min: 70 });

    const falsch = await werkzeug(zugang, "einsatz_aendern", { einsatz: "e1", einsatzart: "Unfug" });
    expect(falsch.fehler).toBe(true);
    expect(falsch.text).toContain("Möglich: Internistisch, Neurologisch, Traumatologisch, Reanimation");

    const weg = await werkzeug(zugang, "einsaetze_loeschen", { einsaetze: ["e1"] });
    expect(weg.daten.in_papierkorb).toHaveLength(1);
    expect((await werkzeug(zugang, "einsatz_lesen", { einsatz: "e1" })).text).toContain("liegt im Papierkorb");
    const korb = await werkzeug(zugang, "papierkorb_anzeigen");
    expect(korb.daten.einsaetze[0]).toMatchObject({ id: "e1", rest_tage: 30 });
    await werkzeug(zugang, "papierkorb_wiederherstellen", { einsaetze: ["0041"] });
    expect((await werkzeug(zugang, "einsatz_lesen", { einsatz: "e1" })).daten).toMatchObject({ id: "e1", ende: "15:10" });

    // In der App: geändert, gelöscht, wiederhergestellt → zuletzt aktiv
    const app = await abgleich(k.token, 8);
    expect(app.datensaetze).toHaveLength(1);
    expect(app.datensaetze[0]).toMatchObject({ schluessel: "einsatz:e1", geloescht: 0 });
  });

  it("Patientendaten, Adresse und Notiz nur mit Freigabe", async () => {
    const k = await kontoMitDaten();
    const { zugang } = await kiVerbinden(k.token);
    const ohne = await werkzeug(zugang, "einsatz_lesen", { einsatz: "e1" });
    expect(ohne.daten.adresse).toBeUndefined();
    expect(ohne.daten.notiz).toBeUndefined();
    expect(ohne.daten.geschlecht).toBeUndefined();
    expect(JSON.stringify(ohne.daten)).not.toContain("Hauptstraße");
    expect((await werkzeug(zugang, "einsatz_aendern", { einsatz: "e1", notiz: "x" })).fehler).toBe(true);
    // Suche nach Adresse findet ohne Freigabe nichts
    expect((await werkzeug(zugang, "einsaetze_suchen", { text: "Hauptstraße" })).daten.gesamt).toBe(0);

    await jsonAnfrage("/api/v1/konto/einstellungen", "PUT", { ki_sensibel: true }, k.token);
    const mit = await werkzeug(zugang, "einsatz_lesen", { einsatz: "e1" });
    expect(mit.daten).toMatchObject({ adresse: "Hauptstraße 1", notiz: "Treppenhaus eng", geschlecht: "weiblich" });
    // Die Änderung eines anderen Feldes lässt verborgene Felder unangetastet
    await jsonAnfrage("/api/v1/konto/einstellungen", "PUT", { ki_sensibel: false }, k.token);
    await werkzeug(zugang, "einsatz_aendern", { einsatz: "e1", ort: "Altdorf" });
    const app = await abgleich(k.token, 8);
    expect(app.datensaetze[0]!.daten).toMatchObject({ ort: "Altdorf", adresse: "Hauptstraße 1", notiz: "Treppenhaus eng" });
  });

  it("nur lesen: keine Schreibwerkzeuge", async () => {
    const k = await kontoMitDaten();
    const { zugang } = await kiVerbinden(k.token, { schreiben: false });
    const namen = ((await mcp(zugang, "tools/list")).antwort.result.tools as { name: string }[]).map((t) => t.name);
    expect(namen).toContain("einsaetze_suchen");
    expect(namen).not.toContain("einsatz_anlegen");
    expect(namen).not.toContain("einsaetze_loeschen");
    const r = await mcp(zugang, "tools/call", { name: "einsatz_anlegen", arguments: {} });
    expect(JSON.stringify(r.antwort)).toMatch(/not found|nicht gefunden|Tool einsatz_anlegen/i);
  });

  it("Stammdaten, Dienste, Vorlagen, Statistik und Daten-Check", async () => {
    const k = await kontoMitDaten();
    const { zugang } = await kiVerbinden(k.token);

    // Umbenennen ändert auch die Einsätze
    const um = await werkzeug(zugang, "stammdaten_aendern", { bereich: "orte", aktion: "umbenennen", alt: "musterstadt", neu: "Musterstadt-Nord" });
    expect(um.daten.erledigt).toBe("Orte / Dörfer: Musterstadt → Musterstadt-Nord, 1 Einsätze aktualisiert");
    expect((await werkzeug(zugang, "einsatz_lesen", { einsatz: "e1" })).daten.ort).toBe("Musterstadt-Nord");
    await werkzeug(zugang, "stammdaten_aendern", { bereich: "besatzung", aktion: "hinzufuegen", eintraege: ["Carla Fremd"], qualifikation: "rettungssanitäter" });
    const sd = await werkzeug(zugang, "stammdaten_lesen", { bereich: "besatzung" });
    expect(sd.daten.besatzung).toContainEqual({ name: "Carla Fremd", qualifikation: "Rettungssanitäter" });

    // Dienst beginnen und beenden
    const d1 = await werkzeug(zugang, "dienst_speichern", { beginn: "2026-12-05T18:00", fahrzeug: "ktw 2", besatzung: ["Ben Muster"] });
    expect(d1.daten.dienst).toMatchObject({ laeuft: true, fahrzeug: "KTW 2", besatzung: ["Ben Muster"] });
    const zweiter = await werkzeug(zugang, "dienst_speichern", { beginn: "2026-12-06T08:00" });
    expect(zweiter.text).toContain("Es läuft schon ein Dienst");
    // Ein neuer Einsatz während des Dienstes bekommt Fahrzeug und Besatzung aus dem Dienst
    const imDienst = await werkzeug(zugang, "einsatz_anlegen", { datum: "2026-12-05", alarmzeit: "20:00" });
    expect(imDienst.daten.angelegt).toMatchObject({ eigenesFahrzeug: "KTW 2", besatzung: ["Ben Muster"] });
    const d2 = await werkzeug(zugang, "dienst_speichern", { id: d1.daten.dienst.id, ende: "2026-12-06T06:00" });
    expect(d2.daten.dienst).toMatchObject({ laeuft: false, dauer: "12 h" });
    const dl = await werkzeug(zugang, "dienste_lesen", { jahr: 2026 });
    expect(dl.daten.auswertung).toMatchObject({ anzahl: 1, stunden: 12, einsaetze_im_dienst: 1 });

    // Vorlage anlegen und benutzen
    const v = await werkzeug(zugang, "vorlage_speichern", { name: "Sportplatz", ort: "Altdorf", stichwort: "Sturz", eigenesFahrzeug: "RTW 1" });
    expect(v.daten.vorlage.werte).toEqual({ ort: "Altdorf", stichwort: "Sturz", eigenesFahrzeug: "RTW 1" });
    const mitVorlage = await werkzeug(zugang, "einsatz_anlegen", { vorlage: "sportplatz", datum: "2026-12-11", alarmzeit: "11:00" });
    expect(mitVorlage.daten.angelegt).toMatchObject({ ort: "Altdorf", stichwort: "Sturz" });

    // Statistik
    const st = await werkzeug(zugang, "statistik", { jahr: 2026, bereiche: ["kennzahlen", "orte_fahrzeuge", "bestwerte", "dienste"] });
    expect(st.daten.einsaetze).toBe(3);
    expect(st.daten.orte_fahrzeuge.orte.map((z: { kategorie: string }) => z.kategorie)).toEqual(["Musterstadt-Nord", "Altdorf"]);
    expect(st.daten.dienste.anzahl).toBe(1);

    // Daten-Check: der Dienst-Einsatz ist unvollständig
    const pr = await werkzeug(zugang, "daten_pruefen");
    expect(pr.daten.alles_gut).toBe(false);
    expect(pr.daten.unvollstaendig.anzahl).toBeGreaterThan(0);
  });

  it("falscher Kopplungscode zeigt die Seite erneut", async () => {
    const ip = neueIp();
    const reg = await anfrage("/oauth/register", {
      method: "POST",
      ip,
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ redirect_uris: ["https://ki.example/cb"], client_name: "<b>Böse</b>", token_endpoint_auth_method: "none" }),
    });
    const clientId = ((await reg.json()) as { client_id: string }).client_id;
    const q = new URLSearchParams({
      response_type: "code",
      client_id: clientId,
      redirect_uri: "https://ki.example/cb",
      scope: "einsaetze:lesen",
      state: "s",
      code_challenge: "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
      code_challenge_method: "S256",
    });
    const seite = await anfrage(`/authorize?${q}`, { ip });
    const html = await seite.text();
    expect(html).toContain("&lt;b&gt;Böse&lt;/b&gt;"); // Name escaped
    expect(html).not.toContain("<b>Böse</b>");
    expect(seite.headers.get("content-security-policy")).toContain("frame-ancestors 'none'");
    const handle = /name="handle" value="([^"]+)"/.exec(html)![1]!;
    const keks = seite.headers.getSetCookie().map((c) => c.split(";")[0]).join("; ");
    const falsch = await anfrage("/authorize", {
      method: "POST",
      ip,
      headers: { "content-type": "application/x-www-form-urlencoded", cookie: keks },
      body: new URLSearchParams({ handle, code: "0000 0000", aktion: "erlauben" }).toString(),
    });
    expect(falsch.status).toBe(400);
    const text = await falsch.text();
    expect(text).toContain("Der Kopplungscode stimmt nicht");
    const neuerHandle = /name="handle" value="([^"]+)"/.exec(text)![1]!;
    expect(neuerHandle).not.toBe(handle);

    // Ablehnen leitet mit access_denied zurück
    const keks2 = falsch.headers.getSetCookie().map((c) => c.split(";")[0]).join("; ");
    const ab = await anfrage("/authorize", {
      method: "POST",
      ip,
      headers: { "content-type": "application/x-www-form-urlencoded", cookie: keks2 },
      body: new URLSearchParams({ handle: neuerHandle, aktion: "ablehnen" }).toString(),
    });
    expect(ab.status).toBe(302);
    expect(ab.headers.get("location")).toContain("error=access_denied");
  });

  it("die App sieht und trennt KI-Verbindungen; Konto löschen trennt alle", async () => {
    const k = await kontoMitDaten();
    const { zugang } = await kiVerbinden(k.token, { name: "ChatGPT" });
    const v = await jsonAnfrage<{ verbindungen: { id: string; client: string; schreiben: boolean }[] }>("/api/v1/ki/verbindungen", "GET", undefined, k.token);
    expect(v.daten.verbindungen).toEqual([expect.objectContaining({ client: "ChatGPT", schreiben: true })]);
    const t = await jsonAnfrage(`/api/v1/ki/verbindungen/${v.daten.verbindungen[0]!.id}`, "DELETE", undefined, k.token);
    expect(t.status).toBe(200);
    const nachher = await mcp(zugang, "tools/list");
    expect(nachher.status).toBe(401);

    const zweite = await kiVerbinden(k.token);
    expect((await mcp(zweite.zugang, "tools/list")).status).toBe(200);
    await jsonAnfrage("/api/v1/konto", "DELETE", undefined, k.token);
    expect((await mcp(zweite.zugang, "tools/list")).status).toBe(401);
  });
});
