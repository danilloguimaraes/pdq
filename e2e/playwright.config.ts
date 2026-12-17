// Aceitação n2n (ADR-10): Chromium, ambiente subido por ambiente/subir.ts.
import { randomBytes } from "node:crypto";
import { defineConfig, devices } from "@playwright/test";
import { APLICACAO } from "./ambiente/config.ts";

// Senha dos usuários de teste: gerada a cada execução, nunca no repositório (08, Massa base).
process.env.PDQ_E2E_SENHA ??= `e2e-${randomBytes(18).toString("base64url")}`;

export default defineConfig({
  testDir: "testes",
  fullyParallel: false,
  workers: 1,
  forbidOnly: true,
  retries: 0,
  reporter: [["list"]],
  timeout: 60_000,
  use: {
    baseURL: APLICACAO.url,
    locale: "pt-BR",
    timezoneId: "America/Sao_Paulo",
    trace: "retain-on-failure",
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
  webServer: {
    command: "node ambiente/subir.ts",
    url: `${APLICACAO.url}/__teste/relogio`,
    reuseExistingServer: false,
    timeout: 180_000,
    stdout: "pipe",
    stderr: "pipe",
    gracefulShutdown: { signal: "SIGTERM", timeout: 20_000 },
  },
});
