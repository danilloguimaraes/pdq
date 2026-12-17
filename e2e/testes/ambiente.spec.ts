// Fumaça do ambiente de aceitação (fatia base): aplicação, banco, relógio, LLM falso e navegador.
import { expect, test } from "@playwright/test";
import { contarTabelas } from "../apoio/banco.ts";
import { chamadas } from "../apoio/llm-falso.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import { AGORA_PADRAO, lerRelogio } from "../apoio/suporte.ts";

test("ambiente de aceitação sobe com banco, relógio, LLM falso e SPA", async ({ page }) => {
  await criarMassaBase();

  expect(Date.parse(await lerRelogio())).toBe(Date.parse(AGORA_PADRAO));

  const contagens = await contarTabelas();
  expect(contagens.usuario).toBe(2);
  expect(contagens.local).toBe(1);
  expect(contagens.configuracao_valor).toBe(2);
  expect(contagens.configuracao_dias_jogo).toBe(1);
  expect(contagens.jogador).toBe(0);

  expect(await chamadas()).toEqual([]);

  await page.goto("/");
  await expect(page).toHaveTitle("pdq");
});
