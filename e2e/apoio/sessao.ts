// Entrada, saída, menu e relógio da sessão (UC-01, ADR-07), pela interface.
import { expect, type Locator, type Page } from "@playwright/test";
import { ajustarRelogio, lerRelogio, senhaDeTeste } from "./suporte.ts";
import { TEXTOS } from "./textos.ts";

export interface TelaDeEntrada {
  titulo: Locator;
  usuario: Locator;
  senha: Locator;
  entrar: Locator;
}

/** Elementos de T-01 Entrada, pelos nomes do protótipo (t01-entrada.html). */
export function telaDeEntrada(page: Page): TelaDeEntrada {
  return {
    titulo: page.getByRole("heading", { name: TEXTOS.t01.titulo, exact: true }),
    usuario: page.getByLabel(TEXTOS.t01.usuario, { exact: true }),
    senha: page.getByLabel(TEXTOS.t01.senha, { exact: true }),
    entrar: page.getByRole("button", { name: TEXTOS.t01.entrar, exact: true }),
  };
}

/** Confere que a página está em T-01 (`/entrar?retorno=...`). */
export async function esperarTelaDeEntrada(page: Page): Promise<void> {
  await expect(page).toHaveURL((url) => url.pathname === "/entrar");
  await expect(telaDeEntrada(page).titulo).toBeVisible();
}

/** Preenche usuário e senha em T-01 e pede para entrar. Não confere o resultado. */
export async function informarCredenciais(page: Page, login: string, senha: string): Promise<void> {
  const tela = telaDeEntrada(page);
  await expect(tela.titulo).toBeVisible();
  await tela.usuario.fill(login);
  await tela.senha.fill(senha);
  await tela.entrar.click();
}

/**
 * Espera a tela de destino do login carregar: o menu autenticado e o título da tela visíveis,
 * e a rede parada. Assim um ajuste de relógio logo depois não cai antes das chamadas da tela.
 */
export async function esperarTelaAutenticada(page: Page): Promise<void> {
  await expect(page).not.toHaveURL((url) => url.pathname === "/entrar");
  await expect(itemDoMenu(page, TEXTOS.menu.sair)).toBeVisible();
  await expect(page.getByRole("heading", { level: 1 }).first()).toBeVisible();
  await page.waitForLoadState("networkidle");
}

/** Abre o sistema, entra como "organizador" e espera T-02 carregar. */
export async function entrarComoOrganizador(page: Page): Promise<void> {
  await page.goto("/");
  await esperarTelaDeEntrada(page);
  await informarCredenciais(page, "organizador", senhaDeTeste());
  await expect(page).toHaveURL((url) => url.pathname === "/");
  await expect(page.getByRole("heading", { name: TEXTOS.t02.titulo, exact: true })).toBeVisible();
  await esperarTelaAutenticada(page);
}

/** Entra de novo a partir de T-01 já aberta (ex.: depois da sessão expirada) e espera a tela de retorno. */
export async function entrarDeNovo(page: Page): Promise<void> {
  await informarCredenciais(page, "organizador", senhaDeTeste());
  await esperarTelaAutenticada(page);
}

export function menuPrincipal(page: Page): Locator {
  return page.getByRole("navigation", { name: TEXTOS.menu.rotulo });
}

/** Item do menu lateral, como link (protótipo) ou botão. */
export function itemDoMenu(page: Page, nome: string): Locator {
  const menu = menuPrincipal(page);
  return menu
    .getByRole("link", { name: nome, exact: true })
    .or(menu.getByRole("button", { name: nome, exact: true }));
}

export async function sair(page: Page): Promise<void> {
  await itemDoMenu(page, TEXTOS.menu.sair).click();
  await esperarTelaDeEntrada(page);
}

/** Avança o relógio da aplicação (parado) pelo número de minutos indicado. */
export async function avancarRelogio(minutos: number): Promise<void> {
  const agora = Date.parse(await lerRelogio());
  await ajustarRelogio(new Date(agora + minutos * 60_000).toISOString());
}

/** 8 h e 1 min: passa do limite de inatividade (PDQ_SESSAO_INATIVIDADE = 8 h, ADR-07). */
export const ALEM_DO_LIMITE_MIN = 8 * 60 + 1;
/** 7 h e 59 min: ainda dentro do limite. */
export const DENTRO_DO_LIMITE_MIN = 7 * 60 + 59;

interface ComCookies {
  storageState(): Promise<{ cookies: { name: string; value: string }[] }>;
}

/** Valor do cookie XSRF-TOKEN do contexto (navegador ou API), para operações que mudam estado. */
export async function tokenCsrf(contexto: ComCookies): Promise<string | undefined> {
  const estado = await contexto.storageState();
  return estado.cookies.find((cookie) => cookie.name === "XSRF-TOKEN")?.value;
}
