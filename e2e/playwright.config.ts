// Aceitação n2n (ADR-10): Chromium, ambiente subido por ambiente/subir.ts.
import { defineConfig, devices } from "@playwright/test";
import { APLICACAO } from "./ambiente/config.ts";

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
