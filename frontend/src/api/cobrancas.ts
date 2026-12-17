// Contratos de T-13, T-15 e do bloco de cobranças de T-02 (07: CT-API-25 Cobranças em aberto, CT-API-26 Resumo e
// CT-API-27 Cobranças do jogador). Pago, saldo, vencida, totais e N vêm do servidor, calculados na hora.
import { requisitar } from "./cliente.ts";

export type TipoDeCobranca = "mensalidade" | "avulso";
export type SituacaoDaCobranca = "aberta" | "paga" | "dispensada";

export interface JogadorDaCobranca {
  id: number;
  nome: string;
}

export interface JogoDaReferencia {
  id: number;
  data: string;
  local: { id: number; nome: string };
}

/** `{mes}` na mensalidade (aaaa-mm) ou `{jogo}` no avulso. */
export interface Referencia {
  mes?: string;
  jogo?: JogoDaReferencia;
}

export interface BeneficioAplicado {
  percentual: number;
  contribuicao: string;
}

export interface CobrancaEmAberto {
  id: number;
  tipo: TipoDeCobranca;
  referencia: Referencia;
  valorCheioCentavos: number;
  beneficio: BeneficioAplicado | null;
  valorCentavos: number;
  pagoCentavos: number;
  saldoCentavos: number;
  vencimento: string;
  vencida: boolean;
  partidas: { n: number } | null;
}

export interface GrupoDoJogador {
  jogador: JogadorDaCobranca;
  cobrancas: CobrancaEmAberto[];
  totalSaldoCentavos: number;
}

export interface CobrancasEmAberto {
  grupos: GrupoDoJogador[];
  totalGeralCentavos: number;
  vencidas: number;
}

export interface ResumoDeCobrancas {
  totalCentavos: number;
  quantidade: number;
  vencidas: number;
}

export interface PagamentoDaCobranca {
  id: number;
  data: string;
  valorCentavos: number;
  forma: "dinheiro" | "extrato";
  entrada: { id: number; data: string; pagador: string | null } | null;
  observacao: string | null;
}

export interface CobrancaDoJogador {
  id: number;
  tipo: TipoDeCobranca;
  referencia: Referencia;
  valorCheioCentavos: number;
  beneficio: BeneficioAplicado | null;
  valorCentavos: number;
  isenta: boolean;
  pagoCentavos: number;
  saldoCentavos: number;
  vencimento: string;
  situacao: SituacaoDaCobranca;
  partidas: { n: number } | null;
  pagamentos: PagamentoDaCobranca[];
  dispensa: { motivo: string; data: string; origem: string } | null;
}

export const CHAVE_COBRANCAS = ["cobrancas"] as const;

export function chaveEmAberto(tipo: TipoDeCobranca | null) {
  return [...CHAVE_COBRANCAS, "em-aberto", tipo ?? "todos"] as const;
}

export const CHAVE_RESUMO = [...CHAVE_COBRANCAS, "resumo"] as const;

export function chaveDoJogador(jogadorId: number) {
  return [...CHAVE_COBRANCAS, "jogador", jogadorId] as const;
}

/** CT-API-25. Sem tipo: todas. */
export function buscarEmAberto(tipo: TipoDeCobranca | null): Promise<CobrancasEmAberto> {
  const consulta = tipo === null ? "" : `?tipo=${tipo}`;
  return requisitar<CobrancasEmAberto>("GET", `/api/cobrancas/em-aberto${consulta}`);
}

/** CT-API-26. */
export function buscarResumo(): Promise<ResumoDeCobrancas> {
  return requisitar<ResumoDeCobrancas>("GET", "/api/cobrancas/em-aberto/resumo");
}

/** CT-API-27, sem filtro: a tela filtra a lista (a isenta é uma "paga" com `isenta`). */
export function buscarDoJogador(jogadorId: number): Promise<CobrancaDoJogador[]> {
  return requisitar<CobrancaDoJogador[]>("GET", `/api/jogadores/${String(jogadorId)}/cobrancas`);
}
