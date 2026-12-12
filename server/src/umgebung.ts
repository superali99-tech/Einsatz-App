import type { OAuthHelpers } from "@cloudflare/workers-oauth-provider";
import type { Konto } from "./konto";
import type { Verzeichnis } from "./verzeichnis";

/** Bindungen und Einstellungen des Workers (siehe wrangler.jsonc). */
export interface Umgebung {
  KONTEN: DurableObjectNamespace<Konto>;
  VERZEICHNIS: DurableObjectNamespace<Verzeichnis>;
  OAUTH_KV: KVNamespace;
  /** Geheimer Schlüssel zum Anlegen von Konten (wrangler secret put EINRICHTUNGSSCHLUESSEL). */
  EINRICHTUNGSSCHLUESSEL?: string;
  /** Höchstzahl an Konten auf diesem Server (Standard 20). */
  HOECHSTENS_KONTEN?: string;
  /** Vom OAuth-Provider für den defaultHandler bereitgestellt. */
  OAUTH_PROVIDER?: OAuthHelpers;
}

/** Was im OAuth-Token zur KI-Verbindung gespeichert ist. */
export interface KiProps {
  konto: string;
  client: string;
}
