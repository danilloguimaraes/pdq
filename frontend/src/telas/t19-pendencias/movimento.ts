// Partes de "Mover" em D-03 (UC-13 passo 3, A3; RN-60, P-31). A tela informa a parte por destino; cada parte sai
// dos pagamentos atuais da origem, na ordem em que a lista os mostra, e uma parte pode ser dividida entre dois
// pagamentos. O servidor confere tudo de novo (CT-API-32).
import type { DestinoDoMovimento, PagamentoDaPendencia } from "../../api/pendencias.ts";

export interface ParteInformada {
  cobrancaId: number;
  valorCentavos: number;
}

export interface DestinoComLinha {
  destino: DestinoDoMovimento;
  /** Índice da parte na tabela de partes de D-03. */
  linha: number;
}

/**
 * Destinos do pedido, cada um com o pagamento de origem. Nulo quando a soma das partes passa do total dos
 * pagamentos.
 */
export function destinosDoMovimento(
  pagamentos: readonly PagamentoDaPendencia[],
  partes: readonly ParteInformada[],
): DestinoComLinha[] | null {
  const pago = pagamentos.reduce((soma, p) => soma + p.valorCentavos, 0);
  const mover = partes.reduce((soma, p) => soma + p.valorCentavos, 0);
  if (mover > pago) {
    return null;
  }
  const restante = pagamentos.map((p) => ({ id: p.id, valor: p.valorCentavos }));
  const destinos: DestinoComLinha[] = [];
  let indice = 0;
  partes.forEach((parte, linha) => {
    let falta = parte.valorCentavos;
    while (falta > 0) {
      const pagamento = restante[indice];
      if (pagamento === undefined) return;
      const tirar = Math.min(falta, pagamento.valor);
      if (tirar > 0) {
        destinos.push({
          destino: {
            pagamentoId: pagamento.id,
            cobrancaId: parte.cobrancaId,
            valorCentavos: tirar,
          },
          linha,
        });
        pagamento.valor -= tirar;
        falta -= tirar;
      }
      if (pagamento.valor === 0) indice += 1;
    }
  });
  return destinos;
}
