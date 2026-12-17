// Controle do LLM falso (C-16) a partir dos testes.
import { URL_CONTROLE_LLM_FALSO } from "../ambiente/config.ts";
import type { Chamada, Modo, Roteiro } from "../llm-falso/servidor.ts";

async function chamar(metodo: string, caminho: string, corpo?: unknown): Promise<Response> {
  const init: RequestInit = { method: metodo };
  if (corpo !== undefined) {
    init.headers = { "Content-Type": "application/json" };
    init.body = JSON.stringify(corpo);
  }
  const resposta = await fetch(`${URL_CONTROLE_LLM_FALSO}${caminho}`, init);
  if (!resposta.ok) {
    throw new Error(`LLM falso: ${metodo} ${caminho} respondeu ${String(resposta.status)}`);
  }
  return resposta;
}

export async function reiniciarLlmFalso(): Promise<void> {
  await chamar("POST", "/reiniciar");
}

export async function roteirizar(roteiro: Roteiro): Promise<void> {
  await chamar("PUT", "/roteiro", roteiro);
}

export async function mudarModo(modo: Modo, atrasoMs?: number): Promise<void> {
  await chamar("PUT", "/modo", atrasoMs === undefined ? { modo } : { modo, atrasoMs });
}

export async function chamadas(): Promise<Chamada[]> {
  const resposta = await chamar("GET", "/chamadas");
  return (await resposta.json()) as Chamada[];
}

export async function limparChamadas(): Promise<void> {
  await chamar("DELETE", "/chamadas");
}

export { sha256DoConteudo } from "../llm-falso/servidor.ts";
