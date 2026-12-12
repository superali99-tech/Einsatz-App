import { cloudflareTest } from "@cloudflare/vitest-plugin";
import { defineConfig } from "vitest/config";

export default defineConfig({
  plugins: [
    cloudflareTest({
      wrangler: { configPath: "./wrangler.jsonc" },
      miniflare: {
        // DATENORT leer: workerd kennt lokal keine EU-Beschränkung (gibt es nur bei Cloudflare).
        bindings: { EINRICHTUNGSSCHLUESSEL: "test-schluessel-1234", HOECHSTENS_KONTEN: "1000", DATENORT: "" },
      },
    }),
  ],
});
