// Contratos do cadastro de jogadores (07: CT-API-04 a CT-API-11, CT-API-41 a CT-API-44).
import { requisitar } from "./cliente.ts";

export type TipoDeJogador = "avulso" | "mensalista";
export type Posicao = "goleiro" | "linha";
export type OrigemDoApelido = "lista" | "extrato" | "migracao" | "cadastro";
export type Situacao = "ativos" | "inativos" | "todos";

export interface Referencia {
  id: number;
  nome: string;
}

export interface Apelido {
  id: number;
  texto: string;
  origem: OrigemDoApelido;
}

export interface Contato {
  valor: string;
  exibicao: string;
  link: string;
}

export interface ContatosNaTela {
  telefone: Contato | null;
  email: Contato | null;
  whatsapp: Contato | null;
  instagram: Contato | null;
  linkedin: Contato | null;
  facebook: Contato | null;
}

export type CampoDeContato = keyof ContatosNaTela;

export const CAMPOS_DE_CONTATO: readonly CampoDeContato[] = [
  "telefone",
  "email",
  "whatsapp",
  "instagram",
  "linkedin",
  "facebook",
];

/** Contatos como digitados (vazio = ausente). */
export type TextosDeContatos = Record<CampoDeContato, string>;

export interface BeneficioNaLista {
  percentual: number;
  contribuicao: string;
  desde: string;
}

export interface Beneficio extends BeneficioNaLista {
  isencao: boolean;
}

export interface JogadorNaLista {
  id: number;
  nome: string;
  iniciais: string;
  foto: { versao: number; miniaturaUrl: string } | null;
  tipo: TipoDeJogador;
  posicaoPadrao: Posicao | null;
  convidante: Referencia | null;
  ativo: boolean;
  /** De onde o jogador foi captado (ex.: Appito); nula quando não há. */
  origem: string | null;
  apelidos: Apelido[];
  beneficio: BeneficioNaLista | null;
}

export interface FotoDoJogador {
  versao: number;
  url: string;
  miniaturaUrl: string;
  largura: number;
  altura: number;
}

export interface Jogador {
  id: number;
  nome: string;
  iniciais: string;
  foto: FotoDoJogador | null;
  tipo: TipoDeJogador;
  posicaoPadrao: Posicao | null;
  convidante: Referencia | null;
  ativo: boolean;
  origem: string | null;
  apelidos: Apelido[];
  beneficio: Beneficio | null;
  contatos: ContatosNaTela;
}

export interface Aviso {
  codigo: "apelido_de_outro_jogador";
  texto: string;
  outroJogador: Referencia;
}

export interface DadosDoJogador {
  nome: string;
  tipo: TipoDeJogador;
  posicaoPadrao: Posicao | null;
  convidanteId: number | null;
  /** Aparada pela API; vazia ou nula apaga. */
  origem: string | null;
  confirmar: boolean;
}

export interface DadosDoCadastro extends DadosDoJogador {
  apelidos: string[];
  contatos: TextosDeContatos | null;
}

export interface FiltroDeJogadores {
  busca: string;
  situacao: Situacao;
  comBeneficio: boolean;
}

export const CHAVE_JOGADORES = ["jogadores"] as const;

export function chaveDoJogador(id: number) {
  return ["jogador", id] as const;
}

export function listarJogadores(filtro: FiltroDeJogadores): Promise<JogadorNaLista[]> {
  const parametros = new URLSearchParams({ busca: filtro.busca, situacao: filtro.situacao });
  if (filtro.comBeneficio) {
    parametros.set("comBeneficio", "true");
  }
  return requisitar<JogadorNaLista[]>("GET", `/api/jogadores?${parametros.toString()}`);
}

export function verJogador(id: number): Promise<Jogador> {
  return requisitar<Jogador>("GET", `/api/jogadores/${String(id)}`);
}

/** CT-API-06: JSON sem foto; multipart com as partes "dados" e "foto" quando há arquivo. */
export function cadastrarJogador(
  dados: DadosDoCadastro,
  foto: File | null,
): Promise<{ jogador: Jogador; avisos: Aviso[] }> {
  if (foto === null) {
    return requisitar("POST", "/api/jogadores", dados);
  }
  const corpo = new FormData();
  corpo.append("dados", new Blob([JSON.stringify(dados)], { type: "application/json" }));
  corpo.append("foto", foto);
  return requisitar("POST", "/api/jogadores", corpo);
}

export function alterarJogador(id: number, dados: DadosDoJogador): Promise<Jogador> {
  return requisitar<Jogador>("PUT", `/api/jogadores/${String(id)}`, dados);
}

export function adicionarApelido(
  id: number,
  texto: string,
): Promise<{ apelido: Apelido; avisos: Aviso[] }> {
  return requisitar("POST", `/api/jogadores/${String(id)}/apelidos`, { texto });
}

export function removerApelido(id: number, apelidoId: number): Promise<void> {
  return requisitar("DELETE", `/api/jogadores/${String(id)}/apelidos/${String(apelidoId)}`);
}

export function definirSituacao(id: number, ativo: boolean): Promise<Jogador> {
  return requisitar<Jogador>("PUT", `/api/jogadores/${String(id)}/situacao`, { ativo });
}

export function excluirJogador(id: number): Promise<void> {
  return requisitar("DELETE", `/api/jogadores/${String(id)}`);
}

export function definirFoto(id: number, arquivo: File): Promise<{ foto: FotoDoJogador }> {
  const corpo = new FormData();
  corpo.append("arquivo", arquivo);
  return requisitar("PUT", `/api/jogadores/${String(id)}/foto`, corpo);
}

export function removerFoto(id: number): Promise<void> {
  return requisitar("DELETE", `/api/jogadores/${String(id)}/foto`);
}

export function definirContatos(
  id: number,
  contatos: TextosDeContatos,
): Promise<{ contatos: ContatosNaTela }> {
  return requisitar("PUT", `/api/jogadores/${String(id)}/contatos`, contatos);
}
