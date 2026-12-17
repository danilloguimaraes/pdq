// Contrato de presenças por jogador (07: CT-API-40). Totais calculados pelo servidor a cada consulta (RN-62).
import { requisitar } from "./cliente.ts";
import type { LocalDoJogo, Origem } from "./jogos.ts";

export type SituacaoDaPresenca = "presente" | "falta" | "reserva";

export interface JogoDoJogador {
  jogoId: number;
  data: string;
  local: LocalDoJogo;
  origem: Origem;
  situacao: SituacaoDaPresenca;
  partidaAvulsa: boolean;
}

export interface PresencasDoJogador {
  jogador: { id: number; nome: string };
  jogos: JogoDoJogador[];
  totais: { presencas: number; faltas: number; reservas: number };
}

/** Período em aaaa-mm-dd; vazio = sem limite. */
export interface Periodo {
  de?: string;
  ate?: string;
}

export function chaveDasPresencas(jogadorId: number, periodo: Periodo) {
  return ["presencas", jogadorId, periodo] as const;
}

export function presencasDoJogador(
  jogadorId: number,
  periodo: Periodo,
): Promise<PresencasDoJogador> {
  const parametros = new URLSearchParams();
  if (periodo.de !== undefined && periodo.de !== "") parametros.set("de", periodo.de);
  if (periodo.ate !== undefined && periodo.ate !== "") parametros.set("ate", periodo.ate);
  const consulta = parametros.toString();
  const caminho = `/api/jogadores/${String(jogadorId)}/presencas`;
  return requisitar<PresencasDoJogador>(
    "GET",
    consulta === "" ? caminho : `${caminho}?${consulta}`,
  );
}
