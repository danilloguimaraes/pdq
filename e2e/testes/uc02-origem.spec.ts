// UC-02 Origem do jogador: campo opcional "Origem" no cadastro e na edição de T-04, mostrado na ficha.
// CT-A211 e CT-A212 (08-plano-testes.md).
import { expect, test } from "@playwright/test";
import { criarMassaBase } from "../apoio/massa-base.ts";
import { criarJogador, jogadoresChamados, origemGravada } from "../apoio/jogadores-massa.ts";
import {
  abrirCadastro,
  abrirJogador,
  entrarComoOrganizador,
  linhasDoJogador,
  mensagem,
  salvarDados,
} from "../apoio/jogadores-tela.ts";
import { TEXTOS_JOGADORES as T } from "../apoio/jogadores-textos.ts";

const ORIGEM = "Origem";
const AJUDA = "De onde o jogador veio, por exemplo Appito.";

test.beforeEach(async () => {
  await criarMassaBase();
});

test("CT-A211 cadastra Josue com origem Appito e a ficha mostra a origem", async ({ page }) => {
  await entrarComoOrganizador(page);
  await abrirCadastro(page);

  const origem = page.getByLabel(ORIGEM, { exact: true });
  await expect(origem).toHaveValue("");
  await expect(origem).toHaveAccessibleDescription(AJUDA);
  await page.getByLabel(T.nome, { exact: true }).fill("Josue");
  await origem.fill("  Appito ");
  await salvarDados(page).click();
  await expect(mensagem(page, T.jogadorCadastrado)).toBeVisible();

  const [gravado] = await jogadoresChamados("Josue");
  expect(gravado).toBeDefined();
  const id = gravado?.id ?? 0;
  expect(await origemGravada(id)).toBe("Appito");

  await linhasDoJogador(page, "Josue").getByRole("link", { name: "Josue", exact: true }).click();
  await expect(page.getByRole("heading", { level: 1, name: "Josue", exact: true })).toBeVisible();
  await expect(page.getByText("Origem: Appito", { exact: true })).toBeVisible();
  await expect(page.getByLabel(ORIGEM, { exact: true })).toHaveValue("Appito");
});

test("CT-A212 sem origem a ficha não mostra a linha; editar grava e limpar apaga", async ({
  page,
}) => {
  const id = await criarJogador({ nome: "Rui" });
  await entrarComoOrganizador(page);
  await abrirJogador(page, id, "Rui");
  await expect(page.getByText(/^Origem:/)).toHaveCount(0);

  const origem = page.getByLabel(ORIGEM, { exact: true });
  await origem.fill("Indicação");
  await salvarDados(page).click();
  await expect(mensagem(page, T.alteracoesSalvas)).toBeVisible();
  await expect(page.getByText("Origem: Indicação", { exact: true })).toBeVisible();
  expect(await origemGravada(id)).toBe("Indicação");

  await origem.fill("");
  await salvarDados(page).click();
  await expect(page.getByText(/^Origem:/)).toHaveCount(0);
  expect(await origemGravada(id)).toBeNull();
});
