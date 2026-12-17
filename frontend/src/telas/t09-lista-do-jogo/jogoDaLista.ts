// Jogo de T-09 e T-10: consulta pelo id da rota e o título "qui, 10/12/2026 · Fair Play".
import { useQuery } from "@tanstack/react-query";
import { useParams } from "react-router";
import { chaveDoJogo, verJogo, type JogoCompleto } from "../../api/jogos.ts";
import { dataComDiaDaSemana } from "../../util/datas.ts";

/** Título do jogo: "qui, 10/12/2026 · Fair Play". */
export function tituloDoJogo(jogo: JogoCompleto): string {
  return `${dataComDiaDaSemana(jogo.data)} · ${jogo.local.nome}`;
}

/** Carrega o jogo de T-09 e T-10. Jogo de outra origem ou inexistente volta a T-08. */
export function useJogoDaLista() {
  const { id } = useParams();
  const jogoId = Number(id);
  const consulta = useQuery({
    queryKey: chaveDoJogo(jogoId),
    queryFn: () => verJogo(jogoId),
    enabled: Number.isInteger(jogoId) && jogoId > 0,
  });
  return { jogoId, consulta };
}
