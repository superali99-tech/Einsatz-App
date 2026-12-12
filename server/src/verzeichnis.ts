/**
 * Verzeichnis (ein einziges Durable Object für den ganzen Server): zählt die Konten, verwaltet die
 * Kopplungscodes für KI-Verbindungen und bremst Durchprobieren von Codes und Schlüsseln.
 * IP-Adressen werden nur als Prüfsumme und höchstens eine Stunde gespeichert.
 */
import { DurableObject } from "cloudflare:workers";
import type { Umgebung } from "./umgebung";

/** So lange gilt ein Kopplungscode. */
export const KOPPLUNG_GUELTIG_MS = 10 * 60 * 1000;
const FENSTER_MS = 15 * 60 * 1000;
const FEHLVERSUCHE_JE_QUELLE = 10;
const FEHLVERSUCHE_JE_STUNDE = 100;

export type Bremse = "einrichtung" | "kopplung";

export class Verzeichnis extends DurableObject<Umgebung> {
  private sql: SqlStorage;

  constructor(ctx: DurableObjectState, env: Umgebung) {
    super(ctx, env);
    this.sql = ctx.storage.sql;
    this.sql.exec("CREATE TABLE IF NOT EXISTS konten (konto TEXT PRIMARY KEY, erstellt INTEGER NOT NULL)");
    this.sql.exec("CREATE TABLE IF NOT EXISTS kopplung (code TEXT PRIMARY KEY, konto TEXT NOT NULL, ablauf INTEGER NOT NULL)");
    this.sql.exec("CREATE TABLE IF NOT EXISTS fehlversuche (art TEXT NOT NULL, quelle TEXT NOT NULL, zeit INTEGER NOT NULL)");
    this.sql.exec("CREATE INDEX IF NOT EXISTS fehlversuche_zeit ON fehlversuche(zeit)");
  }

  private aufraeumen(jetzt: number) {
    this.sql.exec("DELETE FROM fehlversuche WHERE zeit < ?", jetzt - 60 * 60 * 1000);
    this.sql.exec("DELETE FROM kopplung WHERE ablauf < ?", jetzt);
  }

  private zaehle(sql: string, ...werte: (string | number)[]): number {
    return Number(this.sql.exec<{ n: number }>(sql, ...werte).one().n);
  }

  /** Zu viele Fehlversuche (von dieser Quelle oder insgesamt)? */
  gebremst(art: Bremse, quelle: string): boolean {
    const jetzt = Date.now();
    this.aufraeumen(jetzt);
    const jeQuelle = this.zaehle(
      "SELECT COUNT(*) AS n FROM fehlversuche WHERE art = ? AND quelle = ? AND zeit >= ?",
      art,
      quelle,
      jetzt - FENSTER_MS,
    );
    const gesamt = this.zaehle("SELECT COUNT(*) AS n FROM fehlversuche WHERE art = ?", art);
    return jeQuelle >= FEHLVERSUCHE_JE_QUELLE || gesamt >= FEHLVERSUCHE_JE_STUNDE;
  }

  fehlversuch(art: Bremse, quelle: string): void {
    this.sql.exec("INSERT INTO fehlversuche (art, quelle, zeit) VALUES (?, ?, ?)", art, quelle, Date.now());
  }

  /** Meldet ein neues Konto an – falls die Höchstzahl noch nicht erreicht ist. */
  kontoAnmelden(konto: string, hoechstens: number): boolean {
    if (this.zaehle("SELECT COUNT(*) AS n FROM konten") >= hoechstens) return false;
    this.sql.exec("INSERT INTO konten (konto, erstellt) VALUES (?, ?)", konto, Date.now());
    return true;
  }

  kontoAbmelden(konto: string): void {
    this.sql.exec("DELETE FROM konten WHERE konto = ?", konto);
    this.sql.exec("DELETE FROM kopplung WHERE konto = ?", konto);
  }

  anzahlKonten(): number {
    return this.zaehle("SELECT COUNT(*) AS n FROM konten");
  }

  /** Neuer 8-stelliger Kopplungscode für ein Konto (ein älterer Code des Kontos verfällt). */
  kopplungscodeErstellen(konto: string): { code: string; ablauf: number } {
    const jetzt = Date.now();
    this.aufraeumen(jetzt);
    this.sql.exec("DELETE FROM kopplung WHERE konto = ?", konto);
    for (;;) {
      const code = zufallsCode();
      if (this.zaehle("SELECT COUNT(*) AS n FROM kopplung WHERE code = ?", code) > 0) continue;
      const ablauf = jetzt + KOPPLUNG_GUELTIG_MS;
      this.sql.exec("INSERT INTO kopplung (code, konto, ablauf) VALUES (?, ?, ?)", code, konto, ablauf);
      return { code, ablauf };
    }
  }

  /** Löst einen Kopplungscode ein (nur einmal gültig). */
  kopplungscodeEinloesen(eingabe: string, quelle: string): { konto: string } | { fehler: "gebremst" | "falsch" } {
    if (this.gebremst("kopplung", quelle)) return { fehler: "gebremst" };
    const code = eingabe.replace(/[\s-]/g, "");
    const zeile = /^\d{8}$/.test(code)
      ? this.sql.exec<{ konto: string }>("SELECT konto FROM kopplung WHERE code = ? AND ablauf >= ?", code, Date.now()).toArray()[0]
      : undefined;
    if (!zeile) {
      this.fehlversuch("kopplung", quelle);
      return { fehler: "falsch" };
    }
    this.sql.exec("DELETE FROM kopplung WHERE code = ?", code);
    return { konto: zeile.konto };
  }
}

/** Gleichverteilte 8-stellige Zahl (mit führenden Nullen). */
function zufallsCode(): string {
  const grenze = 4_200_000_000; // Vielfaches von 10^8 unter 2^32
  for (;;) {
    const x = crypto.getRandomValues(new Uint32Array(1))[0]!;
    if (x < grenze) return String(x % 100_000_000).padStart(8, "0");
  }
}
