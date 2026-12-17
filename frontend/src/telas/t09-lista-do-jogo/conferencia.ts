// Estado da conferência da lista (UC-05 passos 6 a 15) e rascunho da aba (ADR-07, P-14). As regras valem no
// servidor (CT-API-20); aqui servem para apontar itens antes de pedir a prévia e para a nota de apelido novo.
import type {
  CadastroSugerido,
  Classificacao,
  ItemDoPedido,
  ItemEstruturado,
  JogadorDoCasamento,
  NomeClassificado,
  PedidoDeLista,
  PreviaDaLista,
  Secao,
  SituacaoDoItem,
} from "../../api/lista.ts";
import type { JogadorNaLista, Posicao, Referencia, TipoDeJogador } from "../../api/jogadores.ts";
import { chaveDeRascunho } from "../../app/rascunhos.ts";
import { chaveDeNome } from "../../util/textos.ts";
import { TEXTOS_LISTA as T } from "./textos.ts";

export const SECOES: readonly Secao[] = ["goleiro_fixo", "linha", "reserva"];

export const NOME_DA_SECAO: Record<Secao, string> = {
  goleiro_fixo: T.goleiroFixo,
  linha: T.linha,
  reserva: T.reserva,
};

/** Jogador a cadastrar na confirmação (A2). */
export interface JogadorACadastrar {
  nome: string;
  tipo: TipoDeJogador;
  posicaoPadrao: Posicao | null;
  convidante: Referencia | null;
}

export interface ItemDaConferencia {
  /** Identificador local do item, estável durante a conferência. */
  chave: string;
  secao: Secao;
  numero: number | null;
  nomeComoEscrito: string;
  anotacao: string | null;
  classificacao: Classificacao;
  /** Jogador do casamento (reconhecido). */
  reconhecido: JogadorDoCasamento | null;
  candidatos: JogadorDoCasamento[];
  /** Jogador existente escolhido. */
  escolhido: JogadorDoCasamento | null;
  /** Jogador novo a cadastrar. */
  novo: JogadorACadastrar | null;
  sugestao: CadastroSugerido;
  situacao: SituacaoDoItem;
  movidoDaReserva: boolean;
}

export interface Conferencia {
  texto: string;
  itens: ItemDaConferencia[];
}

/** Rascunho da aba: a conferência e, depois da prévia, o resumo de T-10. */
export interface RascunhoDaLista {
  conferencia: Conferencia;
}

let contador = 0;

export function novaChave(): string {
  contador += 1;
  return `i${String(Date.now())}-${String(contador)}`;
}

export function itemDaEstruturacao(item: ItemEstruturado): ItemDaConferencia {
  return {
    chave: novaChave(),
    secao: item.secao,
    numero: item.numero,
    nomeComoEscrito: item.nomeComoEscrito,
    anotacao: item.anotacao,
    classificacao: item.classificacao,
    reconhecido: item.jogador,
    candidatos: item.candidatos,
    escolhido: item.classificacao === "reconhecido" ? item.jogador : null,
    novo: null,
    sugestao: item.cadastroSugerido,
    situacao: item.situacao,
    movidoDaReserva: false,
  };
}

/** Item acrescentado ou editado (A4), classificado por CT-API-19. */
export function itemClassificado(
  base: {
    chave: string;
    secao: Secao;
    numero: number | null;
    nomeComoEscrito: string;
    anotacao: string | null;
    situacao: SituacaoDoItem;
  },
  classificado: NomeClassificado,
): ItemDaConferencia {
  const reconhecido = classificado.classificacao === "reconhecido" ? classificado.jogador : null;
  return {
    ...base,
    classificacao: classificado.classificacao,
    reconhecido,
    candidatos: classificado.candidatos,
    escolhido: reconhecido,
    novo: null,
    sugestao: {
      nome: base.nomeComoEscrito.trim(),
      tipo: "avulso",
      posicaoPadrao: base.secao === "goleiro_fixo" ? "goleiro" : "linha",
      convidante: null,
    },
    movidoDaReserva: false,
  };
}

export function situacaoDaSecao(secao: Secao, atual: SituacaoDoItem): SituacaoDoItem {
  if (secao === "reserva") return "reserva";
  return atual === "reserva" ? "presente" : atual;
}

/** "Linha 10 · Caio" ou "Reserva · Nal": nome acessível do item e texto dos links da revisão barrada. */
export function nomeDoItem(item: ItemDaConferencia): string {
  const numero = item.numero === null ? "" : ` ${String(item.numero)}`;
  return `${NOME_DA_SECAO[item.secao]}${numero} · ${item.nomeComoEscrito}`;
}

export function idDoItem(item: ItemDaConferencia): string {
  return `item-${item.chave}`;
}

export function resolvido(item: ItemDaConferencia): boolean {
  return item.escolhido !== null || item.novo !== null;
}

/** Nome do jogador do item (existente ou a cadastrar). */
export function nomeDoJogador(item: ItemDaConferencia): string | null {
  return item.escolhido?.nome ?? item.novo?.nome ?? null;
}

/**
 * Regra do apelido novo (INV-42, passo 10): o nome como escrito vira apelido quando, pela chave de nome, difere do
 * nome e dos apelidos do jogador escolhido. Sem a lista de jogadores carregada, não há nota.
 */
export function apelidoNovo(
  item: ItemDaConferencia,
  jogadores: ReadonlyMap<number, JogadorNaLista> | null,
): string | null {
  const chave = chaveDeNome(item.nomeComoEscrito);
  if (chave === "") return null;
  if (item.escolhido !== null) {
    if (chave === chaveDeNome(item.escolhido.nome)) return null;
    const cadastro = jogadores?.get(item.escolhido.id);
    if (cadastro === undefined) return null;
    const conhecido = cadastro.apelidos.some((apelido) => chaveDeNome(apelido.texto) === chave);
    return conhecido ? null : item.escolhido.nome;
  }
  if (item.novo !== null) {
    return chave === chaveDeNome(item.novo.nome) ? null : item.novo.nome;
  }
  return null;
}

export interface ErrosDaConferencia {
  semJogador: ItemDaConferencia[];
  repetidos: { jogador: string; itens: ItemDaConferencia[] }[];
  /** Mensagem de cada item com erro, pela chave do item. */
  porItem: Map<string, string[]>;
}

/** E4 e E5: itens sem jogador e jogador em mais de um item (RN-23). */
export function errosDaConferencia(itens: readonly ItemDaConferencia[]): ErrosDaConferencia {
  const porItem = new Map<string, string[]>();
  const anotar = (item: ItemDaConferencia, texto: string) => {
    porItem.set(item.chave, [...(porItem.get(item.chave) ?? []), texto]);
  };
  const semJogador = itens.filter((item) => !resolvido(item));
  for (const item of semJogador) anotar(item, T.itemSemJogador);
  const porJogador = new Map<number, ItemDaConferencia[]>();
  for (const item of itens) {
    if (item.escolhido !== null) {
      porJogador.set(item.escolhido.id, [...(porJogador.get(item.escolhido.id) ?? []), item]);
    }
  }
  const repetidos: { jogador: string; itens: ItemDaConferencia[] }[] = [];
  for (const doJogador of porJogador.values()) {
    const [primeiro] = doJogador;
    if (doJogador.length > 1 && primeiro?.escolhido) {
      const texto = T.jogadorRepetido(primeiro.escolhido.nome);
      repetidos.push({ jogador: primeiro.escolhido.nome, itens: doJogador });
      for (const item of doJogador) anotar(item, texto);
    }
  }
  return { semJogador, repetidos, porItem };
}

export function temErros(erros: ErrosDaConferencia): boolean {
  return erros.semJogador.length > 0 || erros.repetidos.length > 0;
}

/**
 * Corpo de CT-API-20 e CT-API-21. `versaoAtualId` é a versão atual do jogo (nula no registro); o servidor recusa
 * com `lista_alterada` se ela mudou.
 */
export function pedidoDaConferencia(
  conferencia: Conferencia,
  versaoAtualId: number | null,
): PedidoDeLista {
  const itens: ItemDoPedido[] = conferencia.itens.map((item, indice) => ({
    indice,
    secao: item.secao,
    numero: item.numero,
    nomeComoEscrito: item.nomeComoEscrito,
    anotacao: item.anotacao,
    situacao: item.situacao,
    jogador:
      item.escolhido !== null
        ? { id: item.escolhido.id }
        : item.novo !== null
          ? {
              novo: {
                nome: item.novo.nome,
                tipo: item.novo.tipo,
                posicaoPadrao: item.novo.posicaoPadrao,
                convidanteId: item.novo.convidante?.id ?? null,
              },
            }
          : null,
  }));
  return { texto: conferencia.texto, versaoAtualId, itens };
}

/** Itens agrupados por seção, na ordem da conferência. */
export function itensDaSecao(
  itens: readonly ItemDaConferencia[],
  secao: Secao,
): ItemDaConferencia[] {
  return itens.filter((item) => item.secao === secao);
}

/** Move o item para o fim da seção pedida, mantendo a ordem das outras. */
export function moverParaSecao(
  itens: readonly ItemDaConferencia[],
  chave: string,
  alterar: (item: ItemDaConferencia) => ItemDaConferencia,
): ItemDaConferencia[] {
  const atual = itens.find((item) => item.chave === chave);
  if (atual === undefined) return [...itens];
  const alterado = alterar(atual);
  const outros = itens.filter((item) => item.chave !== chave);
  if (alterado.secao === atual.secao) {
    return itens.map((item) => (item.chave === chave ? alterado : item));
  }
  return inserirNaSecao(outros, alterado);
}

export function inserirNaSecao(
  itens: readonly ItemDaConferencia[],
  novo: ItemDaConferencia,
): ItemDaConferencia[] {
  const ordem = SECOES.indexOf(novo.secao);
  let posicao = itens.length;
  for (let i = 0; i < itens.length; i += 1) {
    const item = itens[i];
    if (item !== undefined && SECOES.indexOf(item.secao) > ordem) {
      posicao = i;
      break;
    }
  }
  return [...itens.slice(0, posicao), novo, ...itens.slice(posicao)];
}

// ---------- rascunho da aba ----------

function chaveDaLista(jogoId: number): string {
  return chaveDeRascunho(`lista.${String(jogoId)}`);
}

export function lerRascunho(jogoId: number): RascunhoDaLista | null {
  try {
    const texto = sessionStorage.getItem(chaveDaLista(jogoId));
    if (texto === null) return null;
    const rascunho = JSON.parse(texto) as RascunhoDaLista;
    return Array.isArray(rascunho.conferencia.itens) ? rascunho : null;
  } catch {
    return null;
  }
}

export function gravarRascunho(jogoId: number, rascunho: RascunhoDaLista): void {
  try {
    sessionStorage.setItem(chaveDaLista(jogoId), JSON.stringify(rascunho));
  } catch {
    // Sem espaço na aba: a conferência segue só na memória.
  }
}

export function apagarRascunho(jogoId: number): void {
  sessionStorage.removeItem(chaveDaLista(jogoId));
}

/** Estado de navegação entre T-09 e T-10. */
export interface EstadoDaLista {
  /** Volta de T-10 à conferência: não é restauração depois de sessão expirada. */
  continuar?: boolean;
  /** Prévia calculada em T-09 para T-10. */
  previa?: PreviaDaLista;
}

/** Endereços das telas da lista do jogo. */
export function caminhoDaLista(jogoId: number): string {
  return `/jogos/${String(jogoId)}/lista`;
}

export function caminhoDoResumo(jogoId: number): string {
  return `/jogos/${String(jogoId)}/lista/resumo`;
}

export function nomeDoTipo(tipo: TipoDeJogador): string {
  return tipo === "mensalista" ? T.mensalista : T.avulso;
}

export function nomeDaPosicao(posicao: Posicao | null): string {
  if (posicao === "goleiro") return T.posicaoGoleiro;
  if (posicao === "linha") return T.posicaoLinha;
  return T.naoInformada;
}
