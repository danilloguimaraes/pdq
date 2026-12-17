// Endereços e portas do ambiente de aceitação (07, Implantação; ADR-10).
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

export const RAIZ_DO_REPOSITORIO = resolve(dirname(fileURLToPath(import.meta.url)), "..", "..");

// PDQ_E2E_DESLOCAMENTO (padrão 0) desloca todas as portas e o nome do projeto compose, para que
// cópias de trabalho diferentes rodem a aceitação ao mesmo tempo sem disputar portas.
export const DESLOCAMENTO = Number(process.env.PDQ_E2E_DESLOCAMENTO ?? "0");

// Porta do Postgres de teste: PDQ_E2E_BANCO_PORTA ou 55442 + deslocamento. A 07 previa 55432, ocupada
// na estação por outro projeto; o compose usa a mesma variável.
export const BANCO = {
  host: "127.0.0.1",
  porta: Number(process.env.PDQ_E2E_BANCO_PORTA ?? String(55442 + DESLOCAMENTO)),
  nome: "pdq_teste",
  usuario: "pdq_teste",
  senha: "pdq_teste",
} as const;

const PORTA_BASE = 18080 + 10 * DESLOCAMENTO;

export const APLICACAO = {
  porta: PORTA_BASE,
  url: `http://127.0.0.1:${String(PORTA_BASE)}`,
  jar: resolve(RAIZ_DO_REPOSITORIO, "suporte-aceitacao", "target", "pdq-aceitacao.jar"),
} as const;

export const LLM_FALSO = {
  host: "127.0.0.1",
  portaApi: PORTA_BASE + 1,
  portaControle: PORTA_BASE + 2,
} as const;

export const URL_LLM_FALSO = `http://${LLM_FALSO.host}:${String(LLM_FALSO.portaApi)}`;
export const URL_CONTROLE_LLM_FALSO = `http://${LLM_FALSO.host}:${String(LLM_FALSO.portaControle)}`;

export const ARQUIVO_COMPOSE = resolve(RAIZ_DO_REPOSITORIO, "e2e", "ambiente", "compose.yml");
export const PROJETO_COMPOSE =
  DESLOCAMENTO === 0 ? "pdq-aceitacao" : `pdq-aceitacao-${String(DESLOCAMENTO)}`;
