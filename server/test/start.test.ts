import { expect, it } from "vitest";
import * as hauptmodul from "../src/index";
import { startseite } from "../src/seiten";
import { jurisdiktion } from "../src/umgebung";
import { anfrage, BASIS } from "./hilfe";

it("exportiert nur Handler – sonst startet der Worker bei Cloudflare nicht", () => {
  for (const [name, wert] of Object.entries(hauptmodul)) {
    const handler = typeof wert === "function" || (name === "default" && typeof wert === "object" && wert !== null);
    expect(handler, `Export „${name}“`).toBe(true);
  }
});

it("speichert Konten standardmäßig nur in der EU", () => {
  expect(jurisdiktion({})).toBe("eu");
  expect(jurisdiktion({ DATENORT: " EU " })).toBe("eu");
  // Leer nur für lokale Tests: workerd kennt keine Jurisdiktionen.
  expect(jurisdiktion({ DATENORT: "" })).toBeNull();
});

it("Startseite: MCP-Adresse, Datenort nur mit EU-Beschränkung, Hinweis auf die Datenschutzerklärung", async () => {
  const r = await anfrage("/");
  expect(r.status).toBe(200);
  const text = await r.text();
  expect(text).toContain(`${BASIS}/mcp`);
  expect(text).toContain("Datenschutzerklärung");
  // In den Tests ist DATENORT leer – dann behauptet die Seite nichts über die EU.
  expect(text).not.toContain("in der EU");
  expect(startseite(BASIS, true)).toContain("nur in Rechenzentren in der EU");
});
