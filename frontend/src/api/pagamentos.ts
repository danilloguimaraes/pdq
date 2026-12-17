// Contratos do pagamento em dinheiro (07: CT-API-28 Pagar em dinheiro e CT-API-29 Excluir pagamento em dinheiro).
import { requisitar } from "./cliente.ts";
import type { PagamentoDaCobranca, SituacaoDaCobranca } from "./cobrancas.ts";

export interface CobrancaAtualizada {
  id: number;
  situacao: SituacaoDaCobranca;
  saldoCentavos: number;
}

export interface PedidoDePagamento {
  data: string | null;
  valorCentavos: number;
  observacao: string | null;
}

export interface PagamentoRegistrado {
  pagamento: PagamentoDaCobranca;
  cobranca: CobrancaAtualizada;
}

/** CT-API-28. */
export function pagarEmDinheiro(
  cobrancaId: number,
  pedido: PedidoDePagamento,
): Promise<PagamentoRegistrado> {
  return requisitar<PagamentoRegistrado>(
    "POST",
    `/api/cobrancas/${String(cobrancaId)}/pagamentos`,
    pedido,
  );
}

/** CT-API-29. */
export function excluirPagamento(
  cobrancaId: number,
  pagamentoId: number,
): Promise<{ cobranca: CobrancaAtualizada }> {
  return requisitar<{ cobranca: CobrancaAtualizada }>(
    "DELETE",
    `/api/cobrancas/${String(cobrancaId)}/pagamentos/${String(pagamentoId)}`,
  );
}
