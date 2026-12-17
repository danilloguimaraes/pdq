// Contratos de T-11 (07: CT-API-22 Configurações de valor e CT-API-52 Dias de jogo, POST, PUT e DELETE).
// A leitura dos dias de jogo (CT-API-52, GET) fica em jogos.ts, usada também por D-04 e T-02.
import { requisitar } from "./cliente.ts";
import type { DiasDeJogo, NomeDoDia } from "./jogos.ts";

export type TipoDeValor = "mensalidade" | "avulso";

export interface ConfiguracaoDeValor {
  id: number;
  vigenteDesde: string;
  valorCentavos: number;
  /** Só na mensalidade. */
  diaVencimento?: number;
  vigente: boolean;
  emUso: boolean;
}

export interface ConfiguracoesDeValor {
  mensalidade: ConfiguracaoDeValor[];
  avulso: ConfiguracaoDeValor[];
}

export interface PedidoDeValor {
  tipo: TipoDeValor;
  vigenteDesde: string;
  valorCentavos: number;
  diaVencimento: number | null;
}

export interface PedidoDeDiasDeJogo {
  vigenteDesde: string;
  dias: NomeDoDia[];
}

export const CHAVE_CONFIGURACOES_VALOR = ["configuracoes-valor"] as const;

export function listarConfiguracoesDeValor(): Promise<ConfiguracoesDeValor> {
  return requisitar<ConfiguracoesDeValor>("GET", "/api/configuracoes-valor");
}

export function criarConfiguracaoDeValor(pedido: PedidoDeValor): Promise<ConfiguracaoDeValor> {
  return requisitar<ConfiguracaoDeValor>("POST", "/api/configuracoes-valor", pedido);
}

export function alterarConfiguracaoDeValor(
  id: number,
  pedido: PedidoDeValor,
): Promise<ConfiguracaoDeValor> {
  return requisitar<ConfiguracaoDeValor>("PUT", `/api/configuracoes-valor/${String(id)}`, pedido);
}

export function excluirConfiguracaoDeValor(id: number): Promise<void> {
  return requisitar("DELETE", `/api/configuracoes-valor/${String(id)}`);
}

export function criarDiasDeJogo(pedido: PedidoDeDiasDeJogo): Promise<DiasDeJogo> {
  return requisitar<DiasDeJogo>("POST", "/api/dias-de-jogo", pedido);
}

export function alterarDiasDeJogo(id: number, pedido: PedidoDeDiasDeJogo): Promise<DiasDeJogo> {
  return requisitar<DiasDeJogo>("PUT", `/api/dias-de-jogo/${String(id)}`, pedido);
}

export function excluirDiasDeJogo(id: number): Promise<void> {
  return requisitar("DELETE", `/api/dias-de-jogo/${String(id)}`);
}
