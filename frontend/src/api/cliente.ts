// Cliente HTTP da API (07, Contratos): JSON ou multipart, cookie de sessão da mesma origem,
// cabeçalho X-XSRF-TOKEN em toda operação que muda estado e erros em application/problem+json.

export interface CampoComErro {
  campo: string;
  codigo: string;
}

export interface ItemComErro {
  ref: string;
  codigo: string;
  dados?: Record<string, unknown>;
}

export interface Problema {
  status: number;
  codigo: string;
  detalhe?: string;
  campos?: CampoComErro[];
  itens?: ItemComErro[];
  [outro: string]: unknown;
}

export class ErroDaApi extends Error {
  readonly problema: Problema;

  constructor(problema: Problema) {
    super(problema.codigo);
    this.name = "ErroDaApi";
    this.problema = problema;
  }
}

const METODOS_QUE_MUDAM = new Set(["POST", "PUT", "PATCH", "DELETE"]);

function lerCookie(nome: string): string | undefined {
  const prefixo = `${nome}=`;
  for (const parte of document.cookie.split(";")) {
    const texto = parte.trim();
    if (texto.startsWith(prefixo)) {
      return decodeURIComponent(texto.slice(prefixo.length));
    }
  }
  return undefined;
}

export async function requisitar<T>(
  metodo: string,
  caminho: string,
  corpo?: unknown,
  sinal?: AbortSignal,
): Promise<T> {
  const cabecalhos = new Headers({ Accept: "application/json" });
  let conteudo: BodyInit | undefined;
  if (corpo instanceof FormData) {
    conteudo = corpo;
  } else if (corpo !== undefined) {
    cabecalhos.set("Content-Type", "application/json");
    conteudo = JSON.stringify(corpo);
  }
  if (METODOS_QUE_MUDAM.has(metodo)) {
    const token = lerCookie("XSRF-TOKEN");
    if (token !== undefined) {
      cabecalhos.set("X-XSRF-TOKEN", token);
    }
  }

  const resposta = await fetch(caminho, {
    method: metodo,
    headers: cabecalhos,
    body: conteudo,
    credentials: "same-origin",
    signal: sinal,
  });

  if (!resposta.ok) {
    const tipo = resposta.headers.get("Content-Type") ?? "";
    if (tipo.includes("json")) {
      throw new ErroDaApi((await resposta.json()) as Problema);
    }
    throw new ErroDaApi({ status: resposta.status, codigo: "erro_inesperado" });
  }
  if (resposta.status === 204) {
    return undefined as T;
  }
  return (await resposta.json()) as T;
}
