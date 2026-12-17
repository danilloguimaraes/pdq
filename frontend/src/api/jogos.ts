// Contratos dos jogos (07: CT-API-13 a CT-API-17, CT-API-53) e leitura dos dias de jogo (CT-API-52, GET).
import { requisitar } from "./cliente.ts";

export type Origem = "sistema" | "migracao";
export type SituacaoDoJogo = "aberto" | "conferido";

export interface LocalDoJogo {
  id: number;
  nome: string;
}

/** Jogo de CT-API-14, CT-API-16 e CT-API-53. `contaNasPartidas` é nulo no migrado. */
export interface JogoResumo {
  id: number;
  data: string;
  local: LocalDoJogo;
  origem: Origem;
  situacao: SituacaoDoJogo;
  contaNasPartidas: boolean | null;
  partidaAvulsa: boolean;
}

export interface JogoNaLista extends JogoResumo {
  presentes: number;
  faltas: number;
  reservas: number;
}

export interface PresencaNoJogo {
  jogador: { id: number; nome: string };
  secao: "goleiro_fixo" | "linha" | "reserva" | null;
  numero: number | null;
  nomeComoEscrito: string | null;
  situacao: "presente" | "falta" | "reserva";
  anotacao: string | null;
}

export interface JogoCompleto extends JogoResumo {
  presencas: PresencaNoJogo[];
  totais: { presentes: number; faltas: number; reservas: number };
  versaoAtual: { id: number; texto: string; confirmadaEm: string } | null;
  versoesAnteriores: { id: number; texto: string; confirmadaEm: string; substituidaEm: string }[];
}

/** Jogo já gravado na data (409 `confirmacao_necessaria` + `jogo_na_data`, RN-13). */
export interface JogoNaData {
  id: number;
  data: string;
  local: LocalDoJogo;
  origem: Origem;
  situacao: SituacaoDoJogo;
}

export type NomeDoDia = "segunda" | "terca" | "quarta" | "quinta" | "sexta" | "sabado" | "domingo";

export interface DiasDeJogo {
  id: number;
  vigenteDesde: string;
  dias: NomeDoDia[];
  vigente: boolean;
}

export interface FiltroDeJogos {
  de?: string;
  ate?: string;
  origem?: Origem;
  situacao?: SituacaoDoJogo;
}

export const CHAVE_JOGOS = ["jogos"] as const;
export const CHAVE_DIAS_DE_JOGO = ["dias-de-jogo"] as const;

export function chaveDoJogo(id: number) {
  return ["jogo", id] as const;
}

export function listarJogos(filtro: FiltroDeJogos = {}): Promise<JogoNaLista[]> {
  const parametros = new URLSearchParams();
  for (const [nome, valor] of Object.entries(filtro)) {
    if (typeof valor === "string" && valor !== "") {
      parametros.set(nome, valor);
    }
  }
  const consulta = parametros.toString();
  return requisitar<JogoNaLista[]>(
    "GET",
    consulta === "" ? "/api/jogos" : `/api/jogos?${consulta}`,
  );
}

export function verJogo(id: number): Promise<JogoCompleto> {
  return requisitar<JogoCompleto>("GET", `/api/jogos/${String(id)}`);
}

export function abrirJogo(pedido: {
  data: string;
  localId: number;
  contaNasPartidas: boolean;
  confirmar: boolean;
}): Promise<JogoResumo> {
  return requisitar<JogoResumo>("POST", "/api/jogos", pedido);
}

export function editarJogo(
  id: number,
  pedido: { data: string; localId: number; confirmar: boolean },
): Promise<JogoResumo> {
  return requisitar<JogoResumo>("PUT", `/api/jogos/${String(id)}`, pedido);
}

export function excluirJogo(id: number): Promise<void> {
  return requisitar("DELETE", `/api/jogos/${String(id)}`);
}

export function marcarContaNasPartidas(id: number, contaNasPartidas: boolean): Promise<JogoResumo> {
  return requisitar<JogoResumo>("PUT", `/api/jogos/${String(id)}/conta-nas-partidas`, {
    contaNasPartidas,
  });
}

export function listarDiasDeJogo(): Promise<DiasDeJogo[]> {
  return requisitar<DiasDeJogo[]>("GET", "/api/dias-de-jogo");
}
