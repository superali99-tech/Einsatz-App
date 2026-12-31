import { env, runDurableObjectAlarm, runInDurableObject } from "cloudflare:test";
import { describe, expect, it } from "vitest";
import { TAG_MS } from "../src/daten";
import { type Konto, SEITE, UNGENUTZT_TAGE } from "../src/konto";
import { abgleich, anfrage, einsatz, jsonAnfrage, neueIp, neuesKonto } from "./hilfe";

describe("Konten", () => {
  it("braucht den richtigen Einrichtungsschlüssel", async () => {
    const ip = neueIp();
    const falsch = await anfrage("/api/v1/konten", {
      method: "POST",
      ip,
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ schluessel: "falsch" }),
    });
    expect(falsch.status).toBe(403);
    expect(await falsch.json()).toMatchObject({ fehler: "falscher_schluessel" });

    const { konto, token } = await neuesKonto();
    expect(konto).toMatch(/^[a-z2-7]{26}$/);
    expect(token).toMatch(/^ea_[a-z2-7]{26}_[A-Za-z0-9_-]{43}$/);
    const info = await jsonAnfrage<{ konto: string; ki_sensibel: boolean; zeitzone: string }>("/api/v1/konto", "GET", undefined, token);
    expect(info.status).toBe(200);
    expect(info.daten).toMatchObject({ konto, ki_sensibel: false, zeitzone: "Europe/Berlin" });
  });

  it("lehnt falsche oder fremde Zugänge ab", async () => {
    const a = await neuesKonto();
    const b = await neuesKonto();
    const falsch = `ea_${a.konto}_${b.token.slice(-43)}`;
    expect((await anfrage("/api/v1/konto", { token: falsch })).status).toBe(401);
    expect((await anfrage("/api/v1/konto", { token: "quatsch" })).status).toBe(401);
    expect((await anfrage("/api/v1/konto")).status).toBe(401);
    expect((await anfrage("/api/v1/abgleich", { method: "POST", token: `ea_${"a".repeat(26)}_${"b".repeat(43)}`, body: "{}" })).status).toBe(401);
  });

  it("bremst Durchprobieren und begrenzt die Zahl der Konten", async () => {
    const v = env.VERZEICHNIS.get(env.VERZEICHNIS.idFromName("test-bremse"));
    for (let i = 0; i < 9; i++) await v.fehlversuch("einrichtung", "q1");
    expect(await v.gebremst("einrichtung", "q1")).toBe(false);
    await v.fehlversuch("einrichtung", "q1");
    expect(await v.gebremst("einrichtung", "q1")).toBe(true);
    expect(await v.gebremst("einrichtung", "q2")).toBe(false);
    expect(await v.gebremst("kopplung", "q1")).toBe(false);

    expect(await v.kontoAnmelden("k1", 2)).toBe(true);
    expect(await v.kontoAnmelden("k2", 2)).toBe(true);
    expect(await v.kontoAnmelden("k3", 2)).toBe(false);
    await v.kontoAbmelden("k1");
    expect(await v.kontoAnmelden("k3", 2)).toBe(true);
  });

  it("Kopplungscodes gelten nur einmal", async () => {
    const v = env.VERZEICHNIS.get(env.VERZEICHNIS.idFromName("test-kopplung"));
    const { code } = await v.kopplungscodeErstellen("konto-a");
    expect(code).toMatch(/^\d{8}$/);
    expect(await v.kopplungscodeEinloesen(`${code.slice(0, 4)} ${code.slice(4)}`, "q")).toEqual({ konto: "konto-a" });
    expect(await v.kopplungscodeEinloesen(code, "q")).toEqual({ fehler: "falsch" });
    // Ein neuer Code macht den alten ungültig.
    const erster = await v.kopplungscodeErstellen("konto-b");
    const zweiter = await v.kopplungscodeErstellen("konto-b");
    expect(await v.kopplungscodeEinloesen(erster.code, "q")).toEqual({ fehler: "falsch" });
    expect(await v.kopplungscodeEinloesen(zweiter.code, "q")).toEqual({ konto: "konto-b" });
  });

  it("Konto löschen entfernt alle Daten", async () => {
    const { token } = await neuesKonto();
    await abgleich(token, 0, [{ schluessel: "einsatz:e1", daten: einsatz("e1"), geaendert: 1, geloescht: 0, basis: 0 }]);
    const r = await jsonAnfrage("/api/v1/konto", "DELETE", undefined, token);
    expect(r.status).toBe(200);
    expect((await anfrage("/api/v1/konto", { token })).status).toBe(401);
  });
});

describe("Abgleich", () => {
  it("überträgt Änderungen von einem Gerät aufs andere", async () => {
    const { token } = await neuesKonto();
    // Gerät A lädt hoch
    const a1 = await abgleich(token, 0, [
      { schluessel: "einsatz:e1", daten: einsatz("e1"), geaendert: 1000, geloescht: 0, basis: 0 },
      { schluessel: "liste:orte", daten: { werte: ["Musterstadt", "Neudorf", ""] }, geaendert: 1000, geloescht: 0, basis: 0 },
      { schluessel: "besatzung", daten: { personen: [{ name: "Anna Beispiel", qualifikation: "Notfallsanitäter" }] }, geaendert: 1000, geloescht: 0, basis: 0 },
    ]);
    expect(a1.vollstaendig).toBe(true);
    expect(a1.angenommen.map((x) => x.schluessel)).toEqual(["einsatz:e1", "liste:orte", "besatzung"]);
    expect(a1.datensaetze).toEqual([]); // eigene Änderungen kommen nicht zurück
    expect(a1.stand).toBe(3);

    // Gerät B holt alles
    const b1 = await abgleich(token, 0);
    expect(b1.vollstaendig).toBe(true);
    expect(b1.datensaetze.map((d) => d.schluessel)).toEqual(["einsatz:e1", "liste:orte", "besatzung"]);
    expect(b1.datensaetze[1]!.daten).toEqual({ werte: ["Musterstadt", "Neudorf"] });
    expect(b1.datensaetze[0]!.daten).toMatchObject({ id: "e1", stichwort: "Atemnot", notiz: "Treppenhaus eng" });

    // Gerät B ändert, Gerät A bekommt die Änderung
    const b2 = await abgleich(token, b1.stand, [
      { schluessel: "einsatz:e1", daten: einsatz("e1", { stichwort: "Sturz", geaendert: 2000 }), geaendert: 2000, geloescht: 0, basis: 1 },
    ]);
    expect(b2.angenommen).toEqual([{ schluessel: "einsatz:e1", version: 4 }]);
    const a2 = await abgleich(token, a1.stand);
    expect(a2.vollstaendig).toBe(false);
    expect(a2.datensaetze.map((d) => [d.schluessel, d.version, (d.daten as { stichwort: string }).stichwort])).toEqual([["einsatz:e1", 4, "Sturz"]]);
    expect(a2.stand).toBe(4);
    // Nichts Neues
    expect((await abgleich(token, 4)).datensaetze).toEqual([]);
  });

  it("bei Konflikten gewinnt die neuere Änderung", async () => {
    const { token } = await neuesKonto();
    await abgleich(token, 0, [{ schluessel: "einsatz:e1", daten: einsatz("e1"), geaendert: 1000, geloescht: 0, basis: 0 }]);
    // B ändert um 3000
    await abgleich(token, 1, [{ schluessel: "einsatz:e1", daten: einsatz("e1", { ort: "Neudorf" }), geaendert: 3000, geloescht: 0, basis: 1 }]);
    // A kennt nur Version 1 und hat um 2000 geändert → älter → abgelehnt, bekommt den Stand vom Server
    const a = await abgleich(token, 1, [{ schluessel: "einsatz:e1", daten: einsatz("e1", { ort: "Altdorf" }), geaendert: 2000, geloescht: 0, basis: 1 }]);
    expect(a.abgelehnt).toEqual([{ schluessel: "einsatz:e1", grund: "neuer_auf_server" }]);
    expect(a.datensaetze.map((d) => (d.daten as { ort: string }).ort)).toEqual(["Neudorf"]);
    // A ändert noch einmal um 4000 (immer noch mit alter Basis) → neuer → angenommen
    const a2 = await abgleich(token, 1, [{ schluessel: "einsatz:e1", daten: einsatz("e1", { ort: "Altdorf" }), geaendert: 4000, geloescht: 0, basis: 1 }]);
    expect(a2.angenommen).toEqual([{ schluessel: "einsatz:e1", version: 3 }]);
    // Gleicher Inhalt wie auf dem Server: angenommen ohne neue Version
    const a3 = await abgleich(token, 3, [{ schluessel: "einsatz:e1", daten: einsatz("e1", { ort: "Altdorf" }), geaendert: 4000, geloescht: 0, basis: 0 }]);
    expect(a3.angenommen).toEqual([{ schluessel: "einsatz:e1", version: 3 }]);
    expect(a3.stand).toBe(3);
  });

  it("streng: Listen nur auf dem aktuellen Stand ändern", async () => {
    const { token } = await neuesKonto();
    await abgleich(token, 0, [{ schluessel: "liste:orte", daten: { werte: ["Musterstadt"] }, geaendert: 1000, geloescht: 0, basis: 0 }]);
    // B fügt Neudorf hinzu (Version 2)
    await abgleich(token, 1, [{ schluessel: "liste:orte", daten: { werte: ["Musterstadt", "Neudorf"] }, geaendert: 2000, geloescht: 0, basis: 1, streng: true }]);
    // A kennt nur Version 1: auch mit neuerer Uhrzeit abgelehnt, bekommt die Liste vom Server
    const a = await abgleich(token, 1, [{ schluessel: "liste:orte", daten: { werte: ["Musterstadt", "Altdorf"] }, geaendert: 9000, geloescht: 0, basis: 1, streng: true }]);
    expect(a.abgelehnt).toEqual([{ schluessel: "liste:orte", grund: "neuer_auf_server" }]);
    expect(a.datensaetze.map((d) => d.daten)).toEqual([{ werte: ["Musterstadt", "Neudorf"] }]);
    // Zusammengeführt auf Version 2: angenommen
    const a2 = await abgleich(token, 2, [{ schluessel: "liste:orte", daten: { werte: ["Musterstadt", "Neudorf", "Altdorf"] }, geaendert: 9000, geloescht: 0, basis: 2, streng: true }]);
    expect(a2.angenommen).toEqual([{ schluessel: "liste:orte", version: 3 }]);
    // Ohne streng gewinnt wie bisher die neuere Änderung
    const b = await abgleich(token, 3, [{ schluessel: "liste:orte", daten: { werte: ["Neudorf"] }, geaendert: 9500, geloescht: 0, basis: 1 }]);
    expect(b.angenommen).toEqual([{ schluessel: "liste:orte", version: 4 }]);
  });

  it("eigene Ziele: gleicht sie ab und begrenzt unsinnige Werte", async () => {
    const { token } = await neuesKonto();
    const r = await abgleich(token, 0, [
      { schluessel: "ziele", daten: { stundenMonat: 40, einsaetzeMonat: -3, stundenJahr: 1e9, einsaetzeJahr: "viele", fremd: 1 }, geaendert: 1, geloescht: 0, basis: 0 },
    ]);
    expect(r.abgelehnt).toEqual([]);
    const neu = await abgleich(token, 0, []);
    const z = neu.datensaetze.find((d) => d.schluessel === "ziele");
    expect(z?.daten).toEqual({ stundenMonat: 40, einsaetzeMonat: 0, stundenJahr: 8784, einsaetzeJahr: 0 });
  });

  it("Material, Checklisten und Nachweise: gleicht sie ab und lässt sie löschen", async () => {
    const { token } = await neuesKonto();
    const material = [{ name: "Pflaster", menge: 2, aufgefuellt: true }, { name: "AED-Pads", menge: 1 }, { name: " ", menge: 1 }, { name: "Falsch", menge: -1 }];
    const liste = { id: "falsch", name: " Fahrzeugcheck ", punkte: [{ text: "Tank", erledigt: true }, { text: " " }], beiDienstbeginn: true, verlauf: [10, 20, "x", -1], erstellt: 1, geaendert: 2 };
    const r = await abgleich(token, 0, [
      { schluessel: "einsatz:e1", daten: { ...einsatz("e1"), material }, geaendert: 1000, geloescht: 0, basis: 0 },
      { schluessel: "checkliste:l1", daten: liste, geaendert: 1000, geloescht: 0, basis: 0 },
      { schluessel: "nachweis:n1", daten: { titel: "Kurs", stunden: -4, gueltigBis: "2027-06-01", erinnerungTage: 9999, erstellt: 1, geaendert: 2 }, geaendert: 1000, geloescht: 0, basis: 0 },
      { schluessel: "nachweis:n2", daten: { titel: " " }, geaendert: 1000, geloescht: 0, basis: 0 },
    ]);
    expect(r.abgelehnt.map((x) => x.schluessel)).toEqual(["nachweis:n2"]);
    const daten = (await abgleich(token, 0)).datensaetze;
    const hole = (s: string) => daten.find((d) => d.schluessel === s)?.daten;
    expect(hole("einsatz:e1")).toMatchObject({ material: [{ name: "Pflaster", menge: 2, aufgefuellt: true }, { name: "AED-Pads", menge: 1 }] });
    expect(hole("checkliste:l1")).toEqual({ id: "l1", name: "Fahrzeugcheck", punkte: [{ text: "Tank", erledigt: true }], beiDienstbeginn: true, verlauf: [20, 10], erstellt: 1, geaendert: 2 });
    expect(hole("nachweis:n1")).toEqual({ id: "n1", titel: "Kurs", datum: "", gueltigBis: "2027-06-01", erinnerungTage: 365, erstellt: 1, geaendert: 2 });
    const weg = await abgleich(token, 3, [
      { schluessel: "checkliste:l1", daten: null, geaendert: 5000, geloescht: 5000, basis: 2 },
      { schluessel: "nachweis:n1", daten: null, geaendert: 5000, geloescht: 5000, basis: 3 },
    ]);
    expect(weg.abgelehnt).toEqual([]);
  });

  it("Löschen: Papierkorb und Grabsteine", async () => {
    const { token } = await neuesKonto();
    await abgleich(token, 0, [
      { schluessel: "einsatz:e1", daten: einsatz("e1"), geaendert: 1000, geloescht: 0, basis: 0 },
      { schluessel: "dienst:d1", daten: { beginn: "2026-12-05T18:00", ende: "2026-12-06T06:00", besatzung: ["Anna Beispiel"] }, geaendert: 1000, geloescht: 0, basis: 0 },
    ]);
    const r = await abgleich(token, 2, [
      { schluessel: "einsatz:e1", daten: einsatz("e1"), geaendert: 5000, geloescht: 5000, basis: 1 },
      { schluessel: "dienst:d1", daten: null, geaendert: 5000, geloescht: 5000, basis: 2 },
      { schluessel: "liste:orte", daten: null, geaendert: 5000, geloescht: 5000, basis: 0 },
    ]);
    expect(r.angenommen.map((x) => x.schluessel)).toEqual(["einsatz:e1", "dienst:d1"]);
    expect(r.abgelehnt.map((x) => x.schluessel)).toEqual(["liste:orte"]);
    const neu = await abgleich(token, 0);
    expect(neu.datensaetze.map((d) => [d.schluessel, d.geloescht > 0, d.daten === null])).toEqual([
      ["einsatz:e1", true, false],
      ["dienst:d1", true, true],
    ]);
    const info = await jsonAnfrage<{ anzahl: Record<string, number> }>("/api/v1/konto", "GET", undefined, token);
    expect(info.daten.anzahl).toMatchObject({ einsaetze: 0, papierkorb: 1, dienste: 0 });
  });

  it("löscht Konten, die ein Jahr lang niemand benutzt hat", async () => {
    const alt = await neuesKonto();
    const aktiv = await neuesKonto();
    await abgleich(alt.token, 0, [{ schluessel: "einsatz:e1", daten: einsatz("e1"), geaendert: 1000, geloescht: 0, basis: 0 }]);
    const verzeichnis = env.VERZEICHNIS.get(env.VERZEICHNIS.idFromName("haupt"));
    const vorher = await verzeichnis.anzahlKonten();
    const stub = (konto: string) => env.KONTEN.get(env.KONTEN.idFromName(konto));
    const zuletztBenutzt = (konto: string, vorTagen: number) =>
      runInDurableObject(stub(konto), (k: Konto, state) => {
        const zeit = String(Date.now() - vorTagen * TAG_MS);
        state.storage.sql.exec("UPDATE meta SET wert = ? WHERE schluessel = 'benutzt'", zeit);
        (k as unknown as { meta: Map<string, string> }).meta.set("benutzt", zeit);
      });
    await zuletztBenutzt(alt.konto, UNGENUTZT_TAGE + 1);
    await zuletztBenutzt(aktiv.konto, UNGENUTZT_TAGE - 1);
    expect(await runDurableObjectAlarm(stub(alt.konto))).toBe(true);
    expect(await runDurableObjectAlarm(stub(aktiv.konto))).toBe(true);

    expect((await anfrage("/api/v1/konto", { token: alt.token })).status).toBe(401);
    expect(await runInDurableObject(stub(alt.konto), (_k, state) => state.storage.sql.databaseSize)).toBeLessThan(20_000);
    expect(await verzeichnis.anzahlKonten()).toBe(vorher - 1);
    // Das andere Konto bleibt; jede Benutzung schiebt das Löschen wieder ein Jahr hinaus.
    expect((await anfrage("/api/v1/konto", { token: aktiv.token })).status).toBe(200);
    const benutzt = await runInDurableObject(stub(aktiv.konto), (_k, state) =>
      Number(state.storage.sql.exec<{ wert: string }>("SELECT wert FROM meta WHERE schluessel = 'benutzt'").one().wert),
    );
    expect(Date.now() - benutzt).toBeLessThan(60_000);
  });

  it("prüft Schlüssel und Inhalte und kappt Zeitstempel aus der Zukunft", async () => {
    const { token } = await neuesKonto();
    const r = await abgleich(token, 0, [
      { schluessel: "einsatz:../x", daten: einsatz("x"), geaendert: 1, geloescht: 0, basis: 0 },
      { schluessel: "geheim", daten: {}, geaendert: 1, geloescht: 0, basis: 0 },
      { schluessel: "einsatz:ok", daten: "kein Objekt", geaendert: 1, geloescht: 0, basis: 0 },
      { schluessel: "einsatz:ok", daten: einsatz("anders", { erstellt: 5 }), geaendert: 9_999_999_999_999, geloescht: 0, basis: 0 },
    ]);
    expect(r.abgelehnt.map((x) => x.grund)).toEqual(["unbekannter_schluessel", "unbekannter_schluessel", "ungueltig: Daten fehlen"]);
    const alles = await abgleich(token, 0);
    expect(alles.datensaetze).toHaveLength(1);
    expect(alles.datensaetze[0]!.daten).toMatchObject({ id: "ok", erstellt: 5 });
    expect(alles.datensaetze[0]!.geaendert).toBeLessThanOrEqual(Date.now());
    const kaputt = await anfrage("/api/v1/abgleich", { method: "POST", token, body: "{kein json" });
    expect(kaputt.status).toBe(400);
  });

  it("liefert große Bestände in Seiten", async () => {
    const { token } = await neuesKonto();
    const anzahl = SEITE + 120;
    const aenderungen = Array.from({ length: anzahl }, (_, i) => ({
      schluessel: `einsatz:e${i}`,
      daten: einsatz(`e${i}`, { nummer: String(i) }),
      geaendert: 1000,
      geloescht: 0,
      basis: 0,
    }));
    await abgleich(token, 0, aenderungen);
    const s1 = await abgleich(token, 0);
    expect([s1.datensaetze.length, s1.mehr, s1.vollstaendig, s1.stand]).toEqual([SEITE, true, true, SEITE]);
    const s2 = await abgleich(token, s1.stand);
    expect([s2.datensaetze.length, s2.mehr, s2.vollstaendig, s2.stand]).toEqual([120, false, false, anzahl]);
    const nummern = new Set([...s1.datensaetze, ...s2.datensaetze].map((d) => (d.daten as { nummer: string }).nummer));
    expect(nummern.size).toBe(anzahl);
  });

  it("Einstellungen: KI darf sensible Felder nur mit Freigabe sehen", async () => {
    const { token } = await neuesKonto();
    const r = await jsonAnfrage<{ ki_sensibel: boolean }>("/api/v1/konto/einstellungen", "PUT", { ki_sensibel: true }, token);
    expect(r.daten.ki_sensibel).toBe(true);
    const z = await jsonAnfrage("/api/v1/konto/einstellungen", "PUT", { zeitzone: "Mars/Olympus" }, token);
    expect(z.status).toBe(400);
  });
});
