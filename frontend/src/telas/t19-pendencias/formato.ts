// Jogo e pagamento da pendência como T-19 e D-03 mostram (06-ui: o jogo sempre com data e local).
import type { Pendencia } from "../../api/pendencias.ts";
import { dataComDiaDaSemana, dataCurta } from "../../util/datas.ts";
import { reais } from "../../util/dinheiro.ts";
import { TEXTOS_PENDENCIAS as T } from "./textos.ts";

/** "qui, 10/12/2026 · Fair Play". */
export function textoDoJogoDaPendencia(pendencia: Pendencia): string {
  return `${dataComDiaDaSemana(pendencia.jogo.data)} · ${pendencia.jogo.local.nome}`;
}

/** "10/12/2026 · R$ 25,00 · extrato". */
export function textoDoPagamento(pagamento: Pendencia["pagamentos"][number]): string {
  return `${dataCurta(pagamento.data)} · ${reais(pagamento.valorCentavos)} · ${T.formas[pagamento.forma]}`;
}
