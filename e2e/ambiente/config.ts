// Endereços e portas do ambiente de aceitação (07, Implantação; ADR-10).
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

export const RAIZ_DO_REPOSITORIO = resolve(dirname(fileURLToPath(import.meta.url)), "..", "..");

// Porta do Postgres de teste: PDQ_E2E_BANCO_PORTA ou 55442. A 07 previa 55432, ocupada na estação
// por outro projeto; o compose usa a mesma variável.
export const BANCO = {
  host: "127.0.0.1",
  porta: Number(process.env.PDQ_E2E_BANCO_PORTA ?? "55442"),
  nome: "pdq_teste",
  usuario: "pdq_teste",
  senha: "pdq_teste",
} as const;

export const APLICACAO = {
  url: "http://127.0.0.1:18080",
  jar: resolve(RAIZ_DO_REPOSITORIO, "suporte-aceitacao", "target", "pdq-aceitacao.jar"),
} as const;

export const LLM_FALSO = {
  host: "127.0.0.1",
  portaApi: 18081,
  portaControle: 18082,
} as const;

export const URL_LLM_FALSO = `http://${LLM_FALSO.host}:${String(LLM_FALSO.portaApi)}`;
export const URL_CONTROLE_LLM_FALSO = `http://${LLM_FALSO.host}:${String(LLM_FALSO.portaControle)}`;

export const ARQUIVO_COMPOSE = resolve(RAIZ_DO_REPOSITORIO, "e2e", "ambiente", "compose.yml");
export const PROJETO_COMPOSE = "pdq-aceitacao";
