// Rotas /__teste do pdq-aceitacao.jar (C-15): relógio, usuários e limpeza do banco.
import type { Page } from "@playwright/test";
import { APLICACAO } from "../ambiente/config.ts";

/** "Hoje" padrão do plano de testes (08, Relógio). */
export const AGORA_PADRAO = "2026-12-16T10:00:00-03:00";

async function chamar(metodo: string, caminho: string, corpo?: unknown): Promise<Response> {
  const init: RequestInit = { method: metodo };
  if (corpo !== undefined) {
    init.headers = { "Content-Type": "application/json" };
    init.body = JSON.stringify(corpo);
  }
  const resposta = await fetch(`${APLICACAO.url}${caminho}`, init);
  if (!resposta.ok) {
    throw new Error(`${metodo} ${caminho} respondeu ${String(resposta.status)}`);
  }
  return resposta;
}

export async function limparBanco(): Promise<void> {
  await chamar("POST", "/__teste/banco/limpar");
}

export async function ajustarRelogio(agora: string): Promise<void> {
  await chamar("PUT", "/__teste/relogio", { agora });
}

export async function lerRelogio(): Promise<string> {
  const resposta = await chamar("GET", "/__teste/relogio");
  const corpo = (await resposta.json()) as { agora: string };
  return corpo.agora;
}

/** Usuários da massa base (e-mails fictícios; o login com Google não é exercitado nos CTs, só o que vem depois). */
export const EMAIL_ORGANIZADOR = "organizador@pdq.teste";
export const EMAIL_ANTIGO = "antigo@pdq.teste";

export async function criarUsuario(
  email: string,
  papeis: string[],
  ativo = true,
  nome: string | null = null,
): Promise<void> {
  await chamar("POST", "/__teste/usuarios", { email, nome, papeis, ativo });
}

/**
 * Faz o que a volta do Google faz, sem o Google: abre a sessão do usuário cadastrado no navegador da página e passa
 * por T-01 com `?google=ok`, como o redirecionamento do servidor. A tela pedida antes (`retorno` de T-01) é guardada
 * como o botão "Entrar com Google" a guardaria.
 */
export async function abrirSessaoDeTeste(page: Page, email = EMAIL_ORGANIZADOR): Promise<void> {
  if (!page.url().startsWith(APLICACAO.url)) {
    await page.goto("/entrar");
  }
  const retorno = new URL(page.url()).searchParams.get("retorno");
  await page.evaluate((valor) => {
    if (valor === null) {
      window.sessionStorage.removeItem("pdq.retorno");
    } else {
      window.sessionStorage.setItem("pdq.retorno", valor);
    }
  }, retorno);
  const resposta = await page.request.post("/__teste/entrar", { data: { email } });
  if (!resposta.ok()) {
    throw new Error(`POST /__teste/entrar respondeu ${String(resposta.status())}`);
  }
  await page.goto("/entrar?google=ok");
}
