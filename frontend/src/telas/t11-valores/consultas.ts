// Consultas que dependem dos dias de jogo (RN-75: a mudança vale na hora): a lista de T-11, D-04 e T-02, e a
// indicação de partida avulsa dos jogos (T-06, T-08).
import type { QueryClient } from "@tanstack/react-query";
import { CHAVE_DIAS_DE_JOGO, CHAVE_JOGOS } from "../../api/jogos.ts";

export async function atualizarDependentesDosDias(cliente: QueryClient): Promise<void> {
  await cliente.invalidateQueries({ queryKey: CHAVE_DIAS_DE_JOGO });
  void cliente.invalidateQueries({ queryKey: CHAVE_JOGOS });
  void cliente.invalidateQueries({ queryKey: ["jogo"] });
}
