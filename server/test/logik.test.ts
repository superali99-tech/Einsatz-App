import { describe, expect, it } from "vitest";
import { einsatzAus, einsatzJson, leereDaten, normalisieren } from "../src/daten";
import {
  auswerten,
  bestwerte,
  datenPruefen,
  datumAusText,
  fehlendeAngaben,
  isoJahrVon,
  jetztIn,
  kwVon,
  minutenZwischen,
  naechsteEinsatznummer,
  zeitAus,
} from "../src/logik";

const e = (felder: Record<string, unknown>) => einsatzAus({ erstellt: 1, geaendert: 1, ...felder }, 0);

describe("Rechenregeln wie in der App", () => {
  it("nächste Einsatznummer", () => {
    expect(naechsteEinsatznummer([])).toBe("1");
    expect(naechsteEinsatznummer([e({ nummer: "0041", datum: "2026-01-01" })])).toBe("0042");
    expect(naechsteEinsatznummer([e({ nummer: "2026-009", datum: "2026-01-01" })])).toBe("2026-010");
    expect(naechsteEinsatznummer([e({ nummer: "99", datum: "2026-01-01" })])).toBe("100");
    const liste = [
      e({ nummer: "5", datum: "2026-01-01" }),
      e({ nummer: "6", datum: "2026-02-01" }),
      e({ nummer: "7", datum: "2025-01-01" }),
    ];
    expect(naechsteEinsatznummer(liste)).toBe("8");
    expect(naechsteEinsatznummer([e({ nummer: "ohne Zahl", datum: "2026-01-01" })])).toBe("");
    expect(naechsteEinsatznummer([e({ nummer: "12345678901234567890", datum: "2026-01-01" })])).toBe("12345678901234567891");
  });

  it("Kalenderwochen nach ISO", () => {
    expect([kwVon({ j: 2026, m: 1, t: 1 }), isoJahrVon({ j: 2026, m: 1, t: 1 })]).toEqual([1, 2026]);
    expect([kwVon({ j: 2027, m: 1, t: 1 }), isoJahrVon({ j: 2027, m: 1, t: 1 })]).toEqual([53, 2026]);
    expect([kwVon({ j: 2024, m: 12, t: 30 }), isoJahrVon({ j: 2024, m: 12, t: 30 })]).toEqual([1, 2025]);
    expect(kwVon({ j: 2026, m: 12, t: 12 })).toBe(50);
  });

  it("Zeiten und Datum", () => {
    expect(minutenZwischen("23:50", "00:10")).toBe(20);
    expect(minutenZwischen("14:00", "14:00")).toBe(0);
    expect(minutenZwischen("", "14:00")).toBeNull();
    expect(zeitAus("9.05")).toEqual({ h: 9, min: 5 });
    expect(zeitAus("24:00")).toBeNull();
    expect(datumAusText("5.12.2026")).toEqual({ j: 2026, m: 12, t: 5 });
    expect(datumAusText("31.02.2026")).toBeNull();
    expect(datumAusText("2026-12-05")).toEqual({ j: 2026, m: 12, t: 5 });
  });

  it("fehlende Angaben", () => {
    expect(fehlendeAngaben(e({ transport: "Ja" }))).toEqual([
      "Alarmierung",
      "Einsatzart",
      "Status 3",
      "Status 4",
      "Einsatzende",
      "Ort",
      "Krankenhaus",
      "Stichwort",
    ]);
  });

  it("Daten-Check findet Doppelte, Zeiten und Schreibweisen", () => {
    const d = leereDaten();
    d.listen.orte = ["Musterstadt"];
    d.einsaetze = [
      e({ id: "a", nummer: "1", datum: "2026-12-01", alarmzeit: "10:00", status3: "09:50", ort: "musterstadt" }),
      e({ id: "b", nummer: "1", datum: "2026-12-01", alarmzeit: "11:00", ort: "Neudorf" }),
      e({ id: "c", nummer: "2", datum: "2099-01-01" }),
    ];
    const p = datenPruefen(d, { j: 2026, m: 12, t: 12 });
    expect(p.doppelte.map((g) => g.map((x) => x.id).sort())).toEqual([["a", "b"]]);
    expect(p.zeiten.map((z) => [z.einsatz.id, z.grund])).toEqual([["a", "Status 3 vor der Alarmzeit?"]]);
    expect(p.datum.map((z) => z.einsatz.id)).toEqual(["c"]);
    expect(p.schreibweisen).toEqual([{ feld: "orte", von: "musterstadt", nach: "Musterstadt", anzahl: 1 }]);
    expect(p.unbekannt).toEqual([{ feld: "orte", werte: ["Neudorf"] }]);
  });

  it("Statistik und Bestwerte", () => {
    const d = leereDaten();
    d.besatzung = [{ name: "Anna Beispiel", qualifikation: "Notfallsanitäter" }];
    d.einsaetze = [
      e({ nummer: "1", datum: "2026-12-07", alarmzeit: "14:00", status3: "14:02", status4: "14:10", ende: "14:40", person1: "Anna Beispiel", kilometer: 4.5 }),
      e({ nummer: "2", datum: "2026-12-08", alarmzeit: "15:00", status3: "15:05", status4: "15:20", ende: "16:00", einsatzart: "Reanimation" }),
    ];
    const a = auswerten(d.einsaetze, d);
    expect(a.anzahl).toBe(2);
    expect(a.mittel_ausruecken_min).toBe(3.5);
    expect(a.kilometer).toBe(4.5);
    expect(a.haeufigster_wochentag).toBe("Montag");
    expect(a.besatzung.personen[0]).toMatchObject({ kategorie: "Anna Beispiel", anzahl: 1, zusatz: "Notfallsanitäter" });
    const b = bestwerte(d.einsaetze);
    expect(b.find((x) => x.titel === "Schnellstes Ausrücken")?.wert).toBe("2 min");
    expect(b.find((x) => x.titel === "Längste Serie")?.wert).toBe("2 Tage in Folge");
  });

  it("Datensätze werden wie in der App gespeichert", () => {
    const o = normalisieren("einsatz:abc", { nummer: 42, kilometer: "12.5", unbekannt: "weg", notiz: "" }, 7);
    expect(o).toMatchObject({ id: "abc", nummer: "42", kilometer: 12.5, erstellt: 7, geaendert: 7 });
    expect("notiz" in o).toBe(false);
    expect("unbekannt" in o).toBe(false);
    expect(Object.keys(einsatzJson(einsatzAus({ id: "x", kilometer: 3, notiz: "n" }, 0)))).toEqual([
      "id", "nummer", "datum", "alarmzeit", "status3", "status4", "ende", "alarmierung", "einsatzart", "sonderrechte",
      "geschlecht", "altersgruppe", "eigenesFahrzeug", "uebergabeFahrzeug", "weiteresFahrzeug", "ort", "adresse",
      "kilometer", "person1", "person2", "person3", "person4", "transport", "krankenhaus", "rth", "stichwort", "notiz",
      "erstellt", "geaendert",
    ]);
    expect(() => normalisieren("liste:unbekannt", { werte: [] }, 0)).toThrow();
    expect(() => normalisieren("dienst:x", { beginn: "" }, 0)).toThrow();
  });

  it("Ortszeit", () => {
    // 12.12.2026 23:30 UTC = 13.12.2026 00:30 in Berlin
    const t = jetztIn("Europe/Berlin", Date.UTC(2026, 11, 12, 23, 30));
    expect(t).toEqual({ tag: { j: 2026, m: 12, t: 13 }, zeit: { h: 0, min: 30 } });
  });
});
