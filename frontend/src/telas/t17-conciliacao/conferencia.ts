// Estado da conferência do extrato (UC-10 passos 6 a 11, A1 a A5; RN-49 a RN-54) e rascunho da aba (ADR-07).
// As regras valem no servidor (CT-API-38); aqui servem para o contador, a distribuição e a nota de apelido novo.
import type {
  CobrancaCitada,
  ConferenciaPronta,
  Decisao,
  EntradaDoPedido,
  JogadorCitado,
  Lida,
  PedidoDeConciliacao,
  PreviaDaConciliacao,
  Sugestao,
} from "../../api/extratos.ts";
import type { JogadorNaLista } from "../../api/jogadores.ts";
import { chaveDeRascunho } from "../../app/rascunhos.ts";
import { dataComDiaDaSemana, mesExibido } from "../../util/datas.ts";
import { reais } from "../../util/dinheiro.ts";
import { chaveDeNome } from "../../util/textos.ts";
import { TEXTOS_EXTRATOS as T } from "../t16-extratos/textos.ts";

export interface ParteDaEntrada {
  cobranca: CobrancaCitada;
  /** Valor como digitado ("25,00"). */
  valor: string;
}

/** Dados corrigidos (A4). Valor como digitado. */
export interface Correcao {
  data: string;
  valor: string;
  pagador: string;
}

/** Escolhas do organizador numa entrada. */
export interface Escolha {
  decisao: Decisao;
  jogador: JogadorCitado | null;
  /** O campo "Jogador pagador" está em modo de busca. */
  buscando: boolean;
  partes: ParteDaEntrada[];
  motivo: string;
  correcao: Correcao | null;
}

/** Entrada a decidir: nova (pela chave) ou pendente deste extrato (pelo id). */
export interface EntradaADecidir {
  ref: string;
  chave: string | null;
  entradaId: number | null;
  lida: Lida;
  /** Correção já gravada da entrada pendente. */
  corrigidaGravada: { data: string; pagador: string | null; valorCentavos: number } | null;
  possivelRepeticao: boolean;
  sugestao: Sugestao;
}

export type Escolhas = Record<string, Escolha>;

export interface RascunhoDoExtrato {
  escolhas: Escolhas;
}

/** Estado de navegação entre T-17 e T-18. */
export interface EstadoDaConciliacao {
  previa?: PreviaDaConciliacao;
  pedido?: PedidoDeConciliacao;
  somentePendentes?: boolean;
  /** Identificação e decisão de cada entrada, para o resumo. */
  entradas?: EntradaDoResumo[];
  continuar?: boolean;
}

export interface EntradaDoResumo {
  ref: string;
  rotulo: string;
  valorCentavos: number;
  decisao: Decisao;
  motivo: string | null;
}

export function caminhoDaConferencia(id: number, somentePendentes: boolean): string {
  return `/extratos/${String(id)}/conciliacao${somentePendentes ? "?pendentes=1" : ""}`;
}

export function caminhoDoResumo(id: number): string {
  return `/extratos/${String(id)}/conciliacao/resumo`;
}

function chaveDoRascunho(id: number): string {
  return chaveDeRascunho(`extrato.${String(id)}`);
}

export function lerRascunho(id: number): RascunhoDoExtrato | null {
  const texto = sessionStorage.getItem(chaveDoRascunho(id));
  if (texto === null) return null;
  try {
    return JSON.parse(texto) as RascunhoDoExtrato;
  } catch {
    return null;
  }
}

export function gravarRascunho(id: number, rascunho: RascunhoDoExtrato): void {
  sessionStorage.setItem(chaveDoRascunho(id), JSON.stringify(rascunho));
}

export function apagarRascunho(id: number): void {
  sessionStorage.removeItem(chaveDoRascunho(id));
}

/** Entradas que pedem decisão: as novas e as pendentes deste extrato. */
export function entradasADecidir(conferencia: ConferenciaPronta): EntradaADecidir[] {
  return [
    ...conferencia.novas.map((nova) => ({
      ref: nova.chave,
      chave: nova.chave,
      entradaId: null,
      lida: nova.lida,
      corrigidaGravada: null,
      possivelRepeticao: nova.possivelRepeticao,
      sugestao: nova.sugestao,
    })),
    ...conferencia.pendentes.map((pendente) => ({
      ref: String(pendente.entradaId),
      chave: null,
      entradaId: pendente.entradaId,
      lida: pendente.lida,
      corrigidaGravada: pendente.corrigida,
      possivelRepeticao: false,
      sugestao: pendente.sugestao,
    })),
  ];
}

/** "25,00" ou "R$ 1.234,5" → centavos; fora do formato, `null`. */
export function centavosDigitados(texto: string): number | null {
  const limpo = texto.replace(/R\$/u, "").replace(/\s/gu, "");
  if (!/^\d{1,3}(\.\d{3})*(,\d{1,2})?$|^\d+(,\d{1,2})?$/u.test(limpo)) return null;
  const [inteiro = "0", fracao = ""] = limpo.replace(/\./gu, "").split(",");
  return Number(inteiro) * 100 + Number(fracao.padEnd(2, "0"));
}

/** 2500 → "25,00" (valor para campo). */
export function valorParaCampo(centavos: number): string {
  return reais(centavos).replace(/^R\$\s/u, "");
}

export function escolhaInicial(entrada: EntradaADecidir): Escolha {
  const corrigida = entrada.corrigidaGravada;
  return {
    decisao: "pendente",
    jogador: null,
    buscando: false,
    partes: [],
    motivo: "",
    correcao:
      corrigida === null
        ? null
        : {
            data: corrigida.data,
            valor: valorParaCampo(corrigida.valorCentavos),
            pagador: corrigida.pagador ?? "",
          },
  };
}

/** Valor atual da entrada: o corrigido, quando válido, ou o lido. */
export function valorAtual(entrada: EntradaADecidir, escolha: Escolha): number {
  if (escolha.correcao !== null) {
    const corrigido = centavosDigitados(escolha.correcao.valor);
    if (corrigido !== null) return corrigido;
  }
  return entrada.lida.valorCentavos;
}

/** Pagador atual da entrada: o corrigido ou o lido. */
export function pagadorAtual(entrada: EntradaADecidir, escolha: Escolha): string {
  if (escolha.correcao !== null) return escolha.correcao.pagador;
  return entrada.lida.pagador ?? "";
}

export function somaDasPartes(escolha: Escolha): number {
  return escolha.partes.reduce((soma, parte) => soma + (centavosDigitados(parte.valor) ?? 0), 0);
}

/** "Avulso · qui, 10/12/2026 · Fair Play" ou "Mensalidade · 12/2026". */
export function descricaoDaCobranca(cobranca: {
  tipo: string;
  referencia: CobrancaCitada["referencia"];
}): string {
  const jogo = cobranca.referencia.jogo;
  if (jogo !== undefined && jogo !== null) {
    return `Avulso · ${dataComDiaDaSemana(jogo.data)} · ${jogo.local.nome}`;
  }
  return `Mensalidade · ${mesExibido(cobranca.referencia.mes ?? "")}`;
}

/** "Zé · Avulso · qui, 10/12/2026 · Fair Play". */
export function cobrancaComDono(cobranca: CobrancaCitada): string {
  return `${cobranca.jogador.nome} · ${descricaoDaCobranca(cobranca)}`;
}

/** "10/12/2026 · ZE · R$ 25,00 · PIX RECEBIDO". */
export function rotuloDaEntrada(lida: Lida, dataCurta: (data: string) => string): string {
  return [
    dataCurta(lida.data),
    lida.pagador ?? T.semPagador,
    reais(lida.valorCentavos),
    lida.descricao,
  ].join(" · ");
}

/**
 * Nota de apelido novo (RN-53): o pagador vira apelido quando, pela chave de nome, difere do nome e dos apelidos do
 * jogador escolhido. Sem a lista de jogadores carregada, não há nota.
 */
export function apelidoNovo(
  pagador: string,
  jogador: JogadorCitado | null,
  jogadores: ReadonlyMap<number, JogadorNaLista> | null,
): string | null {
  const chave = chaveDeNome(pagador);
  if (chave === "" || jogador === null) return null;
  if (chave === chaveDeNome(jogador.nome)) return null;
  const cadastro = jogadores?.get(jogador.id);
  if (cadastro === undefined) return null;
  if (cadastro.apelidos.some((apelido) => chaveDeNome(apelido.texto) === chave)) return null;
  return pagador.trim();
}

/** Pedido de CT-API-38 e CT-API-39 a partir das escolhas. */
export function pedidoDasEscolhas(
  entradas: readonly EntradaADecidir[],
  escolhas: Escolhas,
): PedidoDeConciliacao {
  return {
    entradas: entradas.map((entrada) => {
      const escolha = escolhas[entrada.ref] ?? escolhaInicial(entrada);
      const pedido: EntradaDoPedido =
        entrada.chave !== null
          ? { chave: entrada.chave, decisao: escolha.decisao }
          : { entradaId: entrada.entradaId ?? 0, decisao: escolha.decisao };
      if (escolha.correcao !== null) {
        const pagador = escolha.correcao.pagador.trim();
        pedido.corrigida = {
          data: escolha.correcao.data,
          pagador: pagador === "" ? null : pagador,
          valorCentavos: centavosDigitados(escolha.correcao.valor),
        };
      }
      if (escolha.decisao === "conciliar") {
        pedido.jogadorPagadorId = escolha.jogador?.id ?? null;
        pedido.partes = escolha.partes.map((parte) => ({
          cobrancaId: parte.cobranca.id,
          valorCentavos: centavosDigitados(parte.valor),
        }));
      }
      if (escolha.decisao === "ignorar") {
        const motivo = escolha.motivo.trim();
        pedido.motivoIgnorada = motivo === "" ? null : motivo;
      }
      return pedido;
    }),
  };
}

/** Id da entrada na página, para os links do alerta de revisão. */
export function idDaEntrada(ref: string): string {
  return `entrada-${ref.replace(/[^a-zA-Z0-9-]/gu, "")}`;
}
