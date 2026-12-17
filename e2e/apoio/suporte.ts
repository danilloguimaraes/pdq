// Rotas /__teste do pdq-aceitacao.jar (C-15): relógio, usuários e limpeza do banco.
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

export async function criarUsuario(login: string, senha: string, ativo = true): Promise<void> {
  await chamar("POST", "/__teste/usuarios", { login, senha, ativo });
}

/** Senha dos usuários de teste, gerada na execução (playwright.config.ts). */
export function senhaDeTeste(): string {
  const senha = process.env.PDQ_E2E_SENHA;
  if (senha === undefined || senha.length < 15) {
    throw new Error("PDQ_E2E_SENHA ausente ou com menos de 15 caracteres.");
  }
  return senha;
}
