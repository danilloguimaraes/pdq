// "R$ {valor} por {N} partidas" (05-ux, Convenções: Mensalidade; RN-81). N vem sempre do servidor, calculado na hora.
import { reais } from "./dinheiro.ts";

/** "R$ 80,00 por 5 partidas", "R$ 80,00 por 1 partida" ou "R$ 80,00, nenhuma partida em 11/2026". */
export function porPartidas(centavos: number, n: number, mes: string): string {
  const valor = reais(centavos);
  if (n === 0) {
    return `${valor}, nenhuma partida em ${mes}`;
  }
  return n === 1 ? `${valor} por 1 partida` : `${valor} por ${String(n)} partidas`;
}
