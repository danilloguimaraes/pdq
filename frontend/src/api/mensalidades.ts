// Contratos de T-12 (07: CT-API-23 Prévia de mensalidades e CT-API-24 Gerar mensalidades).
import { requisitar } from "./cliente.ts";

export interface JogadorCitado {
  id: number;
  nome: string;
}

export interface BeneficioAplicado {
  percentual: number;
  contribuicao: string;
}

/** Partida do mês (RN-81): um jogo que conta ou um dia de jogo sem jogo (`jogo` nulo). */
export interface PartidaDoMes {
  data: string;
  situacao: "realizada" | "prevista";
  jogo: { id: number; local: { id: number; nome: string }; partidaAvulsa: boolean } | null;
}

export interface PartidasDoMes {
  n: number;
  itens: PartidaDoMes[];
}

export interface LinhaVaiReceber {
  jogador: JogadorCitado;
  valorCheioCentavos: number;
  beneficio: BeneficioAplicado | null;
  valorCentavos: number;
  isenta: boolean;
  vencimento: string;
}

export interface LinhaJaTem {
  jogador: JogadorCitado;
  cobrancaId: number;
  situacao: "aberta" | "paga" | "dispensada";
  isenta: boolean;
}

export type AlertaDaPrevia =
  { codigo: "mensalista_goleiro"; jogador: JogadorCitado } | { codigo: "sem_dias_de_jogo" };

export interface PreviaDeMensalidades {
  mes: string;
  configuracao: { id: number; valorCentavos: number; diaVencimento: number };
  partidas: PartidasDoMes;
  vaoReceber: LinhaVaiReceber[];
  totalCentavos: number;
  jaTem: LinhaJaTem[];
  alertas: AlertaDaPrevia[];
}

export interface GeracaoDeMensalidades {
  mes?: string;
  geradas: number;
  isentas: number;
}

export function chaveDaPrevia(mes: string) {
  return ["mensalidades", "previa", mes] as const;
}

/** CT-API-23. `mes` em aaaa-mm. */
export function buscarPrevia(mes: string): Promise<PreviaDeMensalidades> {
  return requisitar<PreviaDeMensalidades>(
    "GET",
    `/api/mensalidades/previa?mes=${encodeURIComponent(mes)}`,
  );
}

/** CT-API-24. `mes` em aaaa-mm. */
export function gerarMensalidades(mes: string): Promise<GeracaoDeMensalidades> {
  return requisitar<GeracaoDeMensalidades>("POST", "/api/mensalidades", { mes });
}
