// Contratos da lista do jogo nos modos registro (UC-05) e substituição (UC-06) (07: CT-API-18 Estruturar,
// CT-API-19 Classificar nomes, CT-API-20 Prévia e CT-API-21 Confirmar ou substituir).
import type { Posicao, Referencia, TipoDeJogador } from "./jogadores.ts";
import { requisitar } from "./cliente.ts";

export type Secao = "goleiro_fixo" | "linha" | "reserva";
export type SituacaoDoItem = "presente" | "falta" | "reserva";
export type Classificacao = "reconhecido" | "duvida" | "novo";

/** Jogador citado pelo casamento de nomes (ADR-06). */
export interface JogadorDoCasamento {
  id: number;
  nome: string;
  tipo: TipoDeJogador;
  ativo: boolean;
  posicaoPadrao: Posicao | null;
}

export interface CadastroSugerido {
  nome: string;
  tipo: TipoDeJogador;
  posicaoPadrao: Posicao | null;
  convidante: Referencia | null;
}

/** Item de CT-API-18. */
export interface ItemEstruturado {
  indice: number;
  secao: Secao;
  numero: number | null;
  nomeComoEscrito: string;
  anotacao: string | null;
  classificacao: Classificacao;
  jogador: JogadorDoCasamento | null;
  candidatos: JogadorDoCasamento[];
  situacao: SituacaoDoItem;
  cadastroSugerido: CadastroSugerido;
}

/** Nome classificado de CT-API-19. */
export interface NomeClassificado {
  nome: string;
  classificacao: Classificacao;
  jogador: JogadorDoCasamento | null;
  candidatos: JogadorDoCasamento[];
}

export interface NovoJogadorDoItem {
  nome: string;
  tipo: TipoDeJogador;
  posicaoPadrao: Posicao | null;
  convidanteId: number | null;
}

/** Item do pedido de prévia e de confirmação. */
export interface ItemDoPedido {
  indice: number;
  secao: Secao;
  numero: number | null;
  nomeComoEscrito: string;
  anotacao: string | null;
  situacao: SituacaoDoItem;
  jogador: { id: number } | { novo: NovoJogadorDoItem } | null;
}

export interface PedidoDeLista {
  texto: string;
  versaoAtualId: number | null;
  itens: ItemDoPedido[];
}

export interface JogadorDaPrevia {
  id: number | null;
  nome: string;
  novo: boolean;
}

export interface CobrancaACriar {
  jogador: JogadorDaPrevia;
  valorCheioCentavos: number;
  beneficio: { percentual: number; contribuicao: string } | null;
  valorCentavos: number;
  isenta: boolean;
  vencimento: string;
}

/** Situação na lista em "Mudam de situação"; `goleiro_fixo` é o goleiro fixo presente. */
export type SituacaoNaLista = SituacaoDoItem | "goleiro_fixo";

export interface MudancaDeSituacao {
  jogador: JogadorDaPrevia;
  de: SituacaoNaLista;
  para: SituacaoNaLista;
}

export interface CobrancaADispensar {
  cobrancaId: number;
  jogador: JogadorDaPrevia;
  valorCentavos: number;
  isenta: boolean;
  motivo: string;
}

export interface PendenciaACriar {
  jogador: JogadorDaPrevia;
  cobrancaId: number;
  pagoCentavos: number;
}

/** Resposta de CT-API-20. Os blocos da substituição vêm vazios no modo registro. */
export interface PreviaDaLista {
  modo: "registro" | "substituicao";
  totais: { presentes: number; faltas: number; reservas: number };
  jogadoresNovos: {
    nome: string;
    tipo: TipoDeJogador;
    posicaoPadrao: Posicao | null;
    convidante: Referencia | null;
    nomeComoEscrito: string;
  }[];
  apelidosNovos: {
    texto: string;
    jogador: JogadorDaPrevia;
    avisoOutroJogador: Referencia | null;
  }[];
  cobrancasACriar: CobrancaACriar[];
  entram: JogadorDaPrevia[];
  saem: JogadorDaPrevia[];
  mudamDeSituacao: MudancaDeSituacao[];
  cobrancasADispensar: CobrancaADispensar[];
  pendenciasACriar: PendenciaACriar[];
}

/** Resposta de CT-API-21. */
export interface ListaConfirmada {
  jogo: { id: number; situacao: "conferido" };
  cobrancasCriadas: number;
  cobrancasIsentas: number;
  cobrancasDispensadas: number;
  pendenciasCriadas: number;
  jogadoresCriados: number;
  apelidosCriados: number;
}

export function estruturarLista(
  jogoId: number,
  texto: string,
  sinal?: AbortSignal,
): Promise<{ itens: ItemEstruturado[] }> {
  return requisitar("POST", `/api/jogos/${String(jogoId)}/estruturacao`, { texto }, sinal);
}

export function classificarNomes(nomes: string[]): Promise<NomeClassificado[]> {
  return requisitar("POST", "/api/casamentos", { nomes });
}

export function previaDaLista(jogoId: number, pedido: PedidoDeLista): Promise<PreviaDaLista> {
  return requisitar("POST", `/api/jogos/${String(jogoId)}/lista/previa`, pedido);
}

export function confirmarLista(jogoId: number, pedido: PedidoDeLista): Promise<ListaConfirmada> {
  return requisitar("POST", `/api/jogos/${String(jogoId)}/lista`, pedido);
}
