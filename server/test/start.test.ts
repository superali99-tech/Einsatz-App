import { expect, it } from "vitest";
import * as hauptmodul from "../src/index";
import { jurisdiktion } from "../src/umgebung";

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
