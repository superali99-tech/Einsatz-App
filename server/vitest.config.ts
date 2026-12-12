import { cloudflareTest } from "@cloudflare/vitest-plugin";
import { defineConfig } from "vitest/config";

export default defineConfig({
  plugins: [
    cloudflareTest({
      wrangler: { configPath: "./wrangler.jsonc" },
      miniflare: {
        bindings: { EINRICHTUNGSSCHLUESSEL: "test-schluessel-1234", HOECHSTENS_KONTEN: "1000" },
      },
    }),
  ],
});
