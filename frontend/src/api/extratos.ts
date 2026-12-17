// Contratos de T-16, T-17 e T-18 (07: CT-API-33 a CT-API-39) e a consulta de cobranças em aberto do jogador usada
// em "Adicionar cobrança" (CT-API-25).
import { requisitar } from "./cliente.ts";

export type SituacaoDoExtrato =
  "lendo" | "leitura_falhou" | "nao_conferido" | "com_pendentes" | "conciliado";

export interface Periodo {
  de: string;
  ate: string;
}

export interface JogadorCitado {
  id: number;
  nome: string;
}

export interface ExtratoNaLista {
  id: number;
  nomeArquivo: string;
  enviadoEm: string;
  periodo: Periodo | null;
  situacao: SituacaoDoExtrato;
  contagens: { novas: number; conciliadas: number; ignoradas: number; pendentes: number };
}

/** Referência da cobrança: mês da mensalidade (aaaa-mm) ou jogo do avulso. */
export interface Referencia {
  mes?: string | null;
  jogo?: { id: number; data: string; local: { id: number; nome: string } } | null;
}

export interface CobrancaCitada {
  id: number;
  jogador: JogadorCitado;
  tipo: "avulso" | "mensalidade";
  referencia: Referencia;
  saldoCentavos: number;
}

export interface Lida {
  data: string;
  pagador: string | null;
  valorCentavos: number;
  descricao: string;
}

export interface Corrigida {
  data: string;
  pagador: string | null;
  valorCentavos: number;
}

export interface ParteSugerida {
  cobranca: CobrancaCitada;
  valorCentavos: number;
}

export interface Sugestao {
  jogador: JogadorCitado | null;
  candidatos: JogadorCitado[];
  partes: ParteSugerida[];
}

export interface EntradaNova {
  chave: string;
  lida: Lida;
  possivelRepeticao: boolean;
  sugestao: Sugestao;
}

export interface EntradaJaImportada {
  lida: Lida;
  situacaoGravada: "conciliada" | "ignorada" | "pendente";
}

export interface EntradaPendente {
  entradaId: number;
  lida: Lida;
  corrigida: Corrigida | null;
  sugestao: Sugestao;
}

export interface EntradaFinalizada {
  entradaId: number;
  lida: Lida;
  corrigida: Corrigida | null;
  situacao: "conciliada" | "ignorada";
  jogador: JogadorCitado | null;
  motivoIgnorada: string | null;
  partes: ParteSugerida[];
}

export interface ConferenciaLendo {
  situacao: "lendo";
  iniciadaEm: string;
}

export interface ConferenciaFalhou {
  situacao: "leitura_falhou";
  erro: string;
}

export interface ConferenciaPronta {
  situacao: "pronta";
  periodo: Periodo | null;
  novas: EntradaNova[];
  jaImportadas: EntradaJaImportada[];
  pendentes: EntradaPendente[];
  finalizadas: EntradaFinalizada[];
  semCredito: boolean;
}

export type Conferencia = ConferenciaLendo | ConferenciaFalhou | ConferenciaPronta;

export type Decisao = "conciliar" | "ignorar" | "pendente";

export interface EntradaDoPedido {
  chave?: string;
  entradaId?: number;
  decisao: Decisao;
  corrigida?: { data: string; pagador: string | null; valorCentavos: number | null };
  jogadorPagadorId?: number | null;
  partes?: { cobrancaId: number; valorCentavos: number | null }[];
  motivoIgnorada?: string | null;
}

export interface PedidoDeConciliacao {
  entradas: EntradaDoPedido[];
}

export interface PagamentoPrevisto {
  chave: string | null;
  entradaId: number | null;
  cobranca: CobrancaCitada;
  valorCentavos: number;
  data: string;
  situacaoDepois: "paga" | "aberta";
}

export interface PreviaDaConciliacao {
  conciliadas: number;
  ignoradas: number;
  pendentes: number;
  pagamentos: PagamentoPrevisto[];
  cobrancasQueFicamPagas: CobrancaCitada[];
  cobrancasComSaldo: CobrancaCitada[];
  apelidosNovos: { texto: string; jogador: JogadorCitado }[];
  naoDistribuidos: { chave: string | null; entradaId: number | null; valorCentavos: number }[];
}

export interface ConciliacaoConfirmada {
  pagamentosRegistrados: number;
  entradasConciliadas: number;
  entradasIgnoradas: number;
  entradasPendentes: number;
  apelidosCriados: number;
}

/** Cobrança em aberto de CT-API-25. */
export interface CobrancaEmAberto {
  id: number;
  tipo: "avulso" | "mensalidade";
  referencia: Referencia;
  valorCentavos: number;
  pagoCentavos: number;
  saldoCentavos: number;
  vencimento: string;
}

interface CobrancasEmAberto {
  grupos: { jogador: JogadorCitado; cobrancas: CobrancaEmAberto[] }[];
}

export const CHAVE_EXTRATOS = ["extratos"] as const;

export function chaveDaConferencia(id: number, somentePendentes: boolean) {
  return ["extratos", id, "conferencia", somentePendentes] as const;
}

export function chaveDasCobrancasDoJogador(jogadorId: number) {
  return ["cobrancas", "em-aberto", jogadorId] as const;
}

/** CT-API-33. */
export function listarExtratos(): Promise<ExtratoNaLista[]> {
  return requisitar<ExtratoNaLista[]>("GET", "/api/extratos");
}

/** CT-API-34. */
export function enviarExtrato(arquivo: File): Promise<{ id: number; situacao: string }> {
  const formulario = new FormData();
  formulario.append("arquivo", arquivo);
  return requisitar<{ id: number; situacao: string }>("POST", "/api/extratos", formulario);
}

/** Endereço do arquivo original (CT-API-35). */
export function enderecoDoArquivo(id: number): string {
  return `/api/extratos/${String(id)}/arquivo`;
}

/** CT-API-36. */
export function lerDeNovo(id: number): Promise<{ situacao: string }> {
  return requisitar<{ situacao: string }>("POST", `/api/extratos/${String(id)}/leitura`);
}

/** CT-API-37. Responde 202 enquanto lê e 200 com a conferência pronta ou a falha. */
export function buscarConferencia(id: number, somentePendentes: boolean): Promise<Conferencia> {
  return requisitar<Conferencia>(
    "GET",
    `/api/extratos/${String(id)}/conferencia?somentePendentes=${String(somentePendentes)}`,
  );
}

/** CT-API-38. */
export function previaDaConciliacao(
  id: number,
  pedido: PedidoDeConciliacao,
): Promise<PreviaDaConciliacao> {
  return requisitar<PreviaDaConciliacao>(
    "POST",
    `/api/extratos/${String(id)}/conciliacao/previa`,
    pedido,
  );
}

/** CT-API-39. */
export function confirmarConciliacao(
  id: number,
  pedido: PedidoDeConciliacao,
): Promise<ConciliacaoConfirmada> {
  return requisitar<ConciliacaoConfirmada>(
    "POST",
    `/api/extratos/${String(id)}/conciliacao`,
    pedido,
  );
}

/** CT-API-25 filtrada por jogador: as cobranças abertas dele. */
export async function cobrancasAbertasDoJogador(jogadorId: number): Promise<CobrancaEmAberto[]> {
  const resposta = await requisitar<CobrancasEmAberto>(
    "GET",
    `/api/cobrancas/em-aberto?jogadorId=${String(jogadorId)}`,
  );
  return resposta.grupos.flatMap((grupo) => grupo.cobrancas);
}
