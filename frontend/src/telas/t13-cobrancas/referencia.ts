// Referência da cobrança em T-13 e T-15 (05-ux, UC-11): mensalidade "12/2026"; avulso "qui, 10/12/2026 · Fair Play".
import type { JogoDaReferencia, Referencia } from "../../api/cobrancas.ts";
import { dataComDiaDaSemana, mesExibido } from "../../util/datas.ts";

/** "qui, 10/12/2026 · Fair Play": o jogo é sempre identificado por data e local. */
export function textoDoJogo(jogo: JogoDaReferencia): string {
  return `${dataComDiaDaSemana(jogo.data)} · ${jogo.local.nome}`;
}

/** Mês da mensalidade em mm/aaaa, ou vazio no avulso. */
export function mesDaReferencia(referencia: Referencia): string {
  return referencia.mes === undefined ? "" : mesExibido(referencia.mes);
}
