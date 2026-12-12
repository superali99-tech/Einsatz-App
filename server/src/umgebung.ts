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
  /**
   * Wo Konten und Verzeichnis gespeichert werden: „eu“ (Standard) = nur in Rechenzentren in der EU,
   * leer = ohne Einschränkung. Nicht mehr ändern, sobald es Konten gibt – an einem anderen Ort
   * sind es andere, leere Speicher.
   */
  DATENORT?: string;
  /** Vom OAuth-Provider für den defaultHandler bereitgestellt. */
  OAUTH_PROVIDER?: OAuthHelpers;
}

/** Was im OAuth-Token zur KI-Verbindung gespeichert ist. */
export interface KiProps {
  konto: string;
  client: string;
}

/** Speicherort laut DATENORT: Standard „eu“; leer = ohne Einschränkung (null). */
export function jurisdiktion(env: Pick<Umgebung, "DATENORT">): DurableObjectJurisdiction | null {
  const o = (env.DATENORT ?? "eu").trim().toLowerCase();
  return o === "" ? null : (o as DurableObjectJurisdiction);
}

function ort<T extends Rpc.DurableObjectBranded | undefined>(ns: DurableObjectNamespace<T>, env: Umgebung): DurableObjectNamespace<T> {
  const j = jurisdiktion(env);
  return j === null ? ns : ns.jurisdiction(j);
}

/** Das (einzige) Verzeichnis: Konten, Kopplungscodes, Bremse gegen zu viele Versuche. */
export function verzeichnisVon(env: Umgebung): DurableObjectStub<Verzeichnis> {
  const ns = ort(env.VERZEICHNIS, env);
  return ns.get(ns.idFromName("haupt"));
}

/** Ein Konto mit allen seinen Datensätzen. */
export function kontoVon(env: Umgebung, id: string): DurableObjectStub<Konto> {
  const ns = ort(env.KONTEN, env);
  return ns.get(ns.idFromName(id));
}
