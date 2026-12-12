// Typen für "env" aus "cloudflare:test": dieselben Bindungen wie im Server.
import type { Umgebung } from "../src/umgebung";

declare global {
  namespace Cloudflare {
    interface Env extends Umgebung {}
  }
}
