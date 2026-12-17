// Contratos de T-19, D-03, do contador do menu e do bloco de pendências de T-02 (07: CT-API-31 Pendências e
// CT-API-32 Resolver pendência). Cobrança e pagamentos vêm no estado atual (RN-73).
import { requisitar } from "./cliente.ts";
import type { SituacaoDaCobranca } from "./cobrancas.ts";

export interface DispensaDaCobranca {
  motivo: string;
  data: string;
  origem: string;
}

export interface CobrancaDaPendencia {
  id: number;
  valorCentavos: number;
  pagoCentavos: number;
  situacao: SituacaoDaCobranca;
  dispensa: DispensaDaCobranca | null;
}

export interface PagamentoDaPendencia {
  id: number;
  data: string;
  valorCentavos: number;
  forma: "dinheiro" | "extrato";
}

export type DecisaoDaPendencia = "manter" | "dispensar" | "mover";

export interface Pendencia {
  id: number;
  jogo: { id: number; data: string; local: { id: number; nome: string } };
  jogador: { id: number; nome: string };
  cobranca: CobrancaDaPendencia;
  pagamentos: PagamentoDaPendencia[];
  motivo: string;
  criadaEm: string;
  situacao: "aberta" | "resolvida";
  resolucao: DecisaoDaPendencia | null;
  resolvidaEm: string | null;
}

export interface DestinoDoMovimento {
  pagamentoId: number | null;
  cobrancaId: number;
  valorCentavos: number;
}

export interface PedidoDeResolucao {
  resolucao: DecisaoDaPendencia;
  motivo: string | null;
  destinos: DestinoDoMovimento[];
}

export const CHAVE_PENDENCIAS = ["pendencias"] as const;

export function chaveDaLista(incluirResolvidas: boolean) {
  return [...CHAVE_PENDENCIAS, "lista", incluirResolvidas] as const;
}

export const CHAVE_CONTAGEM = [...CHAVE_PENDENCIAS, "contagem"] as const;

/** CT-API-31. */
export function buscarPendencias(incluirResolvidas: boolean): Promise<Pendencia[]> {
  return requisitar<Pendencia[]>(
    "GET",
    `/api/pendencias?incluirResolvidas=${incluirResolvidas ? "true" : "false"}`,
  );
}

/** CT-API-31, contagem. */
export function buscarContagem(): Promise<{ abertas: number }> {
  return requisitar<{ abertas: number }>("GET", "/api/pendencias/contagem");
}

/** CT-API-32. */
export function resolverPendencia(id: number, pedido: PedidoDeResolucao): Promise<unknown> {
  return requisitar<unknown>("POST", `/api/pendencias/${String(id)}/resolucao`, pedido);
}
