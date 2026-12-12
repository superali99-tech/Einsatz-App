import { expect, it } from "vitest";
import * as hauptmodul from "../src/index";

it("exportiert nur Handler – sonst startet der Worker bei Cloudflare nicht", () => {
  for (const [name, wert] of Object.entries(hauptmodul)) {
    const handler = typeof wert === "function" || (name === "default" && typeof wert === "object" && wert !== null);
    expect(handler, `Export „${name}“`).toBe(true);
  }
});
