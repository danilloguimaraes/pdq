// Leitura de contratos/catalogo-rotas.json, fonte única de CT-A004 e CT-A005 (07, Contratos; RNF-02).
import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { RAIZ_DO_REPOSITORIO } from "../ambiente/config.ts";

export const PASTA_DADOS = resolve(RAIZ_DO_REPOSITORIO, "e2e", "dados");

export interface TelaDoCatalogo {
  tela: string;
  rota: string;
  exemplo: string;
}

export interface CorpoJson {
  tipo: "json";
  exemplo: unknown;
}

export interface ParteMultipart {
  nome: string;
  tipoMime: string;
  /** Arquivo relativo a e2e/dados/. */
  arquivo?: string;
  exemplo?: unknown;
}

export interface CorpoMultipart {
  tipo: "multipart";
  partes: ParteMultipart[];
}

export type CorpoDoCatalogo = CorpoJson | CorpoMultipart;

export interface OperacaoDoCatalogo {
  contrato: string;
  metodo: string;
  rota: string;
  exemplo: string;
  /** Status esperado sem sessão; null quando não se aplica (entrada). */
  respostaSemSessao: number | null;
  corpos: CorpoDoCatalogo[];
}

export interface Catalogo {
  telas: TelaDoCatalogo[];
  operacoes: OperacaoDoCatalogo[];
}

export function lerCatalogo(): Catalogo {
  const caminho = resolve(RAIZ_DO_REPOSITORIO, "contratos", "catalogo-rotas.json");
  return JSON.parse(readFileSync(caminho, "utf8")) as Catalogo;
}

export interface ArquivoMultipart {
  name: string;
  mimeType: string;
  buffer: Buffer;
}

/** Monta o corpo multipart do Playwright a partir das partes do catálogo. */
export function montarMultipart(corpo: CorpoMultipart): Record<string, string | ArquivoMultipart> {
  const partes: Record<string, string | ArquivoMultipart> = {};
  for (const parte of corpo.partes) {
    if (parte.arquivo !== undefined) {
      partes[parte.nome] = {
        name: parte.arquivo.split("/").pop() ?? parte.nome,
        mimeType: parte.tipoMime,
        buffer: readFileSync(resolve(PASTA_DADOS, parte.arquivo)),
      };
    } else if (parte.tipoMime === "application/json") {
      partes[parte.nome] = {
        name: `${parte.nome}.json`,
        mimeType: "application/json",
        buffer: Buffer.from(JSON.stringify(parte.exemplo ?? null), "utf8"),
      };
    } else {
      partes[parte.nome] = typeof parte.exemplo === "string" ? parte.exemplo : "";
    }
  }
  return partes;
}
