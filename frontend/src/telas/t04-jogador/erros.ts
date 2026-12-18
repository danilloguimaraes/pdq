// Tradução dos erros da API (07, Convenções) para as mensagens de campo de T-04 (05-ux, Textos).
import { ErroDaApi } from "../../api/cliente.ts";
import { CAMPOS_DE_CONTATO, type CampoDeContato } from "../../api/jogadores.ts";
import { CONTATO_INVALIDO, TEXTOS_JOGADOR as T } from "./textos.ts";

export interface ErrosDoFormulario {
  nome?: string;
  convidante?: string;
  origem?: string;
  apelido?: string;
  foto?: string;
  contatos: Partial<Record<CampoDeContato, string>>;
}

export const SEM_ERROS: ErrosDoFormulario = { contatos: {} };

const ERROS_DE_ARQUIVO = new Set([
  "arquivo_vazio",
  "arquivo_grande",
  "tipo_nao_aceito",
  "imagem_ilegivel",
  "imagem_dimensoes_excedidas",
]);

/** Arquivo de foto recusado (413, 415 ou 422 de arquivo de imagem). */
export function fotoRecusada(erro: unknown): boolean {
  return erro instanceof ErroDaApi && ERROS_DE_ARQUIVO.has(erro.problema.codigo);
}

function campoDeContato(campo: string): CampoDeContato | null {
  const nome = campo.startsWith("contatos.") ? campo.slice("contatos.".length) : campo;
  return (CAMPOS_DE_CONTATO as readonly string[]).includes(nome) ? (nome as CampoDeContato) : null;
}

/** Erros de campo do formulário de dados (cadastro e edição); nulo quando o erro não é de campo. */
export function errosDeCampo(erro: unknown): ErrosDoFormulario | null {
  if (!(erro instanceof ErroDaApi)) return null;
  const { problema } = erro;
  const erros: ErrosDoFormulario = { contatos: {} };
  let algum = false;
  if (fotoRecusada(erro)) {
    erros.foto = T.fotoInvalida;
    algum = true;
  }
  for (const { campo, codigo } of problema.campos ?? []) {
    if (campo === "nome") {
      erros.nome = T.nomeVazio;
      algum = true;
    } else if (campo === "convidanteId") {
      erros.convidante =
        codigo === "convidante_proprio" ? T.convidanteIgual : T.convidanteInexistente;
      algum = true;
    } else if (campo === "origem") {
      erros.origem = T.origemLonga;
      algum = true;
    } else if (campo.startsWith("apelidos")) {
      erros.apelido = T.apelidoRepetido;
      algum = true;
    } else if (campo === "foto") {
      erros.foto = T.fotoInvalida;
      algum = true;
    } else {
      const contato = campoDeContato(campo);
      if (contato !== null) {
        erros.contatos[contato] = CONTATO_INVALIDO[contato];
        algum = true;
      }
    }
  }
  return algum ? erros : null;
}

/** Erros dos contatos (CT-API-44); nulo quando o erro não é de campo. */
export function errosDeContatos(erro: unknown): Partial<Record<CampoDeContato, string>> | null {
  if (!(erro instanceof ErroDaApi)) return null;
  const erros: Partial<Record<CampoDeContato, string>> = {};
  let algum = false;
  for (const { campo } of erro.problema.campos ?? []) {
    const contato = campoDeContato(campo);
    if (contato !== null) {
      erros[contato] = CONTATO_INVALIDO[contato];
      algum = true;
    }
  }
  return algum ? erros : null;
}

export function codigoDoErro(erro: unknown): string | null {
  return erro instanceof ErroDaApi ? erro.problema.codigo : null;
}
